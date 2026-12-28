package dev.helix

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class AutomaticHistory {
    private var lastAttempt: Long? = null

    fun due(data: Snapshots, now: Instant, zone: ZoneId, elapsed: Long): Boolean {
        if (lastAttempt?.let { elapsed >= it && elapsed - it < 15 * 60_000 } == true) return false
        val latest = data.values.mapNotNull { it.first }.maxByOrNull { it.imported } ?: return true
        return latest.zone != zone.id || now < latest.imported ||
            now.atZone(zone).toLocalDate() != latest.imported.atZone(zone).toLocalDate() ||
            Duration.between(latest.imported, now).toMinutes() >= 15
    }

    fun permissionRecheckAllowed() { lastAttempt = null }
    fun attempted(elapsed: Long) { lastAttempt = elapsed }
}
