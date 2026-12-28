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

// Invented values only. Production Compose at API 35, never a phone capture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], qualifiers="w411dp-h890dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EverydayRender {
    @Test fun renderSynthetic() {
        val app=RuntimeEnvironment.getApplication() as HelixApp
        val now=Instant.parse("2026-12-28T14:00:00Z")
        val window=Week(now,ZoneOffset.UTC,30)
        val data=mapOf(Tile.MAIN_SPAN_V2 to 490.0,Tile.ASLEEP_V2 to 437.0,
            Tile.SESSION_HRV_V2 to 53.0,Tile.HRV to 55.0,Tile.SLEEP_HR_MEAN_V1 to 58.0,
            Tile.STEPS to 6402.0,Tile.RESTING_HEART_RATE to 54.0,Tile.DISTANCE to 6280.0).mapValues { (tile,value)->
            Series(List(30) { j-> if(j in setOf(4,12,22)) null else Point(
                if(tile in dailyTiles) minOf(window.midnight(j+1),now) else window.midnight(j).plusSeconds(21600),
                value+(j%5-2)*(if(value>1000)250.0 else 2.0),
                if(tile==Tile.SLEEP_HR_MEAN_V1) "Synthetic session window · 402 unique observations\nConfirmed sleeping stages only" else "") },
                window.first,window.zone.id,now) to "COMPLETE"
        }
        for(i in 0..8) {
            RuntimeEnvironment.setFontScale(if(i==7)1.5f else 1f)
            val host=Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            val launch=LaunchState(app).apply { brandDone=true;step=if(i==3||i==7) SetupStep.PRIVACY else SetupStep.INTRO }
            host.setContent {
                HelixTheme {
                    Surface(Modifier.fillMaxSize()) {
                        if(i<2) BootBrand(if(i==0)0f else .5f)
                        else if(i in setOf(2,3,7)) LaunchScreen(launch,false,{},{},{}) {}
                        else Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                            when(i) {
                                4 -> {
                                    Text("TRENDS",style=MaterialTheme.typography.headlineLarge)
                                    Text("1 MONTH · SYNTHETIC PREVIEW",color=muted)
                                    Trends(data,now) {}
                                }
                                5,8 -> {
                                    Text(if(i==5) "HEART RATE DURING SLEEP" else "SESSION HRV",style=MaterialTheme.typography.headlineSmall)
                                    Text("1 MONTH · SYNTHETIC PREVIEW",color=muted)
                                    MetricDetail(data,now,if(i==5)Tile.SLEEP_HR_MEAN_V1 else Tile.SESSION_HRV_V2)
                                }
                                6 -> {
                                    Text("YOUR RECENT RHYTHM",style=MaterialTheme.typography.headlineLarge)
                                    Text("SYNTHETIC PREVIEW",color=muted)
                                    LongerContext(data.getValue(Tile.SESSION_HRV_V2).first!!,Tile.SESSION_HRV_V2,29)
                                    Text("An earlier snapshot",style=MaterialTheme.typography.titleLarge)
                                    val stale=data.mapValues { it.value.first to "DENIED" }
                                    Text(stale.availability(Tile.HRV).explanation)
                                    Text("Skin temperature",style=MaterialTheme.typography.titleLarge)
                                    Text("No readings from this source in this period",color=muted)
                                }
                            }
                        }
                    }
                }
            }
            repeat(30) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40));Thread.sleep(10) }
            val view=host.window.decorView
            val image=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(image))
            java.io.FileOutputStream("/tmp/everyday-$i.png").use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
            host.finish()
        }
    }
}
