package dev.helix

import androidx.compose.runtime.*
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.util.concurrent.Executor

// Single writer. The checkpoint records the preceding committed filename so a crash
// after the next report's rename cannot turn a completed Stop into a second report.
class ReportJournal(root: File) {
    private val reports = ReportStore(File(root, "reports"))
    private val checkpoint = File(root, "attempt.partial")
    private val staging = File(root, "attempt.pending")

    fun checkpoint(partial: String) {
        val previous = reports.latest()?.name.orEmpty()
        staging.outputStream().use {
            it.write("$previous\n$partial".toByteArray())
            it.fd.sync()
        }
        Files.move(staging.toPath(), checkpoint.toPath(), ATOMIC_MOVE)
    }

    fun commit(text: String): File {
        val saved = reports.save(text)
        checkpoint.delete() // A stale checkpoint is harmless, including after process death.
        return saved
    }

    fun restore(): File? {
        val last = reports.latest()
        if (!checkpoint.exists()) return last
        val data = checkpoint.readText()
        if (data.substringBefore('\n') != last?.name.orEmpty()) {
            checkpoint.delete()
            return last
        }
        return commit(data.substringAfter('\n'))
    }
}

// Process lifetime, independent of the Activity. Only sanitized strings cross to disk.
// All operations run on the same FIFO executor, including final save and recovery.
class ReportDelivery(
    private val journal: ReportJournal,
    private val io: Executor,
    private val ui: Executor
) {
    var latest by mutableStateOf<File?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf(false)
        private set
    var incomplete by mutableStateOf(false)
        private set
    var checkpointFailed by mutableStateOf(false)
        private set
    private var pending: String? = null

    init { retry() }

    fun checkpoint(text: String) {
        io.execute {
            val failed = storage { journal.checkpoint(text) }.isFailure
            ui.execute { checkpointFailed = failed }
        }
    }

    fun save(text: String, finished: () -> Unit) {
        check(!busy && !error)
        pending = text
        persist(finished)
    }

    fun retry() {
        if (!busy) persist {}
    }

    private fun persist(finished: () -> Unit) {
        busy = true
        val text = pending
        io.execute {
            val result = storage {
                val file = if (text == null) journal.restore() else journal.commit(text)
                val partial = if (text != null) text.contains("Interrupted/incomplete: true")
                    else file?.useLines { lines -> lines.any { it == "Interrupted/incomplete: true" } } == true
                file to partial
            }
            ui.execute {
                error = result.isFailure
                result.onSuccess { (file, partial) ->
                    latest = file
                    incomplete = partial
                    pending = null
                    checkpointFailed = false
                }
                busy = false
                finished()
            }
        }
    }

    private fun <T> storage(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: IOException) {
        Result.failure(e)
    } catch (e: SecurityException) {
        Result.failure(e)
    }
}
