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
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold),
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 17.sp),
    bodyMedium = TextStyle(fontSize = 15.sp),
    labelLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold),
)

@Composable
fun IronFrogTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
