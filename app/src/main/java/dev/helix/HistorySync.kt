package dev.helix

import java.time.LocalDate
import kotlinx.coroutines.ensureActive

// Private source scope and opaque provider tokens. Never render or log them.
class SyncState(val scope: String, val tokens: List<String>, val day: LocalDate, val zone: String)
enum class SyncDecision { FULL, UNCHANGED }

suspend fun inspectChanges(token: String, read: suspend (String) -> ChangePage): Pair<Boolean, String> {
    var current = token
    val seen = mutableSetOf(current)
    repeat(5) {
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        val page = read(current)
        if (page.expired || page.changed) return true to current
        if (!page.more) return false to page.next
        if (!seen.add(page.next)) return true to current
        current = page.next
    }
    return true to current
}
class ChangePage(val changed: Boolean, val expired: Boolean, val more: Boolean, val next: String)
