package com.example.admin.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val AdminObsidian = Color(0xFF040A18)
val AdminNavy = Color(0xFF0A1429)
val AdminCard = Color(0xFF0E1B36)
val AdminCardBorder = Color(0xFF1E3561)
val AdminInputBg = Color(0xFF071022)
val AdminBlueStart = Color(0xFF38A8FF)
val AdminBlue = Color(0xFF1A73FF)
val AdminBlueEnd = Color(0xFF0B53D6)
val AdminGold = Color(0xFFFFD54F)
val AdminAmber = Color(0xFFF59E0B)
val AdminOnline = Color(0xFF22C55E)
val AdminDanger = Color(0xFFF43F5E)
val AdminDangerSoft = Color(0x2EF43F5E)
val AdminText = Color(0xFFF3F7FF)
val AdminTextMuted = Color(0xFF93A7CC)

private val AdminDarkScheme = darkColorScheme(
    primary = AdminBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF102A57),
    onPrimaryContainer = Color(0xFF9FD0FF),
    secondary = AdminGold,
    onSecondary = AdminObsidian,
    secondaryContainer = Color(0xFF332609),
    onSecondaryContainer = AdminGold,
    tertiary = AdminOnline,
    background = AdminObsidian,
    onBackground = AdminText,
    surface = AdminNavy,
    onSurface = AdminText,
    surfaceVariant = AdminCard,
    onSurfaceVariant = AdminTextMuted,
    outline = AdminCardBorder,
    outlineVariant = Color(0xFF16284A),
    error = AdminDanger,
    onError = Color.White,
    errorContainer = Color(0xFF3B111C),
    onErrorContainer = Color(0xFFFFB3C0),
)

private val AdminTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

@Composable
fun BerryAdminTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AdminDarkScheme,
        typography = AdminTypography,
        content = content,
    )
}
