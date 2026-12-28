package dev.helix

import java.time.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

class MonthHistoryTest {
    private val week = Week(Instant.parse("2026-11-08T16:00:00Z"), ZoneId.of("America/New_York"), 30)

    @Test fun thirtyDatesKeepCalendarAndDaylightSavingBoundaries() {
        assertEquals(30, week.size)
        assertEquals(29, week.day(week.end.minusSeconds(1)))
        val source = Candidates(week)
        repeat(30) { i -> source.put(ZEPP,"id$i",week.end,listOf(Point(week.midnight(i).plusSeconds(1),i.toDouble()))) }
        val series = source.series()
        assertEquals(30, series.days.size)
        assertEquals(7, series.recent(7).days.size)
        assertEquals(week.first.plusDays(23), series.recent(7).first)
        assertEquals(series.days.takeLast(7), series.recent(7).days)
        assertEquals(25, Duration.between(week.midnight(22), week.midnight(23)).toHours())
    }

    @Test fun changesAreBoundedAndNeverRequireRecordIdentifiers() = runBlocking {
        var count = 0
        val none = inspectChanges("t0") { count++; ChangePage(false,false,count < 2,"t$count") }
        assertFalse(none.first)
        assertEquals("t2", none.second)
        assertEquals(2, count)
        assertTrue(inspectChanges("t0") { ChangePage(true,false,true,"secret") }.first)
        assertTrue(inspectChanges("t0") { ChangePage(false,true,false,"secret") }.first)
        assertTrue(inspectChanges("t0") { ChangePage(false,false,true,"t0") }.first)
        count = 0
        assertTrue(inspectChanges("t0") { ChangePage(false,false,true,"t${++count}") }.first)
        assertEquals(5, count)
        val result = runCatching { inspectChanges("t0") { throw CancellationException() } }
        assertTrue(result.exceptionOrNull() is CancellationException)
    }

    @Test fun fourteenPriorDatesAreNeededAndWeeksNeverTurnGapsIntoZero() {
        val series = Series(List(30) { i -> Point(week.midnight(i), 40.0+i) },week.first,week.zone.id,week.end)
        assertNull(series.baseline(Tile.SESSION_HRV_V2,13))
        assertEquals(28, series.baseline(Tile.SESSION_HRV_V2,29)?.count)
        assertEquals(54.5, series.baseline(Tile.SESSION_HRV_V2,29)!!.median, .001)
        val weeks = series.compareWeeks(Tile.STEPS)
        assertEquals(65.0, weeks.recent!!, .001)
        assertEquals(58.0, weeks.prior!!, .001)
        val gap = series.copy(days = series.days.mapIndexed { i,p -> if(i==24)null else p })
        assertNull(gap.compareWeeks(Tile.STEPS).recent)
        assertNotNull(gap.compareWeeks(Tile.HRV).recent)
    }

    @Test fun sleepHeartMeanUsesUniqueTimestampsWithinConfirmedSleepOnly() {
        val day = week.midnight(28)
        val input = SleepInputs(week)
        val night = Night(day,day.plusSeconds(600),listOf(Stage(day,day.plusSeconds(200),2),
            Stage(day.plusSeconds(100),day.plusSeconds(150),1),Stage(day.plusSeconds(300),day.plusSeconds(600),4)),false)
        input.sleep("sleep",week.end,night)
        input.heart("h1",week.end,listOf(Point(day.plusSeconds(50),50.0),Point(day.plusSeconds(110),100.0),
            Point(day.plusSeconds(250),200.0),Point(day.plusSeconds(350),70.0)))
        input.heart("h2",week.end,listOf(Point(day.plusSeconds(50),50.0)))
        val key = Tile.SLEEP_HR_MEAN_V1
        assertFalse(key in input.derive(true,true,false))
        val point = input.derive(true,true,true).getValue(key).days.filterNotNull().single()
        assertEquals(60.0,point.value,.001)
        input.heart("h2",week.end.plusSeconds(1),listOf(Point(day.plusSeconds(50),51.0)))
        assertTrue(input.derive(true,true,true).getValue(key).days.filterNotNull().single().missing)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class MonthCacheTest {
    @Test fun upgradeRetainsWeekThenCompleteMonthReconcilesAndCommitsTokensAtomically() {
        val app = RuntimeEnvironment.getApplication()
        val now = Instant.ofEpochMilli(100000000)
        val short = Series(List(7) { Point(now,10.0) },LocalDate.ofEpochDay(0),"UTC",now)
        val key = Tile.HRV
        DashboardDb(app).use { db ->
            db.replace(mapOf(key to short),mapOf(key to "COMPLETE"))
            db.writableDatabase.execSQL("DROP TABLE sync_state")
            db.writableDatabase.execSQL("DROP TABLE workouts")
            db.writableDatabase.execSQL("CREATE TABLE workouts(slot INTEGER PRIMARY KEY,started INTEGER,ended INTEGER,sport INTEGER)")
            db.writableDatabase.version = 4
        }
        DashboardDb(app).use { db ->
            assertEquals(short,db.load()[key]?.first)
            assertNull(db.syncState())
            val month = short.copy(days = List(30) { i -> if(i==5)null else Point(now,i.toDouble()) })
            val sync = SyncState("private-scope",listOf("private-token"),short.first,"UTC")
            db.replace(mapOf(key to month),mapOf(key to "COMPLETE"),sync=sync)
            assertEquals(30,db.load()[key]!!.first!!.days.size)
            assertEquals("private-token",db.syncState()!!.tokens.single())
            db.replace(emptyMap(),mapOf(key to "LIMIT"))
            assertEquals(month,db.load()[key]?.first)
            assertNull(db.syncState())
            db.replace(mapOf(key to month.copy(days=List(30){null})),mapOf(key to "COMPLETE"),sync=sync)
            assertTrue(db.load()[key]!!.first!!.days.all { it == null })
            db.clear()
            assertNull(db.syncState())
            assertTrue(db.load().isEmpty())
        }
    }
}
