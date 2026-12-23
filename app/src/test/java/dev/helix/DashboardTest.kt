package dev.helix

import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DashboardTest {
    private val week = Week(Instant.parse("2025-03-11T19:00:00Z"), ZoneId.of("America/New_York"))

    @Test fun identityUpdateAndMissingDays() {
        val c = Candidates(week)
        val at = week.start
        c.put(ZEPP, "synthetic", at, listOf(Point(at, 1.0)))
        c.put(ZEPP, "synthetic", at.plusSeconds(1), listOf(Point(week.midnight(2), 2.0)))
        c.put("phone", "other", at, listOf(Point(at, 33.0)))
        assertNull(c.series().days.first())
        assertEquals(2.0, c.series().days[2]!!.value, 0.0)
        assertEquals(1, c.series().days.filterNotNull().size)
        assertTrue(Candidates(week).series().days.all { it == null })
    }

    @Test fun sleepClipsWindowAndDoesNotDoubleCountStages() {
        val t = week.start
        val sleep = clip(week, t.minusSeconds(3600), t.plusSeconds(3600), listOf(
            Stage(t.minusSeconds(60), t.plusSeconds(2400), 4),
            Stage(t.plusSeconds(1800), t.plusSeconds(3600), 5)))!!
        assertEquals(60.0, sleep.span / 60000.0, 0.0)
        assertTrue(sleep.clipped)
        assertEquals(60000L * 60, breakdown(sleep).asleep)
        assertNull(clip(week, t.minusSeconds(60), t, emptyList()))
        val midnight = week.midnight(5)
        val overnight = clip(week, midnight.minusSeconds(3600), midnight.plusSeconds(3600), emptyList())!!
        assertEquals(5, week.day(overnight.end))
        assertEquals(120.0, overnight.span / 60000.0, 0.0)
    }

    @Test fun stepsUseOnlyProviderTotalForOverlappingRecordsAndLocalMidnights() = runBlocking {
        var calls = 0
        val days = stepSeries(week) { request ->
            val i = calls++
            assertEquals(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL),
                TimeRangeFilter.between(week.midnight(i), minOf(week.midnight(i + 1), week.end)),
                setOf(DataOrigin(ZEPP))), request)
            // Simulate provider resolving overlapping intervals to one total.
            if (i == 4) 101L else null
        }.days
        assertEquals(23L, Duration.between(week.midnight(4), week.midnight(5)).toHours())
        assertEquals(101.0, days.filterNotNull().single().value, 0.0)
        assertEquals(7, calls)
    }

    @Test fun beyondThousandAndRepeatedToken() = runBlocking {
        val audit = HistoryAudit().apply { configure(Support.YES) }
        audit.query(setOf(Metric.HRV, Metric.SPO2)) { metric, token ->
            AuditPage(List(600) { Evidence(2, Writer.ZEPP) },
                if (metric == Metric.HRV && token != null) null else "opaque")
        }
        assertEquals(Outcome.COMPLETE, audit.rows.getValue(Metric.HRV).outcome)
        assertTrue(audit.render().contains("observedCount=1200"))
        assertFalse(audit.render().contains("opaque"))
        assertEquals(Outcome.REPEATED_TOKEN, audit.rows.getValue(Metric.SPO2).outcome)
    }

    @Test fun quotaStopsSubsequentRequestsAndEmptySkinHasNoValue() = runBlocking {
        val audit = HistoryAudit().apply { configure(Support.YES) }
        var calls = 0
        audit.query(Metric.entries.toSet()) { _, _ ->
            calls++
            throw QuotaExceeded()
        }
        assertEquals(1, calls)
        assertEquals(Outcome.RATE_LIMIT, audit.rows.getValue(Metric.SKIN).outcome)
        val empty = HistoryAudit().apply { configure(Support.YES) }
        empty.query(setOf(Metric.SKIN)) { _, _ -> AuditPage(emptyList(), null) }
        assertTrue(empty.rows.getValue(Metric.SKIN).summary().contains("presence=empty"))
        assertTrue(Candidates(week).series().days.all { it == null })
    }
}
