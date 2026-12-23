package dev.helix

import android.app.Application
import android.os.Bundle
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.io.File

class HistoryPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            setPadding(48, 96, 48, 48)
            setText(R.string.history_privacy)
        })
    }
}

class HistoryCheck(app: Application) : AndroidViewModel(app) {
    var dashboard by mutableStateOf<Map<Tile, Pair<Series?, String>>>(emptyMap())
        private set
    private val checks = CalculationChecks()
    private fun database() = DashboardDb(getApplication<Application>())
    fun clear() {
        if (busy) return
        busy = true
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { database().use { it.clear() } }.isSuccess }
            if (ok) { dashboard = emptyMap(); checks.clear(); lastChecks = ""; activityResults = emptyList() }
            message = if (ok) "Dashboard cleared. Health Connect and technical reports unchanged." else "Could not clear dashboard."
            busy = false
        }
    }

    private val store = ReportStore(File(app.filesDir, "reports"), history = true)
    private var client: HistoryClient? = null
    private var task: Job? = null
    var file by mutableStateOf<File?>(null)
        private set
    var activityResults by mutableStateOf(emptyList<String>())
        private set
    var lastChecks by mutableStateOf("")
        private set
    var message by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            busy = true
            dashboard = withContext(Dispatchers.IO) { runCatching { database().use { it.load() } }.getOrDefault(emptyMap()) }
            busy = false
            val previous = withContext(Dispatchers.IO) { runCatching { store.latest() }.getOrNull() }
            if (file == null) file = previous
        }
    }

    fun start(request: (Set<String>) -> Unit) {
        if (busy) return
        busy = true
        message = "Checking Health Connect…"
        val source = HistoryClient()
        client = source
        task = viewModelScope.launch {
            try {
                val needed = withContext(Dispatchers.IO) { source.prepare(getApplication()) }
                if (needed.isEmpty()) finish(source)
                else {
                    message = "Waiting for Android permissions…"
                    request(needed)
                }
            } catch (_: CancellationException) {
                finish(source, Outcome.CANCELLED)
            } catch (_: Exception) {
                finish(source, Outcome.API_ERROR)
            }
        }
    }

    fun approved() {
        val source = client ?: return
        message = "Reading seven days…"
        task = viewModelScope.launch {
            val failure = try {
                withTimeout(120_000) {
                    withContext(Dispatchers.IO) {
                        source.read { label -> viewModelScope.launch { if (client === source) message = label } }
                    }
                }
                null
            } catch (_: TimeoutCancellationException) { Outcome.TIMEOUT }
            catch (_: CancellationException) { Outcome.CANCELLED }
            catch (_: SecurityException) { Outcome.ACCESS_ERROR }
            catch (_: Exception) { Outcome.API_ERROR }
            finish(source, failure)
        }
    }

    fun cancel() { task?.cancel() }

    private suspend fun finish(source: HistoryClient, failure: Outcome? = null) {
        client = null
        val audit = source.audit
        failure?.let { audit.unfinished(it) }

        withContext(NonCancellable) {
            val states = audit.rows.filterKeys { it != Metric.STAGES }.mapValues { (_, row) ->
                if (row.access == Access.DENIED) "DENIED" else row.outcome.name
            }
            var diagnostics = "Checks: NOT_ASSESSED"
            val updated = withContext(Dispatchers.IO) {
                runCatching {
                    database().use { db ->
                        val projection = project(source, states)
                        db.replace(projection.values, projection.status)
                        db.load().also { diagnostics = checks.verify(source.sleepInputs, projection, it) }
                    }
                }.getOrNull()
            }
            if (updated != null) dashboard = updated
            else audit.rows.forEach { (_, row) ->
                if (row.outcome == Outcome.COMPLETE) row.outcome = Outcome.STORAGE_ERROR
            }
            activityResults = audit.rows.mapNotNull { (metric, row) ->
                metric.auditLabel?.let { "$it · ${row.activityStatus()}" }
            }
            lastChecks = (listOf(diagnostics.trim()) + source.activity.values.map { it.summary() } +
                source.sources.map { (metric, counts) -> "All writers $metric ${counts.summary()}" }).joinToString("\n")
            val report = audit.render() + lastChecks + "\n"
            val saved = withContext(Dispatchers.IO) { runCatching { store.save(report) }.getOrNull() }
            if (saved != null) file = saved
            val completed = audit.rows.values.count { it.outcome == Outcome.COMPLETE }
            message = when {
                updated == null -> "Dashboard storage error. Showing previous data."
                saved == null -> "Save failed. Any report shown is from an earlier check."
                audit.provider != Provider.AVAILABLE -> "Health Connect: ${audit.provider}. Report saved."
                failure != null -> "${failure.name}. Partial report saved."
                completed == audit.rows.size -> "Refresh complete · report saved."
                else -> "Partial refresh · $completed of ${audit.rows.size} checks complete. See report."
            }
            busy = false
        }
    }
}
