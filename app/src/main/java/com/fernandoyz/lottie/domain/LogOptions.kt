package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.Digestion
import com.fernandoyz.lottie.domain.model.Discharge
import com.fernandoyz.lottie.domain.model.MenstrualFlow
import com.fernandoyz.lottie.domain.model.Mood
import com.fernandoyz.lottie.domain.model.OvulationTest
import com.fernandoyz.lottie.domain.model.PregnancyTest
import com.fernandoyz.lottie.domain.model.SexActivity
import com.fernandoyz.lottie.domain.model.SexDrive
import com.fernandoyz.lottie.domain.model.Symptom

/**
 * Every chip of the log as one value (DAILY_LOG §4, §8): an option enum or [ExtraOption.Clots].
 * Shared by the cycle summary, the search and the quick log so all of them mark the same thing.
 */
object LogOptions {

    /** Chips of [category] in the log screen order; empty for the cards without chips. */
    fun of(category: LogCategory): List<Any> = when (category) {
        LogCategory.Flow -> MenstrualFlow.entries + ExtraOption.Clots
        LogCategory.Mood -> Mood.entries
        LogCategory.Symptoms -> Symptom.entries
        LogCategory.Discharge -> Discharge.entries
        LogCategory.Digestion -> Digestion.entries
        LogCategory.Sex -> SexActivity.entries + SexDrive.entries
        LogCategory.PregnancyTest -> PregnancyTest.entries
        LogCategory.OvulationTest -> OvulationTest.entries
        LogCategory.Levels, LogCategory.Water, LogCategory.Weight, LogCategory.Temperature, LogCategory.Note,
        LogCategory.Contraception -> emptyList()
    }

    fun categoryOf(option: Any): LogCategory = when (option) {
        is MenstrualFlow, ExtraOption.Clots -> LogCategory.Flow
        is Mood -> LogCategory.Mood
        is Symptom -> LogCategory.Symptoms
        is Discharge -> LogCategory.Discharge
        is Digestion -> LogCategory.Digestion
        is SexActivity, is SexDrive -> LogCategory.Sex
        is PregnancyTest -> LogCategory.PregnancyTest
        is OvulationTest -> LogCategory.OvulationTest
        else -> error("Not a log option: $option")
    }

    /** Marked options of one day, in the log screen order. Levels are charted, not ranked. */
    fun marked(log: DailyLog): List<Any> = buildList {
        log.flow?.let(::add)
        if (log.clots) add(ExtraOption.Clots)
        addAll(log.moods.sortedBy { it.ordinal })
        addAll(log.symptoms.sortedBy { it.ordinal })
        addAll(log.discharge.sortedBy { it.ordinal })
        addAll(log.digestion.sortedBy { it.ordinal })
        addAll(log.sex.sortedBy { it.ordinal })
        log.sexDrive?.let(::add)
        log.pregnancyTest?.let(::add)
        log.ovulationTest?.let(::add)
    }

    fun isMarked(log: DailyLog, option: Any): Boolean = when (option) {
        is MenstrualFlow -> log.flow == option
        ExtraOption.Clots -> log.clots
        is Mood -> option in log.moods
        is Symptom -> option in log.symptoms
        is Discharge -> option in log.discharge
        is Digestion -> option in log.digestion
        is SexActivity -> option in log.sex
        is SexDrive -> log.sexDrive == option
        is PregnancyTest -> log.pregnancyTest == option
        is OvulationTest -> log.ovulationTest == option
        else -> error("Not a log option: $option")
    }

    /** The same change as tapping the option's chip on its card. */
    fun toggle(log: DailyLog, option: Any): DailyLog = when (option) {
        is MenstrualFlow -> DailyLogEditing.toggleFlow(log, option)
        ExtraOption.Clots -> DailyLogEditing.toggleClots(log)
        is Mood -> DailyLogEditing.toggleMood(log, option)
        is Symptom -> DailyLogEditing.toggleSymptom(log, option)
        is Discharge -> DailyLogEditing.toggleDischarge(log, option)
        is Digestion -> DailyLogEditing.toggleDigestion(log, option)
        is SexActivity -> DailyLogEditing.toggleSex(log, option)
        is SexDrive -> DailyLogEditing.toggleSexDrive(log, option)
        is PregnancyTest -> DailyLogEditing.togglePregnancyTest(log, option)
        is OvulationTest -> DailyLogEditing.toggleOvulationTest(log, option)
        else -> error("Not a log option: $option")
    }

    private val SCREEN_ORDER: Map<Any, Int> =
        LogCategory.entries.flatMap(::of).withIndex().associate { (index, option) -> option to index }

    /** Position of [option] on the log screen with the default layout, for stable tie breaks. */
    fun order(option: Any): Int = SCREEN_ORDER.getValue(option)
}
