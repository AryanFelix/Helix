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
        setContentView(android.widget.ScrollView(this).apply {
            addView(TextView(this@HistoryPrivacyActivity).apply {
                setPadding(48, 96, 48, 48)
                setText(R.string.history_privacy)
            })
        })
    }
}

class HistoryCheck(app: Application) : AndroidViewModel(app) {
    var dashboard by mutableStateOf<Map<Tile, Pair<Series?, String>>>(emptyMap())
        private set
    var energy by mutableStateOf(EnergyChoice(ZEPP, "Zepp", null))
        private set
    var choices by mutableStateOf(listOf(energy))
        private set
    var discoveryComplete by mutableStateOf(false)
        private set

    fun selectEnergy(choice: EnergyChoice) {
        if (busy || choice !in choices || choice.origin == energy.origin) return
        busy = true
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { database().use { it.selectEnergy(choice.origin) } }.isSuccess
            }
            if (ok) {
                dashboard = dashboard - Tile.ACTIVE_CALORIES
                energy = choice
                activityResults = emptyList()
                lastChecks = ""
                message = "Energy source changed. Updating history…"
            } else message = "Dashboard storage error. Source unchanged."
            busy = false
            if (ok && visible) start(automatic = true) {}
        }
    }

    private val automatic = AutomaticHistory()
    private var visible = false
    private var ticker: Job? = null
    private var manual = false
    var checkedAt by mutableStateOf<java.time.Instant?>(null)
        private set
    private var restored = false
    private var checkOnReturn = false

    fun foreground(shown: Boolean) {
        val entering = shown && !visible
        visible = shown
        ticker?.cancel()
        if (!shown) cancel() else {
            if (entering) {
                automatic.returned()
                checkOnReturn = busy
            }
            refreshIfNeeded()
            ticker = viewModelScope.launch {
                while (visible) { delay(60_000); refreshIfNeeded() }
            }
        }
    }

    private fun refreshIfNeeded() {
        if (!visible || !restored || busy || !automatic.due(android.os.SystemClock.elapsedRealtime())) return
        start(automatic = true) {}
    }

    internal var createClient: (String) -> HistoryClient = { HistoryClient(it) }
    private val checks = CalculationChecks()
    private fun database() = DashboardDb(getApplication<Application>())
    fun clear() {
        if (busy) return
        busy = true
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { database().use { it.clear() } }.isSuccess }
            if (ok) {
                energy = EnergyChoice(ZEPP, "Zepp", null)
                choices = listOf(energy)
                discoveryComplete = false
                dashboard = emptyMap(); checks.clear(); lastChecks = ""; activityResults = emptyList() }
            message = if (ok) "Dashboard cleared. Health Connect and technical reports unchanged." else "Could not clear dashboard."
            busy = false
        }
    }

    private val store = ReportStore(File(app.filesDir, "reports"), history = true)
    private var reading = false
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
            withContext(Dispatchers.IO) {
                runCatching {
                    database().use { db ->
                        val selected = db.energyOrigin()
                        val options = energyChoices(selected, emptyMap(), getApplication<Application>()::writerLabel)
                        Triple(db.load(), options, options.first { it.origin == selected })
                    }
                }.getOrNull()
            }?.let { (data, options, selected) ->
                choices = options
                energy = selected
                dashboard = data
            }
            busy = false
            restored = true
            refreshIfNeeded()
            val previous = withContext(Dispatchers.IO) { runCatching { store.latest() }.getOrNull() }
            if (file == null) file = previous
        }
    }

    fun start(automatic: Boolean = false, request: (Set<String>) -> Unit) {
        if (busy) return
        busy = true
        manual = !automatic
        this.automatic.attempted(android.os.SystemClock.elapsedRealtime())
        message = "Checking Health Connect…"
        val source = createClient(energy.origin)
        client = source
        // Install the job before it can hand off to a read. A fast prepare must not
        // overwrite the active read job and make foreground cancellation ineffective.
        task = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val needed = withContext(Dispatchers.IO) { source.prepare(getApplication()) }
                if (needed.isEmpty()) finish(source)
                else if (automatic) {
                    val granted = withContext(Dispatchers.IO) { source.granted() }
                    if (needed.none { it in granted } && dashboard.values.none { it.second == "COMPLETE" }) {
                        client = null
                        this@HistoryCheck.automatic.permissionRecheckAllowed()
                        busy = false
                        message = "Allow history access to update automatically."
                    } else approved()
                } else {
                    message = "Waiting for Android permissions…"
                    request(needed)
                }
            } catch (_: CancellationException) {
                finish(source, Outcome.CANCELLED)
            } catch (_: Exception) {
                finish(source, Outcome.API_ERROR)
            }
        }
        task?.start()
    }

    fun approved() {
        if (reading) return
        val source = client ?: return
        reading = true
        message = "Checking for history changes…"
        task = viewModelScope.launch(start = CoroutineStart.LAZY) {
            var unchanged = false
            val failure = try {
                withTimeout(120_000) {
                    withContext(Dispatchers.IO) {
                        val previous = database().use { it.syncState() }
                        if (source.synchronize(previous, manual) == SyncDecision.UNCHANGED) {
                            source.nextSync?.let { next -> database().use { it.advanceSync(next) } }
                            unchanged = true
                            return@withContext
                        }
                        source.read { label -> viewModelScope.launch { if (client === source) message = label } }
                    }
                }
                null
            } catch (_: TimeoutCancellationException) { Outcome.TIMEOUT }
            catch (_: CancellationException) { Outcome.CANCELLED }
            catch (_: SecurityException) { Outcome.ACCESS_ERROR }
            catch (_: Exception) { Outcome.API_ERROR }
            if (unchanged && failure == null) {
                checkOnReturn = false
                checkedAt = java.time.Instant.now()
                message = "History is up to date."
                client = null
                reading = false
                busy = false
            } else if (client === source) finish(source, failure)
        }
        task?.start()
    }

    fun cancel() { task?.cancel() }

    private suspend fun finish(source: HistoryClient, failure: Outcome? = null) {
        client = null
        reading = false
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
                        val complete = audit.rows.values.all { it.outcome == Outcome.COMPLETE || it.outcome == Outcome.UNSUPPORTED || it.access == Access.DENIED }
                        db.replace(projection.values, projection.status, source.energyOrigin,
                            if (failure == null && complete) source.nextSync else null)
                        db.load().also { diagnostics = checks.verify(source.sleepInputs, projection, it) }
                    }
                }.getOrNull()
            }
            checkedAt = java.time.Instant.now()
            if (!source.changeTrackingAvailable || (failure != null && failure != Outcome.CANCELLED) || audit.provider != Provider.AVAILABLE || audit.rows.values.any { it.outcome in setOf(Outcome.RATE_LIMIT, Outcome.LIMIT, Outcome.REPEATED_TOKEN, Outcome.API_ERROR, Outcome.ACCESS_ERROR, Outcome.UNVERIFIED_TOTAL) }) automatic.rateLimited(android.os.SystemClock.elapsedRealtime())
            if (updated != null) dashboard = updated
            else audit.rows.forEach { (_, row) ->
                if (row.outcome == Outcome.COMPLETE) row.outcome = Outcome.STORAGE_ERROR
            }
            val discovery = source.sources[Metric.ACTIVE_CALORIES]
            discoveryComplete = discovery?.complete == true
            choices = withContext(Dispatchers.IO) {
                energyChoices(energy.origin, discovery?.writers.orEmpty(), getApplication<Application>()::writerLabel)
            }
            energy = choices.first { it.origin == energy.origin }
            activityResults = audit.rows.mapNotNull { (metric, row) ->
                metric.auditLabel?.let { "$it · ${row.activityStatus()}" }
            }
            lastChecks = (listOf(diagnostics.trim()) + source.activity.values.map { it.summary() } +
                source.sources.map { (metric, counts) -> "All writers $metric ${counts.summary()}" }).joinToString("\n")
            val category = if (source.energyOrigin == ZEPP) "ZEPP" else "OTHER"
            val report = audit.render() + "Energy selection=$category\n" + lastChecks + "\n"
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
            if (checkOnReturn) {
                checkOnReturn = false
                refreshIfNeeded()
            }
        }
    }
}
