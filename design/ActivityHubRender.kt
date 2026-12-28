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
import java.util.concurrent.Executor
import kotlinx.coroutines.*

// Explicitly synthetic; these values and source flags are not a phone result.
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w411dp-h890dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivityHubRender {
    private val app get()=RuntimeEnvironment.getApplication() as HelixApp
    private val now=Instant.parse("2026-12-28T14:00:00Z")
    private fun data(empty:Boolean=false):Snapshots {
        val week=Week(now,ZoneOffset.UTC,30)
        val sessions=listOf(Workout(now.minusSeconds(90000),now.minusSeconds(88000),ActivityKind.WALK.exerciseType(),2),
            Workout(now.minusSeconds(180000),now.minusSeconds(177000),ActivityKind.RIDE.exerciseType()))
        return listOf(Tile.ACTIVE_CALORIES,Tile.STEPS,Tile.EXERCISE).associateWith {tile ->
            Series(List(30){i->if(empty||i in setOf(5,13))null else Point(minOf(week.midnight(i+1),now),
                when(tile){Tile.ACTIVE_CALORIES->320.0+i*2;Tile.STEPS->2000.0+i*20;else->1.0})},
                week.first,"Z",now,if(tile==Tile.EXERCISE&&!empty)sessions else emptyList()) to "COMPLETE"
        }
    }
    private fun local():LocalActivities {
        val store=object:ActivityStorage {
            override fun restore()=listOf(LocalActivity(1,ActivityKind.RUN,now.minusSeconds(8000),duration=1_500_000,count=1400,total=182000,low=98,high=154,end=ActivityEnd.COMPLETED,clientKey="synthetic-only"))
            override fun put(value:LocalActivity)=Unit
            override fun clear()=Unit
        }
        return LocalActivities(store,Executor{it.run()},Executor{it.run()},{120_000},{now})
    }
    @Test fun renderSynthetic() {
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
        for(i in 0..7) {
            RuntimeEnvironment.setFontScale(if(i in listOf(6,7))1.5f else 1f)
            val host=Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            val local=local()
            val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
            val gateway=object:ExerciseGateway {
                override fun availability():ShareOutcome?=null
                override suspend fun allowed()=false
                override suspend fun insert(activity:LocalActivity)=Unit
            }
            val sharing=ActivitySharing(local,gateway,scope,{java.io.File("synthetic.txt")},{null})
            app.session=Session(app,app.reports){}.apply {
                active=true;streaming=true;sample=Sample(Measurement(72,emptyList()),android.os.SystemClock.elapsedRealtime(),this@ActivityHubRender.now.toEpochMilli())
            }
            DashboardDb(app).use {db->db.clear();db.replace(data().mapValues {it.value.first!!},data().mapValues {it.value.second})}
            val history=HistoryCheck(app)
            host.setContent {HelixTheme {
                if(i in listOf(0,7))HelixScreen(app,true,0,{},{},history,{},{})
                else Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text("SYNTHETIC PREVIEW",style=MaterialTheme.typography.labelSmall,color=muted)
                        Text(if(i==4)"Sharing & connections" else "ACTIVITIES",style=MaterialTheme.typography.headlineLarge,fontFamily=numerals)
                        if(i==4)ActivityConnections(local,sharing,{},{})
                        else if(i==5)DailyActivityEnergy(data(true).mapValues {it.value.first to "DENIED"},now,"Selected provider",{})
                        else ActivitiesScreen(local,true,data(),"Selected provider",now,initialSection=when(i){2->1;3->2;else->0})
                    }
                }
            }}
            repeat(30){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40));Thread.sleep(10)}
            val view=host.window.decorView
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
            java.io.FileOutputStream("/tmp/activity-hub-$i.png").use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
            host.finish();scope.cancel()
        }
    }
}
