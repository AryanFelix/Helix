package dev.helix

import android.content.Context
import android.os.Build
import androidx.compose.runtime.*
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import kotlinx.coroutines.*
import java.io.File
import java.time.Instant

val exerciseWritePermission = HealthPermission.getWritePermission(ExerciseSessionRecord::class)

fun ActivityKind.exerciseType(): Int = when(this) {
    ActivityKind.WALK -> ExerciseSessionRecord.EXERCISE_TYPE_WALKING
    ActivityKind.RUN -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
    ActivityKind.RIDE -> ExerciseSessionRecord.EXERCISE_TYPE_BIKING
    ActivityKind.STRENGTH -> ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING
    ActivityKind.OTHER -> ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT
}
fun localKind(type: Int): ActivityKind? = ActivityKind.entries.firstOrNull {it.exerciseType()==type}
fun LocalActivity.canShare() = end==ActivityEnd.COMPLETED && duration>0 && !shared
fun LocalActivity.exerciseRecord(): ExerciseSessionRecord {
    require(end==ActivityEnd.COMPLETED && duration>0 && clientKey.isNotBlank())
    // Use the durable SQLite precision on the first write as well as after process recovery.
    val start=Instant.ofEpochMilli(started.toEpochMilli())
    return ExerciseSessionRecord(start,null,start.plusMillis(duration),null,
        Metadata.activelyRecorded(Device(type=Device.TYPE_PHONE),clientKey,1),kind.exerciseType())
}

enum class ShareOutcome { NOT_RUN, COMPLETE, DENIED, UNAVAILABLE, UPDATE_REQUIRED, UNSUPPORTED, RATE_LIMIT, TIMEOUT, CANCELLED, STORAGE_ERROR, API_ERROR }
fun ShareOutcome.label(): String = when(this) {
    ShareOutcome.NOT_RUN -> "Ready to share finished activities"
    ShareOutcome.COMPLETE -> "Saved to Health Connect"
    ShareOutcome.DENIED -> "Allow exercise sharing in Health Connect"
    ShareOutcome.UNAVAILABLE -> "Health Connect is unavailable"
    ShareOutcome.UPDATE_REQUIRED -> "Update Health Connect to share activities"
    ShareOutcome.UNSUPPORTED -> "Exercise sharing is unavailable"
    ShareOutcome.RATE_LIMIT -> "Health Connect is busy · try again later"
    ShareOutcome.TIMEOUT -> "Sharing timed out · retry safely"
    ShareOutcome.CANCELLED -> "Sharing paused · return to retry"
    ShareOutcome.STORAGE_ERROR -> "Could not save sharing progress · retry"
    ShareOutcome.API_ERROR -> "Could not confirm sharing · retry safely"
}
// No record kind, times, client key, values, origins or exception text can enter this schema.
data class ActivityShareReport(val outcome: ShareOutcome, val attempted: Int, val confirmed: Int) {
    fun render() = "Helix activity sharing report · schema 1\nApp: 2.7\nAndroid API: ${Build.VERSION.SDK_INT}\n"+
        "Destination: HEALTH_CONNECT\nResult: $outcome\nAttempted: $attempted\nConfirmed: $confirmed\nAmazfit: NOT_ASSESSED\n"
}
interface ExerciseGateway {
    fun availability(): ShareOutcome?
    suspend fun allowed(): Boolean
    suspend fun insert(activity: LocalActivity)
}
class AndroidExerciseGateway(private val context: Context) : ExerciseGateway {
    override fun availability(): ShareOutcome? = when(HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> null
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> ShareOutcome.UPDATE_REQUIRED
        else -> ShareOutcome.UNAVAILABLE
    }
    private fun client() = HealthConnectClient.getOrCreate(context)
    override suspend fun allowed() = exerciseWritePermission in client().permissionController.getGrantedPermissions()
    override suspend fun insert(activity: LocalActivity) {
        val response=client().insertRecords(listOf(activity.exerciseRecord()))
        check(response.recordIdsList.size==1 && response.recordIdsList.single().isNotBlank())
        // The returned provider ID is deliberately not retained or reported.
    }
}
fun shareFailure(e: Exception): ShareOutcome = when {
    e is SecurityException -> ShareOutcome.DENIED
    e is UnsupportedOperationException -> ShareOutcome.UNSUPPORTED
    Build.VERSION.SDK_INT>=34 && listOf(e,e.cause).any {
        it is android.health.connect.HealthConnectException && it.errorCode==android.health.connect.HealthConnectException.ERROR_RATE_LIMIT_EXCEEDED
    } -> ShareOutcome.RATE_LIMIT
    else -> ShareOutcome.API_ERROR
}

