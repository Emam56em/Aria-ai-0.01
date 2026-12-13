package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class AegisExtendedColors(
    val cyanGlow: Color = ArcCyanBright,
    val cyanHairline: Color = HairlineCyanTint,
    val violet: Color = AriaViolet,
    val violetBright: Color = AriaVioletBright,
    val violetContainer: Color = AriaVioletContainer,
    val violetHairline: Color = HairlineVioletTint,
    val neuralBlue: Color = NeuralBlue,
    val gold: Color = StarkGold,
    val goldBright: Color = StarkGoldBright,
    val goldContainer: Color = StarkGoldContainer,
    val goldHairline: Color = HairlineGoldTint,
    val emerald: Color = ReactorEmerald,
    val emeraldContainer: Color = ReactorEmeraldContainer,
    val crimson: Color = ReactorCrimson,
    val crimsonContainer: Color = ReactorCrimsonContainer,
    val deepHull: Color = DeepHull,
    val glassCard: Color = GlassSlate,
    val glassElevated: Color = GlassSlateHigh,
    val mutedText: Color = MutedSlate,
)

val LocalAegisColors = staticCompositionLocalOf { AegisExtendedColors() }

private val AegisDarkColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = ArcCyanDeep,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = OnArcCyanContainer,
    secondary = AriaViolet,
    onSecondary = AriaVioletDeep,
    secondaryContainer = AriaVioletContainer,
    onSecondaryContainer = OnAriaVioletContainer,
    tertiary = ReactorEmerald,
    onTertiary = VoidObsidian,
    tertiaryContainer = ReactorEmeraldContainer,
    onTertiaryContainer = IceWhite,
    error = ReactorCrimson,
    onError = OnReactorCrimson,
    errorContainer = ReactorCrimsonContainer,
    onErrorContainer = IceWhite,
    background = VoidObsidian,
    onBackground = IceWhite,
    surface = DeepHull,
    onSurface = IceWhite,
    surfaceVariant = GlassSlate,
    onSurfaceVariant = CoolMist,
    surfaceContainerLowest = VoidObsidian,
    surfaceContainerLow = DeepHull,
    surfaceContainer = GlassSlate,
    surfaceContainerHigh = GlassSlateHigh,
    surfaceContainerHighest = GlassSlateHighest,
    outline = HairlineSubtle,
    outlineVariant = HairlineSubtle,
)

private val AegisShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

object AegisTheme {
    val extended: AegisExtendedColors
        @Composable get() = LocalAegisColors.current
}

@Composable
fun AegisAiTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalAegisColors provides AegisExtendedColors()) {
        MaterialTheme(
            colorScheme = AegisDarkColorScheme,
            typography = AegisTypography,
            shapes = AegisShapes,
            content = content,
        )
    }
}
