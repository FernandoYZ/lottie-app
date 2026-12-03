package com.fernandoyz.lottie.presentation.common

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.Mood
import com.fernandoyz.lottie.domain.model.SexActivity
import com.fernandoyz.lottie.domain.model.Symptom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** The single icon a calendar day shows for what was logged on it. */
class DayLogBadgeTest {
    private val day = LocalDate.of(2026, 6, 10)

    @Test
    fun `an empty day has no badge`() {
        assertNull(DailyLog(day).badge(hideSexualContent = false))
    }

    @Test
    fun `sex alone shows the heart`() {
        assertEquals(DayLogBadge.Sex, DailyLog(day, sex = setOf(SexActivity.Protected)).badge(hideSexualContent = false))
    }

    @Test
    fun `a mood or a mood level alone shows the face`() {
        assertEquals(DayLogBadge.Mood, DailyLog(day, moods = setOf(Mood.Calm)).badge(hideSexualContent = false))
        assertEquals(DayLogBadge.Mood, DailyLog(day, moodLevel = 4).badge(hideSexualContent = false))
    }

    @Test
    fun `anything else alone shows the other badge`() {
        assertEquals(DayLogBadge.Other, DailyLog(day, symptoms = setOf(Symptom.Cramps)).badge(hideSexualContent = false))
    }

    @Test
    fun `two kinds or more show several`() {
        val log = DailyLog(day, moods = setOf(Mood.Calm), symptoms = setOf(Symptom.Cramps))
        assertEquals(DayLogBadge.Several, log.badge(hideSexualContent = false))
    }

    @Test
    fun `with sexual content hidden the heart never shows`() {
        assertEquals(DayLogBadge.Other, DailyLog(day, sex = setOf(SexActivity.Protected)).badge(hideSexualContent = true))
        // Sex and a mood are still two kinds: hiding the heart does not hide that there was more.
        val withMood = DailyLog(day, sex = setOf(SexActivity.Protected), moods = setOf(Mood.Calm))
        assertEquals(DayLogBadge.Several, withMood.badge(hideSexualContent = true))
    }
}
