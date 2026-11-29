package com.fernandoyz.lottie.presentation.common

import androidx.compose.runtime.compositionLocalOf

/**
 * "Ocultar contenido sexual" (SECURITY §5) for screens that only show logs: the day detail and the cycle
 * summary. Provided once at the root from the privacy setting.
 */
val LocalHideSexualContent = compositionLocalOf { false }
