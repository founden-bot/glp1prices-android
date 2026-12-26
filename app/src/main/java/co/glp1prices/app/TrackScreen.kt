package co.glp1prices.app

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** What the reader can take, as "medicine|form", pills first. "other" is any GLP-1 not in the list: it is logged and has no prices here. */
private fun products(model: AppModel, form: String): List<Pair<String, String>> =
    model.prices.feed.doses.filter { it.form == form }.map { it.medicine }.distinct()
        .sortedBy { listOf("foundayo", "zepbound", "wegovy", "ozempic", "mounjaro").indexOf(it).let { at -> if (at < 0) 9 else at } }
        .map { "$it|$form" to (model.prices.medicine(it)?.name ?: it) + if (form == "tablet") " pill" else "" } +
        ("other|$form" to if (form == "tablet") "Another pill" else "Another shot")

private fun planWords(model: AppModel, plan: Plan): String {
    val name = model.prices.medicine(plan.medicine)?.name
    return listOfNotNull(if (name == null) "GLP-1 ${plan.thing}" else "$name ${plan.thing}", plan.dose).joinToString(", ")
}

@Composable
fun TrackScreen(model: AppModel) {
    var changing by rememberSaveable { mutableStateOf(false) }
    val plan = model.record.plan
    if (plan == null || changing) SetupScreen(model, plan) { changing = false } else DayScreen(model, plan) { changing = true }
}

/** What do you take, at which strength, and on which day. */
@Composable
private fun SetupScreen(model: AppModel, plan: Plan?, close: () -> Unit) {
    var what by rememberSaveable { mutableStateOf(plan?.let { "${it.medicine}|${it.form}" }) }
    var dose by rememberSaveable { mutableStateOf(plan?.dose) }
    var weekday by rememberSaveable { mutableStateOf(plan?.weekday ?: LocalDate.now().dayOfWeek.value) }
    val medicine = what?.substringBefore('|')
    val form = what?.substringAfter('|')
    val pick = { key: String -> if (key != what) { what = key; dose = null } }
    BackHandler(enabled = plan != null, onBack = close)
    Screen(if (plan == null) "GLP-1 tracker" else "What you take", model, back = if (plan == null) null else close) {
        if (plan == null) item("intro") {
            CardRow {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Track your GLP-1 pill or weekly shot, and see what the next refill costs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Soft("Free, with no account. What you log stays on this phone.")
                }
            }
        }
        item("pills") { SectionTitle("A pill every day"); Picks(products(model, "tablet"), what, pick) }
        item("shots") { SectionTitle("A shot every week"); Picks(products(model, "injection"), what, pick) }
        val steps = model.prices.feed.doses.filter { it.medicine == medicine && it.form == form }
        if (steps.isNotEmpty()) item("dose") {
            SectionTitle("Your dose now")
            Picks(steps.map { it.dose to it.dose }, dose) { dose = if (dose == it) null else it }
        }
        if (form == "injection") item("day") {
            SectionTitle("Your shot day")
            Picks((1..7).map { it.toString() to weekdayWords(it) }, weekday.toString()) { weekday = it.toInt() }
        }
        item("start") {
            Button(
                onClick = {
                    model.follow(checkNotNull(medicine), checkNotNull(form), dose, weekday)
                    close()
                },
                enabled = what != null,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 22.dp),
                contentPadding = PaddingValues(vertical = 15.dp),
            ) { Text(if (plan == null) "Start tracking" else "Save", style = MaterialTheme.typography.titleMedium) }
            Note("Your prescriber sets the medicine and the dose. You can change both here when they do.")
            if (plan != null) TextButton(onClick = { model.forget(); close() }, Modifier.padding(start = 8.dp, top = 8.dp)) { Text("Delete everything I logged") }
        }
    }
}

