package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord
import java.time.LocalDate

/**
 * home-actions S1, S2: what Home's "Menstruación" button does on today or on a focused past day, so a
 * forgotten start can be marked from Home. Future days have no button.
 */
sealed interface MenstruationButton {
    /** "Empezó": [action] is what tapping the day on the editing calendar does (fill, or extend a contiguous one). */
    data class Start(val action: DayAction) : MenstruationButton

    /** "Terminó": [record] ends on [end]. */
    data class Finish(val record: MenstruationRecord, val end: LocalDate) : MenstruationButton

    /** The day is already the start or the end of a menstruation: the editing calendar opens (HOME §7.1). */
    data object Edit : MenstruationButton

    companion object {
        fun forDay(date: LocalDate, records: List<MenstruationRecord>, today: LocalDate, periodLengthDays: Int): MenstruationButton? {
            if (date.isAfter(today)) return null
            val record = records.firstOrNull { !date.isBefore(it.startDate) && !date.isAfter(it.shownEnd(today)) }
            return when {
                record == null -> Start(CalendarEditing.actionFor(date, records, today, periodLengthDays))
                record.endDate == date -> Edit
                // An open menstruation that started today still finishes today (a one-day menstruation).
                date == today -> Finish(record, today)
                date == record.startDate -> Edit
                else -> Finish(record, date)
            }
        }
    }
}
