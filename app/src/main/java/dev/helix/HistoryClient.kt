package dev.helix

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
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
    Metric.SKIN to SkinTemperatureRecord::class
)

class HistoryClient {
    val audit = HistoryAudit()
    private lateinit var client: HealthConnectClient
    private val permissions = types.mapValues { HealthPermission.getReadPermission(it.value) }

    fun prepare(context: Context): Set<String> {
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

    suspend fun read() {
        val granted = client.permissionController.getGrantedPermissions()
        val end = Instant.now()
        val start = end.minus(Duration.ofDays(7))
        fun bucket(at: Instant) = Duration.between(start, at).toDays().toInt()
        audit.query(permissions.filterValues { it in granted }.keys) { metric, token ->
            val page = client.readRecords(ReadRecordsRequest(
                recordType = types.getValue(metric),
                timeRangeFilter = TimeRangeFilter.between(start, end),
                pageSize = HistoryAudit.PAGE_SIZE, pageToken = token
            ))
            val items = buildList {
                for (record in page.records) {
                    val writer = classify(record.metadata.dataOrigin.packageName,
                        record.metadata.device?.type == Device.TYPE_PHONE)
                    val at = when (record) {
                        is HeartRateRecord -> record.startTime
                        is RestingHeartRateRecord -> record.time
                        is HeartRateVariabilityRmssdRecord -> record.time
                        is StepsRecord -> record.startTime
                        is OxygenSaturationRecord -> record.time
                        is RespiratoryRateRecord -> record.time
                        is SkinTemperatureRecord -> record.startTime
                        is SleepSessionRecord -> {
                            record.stages.forEach {
                                if (it.startTime >= start && it.startTime < end)
                                    add(Evidence(bucket(it.startTime), writer, true))
                            }
                            record.startTime
                        }
                        else -> error("Unexpected record type")
                    }
                    if (at >= start && at < end) add(Evidence(bucket(at), writer))
                }
            }
            AuditPage(items, page.pageToken)
        }
    }
}
