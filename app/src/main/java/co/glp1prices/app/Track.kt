package co.glp1prices.app

import android.content.Context
import androidx.core.content.edit
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the reader takes: a pill every day or a shot every week. `left` is how many they still have, once they said so. */
@Serializable
data class Plan(
    val medicine: String,
    val form: String,
    val dose: String? = null,
    val weekday: Int = 1,
    val since: String,
    val time: String = "08:00",
    val remind: Boolean = false,
    val left: Int? = null,
) {
    val daily get() = form == "tablet"
    val thing get() = if (daily) "pill" else "shot"
    val things get() = "${thing}s"
    val refill get() = if (daily) 30 else 4

    /** About a week's worth or less. */
    val isLow get() = left != null && left <= if (daily) 7 else 1
}

@Serializable
data class Taken(val on: String, val form: String, val at: String? = null, val dose: String? = null, val site: String? = null)

@Serializable
data class Weighed(val on: String, val pounds: Double)

/** Everything the reader logs. It never leaves the phone. */
@Serializable
data class Record(val plan: Plan? = null, val taken: List<Taken> = emptyList(), val weights: List<Weighed> = emptyList()) {
    /** The log of what the reader takes now: whoever goes from a pill to a shot keeps the pills, out of the shots' calendar. */
    private val mine get() = taken.filter { it.form == plan?.form }
    fun taken(day: LocalDate) = mine.firstOrNull { it.on == day.toString() }
    val last get() = mine.maxByOrNull { it.on }

    fun log(day: LocalDate, at: LocalTime?, site: String? = null): Record {
        if (plan == null || taken(day) != null) return this
        val one = Taken(day.toString(), plan.form, at?.format(clock), plan.dose, site)
        return copy(taken = (taken + one).sortedBy { it.on }, plan = plan.copy(left = plan.left?.let { (it - 1).coerceAtLeast(0) }))
    }

    fun unlog(day: LocalDate): Record =
        if (plan == null || taken(day) == null) this
        else copy(taken = taken.filterNot { it.on == day.toString() && it.form == plan.form }, plan = plan.copy(left = plan.left?.plus(1)))

    /** The day the next one is for: today or tomorrow for a pill; for a shot, the reader's weekday that follows the last one. */
    fun due(today: LocalDate): LocalDate {
        val plan = plan ?: return today
        if (plan.daily) return if (taken(today) != null) today.plusDays(1) else today
        // A shot logged a day or two off still counts for its own week.
        val from = last?.let { LocalDate.parse(it.on).plusDays(4) } ?: LocalDate.parse(plan.since)
        return from.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(plan.weekday)))
    }

    /** The first day the reader has none left for. */
    fun needBy(today: LocalDate): LocalDate? {
        val plan = plan ?: return null
        val left = plan.left ?: return null
        val next = due(today).coerceAtLeast(today)
        return if (plan.daily) next.plusDays(left.toLong()) else next.plusWeeks(left.toLong())
    }

    fun weigh(day: LocalDate, pounds: Double) =
        copy(weights = (weights.filterNot { it.on == day.toString() } + Weighed(day.toString(), pounds)).sortedBy { it.on })

    companion object { private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US) }
}

/** Where shots go, by the medicines' own instructions for use. */
val sites = listOf("Stomach, left", "Stomach, right", "Thigh, left", "Thigh, right", "Upper arm, left", "Upper arm, right")

/** The site used longest ago, or never. */
fun Record.nextSite(): String = sites.minByOrNull { site -> taken.lastOrNull { it.site == site }?.on.orEmpty() } ?: sites.first()

/** The record on the phone, read by the app and by its reminder. */
object TrackStore {
    private val json = Json { ignoreUnknownKeys = true }
    private fun store(context: Context) = context.getSharedPreferences("reader", Context.MODE_PRIVATE)
    fun read(context: Context): Record =
        store(context).getString("record", null)?.let { runCatching { json.decodeFromString<Record>(it) }.getOrNull() } ?: Record()
    fun write(context: Context, record: Record) = store(context).edit { putString("record", json.encodeToString(record)) }
}

/** When the next reminder comes: the next such time of day, on the shot's weekday where it is weekly. */
fun Plan.nextReminder(now: ZonedDateTime): ZonedDateTime {
    var day = now.toLocalDate()
    while (true) {
        val at = day.atTime(LocalTime.parse(time)).atZone(now.zone)
        if (at.isAfter(now) && (daily || day.dayOfWeek.value == weekday)) return at
        day = day.plusDays(1)
    }
}

private val clockWords = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
private val shortDay = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)

/** "08:00" as "8:00 AM". */
fun timeWords(time: String): String = LocalTime.parse(time).format(clockWords)

/** "today", "tomorrow", "Friday, Jan 2". */
fun LocalDate.near(today: LocalDate): String = when (this) {
    today -> "today"
    today.plusDays(1) -> "tomorrow"
    else -> format(shortDay)
}

fun weekdayWords(day: Int): String = DayOfWeek.of(day).getDisplayName(TextStyle.FULL, Locale.US)

/** "182.4 lb", "180 lb". */
fun poundWords(pounds: Double): String = (if (pounds % 1.0 == 0.0) pounds.toInt().toString() else String.format(Locale.US, "%.1f", pounds)) + " lb"
