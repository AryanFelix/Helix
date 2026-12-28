package dev.helix

import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ActivityAuditTest {
    private val week = Week(Instant.parse("2026-03-09T17:00:00Z"), ZoneId.of("America/New_York"))
    private val audit = HistoryAudit().apply { configure(Support.YES) }
    private val grants = setOf(Metric.EXERCISE, Metric.ACTIVE_CALORIES, Metric.DISTANCE)
    private fun result(metric: Metric) = audit.rows.getValue(metric).summary()

    @Test fun sdkReadMappingsAndDashboardStatus() {
        val client = HistoryClient()
        assertEquals(mapOf(
            Metric.EXERCISE to "android.permission.health.READ_EXERCISE",
            Metric.ACTIVE_CALORIES to "android.permission.health.READ_ACTIVE_CALORIES_BURNED",
            Metric.DISTANCE to "android.permission.health.READ_DISTANCE"
        ), client.permissions.filterKeys { it in grants })
        assertEquals(11, client.permissions.size)
        val statuses = Metric.entries.associateWith { "COMPLETE" }
        assertTrue(activityTiles.all { project(client, statuses).status[it] == "COMPLETE" })
    }

    @Test fun exactWriterAndHalfOpenLocalDatesOnly() {
        assertNull(activityEvidence(week, ZEPP + ".other", week.start))
        assertNull(activityEvidence(week, "android.synthetic-private", week.start))
        assertNull(activityEvidence(week, ZEPP, week.start.minusNanos(1)))
        assertNull(activityEvidence(week, ZEPP, week.end))
        assertEquals(Evidence(0, Writer.ZEPP), activityEvidence(week, ZEPP, week.start))
        assertEquals(Evidence(6, Writer.ZEPP), activityEvidence(week, ZEPP, week.end.minusNanos(1)))
    }

    @Test fun pagingReportsOnlySafeCountsAndDistinctDates() = runBlocking {
        audit.query(grants) { metric, token ->
            when {
                metric == Metric.DISTANCE -> AuditPage(emptyList(), null)
                metric == Metric.ACTIVE_CALORIES -> throw UnsupportedOperationException("private")
                token == null -> AuditPage(List(1000) { Evidence(1, Writer.ZEPP) }, "private")
                else -> AuditPage(listOf(Evidence(2, Writer.ZEPP)), null)
            }
        }
        assertTrue(result(Metric.EXERCISE).contains("complete=true result=COMPLETE presence=observed observedCount=1001 days=2 sources=ZEPP"))
        assertTrue(result(Metric.ACTIVE_CALORIES).contains("result=UNSUPPORTED presence=unknown"))
        assertTrue(result(Metric.DISTANCE).contains("result=COMPLETE presence=empty"))
        for (secret in listOf("private", ZEPP, week.start.toString(), week.end.toString()))
            assertFalse(audit.render().contains(secret))
    }

    @Test fun deniedRevokedAndFailedPagesNeverClaimAbsence() = runBlocking {
        audit.query(grants - Metric.DISTANCE) { metric, token ->
            when {
                metric == Metric.DISTANCE -> throw AssertionError("Denied read attempted")
                metric == Metric.ACTIVE_CALORIES -> throw SecurityException()
                token == null -> AuditPage(listOf(Evidence(0, Writer.ZEPP)), "next")
                else -> error("private workout note")
            }
        }
        assertTrue(result(Metric.EXERCISE).contains("complete=false result=API_ERROR presence=observed"))
        assertTrue(result(Metric.ACTIVE_CALORIES).contains("permission=REVOKED"))
        assertTrue(result(Metric.DISTANCE).contains("permission=DENIED"))
        assertFalse(audit.render().contains("private workout note"))
        assertFalse(audit.render().contains("presence=empty"))
    }

    @Test fun limitRepeatedTokenAndQuotaAreIncomplete() = runBlocking {
        var page = 0
        audit.query(grants) { metric, _ ->
            when (metric) {
                Metric.EXERCISE -> AuditPage(emptyList(), (++page).toString())
                Metric.DISTANCE -> throw QuotaExceeded()
                else -> AuditPage(emptyList(), "same")
            }
        }
        assertEquals(HistoryAudit.MAX_PAGES, page)
        assertTrue(result(Metric.EXERCISE).contains("limit=true"))
        assertTrue(result(Metric.ACTIVE_CALORIES).contains("REPEATED_TOKEN"))
        assertTrue(result(Metric.DISTANCE).contains("RATE_LIMIT"))
        assertFalse(audit.render().contains("complete=true"))
    }
}
