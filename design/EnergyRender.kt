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
class EnergyRender {
    @Test fun synthetic() {
        val now = Instant.parse("2026-06-12T14:00:00Z")
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
        val week = Week(now, ZoneId.systemDefault())
        val choices = energyChoices("fixture-a", mapOf("fixture-a" to 87, "fixture-b" to 12)) {
            if (it == "fixture-a") "Example Fitness" else null
        }
        for (i in 0..2) {
            val selected = choices[if (i == 0) 0 else 1]
            val series = Series(listOf(325, 410, 260, null, 485, 372, 214).mapIndexed { index, n ->
                n?.let { Point(minOf(week.midnight(index+1),now),it.toDouble()) }
            },week.first,week.zone.id,now)
            val energy = if (i == 0) series.copy(days = List(7) { null }) else series
            val data = mapOf(Tile.ACTIVE_CALORIES to (energy to "COMPLETE"),
                Tile.RESTING_HEART_RATE to (series.copy(days = series.days.map { it?.copy(value = 52 + it.value % 10) }) to "COMPLETE"),
                Tile.STEPS to (series.copy(days = series.days.map { it?.copy(value = it.value * 19) }) to "COMPLETE"))
            val host = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            host.setContent {
                HelixTheme {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(if (i == 1) "Helix" else "Trends", style = MaterialTheme.typography.headlineLarge)
                            when (i) {
                                0 -> EnergyPicker(choices, selected, true, false, data) {}
                                1 -> HorizonHome(data, now, selected.label) {}
                                else -> MetricDetail(data, now, Tile.ACTIVE_CALORIES, selected.label)
                            }
                        }
                    }
                }
            }
            val view = host.window.decorView
            repeat(20) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(35)); Thread.sleep(10) }
            val b = Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(b))
            java.io.FileOutputStream("/tmp/energy$i.png").use { b.compress(Bitmap.CompressFormat.PNG,100,it) }
            host.finish()
        }
    }
}
