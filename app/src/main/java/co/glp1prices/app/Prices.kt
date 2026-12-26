package co.glp1prices.app

enum class Order(val words: String) { Best("Best options"), Lowest("Lowest price") }

/** One provider in a list: the price that stands for it, and how many more it has here. */
data class SellerLine(val offer: Offer, val more: Int)

data class DoseLine(val offer: Offer, val price: String)

/** One offer at one strength: its key ("tablet|5.5 mg"), its words and its price. */
data class AtDose(val key: String, val words: String, val price: String)

private fun DoseStep.at(offer: Offer) = prices.firstOrNull { it.offer == offer.id }?.let { AtDose(key, words, it.price) }

/** Lists over one feed. The feed is in the site's own order already. */
class Prices(val feed: Feed) {
    private val byId = feed.offers.associateBy { it.id }

    fun medicine(id: String) = feed.medicines.firstOrNull { it.id == id }
    fun offer(id: String) = byId[id]
    fun offers(medicine: String, choice: Choice) = feed.offers.filter { it.medicine == medicine && choice.keeps(it) }

    /** One line per provider, so one pharmacy's pens and vials never fill the screen. */
    fun lines(medicine: String, choice: Choice, order: Order): List<SellerLine> {
        val offers = offers(medicine, choice).let { if (order == Order.Lowest) lowestFirst(it) else it }
        val counts = offers.groupingBy { it.seller }.eachCount()
        return offers.distinctBy { it.seller }.map { SellerLine(it, counts.getValue(it.seller) - 1) }
    }

    /** The strengths of a medicine that at least one listed provider prices, injections before pills, lowest strength first. */
    fun doses(medicine: String, choice: Choice): List<DoseStep> =
        feed.doses.filter { it.medicine == medicine && linesAt(it, choice).isNotEmpty() }

    /** Who publishes a price for a strength, lowest first, one line per provider. */
    fun linesAt(step: DoseStep, choice: Choice): List<DoseLine> =
        step.prices.mapNotNull { price -> byId[price.offer]?.takeIf(choice::keeps)?.let { DoseLine(it, price.price) } }.distinctBy { it.offer.seller }

    /** What each strength costs at one provider's offer. */
    fun ladder(offer: Offer): List<Pair<String, String>> =
        feed.doses.filter { it.medicine == offer.medicine && it.form == offer.form }.mapNotNull { step -> step.prices.firstOrNull { it.offer == offer.id }?.let { step.dose to it.price } }

    /** What an offer costs at the strength the reader has open: the strength's words and its price, or null where the offer has none for it. */
    fun at(offer: Offer, dose: String?, choice: Choice): AtDose? {
        val steps = doses(offer.medicine, choice)
        val step = steps.firstOrNull { it.key == dose } ?: steps.firstOrNull() ?: return null
        return step.at(offer)
    }

    /** What an offer costs at the strength the reader takes, or null where it has no price for it. */
    fun at(offer: Offer, plan: Plan): AtDose? {
        val step = feed.doses.firstOrNull { it.medicine == offer.medicine && it.form == offer.form && it.form == plan.form && it.medicine == plan.medicine && it.dose == plan.dose } ?: return null
        return step.at(offer)
    }

    /** The same provider's other prices for this medicine. */
    fun others(offer: Offer) = lowestFirst(feed.offers.filter { it.medicine == offer.medicine && it.seller == offer.seller && it.id != offer.id })

    companion object {
        fun lowestFirst(offers: List<Offer>) = offers.sortedBy { it.cost ?: Double.MAX_VALUE }
    }
}
