package dev.helix

import android.graphics.Bitmap
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], qualifiers="w411dp-h890dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivityRender {
    @Test fun synthetic() {
        for (i in 0..7) {
            val offset = (listOf(9,14,21,21,14,14,14,14)[i]-LocalTime.now(ZoneOffset.UTC).hour+36)%24-12
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(ZoneOffset.ofHours(offset)))
            val now = Instant.now()
            val week = Week(if (i == 5) now.minusSeconds(86400) else now, ZoneId.systemDefault())
            val workouts = listOf(6,4,2,1).map {
                val start = week.midnight(it).plusSeconds(28800)
                Workout(start, start.plusSeconds(2350), androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_RUNNING)
            }
            val data = mapOf(Tile.MAIN_SPAN_V2 to 490, Tile.ASLEEP_V2 to 437, Tile.SESSION_HRV_V2 to 53,
                Tile.STEPS to when(i) { 0 -> 1258; 1 -> 6402; else -> 10754 }, Tile.RESTING_HEART_RATE to 61,
                Tile.ACTIVE_CALORIES to 384, Tile.DISTANCE to 6280, Tile.EXERCISE to 1).mapValues { (tile,v) ->
                val days = listOf(4,-19,17,0,-10,15,0).mapIndexed { j,n ->
                    val at = week.midnight(j).plusSeconds(25200)
                    when {
                        i == 4 || j == 3 -> null
                        tile == Tile.EXERCISE -> workouts.find { week.day(it.start) == j }?.let { Point(it.end,1.0) }
                        else -> Point(if (tile in dailyTiles) minOf(week.midnight(j+1),week.end) else at,
                            v+n.toDouble()*(if(v>1000) 50 else 1))
                    }
                }
                Series(days,week.first,week.zone.id,week.end,if(tile == Tile.EXERCISE && i != 4) workouts else emptyList())
            }
            val states = data.mapValues { when(i) { 5 -> "API_ERROR"; 6 -> "DENIED"; else -> "COMPLETE" } }
            val snapshots = DashboardDb(RuntimeEnvironment.getApplication()).use {
                it.clear()
                if (i != 6) it.replace(data,data.mapValues { "COMPLETE" })
                it.replace(emptyMap(),states)
                it.load()
            }
            RuntimeEnvironment.setFontScale(if(i == 7) 1.5f else 1f)
            val host = if (i != 3) Robolectric.buildActivity(MainActivity::class.java).setup().get()
            else Robolectric.buildActivity(ComponentActivity::class.java).setup().get().apply {
                setContent {
                    HelixTheme {
                        Surface(Modifier.fillMaxSize()) {
                            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("Workouts", style = MaterialTheme.typography.headlineSmall)
                                MetricDetail(snapshots,now,Tile.EXERCISE)
                            }
                        }
                    }
                }
            }
            val view = host.window.decorView
            repeat(20) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(35)); Thread.sleep(10) }
            val b = Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(b))
            java.io.FileOutputStream("/tmp/activity$i.png").use { b.compress(Bitmap.CompressFormat.PNG,100,it) }
            host.finish()
        }
    }
}
