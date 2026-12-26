package co.glp1prices.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

enum class Tab(val words: String, val icon: Int) {
    Track("Track", R.drawable.ic_today),
    Compare("Prices", R.drawable.ic_list),
    Doses("By dose", R.drawable.ic_payments),
    Saved("Saved", R.drawable.ic_bookmark),
    About("About", R.drawable.ic_info),
}

/** Every price the app shows and what the reader chose. The copy inside the app opens with no connection. */
class AppModel(app: Application) : AndroidViewModel(app) {
    private val keptFile = File(app.cacheDir, "feed.json")
    private val store = app.getSharedPreferences("reader", Context.MODE_PRIVATE)
    private var refreshedAt = 0L

    var prices by mutableStateOf(Prices(newest(app)))
        private set
    var refreshing by mutableStateOf(false)
        private set

    var tab by mutableStateOf(Tab.Track)
    /** The product pages open on each tab, the top one last. */
    val open = mutableStateMapOf<Tab, List<String>>()

    var medicine by mutableStateOf("zepbound")
    var order by mutableStateOf(Order.Best)
    /** The strength open on the By dose screen, as "form|dose"; none until the reader picks one. */
    var dose by mutableStateOf<String?>(null)

    private var chosen by mutableStateOf(kept<Choice>("choice") ?: Choice())
    var choice: Choice
        get() = chosen
        set(value) { chosen = value; keep("choice", value) }

    val saved = mutableStateListOf<SavedPrice>().apply { addAll(kept<List<SavedPrice>>("saved").orEmpty()) }

    private var logged by mutableStateOf(TrackStore.read(app))
    /** What the reader takes and has logged. */
    var record: Record
        get() = logged
        set(value) { logged = value; TrackStore.write(getApplication(), value) }

    /** Starts the log, or changes what it follows from now on; days already logged keep the dose they had. */
    fun follow(medicine: String, form: String, dose: String?, weekday: Int) {
        val was = record.plan?.takeIf { it.form == form }
        val plan = (was ?: Plan(medicine, form, since = LocalDate.now().toString(), remind = record.plan?.remind == true)).copy(medicine = medicine, dose = dose, weekday = weekday)
        record = record.copy(plan = plan)
        DoseReminders.set(getApplication(), plan)
    }

    fun forget() {
        record = Record()
        DoseReminders.set(getApplication(), null)
    }

    fun supply(left: Int) = plan { it.copy(left = left) }
    fun remind(on: Boolean) = plan { it.copy(remind = on) }.also { DoseReminders.set(getApplication(), record.plan) }
    fun remindAt(time: String) = plan { it.copy(time = time) }.also { DoseReminders.set(getApplication(), record.plan) }
    private fun plan(change: (Plan) -> Plan) { record.plan?.let { record = record.copy(plan = change(it)) } }

    fun isSaved(offer: Offer) = saved.any { it.offer.id == offer.id }

    fun toggle(offer: Offer) {
        if (isSaved(offer)) return remove(offer.id)
        saved.add(0, SavedPrice(offer, LocalDate.now().toString()))
        writeSaved()
    }

    fun remove(id: String) {
        saved.removeAll { it.offer.id == id }
        Reminders.cancel(getApplication(), id)
        writeSaved()
    }

    fun setRefill(id: String, day: LocalDate?) {
        val at = saved.indexOfFirst { it.offer.id == id }
        if (at < 0) return
        saved[at] = saved[at].copy(refillOn = day?.toString())
        if (day == null) Reminders.cancel(getApplication(), id) else Reminders.set(getApplication(), id, day)
        writeSaved()
    }

    fun show(offer: Offer) { open[tab] = open[tab].orEmpty() + offer.id }
    fun back() { open[tab] = open[tab].orEmpty().dropLast(1) }

    /** Reads the current prices, at most once an hour unless the reader pulls for them. */
    fun refresh(force: Boolean = false) {
        if (refreshing || (!force && System.currentTimeMillis() - refreshedAt < 3_600_000)) return
        refreshing = force
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { fetch() }.getOrNull() }
            val fresh = text?.let { withContext(Dispatchers.Default) { Feed.read(it) } }
            if (fresh != null) {
                prices = Prices(fresh)
                refreshedAt = System.currentTimeMillis()
                withContext(Dispatchers.IO) { runCatching { keptFile.writeText(text) } }
            }
            refreshing = false
        }
    }

    private fun fetch(): String? {
        val connection = URL("https://glp1prices.co/api/v1/app").openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("User-Agent", "GLP1Prices-Android/2.0 (co.glp1prices.app)")
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode == 200) connection.inputStream.bufferedReader().use { it.readText() } else null
        } finally {
            connection.disconnect()
        }
    }

    private fun newest(app: Application): Feed {
        val bundled = checkNotNull(Feed.read(app.assets.open("feed.json").bufferedReader().use { it.readText() })) { "the feed inside the app" }
        val kept = runCatching { keptFile.takeIf(File::exists)?.readText() }.getOrNull()?.let(Feed::read)
        return if (kept != null && kept.readOn >= bundled.readOn) kept else bundled
    }

    private fun writeSaved() = keep("saved", saved.toList())

    private inline fun <reified T> kept(key: String): T? =
        store.getString(key, null)?.let { raw -> runCatching { json.decodeFromString<T>(raw) }.getOrNull() }

    private inline fun <reified T> keep(key: String, value: T) = store.edit { putString(key, json.encodeToString(value)) }

    private companion object { val json = Json { ignoreUnknownKeys = true } }
}
