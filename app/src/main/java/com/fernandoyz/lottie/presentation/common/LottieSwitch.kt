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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R

/**
 * Lottie's own switch: a rounded track that fills with a rose-to-mauve gradient when on, and a white
 * thumb that slides with a light spring, stretches while pressed and shows a small heart when on.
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
    val thumbWidth by animateDpAsState(if (pressed) THUMB + 6.dp else THUMB, label = "switch press")
    val offTrack by animateColorAsState(if (checked) colors.primary else colors.surfaceVariant, label = "switch track")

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
                .background(offTrack, CircleShape)
                // The gradient fades in over the plain track as the thumb travels.
                .background(Brush.horizontalGradient(listOf(colors.primary, colors.secondary)), CircleShape, alpha = position)
                .border(1.dp, colors.outlineVariant.copy(alpha = 1f - position), CircleShape),
        ) {
            // Stretched while pressed, toward the side it will move to.
            val travel = TRACK_WIDTH - PADDING * 2 - thumbWidth
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(x = PADDING + travel * position, y = PADDING)
                    .width(thumbWidth)
                    .height(THUMB)
                    .shadow(2.dp, CircleShape)
                    .background(colors.surfaceContainerLowest, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_switch_heart),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(12.dp).scale(position).alpha(position),
                )
            }
        }
    }
}

private val TRACK_WIDTH = 52.dp
private val TRACK_HEIGHT = 30.dp
private val PADDING = 3.dp
private val THUMB = 24.dp
