package dev.helix

import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

class EnergySourcesTest {
    private val week = Week(Instant.parse("2026-03-09T17:00:00Z"), ZoneOffset.UTC)

    @Test fun discoveryKeepsChoicesLocalAndDistinct() = runBlocking {
        val probe = SourceCounts()
        probe.scan {
            for (key in listOf("first", "first", "second", "missing", "hidden", "")) {
                probe.observe(week, week.start, key)
            }
            null
        }
        val options = energyChoices(ZEPP, probe.writers) {
            when (it) {
                "first", "second" -> "Example"
                "missing" -> it
                else -> null
            }
        }
        assertEquals(5, options.size)
        assertEquals(5, options.map { it.label }.distinct().size)
        assertEquals(2, options.single { it.origin == "first" }.count)
        assertTrue(options.single { it.origin == "missing" }.label.startsWith("Unnamed"))
        assertEquals("result=COMPLETE ZEPP=0 OTHER=5 UNKNOWN=1", probe.summary())
        assertEquals(ZEPP, HistoryClient().writer(Metric.ACTIVE_CALORIES))
        val disappeared = energyChoices("first", emptyMap()) { null }
        assertNull(disappeared.single { it.origin == "first" }.count)
    }

    @Test fun selectedOriginAloneSuppliesIntervalsAndAggregate() = runBlocking {
        val client = HistoryClient("fixture")
        assertTrue(Metric.entries.filterNot { it == Metric.ACTIVE_CALORIES }.all { client.writer(it) == ZEPP })
        val window = ActivityWindow(week, Metric.ACTIVE_CALORIES, client.energyOrigin)
        for (origin in listOf(ZEPP, "fixture", "other")) {
            window.put(origin, origin, week.end, ActivityInterval(week.start, week.midnight(1), 15.0))
        }
        val writers = setOf(DataOrigin("fixture"))
        val data = window.project {
            assertEquals(AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                TimeRangeFilter.between(week.start, week.midnight(1)), writers), it)
            ProviderTotal(15.0, writers)
        }
        assertEquals(15.0, data.days.first()?.value)
        assertTrue(runCatching { window.project { ProviderTotal(15.0, setOf(DataOrigin(ZEPP))) } }.isFailure)
    }

    @Test fun populatedEnergyStillDiscoversAlternatives() = runBlocking {
        val audit = HistoryAudit().apply { configure(Support.YES) }
        audit.query(setOf(Metric.ACTIVE_CALORIES)) { _, _ -> AuditPage(listOf(Evidence(0, Writer.ZEPP)), null) }
        assertEquals(listOf(Metric.ACTIVE_CALORIES), audit.sourceChecks())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EnergyCacheTest {
    @Test fun switchIsAtomicAndRejectsLateResultsAcrossRestart() {
        val app = RuntimeEnvironment.getApplication()
        val key = Tile.ACTIVE_CALORIES
        val series = Series(List(6) { null } + Point(Instant.EPOCH, 17.0),
            LocalDate.ofEpochDay(-6), "UTC", Instant.EPOCH)
        val ok = mapOf(key to "COMPLETE")
        DashboardDb(app).use { db ->
            db.replace(mapOf(key to series, Tile.DISTANCE to series), ok + (Tile.DISTANCE to "COMPLETE"))
            db.writableDatabase.execSQL("DROP TABLE energy_choice")
            db.writableDatabase.execSQL("DROP TABLE workouts")
            db.writableDatabase.execSQL("CREATE TABLE workouts(slot INTEGER PRIMARY KEY,started INTEGER,ended INTEGER,sport INTEGER)")
            db.writableDatabase.version = 3
        }
        DashboardDb(app).use { db ->
            assertEquals(ZEPP, db.energyOrigin())
            assertEquals(series, db.load()[key]?.first)
            db.selectEnergy("fixture")
            assertFalse(key in db.load())
            assertEquals(series, db.load()[Tile.DISTANCE]?.first)
            assertTrue(runCatching { db.replace(mapOf(key to series), ok) }.isFailure)
            db.replace(mapOf(key to series), ok, "fixture")
        }
        DashboardDb(app).use { db ->
            assertEquals("fixture", db.energyOrigin())
            db.replace(emptyMap(), mapOf(key to "DENIED"), "fixture")
            assertEquals(Availability.RETAINED, db.load().availability(key).display)
            db.replace(mapOf(key to series.copy(days = List(7) { null })), ok, "fixture")
            assertEquals(Availability.NO_RECORDS, db.load().availability(key).display)
            db.selectEnergy("second")
            assertFalse(key in db.load())
            db.clear()
            assertEquals(ZEPP, db.energyOrigin())
        }
    }
}
