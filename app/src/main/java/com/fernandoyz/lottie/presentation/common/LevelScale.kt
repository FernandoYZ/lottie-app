package com.fernandoyz.lottie.presentation.common

import androidx.compose.ui.graphics.Color
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.DailyLogEditing

/** Faces for the mood scale, from "Muy bajo" to "Muy bueno". Placeholders for the designer's SVGs. */
val MoodFaces: List<Int> = listOf(R.drawable.ic_mood_1, R.drawable.ic_mood_2, R.drawable.ic_mood_3, R.drawable.ic_mood_4, R.drawable.ic_mood_5)

/**
 * levels-scale: 5 steps from "Muy bajo" to "Muy alto"; only the chosen step is named, next to the title.
 * Tapping the chosen step again clears it. Each step is spoken as "Ánimo: Bueno".
 * With [icons] each step is a face on a pastel disc; without, a dot that grows with the level. The
 * chosen step fills with rose and pops on a spring. [stepColor] is the disc of the other steps: white on
 * the page, grey inside a white card so they stay visible.
 */
@Composable
fun LevelScale(
    @StringRes title: Int,
    labels: Array<String>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    icons: List<Int>? = null,
    stepColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
) {
    val name = stringResource(title)
    // e2e: each step is "<title resource>_<level>", such as "daily_log_mood_level_3".
    val tagPrefix = LocalResources.current.getResourceEntryName(title)
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            AnimatedContent(targetState = selected, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "level name") { level ->
                if (level != null) {
                    Text(text = labels[level - 1], style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            DailyLogEditing.LEVELS.forEach { level ->
                val isSelected = selected == level
                val spoken = stringResource(R.string.daily_log_level_step, name, labels[level - 1])
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(level)
                            },
                        )
                        .semantics { contentDescription = spoken }
                        .testTag(tagPrefix + "_" + level),
                    contentAlignment = Alignment.Center,
                ) {
                    val face = icons?.getOrNull(level - 1)
                    LevelStep(
                        selected = isSelected,
                        size = if (face != null) FACE_SIZE else LEVEL_DOT_BASE + LEVEL_DOT_STEP * level,
                        icon = face,
                        stepColor = stepColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelStep(selected: Boolean, size: Dp, @DrawableRes icon: Int?, stepColor: Color) {
    val colors = MaterialTheme.colorScheme
    val scale by animateFloatAsState(
        if (selected) 1.15f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "level pop",
    )
    val iconTint by animateColorAsState(if (selected) colors.onPrimary else colors.primary.copy(alpha = 0.7f), label = "level icon")
    val fill = if (selected) {
        SolidColor(colors.primary)
    } else {
        SolidColor(stepColor)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size).scale(scale).background(fill, CircleShape),
    ) {
        if (icon != null) Icon(painterResource(icon), contentDescription = null, tint = iconTint, modifier = Modifier.size(size * 0.7f))
    }
}

private val FACE_SIZE = 38.dp
private val LEVEL_DOT_BASE = 14.dp
private val LEVEL_DOT_STEP = 4.dp
