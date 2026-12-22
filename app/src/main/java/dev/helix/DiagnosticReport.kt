package dev.helix

import java.io.File
import java.io.IOException

enum class EndReason {
    USER_STOPPED, APP_HIDDEN, PERMISSION_DENIED, PERMISSION_REVOKED,
    BLUETOOTH_UNAVAILABLE, BLUETOOTH_OFF, SCAN_FAILED, SCAN_TIMEOUT,
    CONNECTION_UNAVAILABLE, NOTIFICATIONS_UNAVAILABLE, SUBSCRIPTION_FAILED,
    RETRY_LIMIT
}

enum class DiagnosticEvent {
    SCAN_STARTED, SCAN_FINISHED, SCAN_FAILED, DEVICE_SELECTED,
    CONNECTION_ATTEMPT, LINK_CONNECTED, LINK_LOST, SETUP_TIMEOUT,
    SERVICES_DISCOVERED, SUBSCRIPTION_RESULT, BATTERY_RESULT
}

// An allowlist, deliberately accepting neither Measurement nor device/log strings.
// Only counters, protocol outcome codes, booleans and relative elapsed times survive.
class DiagnosticReport(private val began: Long) {
    private val events = mutableListOf<String>()
    private var omittedEvents = 0
    private var foundDevice = false
    private var selected = false
    private var attempts = 0
    private var links = 0
    private var subscriptions = 0
    private var packets = 0L
    private var malformed = 0L
    private var rrSeen = false
    private var batteryRead = false
    private var lostLinks = 0
    private var silenceAnchor: Long? = null
    private var inGap = false
    private var gapCount = 0
    private var maxSilence = 0L

    fun event(event: DiagnosticEvent, now: Long, code: Int? = null) {
        when (event) {
            DiagnosticEvent.DEVICE_SELECTED -> selected = true
            DiagnosticEvent.CONNECTION_ATTEMPT -> attempts++
            DiagnosticEvent.LINK_CONNECTED -> links++
            DiagnosticEvent.LINK_LOST -> lostLinks++
            else -> Unit
        }
        if (events.size < 80) {
            events.add("+${(now - began).coerceAtLeast(0) / 1000}s ${event.name}" +
                (code?.let { " code=$it" } ?: ""))
        } else omittedEvents++
    }

    fun deviceFound() { foundDevice = true }

    fun subscribed(now: Long) {
        subscriptions++
        silenceAnchor = now
        inGap = false
    }

    fun observe(now: Long) {
        val anchor = silenceAnchor ?: return
        val silence = (now - anchor).coerceAtLeast(0)
        maxSilence = maxOf(maxSilence, silence)
        if (silence >= 10_000 && !inGap) {
            gapCount++
            inGap = true
        }
    }

    fun measurement(now: Long, rrPresent: Boolean) {
        observe(now)
        packets++
        rrSeen = rrSeen || rrPresent
        silenceAnchor = now
        inGap = false
    }

    fun malformedPacket() { malformed++ }
    fun batteryReceived() { batteryRead = true }

    fun disconnected(now: Long) {
        observe(now)
        silenceAnchor = null
        inGap = false
    }

    fun render(now: Long, reason: EndReason, androidApi: Int): String {
        observe(now)
        return buildString {
            appendLine("Helix diagnostic report · schema 1 · app 0.2")
            appendLine("Android API: $androidApi")
            appendLine("End reason: ${reason.name}")
            appendLine("Attempt duration seconds: ${(now - began).coerceAtLeast(0) / 1000}")
            appendLine("Any device discovered: $foundDevice")
            appendLine("Device selected: $selected")
            appendLine("Connection attempts: $attempts")
            appendLine("Successful links: $links")
            appendLine("Successful subscriptions: $subscriptions")
            appendLine("Valid measurements received: $packets")
            appendLine("Malformed notifications: $malformed")
            appendLine("Fresh data observed: ${packets > 0}")
            appendLine("RR availability: ${if (rrSeen) "present" else if (packets > 0) "absent in received measurements" else "not assessed; no valid measurements"}")
            appendLine("Battery read succeeded: $batteryRead")
            appendLine("Link losses reported: $lostLinks")
            appendLine("Retry attempts: ${(attempts - 1).coerceAtLeast(0)}")
            appendLine("Subscriptions after first: ${(subscriptions - 1).coerceAtLeast(0)}")
            appendLine("Silence periods of at least 10 seconds while subscribed: $gapCount")
            appendLine("Longest observed silence while subscribed milliseconds: $maxSilence")
            appendLine("Local cleanup requested: yes; peripheral release not independently verified")
            appendLine("Zepp coexistence: not assessed automatically")
            appendLine("Selected device identity: not independently verified")
            appendLine("No heart-rate/RR values, battery percentage, names, identifiers, wall-clock times, raw packets or free-text logs are included.")
            appendLine()
            appendLine("Relative technical events:")
            events.forEach { appendLine(it) }
            appendLine("Additional events omitted: $omittedEvents")
        }
    }
}

// Retain only the ten latest sanitized reports in private, backup-excluded storage.
class ReportStore(private val directory: File) {
    fun latest(): File? = reports().maxByOrNull { sequence(it) }

    fun save(text: String): File {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Report directory unavailable")
        val pending = File.createTempFile("pending-", ".tmp", directory)
        try {
            pending.writeText(text, Charsets.UTF_8)
            val next = (reports().maxOfOrNull { sequence(it) } ?: 0) + 1
            val target = File(directory, "helix-diagnostic-${next.toString().padStart(6, '0')}.txt")
            if (!pending.renameTo(target)) throw IOException("Report could not be finalized")
            reports().filter { it != target }.sortedByDescending { sequence(it) }
                .drop(9).forEach { it.delete() }
            return target
        } finally {
            pending.delete()
        }
    }

    private fun sequence(file: File): Long =
        file.name.removePrefix("helix-diagnostic-").removeSuffix(".txt").toLong()

    private fun reports(): List<File> = directory.listFiles()?.filter {
        it.isFile && it.name.matches(Regex("helix-diagnostic-[0-9]+\\.txt"))
    } ?: emptyList()
}
