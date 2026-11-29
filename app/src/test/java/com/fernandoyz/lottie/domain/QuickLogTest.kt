package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.domain.model.Mood
import com.fernandoyz.lottie.domain.model.Symptom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** DAILY_LOG §10.2. Synthetic data only; never real user data. */
class QuickLogTest {

    private fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2026, month, dayOfMonth)
    private val today = day(7, 10)

    // Past cycle 01/06 - 28/06: menstrual 01-05, follicular 06-14, ovulation 15, luteal 16-28.
    // Current cycle from 29/06; 10/07 is follicular.
    private val records = listOf(MenstruationRecord(1, day(6, 1), day(6, 5)), MenstruationRecord(2, day(6, 29), day(7, 2)))
    private val estimate = PeriodEstimation.estimate(records, manualCycleLengthDays = null, today = today)

    private val logs = listOf(
        DailyLog(day(6, 7), symptoms = setOf(Symptom.Cramps)),
        DailyLog(day(6, 10), symptoms = setOf(Symptom.Cramps), moods = setOf(Mood.Happy)),
        DailyLog(day(6, 12), moods = setOf(Mood.Happy, Mood.Calm)),
        DailyLog(day(6, 20), symptoms = setOf(Symptom.Acne)), // luteal
        DailyLog(day(6, 25), symptoms = setOf(Symptom.Fatigue)), // luteal
        DailyLog(day(7, 5), symptoms = setOf(Symptom.Headache)), // follicular of the current cycle
    ).associateBy { it.date }

    private fun suggest(date: LocalDate, logs: Map<LocalDate, DailyLog> = this.logs, visible: List<LogCategory> = LogLayout.DEFAULT.visible) =
        QuickLog.suggest(date, logs, records, estimate, visible, today)

    @Test
    fun `the same phase of earlier cycles comes first and ties go to the most recent`() {
        val quick = suggest(today)

        assertEquals(listOf(Mood.Happy, Symptom.Cramps, Mood.Calm), quick.options)
        assertTrue(quick.byPhase)
    }

    @Test
    fun `without logs in that phase the last 90 days are used, up to four`() {
        // 01/07 is menstrual; the June menstruation has no logs.
        val quick = suggest(day(7, 1))

        assertEquals(listOf(Mood.Happy, Symptom.Cramps, Symptom.Fatigue, Symptom.Acne), quick.options)
        assertFalse(quick.byPhase)
    }

    @Test
    fun `days older than 90 days are not used`() {
        assertEquals(emptyList<Any>(), suggest(day(7, 1), mapOf(day(3, 1) to DailyLog(day(3, 1), symptoms = setOf(Symptom.Acne)))).options)
    }

    @Test
    fun `only visible categories are suggested`() {
        assertEquals(listOf(Symptom.Cramps), suggest(today, visible = LogLayout.DEFAULT.hide(LogCategory.Mood).visible).options)
    }

    @Test
    fun `without history there is nothing to suggest`() {
        assertEquals(emptyList<Any>(), suggest(today, emptyMap()).options)
    }
}
