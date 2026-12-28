package dev.helix

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.util.AtomicFile
import java.io.File

// A private reconnect hint only. It never enters reports or logs.
class RememberedStrap(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "remembered-strap"))
    fun address(): String? = runCatching {
        file.openRead().use { input ->
            val bytes = input.readNBytes(18)
            if (bytes.size != 17) return null
            bytes.toString(Charsets.US_ASCII)
        }
            .takeIf(BluetoothAdapter::checkBluetoothAddress)
    }.getOrNull()

    fun save(address: String): Boolean {
        if (!BluetoothAdapter.checkBluetoothAddress(address)) return false
        val out = runCatching { file.startWrite() }.getOrNull() ?: return false
        return try {
            out.write(address.toByteArray(Charsets.US_ASCII))
            file.finishWrite(out)
            true
        } catch (_: Exception) {
            file.failWrite(out)
            false
        }
    }

    fun forget() = file.delete()
}
