package dev.helix

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class RelativeRange { BELOW, WITHIN, ABOVE, NOT_ENOUGH_DATA, PARTIAL_DAY }
data class MetricContext(val mean: Double?, val days: Int, val range: RelativeRange, val lower: Double? = null, val upper: Double? = null)

// Context for daily dashboard summaries, never a clinical score or all-sample mean.
fun Series.context(tile: Tile, selected: Int): MetricContext {
    val eligible = days.mapIndexedNotNull { i, p ->
        p?.takeUnless { it.missing || tile in dailyTiles && i == days.lastIndex }?.let { i to it.value }
    }
    val reference = eligible.filter { it.first != selected && it.first < selected }.map { it.second }.sorted()
    val value = days.getOrNull(selected)?.takeUnless { it.missing }?.value
    fun quantile(p: Double): Double {
        val index = (reference.size - 1) * p
        val lower = index.toInt()
        val upper = kotlin.math.ceil(index).toInt()
        return reference[lower] + (reference[upper] - reference[lower]) * (index - lower)
    }
    val range = when {
        tile in dailyTiles && selected == days.lastIndex -> RelativeRange.PARTIAL_DAY
        value == null || reference.size < 4 -> RelativeRange.NOT_ENOUGH_DATA
        value < quantile(.25) -> RelativeRange.BELOW
        value > quantile(.75) -> RelativeRange.ABOVE
        else -> RelativeRange.WITHIN
    }
    return MetricContext(eligible.map { it.second }.takeIf { it.isNotEmpty() }?.average(), eligible.size, range,
        if (reference.size >= 4) quantile(.25) else null, if (reference.size >= 4) quantile(.75) else null)
}

fun metricGuidance(tile: Tile) = when (tile) {
    Tile.HRV, Tile.SESSION_HRV_V2 -> "HRV varies between people and from day to day. Look for a pattern across several nights. Consistent sleep and time to recover from hard activity can help. A higher single reading is not automatically better."
    Tile.SLEEP_HR_MEAN_V1 -> "This mean uses observed heart-rate samples during confirmed sleeping stages. Gaps are excluded, and unequal sampling is not time-weighted. It is not the writer’s resting heart rate. Consistent wear and sleep routines make comparisons more useful."
    Tile.RESTING_HEART_RATE -> "Compare similar conditions over time. Sleep, stress, recent exercise and illness can change resting heart rate. Build regular activity gradually and give yourself recovery time."
    Tile.ASLEEP_V2, Tile.MAIN_SPAN_V2, Tile.LEGACY_SLEEP -> "Most adults need 7–9 hours of sleep. A regular sleep schedule and a dark, quiet room can help. Recorded sleep depends on stage coverage. Session span also includes awake time."
    Tile.STEPS -> "This is recorded movement, not a fitness score. Start from your usual activity and increase gradually. Short walks and breaks from sitting are practical ways to move more."
    Tile.ACTIVE_CALORIES -> "Active energy is a provider estimate that excludes basal energy. More is not always better. Use a consistent source and focus on sustainable activity, not chasing a calorie total."
    Tile.DISTANCE -> "Distance describes recorded travel. It does not establish exercise intensity. Compare completed days from the same writer, and increase activity gradually if that suits your goals."
    Tile.EXERCISE -> "Session count reflects records shared by the writer. Fewer records do not prove less activity. The elapsed span includes pauses. Activity calories cannot identify a missing workout."
    Tile.SPO2 -> "Oxygen readings depend on measurement conditions and device accuracy. This recent range is not a medical normal range. If an unexpected reading persists or you feel unwell, discuss it with a clinician."
    Tile.RESPIRATION -> "Breathing rate depends on rest, activity and measurement conditions. Compare similar readings over time. This daily latest value may come from a different context each day."
    Tile.SKIN -> "These are changes from the writer’s baseline, not absolute body temperature. A warmer or cooler value is not a health verdict. Check consistent measurement conditions and longer-term patterns."
    else -> "A daily latest reading can come from rest or activity. Compare similar contexts. One value cannot establish a trend."
}

@Composable
fun MetricMeaning(series: Series, tile: Tile, selected: Int, reference: Series = series) {
    val context = series.context(tile, selected)
    HorizontalDivider()
    Text("RECENT CONTEXT", style = MaterialTheme.typography.titleMedium)
    context.mean?.let { mean ->
        Text(Point(series.imported, mean).display(tile), style = MaterialTheme.typography.headlineMedium, fontFamily = numerals)
        Text("Average of ${context.days} available daily summaries${if (tile in dailyTiles) " · completed dates only" else ""}",
            color = muted, style = MaterialTheme.typography.bodySmall)
    }
    Text(when (context.range) {
        RelativeRange.BELOW -> "Below your recent middle range"
        RelativeRange.WITHIN -> "Within your recent middle range"
        RelativeRange.ABOVE -> "Above your recent middle range"
        RelativeRange.PARTIAL_DAY -> "Day in progress · range comparison waits for a completed date"
        RelativeRange.NOT_ENOUGH_DATA -> "More comparable days needed for a range"
    }, color = tile.tone(), style = MaterialTheme.typography.titleSmall)
    Text("Your middle range covers the central 50% of at least four earlier available daily summaries in this snapshot. It describes your recent records, not a medical target.",
        color = muted, style = MaterialTheme.typography.bodySmall)
    val referenceIndex = java.time.temporal.ChronoUnit.DAYS.between(reference.first, series.first.plusDays(selected.toLong())).toInt()
    if (reference.zone == series.zone && reference.imported == series.imported && referenceIndex in reference.days.indices)
        LongerContext(reference, tile, referenceIndex)
    Text(metricGuidance(tile), style = MaterialTheme.typography.bodyMedium)
}
