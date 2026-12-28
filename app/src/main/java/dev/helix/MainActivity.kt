package dev.helix

import androidx.activity.viewModels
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
import android.view.WindowManager.LayoutParams.FLAG_SECURE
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
    private val healthPermission = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { history.approved() }

    private val app get() = application as HelixApp
    private val required = arrayOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
    private var resumeCount by mutableIntStateOf(0)
    private var notificationsEnabled by mutableStateOf(true)
    private val permission = registerForActivityResult(RequestMultiplePermissions()) {
        updateNotifications()
        if (!app.visible || app.session != null || app.starting || app.reports.busy || app.reports.error)
            return@registerForActivityResult
        if (!required.all { checkSelfPermission(it) == PERMISSION_GRANTED }) {
            app.failed(EndReason.PERMISSION_DENIED, "Allow Nearby devices in Settings to scan.")
            return@registerForActivityResult
        }
        app.starting = true
        try {
            startForegroundService(Intent(this, CollectionService::class.java).setAction(CollectionService.START))
        } catch (_: IllegalStateException) {
            app.failed(EndReason.SERVICE_UNAVAILABLE, "Keep Helix open while starting and retry.")
        } catch (_: SecurityException) {
            app.failed(EndReason.SERVICE_UNAVAILABLE, "Service unavailable. Check permissions.")
        }
    }

    private fun updateNotifications() {
        notificationsEnabled = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(FLAG_SECURE)
        setContent {
            HelixTheme {
                Surface(Modifier.fillMaxSize()) {
                    HelixScreen(app, notificationsEnabled, resumeCount,
                        start = { permission.launch(required + POST_NOTIFICATIONS) },
                        share = { shareReport() }, history = history,
                        checkHistory = { history.start { healthPermission.launch(it) } },
                        shareHistory = { shareReport(history.file) })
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
        updateNotifications()
        history.foreground(true)
    }

    override fun onStop() {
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
