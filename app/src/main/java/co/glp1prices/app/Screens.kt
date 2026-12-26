package co.glp1prices.app

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun CompareScreen(model: AppModel) {
    val prices = model.prices
    val medicine = prices.medicine(model.medicine) ?: prices.feed.medicines.first()
    val lines = prices.lines(medicine.id, model.choice, model.order)
    Screen("GLP-1 prices", model, actions = { FilterButton(model) }) {
        item("chips") { MedicineChips(model, medicine) }
        item("about") { Note(medicine.about) }
        item("order") { Segments(Order.entries, model.order, { it.words }, Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) { model.order = it } }
        item("choice") { ChoiceLine(model) }
        if (lines.isEmpty()) nothing() else {
            item("count") { SectionTitle(if (lines.size == 1) "1 provider" else "${lines.size} providers") }
            cardRows(lines, { it.offer.id }, onClick = { model.show(it.offer) }) { OfferRow(it.offer, it.more) }
        }
        item("foot") {
            Column(Modifier.padding(top = 4.dp)) {
                Note("Brand-name, FDA-approved medicines only, at the price for people paying cash. Each price was read on the provider's own page, and its day is on it.")
                Note(Brand.PARTNER_LINE)
            }
        }
    }
}

@Composable
private fun MedicineChips(model: AppModel, medicine: Medicine) =
    Chips(model.prices.feed.medicines.map { it.id to it.name }, medicine.id) { model.medicine = it; model.dose = null }

private fun LazyListScope.nothing() = item("nothing") {
    Column(Modifier.padding(top = 14.dp)) {
        CardRow {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("No provider fits this search", style = MaterialTheme.typography.titleMedium)
                Soft("Clear a filter to see the ones it leaves out.")
            }
        }
    }
}

/** One price at one provider: what it is, what it comes to, who it serves, and the way to its page. */
@Composable
fun OfferScreen(model: AppModel, offer: Offer) {
    val context = LocalContext.current
    val prices = model.prices
    val saved = model.isSaved(offer)
    // Opened from a strength, the screen leads with that strength's price, the one the reader pressed.
    val atDose = when (model.tab) {
        Tab.Doses -> prices.at(offer, model.dose, model.choice)
        Tab.Track -> model.record.plan?.let { prices.at(offer, it) }
        else -> null
    }
    Screen(
        offer.sellerName, model, back = model::back,
        actions = {
            IconButton(onClick = { model.toggle(offer) }) {
                Icon(painterResource(if (saved) R.drawable.ic_bookmark_fill else R.drawable.ic_bookmark), if (saved) "Saved" else "Save")
            }
        },
    ) {
        item("who") {
            CardRow(last = false) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    SellerMark(offer.seller, offer.sellerName, 52.dp)
                    Column {
                        Text(offer.sellerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Soft(offer.product)
                    }
                }
            }
            CardRow(first = false) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    atDose?.let { Text("At ${it.words}", style = MaterialTheme.typography.bodyLarge) }
                    Text((atDose?.price ?: offer.price).sentenceStart(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    if (atDose == null) offer.monthWords?.let { Text(it.sentenceStart(), style = MaterialTheme.typography.bodyLarge) }
                    offer.terms?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    Soft("Read on the provider's page ${dayWords(offer.readOn)}")
                }
            }
        }
        item("go") {
            Button(
                onClick = { context.browse(Brand.page(offer, atDose?.key)) },
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                contentPadding = PaddingValues(vertical = 15.dp),
            ) { Text("See this price", style = MaterialTheme.typography.titleMedium) }
            Note("Opens ${offer.sellerName}'s prices on glp1prices.co. Prices can change, so check the total before you pay.")
        }
        val ladder = prices.ladder(offer)
        if (ladder.size > 1) item("ladder") {
            SectionTitle("Price at each dose")
            ladder.forEachIndexed { i, (dose, price) ->
                CardRow(first = i == 0, last = i == ladder.lastIndex) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(dose, Modifier.weight(1f))
                        Text(price.sentenceStart(), Modifier.weight(2f), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
                    }
                }
            }
        }
        item("what") {
            SectionTitle("Good to know")
            CardRow {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    offer.year?.let { Text("${it.sentenceStart()} if the price stays the same.") }
                    Text(
                        if (offer.isClinic) "An online clinic. A licensed clinician reviews you and decides whether to prescribe."
                        else "You need a prescription, from your own doctor or an online visit.",
                    )
                    Text(serves(offer, model.choice.state))
                    prices.medicine(offer.medicine)?.let { Text(it.about) }
                }
            }
            Note(warning(prices.medicine(offer.medicine)?.name ?: offer.product))
        }
        val others = prices.others(offer)
        if (others.isNotEmpty()) {
            item("more") { SectionTitle("More at ${offer.sellerName}") }
            cardRows(others, { it.id }, inset = 16.dp, onClick = model::show) { other ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(other.price.sentenceStart(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(other.product, style = MaterialTheme.typography.bodyMedium)
                    other.terms?.let { Soft(it) }
                }
            }
        }
    }
}

