package dev.helix


class AutomaticHistory {
    private var lastAttempt: Long? = null
    private var backoffUntil = 0L
    fun due(elapsed: Long): Boolean = elapsed >= backoffUntil &&
        lastAttempt?.let { elapsed < it || elapsed - it >= 60_000 } != false
    fun permissionRecheckAllowed() { lastAttempt = null }
    fun attempted(elapsed: Long) { lastAttempt = elapsed }
    fun rateLimited(elapsed: Long) { backoffUntil = elapsed + 15 * 60_000 }
    fun returned() { lastAttempt = null }
}
