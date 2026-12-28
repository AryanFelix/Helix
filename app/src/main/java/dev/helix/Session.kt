package dev.helix

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.os.SystemClock.elapsedRealtime
import androidx.compose.runtime.*
import java.util.UUID

private fun uuid(short: String) = UUID.fromString("0000$short-0000-1000-8000-00805f9b34fb")
private val heart = uuid("2a37")
private val batteryLevel = uuid("2a19")
private val cccd = uuid("2902")

data class Sample(val reading: Measurement, val elapsed: Long, val wall: Long)
data class Candidate(val device: BluetoothDevice, val label: String, val suggested: Boolean = false)
fun isHelioName(name: String?): Boolean = name?.trim()?.lowercase(java.util.Locale.ROOT)
    ?.replace(Regex("\\s+"), " ") in setOf("amazfit helio strap", "amazefit helio strap")
fun uniqueHelio(choices: List<Candidate>) = choices.filter { it.suggested }.singleOrNull()

// Start is permission gated. Revocation during a session is handled by guarded/cleanup.
// Confine state and BLE operations to the main thread, rejecting obsolete callbacks.
@SuppressLint("MissingPermission")
class Session(
    private val context: Context,
    private val reports: ReportDelivery,
    private val finalized: (String) -> Unit
) {
    private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val main = Handler(Looper.getMainLooper())
    private val remembered = RememberedStrap(context)
    private var preferredAddress: String? = null
    var memoryFailed by mutableStateOf(false)
        private set
    private var scan: ScanCallback? = null
    private var gatt: BluetoothGatt? = null
    private var retries = 0
    private val attempt = ReportAttempt()
    private val diagnostic get() = attempt.current
    private val setupTimer = Any()
    private var nextCheckpoint = 0L
    var now by mutableLongStateOf(elapsedRealtime())
        private set
    val freshness get() = quality(streaming, sample?.let { now - it.elapsed })

    fun visibility(shown: Boolean) {
        diagnostic?.visibility(shown, elapsedRealtime())
        checkpoint()
    }

    private fun checkpoint() {
        val at = elapsedRealtime()
        val text = diagnostic?.render(at, EndReason.INTERRUPTED, Build.VERSION.SDK_INT) ?: return
        reports.checkpoint(text)
        nextCheckpoint = at + 15_000
    }

    val choices = mutableStateListOf<Candidate>()
    var status by mutableStateOf("Ready")
    var streaming by mutableStateOf(false)
    var sample by mutableStateOf<Sample?>(null)
    var battery by mutableStateOf<Int?>(null)
    var count by mutableLongStateOf(0)
    var started by mutableStateOf<Long?>(null)
    var active by mutableStateOf(false)

    private fun guarded(action: () -> Unit) {
        try {
            action()
        } catch (_: SecurityException) {
            stop("Allow Nearby devices in Settings, then start again.", EndReason.PERMISSION_REVOKED)
        } catch (_: IllegalStateException) {
            stop("Bluetooth unavailable. Check Bluetooth and restart.", EndReason.BLUETOOTH_UNAVAILABLE)
        }
    }

    fun start(visible: Boolean) {
        if (active) return
        attempt.begin(elapsedRealtime())
        diagnostic?.visibility(visible, elapsedRealtime())
        checkpoint()
        guarded {
            val scanner = adapter?.bluetoothLeScanner
                ?: return@guarded stop("Turn on Bluetooth on a BLE-capable phone.", EndReason.BLUETOOTH_UNAVAILABLE)
            active = true
            diagnostic?.event(DiagnosticEvent.SCAN_STARTED, elapsedRealtime())
            preferredAddress = remembered.address()
            status = if (preferredAddress != null) "Looking for your saved strap…" else "Scanning nearby devices for 15 seconds…"
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    if (scan !== this) return
                    diagnostic?.deviceFound()
                    val name = result.scanRecord?.deviceName?.take(40) ?: "Unnamed"
                    val entry = Candidate(result.device, name + " · " + result.rssi + " dBm", isHelioName(name))
                    val index = choices.indexOfFirst { it.device == entry.device }
                    if (index < 0) choices.add(entry) else choices[index] = entry
                    choices.sortByDescending { it.suggested }
                    if (preferredAddress != null && result.device.address == preferredAddress) select(entry)
                }

                override fun onScanFailed(errorCode: Int) {
                    if (scan === this) {
                        diagnostic?.event(DiagnosticEvent.SCAN_FAILED, elapsedRealtime(), errorCode)
                        stop("Scan failed ($errorCode). Wait before retrying.", EndReason.SCAN_FAILED)
                    }
                }
            }
            scan = callback
            scanner.startScan(callback)
            checkpoint()
            main.postDelayed({
                endScan()
                diagnostic?.event(DiagnosticEvent.SCAN_FINISHED, elapsedRealtime())
                val candidate = if (preferredAddress == null) uniqueHelio(choices) else null
                if (candidate != null) { select(candidate); return@postDelayed }
                if (choices.isEmpty()) stop(if (preferredAddress != null) "Saved strap not found. Check Heart Rate Push and try again." else "Scan timed out. Check Heart Rate Push.", EndReason.SCAN_TIMEOUT)
                else status = if (preferredAddress != null) "Saved strap not found. Choose your strap below or try again." else if (choices.count { it.suggested } > 1) "Multiple Helio straps found. Choose yours." else "Scan ended. Select your strap or stop."
            }, 15_000)
        }
    }

    private fun endScan() {
        val callback = scan ?: return
        scan = null
        runCatching { adapter?.bluetoothLeScanner?.stopScan(callback) }
    }

    fun select(choice: Candidate) {
        if (choice !in choices) return
        main.removeCallbacksAndMessages(null)
        endScan()
        choices.clear()
        retries = 0
        started = elapsedRealtime()
        diagnostic?.event(DiagnosticEvent.DEVICE_SELECTED, elapsedRealtime())
        connect(choice.device)
    }

    private fun release() {
        diagnostic?.disconnected(elapsedRealtime())
        main.removeCallbacksAndMessages(null)
        val old = gatt
        gatt = null
        streaming = false
        sample = null
        battery = null
        runCatching { old?.disconnect() }
        runCatching { old?.close() }
    }

    fun stop(message: String = "Stopped", reason: EndReason = EndReason.USER_STOPPED) {
        if (reason == EndReason.USER_STOPPED || reason == EndReason.NOTIFICATION_STOPPED)
            (context.applicationContext as? HelixApp)?.autoSuppressed = true
        val snapshot = attempt.finish(elapsedRealtime(), reason, Build.VERSION.SDK_INT) ?: return
        (context.applicationContext as? HelixApp)?.activities?.finish(
            interrupted = reason !in setOf(EndReason.USER_STOPPED, EndReason.NOTIFICATION_STOPPED))
        endScan()
        release()
        active = false
        choices.clear()
        started = null
        count = 0
        status = message
        reports.save(snapshot) { finalized(message) }
    }

    fun tick() = guarded {
        now = elapsedRealtime()
        diagnostic?.observe(now)
        if (now >= nextCheckpoint) checkpoint()
        if (active && adapter?.isEnabled != true) stop("Bluetooth off. Turn it on and restart.", EndReason.BLUETOOTH_OFF)
    }

    private fun connect(device: BluetoothDevice): Unit = guarded {
        status = "Connecting…"
        diagnostic?.event(DiagnosticEvent.CONNECTION_ATTEMPT, elapsedRealtime())
        checkpoint()
        gatt = device.connectGatt(context, false, callbacks, BluetoothDevice.TRANSPORT_LE)
        if (gatt == null) stop("Connection unavailable.", EndReason.CONNECTION_UNAVAILABLE)
        else main.postDelayed({
            diagnostic?.event(DiagnosticEvent.SETUP_TIMEOUT, elapsedRealtime())
            lost(device)
        }, setupTimer, 20_000)
    }

    private fun lost(device: BluetoothDevice) {
        release()
        if (retries >= 2) return stop("Disconnected. Retry limit reached.", EndReason.RETRY_LIMIT)
        checkpoint()
        retries++
        status = "Disconnected · retry $retries of 2"
        main.postDelayed({ connect(device) }, retries * 3000L)
    }

    private fun dispatch(link: BluetoothGatt, block: () -> Unit) {
        main.post { if (link === gatt) guarded(block) }
    }

    private val callbacks = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, code: Int, state: Int) = dispatch(g) {
            if (code != BluetoothGatt.GATT_SUCCESS || state == BluetoothProfile.STATE_DISCONNECTED) {
                diagnostic?.linkEnded(elapsedRealtime(), code)
                lost(g.device)
            } else if (state == BluetoothProfile.STATE_CONNECTED) {
                diagnostic?.event(DiagnosticEvent.LINK_CONNECTED, elapsedRealtime())
                status = "Discovering services…"
                if (!g.discoverServices()) {
                    diagnostic?.event(DiagnosticEvent.DISCOVERY_FAILED, elapsedRealtime())
                    lost(g.device)
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, code: Int) = dispatch(g) {
            if (code != BluetoothGatt.GATT_SUCCESS) {
                diagnostic?.event(DiagnosticEvent.DISCOVERY_FAILED, elapsedRealtime(), code)
                return@dispatch lost(g.device)
            }
            diagnostic?.event(DiagnosticEvent.SERVICES_DISCOVERED, elapsedRealtime(), code)
            val hr = g.getService(uuid("180d"))?.getCharacteristic(heart)
            val config = hr?.getDescriptor(cccd)
            if (hr == null || config == null ||
                hr.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY == 0) {
                return@dispatch stop("Heart Rate notifications unavailable. Check Push and device.", EndReason.NOTIFICATIONS_UNAVAILABLE)
            }
            status = "Enabling heart rate…"
            if (!g.setCharacteristicNotification(hr, true) ||
                g.writeDescriptor(config, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) !=
                BluetoothStatusCodes.SUCCESS) stop("Cannot enable heart rate notifications.", EndReason.SUBSCRIPTION_FAILED)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, code: Int) = dispatch(g) {
            diagnostic?.event(DiagnosticEvent.SUBSCRIPTION_RESULT, elapsedRealtime(), code)
            if (code != BluetoothGatt.GATT_SUCCESS) return@dispatch stop("Subscription failed.", EndReason.SUBSCRIPTION_FAILED)
            main.removeCallbacksAndMessages(setupTimer)
            memoryFailed = !remembered.save(g.device.address)
            if (!memoryFailed) (context.applicationContext as? HelixApp)?.strapRemembered = true
            streaming = true
            diagnostic?.subscribed(elapsedRealtime())
            checkpoint()
            status = "Connected · subscribed"
            // Serialize GATT requests. Battery is optional and read once per subscription.
            val level = g.getService(uuid("180f"))?.getCharacteristic(batteryLevel)
            val outcome = when {
                level == null -> BatteryOutcome.NOT_EXPOSED
                level.properties and BluetoothGattCharacteristic.PROPERTY_READ == 0 -> BatteryOutcome.NOT_READABLE
                !g.readCharacteristic(level) -> BatteryOutcome.REQUEST_REJECTED
                else -> BatteryOutcome.NO_RESULT
            }
            diagnostic?.batteryOutcome(outcome)
        }

        override fun onCharacteristicRead(
            g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, code: Int
        ) = dispatch(g) {
            if (c.uuid == batteryLevel) {
                diagnostic?.event(DiagnosticEvent.BATTERY_RESULT, elapsedRealtime(), code)
                if (code == BluetoothGatt.GATT_SUCCESS) {
                    battery = value.singleOrNull()?.toInt()?.takeIf { it in 0..100 }
                    diagnostic?.batteryOutcome(
                        if (battery != null) BatteryOutcome.PRESENT else BatteryOutcome.INVALID_VALUE
                    )
                } else diagnostic?.batteryOutcome(BatteryOutcome.READ_FAILED)
            }
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray
        ) {
            val received = elapsedRealtime()
            val wall = System.currentTimeMillis()
            dispatch(g) {
                if (streaming && c.uuid == heart) {
                    val reading = parse(value)
                    if (reading == null) diagnostic?.malformedPacket()
                    else {
                        diagnostic?.measurement(received, reading.rrMillis.isNotEmpty(), elapsedRealtime())
                        (context.applicationContext as? HelixApp)?.activities?.observe(received, reading.bpm)
                        sample = Sample(reading, received, wall)
                        count++
                        if (count == 1L) checkpoint()
                    }
                }
            }
        }
    }
}
