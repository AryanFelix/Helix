package dev.helix

// Static, synthetic artboards for selection. Kept outside every production source set.
import android.graphics.Bitmap
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import java.time.Duration
import kotlin.math.*

private val ink = Color(0xFFF6F7FA)
private val sub = Color(0xFFABB3BE)
private val base = Color(0xFF101216)
private val panel = Color(0xFF1B1E24)
private val line = Color(0xFF31363E)
private val ice = Color(0xFF8FC6FF)
private val lilac = Color(0xFFC1A4FF)
private val flame = Color(0xFFFF816E)
private val lime = Color(0xFFD3F972)
private val tones = listOf(ice,lilac,flame,lime)
private val metrics = listOf("Recorded sleep","Session HRV","Resting HR","Steps today")
private val values = listOf("7h 18m","54","58","6,402")
private val units = listOf("","ms","bpm","steps")
private val data = listOf(
    listOf(402,474,381,null,446,424,438), listOf(48,53,50,null,58,51,54),
    listOf(62,57,59,null,56,60,58), listOf(7902,4218,6170,null,8954,4821,6402)
)
private fun at(x:Int,y:Int)=Modifier.offset(x.dp,y.dp)
@Composable private fun label(x:Int,y:Int,s:String,n:Int=14,c:Color=ink,w:Int=500,track:Float=0f) {
    Text(s,at(x,y),color=c,fontSize=n.sp,fontWeight=FontWeight(w),letterSpacing=track.sp,
        fontFamily=if(n>=32) FontFamily(android.graphics.Typeface.create("sans-serif-condensed",android.graphics.Typeface.BOLD)) else FontFamily.SansSerif,
        style=TextStyle(fontFeatureSettings="tnum"),softWrap=false)
}
@Composable private fun rect(x:Int,y:Int,width:Int,h:Int,c:Color=panel,r:Int=16) {
    Box(at(x,y).size(width.dp,h.dp).background(c,RoundedCornerShape(r.dp)))
}
@Composable private fun rule(y:Int)=rect(22,y,368,1,line)
@Composable private fun icon(x:Int,y:Int,k:Int,c:Color=ink) {
    Canvas(at(x,y).size(24.dp)) {
        scale(size.width/24,pivot=Offset.Zero) {
            fun stroke(vararg p:Int) {
                val points=p.toList().chunked(2).map { Offset(it[0].toFloat(),it[1].toFloat()) }
                drawPoints(points,PointMode.Polygon,c,1.8f,StrokeCap.Round)
            }
            when(k) {
                0 -> { drawArc(c,0f,270f,false,Offset(3f,3f),Size(18f,18f),style=Stroke(1.8f));stroke(12,3,12,12,21,12) }
                1 -> stroke(2,12,6,12,9,5,14,19,17,12,22,12)
                2 -> stroke(12,21,3,12,3,7,6,4,9,4,12,7,15,4,18,4,21,7,21,12,12,21)
                3 -> {stroke(4,17,10,7,15,7);stroke(10,17,16,7,21,7)}
                4 -> {stroke(3,11,12,3,21,11,21,21,3,21,3,11);stroke(9,17,15,17)}
                5 -> {stroke(3,18,9,11,13,15,21,5);stroke(15,5,21,5,21,11)}
                6 -> for(i in 0..2) {stroke(3,6+i*6,21,6+i*6);drawCircle(c,2.7f,Offset(if(i==1) 16f else 8f,6f+i*6))}
                7 -> {drawArc(c,0f,310f,false,Offset(4f,4f),Size(16f,16f),style=Stroke(2f));stroke(12,7,18,7,18,1)}
                8 -> stroke(9,6,15,12,9,18)
                9 -> stroke(16,5,9,12,16,19)
                10 -> {stroke(1,20,9,4,13,4,5,20); stroke(11,20,19,4,23,4,15,20);stroke(6,12,18,12)}
            }
        }
    }
}
@Composable private fun plot(x:Int,y:Int,width:Int,h:Int,k:Int,bars:Boolean=false) {
    val v=data[k]
    val tone=tones[k]
    Canvas(at(x,y).size(width.dp,h.dp)) {
        val gap=size.width/7
        val lo=if(bars) 0 else v.filterNotNull().min()-2
        val hi=v.filterNotNull().max()+2
        var prev:Offset?=null
        v.forEachIndexed { i,n ->
            val xx=gap*(i+.5f)
            if(n==null) {
                drawLine(sub,Offset(xx-3.dp.toPx(),size.height*.54f),Offset(xx+3.dp.toPx(),size.height*.54f),1.dp.toPx())
                prev=null
            } else {
                val pt=Offset(xx,size.height*(hi-n)/(hi-lo))
                val color=if(i==6) tone else tone.copy(alpha=.64f)
                if(bars) drawRoundRect(color,Offset(xx-gap*.29f,pt.y),Size(gap*.58f,size.height-pt.y),CornerRadius(4.dp.toPx()))
                else {
                    prev?.let { drawLine(tone,it,pt,2.dp.toPx()) }
                    drawCircle(tone,if(i==6) 3.5.dp.toPx() else 2.dp.toPx(),pt)
                }
                prev=pt
            }
        }
    }
}
@Composable private fun brand() {
    icon(22,24,10,lime)
    label(56,23,"HELIX",19,ink,850,3f)
    label(240,28,"Synced 8 min ago",13,sub)
    icon(368,24,7)
}
@Composable private fun footer(active:Int) {
    rect(0,799,412,93,Color(0xFF171A1F),0)
    listOf("Home","Trends","Diagnostics").forEachIndexed { i,t ->
        val c=if(i==active) lime else sub
        val x=68+137*i
        if(i==active) rect(x-20,799,40,3,c)
        icon(x-12,816,4+i,c)
        label(x-listOf(17,20,33)[i],846,t,12,c,600)
    }
}
@Composable private fun live(y:Int) {
    rect(20,y,372,70)
    icon(36,y+23,1,flame)
    label(74,y+14,"Live heart rate",16,ink,650)
    label(74,y+37,"Strap  /  Idle",13,sub)
    rect(292,y+14,84,42,lime,22)
    label(317,y+25,"Start",15,base,750)
}
@Composable private fun horizon() {
    Canvas(Modifier.fillMaxWidth().height(374.dp)) {
        drawRect(Brush.verticalGradient(listOf(Color(0xff162332),base)))
        repeat(44) { j ->
            val path=Path()
            for(i in 0..206) {
                val t=i/206f
                val yy=231+30*t+(.2f+.8f*t)*sin(t*6.0f+j*.041f)*39+j*1.35f
                if(i==0)path.moveTo(0f,yy.dp.toPx()) else path.lineTo(t*size.width,yy.dp.toPx())
            }
            drawPath(path,ice.copy(alpha=.12f+.45f*(j/44f)),style=Stroke(.7.dp.toPx()))
        }
    }
    brand()
    label(22,87,"MAIN SLEEP    /    TUE  14 MAY",12,ice,700,1.4f)
    label(18,101,"7h 18m",79,ink,750,-2.4f)
    label(24,199,"Recorded asleep   ·   8h 02m span",16,ink,500)
    icon(367,141,8,ice)
    label(22,353,"Today",25,ink,700)
    label(253,365,"ZEPP    /    7 DAYS",11,sub,600,1.3f)
    for(i in 1..3) {
        val y=402+(i-1)*82
        rule(y)
        icon(22,y+27,i,tones[i])
        label(58,y+18,metrics[i],16,ink,620)
        label(58,y+42,listOf("","Main sleep","2 hours ago","Through 14:10")[i],13,sub)
        plot(181,y+24,84,33,i,i==3)
        label(280,y+21,values[i],30,ink,700)
        if(i!=3) label(318,y+33,units[i],13,sub)
        icon(369,y+29,8,sub)
    }
    live(680)
    footer(0)
}
@Composable private fun grid() {
    brand()
    label(20,80,"Daily signals",39,ink,750,-1f)
    label(22,136,"Tuesday, 14 May    /    Zepp",15,sub)
    for(k in 0..3) {
        val x=18+k%2*193
        val y=185+k/2*201
        rect(x,y,182,190,panel,14)
        icon(x+14,y+15,k,tones[k])
        icon(x+147,y+15,8,sub)
        label(x+14,y+49,metrics[k],15,sub)
        label(x+13,y+66,values[k],38,ink,720,-.8f)
        if(k in 1..2) label(x+61,y+87,units[k],13,sub)
        plot(x+10,y+126,162,42,k,k==0||k==3)
    }
    label(22,596,"7 days   /   —  No reading",13,sub)
    rule(635)
    label(22,654,"Main sleep",15)
    label(135,654,"8h 02m span    ·    54 ms median",14,sub)
    live(706)
    footer(0)
}
@Composable private fun inspect(detail:Boolean) {
    brand()
    label(20,82,if(detail)"Session HRV" else "Trends",38,ink,750,-1f)
    label(22,138,"8 – 14 May    /    Zepp",15,sub)
    if(!detail) {
        for(i in 0..3) {
            val y=187+i*130
            rule(y)
            icon(22,y+20,i,tones[i])
            label(56,y+23,if(i==3)"Daily steps" else metrics[i],15,sub)
            label(22,y+49,values[i]+" "+units[i],29,ink,730)
            plot(182,y+31,180,62,i,i==0||i==3)
            icon(370,y+48,8,sub)
        }
        "WTFSSMT".forEachIndexed { i,c -> label(192+26*i,699,c.toString(),12,sub) }
        label(22,745,"Open a metric to inspect each day.",14,sub)
    } else {
        label(20,180,"54",64,lilac,750)
        label(92,212,"ms",24,lilac)
        label(219,213,"Tuesday, 14 May",15)
        rect(20,275,372,237)
        for(i in 0..2) {
            label(32,302+i*67,(60-6*i).toString(),12,sub)
            rect(62,309+i*67,313,1,line)
        }
        rect(330,290,44,203,Color(0xFF3B314B),12)
        plot(60,309,315,156,1)
        repeat(7){ label(77+45*it,469,(8+it).toString(),13,if(it==6) lilac else sub) }
        label(22,526,"Tap a date    /    —  No reading",13,sub)
        label(22,594,"Main sleep",21,ink,700)
        label(22,636,"13 May  23:12   –   14 May  07:14",17)
        label(22,677,"Median of 32 Zepp RMSSD observations",15,sub)
        label(22,700,"within this session, including awake time.",15,sub)
    }
    footer(1)
}
@Composable private fun missing() {
    brand()
    label(20,88,"Data availability",35,ink,730)
    label(22,147,"Zepp    /    Last seven days",15,sub)
    listOf("Skin temperature change","Respiratory rate","Oxygen saturation","Session HRV").forEachIndexed { i,s ->
        val y=208+141*i
        rule(y)
        label(22,y+18,s,18,ink,680)
        label(22,y+51,listOf("No Zepp readings this week","Permission needed","Refresh failed","Previous week retained")[i],15,if(i==0) ice else Color(0xFFFFC07E))
        label(22,y+81,listOf("Zepp may not export temperature changes.","Allow reads in Health Connect, then refresh.","Retry the import on Home.","HRV refresh failed. View earlier dates in Trends.")[i],14,sub)
    }
    footer(2)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h892dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ConceptRender {
    @Test fun renderSyntheticConcepts() {
        val host=Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view=host.window.decorView
        var page by mutableIntStateOf(0)
        host.setContent {
            Box(Modifier.fillMaxSize().background(base)) {
                when(page) {
                    0 -> horizon()
                    1 -> grid()
                    2 -> inspect(false)
                    3 -> inspect(true)
                    else -> missing()
                }
            }
        }
        for(i in 0..4) {
            page=i
            repeat(10){ Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40)) }
            val b=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(b))
            java.io.FileOutputStream("/tmp/helix-concept-$i.png").use { b.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
    }
}
