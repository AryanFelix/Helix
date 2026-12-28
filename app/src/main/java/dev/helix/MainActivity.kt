package dev.helix

import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.health.connect.client.PermissionController
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.Manifest.permission.POST_NOTIFICATIONS
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.app.NotificationManager
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.*
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider

class MainActivity : ComponentActivity() {
    private val history by viewModels<HistoryCheck>()
    private val launch by viewModels<LaunchState>()
    private var startup: Job? = null
    private val healthPermission = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        if (!launch.complete) {
            launch.pendingHistory = true
            launch.step = SetupStep.BLUETOOTH
        } else history.approved()
    }

    private val exercisePermission = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        app.activitySharing.approved()
    }
    private val app get() = application as HelixApp
    private val required = arrayOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
    private var resumeCount by mutableIntStateOf(0)
    private var notificationsEnabled by mutableStateOf(true)
    private val permission = registerForActivityResult(RequestMultiplePermissions()) {
        updateNotifications()
        if (!launch.complete) {
            if (!launch.finish()) {
                Toast.makeText(this, "Could not save setup. Check free storage and retry.", Toast.LENGTH_LONG).show()
                return@registerForActivityResult
            }
            activate()
        } else if (required.all { checkSelfPermission(it) == PERMISSION_GRANTED }) startCollection()
        else if (app.session == null && !app.starting && !app.reports.busy && !app.reports.error)
            app.failed(EndReason.PERMISSION_DENIED, "Allow Nearby devices in Settings to connect.")
    }

    private fun startCollection() {
        if (!app.visible || app.session != null || app.starting || app.reports.busy || app.reports.error) return
        if (!required.all { checkSelfPermission(it) == PERMISSION_GRANTED }) return
        launch.liveAttempted = true
        app.autoSuppressed = false
        app.starting = true
        try {
            startForegroundService(Intent(this, CollectionService::class.java).setAction(CollectionService.START))
        } catch (_: IllegalStateException) {
            app.failed(EndReason.SERVICE_UNAVAILABLE, "Keep Helix open while connecting and retry.")
        } catch (_: SecurityException) {
            app.failed(EndReason.SERVICE_UNAVAILABLE, "Service unavailable. Check permissions.")
        }
    }

    private fun activate() {
        if (!launch.complete || !app.visible) return
        history.foreground(true)
        if (launch.pendingHistory) { launch.pendingHistory = false; history.approved() }
        startup?.cancel()
        startup = lifecycleScope.launch {
            repeat(50) {
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) { delay(100); return@repeat }
                if (!launch.autoConnect || launch.liveAttempted || app.autoSuppressed || app.session != null || app.starting) return@launch
                if (!required.all { checkSelfPermission(it) == PERMISSION_GRANTED }) return@launch
                if (app.reports.busy) { delay(100); return@repeat }
                if (!app.reports.error) startCollection()
                return@launch
            }
        }
    }

    private fun updateNotifications() {
        notificationsEnabled = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) app.autoSuppressed = false
        setContent {
            HelixTheme {
                Surface(Modifier.fillMaxSize()) {
                    LaunchScreen(launch, history.busy,
                        beginPermissions = {
                            launch.step = SetupStep.HEALTH
                            history.start { healthPermission.launch(it) }
                        }, continueBluetooth = {
                            launch.step = SetupStep.BLUETOOTH
                            permission.launch(required + POST_NOTIFICATIONS)
                        }, openGitHub = {
                            runCatching { startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/AryanFelix/Helix".toUri())) }
                        }) {
                        HelixScreen(app, notificationsEnabled, resumeCount,
                            start = { permission.launch(required + POST_NOTIFICATIONS) },
                            share = { shareReport() }, history = history,
                            checkHistory = { history.start { healthPermission.launch(it) } },
                            shareHistory = { shareReport(history.file) }, shareActivity = {shareReport(app.activitySharing.file)},
                            enableActivitySharing = {app.activitySharing.request {exercisePermission.launch(it)}}, autoLive = launch.autoConnect,
                            setAutoLive = { enabled -> launch.autoConnect(enabled); if (enabled) { app.autoSuppressed = false; launch.liveAttempted = false; activate() } })
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        app.visibility(true)
    }

    override fun onResume() {
        super.onResume()
        resumeCount++
        app.activitySharing.foreground(true)
        updateNotifications()
        activate()
    }

    override fun onStop() {
        startup?.cancel()
        app.activitySharing.foreground(false)
        history.foreground(false)
        app.visibility(false)
        super.onStop()
    }

    internal fun shareReport(file: java.io.File? = app.reports.latest) {
        try {
            if (file == null || !file.isFile || !file.canRead()) {
                Toast.makeText(this, "Saved report unavailable. Please repeat the test.", Toast.LENGTH_LONG).show()
                return
            }
            val uri = FileProvider.getUriForFile(this, "$packageName.reports", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("Helix diagnostic", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, "Share Helix diagnostic (.txt)"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No app is available to share the report.", Toast.LENGTH_LONG).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, "Access to the report was denied.", Toast.LENGTH_LONG).show()
        } catch (_: IllegalArgumentException) {
            Toast.makeText(this, "Report could not be opened for sharing.", Toast.LENGTH_LONG).show()
        }
    }
}
