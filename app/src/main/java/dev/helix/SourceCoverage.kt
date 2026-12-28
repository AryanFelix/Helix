package dev.helix

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

// A separate, transient counter. No records, origins or tokens in the result.
class SourceCounts {
    val writers = mutableMapOf<String, Int>()
    val complete get() = outcome == Outcome.COMPLETE
    private var zepp = 0
    private var other = 0
    private var unknown = 0
    private var outcome = Outcome.NOT_RUN

    fun observe(week: Week, start: java.time.Instant, origin: String) {
        if (!week.contains(start)) return
        if (origin.isNotBlank()) writers[origin] = (writers[origin] ?: 0) + 1
        when {
            origin == ZEPP -> zepp++
            origin.isBlank() -> unknown++
            else -> other++
        }
    }

    suspend fun scan(read: suspend (String?) -> String?) {
        val seen = mutableSetOf<String>()
        var token: String? = null
        outcome = try {
            repeat(5) {
                currentCoroutineContext().ensureActive()
                val next = read(token)
                currentCoroutineContext().ensureActive()
                if (next == null) {
                    outcome = Outcome.COMPLETE
                    return
                }
                if (!seen.add(next)) {
                    outcome = Outcome.REPEATED_TOKEN
                    return
                }
                token = next
            }
            Outcome.LIMIT
        } catch (e: CancellationException) {
            outcome = Outcome.CANCELLED
            throw e
        } catch (_: SecurityException) {
            Outcome.ACCESS_ERROR
        } catch (_: UnsupportedOperationException) {
            Outcome.UNSUPPORTED
        } catch (_: QuotaExceeded) {
            Outcome.RATE_LIMIT
        } catch (_: Exception) {
            Outcome.API_ERROR
        }
    }

    val rateLimited get() = outcome == Outcome.RATE_LIMIT
    fun summary() = "result=$outcome ZEPP=$zepp OTHER=$other UNKNOWN=$unknown"
}

internal fun HistoryAudit.sourceChecks() = listOf(Metric.EXERCISE, Metric.ACTIVE_CALORIES).filter {
    val row = rows.getValue(it)
    row.access == Access.GRANTED && ((it == Metric.ACTIVE_CALORIES && row.outcome == Outcome.UNVERIFIED_TOTAL) ||
        (row.outcome == Outcome.COMPLETE && (it == Metric.ACTIVE_CALORIES || row.count == 0))) &&
        rows.values.none { entry -> entry.outcome == Outcome.RATE_LIMIT }
}
