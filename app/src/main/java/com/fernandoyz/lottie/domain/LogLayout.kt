package com.fernandoyz.lottie.domain

/**
 * The cards of the daily log screen, in their original order (DAILY_LOG §4, §8 and CYCLE_SUMMARY §1).
 * Stored by name in the settings: never rename the entries.
 */
enum class LogCategory {
    Levels, Flow, Mood, Symptoms, Discharge, Digestion, Sex, PregnancyTest, OvulationTest, Water, Weight, Temperature, Note,
}

/**
 * Which log cards are shown and in which order (DAILY_LOG §9). At least one card is always visible.
 * Hiding a card only hides it on the log screen; its logged data is kept.
 */
data class LogLayout(val visible: List<LogCategory>) {

    val hidden: List<LogCategory> = LogCategory.entries - visible.toSet()

    /** Does nothing for the last visible card. */
    fun hide(category: LogCategory): LogLayout =
        if (category !in visible || visible.size == 1) this else LogLayout(visible - category)

    /** A card shown again goes at the end of the log. */
    fun show(category: LogCategory): LogLayout = if (category in visible) this else LogLayout(visible + category)

    fun moveUp(category: LogCategory): LogLayout = swap(category, -1)

    fun moveDown(category: LogCategory): LogLayout = swap(category, +1)

    private fun swap(category: LogCategory, offset: Int): LogLayout {
        val index = visible.indexOf(category)
        val target = index + offset
        if (index < 0 || target !in visible.indices) return this
        return LogLayout(visible.toMutableList().apply { this[index] = this[target]; this[target] = category })
    }

    /** Flow first on a menstruation day, when it is shown (short-daily-log S2); otherwise the chosen order. */
    fun forDay(menstruation: Boolean): List<LogCategory> =
        if (menstruation && LogCategory.Flow in visible) listOf(LogCategory.Flow) + (visible - LogCategory.Flow) else visible

    companion object {
        /** Every card, in the original order. */
        val ALL = LogLayout(LogCategory.entries)

        /**
         * Five cards by default (short-daily-log S1); the others are one tap away in the editor. Replaces
         * "every card visible" (DAILY_LOG §9.6) so the log is short the first time it opens.
         */
        val DEFAULT = LogLayout(
            listOf(LogCategory.Levels, LogCategory.Symptoms, LogCategory.Mood, LogCategory.Flow, LogCategory.Note),
        )

        /**
         * Rebuilds a stored layout. Unknown names are dropped; cards in neither list (added by a later
         * version) stay visible after the stored ones, so nothing new is hidden by surprise.
         */
        fun fromStored(visibleNames: List<String>?, hiddenNames: Set<String>?): LogLayout {
            if (visibleNames == null && hiddenNames == null) return DEFAULT
            fun parse(name: String) = LogCategory.entries.firstOrNull { it.name == name }
            val stored = visibleNames.orEmpty().mapNotNull(::parse).distinct()
            val hidden = hiddenNames.orEmpty().mapNotNull(::parse).toSet() - stored.toSet()
            val visible = stored + LogCategory.entries.filter { it !in stored && it !in hidden }
            return if (visible.isEmpty()) DEFAULT else LogLayout(visible)
        }
    }
}
