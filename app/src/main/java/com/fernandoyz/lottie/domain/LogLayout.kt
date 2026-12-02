package com.fernandoyz.lottie.domain

/**
 * The cards of the daily log screen, in their original order (DAILY_LOG §4, §8 and CYCLE_SUMMARY §1).
 * Stored by name in the settings: never rename the entries. [Contraception] (contraception S3) is added last so
 * the order of the others does not change; it is only shown when a contraceptive method is set.
 */
enum class LogCategory {
    Levels, Flow, Mood, Symptoms, Discharge, Digestion, Sex, PregnancyTest, OvulationTest, Water, Weight, Temperature, Note,
    Contraception,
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
         * "every card visible" (DAILY_LOG §9.6) so the log is short the first time it opens. Contraception is
         * second, and the screen leaves it out while no method is set (contraception S3).
         */
        val DEFAULT = LogLayout(
            listOf(LogCategory.Levels, LogCategory.Contraception, LogCategory.Symptoms, LogCategory.Mood, LogCategory.Flow, LogCategory.Note),
        )

        /**
         * Rebuilds a stored layout. Unknown names are dropped; cards in neither list (added by a later
         * version) stay visible after the stored ones, so nothing new is hidden by surprise. A new
         * Contraception card goes near the top instead: right after Levels, or first (contraception S3).
         */
        fun fromStored(visibleNames: List<String>?, hiddenNames: Set<String>?): LogLayout {
            if (visibleNames == null && hiddenNames == null) return DEFAULT
            fun parse(name: String) = LogCategory.entries.firstOrNull { it.name == name }
            val stored = visibleNames.orEmpty().mapNotNull(::parse).distinct()
            val hidden = hiddenNames.orEmpty().mapNotNull(::parse).toSet() - stored.toSet()
            val added = LogCategory.entries.filter { it !in stored && it !in hidden }
            var visible = stored + added
            if (LogCategory.Contraception in added) {
                val rest = visible - LogCategory.Contraception
                val at = rest.indexOf(LogCategory.Levels) + 1
                visible = rest.take(at) + LogCategory.Contraception + rest.drop(at)
            }
            return if (visible.isEmpty()) DEFAULT else LogLayout(visible)
        }
    }
}
