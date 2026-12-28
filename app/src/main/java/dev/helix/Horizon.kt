package dev.helix

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.shape.RoundedCornerShape

val ice = Color(0xff8fc6ff)
val lilac = Color(0xffc1a4ff)
val flame = Color(0xffff816e)
val lime = Color(0xffd3f972)
val muted = Color(0xffabb3be)

fun Tile.tone() = when (this) {
    Tile.STEPS, Tile.DISTANCE -> lime
    Tile.ACTIVE_CALORIES -> flame
    Tile.EXERCISE -> lilac
    Tile.HRV, Tile.SESSION_HRV_V2 -> lilac
    Tile.HEART_RATE, Tile.RESTING_HEART_RATE -> flame
    else -> ice
}

enum class Glyph { SLEEP, PULSE, HEART, STEPS, HOME, TRENDS, SETTINGS, REFRESH, NEXT, BACK, MARK }

@Composable fun GlyphIcon(glyph: Glyph, c: Color = LocalContentColor.current) {
    Canvas(Modifier.size(24.dp)) {
        scale(size.width/24,pivot=Offset.Zero) {
            fun stroke(vararg p:Int) {
                val points=p.toList().chunked(2).map { Offset(it[0].toFloat(),it[1].toFloat()) }
                drawPoints(points,PointMode.Polygon,c,1.8f,StrokeCap.Round)
            }
            when(glyph) {
                Glyph.SLEEP -> { drawArc(c,0f,270f,false,Offset(3f,3f),Size(18f,18f),style=Stroke(1.8f));stroke(12,3,12,12,21,12) }
                Glyph.PULSE -> stroke(2,12,6,12,9,5,14,19,17,12,22,12)
                Glyph.HEART -> stroke(12,21,3,12,3,7,6,4,9,4,12,7,15,4,18,4,21,7,21,12,12,21)
                Glyph.STEPS -> {stroke(4,17,10,7,15,7);stroke(10,17,16,7,21,7)}
                Glyph.HOME -> {stroke(3,11,12,3,21,11,21,21,3,21,3,11);stroke(9,17,15,17)}
                Glyph.TRENDS -> {stroke(3,18,9,11,13,15,21,5);stroke(15,5,21,5,21,11)}
                Glyph.SETTINGS -> for(i in 0..2) {stroke(3,6+i*6,21,6+i*6);drawCircle(c,2.7f,Offset(if(i==1) 16f else 8f,6f+i*6))}
                Glyph.REFRESH -> {drawArc(c,0f,310f,false,Offset(4f,4f),Size(16f,16f),style=Stroke(2f));stroke(12,7,18,7,18,1)}
                Glyph.NEXT -> stroke(9,6,15,12,9,18)
                Glyph.BACK -> stroke(16,5,9,12,16,19)
                Glyph.MARK -> {
                    val mark = Path().apply {
                        moveTo(6f,3f); lineTo(6f,6f); cubicTo(6f,9f,9f,10f,9f,12f); cubicTo(9f,14f,6f,15f,6f,18f); lineTo(6f,21f)
                        moveTo(18f,3f); lineTo(18f,6f); cubicTo(18f,9f,15f,10f,15f,12f); cubicTo(15f,14f,18f,15f,18f,18f); lineTo(18f,21f)
                        moveTo(9f,12f); lineTo(15f,12f)
                    }
                    drawPath(mark, c, style = Stroke(3f, cap = StrokeCap.Butt, join = StrokeJoin.Round))
                }
            }
        }
    }
}

@Composable
fun Masthead(last: Instant?, now: Instant, busy: Boolean, refresh: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GlyphIcon(Glyph.MARK)
        Text("HELIX", Modifier.padding(start = 8.dp), fontFamily = numerals, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (last != null) Text("Imported ${age(last, now)}", color = muted, style = MaterialTheme.typography.bodySmall)
        }
        IconButton(refresh, enabled = !busy, modifier = Modifier.semantics { contentDescription = "Refresh history" }) {
            GlyphIcon(Glyph.REFRESH)
        }
    }
}

