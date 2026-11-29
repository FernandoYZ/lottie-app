package com.fernandoyz.lottie.domain

import java.time.LocalDate

sealed interface CycleLengthValidation {
    data object Empty : CycleLengthValidation
    data object NotAWholeNumber : CycleLengthValidation
    data object OutOfRange : CycleLengthValidation

    /** The cycle must be longer than the bleeding it contains (approved 2026-11-20). */
    data class NotLongerThanBleeding(val bleedingDays: Int) : CycleLengthValidation

    /** Accepted value. [outsideReferenceRange] triggers an informative, non-blocking warning. */
    data class Valid(val days: Int, val outsideReferenceRange: Boolean) : CycleLengthValidation
}

/**
 * Validation rules for the initial setup (STAGE_1 §3, approved 2026-11-19).
 */
object SetupValidation {

    /** Hard technical limit: values outside it are rejected. */
    val CYCLE_LENGTH_LIMIT_DAYS = 1..99

    /** Reference range: values outside it are accepted with a warning. */
    val CYCLE_LENGTH_REFERENCE_DAYS = 21..45

    fun isLastMenstruationDateValid(date: LocalDate, today: LocalDate): Boolean = !date.isAfter(today)

    /**
     * [longestBleedingDays]: longest known menstruation duration; the cycle length must be greater.
     * Null when no duration is known yet.
     */
    fun validateCycleLength(input: String, longestBleedingDays: Int? = null): CycleLengthValidation {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return CycleLengthValidation.Empty

        val days = trimmed.toIntOrNull()
            ?: return if (trimmed.removePrefix("-").all(Char::isDigit)) {
                // Whole number too large to fit in an Int.
                CycleLengthValidation.OutOfRange
            } else {
                CycleLengthValidation.NotAWholeNumber
            }

        if (days !in CYCLE_LENGTH_LIMIT_DAYS) return CycleLengthValidation.OutOfRange
        if (longestBleedingDays != null && days <= longestBleedingDays) {
            return CycleLengthValidation.NotLongerThanBleeding(longestBleedingDays)
        }
        return CycleLengthValidation.Valid(days, outsideReferenceRange = days !in CYCLE_LENGTH_REFERENCE_DAYS)
    }
}

/** Result of checking the manual menstruation or luteal length (PREDICTIONS §6). */
sealed interface LengthValidation {
    data class Valid(val days: Int) : LengthValidation
    data object NotAWholeNumber : LengthValidation
    data object OutOfRange : LengthValidation
    data object NotShorterThanCycle : LengthValidation
}

/** Ranges as in Flo: menstruation 1-12 days, luteal phase 8-17 days. */
val PERIOD_LENGTH_DAYS = 1..12
val LUTEAL_LENGTH_DAYS = 8..17

/** The menstruation must also be shorter than the cycle length in use, manual or learned. */
fun SetupValidation.validatePeriodLength(input: String, cycleDays: Int): LengthValidation =
    when (val days = input.trim().toIntOrNull()) {
        null -> LengthValidation.NotAWholeNumber
        !in PERIOD_LENGTH_DAYS -> LengthValidation.OutOfRange
        else -> if (days >= cycleDays) LengthValidation.NotShorterThanCycle else LengthValidation.Valid(days)
    }

fun SetupValidation.validateLutealLength(input: String): LengthValidation =
    when (val days = input.trim().toIntOrNull()) {
        null -> LengthValidation.NotAWholeNumber
        !in LUTEAL_LENGTH_DAYS -> LengthValidation.OutOfRange
        else -> LengthValidation.Valid(days)
    }
