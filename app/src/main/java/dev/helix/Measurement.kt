package dev.helix

data class Measurement(val bpm: Int, val rrMillis: List<Double>)

// Bluetooth SIG Heart Rate Measurement (2A37), unsigned little endian.
fun parse(packet: ByteArray): Measurement? {
    fun octet(index: Int) = packet[index].toInt() and 255
    fun word(index: Int) = octet(index) or (octet(index + 1) shl 8)
    if (packet.size < 2) return null
    val flags = octet(0)
    if (flags and 0xe0 != 0) return null
    val wide = flags and 1 != 0
    var offset = if (wide) 3 else 2
    if (flags and 8 != 0) offset += 2 // Energy expended
    val remaining = packet.size - offset
    val hasRr = flags and 16 != 0
    if (remaining < 0 || remaining % 2 != 0 || hasRr != (remaining > 0)) return null
    val intervals = (offset until packet.size step 2).map { word(it) * 1000.0 / 1024 }
    return Measurement(if (wide) word(1) else octet(1), intervals)
}

enum class Quality { NEVER, FRESH, STALE, DISCONNECTED }

fun quality(connected: Boolean, ageMillis: Long?): Quality = when {
    !connected -> Quality.DISCONNECTED
    ageMillis == null -> Quality.NEVER
    ageMillis >= 10_000 -> Quality.STALE
    else -> Quality.FRESH
}
