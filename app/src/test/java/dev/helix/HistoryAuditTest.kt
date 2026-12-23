package dev.helix

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class HistoryAuditTest {
    @get:Rule val temp = TemporaryFolder()
    private val audit = HistoryAudit().apply { configure(Support.NO) }
    private fun result(metric: Metric) = audit.rows.getValue(metric).summary()

    @Test fun deniedUnsupportedEmptyAndFailureAreDistinct() = runBlocking {
        audit.query(setOf(Metric.STEPS, Metric.HRV, Metric.SLEEP)) { type, _ ->
            when (type) {
                Metric.STEPS -> AuditPage(emptyList(), null)
                Metric.HRV -> throw SecurityException("private-token")
                Metric.SLEEP -> error("private-token")
                else -> error("unexpected")
            }
        }
        assertTrue(result(Metric.SKIN).contains("UNSUPPORTED"))
        assertTrue(result(Metric.HEART_RATE).contains("DENIED"))
        assertTrue(result(Metric.STEPS).contains("presence=empty"))
        assertTrue(result(Metric.HRV).contains("REVOKED"))
        assertTrue(result(Metric.STAGES).contains("API_ERROR"))
        assertTrue(result(Metric.SLEEP).contains("presence=unknown"))
        assertFalse(audit.render().contains("private-token"))
    }

    @Test fun paginationAndPrivacy() = runBlocking {
        val secret = "android.synthetic-1234"
        audit.query(setOf(Metric.SLEEP)) { _, token ->
            if (token == null) AuditPage(listOf(Evidence(0, classify(secret, true))), secret)
            else AuditPage(listOf(Evidence(1, Writer.ZEPP), Evidence(1, Writer.ZEPP, true)), null)
        }
        assertTrue(result(Metric.SLEEP).contains("observedCount=2 days=2"))
        assertTrue(result(Metric.STAGES).contains("observedCount=1 days=1"))
        assertTrue(result(Metric.SLEEP).contains("PHONE_METADATA"))
        assertFalse(audit.render().contains(secret))
        assertEquals(Writer.OTHER_OR_UNKNOWN, classify(secret, false))
        assertEquals(Writer.ZEPP, classify("com.huami.watch.hmwatchmanager", false))
        assertEquals(Writer.GADGETBRIDGE, classify("nodomain.freeyourgadget.gadgetbridge", false))
        assertEquals(Writer.OTHER_OR_UNKNOWN, classify("nodomain.freeyourgadget.gadgetbridge.fake", false))
    }

    @Test fun distinctTokensStopAtBound() = runBlocking {
        var calls = 0
        audit.query(setOf(Metric.STEPS)) { _, _ ->
            calls++
            AuditPage(listOf(Evidence(1, Writer.PHONE_METADATA)), calls.toString())
        }
        assertEquals(HistoryAudit.MAX_PAGES, calls)
        assertTrue(result(Metric.STEPS).contains("limit=true"))
        assertTrue(result(Metric.STEPS).contains("complete=false"))
    }

    @Test fun cancellationPreservesOnlyCompletedPages() = runBlocking {
        try {
            audit.query(setOf(Metric.STEPS)) { _, token ->
                if (token != null) throw CancellationException()
                AuditPage(listOf(Evidence(2, Writer.ZEPP)), "continue")
            }
            fail()
        } catch (_: CancellationException) {
            audit.unfinished(Outcome.CANCELLED)
        }
        assertTrue(result(Metric.STEPS).contains("CANCELLED"))
        assertTrue(result(Metric.STEPS).contains("observedCount=1"))
    }

    @Test fun historyNeverSupersedesBleOrItsCheckpoint() {
        val root = temp.newFolder()
        val journal = ReportJournal(root)
        val history = ReportStore(java.io.File(root, "reports"), true)
        val ble = journal.commit("synthetic")
        journal.checkpoint("synthetic incomplete")
        repeat(12) { history.save(audit.render()) }
        assertTrue(ble.exists())
        val latest = history.latest()
        assertEquals("synthetic incomplete", journal.restore()!!.readText())
        repeat(12) { journal.commit("synthetic") }
        assertEquals(latest, history.latest())
        assertEquals(10, latest!!.parentFile!!.listFiles()!!.size)
    }
}