@Composable
private fun Sparkline(tile: Tile, series: Series, modifier: Modifier = Modifier) {
    val tone = tile.tone()
    val bars = tile in dailyTiles || tile in setOf(Tile.ASLEEP_V2, Tile.STEPS, Tile.MAIN_SPAN_V2, Tile.LEGACY_SLEEP)
    val readings = series.weekDays().map { it.reading?.value }
    val low = if (bars) 0.0 else readings.filterNotNull().minOrNull() ?: return
    val high = readings.filterNotNull().maxOrNull() ?: return
    Canvas(modifier.defaultMinSize(minWidth = 80.dp, minHeight = 32.dp)) {
        val gap = size.width / readings.size
        var previous: Offset? = null
        readings.forEachIndexed { i, value ->
            val x = gap * (i + .5f)
            if (value == null) {
                drawLine(muted, Offset(x - gap/4, center.y), Offset(x + gap/4, center.y), 1.dp.toPx())
                previous = null
            } else {
                val fraction = if (bars && high == 0.0) 1f else if (high == low) .5f else ((high - value)/(high - low)).toFloat()
                val pt = Offset(x, 2.dp.toPx() + (size.height - 4.dp.toPx()) * fraction)
                if (bars && value > 0) {
                    drawRoundRect(tone, Offset(x - gap*.3f, pt.y), Size(gap*.6f, size.height - pt.y), CornerRadius(2.dp.toPx()))
                } else {
                    previous?.let { drawLine(tone, it, pt, 2.dp.toPx()) }
                    drawCircle(tone, 2.dp.toPx(), pt)
                }
                previous = pt
            }
        }
    }
}

@Composable
fun SignalRow(tile: Tile, title: String, subtitle: String, point: Point?, series: Series, open: (Tile) -> Unit) {
    val glyph = when (tile) {
        Tile.STEPS, Tile.DISTANCE -> Glyph.STEPS
        Tile.ASLEEP_V2, Tile.MAIN_SPAN_V2, Tile.LEGACY_SLEEP -> Glyph.SLEEP
        Tile.RESTING_HEART_RATE, Tile.HEART_RATE -> Glyph.HEART
        else -> Glyph.PULSE
    }
    HorizontalDivider()
    BoxWithConstraints(Modifier.fillMaxWidth().clickable { open(tile) }.padding(vertical = 16.dp)) {
        val roomy = maxWidth / LocalDensity.current.fontScale >= 350.dp
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(glyph, tile.tone())
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = muted, style = MaterialTheme.typography.bodySmall)
                if (!roomy) Text(point.display(tile), fontFamily = numerals, fontSize = 24.sp)
            }
            if (roomy && point != null && point.display(tile).length <= 10) {
                Sparkline(tile, series)
                Spacer(Modifier.width(12.dp))
            }
            if (roomy) Text(point.display(tile), fontFamily = numerals, fontSize = 22.sp)
            GlyphIcon(Glyph.NEXT, muted)
        }
    }
}

