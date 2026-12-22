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
    private val store = ReportStore(File(app.filesDir, "reports"), history = true)
    private var client: HistoryClient? = null
    private var task: Job? = null
    var file by mutableStateOf<File?>(null)
        private set
    var message by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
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
                withTimeout(30_000) { withContext(Dispatchers.IO) { source.read() } }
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
        val report = audit.render()
        withContext(NonCancellable) {
            val saved = withContext(Dispatchers.IO) { runCatching { store.save(report) }.getOrNull() }
            if (saved != null) file = saved
            val completed = audit.rows.values.count { it.outcome == Outcome.COMPLETE }
            message = when {
                saved == null -> "Save failed. Any report shown is from an earlier check."
                audit.provider != Provider.AVAILABLE -> "Health Connect: ${audit.provider}. Report saved."
                failure != null -> "${failure.name}. Partial report saved."
                else -> "History saved · $completed of ${audit.rows.size} checks complete."
            }
            busy = false
        }
    }
}
