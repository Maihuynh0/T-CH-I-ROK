package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemeOption

@Immutable
data class RokAccentColors(
    val running: Color,
    val runningContainer: Color,
    val onRunningContainer: Color,
    val swipe: Color,
    val swipeContainer: Color,
    val onSwipeContainer: Color,
    val system: Color,
    val systemContainer: Color,
    val onSystemContainer: Color,
    val longPress: Color,
    val danger: Color,
    val dangerContainer: Color,
    val goldBright: Color,
    val isDark: Boolean,
)

private val DarkAccents = RokAccentColors(
    running = TacticalJade,
    runningContainer = TacticalJadeContainer,
    onRunningContainer = OnTacticalJadeContainer,
    swipe = RoyalSapphire,
    swipeContainer = RoyalSapphireContainer,
    onSwipeContainer = OnRoyalSapphireContainer,
    system = ArcaneViolet,
    systemContainer = ArcaneVioletContainer,
    onSystemContainer = OnArcaneVioletContainer,
    longPress = AmberLongPress,
    danger = CrimsonBanner,
    dangerContainer = CrimsonContainer,
    goldBright = ImperialGoldBright,
    isDark = true,
)

private val LightAccents = RokAccentColors(
    running = JadeLight,
    runningContainer = Color(0xFFD6F5E4),
    onRunningContainer = Color(0xFF0A3D23),
    swipe = SapphireLight,
    swipeContainer = Color(0xFFD8E7FF),
    onSwipeContainer = Color(0xFF0A2A5E),
    system = VioletLight,
    systemContainer = Color(0xFFEADFFF),
    onSystemContainer = Color(0xFF2D1260),
    longPress = Color(0xFFB45309),
    danger = CrimsonLight,
    dangerContainer = Color(0xFFFFDADA),
    goldBright = Color(0xFFA67312),
    isDark = false,
)

val LocalRokAccents = staticCompositionLocalOf { DarkAccents }

private val RokDarkColorScheme = darkColorScheme(
    primary = ImperialGold,
    onPrimary = ImperialGoldDark,
    primaryContainer = ImperialGoldContainer,
    onPrimaryContainer = OnImperialGoldContainer,
    secondary = TacticalBronze,
    onSecondary = Color(0xFF261606),
    secondaryContainer = TacticalBronzeContainer,
    onSecondaryContainer = OnTacticalBronzeContainer,
    tertiary = RoyalSapphire,
    onTertiary = Color(0xFF041C40),
    tertiaryContainer = RoyalSapphireContainer,
    onTertiaryContainer = OnRoyalSapphireContainer,
    background = ObsidianBackground,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceContainer,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = CrimsonBanner,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimsonContainer,
)

private val RokLightColorScheme = lightColorScheme(
    primary = BronzePrimary,
    onPrimary = Color.White,
    primaryContainer = BronzeContainer,
    onPrimaryContainer = OnBronzeContainer,
    secondary = Color(0xFF7B5733),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3DEC7),
    onSecondaryContainer = Color(0xFF2F1D0B),
    tertiary = SapphireLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD8E7FF),
    onTertiaryContainer = Color(0xFF0A2A5E),
    background = ParchmentBackground,
    onBackground = TextPrimaryLight,
    surface = ParchmentSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = ParchmentSurfaceContainer,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = ParchmentSurface,
    surfaceContainerLow = Color(0xFFFBF9F5),
    surfaceContainer = ParchmentSurfaceContainer,
    surfaceContainerHigh = ParchmentSurfaceHigh,
    surfaceContainerHighest = Color(0xFFDBD4C2),
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutlineVariant,
    error = CrimsonLight,
    onError = Color.White,
    errorContainer = Color(0xFFFFDADA),
    onErrorContainer = Color(0xFF410002),
)

val RokShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object RokTheme {
    val accents: RokAccentColors
        @Composable get() = LocalRokAccents.current
}

@Composable
fun RokMacroTheme(
    themeOption: ThemeOption = ThemeOption.DARK,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeOption) {
        ThemeOption.DARK -> true
        ThemeOption.LIGHT -> false
        ThemeOption.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (darkTheme) RokDarkColorScheme else RokLightColorScheme
    val accents = if (darkTheme) DarkAccents else LightAccents

    CompositionLocalProvider(LocalRokAccents provides accents) {
        MaterialTheme(
            colorScheme = colors,
            typography = RokTypography,
            shapes = RokShapes,
            content = content,
        )
    }
}
