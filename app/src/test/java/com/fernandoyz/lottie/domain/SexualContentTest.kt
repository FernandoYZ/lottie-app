package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.domain.model.Mood
import com.fernandoyz.lottie.domain.model.SexActivity
import com.fernandoyz.lottie.domain.model.SexDrive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** SECURITY §5: "Ocultar contenido sexual" hides, never deletes. Synthetic data only. */
class SexualContentTest {

    private val day = LocalDate.of(2026, 6, 2)

    @Test
    fun `a day without sexual content keeps everything else`() {
        val log = DailyLog(day, moods = setOf(Mood.Calm), sex = setOf(SexActivity.Protected), sexDrive = SexDrive.High, note = "nota")

        assertEquals(DailyLog(day, moods = setOf(Mood.Calm), note = "nota"), log.withoutSexualContent())
    }

    @Test
    fun `the cycle summary can leave a category out of the most logged`() {
        val records = listOf(MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5)))
        val today = LocalDate.of(2026, 6, 10)
        val estimate = PeriodEstimation.estimate(records, null, today)
        val cycle = CycleHistory.cycles(records, estimate, today).single()
        val logs = mapOf(day to DailyLog(day, moods = setOf(Mood.Calm), sex = setOf(SexActivity.Protected, SexActivity.Orgasm)))

        val summary = CycleSummaryStats.summarize(cycle, SummaryRange.WholeCycle, records, estimate, logs, today, hidden = setOf(LogCategory.Sex))

        assertEquals(listOf<Pair<Any, Int>>(Mood.Calm to 1), summary.topOptions)
    }
}
