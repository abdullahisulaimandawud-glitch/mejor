package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HausaStudioColorScheme = darkColorScheme(
    primary = ElectricPurple,
    onPrimary = CrispWhite,
    primaryContainer = DeepPurpleContainer,
    onPrimaryContainer = BrightViolet,
    secondary = CyberBlue,
    onSecondary = ObsidianBlack,
    secondaryContainer = DeepBlueContainer,
    onSecondaryContainer = CyberBlue,
    tertiary = NeonMagenta,
    onTertiary = CrispWhite,
    tertiaryContainer = DeepMagentaContainer,
    onTertiaryContainer = NeonMagenta,
    background = ObsidianBlack,
    onBackground = CrispWhite,
    surface = MidnightBlue,
    onSurface = CrispWhite,
    surfaceVariant = DeepIndigoSurface,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLow = MidnightBlue,
    surfaceContainer = DeepIndigoSurface,
    surfaceContainerHigh = ElevatedNavy,
    outline = StudioBorder,
    outlineVariant = DeepIndigoSurface,
    error = CrimsonError,
    onError = CrispWhite,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrispWhite
)

private val HausaStudioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HausaAiStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HausaStudioColorScheme,
        typography = HausaAiTypography,
        shapes = HausaStudioShapes,
        content = content
    )
}
