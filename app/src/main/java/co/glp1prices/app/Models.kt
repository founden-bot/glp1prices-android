package co.glp1prices.app

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What glp1prices.co's public feed says (https://glp1prices.co/api/v1/app): FDA-approved brands only. The app carries a copy and reads the current one. */
@Serializable
data class Feed(val version: Int, val readOn: String, val medicines: List<Medicine>, val offers: List<Offer>, val doses: List<DoseStep> = emptyList()) {
    companion object {
        const val KNOWN = 1
        private val json = Json { ignoreUnknownKeys = true }

        /** The feed when it is one this app can read, else null. */
        fun read(text: String): Feed? =
            runCatching { json.decodeFromString<Feed>(text) }.getOrNull()?.takeIf { it.version == KNOWN && it.offers.size > 50 && it.medicines.isNotEmpty() }
    }
}

@Serializable
data class Medicine(val id: String, val name: String, val maker: String, val ingredient: String, val about: String)

/** What one strength costs at the providers that publish a price for it, lowest first. */
@Serializable
data class DoseStep(val medicine: String, val form: String, val dose: String, val prices: List<DosePrice>)

@Serializable
data class DosePrice(val offer: String, val price: String)

@Serializable
data class Offer(
    val id: String,
    val medicine: String,
    val seller: String,
    val sellerName: String,
    val product: String,
    val form: String,
    val price: String,
    val monthWords: String? = null,
    val month: Double? = null,
    val cost: Double? = null,
    val year: String? = null,
    val plan: String? = null,
    val facts: String? = null,
    val fee: String? = null,
    val where: String,
    val notIn: List<String> = emptyList(),
    val unstated: List<String> = emptyList(),
    val statesUnknown: Boolean = false,
    val readOn: String,
) {
    val isClinic get() = where == "clinic"
    val whereWords
        get() = when (where) {
            "clinic" -> "Online clinic"
            "maker" -> "The maker"
            else -> "Pharmacy"
        }

    /** What the price commits you to: the site's line for it, or its plan and the fee beside it. */
    val terms get() = facts ?: listOfNotNull(plan, fee?.let { "plus $it" }).joinToString(", ").ifEmpty { null }
}

enum class Form(val words: String, val key: String?) { Any("Any", null), Pen("Injection", "injection"), Pill("Pill", "tablet") }
enum class Place(val words: String) { Any("Any"), Clinic("Online clinic"), Pharmacy("Pharmacy") }

/** What the reader is looking for. It stays on the phone. */
@Serializable
data class Choice(val state: String? = null, val form: Form = Form.Any, val place: Place = Place.Any) {
    fun keeps(offer: Offer): Boolean {
        if (state != null && state in offer.notIn) return false
        if (form.key != null && form.key != offer.form) return false
        return place == Place.Any || offer.isClinic == (place == Place.Clinic)
    }

    val isEmpty get() = state == null && form == Form.Any && place == Place.Any

    /** "Ohio, pill, online clinic" */
    val words
        get() = listOfNotNull(
            state?.let(States::name),
            form.takeIf { it != Form.Any }?.words?.lowercase(),
            place.takeIf { it != Place.Any }?.words?.lowercase(),
        ).joinToString(", ")
}

/** A price the reader saved, as it was that day, with an optional refill date (both days as 2026-12-21). */
@Serializable
data class SavedPrice(val offer: Offer, val savedOn: String, val refillOn: String? = null)

object States {
    val all = listOf(
        "AL" to "Alabama", "AK" to "Alaska", "AZ" to "Arizona", "AR" to "Arkansas", "CA" to "California", "CO" to "Colorado", "CT" to "Connecticut",
        "DE" to "Delaware", "DC" to "District of Columbia", "FL" to "Florida", "GA" to "Georgia", "HI" to "Hawaii", "ID" to "Idaho", "IL" to "Illinois",
        "IN" to "Indiana", "IA" to "Iowa", "KS" to "Kansas", "KY" to "Kentucky", "LA" to "Louisiana", "ME" to "Maine", "MD" to "Maryland",
        "MA" to "Massachusetts", "MI" to "Michigan", "MN" to "Minnesota", "MS" to "Mississippi", "MO" to "Missouri", "MT" to "Montana", "NE" to "Nebraska",
        "NV" to "Nevada", "NH" to "New Hampshire", "NJ" to "New Jersey", "NM" to "New Mexico", "NY" to "New York", "NC" to "North Carolina",
        "ND" to "North Dakota", "OH" to "Ohio", "OK" to "Oklahoma", "OR" to "Oregon", "PA" to "Pennsylvania", "PR" to "Puerto Rico", "RI" to "Rhode Island",
        "SC" to "South Carolina", "SD" to "South Dakota", "TN" to "Tennessee", "TX" to "Texas", "UT" to "Utah", "VT" to "Vermont", "VA" to "Virginia",
        "WA" to "Washington", "WV" to "West Virginia", "WI" to "Wisconsin", "WY" to "Wyoming",
    )
    private val names = all.toMap()
    fun name(code: String) = names[code] ?: code
}

/** With its first letter raised: "from $299 a month" as "From $299 a month". */
fun String.sentenceStart() = replaceFirstChar { it.uppercase(Locale.US) }

private val dayFormat = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

/** "2026-12-21" as "Dec 21, 2026". */
fun dayWords(iso: String): String = try { LocalDate.parse(iso).format(dayFormat) } catch (_: DateTimeParseException) { iso }

/** "Florida", "Florida and Iowa", "Florida, Iowa and Ohio". */
fun List<String>.inWords() = if (size < 2) joinToString() else dropLast(1).joinToString() + " and " + last()
