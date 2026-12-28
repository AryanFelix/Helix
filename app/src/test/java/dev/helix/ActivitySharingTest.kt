package dev.helix

import java.time.*
import java.util.concurrent.Executor
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import androidx.health.connect.client.records.metadata.Metadata

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ActivitySharingTest {
    private class Store : ActivityStorage {
        val rows=linkedMapOf<Long,LocalActivity>()
        var consent=false;var failAck=false;var failConsent=false
        override fun restore()=rows.values.toList()
        override fun put(value:LocalActivity) {rows[value.id]=value}
        override fun clear() {rows.clear()}
        override fun sharingEnabled()=consent
        override fun sharingEnabled(enabled:Boolean) {if(failConsent)throw java.io.IOException();consent=enabled}
        override fun markShared(key:String) {
            if(failAck)throw java.io.IOException()
            val value=rows.values.single {it.clientKey==key};rows[value.id]=value.copy(shared=true)
        }
    }
    private class Gateway : ExerciseGateway {
        var granted=true;var available:ShareOutcome?=null;var fail:Exception?=null
        val written=mutableMapOf<String,LocalActivity>();var calls=0
        var hold:CompletableDeferred<Unit>?=null
        override fun availability()=available
        override suspend fun allowed()=granted
        override suspend fun insert(activity:LocalActivity) {
            calls++;fail?.let {throw it};written[activity.clientKey]=activity;hold?.await()
        }
    }
    private val direct=Executor {it.run()}
    private var clock=0L
    private fun local(store:Store)=LocalActivities(store,direct,direct,{clock},{Instant.parse("2026-10-11T23:59:50Z")})
    private fun finished(local:LocalActivities,kind:ActivityKind=ActivityKind.WALK) {
        assertTrue(local.start(kind,true));clock+=20_000;local.finish()
    }
    private fun sharing(local:LocalActivities,gateway:Gateway,scope:CoroutineScope,output:MutableList<String>) =
        ActivitySharing(local,gateway,scope,{text->output.add(text);java.io.File("synthetic.txt")},{null})

    @Test fun optInRetriesAndCrashAfterInsertKeepOneStableProviderRecord()=runBlocking {
        val store=Store();val local=local(store);val gateway=Gateway();val output=mutableListOf<String>()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val sharing=sharing(local,gateway,scope,output)
        finished(local)
        sharing.foreground(true)
        assertEquals(0,gateway.calls) // Never infer consent from a system grant.
        sharing.request {fail("Already granted")}
        yield()
        store.failAck=true
        sharing.sync()
        assertEquals(ShareOutcome.STORAGE_ERROR,sharing.outcome)
        assertFalse(local.records.single().shared)
        assertEquals(1,gateway.written.size)
        sharing.foreground(false);scope.cancel()
        store.failAck=false
        val recovered=local(store)
        val nextScope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val next=sharing(recovered,gateway,nextScope,output)
        next.foreground(true);yield()
        assertTrue(recovered.records.single().shared)
        assertEquals(1,gateway.written.size)
        assertEquals(2,gateway.calls)
        next.sync();assertEquals(2,gateway.calls)
        assertEquals(ShareOutcome.COMPLETE,next.outcome)
        nextScope.cancel()
    }
    @Test fun deniedUnavailableAndInterruptedSessionsNeverMasqueradeAsShared()=runBlocking {
        val store=Store().apply {consent=true};val local=local(store);val gateway=Gateway().apply {granted=false}
        finished(local)
        assertTrue(local.start(ActivityKind.RUN,true));clock+=10_000;local.finish(true)
        val output=mutableListOf<String>();val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val sharing=sharing(local,gateway,scope,output)
        sharing.foreground(true);yield()
        assertEquals(ShareOutcome.DENIED,sharing.outcome);assertEquals(0,gateway.calls)
        gateway.granted=true;gateway.available=ShareOutcome.UPDATE_REQUIRED;sharing.sync()
        assertEquals(ShareOutcome.UPDATE_REQUIRED,sharing.outcome);assertEquals(0,gateway.calls)
        gateway.available=null;sharing.sync()
        assertEquals(1,gateway.calls);assertTrue(local.records.last().shared)
        assertFalse(local.records.first().shared)
        assertFalse(local.records.first().canShare())
        sharing.disable();yield();assertFalse(store.consent)
        finished(local);sharing.sync();assertEquals(1,gateway.calls)
        assertTrue(output.none {it.contains("RUN")||it.contains("2026")||it.contains(local.records.first().clientKey)})
        scope.cancel()
    }
    @Test fun hidingCancelsInFlightAndDeletionWaitsForSharing()=runBlocking {
        val store=Store().apply {consent=true};val local=local(store);finished(local)
        val gateway=Gateway().apply {hold=CompletableDeferred()}
        val output=mutableListOf<String>();val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val sharing=sharing(local,gateway,scope,output)
        sharing.foreground(true);yield()
        assertTrue(local.sharingBusy)
        local.clear();assertEquals(1,local.records.size)
        sharing.foreground(false);yield()
        assertEquals(ShareOutcome.CANCELLED,sharing.outcome);assertFalse(local.sharingBusy)
        assertFalse(local.records.single().shared)
        gateway.hold=null;sharing.foreground(true);yield()
        assertTrue(local.records.single().shared);assertEquals(1,gateway.written.size)
        scope.cancel()
    }
    @Test fun saveFailureRetainsReportAndConsentFailureNeverEnablesSharing()=runBlocking {
        val store=Store().apply {failConsent=true};val local=local(store);finished(local)
        val gateway=Gateway();val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        var failReport=true;val reports=mutableListOf<String>()
        val sharing=ActivitySharing(local,gateway,scope,{if(failReport)throw java.io.IOException();reports.add(it);java.io.File("synthetic.txt")},{null})
        sharing.foreground(true);sharing.request {fail("Granted")};yield()
        assertFalse(local.sharingEnabled);assertEquals(ShareOutcome.STORAGE_ERROR,sharing.outcome)
        store.failConsent=false;sharing.request {};yield();sharing.sync()
        assertTrue(local.records.single().shared);assertTrue(sharing.reportFailed);assertNull(sharing.file)
        failReport=false;sharing.retry();yield()
        assertFalse(sharing.reportFailed);assertEquals(1,reports.size)
        assertEquals(1,gateway.calls)
        scope.cancel()
    }
    @Test fun revocationDuringInsertAndTurningOffCancelWithoutFalseAcknowledgement()=runBlocking {
        val store=Store().apply {consent=true};val local=local(store);finished(local)
        val gateway=Gateway().apply {fail=SecurityException("synthetic private exception text")}
        val output=mutableListOf<String>();val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val sharing=sharing(local,gateway,scope,output)
        sharing.foreground(true);yield()
        assertEquals(ShareOutcome.DENIED,sharing.outcome);assertFalse(local.records.single().shared)
        assertFalse(output.single().contains("synthetic private"))
        gateway.fail=null;gateway.hold=CompletableDeferred()
        sharing.foreground(false);sharing.foreground(true);yield()
        assertTrue(local.sharingBusy)
        sharing.disable();yield()
        assertFalse(local.sharingBusy);assertFalse(store.consent);assertFalse(local.records.single().shared)
        assertEquals(ShareOutcome.CANCELLED,sharing.outcome)
        scope.cancel()
    }
    @Test fun returningBeforeCancelledReportFinishesStillRetriesInTheNewEntry()=runBlocking {
        val store=Store().apply {consent=true};val local=local(store);finished(local)
        val gateway=Gateway().apply {hold=CompletableDeferred()}
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val reportGate=CompletableDeferred<Unit>()
        val sharing=ActivitySharing(local,gateway,scope,{reportGate.await();java.io.File("synthetic.txt")},{null})
        sharing.foreground(true);yield()
        sharing.foreground(false);yield()
        assertTrue(local.sharingBusy) // Cancelled batch is still persisting its sanitized report.
        gateway.hold=null;sharing.foreground(true)
        reportGate.complete(Unit)
        withTimeout(4000) {while(!local.records.single().shared)delay(10)}
        assertEquals(1,gateway.written.size)
        assertEquals(ShareOutcome.COMPLETE,sharing.outcome)
        scope.cancel()
    }
    @Test fun sdkMappingExcludesPrivateSummaryValuesAndReportsAreAllowlisted() {
        val item=LocalActivity(1,ActivityKind.RUN,Instant.parse("2026-01-01T23:59:59Z"),duration=2000,
            count=3,total=279,low=90,high=96,end=ActivityEnd.COMPLETED,clientKey="synthetic-private-key")
        val record=item.exerciseRecord()
        assertEquals(item.started.plusSeconds(2),record.endTime)
        assertEquals(item.clientKey,record.metadata.clientRecordId)
        assertEquals(1,record.metadata.clientRecordVersion)
        assertEquals(Metadata.RECORDING_METHOD_ACTIVELY_RECORDED,record.metadata.recordingMethod)
        assertNull(record.title);assertNull(record.notes);assertTrue(record.segments.isEmpty())
        assertNull(record.metadata.device!!.manufacturer);assertNull(record.metadata.device!!.model)
        for(outcome in ShareOutcome.entries) {
            val report=ActivityShareReport(outcome,3,2).render()
            assertFalse(report.contains(item.clientKey));assertFalse(report.contains(item.started.toString()))
            assertFalse(report.contains("bpm"));assertFalse(report.contains("279"));assertFalse(report.contains("dev.helix"))
        }
    }
    @Test fun outboundSnapshotIsIdenticalBeforeAndAfterSqliteTimePrecisionRoundTrip() {
        val first=LocalActivity(1,ActivityKind.RUN,Instant.parse("2026-01-01T23:59:59.123456789Z"),
            duration=2345,end=ActivityEnd.COMPLETED,clientKey="synthetic-stable-key")
        val restored=first.copy(started=Instant.ofEpochMilli(first.started.toEpochMilli()))
        assertEquals(first.exerciseRecord(),restored.exerciseRecord())
        assertEquals(Instant.parse("2026-01-01T23:59:59.123Z"),first.exerciseRecord().startTime)
        assertEquals(Instant.parse("2026-01-02T00:00:01.468Z"),first.exerciseRecord().endTime)
    }
    @Test fun quickStartUsesDistinctRecentTypesAndLabelsFallbacksHonestly() {
        val now=Instant.EPOCH
        val local=listOf(LocalActivity(1,ActivityKind.WALK,now,end=ActivityEnd.COMPLETED),
            LocalActivity(2,ActivityKind.RUN,now.plusSeconds(10),end=ActivityEnd.COMPLETED))
        val imported=listOf(Workout(now.plusSeconds(20),now.plusSeconds(25),ActivityKind.RIDE.exerciseType()),
            Workout(now.minusSeconds(10),now,ActivityKind.WALK.exerciseType()),Workout(now,now.plusSeconds(1),9999))
        val result=recentActivityKinds(local,imported)
        assertEquals(listOf(ActivityKind.RIDE,ActivityKind.RUN,ActivityKind.WALK,ActivityKind.STRENGTH),result.map {it.kind})
        assertEquals(listOf(true,true,true,false),result.map {it.recent})
        assertEquals(4,recentActivityKinds(emptyList(),emptyList()).size)
        assertTrue(recentActivityKinds(emptyList(),emptyList()).none {it.recent})
        assertFalse(imported.first().passive())
        assertTrue(imported.first().copy(method=Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED).passive())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ActivityMigrationTest {
    @Test fun v1SessionsSurviveWithDurableUniqueRetryKeysAndAckSurvivesStaleWrites() {
        val app=RuntimeEnvironment.getApplication()
        val old=app.openOrCreateDatabase("local-activities.db",0,null)
        old.execSQL("CREATE TABLE activities(id INTEGER PRIMARY KEY,kind TEXT,started INTEGER,duration INTEGER,n INTEGER,total INTEGER,low INTEGER,high INTEGER,result TEXT)")
        old.execSQL("INSERT INTO activities VALUES(1,'WALK',0,1000,1,60,60,60,'COMPLETED')")
        old.execSQL("INSERT INTO activities VALUES(2,'RUN',0,2000,0,0,NULL,NULL,'RUNNING')")
        old.version=1;old.close()
        ActivityDb(app).use {db ->
            val values=db.restore()
            assertEquals(2,values.map {it.clientKey}.distinct().size)
            assertEquals(ActivityEnd.INTERRUPTED,values.first().end)
            val item=values.last();db.markShared(item.clientKey);db.put(item)
            assertTrue(db.restore().last().shared)
            assertEquals(values.map {it.clientKey},db.restore().map {it.clientKey})
            assertFalse(db.sharingEnabled());db.sharingEnabled(true);assertTrue(db.sharingEnabled())
            db.clear();assertTrue(db.restore().isEmpty())
            val fresh=LocalActivity(1,ActivityKind.WALK,Instant.EPOCH,end=ActivityEnd.COMPLETED)
            assertNotEquals(item.clientKey,fresh.clientKey);db.put(fresh);assertFalse(db.restore().single().shared)
        }
    }
    @Test fun importedV5MigrationKeepsOldProjectionsAndDoesNotInventAutomaticDetection() {
        val app=RuntimeEnvironment.getApplication()
        DashboardDb(app).use {db ->
            db.writableDatabase.execSQL("DROP TABLE workouts")
            db.writableDatabase.execSQL("CREATE TABLE workouts(slot INTEGER PRIMARY KEY,started INTEGER,ended INTEGER,sport INTEGER)")
            db.writableDatabase.execSQL("INSERT INTO workouts VALUES(0,0,1000,56)")
            db.writableDatabase.version=5
        }
        DashboardDb(app).use {db ->
            val method=db.readableDatabase.compileStatement("SELECT method FROM workouts").simpleQueryForLong()
            assertEquals(0,method)
            val week=Week(Instant.parse("2026-01-10T12:00:00Z"),ZoneOffset.UTC)
            val workout=Workout(week.start,week.start.plusSeconds(60),56,Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED)
            val series=Series(List(7){null},week.first,"Z",week.end,listOf(workout))
            db.replace(mapOf(Tile.EXERCISE to series),mapOf(Tile.EXERCISE to "COMPLETE"))
            assertEquals(workout,db.load().getValue(Tile.EXERCISE).first!!.workouts.single())
            db.clear();assertTrue(db.load().isEmpty())
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ActivityReportRetentionTest {
    @Test fun threeKindsStayDistinctBoundedAndRestoreTheirLatestReport() {
        val root=java.io.File(RuntimeEnvironment.getApplication().filesDir,"reports")
        val ble=ReportStore(root);val history=ReportStore(root,history=true);val sharing=ReportStore(root,activity=true)
        val b=ble.save("Synthetic Bluetooth technical fixture")
        val h=history.save("Synthetic history technical fixture")
        repeat(30) {sharing.save(ActivityShareReport(ShareOutcome.COMPLETE,1,1).render())}
        assertTrue(b.isFile);assertTrue(h.isFile)
        assertEquals(10,root.listFiles()!!.count {it.extension=="txt"})
        assertEquals(sharing.latest(),ReportStore(root,activity=true).latest())
        assertNotEquals(ble.latest(),sharing.latest());assertNotEquals(history.latest(),sharing.latest())
        val provider=org.robolectric.Robolectric.setupContentProvider(DiagnosticFileProvider::class.java)
        val uri=androidx.core.content.FileProvider.getUriForFile(RuntimeEnvironment.getApplication(),"dev.helix.reports",sharing.latest()!!)
        assertEquals("text/plain",provider.getType(uri))
        provider.openFile(uri,"r")!!.close()
        assertTrue(runCatching {provider.openFile(uri,"w")}.isFailure)
        val info=RuntimeEnvironment.getApplication().packageManager.resolveContentProvider("dev.helix.reports",0)!!
        assertFalse(info.exported);assertTrue(info.grantUriPermissions)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ActivitySharingServiceTest {
    @Test fun sharingAndVisibilityDoNotStopOrDuplicateTheBleOwner() {
        val app=RuntimeEnvironment.getApplication() as HelixApp
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.BLUETOOTH_SCAN,android.Manifest.permission.BLUETOOTH_CONNECT)
        org.robolectric.Shadows.shadowOf(app.getSystemService(android.bluetooth.BluetoothManager::class.java).adapter).setState(android.bluetooth.BluetoothAdapter.STATE_ON)
        fun await(test:()->Boolean) {
            repeat(700) {org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();if(test())return;Thread.sleep(10)}
            fail("Synthetic asynchronous sharing did not finish")
        }
        await {app.activities.ready&&!app.reports.busy}
        app.visibility(true);app.starting=true
        val controller=Robolectric.buildService(CollectionService::class.java).create()
        controller.get().onStartCommand(android.content.Intent(app,CollectionService::class.java).setAction(CollectionService.START),0,1)
        val session=app.session!!
        assertTrue(app.activities.start(ActivityKind.WALK,true)) // Synthetic fresh state, no device claim.
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        app.activities.finish()
        await {app.activities.saving==0}
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val gateway=object:ExerciseGateway {
            override fun availability():ShareOutcome?=null
            override suspend fun allowed()=true
            override suspend fun insert(activity:LocalActivity)=Unit
        }
        val sharing=ActivitySharing(app.activities,gateway,scope,{java.io.File("synthetic.txt")},{null})
        sharing.foreground(true);sharing.request {fail("Synthetic permission already granted")}
        await {app.activities.sharingEnabled}
        await {app.activities.records.single().shared}
        assertSame(session,app.session);assertTrue(session.active)
        sharing.foreground(false);app.visibility(false)
        assertSame(session,app.session);assertTrue(session.active)
        scope.cancel();session.stop();await {!app.reports.busy};controller.destroy()
    }
}
