package com.fernandoyz.lottie.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// Lottie ships a single light theme: no dark mode and no dynamic (wallpaper) colors,
// so the brand palette looks the same on every phone.
private val LottieColorScheme = lightColorScheme(
    primary = Rose,
    onPrimary = OnRose,
    primaryContainer = RosePastel,
    onPrimaryContainer = OnRosePastel,
    inversePrimary = RoseLight,
    secondary = Mauve,
    onSecondary = OnMauve,
    secondaryContainer = MauvePastel,
    onSecondaryContainer = OnMauvePastel,
    tertiary = Plum,
    onTertiary = OnPlum,
    tertiaryContainer = PlumPastel,
    onTertiaryContainer = OnPlumPastel,
    background = Blush,
    onBackground = OnBlush,
    surface = Blush,
    onSurface = OnBlush,
    surfaceVariant = BlushVariant,
    onSurfaceVariant = OnBlushVariant,
    surfaceTint = Rose,
    surfaceBright = Blush,
    surfaceDim = SurfaceDim,
    surfaceContainerLowest = SurfaceLowest,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceMid,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHighest,
    inverseSurface = InverseSurface,
    inverseOnSurface = InverseOnSurface,
    outline = Outline,
    outlineVariant = OutlineVariant,
)

@Composable
fun LottieTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LottieColorScheme,
        typography = Typography,
        content = content
    )
}
