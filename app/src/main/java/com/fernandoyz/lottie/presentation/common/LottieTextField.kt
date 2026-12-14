package com.fernandoyz.lottie.presentation.common

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * ios-controls: text fields are a soft grey rounded box with no outline or underline, like iOS. The label
 * stays inside the box; focus shows only the rose cursor and label, an error turns the label and the
 * supporting text red.
 */
val LottieFieldShape = RoundedCornerShape(12.dp)

@Composable
fun lottieFieldColors(): TextFieldColors {
    val colors = MaterialTheme.colorScheme
    val fill = colors.surfaceContainerHighest
    return TextFieldDefaults.colors(
        focusedContainerColor = fill,
        unfocusedContainerColor = fill,
        disabledContainerColor = fill.copy(alpha = 0.5f),
        errorContainerColor = fill,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
        focusedLabelColor = colors.primary,
        unfocusedLabelColor = colors.onSurfaceVariant,
    )
}
