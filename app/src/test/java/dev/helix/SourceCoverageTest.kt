package dev.helix

import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SourceCoverageTest {
    private val week = Week(Instant.parse("2026-04-04T12:00:00Z"), ZoneOffset.UTC)

    @Test fun onlyCompleteEmptyWithAccessTriggersProbe() = runBlocking {
        val audit = HistoryAudit().apply { configure(Support.YES) }
        audit.query(setOf(Metric.EXERCISE, Metric.ACTIVE_CALORIES, Metric.DISTANCE)) { metric, _ ->
            AuditPage(if (metric == Metric.EXERCISE) listOf(Evidence(1, Writer.ZEPP)) else emptyList(), null)
        }
        assertEquals(listOf(Metric.ACTIVE_CALORIES), audit.sourceChecks())
        audit.rows.getValue(Metric.ACTIVE_CALORIES).outcome = Outcome.LIMIT
        assertTrue(audit.sourceChecks().isEmpty())
        val denied = HistoryAudit().apply { configure(Support.YES) }
        denied.query(emptySet()) { _, _ -> error("No reads allowed") }
        assertTrue(denied.sourceChecks().isEmpty())
    }

    @Test fun anonymousCountsAcrossPagesRespectBoundaries() = runBlocking {
        val probe = SourceCounts()
        probe.scan { token ->
            if (token == null) {
                probe.observe(week, week.start, ZEPP)
                probe.observe(week, week.end, ZEPP)
                "secret-token"
            } else {
                probe.observe(week, week.start.minusSeconds(1), "other")
                probe.observe(week, week.end.minusSeconds(1), "android.private-source")
                probe.observe(week, week.start, "")
                null
            }
        }
        assertEquals("result=COMPLETE ZEPP=1 OTHER=1 UNKNOWN=1", probe.summary())
    }

    @Test fun limitsAndErrorsCannotClaimCompleteAbsence() = runBlocking {
        var calls = 0
        val capped = SourceCounts()
        capped.scan { (++calls).toString() }
        assertEquals(5, calls)
        assertTrue(capped.summary().startsWith("result=LIMIT "))
        val loop = SourceCounts()
        loop.scan { "same" }
        assertTrue(loop.summary().startsWith("result=REPEATED_TOKEN "))
        val revoked = SourceCounts()
        revoked.scan { throw SecurityException("private") }
        assertEquals("result=ACCESS_ERROR ZEPP=0 OTHER=0 UNKNOWN=0", revoked.summary())
        val quota = SourceCounts()
        quota.scan { throw QuotaExceeded() }
        assertTrue(quota.rateLimited)
    }

    @Test fun distanceRemainsSelectableWithoutWorkoutOrEnergy() {
        val empty = Series(List(7) { null }, week.first, week.zone.id, week.end)
        val distance = empty.copy(days = List(6) { null } + Point(week.end, 123.0))
        val data = activityTiles.associateWith { (if (it == Tile.DISTANCE) distance else empty) to "COMPLETE" }
        assertEquals(listOf(Tile.DISTANCE), data.selectableMetrics())
        assertEquals(Availability.NO_RECORDS, data.availability(Tile.EXERCISE).display)
        assertEquals(Availability.NO_RECORDS, data.availability(Tile.ACTIVE_CALORIES).display)
    }
}
