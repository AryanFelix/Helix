package dev.helix

enum class Availability(val label: String) {
    AVAILABLE("Available"),
    WITHHELD("Totals withheld · overlapping or boundary-crossing records"),
    NO_RECORDS("No readings from this source in these seven days"),
    PERMISSION("Allow read access in Health Connect, then refresh"),
    UNSUPPORTED("This Health Connect feature is unavailable"),
    UNVERIFIED("Could not verify the source total · sync and refresh"),
    FAILED("Import failed or incomplete · retry on Home"),
    RETAINED("Showing earlier data"),
    UNCHECKED("Refresh on Home to check")
}

// Keep the reason for a failed update even when an earlier week remains readable.
data class CoverageState(val display: Availability, val cause: Availability) {
    val visible get() = display == Availability.AVAILABLE || display == Availability.RETAINED
    val explanation get() = if (display == Availability.RETAINED)
        "${display.label} · ${cause.label}" else display.label
}

fun Snapshots.availability(tile: Tile): CoverageState {
    val snapshot = this[tile]
    val populated = snapshot?.first?.days?.any { it != null && !it.missing } == true
    val outcome = when (snapshot?.second) {
        null -> Availability.UNCHECKED
        "COMPLETE" -> when {
            populated -> Availability.AVAILABLE
            tile in activityTiles && snapshot.first?.days?.any { it?.missing == true } == true -> Availability.WITHHELD
            else -> Availability.NO_RECORDS
        }
        "DENIED", "ACCESS_ERROR", "REVOKED" -> Availability.PERMISSION
        "UNVERIFIED_TOTAL" -> Availability.UNVERIFIED
        "UNSUPPORTED" -> Availability.UNSUPPORTED
        else -> Availability.FAILED
    }
    return CoverageState(if (populated && outcome != Availability.AVAILABLE) Availability.RETAINED else outcome, outcome)
}

fun Snapshots.selectableMetrics() = titles.keys.filter { availability(it).visible }
