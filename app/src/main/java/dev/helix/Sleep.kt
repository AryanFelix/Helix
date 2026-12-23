package dev.helix

import java.time.*
import java.time.format.DateTimeFormatter

enum class Tile {
    HEART_RATE, RESTING_HEART_RATE, HRV, STEPS, SPO2, RESPIRATION, SKIN,
    EXERCISE, ACTIVE_CALORIES, DISTANCE,
    LEGACY_SLEEP, MAIN_SPAN_V2, ASLEEP_V2, SESSION_HRV_V2
}

enum class Verdict { MATCH, MISMATCH, NOT_ASSESSED }
fun verdict(ok: Boolean) = if (ok) Verdict.MATCH else Verdict.MISMATCH

data class Night(val start: Instant, val end: Instant, val stages: List<Stage>, val clipped: Boolean) {
    val span: Long get() = end.toEpochMilli() - start.toEpochMilli()
    fun window(zone: ZoneId): String {
        val fmt = DateTimeFormatter.ofPattern("MMM d HH:mm xxx").withZone(zone)
        return "${fmt.format(start)} – ${fmt.format(end)}" + if (clipped) " · clipped" else ""
    }
}

fun clip(week: Week, start: Instant, end: Instant, stages: List<Stage>): Night? {
    val a = maxOf(week.start, start)
    val b = minOf(week.end, end)
    return if (a >= b) null else Night(a, b, stages, a != start || b != end)
}

data class Breakdown(val totals: Map<String, Long>, val asleep: Long?, val overlap: Boolean) {
    val detail get() = totals.entries.joinToString(" · ") { (name, ms) -> "$name ${ms / 60000}m" } +
        (if (overlap) " · overlap resolved" else "") +
        (if ("Gap" in totals || "Unknown" in totals) " · incomplete staging" else "")
}

// Sweep disjoint half-open segments. A count per code handles nested duplicates.
fun breakdown(n: Night): Breakdown {
    val events = sortedMapOf<Instant, MutableList<Pair<Int, Int>>>()
    fun edge(t: Instant, code: Int, delta: Int) {
        events.getOrPut(t) { mutableListOf() }.add(code to delta)
    }
    edge(n.end, 0, 0)
    for (stage in n.stages) {
        val a = maxOf(stage.from, n.start)
        val b = minOf(stage.until, n.end)
        if (b <= a) continue
        val code = stage.code.takeIf { it in 0..7 } ?: 0
        edge(a, code, 1)
        edge(b, code, -1)
    }
    val labels = listOf("Unknown", "Awake", "Sleeping", "Out of bed", "Light", "Deep", "REM", "Awake in bed")
    val counts = IntArray(8)
    val totals = sortedMapOf<String, Long>()
    var previous = n.start
    var asleep = 0L
    var known = false
    var overlap = false
    for ((time, changes) in events) {
        val ms = time.toEpochMilli() - previous.toEpochMilli()
        if (ms > 0) {
            val awake = listOf(3, 1, 7).firstOrNull { counts[it] > 0 }
            val sleep = listOf(2, 4, 5, 6).filter { counts[it] > 0 }
            if (counts.sum() > 1) overlap = true
            if (awake != null || sleep.isNotEmpty()) known = true
            if (awake == null && sleep.isNotEmpty()) asleep += ms
            val label = when {
                awake != null -> labels[awake]
                sleep.size > 1 -> "Mixed sleep"
                sleep.size == 1 -> labels[sleep.first()]
                counts[0] > 0 -> "Unknown"
                else -> "Gap"
            }
            totals[label] = (totals[label] ?: 0L) + ms
        }
        changes.forEach { (code, delta) -> counts[code] += delta }
        previous = time
    }
    return Breakdown(totals, asleep.takeIf { known }, overlap)
}

fun Night.median(points: List<Point>): Pair<Double?, Int> {
    val values = points.filter { it.at >= start && it.at < end }.map { it.value }.sorted()
    val size = values.size
    return if (size == 0) null to 0 else
        (values[(size - 1) / 2] + values[size / 2]) / 2 to size
}

class SleepInputs(val week: Week) {
    private val nights = sortedMapOf<String, Pair<Instant, Night?>>()
    private val observations = sortedMapOf<String, Pair<Instant, Point>>()
    private var seen = 0
    var duplicates = 0
        private set
    val dedup get() = if (duplicates == 0) Verdict.NOT_ASSESSED
        else verdict(seen - duplicates == nights.size + observations.size)
    var consistent = Verdict.NOT_ASSESSED

    private fun <T> put(map: MutableMap<String, Pair<Instant, T>>, id: String, modified: Instant, data: T) {
        require(id.isNotBlank())
        seen++
        val old = map[id]
        if (old != null) duplicates++
        if (old == null || modified > old.first) map[id] = modified to data
    }

