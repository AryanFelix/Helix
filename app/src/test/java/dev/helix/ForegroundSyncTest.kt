package dev.helix

import android.Manifest.permission.*
import android.content.Context
import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import java.io.File
import java.time.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// Synthetic lifecycle and provider responses. No device or Health Connect service involved.
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ForegroundSyncTest {
    @Before fun isolateAndroidXFactory() {
        // AndroidX caches one Application for the real process. Robolectric creates
        // a different Application per test while retaining this AndroidX singleton.
        org.robolectric.util.ReflectionHelpers.setStaticField(
            ViewModelProvider.AndroidViewModelFactory::class.java, "_instance", null)
    }
    private val app get() = RuntimeEnvironment.getApplication() as HelixApp
    private fun await(test: () -> Boolean) {
        repeat(700) {
            shadowOf(Looper.getMainLooper()).idle()
            if (test()) return
            Thread.sleep(10)
        }
        fail("Asynchronous operation did not finish")
    }
    private class Unchanged : HistoryClient() {
        var checks = 0
        var reads = 0
        override fun prepare(context: Context): Set<String> {
            checks++
            audit.configure(Support.YES)
            return permissions.values.toSet()
        }
        override suspend fun granted() = permissions.values.toSet()
        override suspend fun synchronize(previous: SyncState?, force: Boolean) = SyncDecision.UNCHANGED
        override suspend fun read(progress: (String) -> Unit) { reads++; error("No full read expected") }
    }
    @Test fun minuteChecksStopWhenHiddenAndUnchangedPollPreservesSnapshotAndReport() {
        val now=Instant.parse("2026-12-28T09:00:00Z")
        val snapshot=Series(List(30){ Point(now,42.0) },LocalDate.of(2026,11,29),"Z",now)
        DashboardDb(app).use { it.replace(mapOf(Tile.HRV to snapshot),mapOf(Tile.HRV to "COMPLETE")) }
        val file=ReportStore(File(app.filesDir,"reports"),history=true).save("Synthetic technical report\n")
        val history=HistoryCheck(app)
        await { !history.busy && history.file != null }
        val fake=Unchanged()
        history.createClient={fake}
        history.foreground(true)
        await { !history.busy && fake.checks==1 }
        assertNotNull(history.checkedAt)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(59))
        assertEquals(1,fake.checks)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        await { !history.busy && fake.checks==2 }
        history.foreground(false)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(2))
        assertEquals(2,fake.checks)
        history.foreground(true)
        await { !history.busy && fake.checks==3 }
        assertEquals(0,fake.reads)
        assertEquals(file,history.file)
        assertEquals("Synthetic technical report\n",file.readText())
        assertEquals(1,file.parentFile!!.listFiles()!!.count { it.name.startsWith("helix-history-") })
        DashboardDb(app).use { assertEquals(snapshot,it.load()[Tile.HRV]?.first) }
        history.foreground(false)
    }
    @Test fun rapidForegroundReturnRechecksAfterCancelledReadFinalizes() {
        val history=HistoryCheck(app)
        await { !history.busy }
        var reads=0
        history.createClient={object:HistoryClient() {
            override fun prepare(context:Context):Set<String> { audit.configure(Support.YES);return permissions.values.toSet() }
            override suspend fun granted()=permissions.values.toSet()
            override suspend fun synchronize(previous:SyncState?,force:Boolean)=SyncDecision.FULL
            override suspend fun read(progress:(String)->Unit) { reads++;kotlinx.coroutines.awaitCancellation() }
        }}
        history.foreground(true)
        await { reads==1 }
        history.foreground(false)
        history.foreground(true) // Return while the first cancellation is still being persisted.
        await { reads==2 }
        assertTrue(history.busy)
        history.foreground(false)
        await { !history.busy }
    }
    @Test fun revokedReadsRetainPriorDatedValuesAndExposePermissionState() {
        val now=Instant.ofEpochMilli(10000)
        val old=Series(List(7){ Point(now,44.0) },LocalDate.ofEpochDay(0),"Z",now)
        DashboardDb(app).use { it.replace(mapOf(Tile.HRV to old),mapOf(Tile.HRV to "COMPLETE")) }
        val history=HistoryCheck(app)
        await { !history.busy }
        history.createClient={object:HistoryClient() {
            override fun prepare(context:Context):Set<String> { audit.configure(Support.YES);return permissions.values.toSet() }
            override suspend fun granted()=emptySet<String>()
            override suspend fun synchronize(previous:SyncState?,force:Boolean)=SyncDecision.FULL
            override suspend fun read(progress:(String)->Unit) { audit.query(emptySet()) { _,_-> error("Denied queries must not run") } }
        }}
        history.foreground(true)
        await { !history.busy && history.file != null }
        assertEquals(old,history.dashboard[Tile.HRV]?.first)
        assertEquals(Availability.RETAINED,history.dashboard.availability(Tile.HRV).display)
        assertEquals(Availability.PERMISSION,history.dashboard.availability(Tile.HRV).cause)
        assertTrue(history.file!!.readText().contains("permission=DENIED"))
        history.foreground(false)
    }
    @Test fun launchConsentStartsOnceAndRecreationPreservesStateAndExplicitStop() {
        app.getSharedPreferences("setup",0).edit().putBoolean("complete",true).putBoolean("autoConnect",true).commit()
        shadowOf(app).grantPermissions(BLUETOOTH_SCAN,BLUETOOTH_CONNECT)
        await { !app.reports.busy }
        val activity=Robolectric.buildActivity(MainActivity::class.java).setup()
        val state=ViewModelProvider(activity.get())[LaunchState::class.java]
        assertSame("AndroidX factory application must match the isolated test application",app,state.getApplication<android.app.Application>())
        repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }
        assertTrue("state=${activity.get().lifecycle.currentState} complete=${state.complete} auto=${state.autoConnect} attempted=${state.liveAttempted} visible=${app.visible} suppressed=${app.autoSuppressed} reportBusy=${app.reports.busy} reportError=${app.reports.error}",app.starting)
        assertEquals(CollectionService.START,shadowOf(app).nextStartedService?.action)
        val launch=ViewModelProvider(activity.get())[LaunchState::class.java]
        launch.brandDone=true
        activity.recreate()
        assertSame(launch,ViewModelProvider(activity.get())[LaunchState::class.java])
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertNull(shadowOf(app).nextStartedService)
        app.starting=false
        app.autoSuppressed=true // Set by the existing app and notification Stop finalizers.
        activity.pause().stop().start().resume()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertNull(shadowOf(app).nextStartedService)
        assertFalse(app.starting)
        activity.pause().stop().destroy()
    }
}
