package dev.helix

import java.io.File
import java.io.IOException

enum class EndReason {
    USER_STOPPED, NOTIFICATION_STOPPED, INTERRUPTED, SERVICE_UNAVAILABLE, PERMISSION_DENIED, PERMISSION_REVOKED,
    BLUETOOTH_UNAVAILABLE, BLUETOOTH_OFF, SCAN_FAILED, SCAN_TIMEOUT,
    CONNECTION_UNAVAILABLE, NOTIFICATIONS_UNAVAILABLE, SUBSCRIPTION_FAILED,
    RETRY_LIMIT
}

enum class DiagnosticEvent {
    ACTIVITY_HIDDEN, ACTIVITY_VISIBLE, SCAN_STARTED, SCAN_FINISHED, SCAN_FAILED, DEVICE_SELECTED,
    CONNECTION_ATTEMPT, LINK_CONNECTED, LINK_LOST, CONNECTION_FAILED, SETUP_TIMEOUT,
    DISCOVERY_FAILED, SERVICES_DISCOVERED, SUBSCRIPTION_RESULT, BATTERY_RESULT
}

enum class BatteryOutcome {
    UNTESTED, NOT_EXPOSED, NOT_READABLE, REQUEST_REJECTED, NO_RESULT, READ_FAILED, INVALID_VALUE, PRESENT
}

// Consume the attempt exactly once, before BLE cleanup or launching another activity.
class ReportAttempt {
    var current: DiagnosticReport? = null
        private set

    fun begin(now: Long) { current = DiagnosticReport(now) }

    fun finish(now: Long, reason: EndReason, api: Int): String? {
        val completed = current ?: return null
        current = null
        return completed.render(now, reason, api)
    }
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
    private var visible = true
    private var hiddenPackets = 0L
    private var hides = 0
    private var returns = 0

    fun visibility(shown: Boolean, now: Long) {
        if (visible == shown) return
        visible = shown
        if (shown) returns++ else hides++
        event(if (shown) DiagnosticEvent.ACTIVITY_VISIBLE else DiagnosticEvent.ACTIVITY_HIDDEN, now)
    }

    private var malformed = 0L
    private var rrSeen = false
    private var battery = BatteryOutcome.UNTESTED
    private var connected = false
    private var scanStarted = false
    private var fresh = false
    private var lostLinks = 0
    private var silenceAnchor: Long? = null
    private var inGap = false
    private var gapCount = 0
    private var maxSilence = 0L

    fun event(event: DiagnosticEvent, now: Long, code: Int? = null) {
        when (event) {
            DiagnosticEvent.DEVICE_SELECTED -> selected = true
            DiagnosticEvent.SCAN_STARTED -> scanStarted = true
            DiagnosticEvent.CONNECTION_ATTEMPT -> {
                connected = false
                attempts++
            }
            DiagnosticEvent.LINK_CONNECTED -> {
                connected = true
                links++
            }
            DiagnosticEvent.LINK_LOST -> lostLinks++
            else -> Unit
        }
        if (events.size < 80) {
            events.add("+${(now - began).coerceAtLeast(0) / 1000}s ${event.name}" +
                (code?.let { " code=$it" } ?: ""))
        } else omittedEvents++
    }

