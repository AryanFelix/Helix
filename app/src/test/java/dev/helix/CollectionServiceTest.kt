package dev.helix

import android.Manifest.permission.*
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.os.Looper
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

// Simulated Android lifecycle only. No physical BLE device or measurements.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CollectionServiceTest {
    private val app get() = RuntimeEnvironment.getApplication() as HelixApp

    private fun awaitStorage() {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (!app.reports.busy) return
            Thread.sleep(10)
        }
        fail("Report delivery did not complete")
    }

    private fun exercise(notificationStop: Boolean) {
        // Attach the provider to this test process and its isolated filesDir.
        val provider = Robolectric.setupContentProvider(DiagnosticFileProvider::class.java)
        shadowOf(app).grantPermissions(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
        shadowOf(app.getSystemService(BluetoothManager::class.java).adapter).setState(BluetoothAdapter.STATE_ON)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup()
        awaitStorage()
        app.starting = true
        val controller = Robolectric.buildService(CollectionService::class.java).create()
        val service = controller.get()
        val start = Intent(app, CollectionService::class.java).setAction(CollectionService.START)
        service.onStartCommand(start, 0, 1)
        val session = requireNotNull(app.session)
        assertTrue(session.active)
        val stop = shadowOf(shadowOf(service).lastForegroundNotification.actions.last().actionIntent).savedIntent
        val check = androidx.lifecycle.ViewModelProvider(activity.get())[HistoryCheck::class.java]
        for (i in 1..500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (!check.busy) break
            Thread.sleep(10)
        }
        check.start { check.approved() }
        for (i in 1..500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (!check.busy) break
            Thread.sleep(10)
        }
        assertTrue(check.file!!.readText().startsWith("Helix history"))
        assertSame(session, app.session)
        assertTrue(session.active)
        activity.pause().stop().destroy()
        assertFalse(app.visible)
        val before = session.now
        // Synthetic UI state only, never fed to the hardware or serialized.
        session.streaming = true
        session.sample = Sample(Measurement(123, listOf(812.25)), before, 1234567890123L)
        assertEquals(Quality.FRESH, session.freshness)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))
        assertEquals(Quality.STALE, session.freshness)
        assertTrue(session.now > before)
        assertTrue(session.active)
        assertNull(app.reports.latest)
        val next = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertSame(session, app.session)
        service.onStartCommand(start, 0, 2)
        assertSame(session, app.session)
        if (!notificationStop) session.stop()
        service.onStartCommand(stop, 0, 3)
        session.stop()
        awaitStorage()
        assertNull(app.session)
        val file = requireNotNull(app.reports.latest)
        assertNull(session.sample)
        assertFalse(file.readText().contains("812.25"))
        assertFalse(file.readText().contains("1234567890123"))
        assertEquals(1, file.parentFile!!.listFiles()!!.count { it.name.startsWith("helix-diagnostic-") })
        val reason = if (notificationStop) "NOTIFICATION_STOPPED" else "USER_STOPPED"
        assertTrue(file.readText().contains("End reason: $reason"))
        assertTrue(file.readText().contains("Activity hidden transitions: 1"))
        assertTrue(shadowOf(service).isForegroundStopped)
        next.get().shareReport()
        val chooser = requireNotNull(shadowOf(next.get()).nextStartedActivity) { org.robolectric.shadows.ShadowToast.getTextOfLatestToast() ?: "No chooser" }
        val send = requireNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals(Intent.ACTION_SEND, send.action)
        val uri = requireNotNull(send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        assertEquals("dev.helix.reports", uri.authority)
        assertTrue(uri.lastPathSegment!!.endsWith(".txt"))
        val descriptor = provider.openFile(uri, "r")
        android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use {
            assertEquals(file.readText(), it.readText())
        }
        assertEquals(uri, send.clipData!!.getItemAt(0).uri)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(0, send.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        next.pause().stop().destroy()
        assertEquals(file, app.reports.latest)
        controller.destroy()
    }

    @Test fun appStopWinsOnce() = exercise(false)
    @Test fun notificationStopWinsOnce() = exercise(true)

    @Test fun replacementIsIdempotentAndFailedTypesRetainPreviousData() {
        val week = Week(java.time.Instant.parse("2025-03-10T12:00:00Z"), java.time.ZoneOffset.UTC)
        val source = Candidates(week)
        val at = week.start
        source.put(ZEPP, "fake", at, listOf(Point(at, 101.0)))
        val key = Tile.HRV
        fun sync() = DashboardDb(app).use { db ->
            db.replace(mapOf(key to source.series()), mapOf(key to "COMPLETE"))
        }
        repeat(2) { sync() }
        source.put(ZEPP, "fake", at.plusSeconds(1), listOf(Point(at, 103.0)))
        sync()
        DashboardDb(app).use { db ->
            db.replace(emptyMap(), mapOf(key to "TIMEOUT"))
            val (old, status) = db.load().getValue(key)
            assertEquals("TIMEOUT", status)
            assertEquals(103.0, old!!.days.filterNotNull().single().value, 0.0)
            db.replace(mapOf(key to Candidates(week).series()), mapOf(key to "COMPLETE"))
            assertTrue(db.load().getValue(key).first!!.days.all { it == null })
            db.clear()
            assertTrue(db.load().isEmpty())
        }
    }

    @Test fun migrationKeepsLatestHrvSeparateAndPartialRefreshKeepsPriorMedian() {
        app.openOrCreateDatabase("dashboard.db", 0, null).use { db ->
            db.execSQL("CREATE TABLE days(metric TEXT, slot INTEGER, measured INTEGER, amount REAL, detail TEXT, firstDay TEXT, zone TEXT, imported INTEGER, PRIMARY KEY(metric,slot))")
            db.execSQL("CREATE TABLE results(metric TEXT PRIMARY KEY, state TEXT)")
            for (name in listOf("HRV", "SLEEP")) {
                db.execSQL("INSERT INTO results VALUES(?, 'COMPLETE')", arrayOf(name))
                repeat(7) { db.execSQL("INSERT INTO days VALUES(?,?,1000,75,'','1970-01-01','UTC',2000)", arrayOf<Any>(name, it)) }
            }
            db.version = 1
        }
        val key = Tile.SESSION_HRV_V2
        DashboardDb(app).use { db ->
            val before = db.load()
            assertFalse(key in before)
            assertEquals("LEGACY", before.getValue(Tile.LEGACY_SLEEP).second)
            assertEquals(75.0, before.getValue(Tile.HRV).first!!.days.last()!!.value, 0.0)
            val t = java.time.Instant.ofEpochMilli(1000)
            val week = Week(t.plusSeconds(600), java.time.ZoneOffset.UTC)
            val data = SleepInputs(week)
            data.sleep("s", t, Night(t, t.plusSeconds(300), emptyList(), false))
            data.hrv("a", t, Point(t, 35.0))
            val values = data.derive(true, true)
            repeat(2) { db.replace(values, values.mapValues { "COMPLETE" }) }
            assertFalse(Tile.LEGACY_SLEEP in db.load())
            db.replace(data.derive(true, false), mapOf(key to "TIMEOUT"))
            val (old, state) = db.load().getValue(key)
            assertEquals("TIMEOUT", state)
            assertEquals(35.0, old!!.days.last()!!.value, 0.0)
            db.replace(SleepInputs(week).derive(true, true), mapOf(key to "COMPLETE"))
            assertTrue(db.load().getValue(key).first!!.days.all { it == null })
            db.clear()
            assertTrue(db.load().isEmpty())
        }
    }
}
