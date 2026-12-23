package dev.helix

import org.junit.Assert.*
import org.junit.Test
import java.time.*

// Synthetic calendar and snapshot scenarios.
class OverviewTest {
    private val now = Instant.parse("2026-01-01T23:59:59Z")
    private val first = LocalDate.parse("2025-12-26")
    private val point = Point(now, 80.0)
    private fun series(last: Point?) = Series(List(6) { null } + last, first, "UTC", now)

    @Test fun stepsExpireAtMidnightOrWhenCalendarChanges() {
        val steps = series(point)
        assertEquals(point, steps.today(now, ZoneOffset.UTC))
        assertNull(steps.today(now.plusSeconds(1), ZoneOffset.UTC))
        assertNull(steps.today(now, ZoneId.of("America/New_York")))
        assertNull(series(null).today(now, ZoneOffset.UTC))
    }

    @Test fun weekPreservesGapsAndDistinguishesMeasuredZero() {
        val slots = listOf(null, point.copy(value = 0.0), null, null, null, null, point.copy(missing = true))
        val days = series(null).copy(days = slots).weekDays()
        assertEquals(LocalDate.parse("2026-01-01"), days.last().date)
        assertEquals(listOf(LocalDate.parse("2025-12-27")), days.filter { it.reading != null }.map { it.date })
        assertEquals(0.0, days[1].reading!!.value, 0.0)
        assertNull(days.last().reading)
    }

    @Test fun medianMustBelongToCurrentSelectedSession() {
        val metric = Tile.SESSION_HRV_V2
        val span = point.copy(value = 400.0)
        fun select(candidate: Series, status: String = "COMPLETE") = mapOf(
            Tile.MAIN_SPAN_V2 to (series(span) to "COMPLETE"),
            metric to (candidate to status)
        ).forSession(metric, span)
        assertEquals(point, select(series(point)))
        assertNull(select(series(point), "TIMEOUT"))
        assertNull(select(series(point.copy(at = now.minusSeconds(60)))))
        assertNull(select(series(point.copy(missing = true))))
        assertNull(select(series(point).copy(first = first.minusDays(1))))
    }
}
