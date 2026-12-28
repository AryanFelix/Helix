package dev.helix

import androidx.activity.compose.setContent
import java.time.Instant
import java.util.concurrent.Executor
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

class LocalActivityTest {
    private class Storage : ActivityStorage {
        val rows=mutableMapOf<Long,LocalActivity>()
        var fail=false
        var loadFailure=false
        var clearFailure=false
        var writes=0
        override fun restore():List<LocalActivity> {if(loadFailure)throw java.io.IOException();return rows.values.toList()}
        override fun put(value:LocalActivity) { if(fail)throw java.io.IOException();writes++;rows[value.id]=value }
        override fun clear(){if(clearFailure)throw java.io.IOException();rows.clear()}
    }
    private val direct=Executor {it.run()}
    @Test fun explicitStartDistinctLiveReceiptsAndIdempotentFinish() {
        var clock=100L
        val store=Storage()
        val activities=LocalActivities(store,direct,direct,{clock},{Instant.EPOCH})
        assertFalse(activities.start(ActivityKind.WALK,false))
        assertTrue(activities.start(ActivityKind.WALK,true))
        assertFalse(activities.start(ActivityKind.RUN,true))
        activities.observe(99,180) // Before the activity.
        activities.observe(101,60)
        activities.observe(101,220) // Duplicate receipt timestamp.
        activities.observe(103,0) // No physiological reading.
        activities.observe(104,100)
        clock=20_100;activities.tick()
        assertEquals(20_000,activities.active!!.duration)
        assertEquals(2,store.writes) // Start and one bounded checkpoint.
        activities.finish();activities.finish()
        assertEquals(1,activities.records.size)
        assertEquals(80.0,activities.records.single().average!!,0.0)
        assertEquals(ActivityEnd.COMPLETED,store.rows.values.single().end)
        assertTrue(activities.start(ActivityKind.RUN,true))
        clock+=1000;activities.finish(interrupted=true)
        assertNull(activities.records.first().average)
        assertEquals(ActivityEnd.INTERRUPTED,activities.records.first().end)
    }
    @Test fun failedFinalSaveRetainsRetryStateAndDoesNotStartAnotherActivity() {
        var clock=0L
        val store=Storage()
        val activities=LocalActivities(store,direct,direct,{clock},{Instant.EPOCH})
        activities.start(ActivityKind.RIDE,true)
        activities.observe(1,70)
        store.fail=true;clock=10_000;activities.finish()
        assertTrue(activities.error)
        assertEquals(ActivityEnd.RUNNING,store.rows.values.single().end)
        assertFalse(activities.start(ActivityKind.WALK,true))
        store.fail=false;activities.retry()
        assertFalse(activities.error)
        assertEquals(10_000,store.rows.values.single().duration)
        assertEquals(ActivityEnd.COMPLETED,store.rows.values.single().end)
    }
    @Test fun queuedWritesAreSerializedAndStartingWaitsForPersistence() {
        val queue=java.util.ArrayDeque<Runnable>()
        val executor=Executor {queue.add(it)}
        var clock=100L
        val activities=LocalActivities(Storage(),executor,direct,{clock},{Instant.EPOCH})
        assertFalse(activities.start(ActivityKind.WALK,true))
        queue.remove().run()
        assertTrue(activities.start(ActivityKind.WALK,true))
        repeat(10) {clock+=15_000;activities.tick()}
        assertEquals(1,queue.size) // Slow storage cannot build an unbounded checkpoint queue.
        activities.finish()
        assertEquals(2,queue.size) // The final snapshot must follow the in-flight start write.
        assertFalse(activities.start(ActivityKind.RUN,true))
        while(queue.isNotEmpty())queue.remove().run()
        assertTrue(activities.start(ActivityKind.RUN,true))
    }
    @Test fun loadAndDeletionFailuresHaveDifferentRetryPaths() {
        val store=Storage().apply {loadFailure=true}
        val activities=LocalActivities(store,direct,direct,{100L},{Instant.EPOCH})
        assertFalse(activities.ready)
        assertEquals(ActivityStorageIssue.LOAD,activities.problem)
        store.loadFailure=false;activities.retry()
        assertTrue(activities.ready)
        assertTrue(activities.start(ActivityKind.WALK,true));activities.finish()
        store.clearFailure=true;activities.clear()
        assertEquals(ActivityStorageIssue.CLEAR,activities.problem)
        assertEquals(1,activities.records.size)
        store.clearFailure=false;activities.retry()
        assertTrue(activities.records.isEmpty());assertFalse(activities.error)
    }
    @Test fun brandMotionHasNoPositionJumpsAtPhaseBoundaries() {
        assertEquals(0f,brandWordAlpha(.2f),0f)
        assertEquals(1f,brandWordAlpha(.5f),0f)
        assertEquals(0f,brandDisplacement(0f),0f)
        assertEquals(1f,brandDisplacement(.5f),0f)
        assertEquals(0f,brandDisplacement(1f),0f)
        for(edge in listOf(.12f,.38f,.62f))assertEquals(brandDisplacement(edge-.0001f),brandDisplacement(edge+.0001f),.002f)
        assertTrue((0..100).all {brandDisplacement(it/100f) in 0f..1f})
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ActivityPersistenceTest {
    @Test fun interruptedRecoveryIsBoundedAndNeverInfersElapsedTimeFromWallClock() {
        val app=RuntimeEnvironment.getApplication()
        ActivityDb(app).use {db ->
            for(i in 1..35)db.put(LocalActivity(i.toLong(),ActivityKind.WALK,Instant.EPOCH,
                duration=15_000,count=1,total=60,low=60,high=60,end=if(i==35)ActivityEnd.RUNNING else ActivityEnd.COMPLETED))
        }
        ActivityDb(app).use {db ->
            val rows=db.restore()
            assertEquals(30,rows.size)
            assertEquals(ActivityEnd.INTERRUPTED,rows.first().end)
            assertEquals(15_000,rows.first().duration)
            assertEquals(rows,db.restore()) // No duplicate recovery records.
            val columns=db.readableDatabase.rawQuery("PRAGMA table_info(activities)",null).use {c->buildList {while(c.moveToNext())add(c.getString(1))}}
            assertFalse(columns.any {it in setOf("address","device","route","notes","title","packets")})
            db.clear();assertTrue(db.restore().isEmpty())
        }
        DashboardDb(app).use {assertTrue(it.load().isEmpty())}
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ActivityServiceTest {
    @Test fun serviceOwnsHiddenTimerAndNotificationStopFinishesLocalActivityOnce() {
        val app=RuntimeEnvironment.getApplication() as HelixApp
        val shadow=org.robolectric.Shadows.shadowOf(app)
        shadow.grantPermissions(android.Manifest.permission.BLUETOOTH_SCAN,android.Manifest.permission.BLUETOOTH_CONNECT)
        val adapter=app.getSystemService(android.bluetooth.BluetoothManager::class.java).adapter
        org.robolectric.Shadows.shadowOf(adapter).setState(android.bluetooth.BluetoothAdapter.STATE_ON)
        fun await(test:()->Boolean) {
            repeat(700) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();if(test())return;Thread.sleep(10)}
            fail("Synthetic activity I/O did not finish")
        }
        await { !app.reports.busy&&app.activities.ready }
        app.visibility(true);app.starting=true
        val controller=Robolectric.buildService(CollectionService::class.java).create()
        val service=controller.get()
        service.onStartCommand(android.content.Intent(app,CollectionService::class.java).setAction(CollectionService.START),0,1)
        val session=app.session!!
        session.streaming=true // Synthetic service state, not a real Bluetooth subscription.
        assertTrue(app.activities.start(ActivityKind.STRENGTH,true))
        app.activities.observe(android.os.SystemClock.elapsedRealtime()+1,137)
        val notification=org.robolectric.Shadows.shadowOf(service).lastForegroundNotification
        val stop=org.robolectric.Shadows.shadowOf(notification.actions.last().actionIntent).savedIntent
        app.visibility(false)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(11))
        assertTrue(app.activities.active!!.duration>=10_000)
        service.onStartCommand(stop,0,2)
        service.onStartCommand(stop,0,3)
        await {!app.reports.busy&&app.activities.saving==0}
        assertNull(app.activities.active)
        assertEquals(1,app.activities.records.size)
        assertEquals(137.0,app.activities.records.single().average!!,0.0)
        assertEquals(ActivityEnd.COMPLETED,app.activities.records.single().end)
        assertFalse(app.reports.latest!!.readText().contains("STRENGTH"))
        assertFalse(app.reports.latest!!.readText().contains("137 bpm"))
        controller.destroy()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w411dp-h890dp-night-xxhdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class ReducedMotionTest {
    @Test fun disabledSystemAnimationsDoNotDelayContent() {
        val animator=android.animation.ValueAnimator::class.java
        val scale=org.robolectric.util.ReflectionHelpers.getStaticField<Float>(animator,"sDurationScale")
        fun duration(value:Float) {org.robolectric.util.ReflectionHelpers.callStaticMethod<Any?>(animator,"setDurationScale",
            org.robolectric.util.ReflectionHelpers.ClassParameter.from(java.lang.Float.TYPE,value))}
        duration(0f)
        try {
            assertFalse(android.animation.ValueAnimator.areAnimatorsEnabled())
            val state=LaunchState(RuntimeEnvironment.getApplication()).apply {step=SetupStep.COMPLETE}
            val host=Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
            host.setContentForTest(state)
            repeat(10) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(16))
                Thread.sleep(5)
            }
            assertTrue(state.brandDone)
            host.finish()
        } finally {duration(scale)}
    }
}
private fun androidx.activity.ComponentActivity.setContentForTest(state:LaunchState) {
    setContent { HelixTheme { LaunchScreen(state,false,{},{},{}) {androidx.compose.material3.Text("Synthetic Home")} } }
}
