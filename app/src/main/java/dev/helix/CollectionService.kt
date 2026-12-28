package dev.helix

import android.Manifest.permission.*
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
import android.os.*
import androidx.compose.runtime.*
import java.util.concurrent.Executors

// The Activity observes the service's session through this process-local reference.
// A foreground launch may reconnect after setup consent. Services never restart themselves after process death.
class HelixApp : Application() {
    val reports by lazy {
        ReportDelivery(ReportJournal(filesDir), Executors.newSingleThreadExecutor(), mainExecutor)
    }
    val activities by lazy { LocalActivities(ActivityDb(this), Executors.newSingleThreadExecutor(), mainExecutor) }
    val activitySharing by lazy {
        val store=ReportStore(java.io.File(filesDir,"reports"),activity=true)
        ActivitySharing(activities,AndroidExerciseGateway(this),
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob()+kotlinx.coroutines.Dispatchers.Main.immediate),
            {text -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {store.save(text)}},
            {kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {store.latest()}})
    }
    var autoSuppressed = false
    var strapRemembered by mutableStateOf(false)
        internal set
    override fun onCreate() {
        super.onCreate()
        strapRemembered = RememberedStrap(this).address() != null
    }
    fun forgetStrap() {
        RememberedStrap(this).forget()
        strapRemembered = RememberedStrap(this).address() != null
        status = if (strapRemembered) "Could not forget strap. Check storage." else "Choose your strap on the next Start."
    }
    var session by mutableStateOf<Session?>(null)
    var starting by mutableStateOf(false)
    var status by mutableStateOf("Ready")
    private var startedActivities = 0
    val visible get() = startedActivities > 0

    fun visibility(shown: Boolean) {
        val previouslyVisible = visible
        startedActivities += if (shown) 1 else -1
        if (visible != previouslyVisible) session?.visibility(visible)
    }

    fun failed(reason: EndReason, message: String) {
        starting = false
        status = message
        val now = SystemClock.elapsedRealtime()
        reports.save(DiagnosticReport(now).render(now, reason, Build.VERSION.SDK_INT)) {}
    }
}

class CollectionService : Service() {
    private val app get() = application as HelixApp
    private val handler = Handler(Looper.getMainLooper())
    private val notifications get() = getSystemService(NotificationManager::class.java)
    private var running: Session? = null
    private var lastLabel = ""
    private var stopAction = ""

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running != null) {
            if (intent?.action == stopAction) running?.stop(reason = EndReason.NOTIFICATION_STOPPED)
            return START_NOT_STICKY
        }
        if (intent?.action != START || !app.starting) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        stopAction = "dev.helix.STOP.${SystemClock.elapsedRealtimeNanos()}"
        try {
            if (checkSelfPermission(BLUETOOTH_SCAN) != PERMISSION_GRANTED ||
                checkSelfPermission(BLUETOOTH_CONNECT) != PERMISSION_GRANTED) {
                throw SecurityException()
            }
            notifications.createNotificationChannel(
                NotificationChannel(CHANNEL, "Bluetooth collection", NotificationManager.IMPORTANCE_LOW)
            )
            startForeground(ID, notification("Starting Bluetooth"), FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } catch (_: SecurityException) {
            app.failed(EndReason.PERMISSION_REVOKED, "Check Nearby devices access and try again.")
            stopSelf()
            return START_NOT_STICKY
        } catch (_: IllegalStateException) {
            app.failed(EndReason.SERVICE_UNAVAILABLE, "Open Helix and try Start again.")
            stopSelf()
            return START_NOT_STICKY
        }
        val session = Session(applicationContext, app.reports) { message ->
            if (running != null) {
                app.status = message
                running = null
                app.session = null
                handler.removeCallbacksAndMessages(null)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        running = session
        app.session = session
        app.starting = false
        session.start(app.visible)
        pulse.run()
        return START_NOT_STICKY
    }

    // Separate from the BLE handler so link cleanup cannot cancel the monitor.
    private val pulse = object : Runnable {
        override fun run() {
            val session = running ?: return
            if (!session.active) return
            session.tick()
            app.activities.tick()
            if (!session.active) return
            val label = when {
                app.activities.active != null -> if (session.freshness == Quality.FRESH) "Recording activity" else "Activity · waiting for heart rate"
                session.streaming -> when (session.freshness) {
                    Quality.FRESH -> "Collecting"
                    Quality.STALE -> "Connected · waiting for data"
                    else -> "Connected"
                }
                session.started != null -> "Connecting or retrying"
                else -> "Scanning or awaiting selection"
            }
            if (label != lastLabel && notifications.areNotificationsEnabled() &&
                checkSelfPermission(POST_NOTIFICATIONS) == PERMISSION_GRANTED) {
                notifications.notify(ID, notification(label))
                lastLabel = label
            }
            handler.postDelayed(this, 1000)
        }
    }

    private fun notification(label: String): Notification {
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1,
            Intent(this, CollectionService::class.java).setAction(stopAction),
            PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_helix)
            .setContentTitle("Helix Bluetooth")
            .setContentText(label)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(Notification.Action.Builder(null, "Open Helix", open).build())
            .addAction(Notification.Action.Builder(null, "Stop and save", stop).build())
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        running?.stop("Collection interrupted", EndReason.INTERRUPTED)
        if (app.session === running) app.session = null
        running = null
        super.onDestroy()
    }

    companion object {
        const val START = "dev.helix.START"
        private const val CHANNEL = "collection"
        private const val ID = 1
    }
}
