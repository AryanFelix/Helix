package dev.helix

import android.graphics.Bitmap
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import java.time.*
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w411dp-h890dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PolishRender {
    private val app get()=RuntimeEnvironment.getApplication() as HelixApp
    private val now=Instant.now()
    private fun data(): Snapshots {
        val week=Week(now,ZoneOffset.UTC,30)
        return mapOf(Tile.MAIN_SPAN_V2 to 490.0,Tile.ASLEEP_V2 to 437.0,Tile.SESSION_HRV_V2 to 53.0,
            Tile.HRV to 55.0,Tile.STEPS to 1540.0,Tile.RESTING_HEART_RATE to 54.0).mapValues { (tile,value)->
            Series(List(30) {i->if(i in setOf(3,14,23))null else Point(
                if(tile in dailyTiles)minOf(week.midnight(i+1),now)else week.midnight(i).plusSeconds(21600),
                value+(i%3-1)*(if(value>1000)200.0 else 2.0),
                if(tile==Tile.ASLEEP_V2) "Synthetic session window\nAwake 24m · Light 290m · Deep 62m · REM 85m · incomplete staging" else "") },
                week.first,week.zone.id,now) to "COMPLETE"
        }
    }
    private fun local(): LocalActivities {
        val store=object:ActivityStorage {
            override fun restore()=listOf(LocalActivity(1,ActivityKind.WALK,now.minusSeconds(86400),duration=1_200_000,
                count=1180,total=88500,low=58,high=112,end=ActivityEnd.COMPLETED))
            override fun put(value:LocalActivity)=Unit
            override fun clear()=Unit
        }
        return LocalActivities(store,Executor{it.run()},Executor{it.run()},{120_000},{now})
    }
    private fun capture(host:ComponentActivity,path:String) {
        val view=host.window.decorView
        val image=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(image))
        java.io.FileOutputStream(path).use {image.compress(Bitmap.CompressFormat.PNG,100,it)}
    }
    @Test fun renderSynthetic() {
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
        val data=data()
        val session=Session(app,app.reports){}.apply {
            active=true;streaming=true;sample=Sample(Measurement(72,emptyList()),android.os.SystemClock.elapsedRealtime(),this@PolishRender.now.toEpochMilli())
        }
        app.session=session
        for(i in 0..13) {
            RuntimeEnvironment.setFontScale(if(i in listOf(7,8,13))1.5f else 1f)
            val host=Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            DashboardDb(app).use {db -> db.clear();db.replace(data.mapValues {it.value.first!!},data.mapValues {it.value.second}) }
            ReportStore(java.io.File(app.filesDir,"reports"),history=true).save("Synthetic technical history fixture\n")
            val history=HistoryCheck(app)
            val activities=local()
            if(i==5) {activities.start(ActivityKind.RUN,true);activities.observe(120_001,104)}
            host.setContent {HelixTheme {
                if(i==0||i==8) HelixScreen(app,true,0,{},{},history,{},{},true,{})
                else Surface(Modifier.fillMaxSize()) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text("SYNTHETIC PREVIEW",color=muted,style=MaterialTheme.typography.labelSmall)
                    when(i) {
                        0,8 -> {
                            Masthead(now,now,false,{})
                            Live(app,{},true,{})
                            HorizonHome(data.recent(7),now){}
                        }
                        1,2,7 -> {
                            val tile=if(i==2)Tile.SESSION_HRV_V2 else Tile.ASLEEP_V2
                            Text(titles.getValue(tile),style=MaterialTheme.typography.headlineMedium)
                            MetricDetail(data,now,tile)
                        }
                        3,13 -> {Text("Diagnostics",style=MaterialTheme.typography.headlineMedium);Diagnostics(app,history,true,{},{},true,{})}
                        4,5 -> {Text("Activities",style=MaterialTheme.typography.headlineMedium);ActivitiesScreen(activities,true)}
                        6 -> {Text("Trends",style=MaterialTheme.typography.headlineMedium);Trends(data,now){}}
                        10 -> {
                            Text("Earlier history",style=MaterialTheme.typography.headlineMedium)
                            MetricDetail(data.mapValues {it.value.first to "DENIED"},now,Tile.SESSION_HRV_V2)
                        }
                        11 -> {
                            session.sample=session.sample!!.copy(elapsed=session.now-11_000)
                            Text("No fresh reading",style=MaterialTheme.typography.headlineMedium)
                            Live(app,{},true,{})
                        }
                        12 -> {
                            app.session=null
                            Text("Not connected",style=MaterialTheme.typography.headlineMedium)
                            Live(app,{},false,{})
                            Text("History",style=MaterialTheme.typography.headlineMedium)
                            Trends(data.mapValues {it.value.first!!.copy(days=List(30){null}) to "COMPLETE"},now){}
                        }
                        9 -> {
                            Text("Launcher icon",style=MaterialTheme.typography.headlineMedium)
                            androidx.compose.foundation.Canvas(Modifier.size(180.dp)) {
                                app.getDrawable(R.mipmap.ic_launcher)!!.apply {setBounds(0,0,size.width.toInt(),size.height.toInt());draw(drawContext.canvas.nativeCanvas)}
                            }
                            Text("Reduced mark with room around it",color=muted)
                        }
                    }
                }
            }}}
            repeat(30){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40));Thread.sleep(10)}
            capture(host,"/tmp/polish-$i.png");host.finish()
        }
    }
    @Test fun renderMotion() {
        val data=data()
        val host=Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        var frame by mutableFloatStateOf(0f)
        host.setContent {HelixTheme {Surface(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text("SYNTHETIC PREVIEW",color=muted)
                    Masthead(now,now,false,{})
                    Live(app,{},true,{})
                    HorizonHome(data.recent(7),now){}
                }
                if(frame<1f) BrandOverlay { frame }
            }
        }}}
        for(i in 0..30) {
            frame=i/30f
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40));Thread.sleep(10)
            capture(host,"/tmp/boot-frame-%02d.png".format(i))
        }
        host.finish()
    }
}
