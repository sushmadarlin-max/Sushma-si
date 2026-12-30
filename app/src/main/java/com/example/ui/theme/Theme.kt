package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val SushmaDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = VoidBlack,
    primaryContainer = Color(0xFF003B4E),
    onPrimaryContainer = IceCyan,
    secondary = ElectricBlue,
    onSecondary = VoidBlack,
    secondaryContainer = Color(0xFF092852),
    onSecondaryContainer = Color(0xFFB5DCFF),
    tertiary = ListeningViolet,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF211B52),
    onTertiaryContainer = Color(0xFFD6CEFF),
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = DeepNavy,
    onSurface = TextPrimary,
    surfaceVariant = HudCardSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = HudCardSurface,
    surfaceContainerHighest = HudCardElevated,
    outline = HudBorder,
    outlineVariant = Color(0xFF102847),
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = Color(0xFF47111F),
    onErrorContainer = Color(0xFFFFB8C6)
)

private val SushmaLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4EAFF),
    onPrimaryContainer = Color(0xFF00203D),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDEFF5),
    onSecondaryContainer = Color(0xFF002C33),
    tertiary = Color(0xFF4F46E5),
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightBg,
    surfaceContainer = Color(0xFFE8F1FA),
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFD7E6F5),
    outline = LightBorder,
    outlineVariant = Color(0xFFD6E4F2),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

val SushmaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SushmaAITheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SushmaDarkColorScheme else SushmaLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(darkTheme) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SushmaTypography,
        shapes = SushmaShapes,
        content = content
    )
}