@Composable
fun HorizonHome(data: Snapshots, now: Instant, energyLabel: String = "Zepp", open: (Tile) -> Unit) {
    val zone = ZoneId.systemDefault()
    val model = data.horizon(now, zone)
    val sleep = model.focus == Focus.SLEEP
    val recap = model.focus == Focus.RECAP
    val main = model.session
    val spans = main?.reading
    val movement = dailyTiles.associateWith { tile ->
        data[tile]?.takeIf { it.second == "COMPLETE" }?.first?.today(now, zone)
    }.filterValues { it != null }
    val lead = if (Tile.STEPS in movement) Tile.STEPS else movement.keys.firstOrNull() ?: Tile.STEPS
    val hero = if (!sleep) lead else if (model.asleep != null) Tile.ASLEEP_V2 else Tile.MAIN_SPAN_V2
    val value = if (!sleep) movement[lead] ?: model.steps else model.asleep ?: spans
    val date = if (sleep) main?.date else now.atZone(zone).toLocalDate()
    val color = if (sleep) ice else if (recap) lilac else lime
    val stamp = data[hero]?.first?.imported
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(when (model.focus) {
                Focus.SLEEP -> "Good morning."
                Focus.MOVEMENT -> "Keep moving."
                Focus.RECAP -> "Your day, so far."
            }, fontFamily = numerals, fontSize = 34.sp)
        }
        Surface(Modifier.fillMaxWidth().clickable(enabled = value != null) { open(hero) },
            color = Color(0xff1b2029), shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xff303741))) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (sleep) "Main sleep" else if (hero == Tile.STEPS) "Steps today" else titles.getValue(hero),
                Modifier.weight(1f), color = color, style = MaterialTheme.typography.titleMedium)
            Text(date?.format(DateTimeFormatter.ofPattern("d MMM")) ?: "", color = muted, style = MaterialTheme.typography.bodySmall)
        }
        if (value != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(value.display(hero), Modifier.weight(1f), fontFamily = numerals,
                    fontSize = if (hero in activityTiles || LocalDensity.current.fontScale > 1.2f) 42.sp else 68.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.8).sp)
                GlyphIcon(Glyph.NEXT, color)
            }
            Text(when {
                sleep && model.asleep != null -> "Recorded asleep  ·  ${spans.display(Tile.MAIN_SPAN_V2)} span"
                sleep -> "Session span  ·  time asleep unavailable"
                hero == Tile.ACTIVE_CALORIES -> "Active energy so far · $energyLabel · imported ${stamp?.let { age(it, now) }}"
                hero == Tile.STEPS -> "Steps so far  ·  imported ${stamp?.let { age(it, now) }}"
                else -> "${titles[hero]} so far · imported ${stamp?.let { age(it, now) }}"
            })
            if (recap && model.yesterday != null)
                Text("Yesterday · full day  ·  ${model.yesterday.display(Tile.STEPS)} steps recorded", color = muted)
            if (data[hero]?.second != "COMPLETE") Text("Earlier import · refresh to update", color = MaterialTheme.colorScheme.error)
        } else {
            Text(if (sleep) "Sleep data unavailable" else "Today’s steps unavailable", style = MaterialTheme.typography.headlineMedium)
            Text(if (data[hero]?.second == "COMPLETE" || hero !in data) "Sync Zepp and refresh history."
                else data.availability(hero).cause.label)
        }
        if (value != null) data[hero]?.first?.let { series ->
            Spacer(Modifier.height(8.dp))
            Text("Seven days · tap to explore", color = muted, style = MaterialTheme.typography.labelSmall)
            Sparkline(hero, series, Modifier.fillMaxWidth().height(44.dp))
        }
        }
        }
    }
    if (!sleep) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            for ((tile, point) in movement) {
                if (tile == lead) continue
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { open(tile) },
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (tile == Tile.ACTIVE_CALORIES) "Active energy\n$energyLabel" else titles.getValue(tile), Modifier.weight(1f), color = muted)
                    Spacer(Modifier.width(12.dp))
                    Text(point.display(tile), Modifier.weight(1.3f), color = tile.tone(),
                        fontFamily = numerals, fontSize = 21.sp)
                    GlyphIcon(Glyph.NEXT, muted)
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Your signals", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text("ZEPP", style = MaterialTheme.typography.labelSmall, color = muted, letterSpacing = 1.sp)
        }
        fun note(tile: Tile, normal: String) = if (data[tile]?.second == "COMPLETE") normal else "Earlier data · see Trends"
        if (!sleep && spans != null) {
            val tile = if (model.asleep != null) Tile.ASLEEP_V2 else Tile.MAIN_SPAN_V2
            SignalRow(tile, if (model.asleep != null) "Recorded sleep" else "Sleep span",
                note(tile, main.date.format(dayFormat)), model.asleep ?: spans, data.getValue(tile).first!!, open)
        }
        model.median?.let {
            val tile = Tile.SESSION_HRV_V2
            SignalRow(tile, "Session HRV", "Main sleep median", it, data.getValue(tile).first!!, open)
        }
        val resting = Tile.RESTING_HEART_RATE
        data[resting]?.first?.let { series ->
            series.days.lastOrNull { it != null && !it.missing }?.let {
                SignalRow(resting, "Resting HR", note(resting, age(it.at, now)), it, series, open)
            }
        }
        if (sleep && model.steps != null) {
            val series = data.getValue(Tile.STEPS).first!!
            SignalRow(Tile.STEPS, "Steps today", note(Tile.STEPS, "Imported ${age(series.imported, now)}"), model.steps, series, open)
        }
        if (data.selectableMetrics().isEmpty() && data.isNotEmpty())
            Text("See Trends for missing metrics and access details.", color = muted)
    }
}
