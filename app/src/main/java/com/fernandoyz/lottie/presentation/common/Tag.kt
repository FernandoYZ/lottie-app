package com.fernandoyz.lottie.presentation.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** A short read-only label, like a chip that is not a button (settings-day-detail S2). */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier) {
    // ios-controls: a soft grey capsule, like the unchosen chips, so it reads as information, not a button.
    Surface(shape = RoundedCornerShape(percent = 50), color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
