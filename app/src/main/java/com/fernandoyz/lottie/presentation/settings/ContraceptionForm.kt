package com.fernandoyz.lottie.presentation.settings

import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import java.time.LocalDate

/** Combined pill packs (contraception S1): active days + break days. */
enum class PillType(val activeDays: Int, val breakDays: Int) {
    Days21Plus7(21, 7),
    Days24Plus4(24, 4),
    Continuous28(28, 0),
    ;

    companion object {
        fun of(activeDays: Int, breakDays: Int): PillType =
            entries.firstOrNull { it.activeDays == activeDays && it.breakDays == breakDays } ?: Days21Plus7
    }
}

/** What the method picker holds while it is open (contraception S1). Only the data the method needs counts. */
data class ContraceptionForm(
    val method: ContraceptiveMethod = ContraceptiveMethod.None,
    val startDate: LocalDate? = null,
    val pillType: PillType = PillType.Days21Plus7,
    val yearsInput: String = "",
    val intervalInput: String = "",
) {
    val needsStartDate: Boolean get() = method != ContraceptiveMethod.None && method != ContraceptiveMethod.ProgestinPill
    val needsYears: Boolean get() = method == ContraceptiveMethod.Implant || method == ContraceptiveMethod.Iud
    val needsInterval: Boolean get() = method == ContraceptiveMethod.Custom

    private val years: Int? get() = yearsInput.trim().toIntOrNull()?.takeIf { it in YEARS }
    private val interval: Int? get() = intervalInput.trim().toIntOrNull()?.takeIf { it in INTERVAL_DAYS }

    /** Typed text that is not a number in range; an empty field only keeps "Guardar" disabled. */
    val yearsError: Boolean get() = needsYears && yearsInput.isNotBlank() && years == null
    val intervalError: Boolean get() = needsInterval && intervalInput.isNotBlank() && interval == null

    /** The settings to save, or null while something the method needs is missing or invalid. */
    fun toSettings(): ContraceptionSettings? {
        if (method == ContraceptiveMethod.None) return ContraceptionSettings()
        // The minipill is taken every day, so it needs no data (contraception S1).
        if (method == ContraceptiveMethod.ProgestinPill) return ContraceptionSettings(ContraceptiveMethod.ProgestinPill)
        val start = startDate ?: return null
        val pill = if (method == ContraceptiveMethod.CombinedPill) pillType else PillType.Days21Plus7
        return ContraceptionSettings(
            method = method,
            startDate = start,
            pillActiveDays = pill.activeDays,
            pillBreakDays = pill.breakDays,
            durationYears = if (needsYears) years ?: return null else null,
            customIntervalDays = if (needsInterval) interval ?: return null else null,
        )
    }

    companion object {
        val YEARS = 1..12
        val INTERVAL_DAYS = 1..120

        fun from(settings: ContraceptionSettings) = ContraceptionForm(
            method = settings.method,
            startDate = settings.startDate,
            pillType = PillType.of(settings.pillActiveDays, settings.pillBreakDays),
            yearsInput = settings.durationYears?.toString().orEmpty(),
            intervalInput = settings.customIntervalDays?.toString().orEmpty(),
        )
    }
}
