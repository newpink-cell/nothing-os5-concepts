package dev.yehia.nothing.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Micrographics: small, hardware-inspired instruments (tick scales, segment meters,
 * dot columns, dot rings). Nothing OS 5.0 uses this language on the lock screen;
 * these apps use it for every chart so data reads like an instrument panel.
 */

/** Vertical bar segments, like a level meter. [marker] draws a full-height accent bar (pace line). */
@Composable
fun SegmentMeter(
    progress: Float,
    modifier: Modifier = Modifier,
    segments: Int = 48,
    marker: Float? = null,
    height: Dp = 28.dp,
    color: Color = NothingTheme.palette.text,
    offColor: Color = NothingTheme.palette.dotOff,
    overColor: Color = NothingTheme.palette.accent,
    markerColor: Color = NothingTheme.palette.accent,
) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val gapRatio = 0.6f
        val segW = size.width / (segments + (segments - 1) * gapRatio)
        val gap = segW * gapRatio
        val lit = (progress.coerceIn(0f, 1f) * segments).roundToInt()
        val over = progress > 1f
        val barTop = size.height * 0.24f
        for (i in 0 until segments) {
            val x = i * (segW + gap)
            val c = when {
                over -> overColor
                i < lit -> color
                else -> offColor
            }
            drawRoundRect(
                color = c,
                topLeft = Offset(x, barTop),
                size = Size(segW, size.height - barTop),
                cornerRadius = CornerRadius(segW / 2f, segW / 2f),
            )
        }
        if (marker != null) {
            val idx = (marker.coerceIn(0f, 1f) * segments).toInt().coerceAtMost(segments - 1)
            val x = idx * (segW + gap)
            drawRoundRect(
                color = markerColor,
                topLeft = Offset(x, 0f),
                size = Size(segW, size.height),
                cornerRadius = CornerRadius(segW / 2f, segW / 2f),
            )
        }
    }
}

/** Ring of dots, lit clockwise from 12 o'clock. The leading dot is drawn in [headColor]. */
@Composable
fun DotRing(
    progress: Float,
    modifier: Modifier = Modifier,
    dots: Int = 60,
    dotRadius: Dp = 3.dp,
    color: Color = NothingTheme.palette.text,
    offColor: Color = NothingTheme.palette.dotOff,
    headColor: Color? = NothingTheme.palette.accent,
    overColor: Color = NothingTheme.palette.accent,
) {
    Canvas(modifier) {
        val r = dotRadius.toPx()
        val radius = size.minDimension / 2f - r
        val over = progress > 1f
        val lit = (progress.coerceIn(0f, 1f) * dots).roundToInt()
        for (i in 0 until dots) {
            val a = ((-90.0 + 360.0 * i / dots) * PI / 180.0)
            val p = Offset(center.x + radius * cos(a).toFloat(), center.y + radius * sin(a).toFloat())
            val c = when {
                over -> overColor
                headColor != null && lit in 1 until dots && i == lit - 1 -> headColor
                i < lit -> color
                else -> offColor
            }
            drawCircle(c, r, p)
        }
    }
}

/**
 * Columns of stacked dots (a bar chart made of LEDs). [values] are 0..1.
 * Columns from [futureFrom] onwards render as dim, unlit dots.
 */
@Composable
fun DotColumns(
    values: List<Float>,
    modifier: Modifier = Modifier,
    rows: Int = 8,
    highlightIndex: Int? = null,
    futureFrom: Int? = null,
    color: Color = NothingTheme.palette.text,
    offColor: Color = NothingTheme.palette.dotOff,
    highlightColor: Color = NothingTheme.palette.accent,
    dotScale: Float = 0.7f,
) {
    Canvas(modifier) {
        val n = values.size
        if (n == 0) return@Canvas
        val colW = size.width / n
        val rowH = size.height / rows
        val r = min(colW, rowH) * dotScale / 2f
        for (i in 0 until n) {
            val future = futureFrom != null && i >= futureFrom
            val litCount = if (future) 0 else ceil(values[i].coerceIn(0f, 1f) * rows).toInt()
            for (j in 0 until rows) {
                val lit = j < litCount
                val c = when {
                    lit && i == highlightIndex -> highlightColor
                    lit -> color
                    future -> offColor.copy(alpha = offColor.alpha * 0.5f)
                    else -> offColor
                }
                drawCircle(c, r, Offset(i * colW + colW / 2f, size.height - (j * rowH + rowH / 2f)))
            }
        }
    }
}

