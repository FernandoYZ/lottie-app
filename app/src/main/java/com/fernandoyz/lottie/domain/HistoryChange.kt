package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.MenstruationRecord

/** What a history write changed, so "Deshacer" can put it back (undo-snackbars S1). */
sealed interface HistoryChange {
    /** A new menstruation: undoing removes it. */
    data class Added(val id: Long) : HistoryChange

    /** A menstruation whose dates changed: undoing restores [before]. */
    data class Changed(val before: MenstruationRecord) : HistoryChange

    /** A deleted menstruation: undoing inserts it again with the same id, so its exclusion still applies. */
    data class Deleted(val record: MenstruationRecord) : HistoryChange
}

/** Result of a write: the broken rule, or what changed when it was stored. */
data class HistoryWrite(val error: HistoryValidationError?, val change: HistoryChange?)
