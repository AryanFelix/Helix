package dev.helix

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

@Composable
fun HelixTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = lime, onPrimary = Color(0xff101216),
        primaryContainer = Color(0xff353e26), onPrimaryContainer = lime,
        secondaryContainer = Color(0xff353e26), onSecondaryContainer = lime,
        background = Color(0xff101216), surface = Color(0xff101216),
        surfaceContainer = Color(0xff1b1e24), onSurface = Color(0xfff6f7fa),
        onSurfaceVariant = muted, outlineVariant = Color(0xff31363e)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun Panel(highlight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        color = if (highlight) colors.primaryContainer else colors.surfaceContainer,
        contentColor = if (highlight) colors.onPrimaryContainer else colors.onSurface) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun HelixScreen(app: HelixApp, notificationsEnabled: Boolean, resumeCount: Int, start: () -> Unit, share: () -> Unit,
                history: HistoryCheck, checkHistory: () -> Unit, shareHistory: () -> Unit) {
    val pages = listOf("Home", "Trends", "Diagnostics")
    var page by rememberSaveable { mutableIntStateOf(0) }
    var detail by rememberSaveable { mutableStateOf<Tile?>(null) }
    BackHandler(page != 0 || detail != null) {
        if (detail != null) detail = null else page = 0
    }
    val pagesState = rememberSaveableStateHolder()
    val now by produceState(Instant.now(), page, history.dashboard, resumeCount) {
        while (true) {
            value = Instant.now()
            delay(60_000 - value.toEpochMilli() % 60_000)
        }
    }
    Scaffold(bottomBar = {
        NavigationBar {
            pages.forEachIndexed { i, title ->
                NavigationBarItem(page == i, { page = i; detail = null }, icon = {
                    GlyphIcon(listOf(Glyph.HOME, Glyph.TRENDS, Glyph.SETTINGS)[i])
                }, label = { Text(title) })
            }
        }
    }) { padding ->
        val home = page == 0 && detail == null
        val backdrop = when (now.atZone(ZoneId.systemDefault()).homeFocus()) {
            Focus.SLEEP -> Color(0xff162332)
            Focus.MOVEMENT -> Color(0xff222e1a)
            Focus.RECAP -> Color(0xff251d32)
        }
        val background = MaterialTheme.colorScheme.background
        val lead by androidx.compose.animation.animateColorAsState(if (home) backdrop else background, label = "Time of day")
        pagesState.SaveableStateProvider(detail?.name ?: pages[page]) {
            Column(Modifier.padding(padding).fillMaxSize()
                .background(Brush.verticalGradient(listOf(lead, background), endY = with(androidx.compose.ui.platform.LocalDensity.current) { 360.dp.toPx() }))
                .verticalScroll(rememberScrollState()).padding(horizontal = if (home) 0.dp else 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val selected = detail
                if (selected != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ detail = null }, Modifier.semantics { contentDescription = "Back" }) { GlyphIcon(Glyph.BACK) }
                        Text(titles.getValue(selected), style = MaterialTheme.typography.headlineSmall)
                    }
                    MetricDetail(history.dashboard, now, selected, history.energy.label)
                } else if (home) {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        Refresh(history, now, checkHistory)
                    }
                    HorizonHome(history.dashboard, now, history.energy.label) { detail = it }
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        Live(app, start, notificationsEnabled)
                        if (history.dashboard.isNotEmpty()) TextButton(checkHistory, enabled = !history.busy) { Text("Refresh history") }
                        Text("Zepp history · active energy source in Trends. Device unverified.", style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                } else {
                    Text(pages[page], style = MaterialTheme.typography.headlineLarge, fontFamily = numerals)
                    if (page == 1) {
                        EnergyPicker(history.choices, history.energy, history.discoveryComplete, history.busy,
                            history.dashboard, history::selectEnergy)
                        Trends(history.dashboard, now, history.energy.label) { detail = it }
                    }
                    else Diagnostics(app, history, notificationsEnabled, share, shareHistory)
                }
            }
        }
    }
}

@Composable
private fun Refresh(history: HistoryCheck, now: Instant, refresh: () -> Unit) {
    val data = history.dashboard
    val last = data.values.mapNotNull { it.first?.imported }.maxOrNull()
    val incomplete = data.values.map { it.second }.filterNot { it in setOf("COMPLETE", "UNSUPPORTED") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Masthead(last, now, history.busy, refresh)
        if (!history.busy && Tile.EXERCISE !in data) {
            Text("Refresh imports Zepp workouts and distance and checks active energy writers. Choose which reads to allow.",
                color = muted, style = MaterialTheme.typography.bodySmall)
        }
        if (last == null && !history.busy) {
            Text("Sync Zepp first, then allow Health Connect reads.")
            Button(refresh) { Text("Refresh history") }
        }
        if (history.busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Updating history · keep Helix open")
            TextButton(history::cancel) { Text("Cancel") }
        } else {
            val message = history.message
            when {
                message.startsWith("Health Connect") -> Text("Check that Health Connect is installed and up to date.")
                message.startsWith("Dashboard storage") -> Text(message)
                message.startsWith("CANCELLED") -> Text("Refresh cancelled.")
                message.startsWith("Partial") || message.contains("Partial report") ->
                    Text("Partial refresh · see Diagnostics for missing reads and permissions.")
                message.startsWith("Save failed") -> Text("Report unavailable · see Diagnostics.")
            }
            if (incomplete.isNotEmpty()) Text(
                if (incomplete.any { it in setOf("DENIED", "REVOKED", "ACCESS_ERROR") })
                    "Some access is missing. Check permissions in Diagnostics."
                else "Refresh again or check Diagnostics.",
                color = MaterialTheme.colorScheme.error)

        }
    }
}

