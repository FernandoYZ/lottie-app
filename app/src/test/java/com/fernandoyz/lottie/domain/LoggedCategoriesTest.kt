package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstrualFlow
import com.fernandoyz.lottie.domain.model.Mood
import com.fernandoyz.lottie.domain.model.OvulationTest
import com.fernandoyz.lottie.domain.model.PregnancyTest
import com.fernandoyz.lottie.domain.model.SexActivity
import com.fernandoyz.lottie.domain.model.SexDrive
import com.fernandoyz.lottie.domain.model.Symptom
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Synthetic dates only; never real user data. */
class LoggedCategoriesTest {

    private val empty = DailyLog(LocalDate.of(2026, 6, 10))
    private fun DailyLog.categories(hideSexualContent: Boolean = false) = loggedCategories(hideSexualContent)

    @Test
    fun `an empty day has none`() {
        assertEquals(emptyList<LogCategory>(), empty.categories())
    }

    @Test
    fun `flow, sex, mood and symptoms go first, in that order`() {
        val log = empty.copy(
            waterMl = 250,
            symptoms = setOf(Symptom.Cramps),
            moodLevel = 4,
            sex = setOf(SexActivity.Protected),
            flow = MenstrualFlow.entries.first(),
        )
        assertEquals(
            listOf(LogCategory.Flow, LogCategory.Sex, LogCategory.Levels, LogCategory.Symptoms, LogCategory.Water),
            log.categories(),
        )
    }

    @Test
    fun `the mood level stands for the moods too`() {
        assertEquals(listOf(LogCategory.Levels), empty.copy(moodLevel = 2, moods = setOf(Mood.Calm)).categories())
        assertEquals(listOf(LogCategory.Mood), empty.copy(moods = setOf(Mood.Calm)).categories())
        assertEquals(listOf(LogCategory.Mood, LogCategory.Levels), empty.copy(moods = setOf(Mood.Calm), energyLevel = 3).categories())
    }

    @Test
    fun `hidden sexual content is left out`() {
        val log = empty.copy(sex = setOf(SexActivity.Protected), sexDrive = SexDrive.High, note = "x")
        assertEquals(listOf(LogCategory.Sex, LogCategory.Note), log.categories())
        assertEquals(listOf(LogCategory.Note), log.categories(hideSexualContent = true))
    }

    @Test
    fun `an answer that says nothing happened has no disc`() {
        val log = empty.copy(sex = setOf(SexActivity.None), pregnancyTest = PregnancyTest.NotTaken, ovulationTest = OvulationTest.NotTaken)
        assertEquals(emptyList<LogCategory>(), log.categories())
        assertEquals(listOf(LogCategory.PregnancyTest), log.copy(pregnancyTest = PregnancyTest.Negative).categories())
    }

    @Test
    fun `every other kind of entry counts`() {
        assertEquals(listOf(LogCategory.Flow), empty.copy(clots = true).categories())
        assertEquals(listOf(LogCategory.Weight), empty.copy(weightTenthsKg = 654).categories())
        assertEquals(listOf(LogCategory.Temperature), empty.copy(temperatureHundredthsC = 3652).categories())
        assertEquals(listOf(LogCategory.Note), empty.copy(noteTitle = "x").categories())
        assertEquals(listOf(LogCategory.Contraception), empty.copy(contraception = true).categories())
    }

    @Test
    fun `the calendar shows one symbol and sex wins`() {
        val log = empty.copy(sex = setOf(SexActivity.Protected), flow = MenstrualFlow.entries.first(), note = "x")
        assertEquals(DaySymbol.Heart, log.daySymbol(hideSexualContent = false))
        assertEquals(DaySymbol.Dot, log.daySymbol(hideSexualContent = true))
        assertEquals(DaySymbol.Dot, empty.copy(note = "x").daySymbol(hideSexualContent = false))
    }

    @Test
    fun `hidden sex, no sex and an empty day have no symbol`() {
        assertEquals(null, empty.daySymbol(hideSexualContent = false))
        assertEquals(null, empty.copy(sex = setOf(SexActivity.None)).daySymbol(hideSexualContent = false))
        assertEquals(null, empty.copy(sex = setOf(SexActivity.Protected)).daySymbol(hideSexualContent = true))
    }

    @Test
    fun `sex drive alone is a dot, never a heart`() {
        val log = empty.copy(sexDrive = SexDrive.High)
        assertEquals(DaySymbol.Dot, log.daySymbol(hideSexualContent = false))
        assertEquals(null, log.daySymbol(hideSexualContent = true))
    }
}
