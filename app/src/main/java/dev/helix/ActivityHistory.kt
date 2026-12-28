package dev.helix

import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.time.*
import kotlin.math.abs

data class Workout(val start: Instant, val end: Instant, val type: Int, val method: Int = 0) {
    val elapsed: Duration get() = Duration.between(start, end)
    val label: String get() = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Run"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Treadmill"
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walk"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Indoor cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Strength training"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hike"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Swim"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
        else -> "Workout"
    }
}

data class ActivityInterval(val start: Instant, val end: Instant, val amount: Double? = null, val type: Int? = null, val method: Int = 0)
class UnverifiedTotal : Exception()
data class ProviderTotal(val value: Double?, val origins: Set<DataOrigin>)

val activityTiles = listOf(Tile.EXERCISE, Tile.ACTIVE_CALORIES, Tile.DISTANCE)
val dailyTiles = activityTiles + Tile.STEPS

// One instance per type per read. Neither record keys nor raw intervals enter reports.
class ActivityWindow(private val week: Week, private val metric: Metric, energyOrigin: String = ZEPP) {
    private val writer = if (metric == Metric.ACTIVE_CALORIES) energyOrigin else ZEPP
    init { require(writer.isNotBlank()) }
    private val records = mutableMapOf<String, Pair<Instant, ActivityInterval>>()
    var duplicates = 0
        private set
    var checked = 0
        private set
    var withheld = 0
        private set
    var mismatch = false
        private set

    fun put(origin: String, id: String, modified: Instant, interval: ActivityInterval) {
        if (origin != writer) return
        require(id.isNotBlank() && interval.start < interval.end)
        val old = records[id]
        if (old != null) {
            duplicates++
            if (modified == old.first) require(old.second == interval)
            if (modified <= old.first) return
        }
        records[id] = modified to interval
    }

    suspend fun project(aggregate: suspend (AggregateRequest) -> ProviderTotal): Series {
        val rows = records.values.map { it.second }.sortedBy { it.start }
        if (metric == Metric.EXERCISE) {
            val sessions = rows.filter { week.contains(it.start) && it.end <= week.end }
                .map { Workout(Instant.ofEpochMilli(it.start.toEpochMilli()), Instant.ofEpochMilli(it.end.toEpochMilli()), requireNotNull(it.type), it.method) }
                .sortedWith(compareByDescending<Workout> { it.start }.thenBy { it.end }.thenBy { it.type })
            val counts = sessions.groupingBy { week.day(it.start) }.eachCount()
            val days = List(week.size) { i -> counts[i]?.let { Point(minOf(week.midnight(i+1), week.end), it.toDouble()) } }
            return Series(days, week.first, week.zone.id, week.end, sessions)
        }
        val field: AggregateMetric<*> = when (metric) {
            Metric.ACTIVE_CALORIES -> ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL
            Metric.DISTANCE -> DistanceRecord.DISTANCE_TOTAL
            else -> error("Unexpected activity metric")
        }
        val origins = setOf(DataOrigin(writer))
        val days = (0 until week.size).map { slot ->
            currentCoroutineContext().ensureActive()
            val start = week.midnight(slot)
            val end = minOf(week.midnight(slot + 1), week.end)
            if (start >= end) return@map null
            val intervals = rows.filter { it.start < end && it.end > start }
            if (intervals.isEmpty()) return@map null
            if (intervals.any { it.start < start || it.end > end } ||
                intervals.zipWithNext().any { (a, b) -> a.end > b.start }) {
                withheld++
                return@map Point(end, 0.0, "Total withheld · overlapping or boundary-crossing records", missing = true)
            }
            val expected = intervals.sumOf { requireNotNull(it.amount).also { n -> require(n.isFinite() && n >= 0) } }
            val result = aggregate(AggregateRequest(setOf(field), TimeRangeFilter.between(start, end), origins))
            val total = result.value
            if (result.origins != origins || total == null || !total.isFinite() || total < 0 ||
                abs(expected - total) > maxOf(1.0, expected) * 1e-6) {
                mismatch = true
                throw UnverifiedTotal()
            }
            checked++
            Point(end, total)
        }
        return Series(days, week.first, week.zone.id, week.end)
    }

    fun summary(): String {
        val check = when {
            mismatch -> Verdict.MISMATCH
            checked > 0 -> Verdict.MATCH
            else -> Verdict.NOT_ASSESSED
        }
        return "${metric.name} · duplicates=$duplicates · withheldDays=$withheld · totals=$check"
    }
}
