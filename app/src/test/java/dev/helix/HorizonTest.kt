package dev.helix

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class HorizonTest {
    private val zone = ZoneId.of("America/New_York")
    private val date = LocalDate.of(2026, 3, 8) // spring DST boundary
    private fun at(hour: Int) = date.atTime(hour, 0).atZone(zone).toInstant()
    private val previous = Point(at(0), 1200.0)
    private val current = Point(at(10), 0.0)
    private fun history(yesterday: Point?, today: Point?): Snapshots {
        val series = Series(List(5) { null } + listOf(yesterday, today), date.minusDays(6), zone.id, at(10))
        return mapOf(Tile.STEPS to (series to "COMPLETE"))
    }

    @Test fun changesAtLocalBoundariesIncludingDaylightSaving() {
        val data = history(previous, current)
        assertEquals(Focus.SLEEP, data.horizon(at(12).minusSeconds(1), zone).focus)
        assertEquals(Focus.MOVEMENT, data.horizon(at(12), zone).focus)
        assertNull(data.horizon(at(18).minusSeconds(1), zone).yesterday)
        val recap = data.horizon(at(18), zone)
        assertEquals(Focus.RECAP, recap.focus)
        assertEquals(previous, recap.yesterday)
        assertEquals(current, recap.steps)
        val rollover = data.horizon(date.plusDays(1).atStartOfDay(zone).toInstant(), zone)
        assertEquals(Focus.SLEEP, rollover.focus)
        assertNull(rollover.steps)
    }

    @Test fun noComparisonAcrossGapsOrTimeZones() {
        assertNull(history(previous, null).horizon(at(20), zone).yesterday)
        assertNull(history(null, current).horizon(at(20), zone).yesterday)
        assertNull(history(previous, current).horizon(at(19), ZoneOffset.UTC).steps)
        assertNull(history(previous.copy(at = at(0).minusSeconds(60)), current).horizon(at(19), zone).yesterday)
        val retained = history(previous, current).mapValues { it.value.first to "DENIED" }
        assertNull(retained.horizon(at(19), zone).yesterday)
    }

    @Test fun spanWithoutStagesDoesNotBecomeRecordedSleep() {
        val span = Point(at(7), 380.0)
        val series = Series(List(6) { null } + span, date.minusDays(6), zone.id, at(10))
        val data = mapOf(Tile.MAIN_SPAN_V2 to (series to "COMPLETE"),
            Tile.ASLEEP_V2 to (series.copy(days = List(6) { null } + span.copy(missing = true)) to "COMPLETE"))
        val morning = data.horizon(at(10), zone)
        assertEquals(span, morning.session?.reading)
        assertNull(morning.asleep)
        assertNull(morning.median)
    }
}
