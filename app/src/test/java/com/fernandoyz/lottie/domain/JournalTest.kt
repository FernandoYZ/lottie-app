package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

/** DAILY_LOG §11. Synthetic data only. */
class JournalTest {

    private fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2026, month, dayOfMonth)

    @Test
    fun `the title takes up to 60 characters and the text up to 2000`() {
        val log = DailyLog(day(6, 1))

        assertEquals(60, DailyLogEditing.withNoteTitle(log, "t".repeat(80)).noteTitle.length)
        assertEquals(2000, DailyLogEditing.withNote(log, "n".repeat(2500)).note.length)
    }

    @Test
    fun `a day with only a title is kept`() {
        assertFalse(DailyLog(day(6, 1), noteTitle = "Hoy").isEmpty)
    }

    @Test
    fun `the cycle summary lists the entries of its range, newest first`() {
        val records = listOf(MenstruationRecord(1, day(6, 1), day(6, 5)), MenstruationRecord(2, day(6, 29), null))
        val today = day(7, 10)
        val estimate = PeriodEstimation.estimate(records, null, today)
        val june = CycleHistory.cycles(records, estimate, today).last()
        val logs = listOf(
            DailyLog(day(6, 3), note = "primera"),
            DailyLog(day(6, 10), noteTitle = "Viaje", note = "segunda"),
            DailyLog(day(6, 12), moodLevel = 3),
            DailyLog(day(7, 1), note = "otro ciclo"),
        ).associateBy { it.date }

        val journal = CycleSummaryStats.summarize(june, SummaryRange.WholeCycle, records, estimate, logs, today).journal

        assertEquals(listOf(JournalEntry(day(6, 10), "Viaje", "segunda"), JournalEntry(day(6, 3), "", "primera")), journal)
    }
}
