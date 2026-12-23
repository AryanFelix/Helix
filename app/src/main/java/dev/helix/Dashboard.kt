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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

@Composable
fun HelixTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xff81ded0), onPrimary = Color(0xff003731),
        primaryContainer = Color(0xff114c46), onPrimaryContainer = Color(0xffc0fff5),
        secondaryContainer = Color(0xff244942), onSecondaryContainer = Color(0xffaff4e6),
        background = Color(0xff101817), surface = Color(0xff101817), surfaceContainer = Color(0xff1b2826)
    ) else lightColorScheme(
        primary = Color(0xff00685e), onPrimary = Color.White,
        primaryContainer = Color(0xffc6f3ea), onPrimaryContainer = Color(0xff053f39),
        secondaryContainer = Color(0xffc6f3ea), onSecondaryContainer = Color(0xff053f39),
        background = Color(0xfff3f7f6), surface = Color.White, surfaceContainer = Color.White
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
fun HelixScreen(app: HelixApp, notificationsEnabled: Boolean, start: () -> Unit, share: () -> Unit,
                history: HistoryCheck, checkHistory: () -> Unit, shareHistory: () -> Unit) {
    val pages = listOf("Home", "Trends", "Diagnostics")
    var page by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(page != 0) { page = 0 }
    val scrolls = listOf(rememberScrollState(), rememberScrollState(), rememberScrollState())
    val pagesState = rememberSaveableStateHolder()
    val now by produceState(Instant.now(), page, history.dashboard) {
        while (true) {
            value = Instant.now()
            delay(60_000 - value.toEpochMilli() % 60_000)
        }
    }
    Scaffold(bottomBar = {
        NavigationBar {
            pages.forEachIndexed { i, title ->
                NavigationBarItem(page == i, { page = i }, icon = {
                    val ink = LocalContentColor.current
                    Canvas(Modifier.size(24.dp)) {
                        fun line(x: Int, y: Int, a: Int, b: Int) {
                            val scale = size.width / 24
                            drawLine(ink, androidx.compose.ui.geometry.Offset(x*scale,y*scale),
                                androidx.compose.ui.geometry.Offset(a*scale,b*scale), 2*scale,
                                androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                        when (i) {
                            0 -> {
                                line(2,11,12,3); line(12,3,22,11); line(5,9,5,21)
                                line(5,21,19,21); line(19,21,19,9); line(12,21,12,15)
                            }
                            1 -> { line(4,20,4,14); line(12,20,12,5); line(20,20,20,10) }
                            else -> for (y in listOf(5,12,19)) { line(3,y,4,y); line(9,y,21,y) }
                        }
                    }
                }, label = { Text(title) })
            }
        }
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(scrolls[page]).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (page == 0) "Helix" else pages[page], style = MaterialTheme.typography.headlineLarge)
            when (page) {
                0 -> {
                    Refresh(history, now, checkHistory)
                    Summary(history.dashboard, now)
                    Live(app, start, notificationsEnabled)
                }
                1 -> pagesState.SaveableStateProvider("trends") { Trends(history.dashboard, now) }
                else -> Diagnostics(app, history, notificationsEnabled, share, shareHistory)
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
        Text(if (last == null) "Sync Zepp first, then allow Health Connect reads."
            else "Zepp · latest import ${age(last, now)}", style = MaterialTheme.typography.bodyMedium)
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
                    Text("Partial refresh · some summaries may be missing or older.")
                message.startsWith("Save failed") -> Text("Report unavailable · see Diagnostics.")
            }
            if (incomplete.isNotEmpty()) Text(
                if (incomplete.any { it in setOf("DENIED", "REVOKED", "ACCESS_ERROR") })
                    "Some access is missing. Check permissions in Diagnostics."
                else "Refresh again or check Diagnostics.",
                color = MaterialTheme.colorScheme.error)
            Button(refresh, Modifier.fillMaxWidth()) { Text("Refresh history") }
        }
    }
}

@Composable
private fun Summary(data: Snapshots, now: Instant) {
    val style = MaterialTheme.typography
    val spans = data[Tile.MAIN_SPAN_V2]?.first
    val main = spans?.weekDays()?.lastOrNull { it.reading != null }
    val span = main?.reading
    Panel(true) {
        Text("Main sleep", style = style.titleMedium)
        if (span == null) Text("No main session available")
        else {
            Text("Ended ${main.date.format(dayFormat)} · ${age(span.at, now)}")
            Text(data.forSession(Tile.ASLEEP_V2, span).display(Tile.ASLEEP_V2), style = style.displaySmall)
            Text("Recorded asleep · ${span.display(Tile.MAIN_SPAN_V2)} span")
            if (data.availability(Tile.SESSION_HRV_V2).visible) {
                HorizontalDivider()
                Text("Session HRV median", style = style.labelLarge)
                Text(data.forSession(Tile.SESSION_HRV_V2, span).display(Tile.SESSION_HRV_V2), style = style.headlineSmall)
            }
        }
        Previous(data, Tile.MAIN_SPAN_V2, now)
    }
    val showResting = data.availability(Tile.RESTING_HEART_RATE).visible
    val showSteps = data.availability(Tile.STEPS).visible
    if (showResting || showSteps) Panel {
        if (showResting) {
            val resting = Tile.RESTING_HEART_RATE
            val point = data[resting]?.first?.days?.lastOrNull { it != null }
            Text("Resting heart rate", style = style.titleMedium)
            Text(point.display(resting), style = style.headlineSmall)
            if (point != null) Text("Measured ${age(point.at, now)}", style = style.bodyMedium)
            Previous(data, resting, now)
        }
        if (showResting && showSteps) HorizontalDivider()
        if (showSteps) {
            Text("Today’s steps · Zepp", style = style.titleMedium)
            val steps = data[Tile.STEPS]?.first?.today(now, ZoneId.systemDefault())
            Text(steps.display(Tile.STEPS), style = style.headlineSmall)
            Previous(data, Tile.STEPS, now)
        }
    }
    Text("Zepp writes this history. Device unverified. Explore dates and calculations in Trends.",
        style = style.bodySmall)
}

@Composable
private fun Previous(data: Snapshots, tile: Tile, now: Instant) {
    val (series, status) = data[tile] ?: return
    if (series != null && status != "COMPLETE")
        Text("Previous data · imported ${age(series.imported, now)}", color = MaterialTheme.colorScheme.error)
}

@Composable
private fun Live(app: HelixApp, start: () -> Unit, notifications: Boolean) {
    val session = app.session
    val reports = app.reports
    Panel {
        Text("Live heart rate", style = MaterialTheme.typography.titleLarge)
        if (session == null) {
            Text(if (app.starting) "Starting…" else app.status)
            Text("Enable Heart Rate Push in Zepp, then start and select your strap.")
            Button(start, enabled = !app.starting && !reports.busy && !reports.error) { Text("Start") }
            if (reports.error) Text("Retry saving in Diagnostics before starting again.")
            else if (reports.latest != null) Text("Bluetooth report available in Diagnostics.")
        } else {
            Text(session.status)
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
