package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstrualFlow
import com.fernandoyz.lottie.domain.model.SexDrive
import com.fernandoyz.lottie.domain.model.Symptom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** DAILY_LOG §10.1. */
class LogSearchTest {

    private val labels = mapOf<Any, String>(
        Symptom.Cramps to "Cólicos",
        Symptom.Headache to "Dolor de cabeza",
        Symptom.BackPain to "Dolor de espalda",
        Symptom.AbdominalPain to "Dolor abdominal",
    )
    private val titles = mapOf(LogCategory.Symptoms to "Síntomas", LogCategory.Water to "Agua", LogCategory.Mood to "Estado de ánimo")

    private fun search(query: String, visible: List<LogCategory> = LogLayout.DEFAULT.visible) =
        LogSearch.search(query, visible, title = { titles[it] ?: it.name }, label = { labels[it] ?: (it as Enum<*>).name })

    @Test
    fun `ignores case and accents`() {
        assertEquals(listOf(LogSearch.Group(LogCategory.Symptoms, listOf(Symptom.Cramps), wholeCategory = false)), search("COLICO"))
    }

    @Test
    fun `groups every matching option under its category in log order`() {
        assertEquals(
            listOf(LogSearch.Group(LogCategory.Symptoms, listOf(Symptom.Headache, Symptom.BackPain, Symptom.AbdominalPain), wholeCategory = false)),
            search("dolor"),
        )
    }

    @Test
    fun `a category name brings all its options`() {
        assertEquals(listOf(LogSearch.Group(LogCategory.Symptoms, Symptom.entries, wholeCategory = true)), search("sintomas"))
    }

    @Test
    fun `cards without chips match only by name`() {
        assertEquals(listOf(LogSearch.Group(LogCategory.Water, emptyList(), wholeCategory = true)), search("agua"))
    }

    @Test
    fun `hidden categories are not searched`() {
        assertEquals(emptyList<LogSearch.Group>(), search("colico", LogLayout.DEFAULT.hide(LogCategory.Symptoms).visible))
    }

    @Test
    fun `blank text finds nothing`() {
        assertEquals(emptyList<LogSearch.Group>(), search("   "))
    }

    @Test
    fun `groups follow the chosen order`() {
        val visible = LogLayout.DEFAULT.moveUp(LogCategory.Symptoms).moveUp(LogCategory.Symptoms).visible
        val found = LogSearch.search("o", visible, title = { titles[it] ?: it.name }, label = { labels[it] ?: (it as Enum<*>).name })

        assertEquals(visible.filter { c -> found.any { it.category == c } }, found.map { it.category })
    }

    @Test
    fun `an option toggles like its chip`() {
        val day = DailyLog(LocalDate.of(2026, 6, 1))

        assertEquals(setOf(Symptom.AllGood), LogOptions.toggle(day.copy(symptoms = setOf(Symptom.Cramps)), Symptom.AllGood).symptoms)
        assertTrue(LogOptions.isMarked(LogOptions.toggle(day, ExtraOption.Clots), ExtraOption.Clots))
        assertEquals(SexDrive.Low, LogOptions.toggle(day, SexDrive.Low).sexDrive)
        assertFalse(LogOptions.isMarked(LogOptions.toggle(day.copy(flow = MenstrualFlow.Light), MenstrualFlow.Light), MenstrualFlow.Light))
        assertEquals(LogCategory.Flow, LogOptions.categoryOf(ExtraOption.Clots))
        assertEquals(LogCategory.Sex, LogOptions.categoryOf(SexDrive.High))
    }
}
