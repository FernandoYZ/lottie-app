package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import java.time.LocalDate

/** contraception-calendar: what the calendar shows of the contraceptive on a day. */
sealed interface ContraceptionMark {
    /** The method asks for [event] that day and it is not logged yet. */
    data class Due(val method: ContraceptiveMethod, val event: ContraceptiveEvent) : ContraceptionMark

    /** [event] was that day and nothing is logged since: it may be late, or only not logged. */
    data class Overdue(val method: ContraceptiveMethod, val event: ContraceptiveEvent) : ContraceptionMark

    /** Logged as done. The log does not say with which method, so neither does the mark. */
    data object Done : ContraceptionMark
}

object ContraceptionCalendar {

    private val REPEATING = setOf(ContraceptiveMethod.CombinedPill, ContraceptiveMethod.Patch, ContraceptiveMethod.Ring)

    /** Pill packs, patches and rings repeat every four weeks: one full round is shown. */
    private const val SCHEDULE_DAYS = 28L

    /** Longest wait for a single date: 12 years, the most an implant or IUD can be set to. */
    private const val SEARCH_DAYS = 12 * 366L

    /**
     * From today on, what is due; before today, what was logged since the method started and the date still
     * [overdue], never other recalculated ones. Daily pills are left out: a mark on every day says nothing.
     */
    fun marks(settings: ContraceptionSettings, logs: Map<LocalDate, DailyLog>, today: LocalDate): Map<LocalDate, ContraceptionMark> {
        if (settings.method == ContraceptiveMethod.None || settings.method == ContraceptiveMethod.ProgestinPill) return emptyMap()
        val start = settings.startDate ?: return emptyMap()
        val logged = logs.values.filter { it.contraception && !it.date.isAfter(today) }.map { it.date }
        val done = if (settings.method == ContraceptiveMethod.CombinedPill) emptyList() else logged.filter { !it.isBefore(start) }
        return due(settings, logged.toSet(), today) + overdue(settings, logged.maxOrNull(), start, today) + done.associateWith { ContraceptionMark.Done }
    }

    private fun due(settings: ContraceptionSettings, logged: Set<LocalDate>, today: LocalDate): Map<LocalDate, ContraceptionMark> {
        val lastBeforeToday = logged.filter { it.isBefore(today) }.maxOrNull()
        val last = logged.maxOrNull()
        val repeats = settings.method in REPEATING
        val upcoming = generateSequence(today) { it.plusDays(1) }
            .take((if (repeats) SCHEDULE_DAYS else SEARCH_DAYS).toInt())
            .filter { it != today || today !in logged }
            .mapNotNull { date ->
                Contraception.eventOn(settings, date, if (date == today) lastBeforeToday else last)
                    ?.takeIf { it.showsOnCalendar }
                    ?.let { date to ContraceptionMark.Due(settings.method, it) }
            }
        // The later dates of the other methods depend on when the next one is really done.
        return (if (repeats) upcoming else upcoming.take(1)).toMap()
    }

    /**
     * The latest date that passed with nothing logged since. Pill packs, patches and rings follow fixed days
     * that a late change does not move, so they have none.
     */
    private fun overdue(settings: ContraceptionSettings, last: LocalDate?, start: LocalDate, today: LocalDate): Map<LocalDate, ContraceptionMark> {
        if (settings.method in REPEATING) return emptyMap()
        val (date, event) = generateSequence(today.minusDays(1)) { it.minusDays(1) }
            .takeWhile { it.isAfter(start) }
            .firstNotNullOfOrNull { date ->
                Contraception.eventOn(settings, date, last)?.takeIf { it.showsOnCalendar }?.let { date to it }
            } ?: return emptyMap()
        // A replacement is counted from the start day, so a log only settles it from its notice on.
        val settled = last != null && !last.isBefore(date.minusMonths(Contraception.REPLACEMENT_NOTICE_MONTHS))
        if (event == ContraceptiveEvent.Replacement && settled) return emptyMap()
        return mapOf(date to ContraceptionMark.Overdue(settings.method, event))
    }

    private val ContraceptiveEvent.showsOnCalendar: Boolean
        get() = this != ContraceptiveEvent.TakePill && this != ContraceptiveEvent.InjectionSoon && this != ContraceptiveEvent.ReplacementSoon
}