private fun warning(name: String) =
    "$name's FDA label carries a boxed warning about thyroid C-cell tumors. Not for people who have had medullary thyroid carcinoma, or whose family has, or who have MEN 2."

fun serves(offer: Offer, state: String?): String = when {
    state != null && !offer.statesUnknown && state in offer.unstated -> "It does not say whether it serves ${States.name(state)}. Check before you order."
    state != null && !offer.statesUnknown && state !in offer.notIn -> "It says it serves ${States.name(state)}."
    offer.statesUnknown -> "It does not list the states it serves. Check yours before you order."
    offer.notIn.isNotEmpty() -> "Not available in ${offer.notIn.map(States::name).inWords()}."
    offer.unstated.isEmpty() -> "It says it serves every state."
    else -> "Available in most states. Set yours in Filter to check it."
}

/** What one strength costs at every provider that publishes a price for it. */
@Composable
fun DosesScreen(model: AppModel) {
    val prices = model.prices
    val medicine = prices.medicine(model.medicine) ?: prices.feed.medicines.first()
    val steps = prices.doses(medicine.id, model.choice)
    val step = steps.firstOrNull { it.key == model.dose } ?: steps.firstOrNull()
    Screen("Price by dose", model, actions = { FilterButton(model) }) {
        item("chips") { MedicineChips(model, medicine) }
        if (step == null) {
            item("choice") { ChoiceLine(model) }
            nothing()
            return@Screen
        }
        item("doses") {
            Column(Modifier.padding(top = 12.dp)) {
                Chips(steps.map { it.key to it.words }, step.key) { model.dose = it }
                Note("Your prescriber sets the dose, and it often rises over the first months. This shows what each one costs.")
            }
        }
        item("choice") { ChoiceLine(model) }
        val lines = prices.linesAt(step, model.choice)
        item("title") { SectionTitle("${medicine.name} ${step.words}, lowest first") }
        cardRows(lines, { it.offer.id }, onClick = { model.show(it.offer) }) { OfferRow(it.offer, price = it.price) }
        item("note") { Note("Only providers that publish a price for this dose. Others show it once a clinician has set yours.") }
    }
}

val DoseStep.key get() = "$form|$dose"
val DoseStep.words get() = if (form == "tablet") "$dose pill" else dose

@Composable
fun SavedScreen(model: AppModel) {
    var editing by remember { mutableStateOf<SavedPrice?>(null) }
    Screen("Saved", model) {
        if (model.saved.isEmpty()) item("empty") {
            CardRow {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Keep an eye on a price", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Soft("Save one and see here whether it went up or down. Add your refill date and your phone reminds you, without naming the medicine.")
                    Button(onClick = { model.tab = Tab.Compare }) { Text("Browse prices") }
                }
            }
        }
        model.saved.forEach { saved ->
            item(saved.offer.id) {
                val now = model.prices.offer(saved.offer.id)
                Column(Modifier.padding(bottom = 14.dp)) {
                    CardRow(last = false, onClick = if (now != null) ({ model.show(now) }) else null) { OfferRow(now ?: saved.offer, note = change(saved, now)) }
                    CardRow(first = false) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { editing = saved }, contentPadding = PaddingValues(0.dp)) {
                                Icon(painterResource(R.drawable.ic_notifications), null, Modifier.padding(end = 8.dp).size(20.dp))
                                Text(saved.refillOn?.let { "Refill due ${dayWords(it)}" } ?: "Add a refill reminder")
                            }
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { model.remove(saved.offer.id) }) { Icon(painterResource(R.drawable.ic_delete), "Remove ${saved.offer.sellerName}") }
                            }
                        }
                    }
                }
            }
        }
        if (model.saved.isNotEmpty()) item("stay") { Note("Saved prices and dates stay on this phone.") }
    }
    editing?.let { saved -> RefillDialog(model, saved) { editing = null } }
}

