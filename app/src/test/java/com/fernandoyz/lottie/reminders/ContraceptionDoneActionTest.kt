package com.fernandoyz.lottie.reminders

import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.dailylog.FakeDailyLogDao
import com.fernandoyz.lottie.domain.ContraceptiveEvent
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.Mood
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** contraception S3 (home-actions): the notification button that logs the day without opening the app. */
class ContraceptionDoneActionTest {

    private val today = LocalDate.of(2026, 12, 2)

    @Test
    fun `pill events say ya la tome`() {
        listOf(ContraceptiveEvent.TakePill, ContraceptiveEvent.StartNewPack).forEach {
            assertEquals(it.name, R.string.reminder_action_taken, ContraceptionDoneAction.labelRes(it))
        }
    }

    @Test
    fun `putting on a patch, ring, injection or implant says ya me la puse`() {
        listOf(
            ContraceptiveEvent.NewPatch,
            ContraceptiveEvent.ChangePatch,
            ContraceptiveEvent.InsertRing,
            ContraceptiveEvent.Injection,
            ContraceptiveEvent.Replacement,
        ).forEach { assertEquals(it.name, R.string.reminder_action_put_on, ContraceptionDoneAction.labelRes(it)) }
    }

    @Test
    fun `the other events say listo`() {
        listOf(ContraceptiveEvent.RemovePatch, ContraceptiveEvent.RemoveRing, ContraceptiveEvent.Custom).forEach {
            assertEquals(it.name, R.string.reminder_action_done, ContraceptionDoneAction.labelRes(it))
        }
    }

    /** Follow-up 2: a notice says "Listo" but only dismisses; logging it would move the next injection. */
    @Test
    fun `a notice before the day says listo and does not log`() {
        listOf(ContraceptiveEvent.InjectionSoon, ContraceptiveEvent.ReplacementSoon).forEach {
            assertEquals(it.name, R.string.reminder_action_done, ContraceptionDoneAction.labelRes(it))
            assertFalse(it.name, ContraceptionDoneAction.logsDay(it))
        }
    }

    @Test
    fun `the other events log the day`() {
        (ContraceptiveEvent.entries - ContraceptiveEvent.InjectionSoon - ContraceptiveEvent.ReplacementSoon).forEach {
            assertTrue(it.name, ContraceptionDoneAction.logsDay(it))
        }
    }

    @Test
    fun `the dismiss-only button does not write the log`() = runTest {
        val repository = DailyLogRepository(FakeDailyLogDao())

        ContraceptionDoneAction.run(repository, today, logDay = false)

        assertTrue(repository.logs.first().isEmpty())
    }

    @Test
    fun `the done button writes the log`() = runTest {
        val repository = DailyLogRepository(FakeDailyLogDao())

        ContraceptionDoneAction.run(repository, today, logDay = true)

        assertEquals(mapOf(today to DailyLog(today, contraception = true)), repository.logs.first())
    }

    @Test
    fun `the button marks today as done and keeps the rest of the log`() = runTest {
        val repository = DailyLogRepository(FakeDailyLogDao())
        repository.save(DailyLog(today, moods = setOf(Mood.Calm), note = "x"))

        ContraceptionDoneAction.markDone(repository, today)

        assertEquals(DailyLog(today, moods = setOf(Mood.Calm), note = "x", contraception = true), repository.logs.first()[today])
    }

    @Test
    fun `the button creates today's log when there is none`() = runTest {
        val repository = DailyLogRepository(FakeDailyLogDao())

        ContraceptionDoneAction.markDone(repository, today)

        assertEquals(mapOf(today to DailyLog(today, contraception = true)), repository.logs.first())
    }
}