/** Choices that wrap over lines, one of them chosen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Picks(options: List<Pair<String, String>>, selected: String?, choose: (String) -> Unit) =
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (key, words) ->
            val on = key == selected
            Surface(
                modifier = Modifier.clip(CircleShape).selectable(selected = on, role = Role.RadioButton, onClick = { choose(key) }),
                shape = CircleShape,
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
                contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            ) {
                Text(words, Modifier.padding(horizontal = 16.dp, vertical = 11.dp), style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }

@Composable
private fun DayScreen(model: AppModel, plan: Plan, change: () -> Unit) {
    val record = model.record
    val today = LocalDate.now()
    var weighing by remember { mutableStateOf(false) }
    Screen("GLP-1 tracker", model, actions = { TextButton(onClick = change) { Text("Change") } }) {
        item("today") { TodayCard(model, record, plan, today) }
        item("weeks") { SectionTitle("Last four weeks"); Weeks(record, plan, today, model) }
        item("supply") { SectionTitle("Your next refill"); SupplyCard(model, record, plan, today) }
        refillPrices(model, plan)
        item("weight") { SectionTitle("Weight"); WeightCard(record) { weighing = true } }
        item("foot") {
            Column(Modifier.padding(top = 4.dp)) {
                Note("Take it as your prescriber and its label say. Missed one? The label says what to do, and so does your pharmacist.")
                Note(Brand.PARTNER_LINE)
            }
        }
    }
    if (weighing) WeightDialog(record.weights.lastOrNull(), close = { weighing = false }) { model.record = model.record.weigh(LocalDate.now(), it); weighing = false }
}

@Composable
private fun TodayCard(model: AppModel, record: Record, plan: Plan, today: LocalDate) {
    val done = record.taken(today)
    val due = record.due(today)
    var site by rememberSaveable(record.taken.size) { mutableStateOf(record.nextSite()) }
    CardRow(last = false) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Soft(planWords(model, plan))
            Text(
                when {
                    done != null -> "Taken today" + (done.at?.let { " at ${timeWords(it)}" } ?: "")
                    plan.daily -> "Today's pill"
                    due.isBefore(today) -> "Your shot was due ${due.near(today)}"
                    else -> "Next shot ${due.near(today)}"
                },
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
            )
            if (!plan.daily) record.last?.let { last -> Soft("Last one ${dayWords(last.on)}" + (last.site?.let { ", ${it.lowercase()}" } ?: "")) }
            if (done != null) {
                TextButton(onClick = { model.record = model.record.unlog(today) }, contentPadding = PaddingValues(0.dp)) { Text("Undo") }
            } else {
                if (!plan.daily) {
                    Text("Where", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall)
                    SitePicks(site) { site = it }
                }
                Button(
                    onClick = { model.record = model.record.log(today, LocalTime.now(), if (plan.daily) null else site) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                ) { Text(if (plan.daily) "I took it" else "I took my shot", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
    ReminderRow(model, plan)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SitePicks(selected: String, choose: (String) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sites.forEach { site ->
            val on = site == selected
            Surface(
                modifier = Modifier.clip(CircleShape).selectable(selected = on, role = Role.RadioButton, onClick = { choose(site) }),
                shape = CircleShape,
                color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            ) { Text(site, Modifier.padding(horizontal = 13.dp, vertical = 9.dp), style = MaterialTheme.typography.labelLarge) }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderRow(model: AppModel, plan: Plan) {
    val context = LocalContext.current
    var clock by remember { mutableStateOf(false) }
    var blocked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes -> if (yes) model.remind(true) else blocked = true }
    CardRow(first = false) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(enabled = plan.remind) { clock = true }) {
                Text(if (plan.remind) "Reminder around ${timeWords(plan.time)}" else "Remind me", style = MaterialTheme.typography.bodyLarge)
                Soft(if (plan.remind) "Tap to change the time" else "Names no medicine on your lock screen")
            }
            Switch(
                checked = plan.remind,
                onCheckedChange = { on -> if (!on || Reminders.allowed(context)) model.remind(on) else ask.launch(Manifest.permission.POST_NOTIFICATIONS) },
                modifier = Modifier.semantics { contentDescription = "Reminder" },
            )
        }
    }
    if (blocked) AlertDialog(
        onDismissRequest = { blocked = false },
        title = { Text("Notifications are off") },
        text = { Text("To be reminded, allow notifications for this app in your phone's settings.") },
        confirmButton = { TextButton(onClick = { blocked = false }) { Text("OK") } },
    )
    if (clock) {
        val at = LocalTime.parse(plan.time)
        val state = rememberTimePickerState(initialHour = at.hour, initialMinute = at.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { clock = false },
            title = { Text("Reminder time") },
            text = { TimeInput(state) },
            confirmButton = { TextButton(onClick = { model.remindAt(String.format(Locale.US, "%02d:%02d", state.hour, state.minute)); clock = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { clock = false }) { Text("Cancel") } },
        )
    }
}

/** Four weeks of days, Monday first. A tap on a past day logs it or takes it back. */
@Composable
private fun Weeks(record: Record, plan: Plan, today: LocalDate, model: AppModel) = CardRow {
    val first = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(3)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Soft(it) } }
        }
        repeat(4) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { at ->
                    val day = first.plusDays(week * 7L + at)
                    val on = record.taken(day) != null
                    val future = day.isAfter(today)
                    val press = { model.record = if (on) model.record.unlog(day) else model.record.log(day, if (day == today) LocalTime.now() else null) }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .then(if (day == today && !on) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                .then(if (future) Modifier else Modifier.clickable(onClick = press))
                                .clearAndSetSemantics {
                                    if (!future) {
                                        contentDescription = "${dayWords(day.toString())}, ${if (on) "taken" else "not logged"}"
                                        onClick(if (on) "Take back" else "Log a ${plan.thing}") { press(); true }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                day.dayOfMonth.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    on -> MaterialTheme.colorScheme.onPrimary
                                    future -> MaterialTheme.colorScheme.outline
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }
        }
        Soft("Tap a day to log it or take it back.")
    }
}

