package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** home-actions S1, S2: the "Menstruación" button for today or a focused past day. Synthetic dates only. */
class MenstruationButtonTest {

    private val today = LocalDate.of(2026, 7, 10)
    private val closed = MenstruationRecord(1, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5))

    private fun button(date: LocalDate, vararg records: MenstruationRecord) =
        MenstruationButton.forDay(date, records.toList(), today, periodLengthDays = 5)

    @Test
    fun `an empty today starts a menstruation filled with the usual length`() {
        assertEquals(MenstruationButton.Start(DayAction.Add(today, today.plusDays(4))), button(today))
    }

    @Test
    fun `a forgotten empty past day starts the menstruation on that day`() {
        val yesterday = today.minusDays(1)
        assertEquals(MenstruationButton.Start(DayAction.Add(yesterday, yesterday.plusDays(4))), button(yesterday, closed))
    }

    @Test
    fun `during an open menstruation today finishes it today`() {
        val open = MenstruationRecord(2, LocalDate.of(2026, 7, 8), null)
        assertEquals(MenstruationButton.Finish(open, today), button(today, open))
    }

    @Test
    fun `a menstruation that already ends today offers to edit it`() {
        val endsToday = MenstruationRecord(2, LocalDate.of(2026, 7, 8), today)
        assertEquals(MenstruationButton.Edit, button(today, endsToday))
    }

    @Test
    fun `a past day inside a menstruation finishes it on that day`() {
        assertEquals(MenstruationButton.Finish(closed, LocalDate.of(2026, 7, 3)), button(LocalDate.of(2026, 7, 3), closed))
    }

    @Test
    fun `the start or the end of a past menstruation offers to edit it`() {
        assertEquals(MenstruationButton.Edit, button(closed.startDate, closed))
        assertEquals(MenstruationButton.Edit, button(closed.endDate!!, closed))
    }

    @Test
    fun `a future day has no menstruation button`() {
        assertNull(button(today.plusDays(1)))
    }
}
