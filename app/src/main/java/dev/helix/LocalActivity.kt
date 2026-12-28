package dev.helix

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import androidx.compose.runtime.*
import java.time.Instant
import java.util.concurrent.Executor

enum class ActivityKind(val label: String) { WALK("Walk"), RUN("Run"), RIDE("Ride"), STRENGTH("Strength"), OTHER("Other") }
enum class ActivityStorageIssue { LOAD, SAVE, CLEAR }
enum class ActivityEnd { RUNNING, COMPLETED, INTERRUPTED }
data class LocalActivity(val id: Long, val kind: ActivityKind, val started: Instant,
    val duration: Long = 0, val count: Long = 0, val total: Long = 0, val low: Int? = null, val high: Int? = null,
    val end: ActivityEnd = ActivityEnd.RUNNING,
    val clientKey: String = java.util.UUID.randomUUID().toString(), val shared: Boolean = false) {
    val average get() = if (count == 0L) null else total.toDouble()/count
    val durationLabel get() = (duration/1000).let { "%d:%02d:%02d".format(it/3600,it/60%60,it%60) }
}

interface ActivityStorage {
    fun restore(): List<LocalActivity>
    fun put(value: LocalActivity)
    fun clear()
    fun sharingEnabled(): Boolean = false
    fun sharingEnabled(enabled: Boolean) { throw UnsupportedOperationException() }
    fun markShared(key: String) { throw UnsupportedOperationException() }
}

// Separate from imported Zepp history. No route, device ID, packet, title or note is stored.
class ActivityDb(context: Context) : SQLiteOpenHelper(context,"local-activities.db",null,2), ActivityStorage {
    override fun onCreate(db: SQLiteDatabase) { db.execSQL("CREATE TABLE activities(id INTEGER PRIMARY KEY,kind TEXT,started INTEGER,duration INTEGER,n INTEGER,total INTEGER,low INTEGER,high INTEGER,result TEXT, client_key TEXT NOT NULL, shared INTEGER NOT NULL DEFAULT 0)"); db.execSQL("CREATE TABLE sharing(enabled INTEGER NOT NULL)");db.execSQL("CREATE UNIQUE INDEX activities_client_key ON activities(client_key)") }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if(oldVersion<2) {
            db.execSQL("ALTER TABLE activities ADD COLUMN client_key TEXT")
            db.execSQL("ALTER TABLE activities ADD COLUMN shared INTEGER NOT NULL DEFAULT 0")
            db.rawQuery("SELECT id FROM activities",null).use { c -> while(c.moveToNext())
                db.execSQL("UPDATE activities SET client_key=? WHERE id=?",arrayOf<Any>(java.util.UUID.randomUUID().toString(),c.getLong(0))) }
            db.execSQL("CREATE TABLE sharing(enabled INTEGER NOT NULL)")
            db.execSQL("CREATE UNIQUE INDEX activities_client_key ON activities(client_key)")
        }
    }
    override fun sharingEnabled() = readableDatabase.rawQuery("SELECT enabled FROM sharing",null).use {it.moveToFirst() && it.getInt(0)==1}
    override fun sharingEnabled(enabled: Boolean) = writableDatabase.transaction {
        delete("sharing",null,null);execSQL("INSERT INTO sharing VALUES(?)",arrayOf(if(enabled)1 else 0))
    }
    override fun markShared(key: String) {
        val changed=writableDatabase.compileStatement("UPDATE activities SET shared=1 WHERE client_key=?").use {s->s.bindString(1,key);s.executeUpdateDelete()}
        check(changed==1)
    }
    override fun restore(): List<LocalActivity> = writableDatabase.transaction {
        execSQL("UPDATE activities SET result='INTERRUPTED' WHERE result='RUNNING'")
        rawQuery("SELECT id,kind,started,duration,n,total,low,high,result,client_key,shared FROM activities ORDER BY id DESC LIMIT 30",null).use { c ->
            buildList { while(c.moveToNext()) add(LocalActivity(c.getLong(0),ActivityKind.valueOf(c.getString(1)),
                Instant.ofEpochMilli(c.getLong(2)),c.getLong(3),c.getLong(4),c.getLong(5),
                if(c.isNull(6))null else c.getInt(6),if(c.isNull(7))null else c.getInt(7),ActivityEnd.valueOf(c.getString(8)),c.getString(9),c.getInt(10)==1)) }
        }
    }
    override fun put(value: LocalActivity) = writableDatabase.transaction {
        execSQL("INSERT OR REPLACE INTO activities VALUES(?,?,?,?,?,?,?,?,?,?,MAX(?,COALESCE((SELECT shared FROM activities WHERE client_key=?),0)))",arrayOf<Any?>(value.id,value.kind.name,
            value.started.toEpochMilli(),value.duration,value.count,value.total,value.low,value.high,value.end.name,value.clientKey,if(value.shared)1 else 0,value.clientKey))
        execSQL("DELETE FROM activities WHERE id NOT IN (SELECT id FROM activities ORDER BY id DESC LIMIT 30)")
    }
    override fun clear() { writableDatabase.delete("activities",null,null) }
}