@Composable
private fun SupplyCard(model: AppModel, record: Record, plan: Plan, today: LocalDate) = CardRow {
    val left = plan.left
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (left == null) {
            Text("How many ${plan.things} do you have?", style = MaterialTheme.typography.titleMedium)
            Soft("Say it once and see the day you need more. Each ${plan.thing} you log counts it down.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { model.supply(plan.refill) }) { Text("A full ${plan.refill}") }
                FilledTonalButton(onClick = { model.supply(plan.refill / 2) }) { Text("${plan.refill / 2}") }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$left ${if (left == 1) plan.thing else plan.things} left", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    record.needBy(today)?.let { Soft(if (left == 0) "You need more ${it.near(today)}" else "You need more by ${it.near(today)}") }
                }
                TextButton(onClick = { model.supply((left - 1).coerceAtLeast(0)) }) { Text("-1", Modifier.semantics { contentDescription = "One fewer" }) }
                TextButton(onClick = { model.supply(left + 1) }) { Text("+1", Modifier.semantics { contentDescription = "One more" }) }
            }
            FilledTonalButton(onClick = { model.supply(left + plan.refill) }) { Text("I got ${plan.refill} more") }
        }
    }
}

/** What this medicine costs at the reader's dose: the lowest where they bring a prescription, and the first clinics that prescribe it too. */
private fun androidx.compose.foundation.lazy.LazyListScope.refillPrices(model: AppModel, plan: Plan) {
    val prices = model.prices
    val medicine = prices.medicine(plan.medicine) ?: return
    val here = Choice(state = model.choice.state, form = if (plan.daily) Form.Pill else Form.Pen)
    val step = prices.feed.doses.firstOrNull { it.medicine == plan.medicine && it.form == plan.form && it.dose == plan.dose }
    val own = if (step != null) prices.linesAt(step, here).filterNot { it.offer.isClinic } else
        prices.lines(plan.medicine, here, Order.Lowest).filterNot { it.offer.isClinic }.map { DoseLine(it.offer, it.offer.price) }
    val clinics = prices.lines(plan.medicine, here, Order.Best).filter { it.offer.isClinic }
        .map { line -> DoseLine(line.offer, step?.prices?.firstOrNull { it.offer == line.offer.id }?.price ?: line.offer.price) }
    val at = "${medicine.name} ${plan.thing}" + (step?.let { " ${it.dose}" } ?: "")
    if (own.isNotEmpty()) {
        item("own") { SectionTitle("$at, with your prescription") }
        cardRows(own.take(2), { "own-${it.offer.id}" }, onClick = { model.show(it.offer) }) { OfferRow(it.offer, price = it.price) }
    }
    if (clinics.isNotEmpty()) {
        item("clinics") { SectionTitle("$at, prescribed online") }
        cardRows(clinics.take(3), { "clinic-${it.offer.id}" }, onClick = { model.show(it.offer) }) { OfferRow(it.offer, price = it.price) }
    }
    if (own.isNotEmpty() || clinics.isNotEmpty()) item("all") {
        TextButton(
            onClick = {
                model.medicine = plan.medicine
                model.choice = here
                if (step != null) { model.dose = step.key; model.open[Tab.Doses] = emptyList(); model.tab = Tab.Doses } else { model.open[Tab.Compare] = emptyList(); model.tab = Tab.Compare }
            },
            modifier = Modifier.padding(start = 8.dp, top = 4.dp),
        ) { Text("See every price") }
    }
}

