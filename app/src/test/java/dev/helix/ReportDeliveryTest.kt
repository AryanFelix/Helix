package dev.helix

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.Executor

class ReportDeliveryTest {
    @get:Rule val temp = TemporaryFolder()
    private val direct = Executor { it.run() }
    private fun open() = ReportDelivery(ReportJournal(temp.root), direct, direct)
    private fun synthetic(end: EndReason) = DiagnosticReport(900_000).apply {
        subscribed(900_000)
        measurement(901_000, false)
        visibility(false, 902_000)
        visibility(false, 903_000)
        measurement(904_000, true)
        observe(915_000)
        visibility(true, 916_000)
    }.render(917_000, end, 35)

    @Test fun processDeathRestoresPartialOnlyOnceWithHiddenCountsAndGap() {
        val source = open()
        source.checkpoint(synthetic(EndReason.INTERRUPTED))
        assertNull(source.latest)
        val recovered = open()
        val file = requireNotNull(recovered.latest)
        assertTrue(recovered.incomplete)
        val text = file.readText()
        assertTrue(text.contains("Interrupted/incomplete: true"))
        assertTrue(text.contains("Activity hidden transitions: 1"))
        assertTrue(text.contains("Valid measurements while Activity hidden: 1"))
        assertTrue(text.contains("Valid measurements received: 2"))
        assertTrue(text.contains("Silence periods of at least 10 seconds while subscribed: 1"))
        assertFalse(text.contains("900000"))
        assertFalse(text.contains("USER_STOPPED"))
        assertEquals(file, open().latest)
        assertEquals(1, file.parentFile!!.listFiles()!!.size)
    }

    @Test fun crashAfterFinalRenameBeforeCleanupDoesNotDuplicateOrReplace() {
        val delivery = open()
        delivery.save(synthetic(EndReason.USER_STOPPED)) {}
        delivery.checkpoint(synthetic(EndReason.INTERRUPTED))
        val reports = File(temp.root, "reports")
        val final = ReportStore(reports).save(synthetic(EndReason.NOTIFICATION_STOPPED))
        val restored = open()
        assertEquals(final, restored.latest)
        assertFalse(restored.incomplete)
        assertEquals(2, reports.listFiles()!!.size)
    }

    @Test fun savedButNotYetPublishedIsDistinctFromUnsavedAndSurvivesReopening() {
        val callbacks = ArrayDeque<Runnable>()
        val delivery = ReportDelivery(ReportJournal(temp.root), direct, Executor { callbacks.add(it) })
        callbacks.removeFirst().run()
        var completed = false
        delivery.save(synthetic(EndReason.USER_STOPPED)) { completed = true }
        assertTrue(delivery.busy)
        assertNull(delivery.latest)
        assertFalse(completed)
        val restored = requireNotNull(open().latest)
        callbacks.removeFirst().run()
        assertTrue(completed)
        assertEquals(restored, delivery.latest)
    }

    @Test fun blockedDirectoryRetainsExactFinalSnapshotForRetry() {
        val delivery = open()
        val obstruction = File(temp.root, "reports").apply { writeText("synthetic obstruction") }
        val final = synthetic(EndReason.USER_STOPPED)
        delivery.save(final) {}
        assertTrue(delivery.error)
        assertNull(delivery.latest)
        assertTrue(obstruction.renameTo(File(temp.root, "moved")))
        delivery.retry()
        assertFalse(delivery.error)
        assertEquals(final, delivery.latest!!.readText())
        assertEquals(delivery.latest, open().latest)
    }

    @Test fun unfinishedWriteDoesNotReplacePriorCheckpoint() {
        val delivery = open()
        delivery.checkpoint(synthetic(EndReason.INTERRUPTED))
        File(temp.root, "attempt.pending").writeText("torn synthetic staging file")
        assertEquals(synthetic(EndReason.INTERRUPTED), open().latest!!.readText())
    }
}
