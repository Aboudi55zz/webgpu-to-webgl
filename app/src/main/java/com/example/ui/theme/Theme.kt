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
data class GpuSemanticColors(
    val ready: Color,
    val readyContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val webGpu: Color,
    val webGpuContainer: Color,
    val cardElevated: Color
)

private val DarkGpuSemanticColors = GpuSemanticColors(
    ready = GpuEmeraldDark,
    readyContainer = GpuEmeraldContainerDark,
    warning = GpuAmberDark,
    warningContainer = GpuAmberContainerDark,
    error = GpuCoralDark,
    errorContainer = GpuCoralContainerDark,
    webGpu = GpuVioletDark,
    webGpuContainer = GpuVioletContainerDark,
    cardElevated = ObsidianSurfaceHigh
)

private val LightGpuSemanticColors = GpuSemanticColors(
    ready = GpuEmeraldLight,
    readyContainer = GpuEmeraldContainerLight,
    warning = GpuAmberLight,
    warningContainer = GpuAmberContainerLight,
    error = GpuCoralLight,
    errorContainer = GpuCoralContainerLight,
    webGpu = GpuVioletLight,
    webGpuContainer = GpuVioletContainerLight,
    cardElevated = DaylightSurfaceHigh
)

val LocalGpuColors = staticCompositionLocalOf { DarkGpuSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = OnCyanContainerDark,
    secondary = SlateTealSecondary,
    onSecondary = Color(0xFF00201C),
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = IndigoTertiary,
    onTertiary = Color(0xFF0A1B47),
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = Color(0xFFDDE5FF),
    background = ObsidianBackground,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF070B10),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2A394E),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = GpuCoralDark,
    onError = Color(0xFF3E0012),
    errorContainer = GpuCoralContainerDark,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val LightColorScheme = lightColorScheme(
    primary = DeepCyanLight,
    onPrimary = OnDeepCyanLight,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = OnCyanContainerLight,
    secondary = TealSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = IndigoTertiaryLight,
    onTertiary = Color.White,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = Color(0xFF142156),
    background = DaylightBackground,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = DaylightSurfaceVariant,
    surfaceContainerHigh = DaylightSurfaceHigh,
    surfaceContainerHighest = Color(0xFFCEDAE8),
    outline = DaylightOutline,
    outlineVariant = DaylightOutlineVariant,
    error = GpuCoralLight,
    onError = Color.White,
    errorContainer = GpuCoralContainerLight,
    onErrorContainer = Color(0xFF4C0519)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GpuBrowserTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val gpuColors = if (darkTheme) DarkGpuSemanticColors else LightGpuSemanticColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalGpuColors provides gpuColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

object GpuTheme {
    val colors: GpuSemanticColors
        @Composable
        get() = LocalGpuColors.current
}