fun change(saved: SavedPrice, now: Offer?): String {
    val day = dayWords(saved.savedOn)
    if (now == null) return "No longer listed. Saved $day"
    if (now.price == saved.offer.price) return "Same price as on $day, when you saved it"
    val was = saved.offer.cost
    val cost = now.cost
    if (was == null || cost == null || was == cost) return "Was ${saved.offer.price} on $day"
    return "${if (cost < was) "Down" else "Up"} from ${saved.offer.price.removePrefix("from ")} on $day"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefillDialog(model: AppModel, saved: SavedPrice, close: () -> Unit) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var blocked by remember { mutableStateOf(false) }
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = (saved.refillOn?.let(LocalDate::parse) ?: today.plusDays(30)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        yearRange = today.year..today.year + 1,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = !day(utcTimeMillis).isBefore(today)
        },
    )
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes -> if (yes) close() else blocked = true }
    if (blocked) {
        AlertDialog(
            onDismissRequest = close,
            title = { Text("Notifications are off") },
            text = { Text("The date is saved. To be reminded, allow notifications for this app in your phone's settings.") },
            confirmButton = { TextButton(onClick = close) { Text("OK") } },
        )
        return
    }
    DatePickerDialog(
        onDismissRequest = close,
        confirmButton = {
            TextButton(
                enabled = picker.selectedDateMillis != null,
                onClick = {
                    model.setRefill(saved.offer.id, day(picker.selectedDateMillis ?: return@TextButton))
                    if (Reminders.allowed(context)) close() else ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
            ) { Text("Save") }
        },
        dismissButton = {
            if (saved.refillOn != null) TextButton(onClick = { model.setRefill(saved.offer.id, null); close() }) { Text("Remove") }
            TextButton(onClick = close) { Text("Cancel") }
        },
    ) {
        DatePicker(
            state = picker,
            showModeToggle = false,
            title = {
                Text(
                    "Reminds you five days before and on the day, at 10 in the morning. It names no medicine and no provider.",
                    Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
        )
    }
}

private fun day(utcMillis: Long): LocalDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
fun AboutScreen(model: AppModel) {
    val context = LocalContext.current
    Screen("About", model) {
        item("intro") { CardRow { Text("A log for your GLP-1 pill or weekly shot, and what US pharmacies and online clinics charge for brand-name GLP-1 medicines when you pay cash, side by side and kept current.") } }
        item("before") {
            SectionTitle("Before you order")
            CardRow(last = false) { Text("Talk to a doctor or pharmacist first. This app keeps your own log and compares prices. It does not say which medicine or dose suits you, or when to take it.") }
            CardRow(first = false, last = false) { Text("The FDA labels of these medicines carry a boxed warning about thyroid C-cell tumors. They are not for people who have had medullary thyroid carcinoma, or whose family has, or who have MEN 2 (multiple endocrine neoplasia type 2).") }
            CardRow(first = false) { Text("Nausea, diarrhea, vomiting, constipation and stomach pain are among the most common side effects on the labels.") }
        }
        item("source") {
            SectionTitle("Where the prices come from")
            CardRow(last = false) { Text("Each price is read on the provider's own page and carries the day it was read. The app reads the current list whenever you are connected.") }
            CardRow(first = false, last = false) { Text("Only FDA-approved, brand-name medicines are listed. Each one needs a prescription.") }
            CardRow(first = false, last = false) { Text("Lowest price puts every price on the same 30 days, since some buy 28 days and others 30.") }
            CardRow(first = false) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Newest price"); Soft(dayWords(model.prices.feed.readOn)) }
            }
        }
        item("who") {
            SectionTitle("Who we are")
            CardRow(last = false) { Text("GLP1Prices.co is an independent price index. It is not a clinic, a pharmacy or a medical provider, and sells nothing itself. This app is not a medical device and does not diagnose, treat, cure or prevent any medical condition.") }
            CardRow(first = false, onClick = { context.write() }) { Accent(Brand.EMAIL) }
        }
        item("privacy") {
            SectionTitle("Privacy")
            CardRow(last = false) { Text("No account, no ads and no tracking in this app. What you log (your medicine, dose, days, supply and weight), the state you choose, the prices you save and your refill dates stay on this phone. Deleting the app deletes them.") }
            CardRow(first = false, onClick = { context.browse(Brand.privacy) }) { Accent("Privacy policy") }
        }
    }
}

@Composable
private fun Accent(words: String) = Text(words, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
