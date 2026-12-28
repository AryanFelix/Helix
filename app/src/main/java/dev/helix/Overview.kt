package dev.helix

import java.time.*
import java.time.format.DateTimeFormatter

typealias Snapshots = Map<Tile, Pair<Series?, String>>
data class Day(val date: LocalDate, val point: Point?) {
    val reading get() = point?.takeUnless { it.missing }
}

fun Series.weekDays() = days.mapIndexed { i, point -> Day(first.plusDays(i.toLong()), point) }

fun Series.today(now: Instant, zone: ZoneId): Point? {
    val local = now.atZone(zone).toLocalDate()
    // Cached totals use the import zone's calendar boundaries.
    if (zone.rules != ZoneId.of(this.zone).rules) return null
    return weekDays().find { it.date == local }?.reading
}

fun Snapshots.forSession(tile: Tile, main: Point): Point? {
    val (series, state) = get(tile) ?: return null
    val (spans, spanState) = get(Tile.MAIN_SPAN_V2) ?: return null
    if (series == null || spans == null || series.zone != spans.zone || series.first != spans.first) return null
    // A failed dependency can leave a median for a previous version of the same session.
    if (tile in setOf(Tile.SESSION_HRV_V2, Tile.SLEEP_HR_MEAN_V1) && (state != "COMPLETE" || spanState != "COMPLETE")) return null
    val index = spans.days.indexOf(main)
    val candidate = series.days.getOrNull(index) ?: return null
    return candidate.takeIf { it.at == main.at && !it.missing }
}

fun age(time: Instant, now: Instant): String {
    val minutes = Duration.between(time, now).toMinutes()
    return when {
        time > now -> "check clock"
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 1440 -> "${minutes / 60} h ago"
        else -> "${minutes / 1440} d ago"
    }
}

val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
fun Point?.display(tile: Tile): String {
    if (this == null || missing) return "Unavailable"
    return when (tile) {
        Tile.ASLEEP_V2, Tile.MAIN_SPAN_V2, Tile.LEGACY_SLEEP -> "${value.toLong() / 60}h ${value.toLong() % 60}m"
        Tile.EXERCISE -> if (value == 1.0) "1 workout" else "${value.toInt()} workouts"
        Tile.ACTIVE_CALORIES -> if (value > 0 && value < .1) "<0.1 kcal" else "%.1f kcal".format(value)
        Tile.DISTANCE -> when {
            value >= 1000 -> "%.2f km".format(value / 1000)
            value > 0 && value < 1 -> "<1 m"
            else -> "%.0f m".format(value)
        }
        Tile.STEPS -> "%,d".format(value.toLong())
        Tile.SLEEP_HR_MEAN_V1 -> "%.1f bpm".format(value)
        Tile.HEART_RATE, Tile.RESTING_HEART_RATE -> "${value.toLong()} bpm"
        Tile.SPO2 -> "%.1f%%".format(value)
        Tile.SKIN -> "%.1f °C".format(value)
        Tile.RESPIRATION -> "%.1f breaths/min".format(value)
        else -> "%.1f ms".format(value)
    }
}

val titles = linkedMapOf(
    Tile.ASLEEP_V2 to "Recorded sleep",
    Tile.MAIN_SPAN_V2 to "Main session span",
    Tile.SESSION_HRV_V2 to "Session HRV median",
    Tile.HRV to "Latest HRV",
    Tile.SLEEP_HR_MEAN_V1 to "Heart rate during sleep",
    Tile.RESTING_HEART_RATE to "Resting heart rate",
    Tile.EXERCISE to "Workouts",
    Tile.ACTIVE_CALORIES to "Active energy",
    Tile.DISTANCE to "Distance",
    Tile.STEPS to "Daily steps",
    Tile.SPO2 to "Oxygen saturation",
    Tile.RESPIRATION to "Respiratory rate",
    Tile.HEART_RATE to "Recorded heart rate",
    Tile.SKIN to "Skin temperature change",
    Tile.LEGACY_SLEEP to "Legacy session span"
)

