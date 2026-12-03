package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class PulseExtendedColors(
    val healthy: Color,
    val healthyContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val subtleBorder: Color,
    val cardElevated: Color
)

private val DarkExtendedColors = PulseExtendedColors(
    healthy = MintTelemetry,
    healthyContainer = MintContainerDark,
    info = SignalCyan,
    infoContainer = SignalCyanContainerDark,
    warning = AmberPulse,
    warningContainer = AmberContainerDark,
    danger = CoralAlert,
    dangerContainer = CoralContainerDark,
    subtleBorder = ObsidianBorder,
    cardElevated = ObsidianSurfaceElevated
)

private val LightExtendedColors = PulseExtendedColors(
    healthy = EmeraldStudio,
    healthyContainer = EmeraldContainerLight,
    info = CyanStudio,
    infoContainer = CyanContainerLight,
    warning = AmberStudio,
    warningContainer = AmberContainerLight,
    danger = CoralStudio,
    dangerContainer = CoralContainerLight,
    subtleBorder = StudioBorder,
    cardElevated = StudioSurfaceElevated
)

val LocalPulseExtendedColors = staticCompositionLocalOf { DarkExtendedColors }

private val PulseDarkColorScheme = darkColorScheme(
    primary = MintTelemetry,
    onPrimary = MintTelemetryDark,
    primaryContainer = MintContainerDark,
    onPrimaryContainer = MintOnContainerDark,
    secondary = SignalCyan,
    onSecondary = SignalCyanDark,
    secondaryContainer = SignalCyanContainerDark,
    onSecondaryContainer = SignalCyanOnContainerDark,
    tertiary = AmberPulse,
    onTertiary = Color(0xFF2B1B00),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberOnContainerDark,
    error = CoralAlert,
    onError = Color(0xFF420612),
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralOnContainerDark,
    background = ObsidianBackground,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = InkMutedDark,
    outline = ObsidianBorder,
    outlineVariant = ObsidianSurfaceHighest
)

private val PulseLightColorScheme = lightColorScheme(
    primary = EmeraldStudio,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldOnContainerLight,
    secondary = CyanStudio,
    onSecondary = Color.White,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = CyanOnContainerLight,
    tertiary = AmberStudio,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = AmberOnContainerLight,
    error = CoralStudio,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = CoralOnContainerLight,
    background = StudioBackground,
    onBackground = InkDark,
    surface = StudioSurface,
    onSurface = InkDark,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = InkMutedLight,
    outline = StudioBorder,
    outlineVariant = StudioSurfaceElevated
)

val PulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PulseCleanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PulseDarkColorScheme else PulseLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalPulseExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PulseTypography,
            shapes = PulseShapes,
            content = content
        )
    }
}

object PulseTheme {
    val extendedColors: PulseExtendedColors
        @Composable get() = LocalPulseExtendedColors.current
}