// Process-owned, foreground-only. Never blocks BLE or starts a new collection session.
class ActivitySharing(private val activities: LocalActivities, private val gateway: ExerciseGateway,
    private val scope: CoroutineScope, private val saveReport: suspend (String)->File,
    private val latestReport: suspend ()->File?) {
    var outcome by mutableStateOf(ShareOutcome.NOT_RUN)
        private set
    var file by mutableStateOf<File?>(null)
        private set
    var reportFailed by mutableStateOf(false)
        private set
    private var reportPending: String? = null
    private val reportLock=kotlinx.coroutines.sync.Mutex()
    private var loop: Job? = null
    private var visible=false
    private var entry=0L
    private var blocked=false
    private var enabling=false
    init {scope.launch {runCatching {latestReport()}.onSuccess {if(file==null)file=it}}}
    fun foreground(shown: Boolean) {
        visible=shown
        if(!shown) {loop?.cancel();loop=null;return}
        if(loop?.isActive==true)return
        entry++
        blocked=false
        loop=scope.launch {
            while(isActive) {
                if(!blocked && activities.ready && activities.sharingEnabled && activities.saving==0 && !activities.error)
                    sync()
                delay(1500)
            }
        }
    }
    fun request(ask: (Set<String>)->Unit) {
        if(enabling || activities.sharingBusy || !activities.ready || !visible)return
        scope.launch {
            try {
                val unavailable=gateway.availability()
                if(unavailable!=null) {outcome=unavailable;return@launch}
                if(gateway.allowed()) enable() else ask(setOf(exerciseWritePermission))
            } catch(e:Exception) {outcome=shareFailure(e)}
        }
    }
    fun approved() {scope.launch {
        try {if(gateway.allowed())enable() else {outcome=ShareOutcome.DENIED;blocked=true}}
        catch(e:Exception) {outcome=shareFailure(e)}
    }}
    private suspend fun enable() {
        if(enabling)return
        enabling=true
        try {
            if(activities.consent(true)) {blocked=false;outcome=ShareOutcome.NOT_RUN}
            else outcome=ShareOutcome.STORAGE_ERROR
        } finally {enabling=false}
    }
    fun disable() {
        if(enabling)return
        val previous=loop
        loop=null
        previous?.cancel()
        scope.launch {
            previous?.join()
            if(!activities.consent(false))outcome=ShareOutcome.STORAGE_ERROR
            if(visible)foreground(true)
        }
    }
    fun retry() {blocked=false;scope.launch {persistReport()}}
    internal suspend fun sync() {
        if(activities.sharingBusy || !activities.sharingEnabled || !visible || activities.saving!=0 || activities.error)return
        val queue=activities.records.filter {it.canShare()}.take(30)
        if(queue.isEmpty())return
        val startedEntry=entry
        activities.sharingBusy=true
        var attempted=0;var confirmed=0
        var result=ShareOutcome.COMPLETE
        try {
            withTimeout(60_000) {
                gateway.availability()?.let {result=it;return@withTimeout}
                if(!gateway.allowed()) {result=ShareOutcome.DENIED;return@withTimeout}
                for(item in queue) {
                    currentCoroutineContext().ensureActive()
                    if(!visible)throw CancellationException()
                    if(activities.records.none {it.clientKey==item.clientKey})continue
                    attempted++
                    gateway.insert(item)
                    // Do not acknowledge a timed-out/cancelled call: same client key is safe to retry.
                    currentCoroutineContext().ensureActive()
                    if(!activities.acknowledge(item.clientKey)) {result=ShareOutcome.STORAGE_ERROR;break}
                    confirmed++
                }
            }
        } catch(_:TimeoutCancellationException) {result=ShareOutcome.TIMEOUT}
        catch(e:CancellationException) {result=ShareOutcome.CANCELLED;throw e}
        catch(e:Exception) {result=shareFailure(e)}
        finally {
            outcome=result
            if(startedEntry==entry)blocked=result!=ShareOutcome.COMPLETE
            reportPending=ActivityShareReport(result,attempted,confirmed).render()
            withContext(NonCancellable) {persistReport()}
            activities.sharingBusy=false
        }
    }
    private suspend fun persistReport() {
        reportLock.lock()
        try {
            val text=reportPending ?: return
            try {file=saveReport(text);if(reportPending==text)reportPending=null;reportFailed=false}
            catch(_:Exception) {reportFailed=true}
        } finally {reportLock.unlock()}
    }
}
