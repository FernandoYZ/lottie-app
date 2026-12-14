package com.fernandoyz.lottie.presentation.settings

import com.fernandoyz.lottie.MainDispatcherRule
import com.fernandoyz.lottie.data.FailingDataStore
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.contraception.ContraceptionRepository
import com.fernandoyz.lottie.data.reminders.ReminderRepository
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** contraception S3 (home-actions): the 3-step contraception screen. Synthetic values only. */
class ContraceptionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val start = LocalDate.of(2026, 11, 3)
    private val reminders = ReminderRepository(InMemoryDataStore())
    private val contraception = ContraceptionRepository(InMemoryDataStore())
    private val scheduled = mutableListOf<ReminderSettings>()

    private fun viewModel() = ContraceptionViewModel(contraception, reminders, scheduled::add)

    @Test
    fun `a method with data has 3 steps and starts on the method`() = runTest {
        val vm = viewModel()
        vm.onMethodChosen(ContraceptiveMethod.CombinedPill)

        val state = vm.uiState.value
        assertEquals(ContraceptionStep.Method, state.step)
        assertEquals(listOf(ContraceptionStep.Method, ContraceptionStep.Data, ContraceptionStep.Reminder), state.steps)
        assertEquals(1, state.stepNumber)
    }

    @Test
    fun `the minipill skips the data step`() = runTest {
        val vm = viewModel()
        vm.onMethodChosen(ContraceptiveMethod.ProgestinPill)
        vm.onNext()

        assertEquals(listOf(ContraceptionStep.Method, ContraceptionStep.Reminder), vm.uiState.value.steps)
        assertEquals(ContraceptionStep.Reminder, vm.uiState.value.step)
        assertEquals(2, vm.uiState.value.stepNumber)
    }

    @Test
    fun `none is saved from the first step`() = runTest {
        val vm = viewModel()
        vm.onMethodChosen(ContraceptiveMethod.None)

        assertEquals(listOf(ContraceptionStep.Method), vm.uiState.value.steps)
        assertTrue(vm.uiState.value.isLastStep)
    }

    @Test
    fun `next waits for valid data`() = runTest {
        val vm = viewModel()
        vm.onMethodChosen(ContraceptiveMethod.Patch)
        vm.onNext()
        assertEquals(ContraceptionStep.Data, vm.uiState.value.step)
        assertFalse(vm.uiState.value.canGoNext)

        vm.onNext()
        assertEquals(ContraceptionStep.Data, vm.uiState.value.step)

        vm.onStartDateChosen(start)
        assertTrue(vm.uiState.value.canGoNext)
        vm.onNext()
        assertEquals(ContraceptionStep.Reminder, vm.uiState.value.step)
    }

    @Test
    fun `back goes to the previous step and is false on the first one`() = runTest {
        val vm = viewModel()
        vm.onMethodChosen(ContraceptiveMethod.ProgestinPill)
        vm.onNext()

        assertTrue(vm.onBack())
        assertEquals(ContraceptionStep.Method, vm.uiState.value.step)
        assertFalse(vm.onBack())
    }

    @Test
    fun `it opens with the saved method and the reminder's state and time`() = runTest {
        contraception.save(ContraceptionSettings(ContraceptiveMethod.Implant, start, durationYears = 3))
        reminders.setEnabled(Reminder.Pill, true)
        reminders.setTime(Reminder.Pill, LocalTime.of(21, 30))

        val state = viewModel().uiState.value

        assertEquals(ContraceptionForm(ContraceptiveMethod.Implant, start, yearsInput = "3"), state.form)
        assertTrue(state.reminderOn)
        assertEquals(LocalTime.of(21, 30), state.reminderTime)
    }

    @Test
    fun `the reminder defaults to 9 00`() = runTest {
        assertEquals(LocalTime.of(9, 0), viewModel().uiState.value.reminderTime)
    }

    @Test
    fun `save writes the method and the reminder, reschedules and finishes`() = runTest {
        val vm = viewModel()
        vm.onMethodChosen(ContraceptiveMethod.CombinedPill)
        vm.onNext()
        vm.onStartDateChosen(start)
        vm.onPillTypeChosen(PillType.Days24Plus4)
        vm.onNext()
        vm.onReminderToggled(true)
        vm.onReminderTimeChanged(LocalTime.of(8, 15))
        vm.onSave()

        assertEquals(
            ContraceptionSettings(ContraceptiveMethod.CombinedPill, start, pillActiveDays = 24, pillBreakDays = 4),
            contraception.settings.first(),
        )
        val saved = reminders.settings.first()
        assertTrue(Reminder.Pill in saved.enabled)
        assertEquals(LocalTime.of(8, 15), saved.timeOf(Reminder.Pill))
        assertEquals(listOf(saved), scheduled)
        assertTrue(vm.uiState.value.saved)
    }

    @Test
    fun `saving none removes the method and turns the reminder off`() = runTest {
        contraception.save(ContraceptionSettings(ContraceptiveMethod.Implant, start, durationYears = 3))
        reminders.setEnabled(Reminder.Pill, true)
        val vm = viewModel()

        vm.onMethodChosen(ContraceptiveMethod.None)
        vm.onSave()

        assertEquals(ContraceptionSettings(), contraception.settings.first())
        assertFalse(Reminder.Pill in reminders.settings.first().enabled)
        assertEquals(1, scheduled.size)
    }

    /** contraception-remove: "Quitar método anticonceptivo" removes a stored method and its reminder at once. */
    @Test
    fun `removing a stored method clears it and turns the reminder off`() = runTest {
        contraception.save(ContraceptionSettings(ContraceptiveMethod.Implant, start, durationYears = 3))
        reminders.setEnabled(Reminder.Pill, true)
        val vm = viewModel()
        assertTrue(vm.uiState.value.hasStoredMethod)

        vm.onRemove()

        assertEquals(ContraceptionSettings(), contraception.settings.first())
        assertFalse(Reminder.Pill in reminders.settings.first().enabled)
        assertEquals(1, scheduled.size)
        assertTrue(vm.uiState.value.saved)
    }

    @Test
    fun `without a stored method there is nothing to remove`() = runTest {
        val vm = viewModel()
        assertFalse(vm.uiState.value.hasStoredMethod)

        vm.onRemove()

        assertFalse(vm.uiState.value.saved)
        assertTrue(scheduled.isEmpty())
    }

    @Test
    fun `a failed remove shows the error and stays`() = runTest {
        contraception.save(ContraceptionSettings(ContraceptiveMethod.ProgestinPill))
        // The reminder write fails, as onSave's does when storage is full.
        val failingReminders = ReminderRepository(FailingDataStore(failWrites = true))
        val vm = ContraceptionViewModel(contraception, failingReminders, scheduled::add)

        vm.onRemove()

        assertTrue(vm.uiState.value.saveFailed)
        assertFalse(vm.uiState.value.saved)
        assertTrue(scheduled.isEmpty())
    }

    @Test
    fun `save is ignored before the last step`() = runTest {
        val vm = viewModel()
        vm.onMethodChosen(ContraceptiveMethod.ProgestinPill)
        vm.onSave()

        assertEquals(ContraceptiveMethod.None, contraception.settings.first().method)
        assertFalse(vm.uiState.value.saved)
    }

    @Test
    fun `a failed save shows the error and stays`() = runTest {
        val failing = ContraceptionRepository(FailingDataStore(failWrites = true))
        val vm = ContraceptionViewModel(failing, reminders, scheduled::add)
        vm.onMethodChosen(ContraceptiveMethod.None)
        vm.onSave()

        assertTrue(vm.uiState.value.saveFailed)
        assertFalse(vm.uiState.value.saved)
        assertTrue(scheduled.isEmpty())
    }

    /** Follow-up 1: "Añadir" opens with no card chosen, 3 steps and "Siguiente" disabled. */
    @Test
    fun `without a method nothing is preselected and next waits for a choice`() = runTest {
        val vm = viewModel()

        val state = vm.uiState.value
        assertNull(state.selectedMethod)
        assertEquals(3, state.steps.size)
        assertEquals(1, state.stepNumber)
        assertFalse(state.isLastStep)
        assertFalse(state.canGoNext)
        vm.onNext()
        assertEquals(ContraceptionStep.Method, vm.uiState.value.step)
        vm.onSave()
        assertFalse(vm.uiState.value.saved)

        vm.onMethodChosen(ContraceptiveMethod.None)
        assertEquals(ContraceptiveMethod.None, vm.uiState.value.selectedMethod)
        assertEquals(listOf(ContraceptionStep.Method), vm.uiState.value.steps)
        assertTrue(vm.uiState.value.canGoNext)
    }

    @Test
    fun `a saved method is still preselected`() = runTest {
        contraception.save(ContraceptionSettings(ContraceptiveMethod.ProgestinPill))

        val state = viewModel().uiState.value

        assertEquals(ContraceptiveMethod.ProgestinPill, state.selectedMethod)
        assertTrue(state.canGoNext)
    }

    /** Follow-up 3: the custom text of the Pill reminder, saved with the rest. */
    @Test
    fun `the reminder step loads, limits and saves the custom text`() = runTest {
        contraception.save(ContraceptionSettings(ContraceptiveMethod.ProgestinPill))
        reminders.setText(Reminder.Pill, "Mi texto")
        val vm = viewModel()
        assertEquals("Mi texto", vm.uiState.value.reminderText)

        vm.onNext()
        vm.onReminderTextChanged("a".repeat(ReminderSettings.MAX_TEXT_LENGTH + 5))
        assertEquals(ReminderSettings.MAX_TEXT_LENGTH, vm.uiState.value.reminderText.length)
        vm.onReminderTextChanged("  Otro  ")
        assertEquals("Mi texto", reminders.settings.first().textOf(Reminder.Pill))
        vm.onSave()

        assertEquals("Otro", reminders.settings.first().textOf(Reminder.Pill))
    }

    @Test
    fun `an empty text goes back to the default one`() = runTest {
        contraception.save(ContraceptionSettings(ContraceptiveMethod.ProgestinPill))
        reminders.setText(Reminder.Pill, "Mi texto")
        val vm = viewModel()
        vm.onNext()
        vm.onReminderTextChanged("")
        vm.onSave()

        assertNull(reminders.settings.first().textOf(Reminder.Pill))
    }

    /** Follow-up 4: adding a method turns its reminder on at the stored time. */
    @Test
    fun `adding a method turns the reminder on at the stored time`() = runTest {
        reminders.setTime(Reminder.Pill, LocalTime.of(20, 0))
        val vm = viewModel()
        vm.onMethodChosen(ContraceptiveMethod.ProgestinPill)

        assertTrue(vm.uiState.value.reminderOn)
        assertEquals(LocalTime.of(20, 0), vm.uiState.value.reminderTime)
        vm.onNext()
        vm.onSave()
        assertTrue(Reminder.Pill in reminders.settings.first().enabled)
        assertEquals(LocalTime.of(20, 0), reminders.settings.first().timeOf(Reminder.Pill))
    }

    @Test
    fun `adding keeps the reminder off once the user turned it off`() = runTest {
        val vm = viewModel()
        vm.onMethodChosen(ContraceptiveMethod.ProgestinPill)
        vm.onNext()
        vm.onReminderToggled(false)
        vm.onBack()
        vm.onMethodChosen(ContraceptiveMethod.CombinedPill)

        assertFalse(vm.uiState.value.reminderOn)
    }

    @Test
    fun `modifying a method keeps the reminder off`() = runTest {
        contraception.save(ContraceptionSettings(ContraceptiveMethod.ProgestinPill))
        val vm = viewModel()
        vm.onMethodChosen(ContraceptiveMethod.CombinedPill)

        assertFalse(vm.uiState.value.reminderOn)
    }
}
