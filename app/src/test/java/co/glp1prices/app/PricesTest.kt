package co.glp1prices.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PricesTest {
    private val text = File("src/main/assets/feed.json").readText()
    private val prices = Prices(checkNotNull(Feed.read(text)))
    private val all = Choice()

    @Test fun listsBrandNameMedicinesOnly() {
        assertTrue(prices.feed.medicines.map { it.id }.containsAll(listOf("zepbound", "wegovy", "ozempic", "mounjaro", "foundayo")))
        assertTrue("compound" !in text.lowercase())
    }

    @Test fun refusesAFeedItCannotRead() {
        assertNull(Feed.read("<html>"))
        assertNull(Feed.read(text.replaceFirst("\"version\":1", "\"version\":2")))
        assertNull(Feed.read("""{"version":1,"readOn":"2026-12-22","medicines":[],"offers":[]}"""))
        assertNotNull(Feed.read(text.replaceFirst("\"version\":1", "\"version\":1,\"later\":true")))
    }

    @Test fun oneLinePerProvider() {
        for (medicine in prices.feed.medicines) for (order in Order.entries) {
            val lines = prices.lines(medicine.id, all, order)
            assertEquals(lines.size, lines.map { it.offer.seller }.toSet().size)
            assertEquals(prices.offers(medicine.id, all).size, lines.sumOf { it.more + 1 })
        }
    }

    @Test fun aSellerOpenedFromAStrengthShowsThatStrengthsPrice() {
        for (step in prices.feed.doses) for (line in prices.linesAt(step, all)) {
            assertEquals(AtDose(step.key, step.words, line.price), prices.at(line.offer, step.key, all))
        }
    }

    @Test fun lowestIsLowestFirst() {
        for (medicine in prices.feed.medicines) {
            val costs = prices.lines(medicine.id, all, Order.Lowest).mapNotNull { it.offer.cost }
            assertEquals(costs.sorted(), costs)
        }
    }

    @Test fun everyDoseHasProviders() {
        val steps = prices.doses("zepbound", all)
        assertEquals(listOf("2.5 mg", "5 mg", "7.5 mg", "10 mg", "12.5 mg", "15 mg"), steps.map { it.dose })
        for (step in prices.feed.doses) assertTrue(prices.linesAt(step, all).isNotEmpty())
        assertTrue(prices.doses("wegovy", Choice(form = Form.Pill)).all { it.form == "tablet" })
    }

    @Test fun filtersKeepWhatTheySay() {
        val out = prices.feed.offers.first { it.notIn.isNotEmpty() }
        assertTrue(prices.offers(out.medicine, Choice(state = out.notIn.first())).none { it.id == out.id })
        assertTrue(prices.offers("wegovy", Choice(form = Form.Pill)).all { it.form == "tablet" })
        assertTrue(prices.offers("wegovy", Choice(place = Place.Clinic)).all { it.isClinic })
        assertTrue(prices.offers("wegovy", Choice(place = Place.Pharmacy)).none { it.isClinic })
        assertEquals("Not available in ${out.notIn.map(States::name).inWords()}.", serves(out, null))
    }

    @Test fun everyRowHasWhatItShows() {
        val dollars = Regex("\\$\\d")
        for (offer in prices.feed.offers) {
            assertTrue(offer.id, dollars.containsMatchIn(offer.price))
            assertNotNull(offer.id, prices.medicine(offer.medicine))
            assertTrue(offer.id, dayWords(offer.readOn).matches(Regex("[A-Z][a-z]{2} \\d{1,2}, 202\\d")))
        }
    }

    @Test fun words() {
        assertEquals("Dec 21, 2026", dayWords("2026-12-21"))
        assertEquals("From $299 a month", "from $299 a month".sentenceStart())
        assertEquals("Ohio, pill, online clinic", Choice("OH", Form.Pill, Place.Clinic).words)
        assertEquals("Florida, Iowa and Ohio", listOf("Florida", "Iowa", "Ohio").inWords())
    }

    @Test fun savedPriceSaysWhichWayItWent() {
        val now = prices.feed.offers.first { it.cost != null }
        fun was(price: String, cost: Double) = SavedPrice(now.copy(price = price, cost = cost), "2026-12-01")
        assertEquals("Down from $9,999 a month on Dec 1, 2026", change(was("from $9,999 a month", 9999.0), now))
        assertEquals("Up from $1 a month on Dec 1, 2026", change(was("$1 a month", 1.0), now))
        assertEquals("Same price as on Dec 1, 2026, when you saved it", change(SavedPrice(now, "2026-12-01"), now))
        assertEquals("No longer listed. Saved Dec 1, 2026", change(SavedPrice(now, "2026-12-01"), null))
    }
}
