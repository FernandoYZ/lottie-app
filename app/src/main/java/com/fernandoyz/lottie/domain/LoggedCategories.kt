package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.OvulationTest
import com.fernandoyz.lottie.domain.model.PregnancyTest
import com.fernandoyz.lottie.domain.model.SexActivity

/** The order of the discs under a day: what is looked for most goes first, then the order of the daily log. */
private val DISC_ORDER = listOf(LogCategory.Flow, LogCategory.Sex, LogCategory.Mood, LogCategory.Levels, LogCategory.Symptoms)
    .let { first -> first + (LogCategory.entries - first.toSet()) }

/**
 * week-discs: the kinds of entry a day has, in a fixed order. A mood level stands for the moods too, so the
 * mood shows once. Answers that say nothing happened (no sex, test not taken) do not count, and with sexual
 * content hidden, sex is left out.
 */
fun DailyLog.loggedCategories(hideSexualContent: Boolean): List<LogCategory> = DISC_ORDER.filter { category ->
    when (category) {
        LogCategory.Flow -> flow != null || clots
        LogCategory.Sex -> !hideSexualContent && ((sex - SexActivity.None).isNotEmpty() || sexDrive != null)
        LogCategory.Mood -> moods.isNotEmpty() && moodLevel == null
        LogCategory.Levels -> moodLevel != null || energyLevel != null
        LogCategory.Symptoms -> symptoms.isNotEmpty()
        LogCategory.Discharge -> discharge.isNotEmpty()
        LogCategory.Digestion -> digestion.isNotEmpty()
        LogCategory.PregnancyTest -> pregnancyTest != null && pregnancyTest != PregnancyTest.NotTaken
        LogCategory.OvulationTest -> ovulationTest != null && ovulationTest != OvulationTest.NotTaken
        LogCategory.Water -> waterMl > 0
        LogCategory.Weight -> weightTenthsKg != null
        LogCategory.Temperature -> temperatureHundredthsC != null
        LogCategory.Note -> note.isNotBlank() || noteTitle.isNotBlank()
        LogCategory.Contraception -> contraception
    }
}

/** calendar-one-symbol: what the month calendar shows under a day. */
enum class DaySymbol { Heart, Dot }

/**
 * calendar-one-symbol: a single symbol per day, so the month stays quiet. Sex wins over everything else; sex
 * drive alone is not sex, so it is a dot like any other entry. With sexual content hidden there is no heart.
 */
fun DailyLog.daySymbol(hideSexualContent: Boolean): DaySymbol? = when {
    !hideSexualContent && (sex - SexActivity.None).isNotEmpty() -> DaySymbol.Heart
    loggedCategories(hideSexualContent).isNotEmpty() -> DaySymbol.Dot
    else -> null
}
