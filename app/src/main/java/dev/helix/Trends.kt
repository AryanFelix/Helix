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

@Composable
fun Trends(data: Snapshots, now: Instant) {
    val options = data.selectableMetrics()
    var chosen by rememberSaveable { mutableStateOf(Tile.ASLEEP_V2) }

    var menu by remember { mutableStateOf(false) }
    var explain by rememberSaveable { mutableStateOf(false) }
    Text("Seven days · Zepp", style = MaterialTheme.typography.titleMedium)
    val hidden = titles.keys.filter { it != Tile.LEGACY_SLEEP && it !in options }
    var showHidden by rememberSaveable { mutableStateOf(false) }
    if (options.isEmpty()) Text("No readings to plot. Sync Zepp and refresh on Home.")
    if (hidden.isNotEmpty()) {
        TextButton({ showHidden = !showHidden }) {
            Text(if (showHidden) "Hide unavailable metrics" else "Why are some metrics missing?")
        }
        if (showHidden) Panel {
            for (metric in hidden) {
                Text(titles.getValue(metric), style = MaterialTheme.typography.titleSmall)
                Text(data.availability(metric).explanation)
                if (metric == Tile.SKIN) Text("Helix reads changes from a baseline. Zepp may not share these with Health Connect.")
            }
        }
    }
    if (options.isEmpty()) return
    val tile = chosen.takeIf { it in options } ?: options.first()
    Box {
        OutlinedButton({ menu = true }, Modifier.fillMaxWidth()) { Text("${titles[tile]}   ▾") }
        DropdownMenu(menu, { menu = false }) {
            options.forEach { metric ->
                DropdownMenuItem(text = { Text(titles.getValue(metric)) }, onClick = {
                    chosen = metric
                    menu = false
                })
            }
        }
    }
    val series = data[tile]?.first
    val state = data[tile]?.second
    if (state != null && state != "COMPLETE")
        Text(statusText(state) + if (series == null) "" else " · previous data", color = MaterialTheme.colorScheme.error)
    Panel {
        if (series == null) Text("No history available. Refresh on Home.")
        else {
            key(tile, series.first, series.imported) { WeekPlot(series, tile, now) }
            Text("Imported ${age(series.imported, now)} · ${series.zone}", style = MaterialTheme.typography.bodySmall)
        }
    }
    TextButton({ explain = !explain }) { Text(if (explain) "Hide explanation" else "How is this calculated?") }
    if (explain) Text(definition(tile))
}

@Composable
private fun WeekPlot(series: Series, tile: Tile, now: Instant) {
    val days = series.weekDays()
    val values = days.mapNotNull { it.reading }
    val low = values.minByOrNull { it.value }
    val high = values.maxByOrNull { it.value }
    if (low == null || high == null) {
        Text("No readings in this week")
        if (days.none { it.point != null }) {
            Text("${days.first().date.format(dayFormat)} – ${days.last().date.format(dayFormat)}")
            return
        }
    }
    var selected by rememberSaveable { mutableIntStateOf(days.indexOfLast { it.point != null }) }
    val day = days[selected]
    val colors = MaterialTheme.colorScheme
    val width = 48.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Text(day.date.format(dayFormat), style = MaterialTheme.typography.titleMedium)
    Text(day.reading.display(tile), style = MaterialTheme.typography.headlineMedium, color = colors.primary)
    if (high != null && high.value != low?.value) Text("High · ${high.display(tile)}", style = MaterialTheme.typography.labelMedium)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cell = maxOf(width, maxWidth / 7)
        Row(Modifier.horizontalScroll(rememberScrollState(Int.MAX_VALUE))) {
            days.forEachIndexed { index, entry ->
                val active = index == selected
                val ink = if (active) colors.onPrimaryContainer else colors.primary
                Column(Modifier.width(cell).background(if (active) colors.primaryContainer else Color.Transparent, CircleShape)
                    .selectable(active, onClick = { selected = index })
                    .clearAndSetSemantics {
                        contentDescription = "${entry.date.format(dayFormat)}, ${entry.reading.display(tile)}"
                        this.selected = active
                        onClick { selected = index; true }
                    }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(126.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val reading = entry.reading
                        if (reading == null || low == null || high == null) Text("—")
                        else {
                            Box(Modifier.width(1.dp).height(106.dp).background(ink.copy(alpha = .24f)))
                            val fraction = if (low.value == high.value) .5f
                                else ((reading.value - low.value) / (high.value - low.value)).toFloat()
                            Box(Modifier.offset(y = 106.dp * (.5f - fraction)).size(if (active) 16.dp else 11.dp)
                                .background(ink, CircleShape))
                        }
                    }
                    Text(entry.date.format(DateTimeFormatter.ofPattern("EEEEE")), style = MaterialTheme.typography.labelMedium)
                    Text(entry.date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
    if (low != null && high?.value != low.value) Text("Low · ${low.display(tile)}", style = MaterialTheme.typography.labelMedium)
    Text("Tap a day to inspect · — means unavailable", style = MaterialTheme.typography.bodySmall)
    day.point?.let { point ->
        if (point.detail.isNotBlank()) Text(point.detail)
        if (tile != Tile.STEPS) {
            val label = if (tile in setOf(Tile.MAIN_SPAN_V2, Tile.ASLEEP_V2, Tile.SESSION_HRV_V2, Tile.LEGACY_SLEEP))
                "Session ended" else "Measured"
            Text("$label ${age(point.at, now)}")
        }
    }
}
