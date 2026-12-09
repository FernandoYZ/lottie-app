package com.fernandoyz.lottie.presentation.history

import kotlinx.coroutines.test.advanceUntilIdle

import kotlinx.coroutines.CompletableDeferred

import com.fernandoyz.lottie.domain.model.Symptom
import com.fernandoyz.lottie.domain.model.SexActivity
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import com.fernandoyz.lottie.MainDispatcherRule
import com.fernandoyz.lottie.data.FailingDataStore
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.dailylog.FakeDailyLogDao
import com.fernandoyz.lottie.data.history.FakeMenstruationRecordDao
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.HistoryChange
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.HomeHeadline
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.InitialSetup
import com.fernandoyz.lottie.domain.model.Mood
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

/** Synthetic dates only; never real user data. */
class HistoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 6, 15)
    private val todayFlow = MutableStateFlow(today)
    private val setupStart = LocalDate.of(2026, 6, 1)
    private val setupEnd = LocalDate.of(2026, 6, 4)

    private val dao = FakeMenstruationRecordDao()
    private val setupRepository = SetupRepository(InMemoryDataStore())
    private val repository = HistoryRepository(dao, setupRepository)
    private val dailyLogRepository = DailyLogRepository(FakeDailyLogDao())

    private suspend fun completeSetup() = setupRepository.save(InitialSetup(setupStart, setupEnd))

    @Test
    fun `home knows when today already has a log`() = runTest {
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)
        assertFalse(vm.uiState.value.hasTodayLog)

        dailyLogRepository.save(DailyLog(today, moods = setOf(Mood.Happy)))

        assertTrue(vm.uiState.value.hasTodayLog)
    }

    @Test
    fun `menstruation marked during setup is the first record`() = runTest {
        completeSetup()

        val state = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main).uiState.value

        assertFalse(state.isLoading)
        assertEquals(setupStart, state.records.single().startDate)
        assertEquals(setupEnd, state.records.single().endDate)
    }

    // A gap over 90 days leaves no mean, but no cycle was excluded: History must say so, not "all excluded".
    @Test
    fun `a cycle over 90 days is told apart from excluded cycles`() = runTest {
        repository.add(LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 6), today)
        repository.add(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5), today)
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        assertNull(vm.uiState.value.averageCycleLengthDays)
        assertTrue(vm.uiState.value.cyclesTooLong)
        assertFalse(vm.uiState.value.allCyclesExcluded)

        vm.onCycleExcludedChanged(LocalDate.of(2026, 1, 2), excluded = true)

        assertTrue(vm.uiState.value.allCyclesExcluded)
        assertFalse(vm.uiState.value.cyclesTooLong)
    }

    @Test
    fun `records are listed newest first`() = runTest {
        repository.add(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 5), today)
        repository.add(LocalDate.of(2026, 4, 2), LocalDate.of(2026, 4, 6), today)

        val state = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main).uiState.value

        assertEquals(listOf(LocalDate.of(2026, 4, 2), LocalDate.of(2026, 3, 1)), state.records.map { it.startDate })
    }

    @Test
    fun `load failure is reported`() {
        val failingRepository = HistoryRepository(dao, SetupRepository(FailingDataStore(failReads = true)))

        val state = HistoryViewModel(failingRepository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main).uiState.value

        assertTrue(state.loadFailed)
        assertFalse(state.isLoading)
    }

    @Test
    fun `a single record uses the 28 day default and is approximate`() = runTest {
        completeSetup() // 01/06 - 04/06, 4 days

        val estimate = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main).uiState.value.estimate!!

        assertEquals(LocalDate.of(2026, 6, 29), estimate.start)
        assertEquals(LocalDate.of(2026, 7, 2), estimate.end)
        assertTrue(estimate.isApproximate)
    }

    @Test
    fun `estimate adapts when a second start is registered`() = runTest {
        completeSetup()
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        repository.add(LocalDate.of(2026, 5, 2), LocalDate.of(2026, 5, 5), today) // 30 days before 01/06

        assertEquals(LocalDate.of(2026, 7, 1), vm.uiState.value.estimate?.start)
        assertFalse(vm.uiState.value.estimate!!.isApproximate)
    }

    @Test
    fun `estimate follows a manual cycle length`() = runTest {
        completeSetup()
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        setupRepository.setManualCycleLength(30)

        assertEquals(LocalDate.of(2026, 7, 1), vm.uiState.value.estimate?.start)
    }

    @Test
    fun `today's cycle day and phase are shown`() = runTest {
        completeSetup() // 01/06 - 04/06, next start estimated 29/06, ovulation 15/06 = today

        val status = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main).uiState.value.homeStatus

        assertEquals(15, status.cycleDay)
        assertEquals(CyclePhase.Ovulation, status.phase)
        assertEquals(HomeHeadline.OvulationToday, status.headline)
    }

    @Test
    fun `start button registers today filled with the period length`() = runTest {
        completeSetup() // 4 day menstruation, so the fill is 4 days
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onMainActionTapped()

        val latest = vm.uiState.value.records.first()
        assertEquals(today, latest.startDate)
        assertEquals(LocalDate.of(2026, 6, 18), latest.endDate)
    }

    @Test
    fun `finish button ends the ongoing menstruation today`() = runTest {
        repository.add(LocalDate.of(2026, 6, 13), LocalDate.of(2026, 6, 18), today)
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onMainActionTapped()

        assertEquals(today, vm.uiState.value.records.single().endDate)
    }

    // undo-snackbars S1: Home taps can be undone.
    @Test
    fun `starting the menstruation offers undo and undoing removes it`() = runTest {
        completeSetup()
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onMainActionTapped()
        assertEquals(2, repository.records.first().size)
        assertTrue(vm.uiState.value.undo is HistoryChange.Added)

        vm.onUndo()

        assertEquals(1, repository.records.first().size)
        assertNull(vm.uiState.value.undo)
    }

    @Test
    fun `finishing the menstruation offers undo and undoing puts the end back`() = runTest {
        repository.add(LocalDate.of(2026, 6, 13), LocalDate.of(2026, 6, 18), today)
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onMainActionTapped()
        assertTrue(vm.uiState.value.undo is HistoryChange.Changed)
        vm.onUndo()

        assertEquals(LocalDate.of(2026, 6, 18), repository.records.first().single().endDate)
    }

    // home-less-text: no confirmation for a one day menstruation, "Deshacer" protects it.
    @Test
    fun `finishing on the start day saves a one day menstruation at once and offers undo`() = runTest {
        repository.add(today, LocalDate.of(2026, 6, 20), today)
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onMainActionTapped()

        assertEquals(today, vm.uiState.value.records.single().endDate)
        assertTrue(vm.uiState.value.undo is HistoryChange.Changed)

        vm.onUndo()
        assertEquals(LocalDate.of(2026, 6, 20), repository.records.first().single().endDate)
    }

    @Test
    fun `no records means no estimate`() = runTest {
        completeSetup()
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.uiState.value.records.forEach { repository.delete(it.id) }

        assertNull(vm.uiState.value.estimate)
    }

    @Test
    fun `home shows the current week from monday to sunday`() {
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        assertEquals((15..21).map { LocalDate.of(2026, 6, it) }, vm.uiState.value.week) // 15/06/2026 is a Monday
    }

    /** home-ux: the mood is logged from Home with one tap; the same tap again clears it, keeping the rest of the log. */
    @Test
    fun `the mood of today is saved from home and cleared by tapping it again`() = runTest {
        dailyLogRepository.save(DailyLog(today, symptoms = setOf(Symptom.Cramps)))
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onTodayMood(4)
        assertEquals(4, dailyLogRepository.logs.first()[today]?.moodLevel)
        assertEquals(setOf(Symptom.Cramps), dailyLogRepository.logs.first()[today]?.symptoms)

        vm.onTodayMood(4)
        assertNull(dailyLogRepository.logs.first()[today]?.moodLevel)
        assertEquals(setOf(Symptom.Cramps), dailyLogRepository.logs.first()[today]?.symptoms)
    }

    // home-actions S2: the buttons act on the focused past day, so a forgotten start can be marked from Home.
    @Test
    fun `the start button on a focused past day starts the menstruation on that day and offers undo`() = runTest {
        completeSetup() // 4 day menstruation, so the fill is 4 days
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)
        val yesterday = today.minusDays(1)
        vm.onDayFocused(yesterday)

        vm.onMainActionTapped()

        val latest = vm.uiState.value.records.first()
        assertEquals(yesterday, latest.startDate)
        assertEquals(LocalDate.of(2026, 6, 17), latest.endDate)
        assertTrue(vm.uiState.value.undo is HistoryChange.Added)
    }

    @Test
    fun `a focused future day has no menstruation button`() = runTest {
        completeSetup()
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)
        vm.onDayFocused(today.plusDays(2))

        assertNull(vm.uiState.value.menstruationButton)
        vm.onMainActionTapped()
        assertEquals(1, repository.records.first().size)
    }

    // home-actions S1: the third button logs sex, the contraception or symptoms on the action day, keeping the rest.
    @Test
    fun `sex and symptoms are toggled on the focused day keeping the rest of its log`() = runTest {
        val yesterday = today.minusDays(1)
        dailyLogRepository.save(DailyLog(yesterday, moods = setOf(Mood.Happy)))
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)
        vm.onDayFocused(yesterday)

        vm.onSexToggled(SexActivity.Protected)
        vm.onSymptomToggled(Symptom.Cramps)
        assertEquals(setOf(SexActivity.Protected), dailyLogRepository.logs.first()[yesterday]?.sex)
        assertEquals(setOf(Symptom.Cramps), dailyLogRepository.logs.first()[yesterday]?.symptoms)
        assertEquals(setOf(Mood.Happy), dailyLogRepository.logs.first()[yesterday]?.moods)

        vm.onSexToggled(SexActivity.Protected)
        assertEquals(emptySet<SexActivity>(), dailyLogRepository.logs.first()[yesterday]?.sex)
        assertNull(dailyLogRepository.logs.first()[today])
    }

    // The quick log follows the daily log's exclusive options: "None" and "All good" rule out the rest.
    @Test
    fun `quick sex and symptoms keep their exclusive options exclusive`() = runTest {
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onSexToggled(SexActivity.None)
        vm.onSexToggled(SexActivity.Protected)
        vm.onSymptomToggled(Symptom.AllGood)
        vm.onSymptomToggled(Symptom.Headache)
        assertEquals(setOf(SexActivity.Protected), dailyLogRepository.logs.first()[today]?.sex)
        assertEquals(setOf(Symptom.Headache), dailyLogRepository.logs.first()[today]?.symptoms)

        vm.onSexToggled(SexActivity.None)
        vm.onSymptomToggled(Symptom.AllGood)
        assertEquals(setOf(SexActivity.None), dailyLogRepository.logs.first()[today]?.sex)
        assertEquals(setOf(Symptom.AllGood), dailyLogRepository.logs.first()[today]?.symptoms)
    }

    @Test
    fun `two quick toggles on the same day both stay saved`() = runTest {
        val dao = FakeDailyLogDao()
        val gate = CompletableDeferred<Unit>()
        dao.beforeWrite = { gate.await() }
        val logs = DailyLogRepository(dao)
        val vm = HistoryViewModel(repository, setupRepository, logs, todayFlow, Dispatchers.Main)

        vm.onSexToggled(SexActivity.Protected)
        vm.onSymptomToggled(Symptom.Cramps)
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(setOf(SexActivity.Protected), logs.logs.first()[today]?.sex)
        assertEquals(setOf(Symptom.Cramps), logs.logs.first()[today]?.symptoms)
    }

    @Test
    fun `the contraception of today is marked and unmarked from home`() = runTest {
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onContraceptionToggled()
        assertTrue(dailyLogRepository.logs.first()[today]!!.contraception)
        vm.onContraceptionToggled()
        assertFalse(dailyLogRepository.logs.first()[today]?.contraception ?: false)
    }

    @Test
    fun `the third button is sex, or contraception or symptoms when sexual content is hidden`() = runTest {
        val hidden = MutableStateFlow(false)
        val method = MutableStateFlow(ContraceptionSettings())
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main, method, hidden)
        assertEquals(QuickLog.Sex, vm.uiState.value.quickLog)

        hidden.value = true
        assertEquals(QuickLog.Symptoms, vm.uiState.value.quickLog)

        method.value = ContraceptionSettings(method = ContraceptiveMethod.CombinedPill)
        assertEquals(QuickLog.Contraception, vm.uiState.value.quickLog)
    }

    /** home-day-focus: focusing a week day shows Home from that day; today, or "Volver a hoy", clears it. */
    @Test
    fun `focusing a week day shows home from that day without opening its detail`() = runTest {
        repository.add(LocalDate.of(2026, 6, 13), LocalDate.of(2026, 6, 16), today)
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onDayFocused(LocalDate.of(2026, 6, 14))

        assertEquals(LocalDate.of(2026, 6, 14), vm.uiState.value.focusedDay)
        assertEquals(HomeHeadline.MenstruationDay(2), vm.uiState.value.focusStatus.headline)
        assertNull(vm.uiState.value.selectedDay)

        vm.onDayFocused(today)
        assertNull(vm.uiState.value.focusedDay)
        assertEquals(vm.uiState.value.homeStatus, vm.uiState.value.focusStatus)

        vm.onDayFocused(LocalDate.of(2026, 6, 14))
        vm.onFocusToday()
        assertNull(vm.uiState.value.focusedDay)
    }

    @Test
    fun `tapping a week day opens its detail and changes nothing`() = runTest {
        repository.add(LocalDate.of(2026, 6, 13), LocalDate.of(2026, 6, 16), today)
        dailyLogRepository.save(DailyLog(LocalDate.of(2026, 6, 14), moods = setOf(Mood.Happy)))
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onDayTapped(LocalDate.of(2026, 6, 14))

        assertEquals(LocalDate.of(2026, 6, 14), vm.uiState.value.selectedDay)
        assertEquals(2, vm.uiState.value.selectedDayInfo?.cycleDay)
        assertEquals(setOf(Mood.Happy), vm.uiState.value.selectedDayLog?.moods)
        assertEquals(LocalDate.of(2026, 6, 16), vm.uiState.value.records.single().endDate)

        vm.onDismissDayDetail()
        assertNull(vm.uiState.value.selectedDay)
    }

    @Test
    fun `the main action changes nothing when the menstruation already ends today`() = runTest {
        repository.add(LocalDate.of(2026, 6, 12), today, today)
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onMainActionTapped()

        assertEquals(today, vm.uiState.value.records.single().endDate)
    }

    @Test
    fun `history averages come from the history only`() = runTest {
        repository.add(LocalDate.of(2026, 5, 4), LocalDate.of(2026, 5, 8), today)
        repository.add(LocalDate.of(2026, 6, 3), LocalDate.of(2026, 6, 6), today)
        setupRepository.setManualCycleLength(35)
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        assertEquals(30, vm.uiState.value.averageCycleLengthDays)
        assertEquals(5, vm.uiState.value.averagePeriodLengthDays) // 5 and 4 days, rounded half up
        assertEquals(2, vm.uiState.value.cycles.size)
    }

    @Test
    fun `moving a late estimate to tomorrow ends the delay on Home`() = runTest {
        repository.add(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 5), today)
        repository.add(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 5), today)
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)
        assertTrue(vm.uiState.value.canDelay)

        vm.onDelayToTomorrow()

        val state = vm.uiState.value
        assertEquals(today.plusDays(1), state.estimate?.start)
        assertEquals(HomeHeadline.PeriodIn(1), state.homeStatus.headline)
        assertFalse(state.canDelay)
    }

    @Test
    fun `an excluded cycle leaves the means and can be counted again`() = runTest {
        repository.add(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 5), today)
        repository.add(LocalDate.of(2026, 4, 2), LocalDate.of(2026, 4, 6), today)
        repository.add(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 5), today)
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)
        assertEquals(31, vm.uiState.value.averageCycleLengthDays)

        vm.onCycleExcludedChanged(LocalDate.of(2026, 3, 1), excluded = true)
        assertEquals(29, vm.uiState.value.averageCycleLengthDays)
        assertEquals(setOf(LocalDate.of(2026, 3, 1)), vm.uiState.value.excludedStarts)
        assertEquals(LocalDate.of(2026, 5, 30), vm.uiState.value.estimate?.start)

        vm.onCycleExcludedChanged(LocalDate.of(2026, 3, 1), excluded = false)
        assertEquals(31, vm.uiState.value.averageCycleLengthDays)
    }

    @Test
    fun `the current cycle cannot be excluded`() = runTest {
        repository.add(LocalDate.of(2026, 4, 2), LocalDate.of(2026, 4, 6), today)
        repository.add(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 5), today)
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

        vm.onCycleExcludedChanged(LocalDate.of(2026, 5, 1), excluded = true)

        assertEquals(emptySet<Long>(), setupRepository.predictionAdjustments.first().excludedRecordIds)
    }

    @Test
    fun `today follows a date change while the screen is open`() = runTest {
        val tomorrow = today.plusDays(1)
        dailyLogRepository.save(DailyLog(tomorrow, moods = setOf(Mood.Happy)))
        val vm = HistoryViewModel(repository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)
        assertFalse(vm.uiState.value.hasTodayLog)

        todayFlow.value = tomorrow

        assertEquals(tomorrow, vm.uiState.value.today)
        assertTrue(vm.uiState.value.hasTodayLog)
    }
}
