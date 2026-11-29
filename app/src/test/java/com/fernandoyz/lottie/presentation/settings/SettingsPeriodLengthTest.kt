package com.fernandoyz.lottie.presentation.settings

import com.fernandoyz.lottie.MainDispatcherRule
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.history.FakeMenstruationRecordDao
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.privacy.DataEraser
import com.fernandoyz.lottie.data.privacy.PrivacyRepository
import com.fernandoyz.lottie.data.reminders.ReminderRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.LengthValidation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** PREDICTIONS §6 from Settings. Synthetic values only. */
class SettingsPeriodLengthTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val setup = SetupRepository(InMemoryDataStore())

    private fun viewModel() = SettingsViewModel(
        setup, HistoryRepository(FakeMenstruationRecordDao(), setup), ReminderRepository(InMemoryDataStore()),
        PrivacyRepository(InMemoryDataStore()), DataEraser({}, InMemoryDataStore(), {}), {},
    )

    @Test
    fun `out of range values show their error and block saving`() = runTest {
        val vm = viewModel()

        vm.onPeriodLengthChanged("13")
        vm.onLutealLengthChanged("7")

        assertEquals(LengthValidation.OutOfRange, vm.uiState.value.periodLengthError)
        assertEquals(LengthValidation.OutOfRange, vm.uiState.value.lutealLengthError)
        assertFalse(vm.uiState.value.canSave)
    }

    @Test
    fun `the menstruation must be shorter than the cycle in use`() = runTest {
        val vm = viewModel()
        vm.onCycleLengthChanged("10")

        vm.onPeriodLengthChanged("10")

        assertEquals(LengthValidation.NotShorterThanCycle, vm.uiState.value.periodLengthError)
    }

    @Test
    fun `saving stores the three fields and empty ones are calculated again`() = runTest {
        val vm = viewModel()
        vm.onPeriodLengthChanged("7")
        vm.onLutealLengthChanged("12")
        assertTrue(vm.uiState.value.canSave)

        vm.onSave()

        val stored = setup.predictionAdjustments.first()
        assertEquals(7, stored.periodDays)
        assertEquals(12, stored.lutealDays)
        assertNull(setup.manualCycleLengthDays.first())
        assertFalse(vm.uiState.value.canSave)

        vm.onPeriodLengthChanged("")
        vm.onSave()
        assertNull(setup.predictionAdjustments.first().periodDays)
    }

    // settings-cycle-editing: "Cancelar" appears with unsaved changes and puts the saved values back.
    @Test
    fun `cancel puts back the saved values`() = runTest {
        val vm = viewModel()
        vm.onCycleLengthChanged("30")
        vm.onPeriodLengthChanged("7")
        vm.onSave()
        assertFalse(vm.uiState.value.hasUnsavedChanges)

        vm.onCycleLengthChanged("31")
        vm.onPeriodLengthChanged("")
        vm.onLutealLengthChanged("abc")
        assertTrue(vm.uiState.value.hasUnsavedChanges)

        vm.onCancelCycleEdits()

        val state = vm.uiState.value
        assertEquals("30", state.cycleLengthInput)
        assertEquals("7", state.periodLengthInput)
        assertEquals("", state.lutealLengthInput)
        assertFalse(state.hasUnsavedChanges)
        assertNull(state.lutealLengthError)
        assertEquals(30, setup.manualCycleLengthDays.first())
    }
}
