package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class BerryExtendedColors(
    val bubbleOutgoingStart: Color,
    val bubbleOutgoingEnd: Color,
    val bubbleIncoming: Color,
    val onBubbleOutgoing: Color,
    val onBubbleIncoming: Color,
    val onlineDot: Color,
    val neonGlow: Color,
    val neonCyan: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val subtleBorder: Color,
    val unreadBadge: Color,
    val warning: Color,
    val warningContainer: Color,
    val searchBarBg: Color,
    val reactionChipBg: Color,
    val isDark: Boolean,
)

private val LightBerryColors = BerryExtendedColors(
    bubbleOutgoingStart = BerryMessengerStart,
    bubbleOutgoingEnd = BerryMessengerEnd,
    bubbleIncoming = IncomingBubbleLight,
    onBubbleOutgoing = PureWhite,
    onBubbleIncoming = InkNavy,
    onlineDot = EmeraldOnline,
    neonGlow = BerryNeonBlue,
    neonCyan = BerryNeonCyan,
    heroStart = DeepNavy,
    heroEnd = BerryBlue,
    subtleBorder = LightBorder,
    unreadBadge = BerryBlue,
    warning = AmberWarning,
    warningContainer = AmberContainerLight,
    searchBarBg = IceCanvas,
    reactionChipBg = PureWhite,
    isDark = false,
)

private val DarkBerryColors = BerryExtendedColors(
    bubbleOutgoingStart = BerryMessengerStart,
    bubbleOutgoingEnd = Color(0xFF00A8FF),
    bubbleIncoming = IncomingBubbleDark,
    onBubbleOutgoing = PureWhite,
    onBubbleIncoming = InkWhite,
    onlineDot = EmeraldOnline,
    neonGlow = BerryNeonBlue,
    neonCyan = BerryNeonCyan,
    heroStart = DeepNavy,
    heroEnd = Color(0xFF0F3D85),
    subtleBorder = DarkBorder,
    unreadBadge = BerryNeonBlue,
    warning = AmberWarning,
    warningContainer = AmberContainerDark,
    searchBarBg = ElevatedNavy,
    reactionChipBg = ElevatedNavy,
    isDark = true,
)

val LocalBerryColors = staticCompositionLocalOf { LightBerryColors }

object BerryTheme {
    val colors: BerryExtendedColors
        @Composable get() = LocalBerryColors.current
}

private val LightColorScheme = lightColorScheme(
    primary = BerryBlue,
    onPrimary = PureWhite,
    primaryContainer = BerryBlueContainerLight,
    onPrimaryContainer = OnBerryBlueContainerLight,
    secondary = BerryMessengerEnd,
    onSecondary = DeepNavy,
    secondaryContainer = Color(0xFFD6F4FF),
    onSecondaryContainer = DeepNavy,
    tertiary = EmeraldOnline,
    onTertiary = PureWhite,
    background = IceCanvas,
    onBackground = InkNavy,
    surface = PureWhite,
    onSurface = InkNavy,
    surfaceVariant = IceSurfaceVariant,
    onSurfaceVariant = InkSlate,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = Color(0xFFF7F9FC),
    surfaceContainer = IceCanvas,
    surfaceContainerHigh = IceSurfaceVariant,
    outline = LightBorder,
    outlineVariant = Color(0xFFE8EDF5),
    error = CrimsonError,
    onError = PureWhite,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColorScheme = darkColorScheme(
    primary = BerryNeonBlue,
    onPrimary = PureWhite,
    primaryContainer = BerryBlueContainerDark,
    onPrimaryContainer = OnBerryBlueContainerDark,
    secondary = BerryNeonCyan,
    onSecondary = DeepNavy,
    secondaryContainer = Color(0xFF0C3B59),
    onSecondaryContainer = Color(0xFFC8F5FF),
    tertiary = EmeraldOnline,
    onTertiary = DeepNavy,
    background = DeepNavy,
    onBackground = InkWhite,
    surface = MidnightNavy,
    onSurface = InkWhite,
    surfaceVariant = ElevatedNavy,
    onSurfaceVariant = InkMutedBlue,
    surfaceContainerLowest = DeepNavy,
    surfaceContainerLow = MidnightNavy,
    surfaceContainer = CardNavy,
    surfaceContainerHigh = ElevatedNavy,
    outline = DarkBorder,
    outlineVariant = Color(0xFF183058),
    error = CrimsonError,
    onError = PureWhite,
    errorContainer = CrimsonContainerDark,
    onErrorContainer = Color(0xFFFECACA),
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkBerryColors else LightBerryColors

    CompositionLocalProvider(LocalBerryColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
