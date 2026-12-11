package com.fernandoyz.lottie.presentation.common

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

/**
 * e2e: a dialog is its own window, so it repeats the root's testTagsAsResourceId (MainActivity)
 * for UI Automator to see its test tags as resource ids.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.exposeTestTags(): Modifier = semantics { testTagsAsResourceId = true }
