package dev.helix

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import android.os.Bundle
import android.os.SystemClock.elapsedRealtime
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    private val session by lazy { Session(this) }
    private val required = arrayOf(BLUETOOTH_SCAN, BLUETOOTH_CONNECT)
    private var requested = false
    private val permission = registerForActivityResult(RequestMultiplePermissions()) { result ->
        if (requested) {
            requested = false
            if (required.all { result[it] == true }) session.start()
            else session.stop("Nearby devices denied. Allow in app settings to scan.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(FLAG_SECURE)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF74E2C2))) {
                Surface(Modifier.fillMaxSize()) {
                    Diagnostic(session) {
                        requested = true
                        permission.launch(required)
                    }
                }
            }
        }
    }

    override fun onStop() {
        requested = false
        session.stop()
        super.onStop()
    }
}

private val clock = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())

@Composable
private fun Diagnostic(session: Session, start: () -> Unit) {
    val view = LocalView.current
    DisposableEffect(session.active) {
        view.keepScreenOn = session.active
        onDispose { view.keepScreenOn = false }
    }
    var now by remember { mutableLongStateOf(elapsedRealtime()) }
    LaunchedEffect(session.active) {
        while (session.active) {
            now = elapsedRealtime()
            session.checkRadio()
            delay(500)
        }
    }
    val last = session.sample
    val age = last?.let { (now - it.elapsed).coerceAtLeast(0) }
    val state = quality(session.streaming, age)
    val current = last?.reading?.takeIf { state == Quality.FRESH }
    val seconds = session.started?.let { (now - it).coerceAtLeast(0) / 1000 } ?: 0
    val type = MaterialTheme.typography
    Column(Modifier.safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Helix  /  Live check", style = type.titleLarge)
        Text(session.status, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(start, Modifier.weight(1f), enabled = !session.active) { Text("Start") }
            OutlinedButton({ session.stop() }, Modifier.weight(1f), enabled = session.active) { Text("Stop") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("In Zepp, open Device → Helio Strap → Health Monitoring → Heart Rate Push. Enable it, then start and select your strap.")
                Spacer(Modifier.height(8.dp))
                Text("Keep Helix visible. The screen stays awake. Hiding the app stops the session. Nothing is saved.")
            }
            items(session.choices) { choice ->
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
                        Text("Samples · ${session.count}")
                        Text("Battery at connection · ${session.battery?.let { "$it%" } ?: "unavailable"}")
                    }
                }
            }
        }
    }
}
