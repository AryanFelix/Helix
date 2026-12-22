package dev.helix

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private val labels = linkedMapOf(
    Metric.RESTING_HEART_RATE to ("Resting pulse" to "bpm"),
    Metric.HRV to ("HRV · RMSSD" to "ms"),
    Metric.SLEEP to ("Sleep session span" to "min"),
    Metric.STEPS to ("Daily steps" to "steps"),
    Metric.SPO2 to ("Oxygen saturation" to "%"),
    Metric.RESPIRATION to ("Respiratory rate" to "breaths/min"),
    Metric.HEART_RATE to ("Recorded heart rate" to "bpm"),
    Metric.SKIN to ("Skin temperature change" to "°C")
)

private fun age(time: Instant, now: Instant): String {
    val minutes = Duration.between(time, now).toMinutes()
    return when {
        minutes < 0 -> "clock mismatch"
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 1440 -> "${minutes / 60} h ago"
        else -> "${minutes / 1440} d ago"
    }
}

@Composable
fun Dashboard(history: HistoryCheck) {
    var confirm by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(history.dashboard) {
        while (true) {
            now = Instant.now()
            delay(30_000)
        }
    }
    if (history.dashboard.isEmpty()) return
    val style = MaterialTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Seven days · Zepp", style = style.titleLarge)
        Text("Writer only · device unverified. Daily last readings, latest session span or step total. Dashes mean unavailable.", style = style.bodySmall)
        for ((metric, label) in labels) {
            val (series, state) = history.dashboard[metric] ?: continue
            val last = series?.days?.filterNotNull()?.lastOrNull()
            val (title, unit) = label
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = style.titleMedium)
                    if (state != "COMPLETE") Text(state.replace('_', ' ') +
                        if (series != null) " · previous data" else " · no import", color = MaterialTheme.colorScheme.error)
                    if (series != null) {
                        if (last == null) Text("No Zepp readings in this window")
                        else {
                            val display = if (metric == Metric.STEPS) last.value.toLong().toString()
                                else "%.1f".format(last.value)
                            Text("$display $unit", style = style.headlineSmall, color = MaterialTheme.colorScheme.primary)
                            if (last.detail.isNotEmpty()) Text(last.detail)
                            val source = if (metric == Metric.STEPS) "Last day with data · ${series.first.plusDays(series.days.indexOfLast { it != null }.toLong())}"
                                else "Measured ${age(last.at, now)}"
                            Text(source, style = style.bodySmall)
                        }
                        Text("Imported ${age(series.imported, now)} · ${series.zone}", style = style.bodySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            series.days.forEachIndexed { index, point ->
                                Column {
                                    Text(series.first.plusDays(index.toLong()).format(DateTimeFormatter.ofPattern("dd MMM")), style = style.labelSmall)
                                    Text(point?.let { if (metric == Metric.SKIN) "%.1f".format(it.value) else "%.0f".format(it.value) } ?: "—", style = style.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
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
