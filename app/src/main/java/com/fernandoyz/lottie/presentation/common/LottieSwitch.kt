package com.fernandoyz.lottie.presentation.common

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
 * Lottie's own switch, flat and without icons. Off: a neutral track with an outline and a small grey
 * thumb (4.5:1 against white, so the control is visible). On: a solid rose track and a larger white
 * thumb. The thumb slides with a light spring and stretches while pressed.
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
    val track by animateColorAsState(if (checked) colors.primary else colors.surfaceContainer, label = "switch track")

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
                .background(track, CircleShape)
                .border(OUTLINE, colors.outline.copy(alpha = 1f - position), CircleShape),
        ) {
            // The thumb grows from 16 to 24 dp as it travels, and stretches toward its side while pressed.
            val size = lerp(THUMB_OFF, THUMB_ON, position)
            val width = size + stretch
            val center = lerp(TRACK_HEIGHT / 2, TRACK_WIDTH - TRACK_HEIGHT / 2, position)
            Box(
                modifier = Modifier
                    .offset(x = center - size / 2 - stretch * position, y = (TRACK_HEIGHT - size) / 2)
                    .width(width)
                    .height(size)
                    .shadow(2.dp * position, CircleShape)
                    .background(lerp(colors.outline, colors.surfaceContainerLowest, position), CircleShape),
            )
        }
    }
}

private val TRACK_WIDTH = 52.dp
private val TRACK_HEIGHT = 32.dp
private val OUTLINE = 2.dp
private val THUMB_OFF = 16.dp
private val THUMB_ON = 24.dp
private val STRETCH = 6.dp
