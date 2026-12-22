package dev.helix

import org.junit.Assert.*
import org.junit.Test

// Synthetic packets and elapsed times only.
class MeasurementTest {
    private fun decode(vararg bytes: Int) = parse(bytes.map(Int::toByte).toByteArray())

    @Test fun unsignedWithoutRr() {
        assertEquals(Measurement(201, emptyList()), decode(6, 201))
        assertEquals(Measurement(513, emptyList()), decode(1, 1, 2))
    }

    @Test fun energyAndMultipleIntervals() {
        assertEquals(Measurement(300, listOf(500.0, 1000.0)),
            decode(25, 44, 1, 254, 255, 0, 2, 0, 4))
        assertEquals(Measurement(72, emptyList()), decode(8, 72, 1, 0))
        assertEquals(listOf(750.0), decode(16, 80, 0, 3)?.rrMillis)
    }

    @Test fun rejectsPartialOrInconsistentPackets() {
        listOf(decode(), decode(0), decode(1, 2), decode(8, 1, 2),
            decode(16, 70), decode(16, 70, 1), decode(0, 70, 1, 2),
            decode(32, 70), decode(25, 70, 0, 1, 2, 3)).forEach { assertNull(it) }
    }

    @Test fun disconnectOverridesRecentSample() {
        assertEquals(Quality.NEVER, quality(true, null))
        assertEquals(Quality.FRESH, quality(true, 9999))
        assertEquals(Quality.STALE, quality(true, 10000))
        assertEquals(Quality.DISCONNECTED, quality(false, 1))
    }
}
