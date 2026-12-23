package dev.helix

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class DiagnosticReportTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun collectsOutcomesWithoutAcceptingHealthValues() {
        val report = DiagnosticReport(500_000)
        report.event(DiagnosticEvent.SCAN_STARTED, 500_000)
        report.deviceFound()
        report.event(DiagnosticEvent.DEVICE_SELECTED, 501_000)
        report.event(DiagnosticEvent.CONNECTION_ATTEMPT, 501_000)
        report.event(DiagnosticEvent.LINK_CONNECTED, 502_000)
        report.event(DiagnosticEvent.SUBSCRIPTION_RESULT, 503_000, 0)
        report.subscribed(503_000)
        report.measurement(504_000, rrPresent = false)
        report.measurement(505_000, rrPresent = true)
        report.batteryOutcome(BatteryOutcome.PRESENT)
        report.malformedPacket()
        val text = report.render(506_000, EndReason.USER_STOPPED, 35)
        listOf("End reason: USER_STOPPED", "Attempt duration seconds: 6",
            "Device selected: true", "Connection attempts: 1", "Successful links: 1",
            "Successful subscriptions: 1", "Valid measurements received: 2",
            "Malformed notifications: 1", "RR availability: present",
            "Battery availability (any success, otherwise latest check): PRESENT", "+3s SUBSCRIPTION_RESULT code=0")
            .forEach { assertTrue(it, text.contains(it)) }
        assertFalse(text.contains("500000")) // Absolute elapsed clock is not exported.
        assertFalse(text.contains("bpm"))
        assertFalse(text.contains("rrMillis"))
    }

    @Test fun noSamplesDoesNotClaimRrIsAbsent() {
        val text = DiagnosticReport(0).render(0, EndReason.PERMISSION_DENIED, 35)
        assertTrue(text.contains("Fresh data observed: false"))
        assertTrue(text.contains("RR availability: not assessed; no valid measurements"))
        assertTrue(text.contains("End reason: PERMISSION_DENIED"))
    }

    @Test fun gapCountIsPerEpisodeAndExcludesDisconnectedTime() {
        val report = DiagnosticReport(0)
        report.subscribed(1000)
        report.measurement(2000, false)
        report.observe(12_000)
        report.observe(13_000)
        report.disconnected(15_000)
        report.observe(100_000)
        report.event(DiagnosticEvent.CONNECTION_ATTEMPT, 101_000)
        report.event(DiagnosticEvent.CONNECTION_ATTEMPT, 102_000)
        report.subscribed(103_000)
        report.measurement(104_000, false)
        val text = report.render(105_000, EndReason.USER_STOPPED, 35)
        assertTrue(text.contains("Silence periods of at least 10 seconds while subscribed: 1"))
        assertTrue(text.contains("Longest observed silence while subscribed milliseconds: 13000"))
        assertTrue(text.contains("Retry attempts: 1"))
        assertTrue(text.contains("Subscriptions after first: 1"))
    }

    @Test fun silenceBeforeFirstSampleAndAtStopIsIncluded() {
        val report = DiagnosticReport(0)
        report.subscribed(2000)
        val text = report.render(12_000, EndReason.INTERRUPTED, 35)
        assertTrue(text.contains("Silence periods of at least 10 seconds while subscribed: 1"))
        assertTrue(text.contains("Longest observed silence while subscribed milliseconds: 10000"))
        assertTrue(text.contains("Valid measurements received: 0"))
    }

    @Test fun technicalEventsAreBoundedAndUseOnlyEnumNames() {
        val report = DiagnosticReport(1000)
        repeat(90) { report.event(DiagnosticEvent.SCAN_FAILED, 1000, 2) }
        val text = report.render(2000, EndReason.SCAN_FAILED, 35)
        assertEquals(80, text.lineSequence().count { it.startsWith("+0s SCAN_FAILED code=2") })
        assertTrue(text.contains("Additional events omitted: 10"))
    }

    @Test fun reportsSurviveStoreRecreationAndOnlyLatestTenAreKept() {
        val dir = temp.newFolder()
        val store = ReportStore(dir)
        repeat(12) { store.save("sanitized report $it") }
        val last = store.save("latest sanitized report")
        assertEquals("latest sanitized report", last.readText(Charsets.UTF_8))
        assertEquals(10, dir.listFiles()!!.size)
        assertEquals(last, ReportStore(dir).latest())
        assertEquals("latest sanitized report", ReportStore(dir).latest()!!.readText())
        assertTrue(dir.listFiles()!!.all { it.extension == "txt" })
    }

    @Test fun newerReportIsSelectedEvenWhenFileTimesAreEqual() {
        val dir = temp.newFolder()
        val store = ReportStore(dir)
        val older = store.save("first")
        val newer = store.save("second")
        older.setLastModified(1000)
        newer.setLastModified(1000)
        assertEquals(newer, ReportStore(dir).latest())
        assertEquals("first", older.readText())
    }

    @Test(expected = IOException::class) fun saveFailureIsReportedInsteadOfClaimedSuccessful() {
        val notDirectory = File(temp.root, "file").apply { writeText("occupied") }
        ReportStore(notDirectory).save("sanitized report")
    }

    @Test fun stopFreezesOneSnapshotEvenWhenSharingHidesTheActivity() {
        val dir = temp.newFolder()
        val attempt = ReportAttempt()
        attempt.begin(100)
        val report = requireNotNull(attempt.current)
        report.subscribed(200)
        report.measurement(300, false)
        val text = requireNotNull(attempt.finish(500, EndReason.USER_STOPPED, 35))
        report.measurement(600, true) // A late callback cannot mutate the completed text.
        val saved = ReportStore(dir).save(text)
        repeat(2) { assertNull(attempt.finish(700, EndReason.INTERRUPTED, 35)) }
        assertEquals(saved, ReportStore(dir).latest())
        assertTrue(saved.readText().contains("End reason: USER_STOPPED"))
        assertTrue(text.contains("RR availability: absent in received measurements"))
        assertTrue(text.contains("Valid measurements received: 1"))
        assertNull(attempt.current)
    }

    @Test fun failureIsSavedOnceWithoutInheritingPastResults() {
        val attempt = ReportAttempt()
        attempt.begin(0)
        attempt.current!!.batteryOutcome(BatteryOutcome.PRESENT)
        attempt.finish(10, EndReason.INTERRUPTED, 35)
        attempt.begin(20)
        val failure = requireNotNull(attempt.finish(21, EndReason.PERMISSION_DENIED, 35))
        val file = ReportStore(temp.newFolder()).save(failure)
        assertTrue(file.readText().contains("End reason: PERMISSION_DENIED"))
        assertTrue(failure.contains("Any device discovered: not assessed"))
        assertTrue(failure.contains("latest check): UNTESTED"))
        assertNull(attempt.finish(25, EndReason.INTERRUPTED, 35))
    }

    @Test fun batteryDistinguishesAbsentPendingAndFailureAndKeepsObservedSuccess() {
        val report = DiagnosticReport(0)
        fun verify(expected: BatteryOutcome) {
            assertTrue(report.render(20, EndReason.USER_STOPPED, 35)
                .contains("latest check): ${expected.name}"))
        }
        verify(BatteryOutcome.UNTESTED)
        BatteryOutcome.entries.forEach { report.batteryOutcome(it); verify(it) }
        report.batteryOutcome(BatteryOutcome.READ_FAILED)
        verify(BatteryOutcome.PRESENT)
    }

    @Test fun onlyAnEstablishedConnectionCanBeLost() {
        val report = DiagnosticReport(0)
        report.event(DiagnosticEvent.CONNECTION_ATTEMPT, 1)
        report.linkEnded(2, 133)
        report.event(DiagnosticEvent.CONNECTION_ATTEMPT, 3)
        report.event(DiagnosticEvent.LINK_CONNECTED, 4)
        report.linkEnded(5, 8)
        val text = report.render(6, EndReason.RETRY_LIMIT, 35)
        assertTrue(text.contains("CONNECTION_FAILED code=133"))
        assertTrue(text.contains("Link losses reported: 1"))
        assertTrue(text.contains("LINK_LOST code=8"))
    }

    @Test fun delayedPacketIsValidButAlreadyStale() {
        val report = DiagnosticReport(0)
        report.subscribed(0)
        report.measurement(200, false, processed = 10_200)
        val text = report.render(11_000, EndReason.USER_STOPPED, 35)
        assertTrue(text.contains("Valid measurements received: 1"))
        assertTrue(text.contains("Fresh data observed: false"))
    }

    @Test fun unreadableListingCannotReplaceAnExistingReport() {
        val dir = temp.newFolder()
        val original = ReportStore(dir).save("first")
        val inaccessible = object : File(dir.path) {
            override fun listFiles(): Array<File>? = null
        }
        assertThrows(IOException::class.java) { ReportStore(inaccessible).save("second") }
        assertEquals("first", original.readText())
        assertEquals(1, dir.listFiles()!!.size)
    }
}