@Composable
private fun WeightCard(record: Record, add: () -> Unit) = CardRow {
    val weights = record.weights
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val last = weights.lastOrNull()
                Text(last?.let { poundWords(it.pounds) } ?: "Not logged yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (last != null && weights.size > 1) {
                    val since = last.pounds - weights.first().pounds
                    val day = dayWords(weights.first().on)
                    Soft(when { since < 0 -> "${poundWords(-since)} less than on $day"; since > 0 -> "${poundWords(since)} more than on $day"; else -> "The same as on $day" })
                } else if (last != null) Soft(dayWords(last.on))
            }
            FilledTonalButton(onClick = add) { Text("Log weight") }
        }
        if (weights.size > 1) WeightLine(weights)
    }
}

@Composable
private fun WeightLine(weights: List<Weighed>) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(96.dp).padding(vertical = 8.dp, horizontal = 4.dp).clearAndSetSemantics {}) {
        val days = weights.map { LocalDate.parse(it.on).toEpochDay() }
        val low = weights.minOf { it.pounds }
        val span = (weights.maxOf { it.pounds } - low).coerceAtLeast(1.0)
        val wide = (days.last() - days.first()).coerceAtLeast(1)
        val points = weights.mapIndexed { i, w ->
            Offset(size.width * (days[i] - days.first()) / wide, (size.height * (1 - (w.pounds - low) / span)).toFloat())
        }
        points.zipWithNext { a, b -> drawLine(color, a, b, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round) }
        points.forEach { drawCircle(color, 4.dp.toPx(), it) }
    }
}

@Composable
private fun WeightDialog(last: Weighed?, close: () -> Unit, save: (Double) -> Unit) {
    var words by remember { mutableStateOf("") }
    val pounds = words.replace(',', '.').toDoubleOrNull()?.takeIf { it in 50.0..900.0 }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Weight today") },
        text = {
            OutlinedTextField(
                value = words, onValueChange = { words = it.take(6) }, singleLine = true, label = { Text("Pounds") },
                placeholder = last?.let { { Text(poundWords(it.pounds).removeSuffix(" lb")) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = { TextButton(onClick = { pounds?.let(save) }, enabled = pounds != null) { Text("Save weight") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
    )
}
