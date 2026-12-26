package co.glp1prices.app

import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackTest {
    private val pill = Plan("foundayo", "tablet", "5.5 mg", since = "2026-12-26", left = 30)
    private val shot = Plan("zepbound", "injection", "5 mg", weekday = 5, since = "2026-12-26", left = 4)
    private val today = LocalDate.parse("2026-12-26") // a Saturday

    @Test fun aLoggedPillCountsDownAndComesBack() {
        val before = Record(pill)
        assertEquals(today, before.due(today))
        assertEquals(LocalDate.parse("2027-01-25"), before.needBy(today))
        val after = before.log(today, LocalTime.of(8, 5))
        assertEquals(29, after.plan?.left)
        assertEquals("08:05", after.taken(today)?.at)
        assertEquals("5.5 mg", after.taken(today)?.dose)
        // Taking one does not move the day the last one runs out.
        assertEquals(LocalDate.parse("2027-01-25"), after.needBy(today))
        assertEquals(after, after.log(today, LocalTime.NOON))
        assertEquals(30, after.unlog(today).plan?.left)
        assertNull(after.unlog(today).taken(today))
    }

    @Test fun aShotIsDueOnItsWeekday() {
        val first = Record(shot)
        assertEquals(LocalDate.parse("2027-01-01"), first.due(today))
        assertEquals(LocalDate.parse("2027-01-29"), first.needBy(today))
        // A day late or a day early, the next one stays on the reader's day.
        assertEquals(LocalDate.parse("2027-01-08"), first.log(LocalDate.parse("2027-01-02"), null).due(LocalDate.parse("2027-01-02")))
        assertEquals(LocalDate.parse("2027-01-08"), first.log(LocalDate.parse("2026-12-31"), null).due(LocalDate.parse("2026-12-31")))
        // Missed: it stays due on the day it was.
        assertEquals(LocalDate.parse("2027-01-01"), first.due(LocalDate.parse("2027-01-03")))
        assertEquals(LocalDate.parse("2027-01-31"), first.needBy(LocalDate.parse("2027-01-03")))
    }

    @Test fun theSiteUsedLongestAgoComesNext() {
        var record = Record(shot)
        assertEquals(sites.first(), record.nextSite())
        sites.forEachIndexed { i, _ -> record = record.log(today.plusWeeks(i.toLong()), null, record.nextSite()) }
        assertEquals(sites, record.taken.map { it.site })
        assertEquals(sites.first(), record.nextSite())
    }

    @Test fun remindersFallOnTheChosenTime() {
        val at = ZonedDateTime.parse("2026-12-26T08:00:00-05:00[America/New_York]")
        assertEquals("2026-12-27T08:00", pill.nextReminder(at).toLocalDateTime().toString())
        assertEquals("2026-12-26T21:30", pill.copy(time = "21:30").nextReminder(at).toLocalDateTime().toString())
        assertEquals("2027-01-01T08:00", shot.nextReminder(at).toLocalDateTime().toString())
    }

    @Test fun aChangeFromPillToShotStartsItsOwnCalendar() {
        val pills = Record(pill).log(today, null)
        val shots = pills.copy(plan = shot)
        assertNull(shots.taken(today))
        assertNull(shots.last)
        assertEquals(1, shots.unlog(today).taken.size)
    }

    @Test fun lowIsAboutAWeek() {
        assertTrue(pill.copy(left = 7).isLow && shot.copy(left = 1).isLow && !pill.copy(left = 8).isLow && !shot.copy(left = 2).isLow && !pill.copy(left = null).isLow)
    }

    @Test fun weightsKeepOneADay() {
        val record = Record().weigh(today, 201.0).weigh(today.minusDays(7), 204.5).weigh(today, 200.4)
        assertEquals(listOf(204.5, 200.4), record.weights.map { it.pounds })
        assertEquals("200.4 lb", poundWords(200.4))
        assertEquals("180 lb", poundWords(180.0))
    }

    @Test fun bothPillsHaveAPriceAtEveryDose() {
        val prices = Prices(checkNotNull(Feed.read(File("src/main/assets/feed.json").readText())))
        for (medicine in listOf("foundayo", "wegovy")) {
            val steps = prices.feed.doses.filter { it.medicine == medicine && it.form == "tablet" }
            assertTrue(steps.size >= 4)
            for (step in steps) {
                val plan = pill.copy(medicine = medicine, dose = step.dose)
                val line = prices.linesAt(step, Choice()).first()
                assertEquals(AtDose(step.key, step.words, line.price), prices.at(line.offer, plan))
            }
            assertNotNull(prices.lines(medicine, Choice(form = Form.Pill), Order.Best).firstOrNull { it.offer.isClinic })
        }
    }

    @Test fun words() {
        assertEquals("8:00 AM", timeWords("08:00"))
        assertEquals("tomorrow", today.plusDays(1).near(today))
        assertEquals("Friday, Jan 1", LocalDate.parse("2027-01-01").near(today))
        assertEquals("Friday", weekdayWords(5))
    }
}
