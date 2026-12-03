package com.fernandoyz.lottie.presentation.settings

import com.fernandoyz.lottie.MainDispatcherRule
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.contraception.ContraceptionRepository
import com.fernandoyz.lottie.data.history.FakeMenstruationRecordDao
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.privacy.DataEraser
import com.fernandoyz.lottie.data.privacy.PrivacyRepository
import com.fernandoyz.lottie.data.reminders.ReminderRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.ReminderSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** contraception S1: the method picked in Settings and the data it needs. Synthetic values only. */
class SettingsContraceptionTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val start = LocalDate.of(2026, 11, 3)
    private val setup = SetupRepository(InMemoryDataStore())
    private val reminders = ReminderRepository(InMemoryDataStore())
    private val contraception = ContraceptionRepository(InMemoryDataStore())
    private val scheduled = mutableListOf<ReminderSettings>()

    private fun settingsViewModel() = SettingsViewModel(
        setup,
        HistoryRepository(FakeMenstruationRecordDao(), setup),
        reminders,
        PrivacyRepository(InMemoryDataStore()),
        DataEraser(clearDatabase = {}, dataStore = InMemoryDataStore(), cancelReminders = {}),
        scheduled::add,
        contraceptionRepository = contraception,
    )

    /** home-actions S3: the method is now saved from its own screen. */
    private fun viewModel() = ContraceptionViewModel(contraception, reminders, scheduled::add)

    /** Fills the steps with [form] from the first one and presses "Guardar", as the screen does. */
    private fun ContraceptionViewModel.onContraceptionSaved(form: ContraceptionForm) {
        while (onBack()) Unit
        onMethodChosen(form.method)
        form.startDate?.let(::onStartDateChosen)
        onPillTypeChosen(form.pillType)
        onYearsChanged(form.yearsInput)
        onIntervalChanged(form.intervalInput)
        repeat(ContraceptionStep.entries.size) { onNext() }
        onSave()
    }

    @Test
    fun `a combined pill is saved with the pack start and its type, and reminders are rescheduled`() = runTest {
        val settingsVm = settingsViewModel()
        val vm = viewModel()

        vm.onContraceptionSaved(ContraceptionForm(ContraceptiveMethod.CombinedPill, start, PillType.Days24Plus4))

        assertEquals(
            ContraceptionSettings(ContraceptiveMethod.CombinedPill, start, pillActiveDays = 24, pillBreakDays = 4),
            contraception.settings.first(),
        )
        assertEquals(1, scheduled.size)
        assertEquals(ContraceptiveMethod.CombinedPill, settingsVm.uiState.value.contraception.method)
    }

    @Test
    fun `continuous pills are 28 days without a break`() = runTest {
        viewModel().onContraceptionSaved(ContraceptionForm(ContraceptiveMethod.CombinedPill, start, PillType.Continuous28))

        val saved = contraception.settings.first()
        assertEquals(28, saved.pillActiveDays)
        assertEquals(0, saved.pillBreakDays)
    }

    @Test
    fun `an implant is saved with its years of duration`() = runTest {
        viewModel().onContraceptionSaved(ContraceptionForm(ContraceptiveMethod.Implant, start, yearsInput = " 3 "))

        assertEquals(ContraceptionSettings(ContraceptiveMethod.Implant, start, durationYears = 3), contraception.settings.first())
    }

    @Test
    fun `years outside 1 to 12 are rejected and nothing is saved`() = runTest {
        val vm = viewModel()

        listOf("0", "13", "", "dos").forEach { years ->
            val form = ContraceptionForm(ContraceptiveMethod.Iud, start, yearsInput = years)
            assertNull(form.toSettings())
            vm.onContraceptionSaved(form)
        }

        assertEquals(ContraceptiveMethod.None, contraception.settings.first().method)
        assertTrue(ContraceptionForm(ContraceptiveMethod.Iud, start, yearsInput = "13").yearsError)
        assertEquals(12, ContraceptionForm(ContraceptiveMethod.Iud, start, yearsInput = "12").toSettings()?.durationYears)
    }

    @Test
    fun `a custom interval outside 1 to 120 days is rejected`() = runTest {
        val vm = viewModel()

        vm.onContraceptionSaved(ContraceptionForm(ContraceptiveMethod.Custom, start, intervalInput = "121"))
        assertEquals(ContraceptiveMethod.None, contraception.settings.first().method)
        assertTrue(ContraceptionForm(ContraceptiveMethod.Custom, start, intervalInput = "0").intervalError)

        vm.onContraceptionSaved(ContraceptionForm(ContraceptiveMethod.Custom, start, intervalInput = "120"))
        assertEquals(ContraceptionSettings(ContraceptiveMethod.Custom, start, customIntervalDays = 120), contraception.settings.first())
    }

    @Test
    fun `every method except none and the minipill needs its start day`() = runTest {
        ContraceptiveMethod.entries.filter { it != ContraceptiveMethod.None && it != ContraceptiveMethod.ProgestinPill }.forEach { method ->
            assertNull(method.name, ContraceptionForm(method, startDate = null, yearsInput = "5", intervalInput = "30").toSettings())
        }
    }

    /** contraception S1: the minipill needs no data. */
    @Test
    fun `the minipill saves without a start day`() = runTest {
        assertEquals(ContraceptionSettings(ContraceptiveMethod.ProgestinPill), ContraceptionForm(ContraceptiveMethod.ProgestinPill).toSettings())
        assertEquals(false, ContraceptionForm(ContraceptiveMethod.ProgestinPill).needsStartDate)
    }

    @Test
    fun `none clears the previous method's data`() = runTest {
        contraception.save(ContraceptionSettings(ContraceptiveMethod.Implant, start, durationYears = 3))
        val vm = viewModel()

        // A start day left over from the previous choice does not count.
        vm.onContraceptionSaved(ContraceptionForm(ContraceptiveMethod.None, start, yearsInput = "3"))

        assertEquals(ContraceptionSettings(), contraception.settings.first())
    }

    @Test
    fun `data of another method is not saved`() = runTest {
        viewModel().onContraceptionSaved(
            ContraceptionForm(ContraceptiveMethod.Patch, start, PillType.Days24Plus4, yearsInput = "3", intervalInput = "40"),
        )

        assertEquals(ContraceptionSettings(ContraceptiveMethod.Patch, start), contraception.settings.first())
    }

    @Test
    fun `the form opens with the saved method and its data`() = runTest {
        val saved = ContraceptionSettings(ContraceptiveMethod.CombinedPill, start, pillActiveDays = 24, pillBreakDays = 4)

        assertEquals(ContraceptionForm(ContraceptiveMethod.CombinedPill, start, PillType.Days24Plus4), ContraceptionForm.from(saved))
        assertEquals(
            ContraceptionForm(ContraceptiveMethod.Custom, start, intervalInput = "45"),
            ContraceptionForm.from(ContraceptionSettings(ContraceptiveMethod.Custom, start, customIntervalDays = 45)),
        )
    }
}
