package dev.helix

import android.Manifest.permission.*
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.os.Looper
import java.time.*
import java.util.UUID
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf

class EverydayPolicyTest {
    private val now = Instant.parse("2026-12-28T09:00:00Z")
    private val zone = ZoneOffset.UTC
    private fun cache(time: Instant, zone: String = "Z"): Snapshots = mapOf(Tile.HRV to
        (Series(List(7) { null }, LocalDate.of(2026, 12, 22), zone, time) to "COMPLETE"))

    @Test fun freshCacheAndResumeDoNotRepeatImports() {
        val policy = AutomaticHistory()
        assertFalse(policy.due(cache(now.minusSeconds(60)), now, zone, 100))
        assertTrue(policy.due(cache(now.minusSeconds(901)), now, zone, 100))
        policy.attempted(100)
        assertFalse(policy.due(emptyMap(), now, zone, 101))
        assertTrue(policy.due(emptyMap(), now.plusSeconds(901), zone, 901100))
    }

    @Test fun datesZoneAndClockAreConsidered() {
        val policy = AutomaticHistory()
        assertTrue(policy.due(cache(Instant.parse("2026-12-27T23:59:00Z")), Instant.parse("2026-12-28T00:01:00Z"), zone, 1))
        assertTrue(policy.due(cache(now), now, ZoneId.of("Europe/London"), 1))
        assertTrue(policy.due(cache(now.plusSeconds(60)), now, zone, 1))
    }

    @Test fun personalContextExcludesMissingAndPartialDates() {
        val values = listOf(10.0, 20.0, 30.0, 40.0, 50.0, 60.0, 200.0)
        val series = cache(now).getValue(Tile.HRV).first!!.copy(days = values.map { Point(now, it) })
        val high = series.context(Tile.HRV, 6)
        assertEquals(RelativeRange.ABOVE, high.range)
        assertEquals(7, high.days)
        val low = series.context(Tile.HRV, 0)
        assertEquals(RelativeRange.BELOW, low.range)
        assertEquals(RelativeRange.WITHIN, series.context(Tile.HRV, 3).range)
        val partial = series.context(Tile.STEPS, 6)
        assertEquals(RelativeRange.PARTIAL_DAY, partial.range)
        assertEquals(35.0, partial.mean!!, 0.0)
        assertEquals(6, partial.days)
        val missing = series.copy(days = listOf(Point(now, 0.0)) + List(6) { null })
        assertEquals(0.0, missing.context(Tile.HRV, 0).mean!!, 0.0)
        assertEquals(RelativeRange.NOT_ENOUGH_DATA, missing.context(Tile.HRV, 0).range)
    }

