package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = ForgeBg,
    primaryContainer = Color(0xFF332606),
    onPrimaryContainer = GoldPrimary,
    secondary = MintEmerald,
    onSecondary = ForgeBg,
    secondaryContainer = MintSoft,
    onSecondaryContainer = MintEmerald,
    tertiary = MintEmerald,
    onTertiary = ForgeBg,
    error = CrimsonAlert,
    onError = Color.White,
    background = ForgeBg,
    onBackground = CreamText,
    surface = ForgeSurface,
    onSurface = CreamText,
    surfaceVariant = ForgeSurfaceHigh,
    onSurfaceVariant = SandTextMuted,
    outline = ForgeBorder
)

private val LightColorScheme = lightColorScheme(
    primary = GoldDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF0C7),
    onPrimaryContainer = Color(0xFF5C3D00),
    secondary = Color(0xFF15803D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCFCE7),
    onSecondaryContainer = Color(0xFF14532D),
    tertiary = Color(0xFF15803D),
    onTertiary = Color.White,
    error = Color(0xFFDC2626),
    onError = Color.White,
    background = ParchmentBg,
    onBackground = EspressoText,
    surface = ParchmentSurface,
    onSurface = EspressoText,
    surfaceVariant = ParchmentSurfaceHigh,
    onSurfaceVariant = EspressoMuted,
    outline = Color(0xFFD6CCBA)
)

// Distinct chamfered / cut-corner geometry
val CutSmall = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 2.dp, bottomStart = 2.dp)
val CutMedium = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp, topEnd = 3.dp, bottomStart = 3.dp)
val CutLarge = CutCornerShape(topStart = 18.dp, bottomEnd = 18.dp, topEnd = 4.dp, bottomStart = 4.dp)

private val AppShapes = Shapes(
    small = CutSmall,
    medium = CutMedium,
    large = CutLarge
)

@Composable
fun TapSightTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
