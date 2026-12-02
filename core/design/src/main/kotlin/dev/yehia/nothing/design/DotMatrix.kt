package dev.yehia.nothing.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A 5x7 dot-matrix face. Nothing OS 5.0 keeps dot-matrix for "character moments",
 * so this is only used for hero numbers, never for running text.
 * The same table drives the Figma file and the launcher icons.
 */
object DotFont {
    const val ROWS = 7

    private val glyphs: Map<Char, Array<String>> = mapOf(
        '0' to arrayOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."),
        '1' to arrayOf("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."),
        '2' to arrayOf(".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"),
        '3' to arrayOf(".###.", "#...#", "....#", "..##.", "....#", "#...#", ".###."),
        '4' to arrayOf("...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."),
        '5' to arrayOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###."),
        '6' to arrayOf("..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###."),
        '7' to arrayOf("#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."),
        '8' to arrayOf(".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."),
        '9' to arrayOf(".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."),
        '£' to arrayOf("..##.", ".#..#", ".#...", "####.", ".#...", ".#...", "#####"),
        '€' to arrayOf("..###", ".#...", "####.", ".#...", "####.", ".#...", "..###"),
        '$' to arrayOf("..#..", ".####", "#.#..", ".###.", "..#.#", "####.", "..#.."),
        ',' to arrayOf(".", ".", ".", ".", ".", "#", "#"),
        '.' to arrayOf(".", ".", ".", ".", ".", ".", "#"),
        ':' to arrayOf(".", ".", "#", ".", "#", ".", "."),
        '-' to arrayOf("...", "...", "...", "###", "...", "...", "..."),
        '+' to arrayOf(".....", "..#..", "..#..", "#####", "..#..", "..#..", "....."),
        '/' to arrayOf("....#", "....#", "...#.", "..#..", ".#...", "#....", "#...."),
        '%' to arrayOf("##..#", "##..#", "...#.", "..#..", ".#...", "#..##", "#..##"),
        ' ' to arrayOf("..", "..", "..", "..", "..", "..", ".."),
        'A' to arrayOf(".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"),
        'B' to arrayOf("####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."),
        'C' to arrayOf(".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."),
        'D' to arrayOf("####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."),
        'E' to arrayOf("#####", "#....", "#....", "####.", "#....", "#....", "#####"),
        'F' to arrayOf("#####", "#....", "#....", "####.", "#....", "#....", "#...."),
        'G' to arrayOf(".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".####"),
        'H' to arrayOf("#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"),
        'I' to arrayOf(".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###."),
        'J' to arrayOf("..###", "...#.", "...#.", "...#.", "...#.", "#..#.", ".##.."),
        'K' to arrayOf("#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"),
        'L' to arrayOf("#....", "#....", "#....", "#....", "#....", "#....", "#####"),
        'M' to arrayOf("#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"),
        'N' to arrayOf("#...#", "#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#"),
        'O' to arrayOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."),
        'P' to arrayOf("####.", "#...#", "#...#", "####.", "#....", "#....", "#...."),
        'Q' to arrayOf(".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"),
        'R' to arrayOf("####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"),
        'S' to arrayOf(".####", "#....", "#....", ".###.", "....#", "....#", "####."),
        'T' to arrayOf("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."),
        'U' to arrayOf("#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."),
        'V' to arrayOf("#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."),
        'W' to arrayOf("#...#", "#...#", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#."),
        'X' to arrayOf("#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"),
        'Y' to arrayOf("#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."),
        'Z' to arrayOf("#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"),
    )

    fun glyph(c: Char): Array<String> = glyphs[c.uppercaseChar()] ?: glyphs.getValue(' ')

    /** True when every character of [text] has a glyph, so it can be drawn in dot-matrix. */
    fun supports(text: String): Boolean = text.all { glyphs.containsKey(it.uppercaseChar()) }

    fun widthInCells(text: String): Int =
        if (text.isEmpty()) 0 else text.sumOf { glyph(it)[0].length } + (text.length - 1)

    /** Lit cells as a row-major boolean grid of size ROWS x widthInCells(text). */
    fun grid(text: String): Array<BooleanArray> {
        val cols = widthInCells(text)
        val out = Array(ROWS) { BooleanArray(cols) }
        var x0 = 0
        text.forEach { ch ->
            val g = glyph(ch)
            val w = g[0].length
            for (r in 0 until ROWS) {
                for (c in 0 until w) {
                    if (g[r][c] == '#') out[r][x0 + c] = true
                }
            }
            x0 += w + 1
        }
        return out
    }
}

/**
 * Renders [text] as round LED dots. When [offColor] is set the unlit cells are drawn too,
 * which gives the Glyph Matrix "panel" look.
 */
@Composable
fun DotText(
    text: String,
    modifier: Modifier = Modifier,
    pitch: Dp = 6.dp,
    color: Color = NothingTheme.palette.text,
    offColor: Color? = null,
    dotScale: Float = 0.8f,
) {
    val grid = remember(text) { DotFont.grid(text) }
    val cols = if (grid.isEmpty()) 0 else grid[0].size
    Canvas(modifier.size(pitch * cols, pitch * DotFont.ROWS)) {
        val p = pitch.toPx()
        val r = p * dotScale / 2f
        for (row in 0 until DotFont.ROWS) {
            for (col in 0 until cols) {
                val lit = grid[row][col]
                val c = if (lit) color else (offColor ?: continue)
                drawCircle(c, r, Offset(col * p + p / 2f, row * p + p / 2f))
            }
        }
    }
}

/** Same renderer for plain android.graphics canvases (home screen widgets). */
fun android.graphics.Canvas.drawDotText(
    text: String,
    left: Float,
    top: Float,
    pitch: Float,
    on: android.graphics.Paint,
    off: android.graphics.Paint? = null,
    dotScale: Float = 0.8f,
) {
    val grid = DotFont.grid(text)
    val cols = if (grid.isEmpty()) 0 else grid[0].size
    val r = pitch * dotScale / 2f
    for (row in 0 until DotFont.ROWS) {
        for (col in 0 until cols) {
            val paint = if (grid[row][col]) on else (off ?: continue)
            drawCircle(left + col * pitch + pitch / 2f, top + row * pitch + pitch / 2f, r, paint)
        }
    }
}
