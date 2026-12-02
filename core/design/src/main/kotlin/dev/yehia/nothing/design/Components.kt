package dev.yehia.nothing.design

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.Locale

// ---------------------------------------------------------------- text

@Composable
fun NText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = NothingTheme.palette.text,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign? = null,
) {
    val s = if (textAlign != null) style.copy(color = color, textAlign = textAlign) else style.copy(color = color)
    BasicText(text = text, modifier = modifier, style = s, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** Uppercase mono label: the voice of every Nothing instrument. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = NothingTheme.palette.text2) {
    NText(text.uppercase(Locale.UK), NothingTheme.type.label, modifier, color, maxLines = 1)
}

object Fmt {
    fun int(n: Int): String = String.format(Locale.UK, "%,d", n)
    fun int(n: Long): String = String.format(Locale.UK, "%,d", n)
    fun pounds(v: Double): String = "£" + String.format(Locale.UK, "%,d", Math.round(v))
    fun poundsExact(v: Double): String = "£" + String.format(Locale.UK, "%,.2f", v)
    fun pence(v: Double): String = String.format(Locale.UK, ".%02d", Math.round(v * 100) % 100)
}

// ---------------------------------------------------------------- interaction

/** Click with a small press-scale instead of a ripple. */
fun Modifier.pressable(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

// ---------------------------------------------------------------- layout

@Composable
fun ScreenColumn(
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp)
            .navigationBarsPadding()
            .padding(bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
fun ScreenHeader(
    title: String,
    meta: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            NText(title, NothingTheme.type.title)
            Spacer(Modifier.height(6.dp))
            Label(meta, color = NothingTheme.palette.text3)
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun CircleButton(
    glyph: NGlyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    filled: Boolean = false,
    accent: Boolean = false,
) {
    val p = NothingTheme.palette
    val bg = when {
        accent -> Modifier.background(p.accent, CircleShape)
        filled -> Modifier.background(p.inverse, CircleShape)
        else -> Modifier.lucentCard(CircleShape)
    }
    val fg = when {
        accent -> p.onAccent
        filled -> p.onInverse
        else -> p.text
    }
    Box(
        modifier.size(size).clip(CircleShape).then(bg).pressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        NIcon(glyph, size = size * 0.5f, color = fg)
    }
}

@Composable
fun LucentCardColumn(
    modifier: Modifier = Modifier,
    padding: Dp = 20.dp,
    spacing: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().lucentCard().padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

@Composable
fun CardHeader(label: String, modifier: Modifier = Modifier, value: String? = null, valueColor: Color = NothingTheme.palette.text2) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Label(label, Modifier.weight(1f))
        if (value != null) Label(value, color = valueColor)
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(NothingTheme.palette.hairline))
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = NothingTheme.palette
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .height(36.dp)
            .clip(shape)
            .then(if (selected) Modifier.background(p.inverse) else Modifier.border(1.dp, p.hairline, shape))
            .pressable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Label(text, color = if (selected) p.onInverse else p.text2)
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    enabled: Boolean = true,
) {
    val p = NothingTheme.palette
    val bg = if (accent) p.accent else p.inverse
    val fg = if (accent) p.onAccent else p.onInverse
    Box(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) bg else p.surfaceHigh)
            .pressable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        NText(text, NothingTheme.type.headline, color = if (enabled) fg else p.text3)
    }
}

/** A single dot-matrix character inside a Lucent circle. Used as a category or metric badge. */
@Composable
fun GlyphBadge(char: Char, modifier: Modifier = Modifier, size: Dp = 40.dp, accent: Boolean = false) {
    val p = NothingTheme.palette
    Box(
        modifier.size(size).clip(CircleShape).then(
            if (accent) Modifier.background(p.accent) else Modifier.lucentCard(CircleShape),
        ),
        contentAlignment = Alignment.Center,
    ) {
        DotText(char.toString(), pitch = size * 0.06f, color = if (accent) p.onAccent else p.text, dotScale = 0.86f)
    }
}

// ---------------------------------------------------------------- navigation

data class NavItem(val label: String, val glyph: NGlyph)

@Composable
fun NavPill(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = NothingTheme.palette
    Row(
        modifier
            .height(64.dp)
            .lucentGlass(RoundedCornerShape(32.dp))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        items.forEachIndexed { i, item ->
            val sel = i == selected
            Row(
                Modifier
                    .animateContentSize()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (sel) p.inverse else Color.Transparent)
                    .pressable { onSelect(i) }
                    .padding(horizontal = if (sel) 16.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NIcon(item.glyph, size = 22.dp, color = if (sel) p.onInverse else p.text2)
                if (sel) {
                    Spacer(Modifier.width(8.dp))
                    Label(item.label, color = p.onInverse)
                }
            }
        }
    }
}

/**
 * App frame: soft Lucent backdrop, scrolling content as the blur source, and a floating
 * glass navigation row. [overlay] is for sheets, which also get the glass material.
 */
@Composable
fun ConceptScaffold(
    nav: @Composable RowScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    val haze = remember { HazeState() }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            LucentBackdrop()
            content()
        }
        CompositionLocalProvider(LocalHazeState provides haze) {
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                content = nav,
            )
            overlay()
        }
    }
}

/** Bottom sheet in the Lucent glass material, with a dimmed scrim. */
@Composable
fun BoxScope.GlassSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(8.dp)
                .lucentGlass(RoundedCornerShape(32.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

/** Shared "Look" settings: classic red or the wallpaper-driven colour engine. */
@Composable
fun ColumnScope.LookSettings(
    appName: String,
    mode: AccentMode,
    onMode: (AccentMode) -> Unit,
) {
    val p = NothingTheme.palette
    Row(verticalAlignment = Alignment.CenterVertically) {
        NText("Look", NothingTheme.type.headline, Modifier.weight(1f))
        Label("Nothing OS 5.0", color = p.text3)
    }
    Label("Accent")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Nothing red", mode == AccentMode.Classic, { onMode(AccentMode.Classic) })
        Chip("Wallpaper", mode == AccentMode.Wallpaper, { onMode(AccentMode.Wallpaper) })
    }
    NText(
        "Wallpaper pulls the accent from your current wallpaper, like the 5.0 colour engine. " +
            "Light and dark follow the system.",
        NothingTheme.type.bodySmall,
        color = p.text2,
    )
}

/** Footer for settings sheets. */
@Composable
fun AboutNote(appName: String) {
    NText(
        "$appName is a Nothing OS 5.0 concept by Yehia Seyam. Not affiliated with Nothing Technology. " +
            "Your data stays on this phone.",
        NothingTheme.type.bodySmall,
        color = NothingTheme.palette.text3,
    )
}