    fun sleep(id: String, modified: Instant, night: Night?) = put(nights, id, modified, night)
    fun hrv(id: String, modified: Instant, point: Point) = put(observations, id, modified, point)

    fun inputs() = nights.values.mapNotNull { it.second } to observations.values.map { it.second }

    fun derive(sleepComplete: Boolean, hrvComplete: Boolean): Map<Tile, Series> {
        if (!sleepComplete) return emptyMap()
        val (sessions, points) = inputs()
        val grouped = sessions.groupBy { week.day(minOf(it.end, week.end.minusNanos(1))) }
        val result = mutableMapOf<Tile, MutableList<Point?>>()
        fun add(tile: Tile) = MutableList<Point?>(7) { null }.also { result[tile] = it }
        val spans = add(Tile.MAIN_SPAN_V2)
        val sleep = add(Tile.ASLEEP_V2)
        val medians = if (hrvComplete) add(Tile.SESSION_HRV_V2) else null
        var valid = true
        for ((day, choices) in grouped) {
            val n = choices.maxWith(compareBy<Night> { it.span }.thenBy { it.end })
            val b = breakdown(n)
            val window = n.window(week.zone)
            val at = n.end
            valid = valid && b.totals.values.sum() == n.span && (b.asleep ?: 0L) in 0..n.span
            spans[day] = Point(at, n.span / 60000.0, "$window · longest of ${choices.size} · ${choices.size - 1} possible naps")
            sleep[day] = Point(at, (b.asleep ?: 0L) / 60000.0, "$window\n${b.detail}", b.asleep == null)
            if (medians != null) {
                val (value, count) = n.median(points)
                medians[day] = Point(at, value ?: 0.0, "$window · $count observations", value == null)
            }
        }
        if (grouped.isNotEmpty()) consistent = verdict(valid)
        return result.mapValues { Series(it.value, week.first, week.zone.id, Instant.now()) }
    }
}

data class Projection(val values: Map<Tile, Series>, val status: Map<Tile, String>)

fun project(source: HistoryClient, states: Map<Metric, String>): Projection {
    val status = mutableMapOf<Tile, String>()
    val values = mutableMapOf<Tile, Series>()
    for ((metric, state) in states) {
        if (metric == Metric.SLEEP || metric == Metric.STAGES) continue
        val tile = Tile.valueOf(metric.name)
        status[tile] = state
        if (state == "COMPLETE") source.completed[metric]?.let { values[tile] = it }
    }
    val sleep = states.getValue(Metric.SLEEP)
    val hrv = states.getValue(Metric.HRV)
    status[Tile.MAIN_SPAN_V2] = sleep
    status[Tile.ASLEEP_V2] = sleep
    status[Tile.SESSION_HRV_V2] = if (sleep == "COMPLETE") hrv else sleep
    source.sleepInputs?.let { values.putAll(it.derive(sleep == "COMPLETE", hrv == "COMPLETE")) }
    return Projection(values, status)
}

// Compare the actual in-memory inputs, never export source content or a digest.
// Keep only one prior complete comparison in the ViewModel.
class CalculationChecks {
    private var prior: Pair<List<Night>, List<Point>>? = null
    private var previous: Map<Tile, List<Point?>>? = null
    private var calendar: Pair<LocalDate, ZoneId>? = null

    fun clear() {
        prior = null
        previous = null
        calendar = null
    }

    fun verify(inputs: SleepInputs?, projection: Projection, loaded: Map<Tile, Pair<Series?, String>>): String {
        val persisted = if (projection.values.isEmpty()) Verdict.NOT_ASSESSED else verdict(
            projection.values.all { (tile, series) ->
                val normalized = series.copy(
                    imported = Instant.ofEpochMilli(series.imported.toEpochMilli()),
                    days = series.days.map { p -> p?.copy(at = Instant.ofEpochMilli(p.at.toEpochMilli())) }
                )
                normalized == loaded[tile]?.first
            }
        )
        var repeat = Verdict.NOT_ASSESSED
        if (inputs != null && Tile.SESSION_HRV_V2 in projection.values) {
            val dates = inputs.week.first to inputs.week.zone
            val current = inputs.inputs()
            val displayed = projection.values.filterKeys {
                it in setOf(Tile.MAIN_SPAN_V2, Tile.ASLEEP_V2, Tile.SESSION_HRV_V2)
            }.mapValues { it.value.days }
            if (current.first.isNotEmpty() && dates == calendar && current == prior)
                repeat = verdict(displayed == previous)
            calendar = dates
            prior = current
            previous = displayed
        }
        return "Definitions v2 · cache=$persisted · repeat=$repeat · stages=${inputs?.consistent ?: Verdict.NOT_ASSESSED} · dedup=${inputs?.dedup ?: Verdict.NOT_ASSESSED} · duplicate source IDs=${inputs?.duplicates ?: 0}\n"
    }
}
