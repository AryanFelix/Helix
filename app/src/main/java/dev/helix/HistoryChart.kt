package dev.helix

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import java.time.Instant
import kotlin.math.*

data class ChartScale(val bottom: Double, val top: Double) {
    fun fraction(value: Double) = ((value - bottom) / (top - bottom)).toFloat().coerceIn(0f, 1f)
}

fun chartScale(values: List<Double>, zeroBased: Boolean, lowerBound: Double? = null, upperBound: Double? = null): ChartScale {
    require(values.isNotEmpty() && values.all { it.isFinite() })
    val low = values.min()
    val high = values.max()
    if (zeroBased) return ChartScale(0.0, maxOf(high * 1.12, 1.0))
    val pad = maxOf((high - low) * .18, abs(high) * .04, .1)
    return ChartScale(maxOf(low - pad, lowerBound ?: Double.NEGATIVE_INFINITY), minOf(high + pad, upperBound ?: Double.POSITIVE_INFINITY))
}

// Adjacent observations only. Neither the line nor its area crosses a missing day.
fun chartRuns(days: List<Point?>): List<List<Int>> {
    val runs = mutableListOf<MutableList<Int>>()
    days.forEachIndexed { i, p ->
        if (p != null && !p.missing) {
            if (i == 0 || days[i - 1] == null || days[i - 1]?.missing == true) runs.add(mutableListOf())
            runs.last().add(i)
        }
    }
    return runs
}

@Composable
fun HistoryChart(series: Series, tile: Tile, selected: Int, select: (Int) -> Unit) {
    val points = series.days
    val values = points.mapNotNull { it?.takeUnless { p -> p.missing }?.value }
    val bar = tile in dailyTiles || tile in setOf(Tile.ASLEEP_V2, Tile.MAIN_SPAN_V2, Tile.LEGACY_SLEEP)
    val scale = chartScale(values.ifEmpty { listOf(0.0) }, bar,
        lowerBound = if (tile == Tile.SKIN) null else 0.0, upperBound = if (tile == Tile.SPO2) 100.0 else null)
    val tone = tile.tone()
    val context = series.context(tile, selected)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val missing = muted
    val highlight by androidx.compose.animation.core.animateFloatAsState(selected.toFloat(),
        animationSpec = androidx.compose.animation.core.tween(180), label = "Selected day")
    Row(Modifier.fillMaxWidth().height(180.dp)) {
        Column(Modifier.width(66.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            listOf(scale.top, (scale.top + scale.bottom) / 2, scale.bottom).forEach {
                Text(Point(Instant.EPOCH, it).display(tile), style = MaterialTheme.typography.labelSmall, color = muted)
            }
        }
        Canvas(Modifier.weight(1f).fillMaxHeight()
            .pointerInput(points) { detectTapGestures { position ->
                select((position.x / size.width * points.size).toInt().coerceIn(0, points.lastIndex))
            } }.clearAndSetSemantics { contentDescription = "Dated history chart. Select a date below to inspect." }) {
            val top = 8.dp.toPx()
            val height = size.height - 16.dp.toPx()
            val gap = size.width / points.size
            fun x(i: Int) = (i + .5f) * gap
            fun y(n: Double) = top + height * (1f - scale.fraction(n))
            if (!bar && context.lower != null && context.upper != null) {
                drawRect(tone.copy(alpha = .08f), Offset(0f, y(context.upper)),
                    Size(size.width, max(1.dp.toPx(), y(context.lower) - y(context.upper))))
            }
            for (i in 0..2) {
                val yy = top + height * i / 2
                drawLine(grid, Offset(0f, yy), Offset(size.width, yy), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
            }
            drawRoundRect(tone.copy(alpha = .06f), Offset(highlight * gap, 0f), Size(gap, size.height), CornerRadius(8.dp.toPx()))
            if (!bar) for (run in chartRuns(points)) {
                val path = Path()
                run.forEachIndexed { at, i -> if (at == 0) path.moveTo(x(i), y(points[i]!!.value)) else path.lineTo(x(i), y(points[i]!!.value)) }
                if (run.size > 1) {
                    val area = Path().apply { addPath(path); lineTo(x(run.last()), top + height); lineTo(x(run.first()), top + height); close() }
                    drawPath(area, Brush.verticalGradient(listOf(tone.copy(alpha = .22f), tone.copy(alpha = 0f))))
                    drawPath(path, tone, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            points.forEachIndexed { i, point ->
                if (point == null || point.missing) {
                    drawLine(missing, Offset(x(i) - 3.dp.toPx(), top + height / 2), Offset(x(i) + 3.dp.toPx(), top + height / 2), 1.dp.toPx())
                } else if (bar) {
                    val base = y(0.0)
                    val yy = y(point.value)
                    drawRoundRect(Brush.verticalGradient(listOf(tone, tone.copy(alpha = .32f))),
                        Offset(x(i) - gap * .23f, yy), Size(gap * .46f, max(2.dp.toPx(), base - yy)), CornerRadius(3.dp.toPx()))
                } else {
                    if (selected == i) drawCircle(tone.copy(alpha = .15f), 10.dp.toPx(), Offset(x(i), y(point.value)))
                    drawCircle(tone, if (selected == i) 4.5.dp.toPx() else 3.dp.toPx(), Offset(x(i), y(point.value)))
                }
            }
        }
    }
    if (!bar && context.lower != null) Text("Shaded band · your recent middle range", color = muted, style = MaterialTheme.typography.labelSmall)
    val dateScroll = rememberScrollState()
    var viewport by remember { mutableIntStateOf(0) }
    val dateWidth = with(LocalDensity.current) { 48.dp.roundToPx() }
    LaunchedEffect(selected, viewport, dateScroll.maxValue) {
        dateScroll.animateScrollTo((selected * dateWidth + dateWidth / 2 - viewport / 2).coerceIn(0, dateScroll.maxValue))
    }
    Row(Modifier.fillMaxWidth().onSizeChanged { viewport = it.width }.horizontalScroll(dateScroll)) {
        series.weekDays().forEachIndexed { i, day ->
            val active = selected == i
            Column(Modifier.width(48.dp).heightIn(min = 48.dp)
                .selectable(active, role = Role.RadioButton, onClick = { select(i) })
                .clearAndSetSemantics {
                    contentDescription = "${day.date.format(dayFormat)}, ${day.reading.display(tile)}"
                    this.selected = active
                    onClick { select(i); true }
                }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(day.date.dayOfWeek.name.take(1), style = MaterialTheme.typography.labelSmall, color = muted)
                Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.labelLarge, color = if (active) tone else muted)
            }
        }
    }
}
