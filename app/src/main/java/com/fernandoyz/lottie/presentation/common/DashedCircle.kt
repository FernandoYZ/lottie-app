package com.fernandoyz.lottie.presentation.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.roundToInt

private val DASH_LENGTH = 6.dp
private const val MIN_DASHES = 6

/** A dashed circle for days that have not happened yet. The dashes are fitted so they close evenly. */
internal fun DrawScope.drawDashedCircle(color: Color, radius: Float, centre: Offset, strokeWidth: Float) {
    val circumference = (2 * PI * radius).toFloat()
    val dashes = (circumference / DASH_LENGTH.toPx()).roundToInt().coerceAtLeast(MIN_DASHES)
    val dash = circumference / dashes
    val effect = PathEffect.dashPathEffect(floatArrayOf(dash * 0.6f, dash * 0.4f))
    drawCircle(color, radius, centre, style = Stroke(strokeWidth, pathEffect = effect))
}

internal fun Modifier.dashedCircle(color: Color, width: Dp): Modifier = drawBehind {
    val stroke = width.toPx()
    drawDashedCircle(color, (size.minDimension - stroke) / 2, center, stroke)
}
