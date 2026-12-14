package com.fernandoyz.lottie.presentation.common

import androidx.compose.ui.graphics.Color
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp

/**
 * Lottie's own switch, in the iOS style (ios-controls): a pill track, light grey when off and solid rose
 * when on, and a round white thumb with a soft shadow that keeps its size. The thumb slides with a light
 * spring and, like iOS 26, widens into a pill while pressed.
 * With [onCheckedChange] null it only draws, and the row around it carries the toggle (as Material's
 * Switch with a null callback).
 */
@Composable
fun LottieSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val spring = spring<Float>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
    val position by animateFloatAsState(if (checked) 1f else 0f, spring, label = "switch thumb")
    val stretch by animateDpAsState(if (pressed) STRETCH else 0.dp, label = "switch press")
    val track by animateColorAsState(if (checked) colors.primary else colors.surfaceDim, label = "switch track")

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .toggleable(checked, interaction, indication = null, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
                } else {
                    Modifier
                },
            )
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        Box(
            modifier = Modifier
                .width(TRACK_WIDTH)
                .height(TRACK_HEIGHT)
                .background(track, CircleShape),
        ) {
            // The thumb keeps its size and stretches toward the middle while pressed.
            val size = THUMB
            val width = size + stretch
            val center = lerp(TRACK_HEIGHT / 2, TRACK_WIDTH - TRACK_HEIGHT / 2, position)
            Box(
                modifier = Modifier
                    .offset(x = center - size / 2 - stretch * position, y = (TRACK_HEIGHT - size) / 2)
                    .width(width)
                    .height(size)
                    .shadow(3.dp, CircleShape)
                    .background(Color.White, CircleShape),
            )
        }
    }
}

private val TRACK_WIDTH = 52.dp
private val TRACK_HEIGHT = 32.dp
private val THUMB = 28.dp
private val STRETCH = 8.dp
