package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Stored by name in the settings and used as notification ids by position: never rename or
 * reorder the entries, only append.
 */
enum class Reminder { PeriodSoon, FertileWindow, DailyLog, PeriodStart, PeriodEnd, Pill }

/**
 * Each reminder has its own switch, time and optional text (REMINDERS §6). All start off at
 * 09:00 with the original text. [times] always holds every reminder.
 */
data class ReminderSettings(
    val enabled: Set<Reminder> = emptySet(),
    val times: Map<Reminder, LocalTime> = Reminder.entries.associateWith { DEFAULT_TIME },
    /** Custom texts; a missing entry means the original text. */
    val texts: Map<Reminder, String> = emptyMap(),
) {
    fun timeOf(reminder: Reminder): LocalTime = times[reminder] ?: DEFAULT_TIME

    fun textOf(reminder: Reminder): String? = texts[reminder]

    companion object {
        val DEFAULT_TIME: LocalTime = LocalTime.of(9, 0)
        const val MAX_TEXT_LENGTH = 100

        /** Trimmed and cut to [MAX_TEXT_LENGTH]; null when blank, which means the original text (REMINDERS §6.1). */
        fun cleanText(text: String): String? = text.trim().take(MAX_TEXT_LENGTH).trim().ifEmpty { null }
    }
}

/** contraception S2: the event the Pill reminder announces; [days] is the notice of [ContraceptiveEvent.InjectionSoon]. */
data class ContraceptionReminder(val event: ContraceptiveEvent, val days: Int = 0)

/**
 * When each reminder is sent (REMINDERS §1 and §6, approved 2026-11-21 and 2026-11-28). Uses the
 * same estimate as Home and Calendar; adds no rule of its own beyond the 2 days of notice.
 */
object ReminderRules {

    const val PERIOD_DAYS_BEFORE = 2L

    /** A run woken this close before the chosen time counts as that run; WorkManager does not run early, so 1 minute is enough. */
    private const val EARLY_MARGIN_MINUTES = 1L

    /**
     * contraception S2: what the Pill reminder announces today, or null when the method asks for nothing today
     * or today's log already says it was done. [lastLogged] is the latest earlier day logged as done.
     */
    fun contraceptionReminder(
        settings: ContraceptionSettings,
        today: LocalDate,
        lastLogged: LocalDate?,
        doneToday: Boolean,
    ): ContraceptionReminder? {
        if (doneToday) return null
        val event = Contraception.eventOn(settings, today, lastLogged) ?: return null
        val days = when {
            event != ContraceptiveEvent.InjectionSoon -> 0
            settings.method == ContraceptiveMethod.QuarterlyInjection -> Contraception.QUARTERLY_INJECTION_NOTICE_DAYS.toInt()
            else -> Contraception.MONTHLY_INJECTION_NOTICE_DAYS.toInt()
        }
        return ContraceptionReminder(event, days)
    }

    fun due(
        enabled: Set<Reminder>,
        records: List<MenstruationRecord>,
        manualCycleLengthDays: Int?,
        loggedToday: Boolean,
        today: LocalDate,
        adjustments: PredictionAdjustments = PredictionAdjustments(),
        contraception: ContraceptionSettings = ContraceptionSettings(),
        contraceptionDoneToday: Boolean = false,
        lastContraceptionLogged: LocalDate? = null,
    ): Set<Reminder> {
        // contraception S4: no fertile window with a method that suppresses ovulation.
        val estimate = PeriodEstimation.estimate(records, manualCycleLengthDays, today, adjustments)
            ?.copy(ovulationEstimated = !contraception.method.suppressesOvulation)
        val ongoing = records.filter { !today.isBefore(it.startDate) && !today.isAfter(it.shownEnd(today)) }
        fun fertile(date: LocalDate) = CyclePhases.dayInfo(date, records, estimate, today)?.inFertileWindow == true

        return buildSet {
            if (estimate != null && ongoing.isEmpty()) {
                if (estimate.start == today.plusDays(PERIOD_DAYS_BEFORE)) add(Reminder.PeriodSoon)
                if (estimate.start == today) add(Reminder.PeriodStart)
            }
            if (fertile(today) && !fertile(today.minusDays(1))) add(Reminder.FertileWindow)
            if (!loggedToday) add(Reminder.DailyLog)
            // Only a marked end is a "last marked day"; without one there is nothing to announce.
            if (ongoing.any { it.endDate == today }) add(Reminder.PeriodEnd)
            if (contraceptionReminder(contraception, today, lastContraceptionLogged, contraceptionDoneToday) != null) add(Reminder.Pill)
        }.intersect(enabled)
    }

    /**
     * Next check at [time]: today if it is still ahead, otherwise tomorrow. The early margin only applies
     * [afterARun], when the worker schedules its next run: a time saved a few seconds ahead still runs today.
     */
    fun nextRun(now: LocalDateTime, time: LocalTime, afterARun: Boolean = false): LocalDateTime {
        val today = now.toLocalDate().atTime(time)
        val margin = if (afterARun) EARLY_MARGIN_MINUTES else 0L
        return if (now.plusMinutes(margin).isBefore(today)) today else today.plusDays(1)
    }
}
