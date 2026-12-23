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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    private val history by viewModels<HistoryCheck>()
    private val healthPermission = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { history.approved() }

    private val app get() = application as HelixApp
    private val required = arrayOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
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
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF74E2C2))) {
                Surface(Modifier.fillMaxSize()) {
                    Diagnostic(app, notificationsEnabled,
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
        updateNotifications()
    }

    override fun onStop() {
        history.cancel()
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

private val clock = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())

@Composable
private fun Diagnostic(app: HelixApp, notificationsEnabled: Boolean, start: () -> Unit, share: () -> Unit,
                       history: HistoryCheck, checkHistory: () -> Unit, shareHistory: () -> Unit) {
    val session = app.session
    val reports = app.reports
    val now = session?.now ?: 0L
    val last = session?.sample
    val age = last?.let { (now - it.elapsed).coerceAtLeast(0) }
    val state = session?.freshness ?: Quality.DISCONNECTED
    val current = last?.reading?.takeIf { state == Quality.FRESH }
    val seconds = session?.started?.let { (now - it).coerceAtLeast(0) / 1000 } ?: 0
    val type = MaterialTheme.typography
    Column(Modifier.safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Helix  /  Dashboard", style = type.titleLarge)
        if (session != null) Text("Live · ${current?.bpm ?: "—"} bpm · ${state.name}", style = type.titleMedium)
        Text(session?.status ?: app.status, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(start, Modifier.weight(1f), enabled = session == null && !app.starting && !reports.busy && !reports.error) { Text("Start") }
            OutlinedButton({ session?.stop() }, Modifier.weight(1f), enabled = session?.active == true) { Text("Stop") }
        }
        // Keep delivery controls outside the scrolling device list, even after a long scan.
        when {
            reports.busy -> Text("Preparing report…")
            reports.error -> {
                Text("Report storage failed. Check free space, then retry before starting again.")
                Button(onClick = reports::retry) { Text("Retry report storage") }
            }
            session == null && reports.latest != null -> {
                Text(if (reports.incomplete) "Interrupted · incomplete report recovered."
                    else "Bluetooth report saved. No health readings or device identifiers.")
                Button(share, Modifier.fillMaxWidth()) { Text("Share report (.txt)") }
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Health Connect · history", style = type.titleMedium)
                        Text("Zepp sync determines freshness. Seven days of summaries including sleep windows and session HRV are saved privately. Keep Helix visible while refreshing.")
                        if (history.message.isNotEmpty()) Text(history.message)
                        if (history.busy) OutlinedButton(history::cancel) { Text("Cancel check") }
                        else {
                            Button(checkHistory) { Text("Refresh history") }
                            if (history.file != null) OutlinedButton(shareHistory) { Text("Share history report (.txt)") }
                        }
                    }
                }
            }
            if (session == null) item { Dashboard(history) }
            if (reports.checkpointFailed) item { Text("Checkpoint failed. Stop and save before closing.") }
            if (!notificationsEnabled) item {
                Text("Notifications off. Collection can continue. Return here to stop.")
            }
            item {
                Text("In Zepp, open Device → Helio Strap → Health Monitoring → Heart Rate Push. Enable it, then start and select your strap.")
                Spacer(Modifier.height(8.dp))
                Text("After connecting, switch apps or lock the phone. Return and tap Stop to save a technical report. Live readings stay in memory.")
            }
            if (session != null) items(session.choices) { choice ->
                OutlinedButton({ session.select(choice) }, Modifier.fillMaxWidth()) { Text(choice.label) }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(when (state) {
                            Quality.FRESH -> "Fresh"
                            Quality.NEVER -> "Never received"
                            Quality.STALE -> "Stale · no recent measurement"
                            Quality.DISCONNECTED -> "Disconnected"
                        })
                        Text("${current?.bpm ?: "—"} bpm", style = type.displayMedium)
                        val rr = current?.rrMillis?.takeIf { it.isNotEmpty() }
                            ?.joinToString { "%.1f ms".format(it) } ?: "unavailable"
                        Text("RR intervals · $rr")
                        Text("Last receipt · ${last?.let { clock.format(Instant.ofEpochMilli(it.wall)) } ?: "—"}")
                        Text("Sample age · ${age?.let { "${it / 1000} s" } ?: "—"}")
                        HorizontalDivider()
                        Text("Session · ${seconds / 60}m ${seconds % 60}s")
                        Text("Samples · ${session?.count ?: 0}")
                        Text("Battery at connection · ${session?.battery?.let { "$it%" } ?: "unavailable"}")
                    }
                }
            }
            if (session != null) item { Dashboard(history) }
        }
    }
}
