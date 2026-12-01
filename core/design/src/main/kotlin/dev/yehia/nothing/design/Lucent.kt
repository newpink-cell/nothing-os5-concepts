package dev.yehia.nothing.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/*
 * Lucent: Nothing OS 5.0's translucent, frosted material.
 *  - lucentGlass: real backdrop blur, for chrome that floats over scrolling content
 *    (navigation pill, sheets).
 *  - lucentCard: translucent fill + hairline, for cards that sit on the soft backdrop.
 */

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

val CardShape = RoundedCornerShape(26.dp)
val TileShape = RoundedCornerShape(22.dp)

@Composable
fun Modifier.lucentGlass(shape: Shape = RoundedCornerShape(32.dp)): Modifier {
    val p = NothingTheme.palette
    val haze = LocalHazeState.current
    val clipped = this.clip(shape)
    val blurred = if (haze != null) {
        clipped.hazeEffect(
            state = haze,
            style = HazeStyle(
                backgroundColor = p.background,
                tints = listOf(
                    HazeTint(if (p.isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.6f)),
                ),
                blurRadius = 24.dp,
                noiseFactor = 0.05f,
            ),
        )
    } else {
        clipped.background(p.surfaceHigh)
    }
    return blurred.border(1.dp, p.lucentStroke, shape)
}

@Composable
fun Modifier.lucentCard(shape: Shape = CardShape): Modifier {
    val p = NothingTheme.palette
    return this
        .clip(shape)
        .background(p.lucentFill)
        .border(1.dp, p.lucentStroke, shape)
}

/**
 * The soft field the Lucent surfaces sit on: a faint accent glow (which follows the
 * wallpaper colour when that mode is on) and a neutral glow for depth.
 */
@Composable
fun LucentBackdrop(modifier: Modifier = Modifier.fillMaxSize()) {
    val p = NothingTheme.palette
    Canvas(modifier.background(p.background)) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.radialGradient(
                colors = listOf(p.accent.copy(alpha = if (p.isDark) 0.24f else 0.12f), Color.Transparent),
                center = Offset(w * 0.95f, h * 0.04f),
                radius = w * 0.9f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(p.text.copy(alpha = if (p.isDark) 0.07f else 0.04f), Color.Transparent),
                center = Offset(w * 0.0f, h * 0.45f),
                radius = w * 0.95f,
            ),
        )
    }
}