fun definition(tile: Tile) = when (tile) {
    Tile.MAIN_SPAN_V2 -> "Longest session ending on this date, including awake time. Clipped at the import boundaries."
    Tile.ASLEEP_V2 -> "Time marked sleeping, light, deep or REM in the main session. Awake and out-of-bed periods take priority. Gaps and unknown stages add no sleep."
    Tile.SESSION_HRV_V2 -> "Helix median of Zepp RMSSD readings within the main session, including awake periods. Requires sleep and HRV from one refresh."
    Tile.SLEEP_HR_MEAN_V1 -> "Arithmetic mean of unique-timestamp Zepp HR observations inside confirmed sleeping stage intervals of the selected main session. Awake, unknown and gaps are excluded. It is not provider resting heart rate or a time-weighted average. Requires sleep and HR from the same refresh."
    Tile.HRV -> "Last Zepp RMSSD reading each day, at any time of day."
    Tile.EXERCISE -> "Completed Zepp sessions count once on their local start date. Elapsed time includes pauses and continues across midnight."
    Tile.ACTIVE_CALORIES, Tile.DISTANCE -> "Selected writer’s daily total across all activity. Active energy excludes basal energy. Overlaps and intervals crossing date or refresh boundaries leave gaps. No amount is assigned to a workout."
    Tile.STEPS -> "Health Connect daily total filtered to Zepp. Today covers only the time up to refresh."
    Tile.LEGACY_SLEEP -> "Latest session span from an older version. Refresh to select main sessions."
    Tile.SKIN -> "Last Zepp temperature change relative to baseline for each day."
    else -> "Latest Zepp reading on each date. No averaging or interpolation."
}

fun statusText(state: String): String = when (state) {
    "COMPLETE" -> ""
    "DENIED", "REVOKED", "ACCESS_ERROR" -> "Access missing · check Health Connect permissions"
    "UNVERIFIED_TOTAL" -> Availability.UNVERIFIED.label
    "UNSUPPORTED" -> "Not available in Health Connect"
    "RATE_LIMIT" -> "Too many requests · try later"
    "LEGACY" -> "Earlier definition · refresh history"
    else -> "Refresh incomplete · try again"
}

enum class Focus { SLEEP, MOVEMENT, RECAP }

data class Horizon(
    val focus: Focus,
    val session: Day?,
    val asleep: Point?,
    val median: Point?,
    val steps: Point?,
    val yesterday: Point?
)

fun ZonedDateTime.homeFocus() = when (hour) {
    in 0..11 -> Focus.SLEEP
    in 12..17 -> Focus.MOVEMENT
    else -> Focus.RECAP
}

fun Snapshots.horizon(now: Instant, zone: ZoneId): Horizon {
    val local = now.atZone(zone)
    val focus = local.homeFocus()
    val main = get(Tile.MAIN_SPAN_V2)?.first?.weekDays()?.lastOrNull { it.reading != null }
    val steps = get(Tile.STEPS)?.first
    val today = steps?.today(now, zone)
    // Compare calendar dates from the same snapshot, even across DST changes.
    val yesterday = if (today == null || focus != Focus.RECAP || today.at > now ||
        get(Tile.STEPS)?.second != "COMPLETE" || steps.first.plusDays((steps.days.size - 1).toLong()) != local.toLocalDate()) null else
        steps.weekDays().find { it.date == local.toLocalDate().minusDays(1) }?.reading
            ?.takeIf { it.at == local.toLocalDate().atStartOfDay(zone).toInstant() }
    return Horizon(focus, main,
        main?.reading?.let { forSession(Tile.ASLEEP_V2, it) },
        main?.reading?.let { forSession(Tile.SESSION_HRV_V2, it) },
        today, yesterday)
}

fun Series.recent(count: Int): Series {
    val skip = (days.size - count).coerceAtLeast(0)
    val from = first.plusDays(skip.toLong())
    return copy(days = days.drop(skip), first = from,
        workouts = workouts.filter { !it.start.atZone(ZoneId.of(zone)).toLocalDate().isBefore(from) })
}
fun Snapshots.recent(count: Int): Snapshots = mapValues { (_, value) -> value.first?.recent(count) to value.second }
