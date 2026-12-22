package dev.helix

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.*
import androidx.core.database.sqlite.transaction

const val ZEPP = "com.huami.watch.hmwatchmanager"

class Week(val end: Instant, val zone: ZoneId) {
    val first = end.atZone(zone).toLocalDate().minusDays(6)
    fun midnight(day: Int) = first.plusDays(day.toLong()).atStartOfDay(zone).toInstant()
    val start = midnight(0)
    fun day(at: Instant) = (at.atZone(zone).toLocalDate().toEpochDay() - first.toEpochDay()).toInt()
    fun contains(at: Instant) = at >= start && at < end
}

data class Point(val at: Instant, val value: Double, val detail: String = "")
data class Stage(val from: Instant, val until: Instant, val code: Int)
data class Series(val days: List<Point?>, val first: LocalDate, val zone: String, val imported: Instant)

// Daily latest observation, never a sum of possibly overlapping sessions.
class Candidates(private val week: Week) {
    private val records = mutableMapOf<String, Pair<Instant, List<Point>>>()

    fun put(origin: String, id: String, modified: Instant, observations: List<Point>) {
        if (origin != ZEPP) return
        require(id.isNotBlank())
        val old = records[id]
        if (old == null || modified > old.first) records[id] = modified to observations
    }

    fun series(): Series {
        val days = MutableList<Point?>(7) { null }
        for ((_, points) in records.values) for (point in points) {
            if (!week.contains(point.at)) continue
            val index = week.day(point.at)
            if (days[index] == null || point.at > days[index]!!.at) days[index] = point
        }
        return Series(days, week.first, week.zone.id, Instant.now())
    }
}

fun sleepPoint(week: Week, start: Instant, end: Instant, stages: List<Stage>): Point? {
    val from = maxOf(start, week.start)
    val until = minOf(end, week.end)
    if (until <= from) return null
    val labels = listOf("Unknown", "Awake", "Sleeping", "Out of bed", "Light", "Deep", "REM", "Awake in bed")
    val totals = sortedMapOf<String, Long>()
    var cursor = from
    for (stage in stages.sortedBy { it.from }) {
        val a = maxOf(cursor, stage.from)
        val b = minOf(until, stage.until)
        if (a >= b) continue
        val label = labels.getOrNull(stage.code) ?: "Unknown"
        totals[label] = (totals[label] ?: 0L) + Duration.between(a, b).toMillis()
        cursor = b
    }
    val detail = totals.entries.joinToString(" · ") { (name, ms) -> "$name ${ms / 60000}m" }
        .ifEmpty { "Stages unavailable" }
    val clipped = if (from != start || until != end) "Window clipped · " else ""
    return Point(minOf(until, week.end.minusNanos(1)), Duration.between(from, until).toMillis() / 60000.0,
        clipped + detail)
}

// Cache only the dashboard projection. Every completed type replaces all seven slots,
// including empty slots. Unfinished types retain their previous snapshot.
class DashboardDb(context: Context) : SQLiteOpenHelper(context, "dashboard.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE days(metric TEXT, slot INTEGER, measured INTEGER, amount REAL, detail TEXT, firstDay TEXT, zone TEXT, imported INTEGER, PRIMARY KEY(metric,slot))")
        db.execSQL("CREATE TABLE results(metric TEXT PRIMARY KEY, state TEXT)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun replace(series: Map<Metric, Series>, states: Map<Metric, String>) {
        val db = writableDatabase
        db.transaction {
            for ((metric, snapshot) in series) {
                require(snapshot.days.size == 7)
                snapshot.days.forEachIndexed { slot, p ->
                    db.execSQL("INSERT OR REPLACE INTO days VALUES(?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(metric.name, slot, p?.at?.toEpochMilli(), p?.value, p?.detail,
                            snapshot.first.toString(), snapshot.zone, snapshot.imported.toEpochMilli()))
                }
            }
            states.forEach { (metric, state) ->
                db.execSQL("INSERT OR REPLACE INTO results VALUES(?,?)", arrayOf(metric.name, state))
            }
        }
    }

    fun load(): Map<Metric, Pair<Series?, String>> {
        val result = mutableMapOf<Metric, Pair<Series?, String>>()
        readableDatabase.rawQuery("SELECT metric,state FROM results", null).use { rows ->
            while (rows.moveToNext()) {
                val key = rows.getString(0)
                val points = mutableListOf<Point?>()
                var series: Series? = null
                readableDatabase.rawQuery("SELECT measured,amount,detail,firstDay,zone,imported FROM days WHERE metric=? ORDER BY slot", arrayOf(key)).use { c ->
                    while (c.moveToNext()) {
                        points.add(if (c.isNull(0)) null else Point(Instant.ofEpochMilli(c.getLong(0)), c.getDouble(1), c.getString(2)))
                        series = Series(points, LocalDate.parse(c.getString(3)), c.getString(4), Instant.ofEpochMilli(c.getLong(5)))
                    }
                }
                result[Metric.valueOf(key)] = series to rows.getString(1)
            }
        }
        return result
    }

    fun clear() {
        writableDatabase.transaction {
            delete("days", null, null)
            delete("results", null, null)
        }
    }
}
