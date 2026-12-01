package com.fernandoyz.lottie.presentation.common

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Bottom bar labels grow up to this scale and stay on one line, so "Calendario" fits a quarter of a phone. */
const val NAV_LABEL_MAX_FONT_SCALE = 1.3f

/**
 * Runs [content] with the system font scale capped at [max], for text inside fixed-size shapes
 * (calendar cells, the home ring, the bottom bar). Below the cap the system density is kept as is,
 * so text never shrinks below its normal size.
 */
@Composable
fun CappedFontScale(max: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val capped = remember(density, max) {
        if (density.fontScale <= max) density else Density(density.density, max)
    }
    CompositionLocalProvider(LocalDensity provides capped, content = content)
}

/** A bottom bar label: one line, words never broken, grows only up to [NAV_LABEL_MAX_FONT_SCALE]. */
@Composable
fun NavBarLabel(text: String, modifier: Modifier = Modifier) {
    CappedFontScale(NAV_LABEL_MAX_FONT_SCALE) {
        Text(text = text, maxLines = 1, softWrap = false, modifier = modifier)
    }
}
