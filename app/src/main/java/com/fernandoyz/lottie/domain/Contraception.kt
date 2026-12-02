package com.fernandoyz.lottie.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** contraception S1. [suppressesOvulation]: with it, ovulation-based estimates do not apply (S4). */
enum class ContraceptiveMethod(val suppressesOvulation: Boolean) {
    None(false),
    CombinedPill(true),
    ProgestinPill(true),
    Patch(true),
    Ring(true),
    MonthlyInjection(true),
    QuarterlyInjection(true),
    Implant(true),

    /** Copper IUDs do not suppress ovulation and hormonal ones not reliably, so the estimates stay. */
    Iud(false),
    Custom(false),
}

/**
 * contraception S1: the chosen method and only the data it needs. [startDate] is the first day of the current
 * pack, the first patch, the ring insertion, the last injection, the placement or the custom anchor.
 */
data class ContraceptionSettings(
    val method: ContraceptiveMethod = ContraceptiveMethod.None,
    val startDate: LocalDate? = null,
    /** Combined pill: 21+7, 24+4 or 28+0 (continuous). */
    val pillActiveDays: Int = 21,
    val pillBreakDays: Int = 7,
    /** Implant and IUD: years until the replacement. */
    val durationYears: Int? = null,
    val customIntervalDays: Int? = null,
)

/** What the method asks for on a day: the reminder text and the daily-log question (S2, S3). */
enum class ContraceptiveEvent {
    TakePill, StartNewPack, NewPatch, ChangePatch, RemovePatch, InsertRing, RemoveRing,
    InjectionSoon, Injection, ReplacementSoon, Replacement, Custom,
}

/**
 * Reference schedules (contraception S1). They vary by brand, which is why the pill split, the implant and
 * IUD years and the custom interval are settings. Never medical advice.
 */
object Contraception {

    const val PATCH_RING_CYCLE_DAYS = 28L
    const val PATCH_DAYS = 21L
    const val MONTHLY_INJECTION_DAYS = 30L
    const val MONTHLY_INJECTION_NOTICE_DAYS = 2L
    const val QUARTERLY_INJECTION_DAYS = 84L
    const val QUARTERLY_INJECTION_NOTICE_DAYS = 7L
    const val REPLACEMENT_NOTICE_MONTHS = 1L

    /**
     * The event of [date], or null when the method asks for nothing that day. [lastLogged] is the latest day the
     * daily log says it was done: injections and custom intervals count from it when it is later than the start.
     */
    fun eventOn(settings: ContraceptionSettings, date: LocalDate, lastLogged: LocalDate? = null): ContraceptiveEvent? {
        // The minipill is every day and needs no start day (S1); a stored one still gates the days before it.
        if (settings.method == ContraceptiveMethod.ProgestinPill && settings.startDate == null) return ContraceptiveEvent.TakePill
        val start = settings.startDate ?: return null
        if (date.isBefore(start)) return null
        val days = ChronoUnit.DAYS.between(start, date)
        return when (settings.method) {
            ContraceptiveMethod.None -> null
            ContraceptiveMethod.ProgestinPill -> ContraceptiveEvent.TakePill
            ContraceptiveMethod.CombinedPill -> combinedPill(settings, days)
            ContraceptiveMethod.Patch -> when (days % PATCH_RING_CYCLE_DAYS) {
                0L -> ContraceptiveEvent.NewPatch
                7L, 14L -> ContraceptiveEvent.ChangePatch
                PATCH_DAYS -> ContraceptiveEvent.RemovePatch
                else -> null
            }
            ContraceptiveMethod.Ring -> when (days % PATCH_RING_CYCLE_DAYS) {
                0L -> ContraceptiveEvent.InsertRing
                PATCH_DAYS -> ContraceptiveEvent.RemoveRing
                else -> null
            }
            ContraceptiveMethod.MonthlyInjection ->
                interval(anchor(start, lastLogged), date, MONTHLY_INJECTION_DAYS, MONTHLY_INJECTION_NOTICE_DAYS)
            ContraceptiveMethod.QuarterlyInjection ->
                interval(anchor(start, lastLogged), date, QUARTERLY_INJECTION_DAYS, QUARTERLY_INJECTION_NOTICE_DAYS)
            ContraceptiveMethod.Implant, ContraceptiveMethod.Iud -> replacement(start, date, settings.durationYears)
            ContraceptiveMethod.Custom -> settings.customIntervalDays?.takeIf { it > 0 }?.let { every ->
                val since = ChronoUnit.DAYS.between(anchor(start, lastLogged), date)
                if (since > 0 && since % every == 0L) ContraceptiveEvent.Custom else null
            }
        }
    }

    private fun combinedPill(settings: ContraceptionSettings, days: Long): ContraceptiveEvent? {
        val active = settings.pillActiveDays.toLong().coerceAtLeast(1)
        val breakDays = settings.pillBreakDays.toLong().coerceAtLeast(0)
        val index = days % (active + breakDays)
        return when {
            index == 0L && breakDays > 0 && days > 0 -> ContraceptiveEvent.StartNewPack
            index < active -> ContraceptiveEvent.TakePill
            else -> null
        }
    }

    private fun anchor(start: LocalDate, lastLogged: LocalDate?): LocalDate =
        if (lastLogged != null && lastLogged.isAfter(start)) lastLogged else start

    private fun interval(anchor: LocalDate, date: LocalDate, every: Long, notice: Long): ContraceptiveEvent? {
        val since = ChronoUnit.DAYS.between(anchor, date)
        return when {
            since <= 0 -> null
            since % every == 0L -> ContraceptiveEvent.Injection
            (since + notice) % every == 0L -> ContraceptiveEvent.InjectionSoon
            else -> null
        }
    }

    private fun replacement(start: LocalDate, date: LocalDate, years: Int?): ContraceptiveEvent? {
        val due = start.plusYears((years ?: return null).toLong())
        return when (date) {
            due -> ContraceptiveEvent.Replacement
            due.minusMonths(REPLACEMENT_NOTICE_MONTHS) -> ContraceptiveEvent.ReplacementSoon
            else -> null
        }
    }
}
