package com.fernandoyz.lottie.presentation.common

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * floating-nav: the tab bar floats over the tab screens, so each one adds this space at the end of its
 * scrolling content and under its bottom anchored elements (FAB, snackbar) to keep them clear of the bar.
 * Zero outside the tabs.
 */
val LocalNavBarSpace = staticCompositionLocalOf { 0.dp }

/** Height of the floating bar with its top and bottom margins. */
val NavBarSpace = 82.dp
