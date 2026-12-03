package com.fernandoyz.lottie.presentation.calendar

import androidx.compose.ui.graphics.TransformOrigin
import java.time.DayOfWeek
import java.time.YearMonth

/**
 * Sizes of one year in "Año", in pixels: the year title, the 12dp gaps between the title, the rows and the
 * columns, and the inside of a mini month (padding, month name, gap under it, gap between weeks).
 */
internal data class YearGridMetrics(
    val width: Float,
    val header: Float,
    val gap: Float,
    val padding: Float,
    val title: Float,
    val titleGap: Float,
    val weekGap: Float,
)

/** Where each mini month sits in a year of "Año": three columns, four rows, Monday-first weeks. */
internal object YearGrid {
    const val COLUMNS = 3

    fun leadingBlanks(month: YearMonth): Int = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value

    fun weekRows(month: YearMonth): Int = (leadingBlanks(month) + month.lengthOfMonth() + 6) / 7

    /** Centre of [month]'s mini month, from the top-left corner of its year. */
    fun centre(month: YearMonth, metrics: YearGridMetrics): Pair<Float, Float> = with(metrics) {
        val index = month.monthValue - 1
        val column = index % COLUMNS
        val row = index / COLUMNS
        val columnWidth = (width - gap * (COLUMNS - 1)) / COLUMNS
        val cell = (columnWidth - 2 * padding) / 7
        fun height(m: YearMonth): Float {
            val weeks = weekRows(m)
            return 2 * padding + title + titleGap + weeks * cell + (weeks - 1) * weekGap
        }
        // A row is as tall as its tallest month; the months are aligned to the top of their row.
        val rowsAbove = (0 until row).sumOf { r ->
            (1..COLUMNS).maxOf { c -> height(YearMonth.of(month.year, r * COLUMNS + c)) }.toDouble()
        }.toFloat()
        val x = column * (columnWidth + gap) + columnWidth / 2
        val y = header + gap + rowsAbove + row * gap + height(month) / 2
        x to y
    }

    /** The scale pivot that keeps [month]'s mini month in place when its year starts [yearTop] below the viewport top. */
    fun pivot(month: YearMonth, metrics: YearGridMetrics, yearTop: Float, viewportHeight: Float): TransformOrigin {
        if (metrics.width <= 0f || viewportHeight <= 0f) return TransformOrigin.Center
        val (x, y) = centre(month, metrics)
        return TransformOrigin((x / metrics.width).coerceIn(0f, 1f), ((yearTop + y) / viewportHeight).coerceIn(0f, 1f))
    }
}
