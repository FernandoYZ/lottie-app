package com.fernandoyz.lottie.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Lottie ships a single light theme: no dark mode and no dynamic (wallpaper) colors,
// so the brand palette looks the same on every phone.
// Secondary is the follicular phase and tertiary the fertile window, so phase colours follow the theme.
private val LottieColorScheme = lightColorScheme(
    primary = Rose,
    onPrimary = OnRose,
    primaryContainer = RosePastel,
    onPrimaryContainer = OnRosePastel,
    inversePrimary = RoseLight,
    secondary = DustyRose,
    onSecondary = OnDustyRose,
    secondaryContainer = DustyRosePastel,
    onSecondaryContainer = OnDustyRosePastel,
    tertiary = Teal,
    onTertiary = OnTeal,
    tertiaryContainer = TealPastel,
    onTertiaryContainer = OnTealPastel,
    background = Background,
    onBackground = OnBackground,
    surface = Background,
    onSurface = OnBackground,
    surfaceVariant = ContainerHigh,
    onSurfaceVariant = SecondaryText,
    // No tonal tint: elevated surfaces stay neutral instead of turning pink.
    surfaceTint = Color.Transparent,
    surfaceBright = SurfaceLow,
    surfaceDim = SurfaceDim,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = Container,
    surfaceContainerHigh = SurfaceWhite,
    surfaceContainerHighest = ContainerHigh,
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
