package dev.helix

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

enum class Metric(val auditLabel: String? = null) {
    HEART_RATE, RESTING_HEART_RATE, HRV, SLEEP, STAGES, STEPS, SPO2, RESPIRATION, SKIN,
    EXERCISE("Exercise sessions"), ACTIVE_CALORIES("Active calories"), DISTANCE("Distance")
}
enum class Writer { ZEPP, GADGETBRIDGE, PHONE_METADATA, OTHER_OR_UNKNOWN }
enum class Provider { AVAILABLE, UNAVAILABLE, UPDATE_REQUIRED, ERROR }
enum class Support { YES, NO, UNKNOWN }
enum class Access { UNCHECKED, GRANTED, DENIED, REVOKED }
enum class Outcome { NOT_RUN, COMPLETE, LIMIT, REPEATED_TOKEN, RATE_LIMIT, STORAGE_ERROR, CANCELLED, TIMEOUT, UNVERIFIED_TOTAL, API_ERROR, ACCESS_ERROR, UNSUPPORTED }

fun classify(origin: String, phone: Boolean): Writer = when (origin) {
    ZEPP -> Writer.ZEPP
    "nodomain.freeyourgadget.gadgetbridge" -> Writer.GADGETBRIDGE
    else -> if (phone) Writer.PHONE_METADATA else Writer.OTHER_OR_UNKNOWN
}

// Only relative day indices and categories enter the accumulator. No record objects or tokens.
data class Evidence(val day: Int, val writer: Writer, val stage: Boolean = false)
data class AuditPage(val entries: List<Evidence>, val next: String?)

class Coverage {
    var support = Support.UNKNOWN
    var access = Access.UNCHECKED
    var outcome = Outcome.NOT_RUN
    var count = 0
        private set
    private val days = mutableSetOf<Int>()
    private val writers = mutableSetOf<Writer>()

    fun observe(item: Evidence) {
        count++
        days.add(item.day)
        writers.add(item.writer)
    }

    fun activityStatus(): String = when {
        access == Access.DENIED || access == Access.REVOKED -> "Allow reads in Health Connect and refresh"
        outcome == Outcome.UNSUPPORTED -> "Unavailable in Health Connect"
        outcome == Outcome.COMPLETE && count == 0 -> "No records starting in this window"
        outcome == Outcome.COMPLETE -> "$count records across ${days.size} dates"
        outcome == Outcome.LIMIT -> "Page limit reached · partial counts only"
        outcome == Outcome.NOT_RUN -> "Not checked · check Health Connect availability"
        outcome == Outcome.RATE_LIMIT -> "Rate limited · try later"
        outcome == Outcome.API_ERROR -> "Read failed · retry on Home"
        else -> "Incomplete · retry on Home"
    }

    fun summary(): String {
        val complete = outcome == Outcome.COMPLETE
        val presence = if (count > 0) "observed" else if (complete) "empty" else "unknown"
        return "support=$support permission=$access complete=$complete result=$outcome " +
            "presence=$presence observedCount=$count days=${days.size} sources=${writers.joinToString()} limit=${outcome == Outcome.LIMIT}"
    }
}

class HistoryAudit {
    val rows = Metric.entries.associateWith { Coverage() }
    var provider = Provider.ERROR

    fun configure(skin: Support) {
        provider = Provider.AVAILABLE
        rows.forEach { (metric, row) -> row.support = if (metric == Metric.SKIN) skin else Support.YES }
    }

    fun unfinished(reason: Outcome) {
        rows.values.filter { it.outcome == Outcome.NOT_RUN && it.support != Support.NO &&
            it.access != Access.DENIED }.forEach { it.outcome = reason }
    }

    suspend fun query(grants: Set<Metric>, read: suspend (Metric, String?) -> AuditPage) {
        // Permission outcomes are known even if an earlier query exhausts the quota.
        rows.forEach { (metric, row) ->
            val permission = if (metric == Metric.STAGES) Metric.SLEEP else metric
            when (row.support) {
                Support.NO -> row.outcome = Outcome.UNSUPPORTED
                Support.UNKNOWN -> row.outcome = Outcome.API_ERROR
                Support.YES -> row.access = if (permission in grants) Access.GRANTED else Access.DENIED
            }
        }
        for ((metric, row) in rows) {
            if (metric == Metric.STAGES) continue
            val group = if (metric == Metric.SLEEP) listOf(row, rows.getValue(Metric.STAGES)) else listOf(row)
            if (row.access != Access.GRANTED) continue
            var token: String? = null
            val outcome = try {
                var pages = 0
                val seen = mutableSetOf<String>()
                do {
                    currentCoroutineContext().ensureActive()
                    val page = read(metric, token)
                    currentCoroutineContext().ensureActive()
                    page.entries.forEach { (if (it.stage) group.last() else row).observe(it) }
                    pages++
                    token = page.next
                    if (token != null && !seen.add(token)) break
                } while (token != null && pages < MAX_PAGES)
                when {
                    token == null -> Outcome.COMPLETE
                    seen.size < pages -> Outcome.REPEATED_TOKEN
                    else -> Outcome.LIMIT
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                group.forEach { it.access = Access.REVOKED }
                Outcome.ACCESS_ERROR
            } catch (_: UnsupportedOperationException) {
                group.forEach { it.support = Support.NO }
                Outcome.UNSUPPORTED
            } catch (_: ObservationLimit) {
                Outcome.LIMIT
            } catch (_: UnverifiedTotal) {
                Outcome.UNVERIFIED_TOTAL
            } catch (_: QuotaExceeded) {
                unfinished(Outcome.RATE_LIMIT)
                return
            } catch (_: Exception) {
                Outcome.API_ERROR
            }
            group.forEach { it.outcome = outcome }
        }
    }

    fun render() = buildString {
        appendLine("Helix history import · selected writer per type · up to 30 local dates · provider=$provider")
        appendLine("Counts are observations only. Incomplete queries cannot establish absence.")
        appendLine("Activity counts are filtered records by start date. No amounts or session details in this report.")
        appendLine("Writer or phone metadata does not identify the wearable. STAGES counts stage entries.")
        rows.forEach { (metric, row) -> appendLine("${metric.name} ${row.summary()}") }
    }

    companion object {
        const val MAX_PAGES = 50
        const val PAGE_SIZE = 1000
    }
}
class QuotaExceeded : Exception()

class ObservationLimit : Exception()
