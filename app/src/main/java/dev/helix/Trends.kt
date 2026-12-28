package dev.helix

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.format.DateTimeFormatter

enum class TrendGroup(val title: String, val tiles: Set<Tile>) {
    SLEEP("Sleep", setOf(Tile.ASLEEP_V2, Tile.MAIN_SPAN_V2, Tile.SESSION_HRV_V2, Tile.SLEEP_HR_MEAN_V1)),
    HEART("Heart & vitals", setOf(Tile.RESTING_HEART_RATE, Tile.HRV, Tile.HEART_RATE, Tile.SPO2, Tile.RESPIRATION, Tile.SKIN)),
    MOVEMENT("Movement", setOf(Tile.STEPS, Tile.DISTANCE, Tile.ACTIVE_CALORIES, Tile.EXERCISE)),
    LEGACY("Earlier definitions", setOf(Tile.LEGACY_SLEEP))
}

@Composable
fun Trends(data: Snapshots, now: Instant, energyLabel: String = "Zepp",
           energySettings: @Composable () -> Unit = {}, open: (Tile) -> Unit) {
    val options = data.selectableMetrics()
    var group by rememberSaveable { mutableStateOf<TrendGroup?>(null) }
    if(options.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(group == null, { group = null }, label = { Text("ALL") })
        TrendGroup.entries.filter { it != TrendGroup.LEGACY }.forEach { entry ->
            FilterChip(group == entry, { group = entry }, label = { Text(entry.title.uppercase()) })
        }
    }
    if(options.isNotEmpty()) Text("History from Zepp · other sources are labelled", color = muted)
    else {
        Text("No history to show yet", style = MaterialTheme.typography.headlineSmall)
        Text("Sync Zepp, then refresh on Home. Check read access in Diagnostics if records are still missing.", color = muted)
        Disclosure("Energy sources") { energySettings() }
    }
    if(options.isNotEmpty()) for (section in TrendGroup.entries) {
        if (group != null && group != section) continue
        val tiles = options.filter { it in section.tiles }
        if (tiles.isEmpty() && section == TrendGroup.LEGACY) continue
        Text(section.title.uppercase(), style = MaterialTheme.typography.titleLarge)
        if (section == TrendGroup.MOVEMENT) energySettings()
        if (tiles.isEmpty()) Text("Nothing here yet. Check permissions or sync Zepp.", color = muted)
        for (tile in tiles) {
            val series = data.getValue(tile).first ?: continue
            val last = series.weekDays().last { it.reading != null }
            val prefix = if (data[tile]?.second == "COMPLETE") "" else "Earlier data · "
            SignalRow(tile, titles.getValue(tile), (if (tile == Tile.ACTIVE_CALORIES) "$energyLabel · " else "") + prefix + last.date.format(dayFormat) +
                if (tile in dailyTiles && last.date == series.first.plusDays((series.days.size - 1).toLong())) " · partial" else "", last.reading, series, open)
        }
    }
    val hidden = titles.keys.filter { it != Tile.LEGACY_SLEEP && it !in options }
    var showHidden by rememberSaveable { mutableStateOf(false) }
    if (hidden.isNotEmpty()) {
        TextButton({ showHidden = !showHidden }) {
            Text(if (showHidden) "Hide unavailable metrics" else "Why are some metrics missing?")
        }
        if (showHidden) Panel {
            for (metric in hidden) {
                Text(titles.getValue(metric), style = MaterialTheme.typography.titleSmall)
                Text(data.availability(metric).explanation)
                if (metric in activityTiles && data.availability(metric).cause == Availability.NO_RECORDS)
                    Text("This app may not have shared these records. That does not mean you were inactive.")
                if (metric == Tile.SKIN) Text("Helix reads changes from a baseline. Zepp may not share these with Health Connect.")
            }
        }
    }
}

@Composable
fun MetricDetail(data: Snapshots, now: Instant, tile: Tile, energyLabel: String = "Zepp", references: Snapshots = data) {
    if (tile == Tile.ACTIVE_CALORIES) Text("Active energy · $energyLabel", color = flame)
    val series = data[tile]?.first
    val state = data[tile]?.second
    if (state != null && state != "COMPLETE")
        Text(statusText(state) + if (series == null) "" else " · previous data", color = MaterialTheme.colorScheme.error)
    Panel {
        if (series == null) Text("No history available. Refresh on Home.")
        else {
            key(tile, series.first, series.days.size) { WeekPlot(series, tile, now, references[tile]?.first ?: series) }
        }
    }
    series?.let { Text("History updated ${age(it.imported, now)}", color = muted, style = MaterialTheme.typography.bodySmall) }
    Disclosure("About this metric") {
        Text(definition(tile))
        Text(metricGuidance(tile), color = muted)
        Text("Averages use days with data. Missing days stay empty. Daily totals leave out today. Comparisons describe your records, not a medical target.", color = muted)
        Text("Your recent range uses the middle half of at least four earlier readings. Your usual level, when shown, is the median of at least 14 earlier days within 28 days. Week comparisons need four days per week, or all seven for daily totals.", color = muted)
    }
    if (tile == Tile.EXERCISE && series != null && series.workouts.isNotEmpty()) {
        key(series.workouts) { WorkoutList(series) }
    }
}

