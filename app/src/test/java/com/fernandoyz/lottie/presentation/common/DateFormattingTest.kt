package com.fernandoyz.lottie.presentation.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** history-tiles: the year only shows when it is not the current one. */
class DateFormattingTest {

    private val today = LocalDate.of(2026, 6, 15)

    @Test
    fun `a date of this year has no year`() = assertEquals("2 nov", formatCompactDate(LocalDate.of(2026, 11, 2), today))

    @Test
    fun `a date of another year keeps it`() = assertEquals("2 nov 2025", formatCompactDate(LocalDate.of(2025, 11, 2), today))
}