/** Grid of dots whose brightness encodes a level from 0 to [maxLevel]. levels[row][col]. */
@Composable
fun DotHeatmap(
    levels: List<IntArray>,
    modifier: Modifier = Modifier,
    maxLevel: Int = 4,
    highlight: Pair<Int, Int>? = null,
    color: Color = NothingTheme.palette.text,
    offColor: Color = NothingTheme.palette.dotOff,
    highlightColor: Color = NothingTheme.palette.accent,
) {
    Canvas(modifier) {
        val rows = levels.size
        if (rows == 0) return@Canvas
        val cols = levels[0].size
        val cellW = size.width / cols
        val cellH = size.height / rows
        val r = min(cellW, cellH) * 0.36f
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val lvl = levels[row][col]
                val c = when {
                    highlight != null && highlight.first == row && highlight.second == col -> highlightColor
                    lvl <= 0 -> offColor
                    else -> color.copy(alpha = 0.22f + 0.78f * lvl / maxLevel)
                }
                drawCircle(c, r, Offset(col * cellW + cellW / 2f, row * cellH + cellH / 2f))
            }
        }
    }
}

/** A line chart drawn as individual dots, with dashed guide lines at [guides]. */
@Composable
fun DotPlot(
    values: List<Float>,
    min: Float,
    max: Float,
    modifier: Modifier = Modifier,
    slots: Int = values.size,
    guides: List<Float> = emptyList(),
    color: Color = NothingTheme.palette.text,
    guideColor: Color = NothingTheme.palette.hairline,
    lastColor: Color = NothingTheme.palette.accent,
    dotRadius: Dp = 1.8.dp,
) {
    Canvas(modifier) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
        fun y(v: Float) = size.height - (v - min) / (max - min) * size.height
        guides.forEach { g ->
            drawLine(guideColor, Offset(0f, y(g)), Offset(size.width, y(g)), strokeWidth = 1.dp.toPx(), pathEffect = dash)
        }
        val n = values.size
        if (n == 0) return@Canvas
        val step = if (slots > 1) size.width / (slots - 1) else 0f
        val r = dotRadius.toPx()
        values.forEachIndexed { i, v ->
            val c = if (i == n - 1) lastColor else color
            drawCircle(c, if (i == n - 1) r * 1.8f else r, Offset(i * step, y(v.coerceIn(min, max))))
        }
    }
}

/** Fine tick marks with mono labels spread underneath. */
@Composable
fun TickScale(
    labels: List<String>,
    modifier: Modifier = Modifier,
    ticks: Int = 25,
    color: Color = NothingTheme.palette.text3,
) {
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val majorEvery = if (labels.size > 1) (ticks - 1) / (labels.size - 1) else ticks
            val sw = 1.dp.toPx()
            for (i in 0 until ticks) {
                val x = (sw / 2f) + i * (size.width - sw) / (ticks - 1)
                val major = majorEvery > 0 && i % majorEvery == 0
                drawLine(color, Offset(x, 0f), Offset(x, if (major) size.height else size.height * 0.5f), strokeWidth = sw)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { Label(it, color = color) }
        }
    }
}

/** A horizontal bar split into proportional parts, each with its own colour. */
@Composable
fun SplitBar(
    parts: List<Pair<Float, Color>>,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    gap: Dp = 3.dp,
) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val total = parts.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(0.0001f)
        val g = gap.toPx()
        val usable = size.width - g * (parts.size - 1)
        var x = 0f
        parts.forEach { (v, c) ->
            val w = usable * v / total
            drawRoundRect(c, Offset(x, 0f), Size(w, size.height), CornerRadius(size.height / 2f, size.height / 2f))
            x += w + g
        }
    }
}
