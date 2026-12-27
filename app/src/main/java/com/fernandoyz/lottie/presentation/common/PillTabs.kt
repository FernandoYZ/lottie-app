package com.fernandoyz.lottie.presentation.common

import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Two or more tabs on a soft pill track; the selected one sits on a white thumb that slides
 * between them. Each tab is a selectable with the Tab role, so screen readers announce the choice.
 */
@Composable
fun PillTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val position by animateFloatAsState(
        selectedIndex.toFloat(),
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "pill tab thumb",
    )
    BoxWithConstraints(
        modifier = modifier
            .clip(TrackShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(3.dp),
    ) {
        val tabWidth = maxWidth / labels.size
        // The row sets the height (it grows with the font); the thumb only fills it.
        Box(modifier = Modifier.matchParentSize()) {
            Box(
                modifier = Modifier
                    .offset { IntOffset((position * tabWidth.toPx()).roundToInt(), 0) }
                    .width(tabWidth)
                    .fillMaxHeight()
                    .shadow(2.dp, ThumbShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest, ThumbShape),
            )
        }
        Row(modifier = Modifier.fillMaxWidth().selectableGroup()) {
            labels.forEachIndexed { index, label ->
                PillTab(label, index == selectedIndex, onClick = { onSelect(index) }, Modifier.weight(1f))
            }
        }
    }
}
/**
 * [PillTabs] for more words than fit: each tab is as wide as its word and the track scrolls sideways,
 * bringing the selected one to the middle.
 */
@Composable
fun ScrollablePillTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    edgePadding: Dp = 16.dp,
) {
    val scroll = rememberScrollState()
    // Left edge and width of each tab inside the track, known once it is placed.
    val bounds = remember { mutableStateMapOf<Int, Pair<Int, Int>>() }
    val selected = bounds[selectedIndex]
    val edge = with(LocalDensity.current) { edgePadding.roundToPx() }
    LaunchedEffect(selected, scroll.viewportSize, scroll.maxValue) {
        val (left, width) = selected ?: return@LaunchedEffect
        scroll.animateScrollTo((edge + left + width / 2 - scroll.viewportSize / 2).coerceIn(0, scroll.maxValue))
    }
    Box(modifier = modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = edgePadding)) {
        Box(modifier = Modifier.clip(TrackShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(3.dp)) {
            Box(modifier = Modifier.matchParentSize()) {
                // Composed only when its place is known, so it never slides in from the edge.
                selected?.let { (left, width) -> SlidingThumb(left, width) }
            }
            Row(modifier = Modifier.selectableGroup()) {
                labels.forEachIndexed { index, label ->
                    PillTab(
                        label = label,
                        selected = index == selectedIndex,
                        onClick = { onSelect(index) },
                        modifier = Modifier.onPlaced { bounds[index] = it.positionInParent().x.roundToInt() to it.size.width },
                        contentPadding = 16.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun SlidingThumb(left: Int, width: Int) {
    val slide = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
    val x by animateFloatAsState(left.toFloat(), slide, label = "pill thumb left")
    val w by animateFloatAsState(width.toFloat(), slide, label = "pill thumb width")
    Box(
        modifier = Modifier
            .offset { IntOffset(x.roundToInt(), 0) }
            .width(with(LocalDensity.current) { w.toDp() })
            .fillMaxHeight()
            .shadow(2.dp, ThumbShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, ThumbShape),
    )
}

@Composable
private fun PillTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, contentPadding: Dp = 0.dp) {
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "pill tab label",
    )
    Box(
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(ThumbShape)
            .selectable(
                selected = selected,
                // No grey ripple: the sliding thumb is the feedback.
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

// Capsules, like everything else that is tapped; both, so their curves stay parallel.
private val TrackShape = RoundedCornerShape(percent = 50)
private val ThumbShape = RoundedCornerShape(percent = 50)