    fun linkEnded(now: Long, code: Int) {
        event(if (connected) DiagnosticEvent.LINK_LOST else DiagnosticEvent.CONNECTION_FAILED, now, code)
        connected = false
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

    fun measurement(now: Long, rrPresent: Boolean, processed: Long = now) {
        fresh = fresh || quality(true, processed - now) == Quality.FRESH
        observe(now)
        packets++
        if (!visible) hiddenPackets++
        rrSeen = rrSeen || rrPresent
        silenceAnchor = now
        inGap = false
    }

    fun malformedPacket() { malformed++ }
    fun batteryOutcome(outcome: BatteryOutcome) {
        if (battery != BatteryOutcome.PRESENT) battery = outcome
    }

    fun disconnected(now: Long) {
        observe(now)
        silenceAnchor = null
        inGap = false
    }

    fun render(now: Long, reason: EndReason, androidApi: Int): String {
        observe(now)
        return buildString {
            appendLine("Helix diagnostic report · schema 3 · app 2.7")
            appendLine("Android API: $androidApi")
            appendLine("End reason: ${reason.name}")
            appendLine("Interrupted/incomplete: ${reason == EndReason.INTERRUPTED}")
            appendLine("Activity hidden transitions: $hides")
            appendLine("Activity visible transitions: $returns")
            appendLine("Valid measurements while Activity hidden: $hiddenPackets")
            appendLine("Attempt duration seconds: ${(now - began).coerceAtLeast(0) / 1000}")
            appendLine("Any device discovered: ${if (scanStarted) foundDevice.toString() else "not assessed"}")
            appendLine("Device selected: $selected")
            appendLine("Connection attempts: $attempts")
            appendLine("Successful links: $links")
            appendLine("Successful subscriptions: $subscriptions")
            appendLine("Valid measurements received: $packets")
            appendLine("Malformed notifications: $malformed")
            appendLine("Fresh data observed: $fresh")
            appendLine("RR availability: ${if (rrSeen) "present" else if (packets > 0) "absent in received measurements" else "not assessed; no valid measurements"}")
            appendLine("Battery availability (any success, otherwise latest check): ${battery.name}")
            appendLine("Link losses reported: $lostLinks")
            appendLine("Retry attempts: ${(attempts - 1).coerceAtLeast(0)}")
            appendLine("Subscriptions after first: ${(subscriptions - 1).coerceAtLeast(0)}")
            appendLine("Silence periods of at least 10 seconds while subscribed: $gapCount")
            appendLine("Longest observed silence while subscribed milliseconds: $maxSilence")
            if (reason == EndReason.INTERRUPTED) appendLine("Partial checkpoint only. Cleanup unknown.")
            else appendLine("Local cleanup requested. Peripheral release not independently verified.")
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
class ReportStore(private val directory: File, private val history: Boolean = false, private val activity: Boolean = false) {
    private val prefix = if(activity) "helix-activity-" else if (history) "helix-history-" else "helix-diagnostic-"
    private companion object { val lock = Any() }
    fun latest(): File? = synchronized(lock) { reports().filter { it.name.startsWith(prefix) }.maxByOrNull { sequence(it) } }

    fun save(text: String): File = synchronized(lock) {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Report directory unavailable")
        val pending = File.createTempFile("pending-", ".tmp", directory)
        try {
            pending.outputStream().use {
                it.write(text.toByteArray())
                it.fd.sync()
            }
            val existing = reports().sortedByDescending { sequence(it) }
            val last = existing.firstOrNull()?.let(::sequence) ?: 0L
            if (last == Long.MAX_VALUE) throw IOException("Report sequence exhausted")
            val next = last + 1
            val target = File(directory, "$prefix${next.toString().padStart(6, '0')}.txt")
            // Fail closed if retention cannot be enforced. Always preserve the latest file.
            val protected = existing.filter { !it.name.startsWith(prefix) }.distinctBy {it.name.substringBeforeLast('-')}
            existing.filter { it !in protected }.drop(9-protected.size).forEach { java.nio.file.Files.delete(it.toPath()) }
            java.nio.file.Files.move(pending.toPath(), target.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            return target
        } finally {
            pending.delete()
        }
    }

    private fun sequence(file: File): Long =
        file.name.substringAfterLast('-').removeSuffix(".txt").toLong()

    private fun reports(): List<File> {
        if (!directory.exists()) return emptyList()
        val files = directory.listFiles() ?: throw IOException("Cannot list diagnostic reports")
        return files.filter {
            it.isFile && it.name.matches(Regex("helix-(diagnostic|history|activity)-[0-9]+\\.txt")) &&
                it.nameWithoutExtension.substringAfterLast('-').toLongOrNull() != null
        }
    }
}
