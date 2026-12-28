package dev.helix

import androidx.compose.material3.*
import androidx.compose.runtime.Composable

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
    val baseline = series.baseline(tile, selected)
    if (tile in setOf(Tile.HRV, Tile.SESSION_HRV_V2, Tile.RESTING_HEART_RATE, Tile.SLEEP_HR_MEAN_V1)) {
        Text("PERSONAL REFERENCE", style = MaterialTheme.typography.titleSmall)
        if (baseline == null) Text("At least 14 earlier recorded days are needed. Missing days stay missing.", color = muted)
        else {
            Text(Point(series.imported, baseline.median).display(tile), style = MaterialTheme.typography.headlineMedium)
            Text("Median of ${baseline.count} earlier daily summaries within 28 dates. A descriptive reference, not a clinical target.", color = muted, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (series.days.size >= 14) {
        val weeks = series.compareWeeks(tile)
        Text("WEEK TO WEEK", style = MaterialTheme.typography.titleSmall)
        Text("${weeks.recentDays}/7 recent · ${weeks.priorDays}/7 prior recorded dates", color = muted)
        if (weeks.recent != null && weeks.prior != null) {
            Text("${Point(series.imported, weeks.recent).display(tile)} average · ${Point(series.imported, weeks.prior).display(tile)} prior average")
            Text(if (tile in dailyTiles) "Completed dates only. All seven dates in each period must have records." else "Available daily summaries. Measurement contexts can differ.", color = muted, style = MaterialTheme.typography.bodySmall)
        } else Text("Not enough comparable dates to show both averages.", color = muted)
    }
}
