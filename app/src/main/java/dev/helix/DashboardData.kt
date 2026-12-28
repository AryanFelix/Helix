package dev.helix

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.*
import androidx.core.database.sqlite.transaction

const val ZEPP = "com.huami.watch.hmwatchmanager"

class Week(val end: Instant, val zone: ZoneId, val size: Int = 7) {
    init { require(size in 1..30) }
    val first = end.atZone(zone).toLocalDate().minusDays((size - 1).toLong())
    fun midnight(day: Int) = first.plusDays(day.toLong()).atStartOfDay(zone).toInstant()
    val start = midnight(0)
    fun day(at: Instant) = (at.atZone(zone).toLocalDate().toEpochDay() - first.toEpochDay()).toInt()
    fun contains(at: Instant) = at >= start && at < end
}

data class Point(val at: Instant, val value: Double, val detail: String = "", val missing: Boolean = false)
data class Stage(val from: Instant, val until: Instant, val code: Int)
data class Series(val days: List<Point?>, val first: LocalDate, val zone: String, val imported: Instant,
                  val workouts: List<Workout> = emptyList())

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
        val days = MutableList<Point?>(week.size) { null }
        for ((_, points) in records.values) for (point in points) {
            if (!week.contains(point.at)) continue
            val index = week.day(point.at)
            if (days[index] == null || point.at > days[index]!!.at) days[index] = point
        }
        return Series(days, week.first, week.zone.id, Instant.now())
    }
}

// Cache only the dashboard projection. Every completed type replaces its entire bounded window,
// including empty slots. Unfinished types retain their previous snapshot.
class DashboardDb(context: Context) : SQLiteOpenHelper(context, "dashboard.db", null, 6) {
    private fun createSelection(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS energy_choice(origin TEXT NOT NULL)")
    }

    fun energyOrigin() = readableDatabase.rawQuery("SELECT origin FROM energy_choice", null).use {
        if (it.moveToFirst()) it.getString(0) else ZEPP
    }

    // One active partition. Evict the old energy snapshot and status atomically on change.
    fun selectEnergy(origin: String) {
        require(origin.isNotBlank())
        writableDatabase.transaction {
            if (energyOrigin() != origin) {
                delete("days", "metric='ACTIVE_CALORIES'", null)
                delete("results", "metric='ACTIVE_CALORIES'", null)
                delete("sync_state", null, null)
                delete("energy_choice", null, null)
                if (origin != ZEPP) execSQL("INSERT INTO energy_choice VALUES(?)", arrayOf(origin))
            }
        }
    }

    private fun createWorkouts(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE workouts(slot INTEGER PRIMARY KEY, started INTEGER, ended INTEGER, sport INTEGER, method INTEGER NOT NULL DEFAULT 0)")
    }

