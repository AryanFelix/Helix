package dev.helix

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable
fun Disclosure(title: String, content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClickLabel = if (expanded) "Collapse $title" else "Expand $title") { expanded = !expanded }
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" },
            verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Box(Modifier.padding(start = 12.dp).graphicsLayer { rotationZ = if (expanded) 90f else 0f }) { GlyphIcon(Glyph.NEXT, muted) }
        }
        if (expanded) Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun SummaryValue(label: String, value: String, modifier: Modifier = Modifier, note: String? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = muted, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.headlineMedium, fontFamily = numerals)
        if (note != null) Text(note, color = muted, style = MaterialTheme.typography.bodySmall)
    }
}


@Composable
fun RecordDetails(detail: String) {
    for (part in detail.split(" · ", "\n")) {
        val duration = Regex("^([A-Za-z ]+) ([0-9]+)m$").matchEntire(part)
        if (duration != null) {
            val label = when (duration.groupValues[1]) {
                "Gap" -> "No stage recorded"
                "Unknown" -> "Unknown stage"
                "Mixed sleep" -> "Overlapping sleep stages"
                else -> duration.groupValues[1]
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(label, Modifier.weight(1f), color = muted)
                Text("${duration.groupValues[2]} min", style = MaterialTheme.typography.titleMedium)
            }
        } else Text(part.replace("observations", "readings")
            .replace("incomplete staging", "Some sleep stages are missing")
            .replace("overlap resolved", "Overlapping stages counted once")
            .replace(Regex("longest of ([0-9]+)"), "Main sleep chosen from $1 sessions")
            .replace(Regex("([0-9]+) possible naps"), "$1 shorter sessions"), color = muted)
    }
}
