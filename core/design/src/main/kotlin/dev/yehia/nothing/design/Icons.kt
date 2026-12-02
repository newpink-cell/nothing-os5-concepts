package dev.yehia.nothing.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A small icon set drawn on a 24 unit grid: thin strokes and dots, like the Nothing icon pack. */
enum class NGlyph {
    Overview, Activity, Budgets, Plus, More, Heart, Moon, Trends, Today,
    Close, Back, Search, Check, Backspace, Drop,
    Edit, Trash, Repeat, Bell, ChevronLeft, ChevronRight, Share,
}

@Composable
fun NIcon(
    glyph: NGlyph,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = NothingTheme.palette.text,
) {
    Canvas(modifier.size(size)) { drawNIcon(glyph, color) }
}

fun DrawScope.drawNIcon(glyph: NGlyph, color: Color) {
    val u = size.minDimension / 24f
    val stroke = Stroke(width = 1.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun o(x: Float, y: Float) = Offset(x * u, y * u)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(color, o(x1, y1), o(x2, y2), strokeWidth = 1.6f * u, cap = StrokeCap.Round)
    fun dot(x: Float, y: Float, r: Float) = drawCircle(color, r * u, o(x, y))
    fun ringOfDots(n: Int, radius: Float, r: Float) {
        for (i in 0 until n) {
            val a = (-90.0 + 360.0 * i / n) * PI / 180.0
            dot(12f + radius * cos(a).toFloat(), 12f + radius * sin(a).toFloat(), r)
        }
    }
    fun poly(vararg pts: Float, close: Boolean = false) {
        val path = Path()
        path.moveTo(pts[0] * u, pts[1] * u)
        var i = 2
        while (i < pts.size) {
            path.lineTo(pts[i] * u, pts[i + 1] * u)
            i += 2
        }
        if (close) path.close()
        drawPath(path, color, style = stroke)
    }

    when (glyph) {
        NGlyph.Overview -> {
            dot(8f, 8f, 2.6f); dot(16f, 8f, 2.6f); dot(8f, 16f, 2.6f); dot(16f, 16f, 2.6f)
        }
        NGlyph.Activity -> {
            dot(5f, 7f, 1.5f); dot(5f, 12f, 1.5f); dot(5f, 17f, 1.5f)
            line(9.5f, 7f, 19f, 7f); line(9.5f, 12f, 19f, 12f); line(9.5f, 17f, 15f, 17f)
        }
        NGlyph.Budgets -> ringOfDots(10, 7.5f, 1.5f)
        NGlyph.Plus -> {
            line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f)
        }
        NGlyph.More -> {
            dot(6f, 12f, 1.8f); dot(12f, 12f, 1.8f); dot(18f, 12f, 1.8f)
        }
        NGlyph.Heart -> {
            val p = Path().apply {
                moveTo(12f * u, 19.5f * u)
                cubicTo(6f * u, 15.2f * u, 3.5f * u, 12.4f * u, 3.5f * u, 9.2f * u)
                cubicTo(3.5f * u, 6.6f * u, 5.5f * u, 4.6f * u, 8f * u, 4.6f * u)
                cubicTo(9.7f * u, 4.6f * u, 11.1f * u, 5.5f * u, 12f * u, 6.9f * u)
                cubicTo(12.9f * u, 5.5f * u, 14.3f * u, 4.6f * u, 16f * u, 4.6f * u)
                cubicTo(18.5f * u, 4.6f * u, 20.5f * u, 6.6f * u, 20.5f * u, 9.2f * u)
                cubicTo(20.5f * u, 12.4f * u, 18f * u, 15.2f * u, 12f * u, 19.5f * u)
                close()
            }
            drawPath(p, color, style = stroke)
        }
        NGlyph.Moon -> {
            val a = Path().apply { addOval(Rect(o(4.5f, 4.5f), o(19.5f, 19.5f))) }
            val b = Path().apply { addOval(Rect(o(9.5f, 1.5f), o(22.5f, 14.5f))) }
            val crescent = Path.combine(PathOperation.Difference, a, b)
            drawPath(crescent, color, style = stroke)
        }
        NGlyph.Trends -> {
            dot(6f, 18.5f, 1.6f); dot(6f, 14.5f, 1.6f)
            dot(12f, 18.5f, 1.6f); dot(12f, 14.5f, 1.6f); dot(12f, 10.5f, 1.6f); dot(12f, 6.5f, 1.6f)
            dot(18f, 18.5f, 1.6f); dot(18f, 14.5f, 1.6f); dot(18f, 10.5f, 1.6f)
        }
        NGlyph.Today -> {
            ringOfDots(12, 8f, 1.3f)
            dot(12f, 12f, 2.4f)
        }
        NGlyph.Close -> {
            line(6.5f, 6.5f, 17.5f, 17.5f); line(17.5f, 6.5f, 6.5f, 17.5f)
        }
        NGlyph.Back -> {
            line(19f, 12f, 5.5f, 12f)
            poly(11f, 6f, 5f, 12f, 11f, 18f)
        }
        NGlyph.Search -> {
            drawCircle(color, 6f * u, o(10.5f, 10.5f), style = stroke)
            line(15f, 15f, 20f, 20f)
        }
        NGlyph.Check -> poly(5f, 12.5f, 10f, 17.5f, 19f, 7f)
        NGlyph.Backspace -> {
            poly(9f, 6f, 20f, 6f, 20f, 18f, 9f, 18f, 3.5f, 12f, close = true)
            line(12f, 9.5f, 16.5f, 14.5f); line(16.5f, 9.5f, 12f, 14.5f)
        }
        NGlyph.Edit -> {
            poly(5f, 19f, 5.5f, 15f, 15.5f, 5f, 19f, 8.5f, 9f, 18.5f, close = true)
            line(13.5f, 7f, 17f, 10.5f)
        }
        NGlyph.Trash -> {
            line(4.5f, 7f, 19.5f, 7f)
            poly(9.5f, 7f, 9.5f, 4.5f, 14.5f, 4.5f, 14.5f, 7f)
            poly(6.5f, 7f, 7.5f, 19.5f, 16.5f, 19.5f, 17.5f, 7f)
            line(10.5f, 10.5f, 10.5f, 16f); line(13.5f, 10.5f, 13.5f, 16f)
        }
        NGlyph.Repeat -> {
            poly(4.5f, 11f, 4.5f, 8f, 18f, 8f)
            poly(15f, 5f, 18f, 8f, 15f, 11f)
            poly(19.5f, 13f, 19.5f, 16f, 6f, 16f)
            poly(9f, 19f, 6f, 16f, 9f, 13f)
        }
        NGlyph.Bell -> {
            poly(6f, 16.5f, 6f, 11f, 7f, 7.5f, 9.5f, 5.5f, 12f, 5f, 14.5f, 5.5f, 17f, 7.5f, 18f, 11f, 18f, 16.5f, close = true)
            line(4.5f, 16.5f, 19.5f, 16.5f)
            dot(12f, 19.5f, 1.6f)
        }
        NGlyph.ChevronLeft -> poly(14.5f, 5.5f, 8f, 12f, 14.5f, 18.5f)
        NGlyph.ChevronRight -> poly(9.5f, 5.5f, 16f, 12f, 9.5f, 18.5f)
        NGlyph.Share -> {
            line(12f, 4.5f, 12f, 15f)
            poly(8f, 8.5f, 12f, 4.5f, 16f, 8.5f)
            poly(5.5f, 12.5f, 5.5f, 19.5f, 18.5f, 19.5f, 18.5f, 12.5f)
        }
        NGlyph.Drop -> {
            val p = Path().apply {
                moveTo(12f * u, 3.5f * u)
                cubicTo(15.5f * u, 8f * u, 18.5f * u, 11.5f * u, 18.5f * u, 14.5f * u)
                cubicTo(18.5f * u, 18.1f * u, 15.6f * u, 20.5f * u, 12f * u, 20.5f * u)
                cubicTo(8.4f * u, 20.5f * u, 5.5f * u, 18.1f * u, 5.5f * u, 14.5f * u)
                cubicTo(5.5f * u, 11.5f * u, 8.5f * u, 8f * u, 12f * u, 3.5f * u)
                close()
            }
            drawPath(p, color, style = stroke)
        }
    }
}
