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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], qualifiers="w411dp-h890dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DailyRender {
    @Test fun renderSynthetic() {
        val app = RuntimeEnvironment.getApplication() as HelixApp
        for (i in 0..9) {
            val hour = listOf(9,14,21,14,14,9,14,14,14,14)[i]
            val offset = (hour - LocalTime.now(ZoneOffset.UTC).hour + 36) % 24 - 12
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(ZoneOffset.ofHours(offset)))
            RuntimeEnvironment.setFontScale(if (i == 5) 1.5f else 1f)
            val now = Instant.now()
            val week = Week(now, ZoneId.systemDefault())
            val data = mapOf(Tile.MAIN_SPAN_V2 to 490, Tile.ASLEEP_V2 to 437,
                Tile.SESSION_HRV_V2 to 53, Tile.HRV to 55, Tile.STEPS to (if(i == 0 || i == 5) 1540 else if(i == 1) 6402 else 10754),
                Tile.RESTING_HEART_RATE to 54, Tile.DISTANCE to 6280).mapValues { (tile, value) ->
                val points = List(7) { j ->
                    if (j == 3 || i == 6) null else Point(if (tile in dailyTiles) minOf(week.midnight(j+1),now)
                        else week.midnight(j).plusSeconds(21600), value + (j % 3 - 1) * if (value > 1000) 350.0 else 2.0)
                }
                Series(points, week.first, week.zone.id, if (i == 7) now.minusSeconds(86400) else now)
            }
            DashboardDb(app).use {
                it.clear()
                it.replace(data,data.mapValues { "COMPLETE" })
                if (i == 7) it.replace(emptyMap(), data.mapValues { "API_ERROR" })
            }
            ReportStore(java.io.File(app.filesDir,"reports"),history=true).save("Helix history import · synthetic technical fixture\n")
            val history = HistoryCheck(app)
            val host = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            host.setContent {
                HelixTheme {
                    if (i !in listOf(3,4,8,9)) HelixScreen(app, true, 0, {}, {}, history, {}, {})
                    else Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.verticalScroll(rememberScrollState(if (i == 8) 520 else 0)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(if (i in listOf(3,8)) "SESSION HRV" else if (i == 9) "HELIX IDENTITY" else "DIAGNOSTICS", style = MaterialTheme.typography.headlineLarge)
                            if (i in listOf(3,8)) MetricDetail(data.mapValues { it.value to "COMPLETE" },now,Tile.SESSION_HRV_V2)
                            else if (i == 9) {
                                Text("Native adaptive launcher", color = muted)
                                androidx.compose.foundation.Canvas(Modifier.size(180.dp)) {
                                    val icon = app.getDrawable(R.mipmap.ic_launcher)!!
                                    icon.setBounds(0,0,size.width.toInt(),size.height.toInt())
                                    drawContext.canvas.nativeCanvas.let { icon.draw(it) }
                                }
                                Text("Small icon sizes", color = muted)
                                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                    GlyphIcon(Glyph.MARK)
                                    GlyphIcon(Glyph.MARK, lime)
                                }
                            } else Diagnostics(app,history,true,{}, {})
                        }
                    }
                }
            }
            val view = host.window.decorView
            repeat(30) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40)); Thread.sleep(10) }
            val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(image))
            java.io.FileOutputStream("/tmp/daily-$i.png").use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
            host.finish()
        }
    }
}
