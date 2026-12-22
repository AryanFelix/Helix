package dev.helix

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock.elapsedRealtime
import androidx.compose.runtime.*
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
            stop("Allow Nearby devices in Settings, then start again.")
        } catch (_: IllegalStateException) {
            stop("Bluetooth unavailable. Check Bluetooth and restart.")
        }
    }

    fun start() {
        stop()
        guarded {
            val scanner = adapter?.bluetoothLeScanner
                ?: return@guarded stop("Turn on Bluetooth on a BLE-capable phone.")
            active = true
            status = "Scanning nearby devices for 15 seconds…"
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    if (scan !== this) return
                    val name = result.scanRecord?.deviceName?.take(40) ?: "Unnamed"
                    val entry = Candidate(result.device, name + " · " + result.rssi + " dBm")
                    val index = choices.indexOfFirst { it.device == entry.device }
                    if (index < 0) choices.add(entry) else choices[index] = entry
                }

                override fun onScanFailed(errorCode: Int) {
                    if (scan === this) stop("Scan failed ($errorCode). Wait before retrying.")
                }
            }
            scan = callback
            scanner.startScan(callback)
            main.postDelayed({
                endScan()
                if (choices.isEmpty()) stop("Scan timed out. Check Heart Rate Push.")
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
        connect(choice.device)
    }

    private fun release() {
        main.removeCallbacksAndMessages(null)
        val old = gatt
        gatt = null
        streaming = false
        sample = null
        battery = null
        runCatching { old?.disconnect() }
        runCatching { old?.close() }
    }

    fun stop(message: String = "Stopped") {
        endScan()
        release()
        active = false
        choices.clear()
        started = null
        count = 0
        status = message
    }

    fun checkRadio() = guarded {
        if (active && adapter?.isEnabled != true) stop("Bluetooth off. Turn it on and restart.")
    }

    private fun connect(device: BluetoothDevice): Unit = guarded {
        status = "Connecting…"
        gatt = device.connectGatt(context, false, callbacks, BluetoothDevice.TRANSPORT_LE)
        if (gatt == null) stop("Connection unavailable.")
        else main.postDelayed({ lost(device) }, 20_000)
    }

    private fun lost(device: BluetoothDevice) {
        release()
        if (retries >= 2) return stop("Disconnected. Retry limit reached.")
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
                lost(g.device)
            } else if (state == BluetoothProfile.STATE_CONNECTED) {
                status = "Discovering services…"
                if (!g.discoverServices()) lost(g.device)
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, code: Int) = dispatch(g) {
            if (code != BluetoothGatt.GATT_SUCCESS) return@dispatch lost(g.device)
            val hr = g.getService(uuid("180d"))?.getCharacteristic(heart)
            val config = hr?.getDescriptor(cccd)
            if (hr == null || config == null ||
                hr.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY == 0) {
                return@dispatch stop("Heart Rate notifications unavailable. Check Push and device.")
            }
            status = "Enabling heart rate…"
            if (!g.setCharacteristicNotification(hr, true) ||
                g.writeDescriptor(config, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) !=
                BluetoothStatusCodes.SUCCESS) stop("Cannot enable heart rate notifications.")
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, code: Int) = dispatch(g) {
            if (code != BluetoothGatt.GATT_SUCCESS) return@dispatch stop("Subscription failed.")
            main.removeCallbacksAndMessages(null)
            streaming = true
            status = "Connected · subscribed"
            // Serialize GATT requests. Battery is optional and read once per subscription.
            g.getService(uuid("180f"))?.getCharacteristic(batteryLevel)?.let {
                if (it.properties and BluetoothGattCharacteristic.PROPERTY_READ != 0) g.readCharacteristic(it)
            }
        }

        override fun onCharacteristicRead(
            g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, code: Int
        ) = dispatch(g) {
            if (c.uuid == batteryLevel && code == BluetoothGatt.GATT_SUCCESS) {
                battery = value.singleOrNull()?.toInt()?.takeIf { it in 0..100 }
            }
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray
        ) {
            val received = elapsedRealtime()
            val wall = System.currentTimeMillis()
            dispatch(g) {
                if (streaming && c.uuid == heart) parse(value)?.let {
                    sample = Sample(it, received, wall)
                    count++
                }
            }
        }
    }
}
