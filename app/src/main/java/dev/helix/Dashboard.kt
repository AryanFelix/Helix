package dev.helix

import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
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
        primary = lime, onPrimary = Color(0xff0a0c0e),
        primaryContainer = Color(0xff12382c), onPrimaryContainer = lime,
        secondaryContainer = Color(0xff12382c), onSecondaryContainer = lime,
        background = Color(0xff0a0c0e), surface = Color(0xff0a0c0e),
        surfaceContainer = Color(0xff161a1e), onSurface = Color.White,
        onSurfaceVariant = muted, outlineVariant = Color(0xff31363e)
    )
    MaterialTheme(colorScheme = scheme, typography = helixTypography, content = content)
}

@Composable
fun Panel(highlight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().animateContentSize(), shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = .08f)),
        color = if (highlight) colors.primaryContainer else colors.surfaceContainer,
        contentColor = if (highlight) colors.onPrimaryContainer else colors.onSurface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun HelixScreen(app: HelixApp, notificationsEnabled: Boolean, resumeCount: Int, start: () -> Unit, share: () -> Unit,
                history: HistoryCheck, checkHistory: () -> Unit, shareHistory: () -> Unit,
                autoLive: Boolean? = null, setAutoLive: (Boolean) -> Unit = {}) {
    val pages = listOf("Home", "Trends", "Diagnostics")
    var page by rememberSaveable { mutableIntStateOf(0) }
    var historyDays by rememberSaveable { mutableIntStateOf(7) }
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
        NavigationBar(containerColor = Color(0xff0a0c0e), tonalElevation = 0.dp) {
            pages.forEachIndexed { i, title ->
                NavigationBarItem(page == i, { page = i; detail = null }, icon = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        GlyphIcon(listOf(Glyph.HOME, Glyph.TRENDS, Glyph.SETTINGS)[i])
                        Box(Modifier.size(width = 12.dp, height = 2.dp).background(if (page == i) lime else Color.Transparent))
                    }
                }, label = { Text(title.uppercase(), style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White,
                        selectedTextColor = Color.White, indicatorColor = Color.Transparent,
                        unselectedIconColor = muted, unselectedTextColor = muted))
            }
        }
    }) { padding ->
        val home = page == 0 && detail == null
        val backdrop = Color(0xff283339)
        val background = MaterialTheme.colorScheme.background
        val lead by androidx.compose.animation.animateColorAsState(if (home) backdrop else background, label = "Time of day")
        pagesState.SaveableStateProvider(detail?.name ?: pages[page]) {
            Column(Modifier.padding(padding).fillMaxSize()
                .background(Brush.verticalGradient(listOf(lead, background), endY = with(androidx.compose.ui.platform.LocalDensity.current) { 360.dp.toPx() }))
                .verticalScroll(rememberScrollState()).padding(horizontal = if (home) 0.dp else 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val selected = detail
                if (selected != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ detail = null }, Modifier.semantics { contentDescription = "Back" }) { GlyphIcon(Glyph.BACK) }
                        Text(titles.getValue(selected).uppercase(), style = MaterialTheme.typography.headlineSmall)
                    }
                    HistoryRange(historyDays) { historyDays = it }
                    MetricDetail(history.dashboard.recent(historyDays), now, selected, history.energy.label, history.dashboard)
                } else if (home) {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Refresh(history, now, checkHistory)
                    }
                    HorizonHome(history.dashboard.recent(7), now, history.energy.label) { detail = it }
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Live(app, start, notificationsEnabled)
                        if (history.dashboard.isNotEmpty()) TextButton(checkHistory, enabled = !history.busy) { Text("Refresh history") }
                        Text("Zepp history · active energy source in Trends. Device unverified.", style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                } else {
                    Text(pages[page].uppercase(), style = MaterialTheme.typography.headlineLarge, fontFamily = numerals)
                    if (page == 1) {
                        HistoryRange(historyDays) { historyDays = it }
                        Trends(history.dashboard.recent(historyDays), now, history.energy.label,
                            energySettings = { EnergyPicker(history.choices, history.energy, history.discoveryComplete,
                                history.busy, history.dashboard, history::selectEnergy) }) { detail = it }
                    }
                    else Diagnostics(app, history, notificationsEnabled, share, shareHistory, autoLive, setAutoLive)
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
        history.checkedAt?.let { Text("Checked ${age(it, now)}", color = muted, style = MaterialTheme.typography.labelSmall) }
        if (last == null && !history.busy) {
            Text("Allow history access once. Helix updates when you open it.")
            Button(refresh, Modifier.heightIn(min = 48.dp)) { Text("CONNECT HISTORY") }
        }
        if (history.busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Updating your history…", style = MaterialTheme.typography.bodySmall, color = muted)
            TextButton(history::cancel) { Text("Cancel") }
        } else {
            val message = history.message
            if (message.startsWith("Allow history")) {
                Text(message, color = muted)
                if (last != null) OutlinedButton(refresh) { Text("Allow history access") }
            }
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
                    Text("LIVE HEART RATE", style = MaterialTheme.typography.labelLarge)
                    Text(if (app.starting) "Starting…" else if (app.status == "Ready" && app.strapRemembered) "Strap saved · ready to connect" else app.status, color = muted, style = MaterialTheme.typography.bodySmall)
                }
                Button(start, modifier = Modifier.heightIn(min = 48.dp), enabled = !app.starting && !reports.busy && !reports.error) { Text("START") }
            }
            if (reports.error) Text("Retry saving in Diagnostics before starting again.")
            else if (reports.latest != null) Text("Bluetooth report available in Diagnostics.")
        } else {
            Text("Live heart rate · ${session.status}")
            Button({ session.stop() }, enabled = session.active) { Text("STOP") }
            if (session.memoryFailed) Text("Could not remember this strap. Check free storage.")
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
fun Diagnostics(app: HelixApp, history: HistoryCheck, notifications: Boolean,
                share: () -> Unit, shareHistory: () -> Unit, autoLive: Boolean? = null, setAutoLive: (Boolean) -> Unit = {}) {
    val reports = app.reports
    val context = androidx.compose.ui.platform.LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var licences by rememberSaveable { mutableStateOf(false) }
    var permissionMessage by rememberSaveable { mutableStateOf("") }
    var technical by rememberSaveable { mutableStateOf(false) }
    var help by rememberSaveable { mutableStateOf(false) }
    Text("Your data, on your phone.", color = muted, style = MaterialTheme.typography.bodyLarge)
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.TRENDS, ice)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("HISTORY", style = MaterialTheme.typography.titleLarge)
                Text(if (history.busy) "Updating…" else if (history.file != null) "Report ready" else "No report yet",
                    color = ice, style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(if (history.busy) "Checking your permitted sources." else
            "Updates automatically when you open Helix. Zepp sync controls what reaches Health Connect.", color = muted)
        if (history.file != null) Button(shareHistory, enabled = !history.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("SHARE HISTORY REPORT (.txt)")
        }
        TextButton({ technical = !technical }) { Text(if (technical) "Hide technical results" else "View technical results") }
        if (technical) {
            if (history.message.isNotEmpty()) Text(history.message)
            if (!history.busy && history.lastChecks.isNotEmpty()) Text(history.lastChecks, style = MaterialTheme.typography.bodySmall)
            if (!history.busy) history.activityResults.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            for ((tile, result) in history.dashboard) {
                HorizontalDivider()
                Text(titles.getValue(tile), style = MaterialTheme.typography.titleSmall)
                Text(history.dashboard.availability(tile).explanation, color = muted, style = MaterialTheme.typography.bodySmall)
                if (result.second != "COMPLETE") Text(result.second.replace('_', ' '), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.PULSE, flame)
            Column(Modifier.padding(start = 12.dp)) {
                Text("YOUR STRAP", style = MaterialTheme.typography.titleLarge)
                Text(when {
                    app.session?.streaming == true -> "Connected"
                    app.session != null -> "Connecting or scanning"
                    app.strapRemembered -> "Remembered · connect from Home"
                    else -> "Choose once from Home"
                }, color = flame, style = MaterialTheme.typography.bodySmall)
            }
        }
        when {
            reports.error -> {
                Text("Could not save your report. Check free space.", color = MaterialTheme.colorScheme.error)
                Button(reports::retry) { Text("Retry report storage") }
            }
            reports.busy -> Text("Saving report…", color = muted)
            reports.latest != null -> {
                Text(if (reports.incomplete) "An interrupted session was recovered." else "Your last Bluetooth session is ready to share.", color = muted)
                OutlinedButton(share, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("SHARE BLUETOOTH REPORT (.txt)") }
            }
            else -> Text("Stop live collection to save its report automatically.", color = muted)
        }
        if (autoLive != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(autoLive, setAutoLive)
            Text("Connect on app launch", Modifier.padding(start = 12.dp))
        }
        if (!notifications) Text("Notifications are off. Stop collection from Home.", color = MaterialTheme.colorScheme.error)
        TextButton({ help = !help }) { Text(if (help) "Close connection help" else "Connection help") }
        if (help) Text("Allow Nearby devices. In Zepp open Device → Helio Strap → Health Monitoring → Heart Rate Push. Start from Home to find the saved strap.")
        if (app.strapRemembered && app.session == null && !app.starting) TextButton(app::forgetStrap) { Text("Forget saved strap") }
    }
    Panel {
        Text("ACCESS & PRIVACY", style = MaterialTheme.typography.titleLarge)
        Text("Reports contain technical outcomes and counts. App names, health values and device identifiers stay out of shared reports.", color = muted)
        TextButton({
            runCatching { context.startActivity(android.content.Intent(androidx.health.connect.client.HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) }
                .onFailure { permissionMessage = "Health Connect settings unavailable. Open Android Settings to check access." }
        }) { Text("Health Connect permissions") }
        if (permissionMessage.isNotEmpty()) Text(permissionMessage, color = MaterialTheme.colorScheme.error)
        TextButton({
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                ("package:" + context.packageName).toUri()))
        }) { Text("Bluetooth & notification permissions") }
        TextButton({ licences = !licences }) { Text(if (licences) "Hide font licences" else "Typography licences") }
        if (licences) {
            for (resource in listOf(R.raw.barlow_license, R.raw.inter_license)) {
                val text = remember(resource) { context.resources.openRawResource(resource).bufferedReader().use { it.readText() } }
                Text(text, style = MaterialTheme.typography.bodySmall)
            }
        }
        HorizontalDivider()
        Text("Screenshots are allowed. Review them for health data before sharing.", color = muted, style = MaterialTheme.typography.bodySmall)
        Text("Private local storage", style = MaterialTheme.typography.titleSmall)
        Text("Clear imported summaries and your energy choice. Zepp, Health Connect and saved reports stay intact.", color = muted, style = MaterialTheme.typography.bodySmall)
        OutlinedButton({ confirm = true }, enabled = !history.busy) { Text("Clear local dashboard data") }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Clear imported health data?") },
        text = { Text("Only Helix dashboard data is removed. Health Connect and technical reports stay intact.") },
        confirmButton = { TextButton({ confirm = false; history.clear() }) { Text("Clear") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } }
    )
}

@Composable
private fun HistoryRange(selected: Int, select: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(7 to "1W", 30 to "1M").forEach { (count, title) ->
            FilterChip(selected == count, { select(count) }, label = { Text(title) })
        }
    }
}
