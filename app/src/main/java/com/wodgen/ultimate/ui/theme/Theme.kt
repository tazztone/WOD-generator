package com.wodgen.ultimate.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.wodgen.ultimate.R
import com.wodgen.ultimate.data.TrainingMode

object WodColors {
    val Canvas = Color(0xFF090B0E)
    val CanvasElevated = Color(0xFF0D1015)
    val Panel = Color(0xFF12161C)
    val PanelHover = Color(0xFF181E26)
    val Line = Color(0x14FFFFFF)
    val LineStrong = Color(0x29FFFFFF)
    val Ink = Color(0xFFF5F7FA)
    val InkMuted = Color(0xFF94A3B8)
    val InkDim = Color(0xFF8294AC)
    val Volt = Color(0xFFD2FF3A)
    val VoltHover = Color(0xFFDEFF6B)
    val VoltSoft = Color(0x1FD2FF3A)
    val VoltBorder = Color(0x59D2FF3A)
    val Strength = Color(0xFFFFB020)
    val StrengthHover = Color(0xFFFFC44D)
    val StrengthSoft = Color(0x1FFFB020)
    val StrengthBorder = Color(0x59FFB020)
    val Rest = Color(0xFF38BDF8)
    val RestSoft = Color(0x2438BDF8)
    val RestBg = Color(0xFF070B10)
    val Amber = Color(0xFFFBBF24)
    val Coral = Color(0xFFFF5B5B)
    val CoralSoft = Color(0x24FF5B5B)
    val CoralBorder = Color(0x61FF5B5B)
    val FigureFar = Color(0xFF5E6F86)
    val FigureJoint = Color(0xFF1A222D)
    val StageFloor = Color(0x38FFFFFF)
    val StageRig = Color(0xFF7B8CA3)
}

@Immutable
data class ModeAccent(
    val primary: Color,
    val hover: Color,
    val soft: Color,
    val border: Color
)

val WodAccent = ModeAccent(
    primary = WodColors.Volt,
    hover = WodColors.VoltHover,
    soft = WodColors.VoltSoft,
    border = WodColors.VoltBorder
)

val StrengthAccent = ModeAccent(
    primary = WodColors.Strength,
    hover = WodColors.StrengthHover,
    soft = WodColors.StrengthSoft,
    border = WodColors.StrengthBorder
)

fun accentForMode(mode: TrainingMode): ModeAccent = when (mode) {
    TrainingMode.STRENGTH -> StrengthAccent
    TrainingMode.WOD -> WodAccent
}

val LocalModeAccent = compositionLocalOf { WodAccent }

val DisplayFont = FontFamily(
    Font(R.font.barlow_condensed, FontWeight.SemiBold),
    Font(R.font.barlow_condensed, FontWeight.Bold),
    Font(R.font.barlow_condensed, FontWeight.ExtraBold)
)

val BodyFont = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val MonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private fun buildDarkColorScheme(accent: ModeAccent) = darkColorScheme(
    primary = accent.primary,
    onPrimary = WodColors.Canvas,
    primaryContainer = accent.soft,
    onPrimaryContainer = accent.primary,
    secondary = WodColors.Rest,
    onSecondary = WodColors.Canvas,
    secondaryContainer = WodColors.RestSoft,
    onSecondaryContainer = WodColors.Rest,
    error = WodColors.Coral,
    onError = WodColors.Canvas,
    errorContainer = WodColors.CoralSoft,
    onErrorContainer = WodColors.Coral,
    background = WodColors.Canvas,
    onBackground = WodColors.Ink,
    surface = WodColors.Panel,
    onSurface = WodColors.Ink,
    surfaceVariant = WodColors.PanelHover,
    onSurfaceVariant = WodColors.InkMuted,
    outline = WodColors.LineStrong,
    outlineVariant = WodColors.Line
)

val WodTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 48.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 38.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 32.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 28.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun WodGenTheme(
    mode: TrainingMode = TrainingMode.WOD,
    content: @Composable () -> Unit
) {
    val target = accentForMode(mode)
    val animSpec = tween<Color>(durationMillis = 220)
    val primary by animateColorAsState(target.primary, animationSpec = animSpec, label = "modePrimary")
    val hover by animateColorAsState(target.hover, animationSpec = animSpec, label = "modeHover")
    val soft by animateColorAsState(target.soft, animationSpec = animSpec, label = "modeSoft")
    val border by animateColorAsState(target.border, animationSpec = animSpec, label = "modeBorder")
    val animatedAccent = ModeAccent(primary = primary, hover = hover, soft = soft, border = border)

    CompositionLocalProvider(LocalModeAccent provides animatedAccent) {
        MaterialTheme(
            colorScheme = buildDarkColorScheme(animatedAccent),
            typography = WodTypography,
            content = content
        )
    }
}
