package dev.helix

import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

class PersonalBaseline(val median: Double, val count: Int)
fun Series.baseline(tile: Tile, selected: Int): PersonalBaseline? {
    if (tile !in setOf(Tile.HRV, Tile.SESSION_HRV_V2, Tile.RESTING_HEART_RATE, Tile.SLEEP_HR_MEAN_V1)) return null
    val values = days.take(selected).takeLast(28).mapNotNull { it?.takeUnless { p -> p.missing }?.value }.sorted()
    if (values.size < 14) return null
    return PersonalBaseline((values[(values.size-1)/2] + values[values.size/2])/2, values.size)
}
class WeekComparison(val recent: Double?, val prior: Double?, val recentDays: Int, val priorDays: Int)
fun Series.compareWeeks(tile: Tile): WeekComparison {
    val end = days.size - if (tile in dailyTiles) 1 else 0
    fun values(from: Int, until: Int) = (from.coerceAtLeast(0) until until.coerceAtLeast(0)).mapNotNull { days.getOrNull(it)?.takeUnless { p -> p.missing }?.value }
    val recent = values(end-7,end)
    val prior = values(end-14,end-7)
    val minimum = if (tile in dailyTiles) 7 else 4
    return WeekComparison(recent.takeIf { it.size >= minimum }?.average(), prior.takeIf { it.size >= minimum }?.average(), recent.size, prior.size)
}

@Composable
fun LongerContext(series: Series, tile: Tile, selected: Int) {
    series.baseline(tile, selected)?.let {
        SummaryValue("Your usual level", Point(series.imported, it.median).display(tile), note = "${it.count} earlier days")
    }
    WeekComparisonView(series, tile)
}

@Composable
fun WeekComparisonView(series: Series, tile: Tile) {
    if (series.days.size < 14) return
    val weeks = androidx.compose.runtime.remember(series, tile) { series.compareWeeks(tile) }
    HorizontalDivider()
    Text("Week by week", style = MaterialTheme.typography.titleMedium)
    androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.fillMaxWidth(),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)) {
        SummaryValue(if (tile in dailyTiles) "Last 7 full days" else "Latest 7 days",
            weeks.recent?.let { Point(series.imported, it).display(tile) } ?: "—",
            modifier = androidx.compose.ui.Modifier.weight(1f), note = "${weeks.recentDays} days with data")
        SummaryValue("7 days before", weeks.prior?.let { Point(series.imported, it).display(tile) } ?: "—",
            modifier = androidx.compose.ui.Modifier.weight(1f), note = "${weeks.priorDays} days with data")
    }
}
