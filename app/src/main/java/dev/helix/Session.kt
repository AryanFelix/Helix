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
import java.io.File
import java.io.IOException
import java.util.UUID

private fun uuid(short: String) = UUID.fromString("0000$short-0000-1000-8000-00805f9b34fb")
private val heart = uuid("2a37")
private val batteryLevel = uuid("2a19")
private val cccd = uuid("2902")

data class Sample(val reading: Measurement, val elapsed: Long, val wall: Long)
data class Candidate(val device: BluetoothDevice, val label: String)

// Start is permission gated. Revocation during a session is handled by guarded/cleanup.
// Confine state and BLE operations to the main thread, rejecting obsolete callbacks.
@SuppressLint("MissingPermission")
class Session(private val context: Context) {
    private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val main = Handler(Looper.getMainLooper())
    private var scan: ScanCallback? = null
    private var gatt: BluetoothGatt? = null
    private var retries = 0
    private var diagnostic: DiagnosticReport? = null
    private val reportStore = ReportStore(File(context.filesDir, "reports"))
    var latestReport by mutableStateOf(reportStore.latest())
        private set
    var reportNotice by mutableStateOf<String?>(null)
        private set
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

    fun permissionDenied() {
        diagnostic = DiagnosticReport(elapsedRealtime())
        stop("Nearby devices denied. Allow in app settings to scan.", EndReason.PERMISSION_DENIED)
    }

    fun start() {
        stop()
        diagnostic = DiagnosticReport(elapsedRealtime())
        reportNotice = null
        guarded {
            val scanner = adapter?.bluetoothLeScanner
                ?: return@guarded stop("Turn on Bluetooth on a BLE-capable phone.", EndReason.BLUETOOTH_UNAVAILABLE)
            active = true
            diagnostic?.event(DiagnosticEvent.SCAN_STARTED, elapsedRealtime())
            status = "Scanning nearby devices for 15 seconds…"
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    if (scan !== this) return
                    diagnostic?.deviceFound()
                    val name = result.scanRecord?.deviceName?.take(40) ?: "Unnamed"
                    val entry = Candidate(result.device, name + " · " + result.rssi + " dBm")
                    val index = choices.indexOfFirst { it.device == entry.device }
                    if (index < 0) choices.add(entry) else choices[index] = entry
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
            main.postDelayed({
                endScan()
                diagnostic?.event(DiagnosticEvent.SCAN_FINISHED, elapsedRealtime())
                if (choices.isEmpty()) stop("Scan timed out. Check Heart Rate Push.", EndReason.SCAN_TIMEOUT)
                else status = "Scan ended. Select your strap or stop."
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
        val report = diagnostic
        diagnostic = null // A later lifecycle Stop must not overwrite this report.
        val finished = elapsedRealtime()
        endScan()
        release()
        active = false
        choices.clear()
        started = null
        count = 0
        status = message
        if (report != null) {
            try {
                latestReport = reportStore.save(report.render(finished, reason, Build.VERSION.SDK_INT))
                reportNotice = "Report saved. Tap Share report to send the .txt file."
            } catch (_: IOException) {
                latestReport = null
                reportNotice = "Report could not be saved. Check free storage and try again."
            } catch (_: SecurityException) {
                latestReport = null
                reportNotice = "Report could not be saved. App storage is unavailable."
            }
        }
    }

    fun checkRadio() = guarded {
        diagnostic?.observe(elapsedRealtime())
        if (active && adapter?.isEnabled != true) stop("Bluetooth off. Turn it on and restart.", EndReason.BLUETOOTH_OFF)
    }

    private fun connect(device: BluetoothDevice): Unit = guarded {
        status = "Connecting…"
        diagnostic?.event(DiagnosticEvent.CONNECTION_ATTEMPT, elapsedRealtime())
        gatt = device.connectGatt(context, false, callbacks, BluetoothDevice.TRANSPORT_LE)
        if (gatt == null) stop("Connection unavailable.", EndReason.CONNECTION_UNAVAILABLE)
        else main.postDelayed({
            diagnostic?.event(DiagnosticEvent.SETUP_TIMEOUT, elapsedRealtime())
            lost(device)
        }, 20_000)
    }

    private fun lost(device: BluetoothDevice) {
        release()
        if (retries >= 2) return stop("Disconnected. Retry limit reached.", EndReason.RETRY_LIMIT)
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
                diagnostic?.event(DiagnosticEvent.LINK_LOST, elapsedRealtime(), code)
                lost(g.device)
            } else if (state == BluetoothProfile.STATE_CONNECTED) {
                diagnostic?.event(DiagnosticEvent.LINK_CONNECTED, elapsedRealtime())
                status = "Discovering services…"
                if (!g.discoverServices()) lost(g.device)
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, code: Int) = dispatch(g) {
            diagnostic?.event(DiagnosticEvent.SERVICES_DISCOVERED, elapsedRealtime(), code)
            if (code != BluetoothGatt.GATT_SUCCESS) return@dispatch lost(g.device)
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
            main.removeCallbacksAndMessages(null)
            streaming = true
            diagnostic?.subscribed(elapsedRealtime())
            status = "Connected · subscribed"
            // Serialize GATT requests. Battery is optional and read once per subscription.
            g.getService(uuid("180f"))?.getCharacteristic(batteryLevel)?.let {
                if (it.properties and BluetoothGattCharacteristic.PROPERTY_READ != 0) g.readCharacteristic(it)
            }
        }

        override fun onCharacteristicRead(
            g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, code: Int
        ) = dispatch(g) {
            if (c.uuid == batteryLevel) {
                diagnostic?.event(DiagnosticEvent.BATTERY_RESULT, elapsedRealtime(), code)
                if (code == BluetoothGatt.GATT_SUCCESS) {
                    battery = value.singleOrNull()?.toInt()?.takeIf { it in 0..100 }
                    if (battery != null) diagnostic?.batteryReceived()
                }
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
                        diagnostic?.measurement(received, reading.rrMillis.isNotEmpty())
                        sample = Sample(reading, received, wall)
                        count++
                    }
                }
            }
        }
    }
}
