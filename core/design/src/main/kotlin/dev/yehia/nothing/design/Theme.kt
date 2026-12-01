package dev.yehia.nothing.design

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Nothing OS 5.0 inspired tokens.
 *
 * Monochrome first, one accent. The accent is either the classic Nothing red or,
 * following the 5.0 colour engine, a tone pulled from the user's wallpaper.
 */
@Immutable
data class NothingPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val lucentFill: Color,
    val lucentStroke: Color,
    val hairline: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val dotOff: Color,
    val accent: Color,
    val onAccent: Color,
    val inverse: Color,
    val onInverse: Color,
)

object NothingColors {
    val Red = Color(0xFFD71921)

    fun dark(accent: Color = Red) = NothingPalette(
        isDark = true,
        background = Color(0xFF000000),
        surface = Color(0xFF0F0F0F),
        surfaceHigh = Color(0xFF1B1B1B),
        lucentFill = Color.White.copy(alpha = 0.07f),
        lucentStroke = Color.White.copy(alpha = 0.12f),
        hairline = Color.White.copy(alpha = 0.10f),
        text = Color.White,
        text2 = Color.White.copy(alpha = 0.62f),
        text3 = Color.White.copy(alpha = 0.38f),
        dotOff = Color.White.copy(alpha = 0.13f),
        accent = accent,
        onAccent = Color.White,
        inverse = Color.White,
        onInverse = Color.Black,
    )

    fun light(accent: Color = Red) = NothingPalette(
        isDark = false,
        background = Color(0xFFF2F2F2),
        surface = Color(0xFFFFFFFF),
        surfaceHigh = Color(0xFFE6E6E6),
        lucentFill = Color.White.copy(alpha = 0.66f),
        lucentStroke = Color.Black.copy(alpha = 0.08f),
        hairline = Color.Black.copy(alpha = 0.09f),
        text = Color.Black,
        text2 = Color.Black.copy(alpha = 0.60f),
        text3 = Color.Black.copy(alpha = 0.38f),
        dotOff = Color.Black.copy(alpha = 0.10f),
        accent = accent,
        onAccent = Color.White,
        inverse = Color.Black,
        onInverse = Color.White,
    )
}

object NothingFonts {
    val Geist = FontFamily(
        Font(R.font.geist_light, FontWeight.Light),
        Font(R.font.geist_regular, FontWeight.Normal),
        Font(R.font.geist_medium, FontWeight.Medium),
        Font(R.font.geist_semibold, FontWeight.SemiBold),
    )
    val GeistMono = FontFamily(
        Font(R.font.geist_mono_regular, FontWeight.Normal),
        Font(R.font.geist_mono_medium, FontWeight.Medium),
    )
}

@Immutable
data class NothingTypography(
    val display: TextStyle,
    val title: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val bodySmall: TextStyle,
    val label: TextStyle,
    val value: TextStyle,
    val valueLarge: TextStyle,
)

val DefaultTypography = NothingTypography(
    display = TextStyle(
        fontFamily = NothingFonts.Geist,
        fontWeight = FontWeight.Light,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-1).sp,
    ),
    title = TextStyle(
        fontFamily = NothingFonts.Geist,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp,
    ),
    headline = TextStyle(
        fontFamily = NothingFonts.Geist,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    body = TextStyle(
        fontFamily = NothingFonts.Geist,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = NothingFonts.Geist,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    label = TextStyle(
        fontFamily = NothingFonts.GeistMono,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
    ),
    value = TextStyle(
        fontFamily = NothingFonts.GeistMono,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    valueLarge = TextStyle(
        fontFamily = NothingFonts.GeistMono,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.4).sp,
    ),
)

enum class AccentMode { Classic, Wallpaper }

val LocalPalette = staticCompositionLocalOf { NothingColors.dark() }
val LocalTypography = staticCompositionLocalOf { DefaultTypography }

/** Resolves the accent colour for a mode. Wallpaper mode reads Android's system palette (API 31+). */
fun resolveAccent(context: Context, mode: AccentMode, dark: Boolean): Color = when (mode) {
    AccentMode.Classic -> NothingColors.Red
    AccentMode.Wallpaper -> Color(
        context.getColor(
            if (dark) android.R.color.system_accent1_300 else android.R.color.system_accent1_600,
        ),
    )
}

@Composable
fun NothingTheme(
    accentMode: AccentMode = AccentMode.Classic,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val accent = resolveAccent(context, accentMode, darkTheme)
    val palette = if (darkTheme) NothingColors.dark(accent) else NothingColors.light(accent)
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalTypography provides DefaultTypography,
        content = content,
    )
}

object NothingTheme {
    val palette: NothingPalette
        @Composable @ReadOnlyComposable get() = LocalPalette.current
    val type: NothingTypography
        @Composable @ReadOnlyComposable get() = LocalTypography.current
}