@Composable
private fun Live(app: HelixApp, start: () -> Unit, notifications: Boolean) {
    val session = app.session
    val reports = app.reports
    Panel {
        if (session == null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlyphIcon(Glyph.PULSE, flame)
                Column(Modifier.weight(1f)) {
                    Text("Live heart rate", fontWeight = FontWeight.Bold)
                    Text(if (app.starting) "Starting…" else app.status, color = muted, style = MaterialTheme.typography.bodySmall)
                }
                Button(start, enabled = !app.starting && !reports.busy && !reports.error) { Text("Start") }
            }
            if (reports.error) Text("Retry saving in Diagnostics before starting again.")
            else if (reports.latest != null) Text("Bluetooth report available in Diagnostics.")
        } else {
            Text("Live heart rate · ${session.status}")
            Button({ session.stop() }, enabled = session.active) { Text("Stop") }
            if (!notifications) Text("Notifications off · return here to stop.")
            if (reports.checkpointFailed) Text("Checkpoint failed. Stop and save before closing.")
            session.choices.forEach { choice ->
                OutlinedButton({ session.select(choice) }, Modifier.fillMaxWidth()) { Text(choice.label) }
            }
            val last = session.sample
            val current = last?.reading?.takeIf { session.freshness == Quality.FRESH }
            Text(when (session.freshness) {
                Quality.FRESH -> "${current?.bpm ?: "—"} bpm"
                Quality.NEVER -> "Waiting for data"
                Quality.STALE -> "Stale reading"
                Quality.DISCONNECTED -> "Disconnected"
            }, style = MaterialTheme.typography.headlineSmall)
            val seconds = session.started?.let { (session.now - it).coerceAtLeast(0) / 1000 } ?: 0L
            Text("${seconds / 60}m ${seconds % 60}s · ${session.count} samples")
            if (last != null) {
                val time = Instant.ofEpochMilli(last.wall).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                Text("Last receipt $time · ${(session.now - last.elapsed).coerceAtLeast(0) / 1000}s ago")
            }
            Text("RR intervals · " + (current?.rrMillis?.takeIf { it.isNotEmpty() }
                ?.joinToString { "%.1f ms".format(it) } ?: "unavailable"))
            Text("Battery at connection · ${session.battery?.let { "$it%" } ?: "unavailable"}")
        }
    }
}

@Composable
private fun Diagnostics(app: HelixApp, history: HistoryCheck, notifications: Boolean,
                        share: () -> Unit, shareHistory: () -> Unit) {
    val reports = app.reports
    var confirm by remember { mutableStateOf(false) }
    Text("Reports contain technical outcomes and counts. Share privately.")
    Panel {
        Text("History", style = MaterialTheme.typography.titleLarge)
        Text("Allow Helix to read history in Android’s Health Connect app permissions. Keep Helix visible during refresh.")
        if (history.message.isNotEmpty()) Text(history.message)
        if (!history.busy && history.lastChecks.isNotEmpty()) Text(history.lastChecks)
        if (history.file != null) Button(shareHistory, enabled = !history.busy) { Text("Share history report (.txt)") }
        if (!history.busy && history.activityResults.isNotEmpty()) {
            Text("Activity coverage · selected writers", style = MaterialTheme.typography.titleMedium)
            Text("Records by start date. The writing app cannot identify the strap.", color = muted)
            history.activityResults.forEach { Text(it) }
            HorizontalDivider()
        }
        for ((tile, result) in history.dashboard) {
            Text("${titles[tile]} · ${history.dashboard.availability(tile).explanation}")
            if (result.second != "COMPLETE") Text(result.second.replace('_', ' '), style = MaterialTheme.typography.labelSmall)
        }
    }
    Panel {
        Text("Bluetooth", style = MaterialTheme.typography.titleLarge)
        Text("Allow Nearby devices. In Zepp open Device → Helio Strap → Health Monitoring → Heart Rate Push.")
        Text(if (notifications) "Notifications enabled" else "Notifications off · use Home to stop.")
        when {
            reports.error -> {
                Text("Storage failed. Check free space and retry.")
                Button(reports::retry) { Text("Retry report storage") }
            }
            reports.busy -> Text("Preparing report…")
            reports.latest != null -> {
                Text(if (reports.incomplete) "Interrupted · incomplete report recovered." else "Latest saved report")
                Button(share) { Text("Share report (.txt)") }
            }
            else -> Text("Stop on Home to save a report.")
        }
    }
    OutlinedButton({ confirm = true }, enabled = !history.busy) { Text("Clear local dashboard data") }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Clear imported health data?") },
        text = { Text("Only Helix dashboard data is removed. Health Connect and technical reports stay intact.") },
        confirmButton = { TextButton({ confirm = false; history.clear() }) { Text("Clear") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } }
    )
}
