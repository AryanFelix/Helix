package dev.helix

import androidx.health.connect.client.records.metadata.DataOrigin
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

class ActivityHistoryTest {
    private val week = Week(Instant.parse("2026-03-09T17:00:00Z"), ZoneId.of("America/New_York"))
    private val origins = setOf(DataOrigin(ZEPP))
    private val start = week.midnight(5)
    private val end = week.midnight(6)

    @Test fun overnightSessionsStartOnceWithRealElapsedTime() = runBlocking {
        val w = ActivityWindow(week, Metric.EXERCISE)
        val run = ActivityInterval(start.minusSeconds(3600), end, type = 56)
        w.put(ZEPP, "one", start, run)
        w.put(ZEPP, "one", start, run)
        w.put("other", "two", start, run)
        w.put(ZEPP, "before", start, run.copy(start = week.start.minusMillis(1)))
        w.put(ZEPP, "ongoing", start, run.copy(end = week.end.plusSeconds(1)))
        val data = w.project { error("No workout aggregate") }
        assertEquals(Duration.ofHours(24), data.workouts.single().elapsed)
        assertEquals(1.0, data.days[4]?.value)
        assertNull(data.days[5])
        assertNull(data.today(week.end, ZoneOffset.UTC))
        assertEquals(1, w.duplicates)
    }

    @Test fun automaticMetadataFollowsTheSameWriterAndRevisionRules() = runBlocking {
        val window=ActivityWindow(week,Metric.EXERCISE)
        window.put("other", "other-key",start,ActivityInterval(start,end,type=56,method=2))
        window.put(ZEPP,"zepp-key",start,ActivityInterval(start,end,type=56,method=0))
        assertFalse(window.project {error("No aggregate")}.workouts.single().passive())
        window.put(ZEPP,"zepp-key",start.plusSeconds(1),ActivityInterval(start,end,type=56,method=2))
        assertTrue(window.project {error("No aggregate")}.workouts.single().passive())
    }

    @Test fun newestRevisionAndDisjointIntervalsMustMatchSourceFilteredDay() = runBlocking {
        val w = ActivityWindow(week, Metric.ACTIVE_CALORIES)
        val first = ActivityInterval(start, start.plusSeconds(3600), 12.0)
        w.put(ZEPP, "private-key", end, first)
        w.put(ZEPP, "private-key", start, first.copy(amount = 17.0))
        w.put(ZEPP, "second", start, ActivityInterval(first.end, end, 25.5))
        w.put("other", "second", end, first)
        val data = w.project {
            assertEquals(androidx.health.connect.client.request.AggregateRequest(
                setOf(androidx.health.connect.client.records.ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                androidx.health.connect.client.time.TimeRangeFilter.between(start, end), origins), it)
            ProviderTotal(37.5, origins)
        }
        assertEquals(37.5, data.days[5]?.value)
        assertEquals("ACTIVE_CALORIES · duplicates=1 · withheldDays=0 · totals=MATCH", w.summary())
        assertTrue(runCatching { w.project { ProviderTotal(37.5, setOf(DataOrigin("other"))) } }.isFailure)
        assertTrue(runCatching { w.project { ProviderTotal(41.0, origins) } }.isFailure)
        assertTrue(w.summary().contains("MISMATCH"))
    }

    @Test fun withholdOverlapAndBothSidesOfMidnightButKeepRealZero() = runBlocking {
        val w = ActivityWindow(week, Metric.DISTANCE)
        w.put(ZEPP, "overnight", start, ActivityInterval(start.minusSeconds(1), start.plusSeconds(1), 1.0))
        w.put(ZEPP, "a", start, ActivityInterval(end, end.plusSeconds(80), 2.0))
        w.put(ZEPP, "b", start, ActivityInterval(end.plusSeconds(10), end.plusSeconds(20), 1.0))
        val held = w.project { error("Must not aggregate") }
        val tile = Tile.DISTANCE
        assertEquals(3, w.withheld)
        assertEquals(Availability.WITHHELD, mapOf(tile to (held to "COMPLETE")).availability(tile).display)
        w.put(ZEPP, "zero", start, ActivityInterval(week.start, week.midnight(1), 0.0))
        val series = w.project { ProviderTotal(0.0, origins) }
        assertEquals("0 m", series.days[0].display(tile))
        assertNull(series.days[1])
        assertNull(series.weekDays()[5].reading)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ActivityCacheTest {
    @Test fun v2UpgradeKeepsExistingDailySummary() {
        val app = RuntimeEnvironment.getApplication()
        val series = Series(List(6) { null } + Point(Instant.EPOCH, 75.0),
            LocalDate.ofEpochDay(-6), "UTC", Instant.EPOCH)
        DashboardDb(app).use { db ->
            db.replace(mapOf(Tile.HRV to series), mapOf(Tile.HRV to "COMPLETE"))
            db.writableDatabase.execSQL("DROP TABLE workouts")
            db.writableDatabase.version = 2
        }
        DashboardDb(app).use { db ->
            assertEquals(series, db.load()[Tile.HRV]?.first)
            assertEquals(0L, db.readableDatabase.compileStatement("SELECT COUNT(*) FROM workouts").simpleQueryForLong())
        }
    }

    @Test fun repeatUpdateRevocationPartialDeletionAndClear() = runBlocking {
        val week = Week(Instant.ofEpochMilli(900000000), ZoneOffset.UTC)
        val tile = Tile.EXERCISE
        val client = HistoryClient()
        DashboardDb(RuntimeEnvironment.getApplication()).use { db ->
            db.clear()
            suspend fun refresh(seconds: Long?, state: String = "COMPLETE"): Snapshots {
                val window = ActivityWindow(week, Metric.EXERCISE)
                if (seconds != null) window.put(ZEPP, "one", week.end,
                    ActivityInterval(week.start, week.start.plusSeconds(seconds), type = 56))
                client.completed[Metric.EXERCISE] = window.project { error("No aggregate") }
                val result = project(client, Metric.entries.associateWith { if (it == Metric.EXERCISE) state else "DENIED" })
                db.replace(result.values, result.status)
                return db.load()
            }
            val original = refresh(60)
            assertEquals(original, refresh(60))
            val updated = refresh(180)
            assertEquals(180L, updated[tile]!!.first!!.workouts.single().elapsed.seconds)
            for (failure in listOf("DENIED", "ACCESS_ERROR", "LIMIT", "API_ERROR", "CANCELLED")) {
                val stale = refresh(null, failure)
                assertEquals(Availability.RETAINED, stale.availability(tile).display)
                assertEquals(updated[tile]?.first, stale[tile]?.first)
            }
            val empty = refresh(null)
            assertTrue(empty[tile]!!.first!!.workouts.isEmpty())
            assertEquals(Availability.NO_RECORDS, empty.availability(tile).display)
            refresh(90)
            db.clear()
            assertEquals(0L, db.readableDatabase.compileStatement("SELECT COUNT(*) FROM workouts").simpleQueryForLong())
        }
    }
}
