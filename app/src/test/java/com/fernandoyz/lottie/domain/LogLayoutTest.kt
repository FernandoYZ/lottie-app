package com.fernandoyz.lottie.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** DAILY_LOG §9. */
class LogLayoutTest {

    private val default = LogLayout.ALL

    // short-daily-log S1: the log opens with five cards; the rest are one tap away in the editor.
    // contraception S3: the contraception card is second, and only shown when a method is set.
    @Test
    fun `by default five cards are visible and the rest are hidden`() {
        val layout = LogLayout.DEFAULT

        assertEquals(
            listOf(LogCategory.Levels, LogCategory.Contraception, LogCategory.Symptoms, LogCategory.Mood, LogCategory.Flow, LogCategory.Note),
            layout.visible,
        )
        assertEquals(8, layout.hidden.size)
    }

    // short-daily-log S2: Flow first on a menstruation day, only when it is shown.
    @Test
    fun `on a menstruation day flow comes first`() {
        assertEquals(
            listOf(LogCategory.Flow, LogCategory.Levels, LogCategory.Contraception, LogCategory.Symptoms, LogCategory.Mood, LogCategory.Note),
            LogLayout.DEFAULT.forDay(menstruation = true),
        )
        assertEquals(LogLayout.DEFAULT.visible, LogLayout.DEFAULT.forDay(menstruation = false))
        val withoutFlow = LogLayout.DEFAULT.hide(LogCategory.Flow)
        assertEquals(withoutFlow.visible, withoutFlow.forDay(menstruation = true))
    }

    @Test
    fun `with every card shown the order is the one of the log`() {
        assertEquals(LogCategory.entries, default.visible)
        assertEquals(emptyList<LogCategory>(), default.hidden)
        assertEquals(LogCategory.Levels, default.visible.first())
        // Added last so the order of the existing cards does not change.
        assertEquals(LogCategory.Contraception, default.visible.last())
        assertEquals(14, LogCategory.entries.size)
    }

    @Test
    fun `hiding moves the card to the hidden group`() {
        val layout = default.hide(LogCategory.Water)

        assertEquals(LogCategory.entries - LogCategory.Water, layout.visible)
        assertEquals(listOf(LogCategory.Water), layout.hidden)
    }

    @Test
    fun `the last visible card cannot be hidden`() {
        var layout = default
        (LogCategory.entries - LogCategory.Note).forEach { layout = layout.hide(it) }

        assertSame(layout, layout.hide(LogCategory.Note))
        assertEquals(listOf(LogCategory.Note), layout.visible)
    }

    @Test
    fun `showing a hidden card adds it at the end`() {
        val layout = default.hide(LogCategory.Flow).show(LogCategory.Flow)

        assertEquals(LogCategory.entries - LogCategory.Flow + LogCategory.Flow, layout.visible)
        assertEquals(emptyList<LogCategory>(), layout.hidden)
    }

    @Test
    fun `moving up and down swaps with the neighbour and stops at the ends`() {
        val up = default.moveUp(LogCategory.Mood)
        assertEquals(listOf(LogCategory.Levels, LogCategory.Mood, LogCategory.Flow), up.visible.take(3))

        val down = default.moveDown(LogCategory.Levels)
        assertEquals(listOf(LogCategory.Flow, LogCategory.Levels), down.visible.take(2))

        assertSame(default, default.moveUp(LogCategory.Levels))
        assertSame(default, default.moveDown(LogCategory.Contraception))
    }

    @Test
    fun `a stored layout keeps its order, drops unknown names and shows cards it does not know`() {
        val layout = LogLayout.fromStored(
            visibleNames = listOf("Note", "Gone", "Flow", "Note"),
            hiddenNames = setOf("Water", "Gone"),
        )

        assertEquals(LogCategory.Note, layout.visible[0])
        assertEquals(LogCategory.Flow, layout.visible[1])
        // Cards missing from both lists (added in a later version) stay visible, after the stored ones.
        // Contraception, new in version 6, goes right after Levels (contraception S3).
        val unknown = LogCategory.entries - LogCategory.Note - LogCategory.Flow - LogCategory.Water - LogCategory.Contraception
        assertEquals(listOf(LogCategory.Levels, LogCategory.Contraception) + unknown.drop(1), layout.visible.drop(2))
        assertEquals(listOf(LogCategory.Water), layout.hidden)
    }

    @Test
    fun `a layout stored before contraception shows it near the top`() {
        val withLevels = LogLayout.fromStored(visibleNames = listOf("Mood", "Levels", "Note"), hiddenNames = setOf("Flow"))
        assertEquals(LogCategory.Contraception, withLevels.visible[2])

        val withoutLevels = LogLayout.fromStored(visibleNames = listOf("Mood", "Note"), hiddenNames = setOf("Levels"))
        assertEquals(LogCategory.Contraception, withoutLevels.visible.first())

        // Once stored, its place and its hiding are kept.
        val hidden = LogLayout.fromStored(visibleNames = listOf("Mood", "Note"), hiddenNames = setOf("Contraception"))
        assertEquals(listOf(LogCategory.Contraception), hidden.hidden.filter { it == LogCategory.Contraception })
        val last = LogLayout.fromStored(visibleNames = listOf("Mood", "Contraception"), hiddenNames = null)
        assertEquals(LogCategory.Contraception, last.visible[1])
    }

    @Test
    fun `nothing stored is the default layout`() {
        assertEquals(LogLayout.DEFAULT, LogLayout.fromStored(visibleNames = null, hiddenNames = null))
    }
}
