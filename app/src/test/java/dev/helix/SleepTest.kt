package dev.helix

import java.time.*
import org.junit.Assert.*
import org.junit.Test

// Synthetic fixtures. Times in these helpers are elapsed minutes.
class SleepTest {
    private val t = Instant.parse("2025-03-09T06:00:00Z")
    private val week = Week(t.plusSeconds(86400), ZoneId.of("America/New_York"))
    private fun at(minutes: Int) = t.plusSeconds(minutes * 60L)
    private fun stage(a: Int, b: Int, code: Int) = Stage(at(a), at(b), code)
    private fun night(vararg stages: Stage) = Night(t, at(60), stages.toList(), false)

    @Test fun unionSubtractsAwakeAndOutOfBedOnce() {
        val b = breakdown(night(stage(-5, 50, 4), stage(10, 30, 4), stage(40, 70, 6),
            stage(15, 25, 1), stage(20, 30, 3), stage(45, 50, 7)))
        assertTrue(b.overlap)
        assertEquals(40 * 60000L, b.asleep)
        assertEquals(5 * 60000L, b.totals["Mixed sleep"])
        assertEquals(60 * 60000L, b.totals.values.sum())
    }

    @Test fun unknownAndGapsAreNotSleep() {
        assertNull(breakdown(night()).asleep)
        assertNull(breakdown(night(stage(0, 60, 0))).asleep)
        val b = breakdown(night(stage(5, 15, 2), stage(15, 20, 0), stage(30, 40, 5)))
        assertEquals(20 * 60000L, b.asleep)
        assertEquals(35 * 60000L, b.totals["Gap"])
        assertEquals(5 * 60000L, b.totals["Unknown"])
        assertTrue(b.detail.contains("incomplete"))
    }

    @Test fun daylightSavingAndDateAssignment() {
        assertEquals(60 * 60000L, night().span)
        assertTrue(night().window(week.zone).contains("03:00 -04:00"))
        val west = Week(week.end, ZoneId.of("America/Los_Angeles"))
        assertEquals(LocalDate.of(2025, 3, 8), west.first.plusDays(west.day(t).toLong()))
        assertEquals(LocalDate.of(2025, 3, 9), week.first.plusDays(week.day(t).toLong()))
        assertTrue(clip(week, week.start.minusSeconds(300), t, emptyList())!!.clipped)
    }

    @Test fun halfOpenMedianUsesObservationsOnly() {
        val inputs = listOf(Point(at(-1), 200.0), Point(t, 11.0), Point(at(59), 39.0), Point(at(60), 180.0))
        assertEquals(25.0 to 2, night().median(inputs))
        assertEquals(22.0 to 3, night().median(inputs + Point(at(12), 22.0)))
        assertEquals(null to 0, night().median(emptyList()))
    }

    @Test fun daytimeMainBeatsLaterNapAndUpdatesReplaceDuplicates() {
        val data = SleepInputs(week)
        data.sleep("main", t, Night(at(540), at(780), emptyList(), false))
        data.sleep("nap", t, Night(at(800), at(820), emptyList(), false))
        data.hrv("a", t, Point(at(550), 10.0))
        data.hrv("a", at(1), Point(at(550), 40.0))
        data.hrv("nap", t, Point(at(810), 180.0))
        val result = data.derive(true, true)
        fun single(tile: Tile) = result.getValue(tile).days.filterNotNull().single()
        assertEquals(240.0, single(Tile.MAIN_SPAN_V2).value, 0.0)
        assertEquals(40.0, single(Tile.SESSION_HRV_V2).value, 0.0)
        assertTrue(single(Tile.ASLEEP_V2).missing)
        assertEquals(1, data.duplicates)
        assertEquals(Verdict.MATCH, data.dedup)
        assertFalse(Tile.SESSION_HRV_V2 in data.derive(true, false))
        assertTrue(data.derive(false, true).isEmpty())
    }

    @Test fun checksCompareActualReadbackWithoutLeakingFixtures() {
        val data = SleepInputs(week)
        data.sleep("fixture", t, night(stage(0, 60, 2)))
        data.hrv("private", t, Point(at(5), 123.45))
        val values = data.derive(true, true)
        val projected = Projection(values, emptyMap())
        val checks = CalculationChecks()
        val loaded = values.mapValues { it.value.copy(imported = Instant.ofEpochMilli(it.value.imported.toEpochMilli())) to "COMPLETE" }
        assertTrue(checks.verify(data, projected, loaded).contains("repeat=NOT_ASSESSED"))
        val report = checks.verify(data, projected, loaded)
        assertTrue(report.contains("cache=MATCH"))
        assertTrue(report.contains("repeat=MATCH"))
        assertTrue(report.contains("stages=MATCH"))
        listOf("fixture", "private", "123.45", "2025", "America").forEach { assertFalse(report.contains(it)) }
        assertTrue(checks.verify(data, projected, emptyMap()).contains("cache=MISMATCH"))
    }
}
