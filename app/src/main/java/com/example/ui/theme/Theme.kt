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
import com.example.data.local.ThemeMode

@Immutable
data class ForgeStatusColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val running: Color,
    val runningContainer: Color,
    val onRunningContainer: Color,
    val queued: Color,
    val queuedContainer: Color,
    val onQueuedContainer: Color,
    val failed: Color,
    val failedContainer: Color,
    val onFailedContainer: Color,
    val borderSubtle: Color
)

private val DarkStatusColors = ForgeStatusColors(
    success = ForgeEmeraldDark,
    successContainer = ForgeEmeraldContainerDark,
    onSuccessContainer = ForgeOnEmeraldContainerDark,
    running = ForgeCyanDark,
    runningContainer = ForgeCyanContainerDark,
    onRunningContainer = ForgeOnCyanContainerDark,
    queued = ForgeAmberDark,
    queuedContainer = ForgeAmberContainerDark,
    onQueuedContainer = ForgeOnAmberContainerDark,
    failed = ForgeRedDark,
    failedContainer = ForgeRedContainerDark,
    onFailedContainer = ForgeOnRedContainerDark,
    borderSubtle = DarkOutline
)

private val LightStatusColors = ForgeStatusColors(
    success = ForgeEmeraldLight,
    successContainer = ForgeEmeraldContainerLight,
    onSuccessContainer = ForgeOnEmeraldContainerLight,
    running = ForgeCyanLight,
    runningContainer = ForgeCyanContainerLight,
    onRunningContainer = ForgeOnCyanContainerLight,
    queued = ForgeAmberLight,
    queuedContainer = ForgeAmberContainerLight,
    onQueuedContainer = ForgeOnAmberContainerLight,
    failed = ForgeRedLight,
    failedContainer = ForgeRedContainerLight,
    onFailedContainer = ForgeOnRedContainerLight,
    borderSubtle = LightOutline
)

val LocalForgeStatusColors = staticCompositionLocalOf { DarkStatusColors }

private val DarkColorScheme = darkColorScheme(
    primary = ForgeEmeraldDark,
    onPrimary = ForgeOnEmeraldDark,
    primaryContainer = ForgeEmeraldContainerDark,
    onPrimaryContainer = ForgeOnEmeraldContainerDark,
    secondary = ForgeCyanDark,
    onSecondary = ForgeOnCyanDark,
    secondaryContainer = ForgeCyanContainerDark,
    onSecondaryContainer = ForgeOnCyanContainerDark,
    tertiary = ForgeAmberDark,
    tertiaryContainer = ForgeAmberContainerDark,
    onTertiaryContainer = ForgeOnAmberContainerDark,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ForgeRedDark,
    onError = ForgeOnRedDark,
    errorContainer = ForgeRedContainerDark,
    onErrorContainer = ForgeOnRedContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = ForgeEmeraldLight,
    onPrimary = ForgeOnEmeraldLight,
    primaryContainer = ForgeEmeraldContainerLight,
    onPrimaryContainer = ForgeOnEmeraldContainerLight,
    secondary = ForgeCyanLight,
    onSecondary = ForgeOnCyanLight,
    secondaryContainer = ForgeCyanContainerLight,
    onSecondaryContainer = ForgeOnCyanContainerLight,
    tertiary = ForgeAmberLight,
    tertiaryContainer = ForgeAmberContainerLight,
    onTertiaryContainer = ForgeOnAmberContainerLight,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightBackground,
    surfaceContainerHigh = LightSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ForgeRedLight,
    onError = ForgeOnRedLight,
    errorContainer = ForgeRedContainerLight,
    onErrorContainer = ForgeOnRedContainerLight
)

val ForgeShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun ForgeApkTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalForgeStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ForgeTypography,
            shapes = ForgeShapes,
            content = content
        )
    }
}
