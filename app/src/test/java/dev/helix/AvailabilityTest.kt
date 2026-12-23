package dev.helix

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class AvailabilityTest {
    private val skin = Tile.SKIN
    private val delta = Point(Instant.EPOCH, 0.0)
    private fun snapshot(status: String, point: Point? = null): Snapshots {
        val series = Series(List(6) { null } + point, LocalDate.ofEpochDay(-6), "UTC", Instant.EPOCH)
        return mapOf(skin to (series to status))
    }

    @Test fun successfulEmptyDeltaQueryIsNotUnsupported() {
        val empty = snapshot("COMPLETE")
        assertEquals(Availability.NO_RECORDS, empty.availability(skin).display)
        assertTrue(empty.selectableMetrics().isEmpty())
        assertEquals(Availability.UNSUPPORTED, snapshot("UNSUPPORTED").availability(skin).display)
        assertEquals(Availability.UNCHECKED, emptyMap<Tile, Pair<Series?, String>>().availability(skin).display)
    }

    @Test fun measuredZeroRemainsSelectableWithSixGaps() {
        val week = snapshot("COMPLETE", delta)
        assertEquals(listOf(skin), week.selectableMetrics())
        assertEquals(6, week.getValue(skin).first!!.weekDays().count { it.reading == null })
        assertTrue(snapshot("COMPLETE", delta.copy(missing = true)).selectableMetrics().isEmpty())
    }

    @Test fun failuresPreserveAccessibleHistoryAndReason() {
        for ((code, reason) in mapOf("DENIED" to Availability.PERMISSION, "ACCESS_ERROR" to Availability.PERMISSION,
            "LIMIT" to Availability.FAILED, "TIMEOUT" to Availability.FAILED, "API_ERROR" to Availability.FAILED)) {
            assertEquals(reason, snapshot(code).availability(skin).display)
            assertTrue(snapshot(code).selectableMetrics().isEmpty())
            val retained = snapshot(code, delta)
            assertEquals(CoverageState(Availability.RETAINED, reason), retained.availability(skin))
            assertEquals(listOf(skin), retained.selectableMetrics())
        }
    }
}
