package dev.helix

import androidx.core.net.toUri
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
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = .08f)),
        color = if (highlight) colors.primaryContainer else colors.surfaceContainer,
        contentColor = if (highlight) colors.onPrimaryContainer else colors.onSurface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun HelixScreen(app: HelixApp, notificationsEnabled: Boolean, resumeCount: Int, start: () -> Unit, share: () -> Unit,
                history: HistoryCheck, checkHistory: () -> Unit, shareHistory: () -> Unit,
                autoLive: Boolean? = null, setAutoLive: (Boolean) -> Unit = {},
                shareActivity: () -> Unit = {}, enableActivitySharing: () -> Unit = {}) {
    val pages = listOf("Home", "Activities", "Trends", "Diagnostics")
    var page by rememberSaveable { mutableIntStateOf(0) }
    var activityKind by rememberSaveable { mutableStateOf<ActivityKind?>(null) }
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
                NavigationBarItem(page == i, { page = i; detail = null; activityKind = null }, icon = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        GlyphIcon(listOf(Glyph.HOME, Glyph.ACTIVITY, Glyph.TRENDS, Glyph.SETTINGS)[i])
                        Box(Modifier.size(width = 12.dp, height = 2.dp).background(if (page == i) lime else Color.Transparent))
                    }
                }, label = { Text(title.uppercase(), style = MaterialTheme.typography.labelSmall,
                    fontFamily = numerals, letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified, maxLines = 1) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White,
                        selectedTextColor = Color.White, indicatorColor = Color.Transparent,
                        unselectedIconColor = muted, unselectedTextColor = muted))
            }
        }
    }) { padding ->
        val home = page == 0 && detail == null
        val backdrop = Color(0xff283339)
        val background = MaterialTheme.colorScheme.background
        val lead = if (home) backdrop else background
        pagesState.SaveableStateProvider(detail?.name ?: pages[page]) {
            Column(Modifier.padding(padding).fillMaxSize()
                .background(Brush.verticalGradient(listOf(lead, background), endY = with(androidx.compose.ui.platform.LocalDensity.current) { 360.dp.toPx() }))
                .verticalScroll(rememberScrollState()).padding(horizontal = if (home) 0.dp else 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val selected = detail
                if (selected != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ detail = null }, Modifier.semantics { contentDescription = "Back" }) { GlyphIcon(Glyph.BACK) }
                        Text(titles.getValue(selected), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    }
                    HistoryRange(historyDays) { historyDays = it }
                    MetricDetail(history.dashboard.recent(historyDays), now, selected, history.energy.label, history.dashboard)
                } else if (home) {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Refresh(history, now, checkHistory)
                    }
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Live(app, start, notificationsEnabled) { page = 1 }
                        if (app.activities.active == null) QuickActivities(app.activities.records,history.dashboard[Tile.EXERCISE]?.first?.workouts.orEmpty()) { kind ->
                            activityKind=kind
                            app.activities.start(kind,app.session?.freshness==Quality.FRESH)
                            page=1
                        }
                    }
                    HorizonHome(history.dashboard.recent(7), now, history.energy.label) { detail = it }
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        if (history.dashboard.isNotEmpty()) TextButton(checkHistory, enabled = !history.busy) { Text("Refresh history") }
                        Text("History from Zepp · energy sources in Trends", style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                } else {
                    Text(pages[page].uppercase(), style = MaterialTheme.typography.headlineLarge, fontFamily = numerals)
                    if (page == 1) {
                        ActivitiesScreen(app.activities,app.session?.freshness==Quality.FRESH,history.dashboard,history.energy.label,now,activityKind,
                            start,app.activitySharing,enableActivitySharing,shareActivity) {detail=Tile.ACTIVE_CALORIES}
                    } else if (page == 2) {
                        HistoryRange(historyDays) { historyDays = it }
                        Trends(history.dashboard.recent(historyDays), now, history.energy.label,
                            energySettings = { EnergyPicker(history.choices, history.energy, history.discoveryComplete,
                                history.busy, history.dashboard, history::selectEnergy) }) { detail = it }
                    }
                    else Diagnostics(app, history, notificationsEnabled, share, shareHistory, autoLive, setAutoLive) { page = 1 }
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
fun Live(app: HelixApp, start: () -> Unit, notifications: Boolean, activities: () -> Unit) {
    val session = app.session
    val reports = app.reports
    val quality = session?.freshness ?: Quality.DISCONNECTED
    val current = session?.sample?.reading?.takeIf { quality == Quality.FRESH }
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.HEART, flame)
            Text("Live heart rate", Modifier.padding(start = 10.dp).weight(1f), style = MaterialTheme.typography.titleMedium)
            if (session != null) TextButton({ session.stop() }, enabled = session.active) { Text("Stop live") }
            else TextButton(start, enabled = !app.starting && !reports.busy && !reports.error) { Text(if (app.starting) "Connecting…" else "Connect") }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(current?.bpm?.toString() ?: "—", fontFamily = numerals, style = MaterialTheme.typography.displayLarge, color = flame)
            Text("bpm", Modifier.padding(bottom = 10.dp), color = muted)
        }
        Text(when {
            current != null -> "Live · received ${((session!!.now - session.sample!!.elapsed).coerceAtLeast(0)/1000)}s ago"
            session != null && quality == Quality.STALE -> "No recent reading · waiting for your strap"
            session?.streaming == true -> "Connected · waiting for a reading"
            session != null -> session.status
            app.starting -> "Looking for your strap"
            app.strapRemembered && app.status == "Ready" -> "Your strap is saved · ready to connect"
            else -> if (app.status == "Ready") "Connect your strap to see your heart rate" else app.status
        }, color = muted, style = MaterialTheme.typography.bodyMedium)
        session?.choices?.forEach { choice -> OutlinedButton({ session.select(choice) }, Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(choice.label) } }
        if (reports.error) Text("Your last report could not be saved. Retry in Diagnostics.", color = MaterialTheme.colorScheme.error)
        if (!notifications && session != null) Text("Notifications are off. Return here to disconnect.", color = muted, style = MaterialTheme.typography.bodySmall)
        if (app.activities.active != null) {
            val activity = app.activities.active!!
            Text("${activity.kind.label} · ${activity.durationLabel}", style = MaterialTheme.typography.titleMedium)
            TextButton(activities) { Text("View activity") }
            Text("Stopping live also finishes this activity.", color = muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun Diagnostics(app: HelixApp, history: HistoryCheck, notifications: Boolean,
                share: () -> Unit, shareHistory: () -> Unit, autoLive: Boolean? = null, setAutoLive: (Boolean) -> Unit = {}, openActivities: () -> Unit = {}) {
    val reports = app.reports
    val context = androidx.compose.ui.platform.LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var permissionMessage by rememberSaveable { mutableStateOf("") }
    var technical by rememberSaveable { mutableStateOf(false) }
    var help by rememberSaveable { mutableStateOf(false) }
    Text("Connection, reports and privacy", color = muted, style = MaterialTheme.typography.bodyLarge)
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
            "Helix checks for changes while open. Sync Zepp for newer history.", color = muted)
        if (history.file != null) Button(shareHistory, enabled = !history.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Share history report (.txt)")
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
                Text("BLUETOOTH", style = MaterialTheme.typography.titleLarge)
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
                OutlinedButton(share, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Share Bluetooth report (.txt)") }
            }
            else -> Text("Stop live collection to save its report automatically.", color = muted)
        }
        if (autoLive != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Connect when Helix opens", Modifier.weight(1f).padding(end = 12.dp))
            Switch(autoLive, setAutoLive)
        }
        Disclosure("Connection details") {
            val session = app.session
            if (session == null) Text("No live connection", color = muted)
            else {
                Text(session.status)
                Text("${session.count} readings received", color = muted)
                Text("Battery information · " + if (session.battery != null) "Available" else "Not available this connection", color = muted)
                Text("Beat intervals · " + when {
                    session.sample == null -> "Not checked yet"
                    session.sample!!.reading.rrMillis.isNotEmpty() -> "Received"
                    else -> "Not present in the latest reading"
                }, color = muted)
            }
        }
        if (!notifications) Text("Notifications are off. Stop live from Home.", color = MaterialTheme.colorScheme.error)
        TextButton({ help = !help }) { Text(if (help) "Close connection help" else "Connection help") }
        if (help) Text("Allow Nearby devices. In Zepp open Device → Helio Strap → Health Monitoring → Heart Rate Push. Start from Home to find the saved strap.")
        if (app.strapRemembered && app.session == null && !app.starting) TextButton(app::forgetStrap) { Text("Forget saved strap") }
    }
    Panel {
        Text("SETTINGS", style = MaterialTheme.typography.titleLarge)
        Disclosure("App permissions") {
            TextButton({
                runCatching { context.startActivity(android.content.Intent(androidx.health.connect.client.HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) }
                    .onFailure { permissionMessage = "Open Android Settings to check Health Connect access." }
            }, Modifier.heightIn(min=48.dp)) { Text("Health Connect permissions") }
            if (permissionMessage.isNotEmpty()) Text(permissionMessage, color = MaterialTheme.colorScheme.error)
            TextButton({ context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                ("package:" + context.packageName).toUri())) }, Modifier.heightIn(min=48.dp)) { Text("Bluetooth & notifications") }
        }
        Disclosure("Privacy & local data") {
            Text("Helix keeps its cache private on this phone. Reports contain only technical results and counts. Optional activity sharing creates Health Connect copies that other permitted apps may read.", color = muted)
            Text("Screenshots can contain health data. Review them before sharing.", color = muted)
            TextButton(openActivities, Modifier.heightIn(min=48.dp)) { Text("Manage recorded activities") }
            OutlinedButton({ confirm = true }, enabled = !history.busy) { Text("Clear imported history") }
            Text("Clears Helix’s imported history and energy source choice. Recorded activities, reports, Zepp and Health Connect stay intact.", color = muted, style = MaterialTheme.typography.bodySmall)
        }
        Disclosure("About Helix & font licences") {
            Text("Helix is an independent MIT open-source project.", color = muted)
            for (resource in listOf(R.raw.barlow_license, R.raw.inter_license)) {
                val text = remember(resource) { context.resources.openRawResource(resource).bufferedReader().use { it.readText() } }
                Text(text, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Clear imported history?") },
        text = { Text("Only imported history and the energy source choice are cleared. Recorded activities, Health Connect and reports stay intact.") },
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