    @Test fun chartsKeepGapsAndHonestZeroBaseline() {
        val points = listOf(Point(now, 4.0), Point(now, 7.0), null, Point(now, 9.0, missing = true), Point(now, 6.0), null, Point(now, 0.0))
        assertEquals(listOf(listOf(0, 1), listOf(4), listOf(6)), chartRuns(points))
        assertEquals(0.0, chartScale(listOf(0.0, 7.0), true).bottom, 0.0)
        val constant = chartScale(listOf(41.0), false)
        assertTrue(constant.bottom < 41 && constant.top > 41)
        assertTrue(chartScale(listOf(-.3, .4), false).bottom < -.3)
        assertEquals(100.0, chartScale(listOf(99.0, 100.0), false, 0.0, 100.0).top, 0.0)
        assertEquals(0.0, chartScale(listOf(0.0, 1.0), false, 0.0).bottom, 0.0)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EverydayAndroidTest {
    private val app get() = RuntimeEnvironment.getApplication() as HelixApp
    private fun await(predicate: () -> Boolean) {
        repeat(700) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(10)
        }
        fail("Async task did not finish")
    }

    @Test fun savedStrapSurvivesNewSessionAndOnlyMatchingScanAutoSelects() {
        shadowOf(app).grantPermissions(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
        val adapter = app.getSystemService(BluetoothManager::class.java).adapter
        shadowOf(adapter).setState(BluetoothAdapter.STATE_ON)
        val preferred = adapter.getRemoteDevice("02:00:00:00:00:01") // Synthetic addresses only.
        val stranger = adapter.getRemoteDevice("02:00:00:00:00:02")
        val store = RememberedStrap(app)
        assertTrue(store.save(preferred.address))
        assertFalse(store.save("invalid"))
        assertEquals(preferred.address, RememberedStrap(app).address())
        val session = Session(app, app.reports) {}
        session.start(true)
        val callback = shadowOf(adapter.bluetoothLeScanner).scanCallbacks.single()
        callback.onScanResult(0, ScanResult(stranger, null, -45, 1))
        assertEquals(1, session.choices.size)
        assertTrue(shadowOf(stranger).bluetoothGatts.isEmpty())
        callback.onScanResult(0, ScanResult(preferred, null, -55, 2))
        assertTrue(session.choices.isEmpty())
        val gatt = shadowOf(preferred).bluetoothGatts.single()
        assertEquals(preferred.address, store.address())
        val descriptor = BluetoothGattDescriptor(UUID.randomUUID(), 0)
        shadowOf(gatt).gattCallback.onDescriptorWrite(gatt, descriptor, BluetoothGatt.GATT_SUCCESS)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(session.streaming)
        assertTrue(app.strapRemembered)
        session.stop()
        await { !app.reports.busy }
        assertFalse(app.reports.latest!!.readText().contains(preferred.address))
        app.forgetStrap()
        assertNull(store.address())
        assertFalse(app.strapRemembered)
    }

    @Test fun failureToFindSavedStrapLeavesChoicesAndMemoryIntact() {
        shadowOf(app).grantPermissions(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
        val adapter = app.getSystemService(BluetoothManager::class.java).adapter
        shadowOf(adapter).setState(BluetoothAdapter.STATE_ON)
        val store = RememberedStrap(app)
        store.save("02:00:00:00:00:01")
        val session = Session(app, app.reports) {}
        session.start(true)
        val callback = shadowOf(adapter.bluetoothLeScanner).scanCallbacks.single()
        callback.onScanResult(0, ScanResult(adapter.getRemoteDevice("02:00:00:00:00:02"), null, -45, 1))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(15))
        assertEquals(1, session.choices.size)
        assertTrue(session.status.startsWith("Saved strap not found"))
        assertNotNull(store.address())
        session.stop()
    }

    private class FakeHistory(private val allow: Boolean, private val hold: Boolean = false) : HistoryClient() {
        var reads = 0
        override fun prepare(context: Context): Set<String> {
            audit.configure(Support.YES)
            return permissions.values.toSet()
        }
        override suspend fun granted() = if (allow) permissions.values.toSet() else emptySet()
        override suspend fun read(progress: (String) -> Unit) {
            reads++
            if (hold) awaitCancellation()
            audit.query(Metric.entries.toSet()) { _, _ -> AuditPage(emptyList(), null) }
        }
    }

    @Test fun grantedHistoryRefreshesOnForegroundOnceAndCancelsOnHide() {
        val history = HistoryCheck(app)
        await { !history.busy }
        val fake = FakeHistory(true, hold = true)
        history.createClient = { fake }
        history.foreground(true)
        await { fake.reads == 1 }
        history.foreground(true)
        assertEquals(1, fake.reads)
        history.foreground(false)
        await { !history.busy }
        assertNotNull(history.file)
        history.foreground(true)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, fake.reads)
    }

    @Test fun openingAppWithoutPermissionDoesNotRequestOrRead() {
        val history = HistoryCheck(app)
        await { !history.busy }
        val fake = FakeHistory(false)
        history.createClient = { fake }
        history.foreground(true)
        await { !history.busy }
        assertEquals(0, fake.reads)
        assertTrue(history.message.startsWith("Allow history"))
    }
}