// Main-thread state, FIFO I/O. The existing BLE service owns its ticks and samples.
class LocalActivities(private val store: ActivityStorage, private val io: Executor, private val ui: Executor,
    private val elapsed: () -> Long = android.os.SystemClock::elapsedRealtime,
    private val wall: () -> Instant = Instant::now) {
    var active by mutableStateOf<LocalActivity?>(null)
        private set
    var records by mutableStateOf(emptyList<LocalActivity>())
        private set
    var ready by mutableStateOf(false)
        private set
    var saving by mutableIntStateOf(0)
        private set
    var sharingEnabled by mutableStateOf(false)
        private set
    var sharingBusy by mutableStateOf(false)
        internal set
    var problem by mutableStateOf<ActivityStorageIssue?>(null)
        private set
    val error get() = problem != null
    private var pending: LocalActivity? = null
    private var anchor = 0L
    private var nextCheckpoint = 0L
    private var lastSample = Long.MIN_VALUE
    init { restore() }
    private fun restore() {
        saving++
        io.execute {
            val result=runCatching { store.restore() to store.sharingEnabled() }
            ui.execute {
                saving--
                result.onSuccess { records=it.first;sharingEnabled=it.second;ready=true }
                problem=if(result.isFailure)ActivityStorageIssue.LOAD else null
            }
        }
    }
    fun start(kind: ActivityKind, live: Boolean): Boolean {
        if(!live || !ready || active!=null || saving!=0 || error)return false
        anchor=elapsed();nextCheckpoint=anchor+15_000;lastSample=Long.MIN_VALUE
        val value=LocalActivity((records.maxOfOrNull { it.id } ?: 0)+1,kind,wall())
        active=value
        persist(value)
        return true
    }
    fun observe(at: Long, bpm: Int) {
        val value=active ?: return
        if(at<anchor || at<=lastSample || bpm !in 1..65535)return
        lastSample=at
        active=value.copy(count=value.count+1,total=value.total+bpm,
            low=minOf(value.low ?: bpm,bpm),high=maxOf(value.high ?: bpm,bpm))
    }
    fun tick() {
        val value=active ?: return
        val now=elapsed()
        val updated=value.copy(duration=(now-anchor).coerceAtLeast(0))
        active=updated
        if(now>=nextCheckpoint) { nextCheckpoint=now+15_000;if(saving==0)persist(updated) }
    }
    fun finish(interrupted: Boolean = false) {
        val value=active ?: return
        val completed=value.copy(duration=(elapsed()-anchor).coerceAtLeast(0),
            end=if(interrupted)ActivityEnd.INTERRUPTED else ActivityEnd.COMPLETED)
        active=null
        records=(listOf(completed)+records.filter { it.id!=completed.id }).take(30)
        persist(completed)
    }
    private fun persist(value: LocalActivity) {
        pending=value;saving++
        io.execute {
            val result=runCatching { store.put(value) }
            ui.execute {
                saving--
                if(result.isFailure)problem=ActivityStorageIssue.SAVE
                else if(pending==value) { pending=null;problem=null }
            }
        }
    }
    fun retry() {
        if(saving!=0)return
        if(!ready)restore() else if(problem==ActivityStorageIssue.CLEAR)clear() else pending?.let(::persist)
    }
    suspend fun consent(enabled: Boolean): Boolean = storageChange({store.sharingEnabled(enabled)}) {sharingEnabled=enabled}
    suspend fun acknowledge(key: String): Boolean = storageChange({store.markShared(key)}) {
        records=records.map {if(it.clientKey==key)it.copy(shared=true)else it}
    }
    private suspend fun storageChange(write: ()->Unit, applied: ()->Unit): Boolean = kotlin.coroutines.suspendCoroutine { continuation ->
        saving++
        io.execute {
            val result=runCatching(write)
            ui.execute {saving--;if(result.isSuccess)applied();continuation.resumeWith(Result.success(result.isSuccess))}
        }
    }
    fun clear() {
        if(active!=null || saving!=0 || !ready || sharingBusy)return
        saving++
        io.execute {
            val result=runCatching { store.clear() }
            ui.execute {
                saving--
                result.onSuccess { records=emptyList();pending=null;problem=null }
                if(result.isFailure)problem=ActivityStorageIssue.CLEAR
            }
        }
    }
}
