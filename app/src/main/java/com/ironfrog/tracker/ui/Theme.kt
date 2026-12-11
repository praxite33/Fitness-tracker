package com.ironfrog.tracker.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Poison Dart palette: blue frog, orange buttons, deep navy. */
object Frog {
    val Bg = Color(0xFF0A0F1E)
    val Surface = Color(0xFF141C33)
    val Surface2 = Color(0xFF1C2747)
    val Blue = Color(0xFF2F7BFF)
    val BlueLight = Color(0xFFA9C8FF)
    val Orange = Color(0xFFFF8A1F)
    val OnOrange = Color(0xFF1A0E00)
    val Text = Color(0xFFEAF0FF)
    val Muted = Color(0xFF8C98B8)
    val Good = Color(0xFF3DDC97)
    val Bad = Color(0xFFFF5C7A)

    // Depth: the page fades from a blue-navy top to near-black, cards sit a step lighter.
    val BgTop = Color(0xFF0F1A3A)
    val BgBottom = Color(0xFF05080F)
    val CardTop = Color(0xFF18234A)
    val CardBottom = Color(0xFF111934)
    val Edge = Color(0x332F7BFF)
    val HeroTop = Color(0xFF1E4FD8)
    val HeroBottom = Color(0xFF0B1A4A)
    val OrangeHot = Color(0xFFFFA23A)
    val OrangeDeep = Color(0xFFFF6A00)
}

private val scheme = darkColorScheme(
    primary = Frog.Orange,
    onPrimary = Frog.OnOrange,
    secondary = Frog.Blue,
    onSecondary = Color.White,
    tertiary = Frog.BlueLight,
    background = Frog.Bg,
    onBackground = Frog.Text,
    surface = Frog.Surface,
    onSurface = Frog.Text,
    surfaceVariant = Frog.Surface2,
    onSurfaceVariant = Frog.Muted,
    surfaceContainer = Frog.Surface,
    surfaceContainerHigh = Frog.Surface2,
    surfaceContainerHighest = Frog.Surface2,
    outline = Frog.Muted,
    error = Frog.Bad,
)

private val type = Typography(
    displayLarge = TextStyle(fontSize = 56.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp, lineHeight = 58.sp),
    displayMedium = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp, lineHeight = 44.sp),
    headlineLarge = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 17.sp),
    bodyMedium = TextStyle(fontSize = 15.sp),
    labelLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp),
)

@Composable
fun IronFrogTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
