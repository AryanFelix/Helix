package dev.helix

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.ZoneId
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.time.Instant
import kotlin.reflect.KClass

private val types: Map<Metric, KClass<out Record>> = mapOf(
    Metric.HEART_RATE to HeartRateRecord::class,
    Metric.RESTING_HEART_RATE to RestingHeartRateRecord::class,
    Metric.HRV to HeartRateVariabilityRmssdRecord::class,
    Metric.SLEEP to SleepSessionRecord::class,
    Metric.STEPS to StepsRecord::class,
    Metric.SPO2 to OxygenSaturationRecord::class,
    Metric.RESPIRATION to RespiratoryRateRecord::class,
    Metric.SKIN to SkinTemperatureRecord::class,
    Metric.EXERCISE to ExerciseSessionRecord::class,
    Metric.ACTIVE_CALORIES to ActiveCaloriesBurnedRecord::class,
    Metric.DISTANCE to DistanceRecord::class
)

// Only an in-window start and the exact writer can contribute to activity coverage.
internal fun activityEvidence(week: Week, origin: String, start: Instant): Evidence? =
    if (origin == ZEPP && week.contains(start)) Evidence(week.day(start), Writer.ZEPP) else null

open class HistoryClient(val energyOrigin: String = ZEPP) {
    init { require(energyOrigin.isNotBlank()) }
    internal fun writer(metric: Metric) = if (metric == Metric.ACTIVE_CALORIES) energyOrigin else ZEPP
    var sleepInputs: SleepInputs? = null
    val audit = HistoryAudit()
    private lateinit var client: HealthConnectClient
    internal val permissions = types.mapValues { HealthPermission.getReadPermission(it.value) }