@Composable
private fun WeekPlot(series: Series, tile: Tile, now: Instant, reference: Series) {
    val days = series.weekDays()
    val values = days.mapNotNull { it.reading }
    val low = values.minByOrNull { it.value }
    val high = values.maxByOrNull { it.value }
    if (low == null || high == null) {
        Text(if (days.any { it.point != null } && tile in activityTiles) Availability.WITHHELD.label else "No readings in this period")
        if (days.none { it.point != null }) {
            Text("${days.first().date.format(dayFormat)} – ${days.last().date.format(dayFormat)}")
            return
        }
    }
    var selected by rememberSaveable { mutableIntStateOf(days.indexOfLast { it.point != null }) }
    val day = days[selected]
    val tone = tile.tone()
    Text(day.date.format(dayFormat), style = MaterialTheme.typography.titleMedium)
    if (tile in dailyTiles && selected == days.lastIndex) Text("Recorded up to this update", color = muted)
    Text(day.reading.display(tile), style = MaterialTheme.typography.displayMedium, color = tone, fontFamily = numerals)
    if(tile !in dailyTiles) day.point?.let { point ->
        val sessionTile = tile in setOf(Tile.MAIN_SPAN_V2, Tile.ASLEEP_V2, Tile.SESSION_HRV_V2, Tile.SLEEP_HR_MEAN_V1, Tile.LEGACY_SLEEP)
        Text((if(sessionTile) "Sleep ended " else "Measured ") + age(point.at, now), color = muted, style = MaterialTheme.typography.bodySmall)
    }
    HistoryChart(series, tile, selected) { selected = it }
    Text("Choose a date · dashes mean no reading", color = muted, style = MaterialTheme.typography.bodySmall)
    MetricMeaning(series, tile, selected, reference)
    Disclosure(if (tile in setOf(Tile.ASLEEP_V2, Tile.MAIN_SPAN_V2, Tile.SESSION_HRV_V2, Tile.SLEEP_HR_MEAN_V1)) "Sleep details" else "Data details") {
        day.point?.let { point ->
            if (point.detail.isNotBlank()) RecordDetails(point.detail)
            if (tile !in dailyTiles) Text("Last recorded ${age(point.at, now)}", color = muted)
        }
        if (low != null && high != null && low.value != high.value) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SummaryValue("Lowest", low.display(tile), modifier = Modifier.weight(1f))
                SummaryValue("Highest", high.display(tile), modifier = Modifier.weight(1f))
            }
        }
        Text("History updated ${age(series.imported, now)}", color = muted, style = MaterialTheme.typography.bodySmall)
        Text("Time zone · ${series.zone}", color = muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun WorkoutList(series: Series) {
    val sessions = series.workouts
    val zone = java.time.ZoneId.of(series.zone)
    val stamp = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm XXX").withZone(zone)
    var page by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableIntStateOf(-1) }
    Text("SESSIONS · ZEPP", style = MaterialTheme.typography.titleLarge)
    Text("Newest first · elapsed includes pauses", color = muted)
    val start = page * 6
    for (index in start until minOf(start + 6, sessions.size)) {
        val workout = sessions[index]
        val seconds = workout.elapsed.seconds
        val show = expanded == index
        HorizontalDivider()
        Column(Modifier.fillMaxWidth().clickable(onClickLabel = if (show) "Collapse" else "Show session") {
            expanded = if (show) -1 else index
        }.padding(vertical = 8.dp)) {
            Text("${workout.label}   ·   %d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60),
                color = lilac, style = MaterialTheme.typography.titleLarge)
            Text("Start  ${stamp.format(workout.start)}")
            if (show) Text("End    ${stamp.format(workout.end)}")
            Text(if (show) "Hide details" else "Show details", color = muted)
        }
    }
    Row {
        if (page > 0) TextButton({ page-- }) { Text("Newer") }
        if (start + 6 < sessions.size) TextButton({ page++ }) { Text("Older") }
    }
}

@Composable
fun EnergyPicker(options: List<EnergyChoice>, selected: EnergyChoice, complete: Boolean,
                 busy: Boolean, data: Snapshots, select: (EnergyChoice) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(options.size > 1 && data.availability(Tile.ACTIVE_CALORIES).display == Availability.NO_RECORDS) }
    Panel {
        Text("ACTIVE ENERGY SOURCE", style = MaterialTheme.typography.titleMedium)
        Text(selected.label, color = flame, style = MaterialTheme.typography.headlineSmall)
        val status = data.availability(Tile.ACTIVE_CALORIES)
        if (status.display != Availability.AVAILABLE) Text(status.explanation)
        TextButton({ expanded = !expanded }) {
            Text(if (expanded) "Close sources" else "Choose source")
        }
        if (expanded) {
            Text("One writer at a time. An app name does not identify a wearable. Switching clears only cached active energy. Helix updates after you choose.")
            if (!complete) Text("Source list incomplete · refresh history to check again.", color = muted)
            for (choice in options) {
                val active = choice.origin == selected.origin
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .selectable(active, enabled = !busy, role = Role.RadioButton) {
                        select(choice)
                        expanded = false
                    }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(active, onClick = null, enabled = !busy)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(choice.label)
                        Text(listOfNotNull(if (choice.origin == ZEPP) "Default" else null,
                            choice.count?.let { "$it records seen" }, if (active) "Selected" else null)
                            .joinToString(" · "), color = muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
