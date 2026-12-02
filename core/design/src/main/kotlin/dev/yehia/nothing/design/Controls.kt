package dev.yehia.nothing.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale

// ---------------------------------------------------------------- amount entry

/** Applies one keypad key ("0".."9", ".", "<") to a typed amount string. */
fun typeAmountKey(current: String, key: String, maxWhole: Int = 7, decimals: Int = 2): String = when (key) {
    "<" -> current.dropLast(1)
    "." -> when {
        decimals == 0 || current.contains('.') -> current
        current.isEmpty() -> "0."
        else -> "$current."
    }
    else -> {
        val dot = current.indexOf('.')
        when {
            dot >= 0 && current.length - dot > decimals -> current
            dot < 0 && current.length >= maxWhole -> current
            current == "0" -> key
            else -> current + key
        }
    }
}

/** "12345.5" becomes "12,345.5" for display while typing. */
fun groupTyped(raw: String): String {
    if (raw.isEmpty()) return "0"
    val parts = raw.split('.')
    val whole = parts[0].toLongOrNull()?.let { String.format(Locale.UK, "%,d", it) } ?: "0"
    return if (raw.contains('.')) "$whole.${parts.getOrElse(1) { "" }}" else whole
}

/** A 4x3 mono keypad on Lucent keys. */
@Composable
fun Keypad(onKey: (String) -> Unit, modifier: Modifier = Modifier, showDot: Boolean = true) {
    val t = NothingTheme.type
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", if (showDot) "." else "", "0", "<")
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(52.dp)
                            .then(if (k.isEmpty()) Modifier else Modifier.lucentCard(RoundedCornerShape(18.dp)).pressable { onKey(k) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (k) {
                            "" -> Unit
                            "<" -> NIcon(NGlyph.Backspace, size = 22.dp)
                            else -> NText(k, t.valueLarge)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- small controls

/** Nothing-style switch: a hairline pill with a dot that fills when on. */
@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val p = NothingTheme.palette
    val x by animateDpAsState(if (checked) 22.dp else 4.dp, label = "toggle")
    val bg by animateColorAsState(if (checked) p.inverse else Color.Transparent, label = "toggleBg")
    Box(
        modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, if (checked) p.inverse else p.hairline, RoundedCornerShape(50))
            .pressable { onChange(!checked) },
    ) {
        Box(
            Modifier
                .offset(x = x, y = 4.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) p.onInverse else p.text3),
        )
    }
}

/** Minus / value / plus. */
@Composable
fun Stepper(
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CircleButton(NGlyph.ChevronLeft, onMinus, size = 36.dp)
        NText(value, NothingTheme.type.value, Modifier.padding(horizontal = 12.dp))
        CircleButton(NGlyph.ChevronRight, onPlus, size = 36.dp)
    }
}

/** Two or three options in one pill. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = NothingTheme.palette
    Row(
        modifier
            .height(40.dp)
            .lucentCard(RoundedCornerShape(50))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) p.inverse else Color.Transparent)
                    .pressable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Label(o, color = if (on) p.onInverse else p.text2)
            }
        }
    }
}

/** A settings line: title, optional subtitle, trailing slot. */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = NothingTheme.palette
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            NText(title, NothingTheme.type.body)
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                NText(subtitle, NothingTheme.type.bodySmall, color = p.text3)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** Card shown when there is no data yet. */
@Composable
fun EmptyCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
    secondary: String? = null,
    onSecondary: () -> Unit = {},
) {
    val p = NothingTheme.palette
    LucentCardColumn(modifier) {
        DotText("--", pitch = 4.dp, color = p.text3)
        NText(title, NothingTheme.type.headline)
        NText(body, NothingTheme.type.bodySmall, color = p.text2)
        if (action != null || secondary != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (action != null) Chip(action, true, onAction)
                if (secondary != null) Chip(secondary, false, onSecondary)
            }
        }
    }
}

/** Floating glass pill with a message and one action, used for undo. */
@Composable
fun UndoBar(message: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    val p = NothingTheme.palette
    Row(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .lucentGlass(RoundedCornerShape(26.dp))
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NText(message, NothingTheme.type.bodySmall, Modifier.weight(1f), maxLines = 1)
        Label(action, Modifier.pressable(onClick = onAction).padding(8.dp), color = p.accent)
    }
}

/** Dots placed at explicit slots (for sparse series such as heart rate). */
@Composable
fun DotPlotPoints(
    points: List<Pair<Int, Float>>,
    slots: Int,
    min: Float,
    max: Float,
    modifier: Modifier = Modifier,
    guides: List<Float> = emptyList(),
    color: Color = NothingTheme.palette.text,
    guideColor: Color = NothingTheme.palette.hairline,
    lastColor: Color = NothingTheme.palette.accent,
    dotRadius: Dp = 1.8.dp,
) {
    Canvas(modifier) {
        val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
        fun y(v: Float) = size.height - (v.coerceIn(min, max) - min) / (max - min) * size.height
        guides.forEach { g ->
            drawLine(guideColor, Offset(0f, y(g)), Offset(size.width, y(g)), strokeWidth = 1.dp.toPx(), pathEffect = dash)
        }
        if (points.isEmpty()) return@Canvas
        val step = if (slots > 1) size.width / (slots - 1) else 0f
        val r = dotRadius.toPx()
        val lastSlot = points.maxOf { it.first }
        points.forEach { (slot, v) ->
            val last = slot == lastSlot
            drawCircle(if (last) lastColor else color, if (last) r * 1.8f else r, Offset(slot * step, y(v)))
        }
    }
}