    override fun onCreate(db: SQLiteDatabase) {
        createSync(db)
        createSelection(db)
        createWorkouts(db)
        db.execSQL("CREATE TABLE days(metric TEXT, slot INTEGER, measured INTEGER, amount REAL, detail TEXT, firstDay TEXT, zone TEXT, imported INTEGER, PRIMARY KEY(metric,slot))")
        db.execSQL("CREATE TABLE results(metric TEXT PRIMARY KEY, state TEXT)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion in 3..5) db.execSQL("ALTER TABLE workouts ADD COLUMN method INTEGER NOT NULL DEFAULT 0")
        if (oldVersion < 5) createSync(db)
        if (oldVersion < 4) createSelection(db)
        if (oldVersion < 3) createWorkouts(db)
        if (oldVersion == 1) {
            db.execSQL("UPDATE days SET metric='LEGACY_SLEEP' WHERE metric='SLEEP'")
            db.execSQL("UPDATE results SET metric='LEGACY_SLEEP', state='LEGACY' WHERE metric='SLEEP'")
        }
    }

    fun syncState(): SyncState? = readableDatabase.rawQuery("SELECT scope,tokens,day,zone FROM sync_state", null).use {
        if (!it.moveToFirst()) null else runCatching {
            SyncState(it.getString(0), org.json.JSONArray(it.getString(1)).let { a -> List(a.length()) { i -> a.getString(i) } },
                LocalDate.parse(it.getString(2)), it.getString(3))
        }.getOrNull()
    }
    private fun createSync(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS sync_state(scope TEXT,tokens TEXT,day TEXT,zone TEXT)")
    }
    private fun storeSync(db: SQLiteDatabase, state: SyncState?) {
        db.delete("sync_state", null, null)
        if (state != null) db.execSQL("INSERT INTO sync_state VALUES(?,?,?,?)", arrayOf(state.scope,
            org.json.JSONArray(state.tokens).toString(), state.day.toString(), state.zone))
    }
    fun advanceSync(state: SyncState) = writableDatabase.transaction { storeSync(this, state) }
    fun replace(series: Map<Tile, Series>, states: Map<Tile, String>, writer: String = ZEPP, sync: SyncState? = null) {
        val db = writableDatabase
        db.transaction {
            if (Tile.ACTIVE_CALORIES in states || Tile.ACTIVE_CALORIES in series) require(energyOrigin() == writer)
            if (Tile.MAIN_SPAN_V2 in series) {
                delete("days", "metric='LEGACY_SLEEP'", null)
                delete("results", "metric='LEGACY_SLEEP'", null)
            }
            for ((metric, snapshot) in series) {
                require(snapshot.days.size in 1..30)
                delete("days", "metric=?", arrayOf(metric.name))
                if (metric == Tile.EXERCISE) {
                    require(states[metric] == "COMPLETE")
                    delete("workouts", null, null)
                    snapshot.workouts.forEachIndexed { index, workout ->
                        execSQL("INSERT INTO workouts VALUES(?,?,?,?,?)", arrayOf<Any>(index,
                            workout.start.toEpochMilli(), workout.end.toEpochMilli(), workout.type, workout.method))
                    }
                }
                snapshot.days.forEachIndexed { slot, p ->
                    db.execSQL("INSERT OR REPLACE INTO days VALUES(?,?,?,?,?,?,?,?)",
                        arrayOf<Any?>(metric.name, slot, p?.at?.toEpochMilli(), p?.takeUnless { it.missing }?.value, p?.detail,
                            snapshot.first.toString(), snapshot.zone, snapshot.imported.toEpochMilli()))
                }
            }
            storeSync(db, sync)
            states.forEach { (metric, state) ->
                db.execSQL("INSERT OR REPLACE INTO results VALUES(?,?)", arrayOf(metric.name, state))
            }
        }
    }

    fun load(): Map<Tile, Pair<Series?, String>> {
        val result = mutableMapOf<Tile, Pair<Series?, String>>()
        readableDatabase.rawQuery("SELECT metric,state FROM results", null).use { rows ->
            while (rows.moveToNext()) {
                val key = rows.getString(0)
                val points = mutableListOf<Point?>()
                var series: Series? = null
                readableDatabase.rawQuery("SELECT measured,amount,detail,firstDay,zone,imported FROM days WHERE metric=? ORDER BY slot", arrayOf(key)).use { c ->
                    while (c.moveToNext()) {
                        points.add(if (c.isNull(0)) null else Point(Instant.ofEpochMilli(c.getLong(0)), c.getDouble(1), c.getString(2), c.isNull(1)))
                        series = Series(points, LocalDate.parse(c.getString(3)), c.getString(4), Instant.ofEpochMilli(c.getLong(5)))
                    }
                }
                if (key == Tile.EXERCISE.name) {
                    val sessions = mutableListOf<Workout>()
                    readableDatabase.rawQuery("SELECT started,ended,sport,method FROM workouts ORDER BY slot", null).use { c ->
                        while (c.moveToNext()) sessions.add(Workout(Instant.ofEpochMilli(c.getLong(0)),
                            Instant.ofEpochMilli(c.getLong(1)), c.getInt(2), c.getInt(3)))
                    }
                    series = series?.copy(workouts = sessions)
                }
                result[Tile.valueOf(key)] = series to rows.getString(1)
            }
        }
        return result
    }

    fun clear() {
        writableDatabase.transaction {
            delete("sync_state", null, null)
            delete("workouts", null, null)
            delete("energy_choice", null, null)
            delete("days", null, null)
            delete("results", null, null)
        }
    }
}