    open fun prepare(context: Context): Set<String> {
        audit.provider = when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> Provider.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Provider.UPDATE_REQUIRED
            else -> Provider.UNAVAILABLE
        }
        if (audit.provider != Provider.AVAILABLE) return emptySet()
        client = HealthConnectClient.getOrCreate(context)
        val skin = try {
            if (client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE) Support.YES else Support.NO
        } catch (_: Exception) { Support.UNKNOWN }
        audit.configure(skin)
        return permissions.filterKeys { audit.rows.getValue(it).support == Support.YES }.values.toSet()
    }

    open suspend fun granted(): Set<String> = client.permissionController.getGrantedPermissions()

    val sources = mutableMapOf<Metric, SourceCounts>()
    val activity = mutableMapOf<Metric, ActivityWindow>()
    val completed = mutableMapOf<Metric, Series>()

    open suspend fun read(progress: (String) -> Unit) {
        val granted = client.permissionController.getGrantedPermissions()
        val week = Week(Instant.now(), ZoneId.systemDefault())
        val inputs = SleepInputs(week).also { sleepInputs = it }
        var candidates = Candidates(week)
        var pageNumber = 0
        audit.query(permissions.filterValues { it in granted }.keys) { metric, token ->
            if (token == null) {
                candidates = Candidates(week)
                pageNumber = 0
            }
            progress("${metric.name.replace('_', ' ')} · page ${++pageNumber}")
            try {
                // Include sessions beginning before the first local midnight.
                val from = when (metric) {
                    Metric.SLEEP -> week.midnight(-7)
                    Metric.ACTIVE_CALORIES, Metric.DISTANCE -> week.midnight(-1)
                    else -> week.start
                }
                val window = if (metric.auditLabel != null)
                    activity.getOrPut(metric) { ActivityWindow(week, metric, energyOrigin) } else null
                val page = client.readRecords(ReadRecordsRequest(
                    recordType = types.getValue(metric),
                    timeRangeFilter = TimeRangeFilter.between(from, week.end),
                    dataOriginFilter = setOf(DataOrigin(writer(metric))),
                    pageSize = HistoryAudit.PAGE_SIZE, pageToken = token
                ))
                val evidence = mutableListOf<Evidence>()
                for (record in page.records) {
                    currentCoroutineContext().ensureActive()
                    val meta = record.metadata
                    if (window != null) {
                        if (meta.dataOrigin.packageName != writer(metric)) continue
                        val interval = when (record) {
                            is ExerciseSessionRecord -> ActivityInterval(record.startTime, record.endTime, type = record.exerciseType)
                            is ActiveCaloriesBurnedRecord -> ActivityInterval(record.startTime, record.endTime, record.energy.inKilocalories)
                            is DistanceRecord -> ActivityInterval(record.startTime, record.endTime, record.distance.inMeters)
                            else -> error("Unexpected activity type")
                        }
                        window.put(meta.dataOrigin.packageName, meta.id, meta.lastModifiedTime, interval)
                        if (week.contains(interval.start)) evidence.add(Evidence(week.day(interval.start),
                            if (writer(metric) == ZEPP) Writer.ZEPP else Writer.OTHER_OR_UNKNOWN))
                        continue
                    }
                    if (meta.dataOrigin.packageName != ZEPP) continue
                    val points = when (record) {
                        is HeartRateRecord -> record.samples.filter { week.contains(it.time) }
                            .groupBy { week.day(it.time) }.values.map { samples ->
                                val latest = samples.maxBy { it.time }
                                Point(latest.time, latest.beatsPerMinute.toDouble())
                            }
                        is RestingHeartRateRecord -> listOf(Point(record.time, record.beatsPerMinute.toDouble()))
                        is HeartRateVariabilityRmssdRecord -> listOf(Point(record.time, record.heartRateVariabilityMillis))
                        is OxygenSaturationRecord -> listOf(Point(record.time, record.percentage.value))
                        is RespiratoryRateRecord -> listOf(Point(record.time, record.rate))
                        is SkinTemperatureRecord -> record.deltas.map { Point(it.time, it.delta.inCelsius) }
                        is SleepSessionRecord -> {
                            val stages = record.stages.map { Stage(it.startTime, it.endTime, it.stage) }
                            for (stage in stages) if (stage.until > week.start && stage.from < week.end)
                                evidence.add(Evidence(week.day(maxOf(stage.from, week.start)), Writer.ZEPP, true))
                            val night = clip(week, record.startTime, record.endTime, stages)
                            inputs.sleep(meta.id, meta.lastModifiedTime, night)
                            if (night != null) evidence.add(Evidence(week.day(minOf(night.end, week.end.minusNanos(1))), Writer.ZEPP))
                            continue
                        }
                        is StepsRecord -> {
                            if (record.endTime > week.start && record.startTime < week.end)
                                evidence.add(Evidence(week.day(maxOf(record.startTime, week.start)), Writer.ZEPP))
                            continue // Never add overlapping raw step counts.
                        }
                        else -> throw UnsupportedOperationException()
                    }
                    if (metric == Metric.HRV) inputs.hrv(meta.id, meta.lastModifiedTime, points.single())
                    val last = points.filter { week.contains(it.at) }.maxByOrNull { it.at }
                    if (last != null) evidence.add(Evidence(week.day(last.at), Writer.ZEPP))
                    candidates.put(meta.dataOrigin.packageName, meta.id, meta.lastModifiedTime, points)
                }
                if (page.pageToken == null && window != null) {
                    completed[metric] = window.project { request ->
                        val result = client.aggregate(request)
                        val value = when (metric) {
                            Metric.ACTIVE_CALORIES -> result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
                            Metric.DISTANCE -> result[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                            else -> error("Unexpected aggregation")
                        }
                        ProviderTotal(value, result.dataOrigins)
                    }
                } else if (page.pageToken == null) {
                    completed[metric] = if (metric == Metric.STEPS) stepSeries(week) { request ->
                        val result = client.aggregate(request)
                        check(result.dataOrigins.all { it.packageName == ZEPP })
                        result[StepsRecord.COUNT_TOTAL]
                    } else candidates.series()
                }
                AuditPage(evidence, page.pageToken)
            } catch (e: Exception) {
                throw normalize(e)
            }
        }

        // Run last, inside the same refresh deadline. No writes to completed or audit.
        for (metric in audit.sourceChecks()) {
            val counts = SourceCounts()
            sources[metric] = counts
            counts.scan { token ->
                try {
                    val page = client.readRecords(ReadRecordsRequest(
                        recordType = types.getValue(metric),
                        timeRangeFilter = TimeRangeFilter.between(week.start, week.end),
                        dataOriginFilter = emptySet(), pageSize = HistoryAudit.PAGE_SIZE, pageToken = token
                    ))
                    for (record in page.records) {
                        currentCoroutineContext().ensureActive()
                        val start = when (record) {
                            is ExerciseSessionRecord -> record.startTime
                            is ActiveCaloriesBurnedRecord -> record.startTime
                            else -> error("Unexpected source type")
                        }
                        counts.observe(week, start, record.metadata.dataOrigin.packageName)
                    }
                    page.pageToken
                } catch (e: Exception) {
                    throw normalize(e)
                }
            }
            if (counts.rateLimited) break
        }
    }

    private fun normalize(e: Exception): Exception {
        if (android.os.Build.VERSION.SDK_INT >= 34 && listOf(e, e.cause).any {
                it is android.health.connect.HealthConnectException &&
                    it.errorCode == android.health.connect.HealthConnectException.ERROR_RATE_LIMIT_EXCEEDED
            })
            return QuotaExceeded()
        return e
    }

}

suspend fun stepSeries(week: Week, aggregate: suspend (AggregateRequest) -> Long?): Series {
    val days = (0..6).map { day ->
        currentCoroutineContext().ensureActive()
        val start = week.midnight(day)
        val end = minOf(week.midnight(day + 1), week.end)
        if (end <= start) return@map null
        aggregate(AggregateRequest(
            metrics = setOf(StepsRecord.COUNT_TOTAL),
            timeRangeFilter = TimeRangeFilter.between(start, end),
            dataOriginFilter = setOf(DataOrigin(ZEPP))
        ))?.let { Point(end, it.toDouble()) }
    }
    return Series(days, week.first, week.zone.id, Instant.now())
}
