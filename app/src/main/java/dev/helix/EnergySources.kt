package dev.helix

import android.content.Context
import android.content.pm.PackageManager

// Only the selected origin is persisted. Never pass this object into a report.
class EnergyChoice(val origin: String, val label: String, val count: Int?)

fun energyChoices(selected: String, counts: Map<String, Int>, resolve: (String) -> String?): List<EnergyChoice> {
    val keys = (setOf(ZEPP, selected) + counts.keys).filter { it.isNotBlank() }.sorted()
    val labels = keys.associateWith { key ->
        if (key == ZEPP) "Zepp" else resolve(key)?.trim()
            ?.takeUnless { it.isBlank() || it == key || it.equals("Zepp", true) }?.take(64) ?: "Unnamed writer"
    }
    val groups = keys.groupBy { labels.getValue(it) }
    return keys.sortedBy { it != ZEPP }.map { key ->
        val name = labels.getValue(key)
        val group = groups.getValue(name)
        val suffix = if (group.size > 1) " · ${group.indexOf(key) + 1}" else ""
        EnergyChoice(key, name + suffix, counts[key])
    }
}

fun Context.writerLabel(origin: String): String? = runCatching {
    val info = packageManager.getApplicationInfo(origin, PackageManager.ApplicationInfoFlags.of(0))
    packageManager.getApplicationLabel(info).toString()
}.getOrNull()
