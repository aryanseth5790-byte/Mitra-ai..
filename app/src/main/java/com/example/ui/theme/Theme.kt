package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MitraDarkColorScheme = darkColorScheme(
    primary = SaffronPrimary,
    onPrimary = OnSaffronPrimary,
    primaryContainer = SaffronContainer,
    onPrimaryContainer = OnSaffronContainer,
    secondary = TealSecondary,
    onSecondary = OnTealSecondary,
    secondaryContainer = TealContainer,
    onSecondaryContainer = OnTealContainer,
    tertiary = AmberTertiary,
    onTertiary = OnAmberTertiary,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    background = ObsidianBg,
    onBackground = InkPrimary,
    surface = ObsidianBg,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianContainerHigh,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianContainerLowest,
    surfaceContainerLow = ObsidianContainerLow,
    surfaceContainer = ObsidianContainer,
    surfaceContainerHigh = ObsidianContainerHigh,
    surfaceContainerHighest = ObsidianContainerHighest,
    outline = BorderStrong,
    outlineVariant = BorderSubtle,
    error = ErrorBright,
    onError = OnErrorBright,
    errorContainer = ErrorCardBg,
    onErrorContainer = OnErrorCard
)

val MitraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MitraAiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MitraDarkColorScheme,
        typography = MitraTypography,
        shapes = MitraShapes,
        content = content
    )
}
