package com.fernandoyz.lottie.presentation.dailylog

import com.fernandoyz.lottie.MainDispatcherRule
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.contraception.ContraceptionRepository
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveEvent
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.data.FailingDataStore
import com.fernandoyz.lottie.data.dailylog.FakeDailyLogDao
import com.fernandoyz.lottie.data.dailylog.LogLayoutRepository
import com.fernandoyz.lottie.data.history.FakeMenstruationRecordDao
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.DailyLogEditing
import com.fernandoyz.lottie.domain.LogCategory
import com.fernandoyz.lottie.domain.LogLayout
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstrualFlow
import com.fernandoyz.lottie.domain.model.Mood
import com.fernandoyz.lottie.domain.model.SexActivity
import com.fernandoyz.lottie.data.privacy.PrivacyRepository
import com.fernandoyz.lottie.domain.model.Symptom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

/** DAILY_LOG §3. Synthetic data only; never real user data. */
class DailyLogViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 6, 15)
    private val todayFlow = MutableStateFlow(today)

    private val dao = FakeDailyLogDao()
    private val repository = DailyLogRepository(dao)
    private val setupRepository = SetupRepository(InMemoryDataStore())
    private val historyRepository = HistoryRepository(FakeMenstruationRecordDao(), setupRepository)

    private val layoutRepository = LogLayoutRepository(InMemoryDataStore())

    private fun viewModel(date: LocalDate = today) =
        DailyLogViewModel(repository, historyRepository, setupRepository, layoutRepository, todayFlow, date, computeDispatcher = Dispatchers.Main)

    @Test
    fun `a day without log opens empty`() = runTest {
        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(DailyLog(today), state.log)
    }

    @Test
    fun `a day is read from the stored logs on the compute dispatcher`() = runTest {
        // smooth-ui: mapping every stored day to a log is heavy, so it must not run on the main thread.
        repository.save(DailyLog(today, flow = MenstrualFlow.Heavy))
        val compute = StandardTestDispatcher(testScheduler)
        val vm = DailyLogViewModel(repository, historyRepository, setupRepository, layoutRepository, todayFlow, today, computeDispatcher = compute)

        assertTrue(vm.uiState.value.isLoading)

        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertEquals(MenstrualFlow.Heavy, vm.uiState.value.log.flow)
    }

    @Test
    fun `a tap is saved at once`() = runTest {
        val vm = viewModel()

        vm.onEdit { DailyLogEditing.toggleMood(it, Mood.Calm) }

        assertEquals(setOf(Mood.Calm), vm.uiState.value.log.moods)
        assertEquals("Calm", dao.rows.value.getValue(today.toEpochDay()).moods)
    }

    @Test
    fun `unmarking everything deletes the day`() = runTest {
        val vm = viewModel()

        vm.onEdit { DailyLogEditing.toggleFlow(it, MenstrualFlow.Light) }
        vm.onEdit { DailyLogEditing.toggleFlow(it, MenstrualFlow.Light) }

        assertTrue(dao.rows.value.isEmpty())
    }

    @Test
    fun `a failed save shows the error and restores the previous state`() = runTest {
        val vm = viewModel()
        dao.failWrites = true

        vm.onEdit { DailyLogEditing.toggleMood(it, Mood.Sad) }

        assertTrue(vm.uiState.value.writeFailed)
        assertEquals(emptySet<Mood>(), vm.uiState.value.log.moods)
    }

    @Test
    fun `the previous day opens its own log`() = runTest {
        val yesterday = today.minusDays(1)
        repository.save(DailyLog(yesterday, flow = MenstrualFlow.Heavy))
        val vm = viewModel()

        vm.onPreviousDay()

        assertEquals(yesterday, vm.uiState.value.date)
        assertEquals(MenstrualFlow.Heavy, vm.uiState.value.log.flow)
    }

    @Test
    fun `it never moves to a future day`() = runTest {
        val vm = viewModel()

        vm.onNextDay()

        assertEquals(today, vm.uiState.value.date)
        assertFalse(vm.uiState.value.canGoNext)
    }

    // short-daily-log S2: Flow first while the menstruation lasts, registered or estimated.
    @Test
    fun `flow comes first on a menstruation day`() = runTest {
        historyRepository.add(LocalDate.of(2026, 5, 18), LocalDate.of(2026, 5, 21), today)

        assertEquals(LogCategory.Flow, viewModel(LocalDate.of(2026, 5, 19)).uiState.value.shownCategories.first())
        assertEquals(LogCategory.Levels, viewModel(LocalDate.of(2026, 6, 1)).uiState.value.shownCategories.first())
        // 18 May + 28 days: today is the first day of the estimated menstruation.
        assertEquals(LogCategory.Flow, viewModel(today).uiState.value.shownCategories.first())
    }

    @Test
    fun `cycle day is shown when there is a menstruation`() = runTest {
        historyRepository.add(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4), today)

        assertEquals(15, viewModel().uiState.value.cycleDay)
        assertNull(viewModel(LocalDate.of(2026, 5, 20)).uiState.value.cycleDay)
    }

    // DAILY_LOG §9.

    @Test
    fun `the log shows every card in the usual order by default`() = runTest {
        assertEquals(LogLayout.DEFAULT, viewModel().uiState.value.layout)
    }

    @Test
    fun `editing the categories changes only the draft until done`() = runTest {
        val vm = viewModel()

        vm.onEditCategories()
        vm.onCategoriesChanged { it.hide(LogCategory.Note).moveUp(LogCategory.Mood) }

        val draft = LogLayout.DEFAULT.hide(LogCategory.Note).moveUp(LogCategory.Mood)
        assertEquals(draft, vm.uiState.value.categoryDraft)
        assertEquals(LogLayout.DEFAULT, vm.uiState.value.layout)
        assertEquals(LogLayout.DEFAULT, layoutRepository.layout.first())

        vm.onCategoriesDone()

        assertNull(vm.uiState.value.categoryDraft)
        assertEquals(draft, vm.uiState.value.layout)
        assertEquals(draft, layoutRepository.layout.first())
    }

    @Test
    fun `cancel discards the changes`() = runTest {
        val vm = viewModel()

        vm.onEditCategories()
        vm.onCategoriesChanged { it.hide(LogCategory.Flow) }
        vm.onCategoriesCancel()

        assertNull(vm.uiState.value.categoryDraft)
        assertEquals(LogLayout.DEFAULT, vm.uiState.value.layout)
        assertEquals(LogLayout.DEFAULT, layoutRepository.layout.first())
    }

    @Test
    fun `reset asks first and then puts every card back in the usual order`() = runTest {
        layoutRepository.save(LogLayout.ALL.hide(LogCategory.Note).moveDown(LogCategory.Levels))
        val vm = viewModel()
        vm.onEditCategories()

        vm.onResetRequested()
        assertTrue(vm.uiState.value.confirmReset)
        vm.onResetDismissed()
        assertFalse(vm.uiState.value.confirmReset)
        assertEquals(LogLayout.ALL.hide(LogCategory.Note).moveDown(LogCategory.Levels), vm.uiState.value.categoryDraft)

        vm.onResetRequested()
        vm.onResetConfirmed()
        assertFalse(vm.uiState.value.confirmReset)
        assertEquals(LogLayout.DEFAULT, vm.uiState.value.categoryDraft)

        vm.onCategoriesDone()
        assertEquals(LogLayout.DEFAULT, layoutRepository.layout.first())
    }

    @Test
    fun `hiding a category keeps what was logged in it`() = runTest {
        repository.save(DailyLog(today, moods = setOf(Mood.Calm)))
        val vm = viewModel()

        vm.onEditCategories()
        vm.onCategoriesChanged { it.hide(LogCategory.Mood) }
        vm.onCategoriesDone()

        assertEquals(setOf(Mood.Calm), vm.uiState.value.log.moods)
        assertEquals("Calm", dao.rows.value.getValue(today.toEpochDay()).moods)
    }

    @Test
    fun `a failed save keeps the editor open and explains it`() = runTest {
        val vm = DailyLogViewModel(
            repository, historyRepository, setupRepository,
            LogLayoutRepository(FailingDataStore(failReads = false, failWrites = true)), todayFlow, today, computeDispatcher = Dispatchers.Main,
        )

        vm.onEditCategories()
        vm.onCategoriesChanged { it.hide(LogCategory.Symptoms) }
        vm.onCategoriesDone()

        assertTrue(vm.uiState.value.layoutSaveFailed)
        assertEquals(LogLayout.DEFAULT.hide(LogCategory.Symptoms), vm.uiState.value.categoryDraft)
        assertEquals(LogLayout.DEFAULT, vm.uiState.value.layout)
    }

    @Test
    fun `the quick row suggests what was logged lately`() = runTest {
        repository.save(DailyLog(today.minusDays(1), symptoms = setOf(Symptom.Cramps)))

        val state = viewModel().uiState.value

        assertEquals(listOf<Any>(Symptom.Cramps), state.quickOptions)
        assertFalse(state.quickByPhase)
    }

    @Test
    fun `without history there is no quick row`() = runTest {
        assertEquals(emptyList<Any>(), viewModel().uiState.value.quickOptions)
    }

    @Test
    fun `hiding sexual content removes its card and suggestions but keeps the layout`() = runTest {
        val privacy = PrivacyRepository(InMemoryDataStore())
        privacy.setHideSexualContent(true)
        repository.save(DailyLog(today.minusDays(1), moods = setOf(Mood.Calm), sex = setOf(SexActivity.Protected)))

        val state = DailyLogViewModel(repository, historyRepository, setupRepository, layoutRepository, todayFlow, today, privacy, computeDispatcher = Dispatchers.Main).uiState.value

        assertFalse(LogCategory.Sex in state.shownCategories)
        assertEquals(listOf<Any>(Mood.Calm), state.quickOptions)
        assertEquals(LogLayout.DEFAULT, state.layout)
    }

    @Test
    fun `after midnight the day that was today lets the user go to the next one`() = runTest {
        val vm = viewModel()
        assertFalse(vm.uiState.value.canGoNext)

        todayFlow.value = today.plusDays(1)

        assertEquals(today.plusDays(1), vm.uiState.value.today)
        assertEquals(today, vm.uiState.value.date)
        assertTrue(vm.uiState.value.canGoNext)
    }

    // contraception S3: the card is only there with a method, and asks for that day's event.
    private val contraceptionRepository = ContraceptionRepository(InMemoryDataStore())

    private fun contraceptionViewModel(date: LocalDate = today) = DailyLogViewModel(
        repository, historyRepository, setupRepository, layoutRepository, todayFlow, date,
        computeDispatcher = Dispatchers.Main, contraceptionSettings = contraceptionRepository.settings,
    )

    @Test
    fun `without a contraceptive method there is no contraception card`() = runTest {
        val state = contraceptionViewModel().uiState.value

        assertEquals(ContraceptiveMethod.None, state.contraceptionMethod)
        assertFalse(LogCategory.Contraception in state.shownCategories)
        assertNull(state.contraceptionEvent)
    }

    @Test
    fun `with a method the card asks for the event of the open day`() = runTest {
        contraceptionRepository.save(ContraceptionSettings(ContraceptiveMethod.Patch, startDate = today.minusDays(14)))
        val vm = contraceptionViewModel()

        assertTrue(LogCategory.Contraception in vm.uiState.value.shownCategories)
        assertEquals(ContraceptiveEvent.ChangePatch, vm.uiState.value.contraceptionEvent)

        // A day without an event: the card asks the generic question.
        vm.onPreviousDay()
        assertNull(vm.uiState.value.contraceptionEvent)
        assertTrue(LogCategory.Contraception in vm.uiState.value.shownCategories)
    }

    @Test
    fun `an injection logged on another day moves the next one`() = runTest {
        val start = LocalDate.of(2026, 3, 1)
        contraceptionRepository.save(ContraceptionSettings(ContraceptiveMethod.MonthlyInjection, startDate = start))
        repository.save(DailyLog(LocalDate.of(2026, 4, 10), contraception = true))

        // 30 days after the logged injection, not after the start (60 days after the start is 30 April).
        assertEquals(ContraceptiveEvent.Injection, contraceptionViewModel(LocalDate.of(2026, 5, 10)).uiState.value.contraceptionEvent)
        assertNull(contraceptionViewModel(LocalDate.of(2026, 4, 30)).uiState.value.contraceptionEvent)
        // Before the logged day, the schedule still counts from the start.
        assertEquals(ContraceptiveEvent.Injection, contraceptionViewModel(start.plusDays(30)).uiState.value.contraceptionEvent)
    }

    @Test
    fun `toggling contraception saves it for the day`() = runTest {
        contraceptionRepository.save(ContraceptionSettings(ContraceptiveMethod.ProgestinPill, startDate = today.minusDays(3)))
        val vm = contraceptionViewModel()
        assertEquals(ContraceptiveEvent.TakePill, vm.uiState.value.contraceptionEvent)

        vm.onEdit(DailyLogEditing::toggleContraception)

        assertTrue(vm.uiState.value.log.contraception)
        assertTrue(dao.rows.value.getValue(today.toEpochDay()).contraception)
        // The day's own mark never changes its own question.
        assertEquals(ContraceptiveEvent.TakePill, vm.uiState.value.contraceptionEvent)
    }

    @Test
    fun `each event has its question and other days ask the generic one`() {
        assertEquals(R.string.daily_log_contraception_take_pill, contraceptionQuestionRes(ContraceptiveEvent.TakePill))
        assertEquals(R.string.daily_log_contraception_change_patch, contraceptionQuestionRes(ContraceptiveEvent.ChangePatch))
        assertEquals(R.string.daily_log_contraception_injection, contraceptionQuestionRes(ContraceptiveEvent.InjectionSoon))
        assertEquals(R.string.daily_log_contraception_replacement, contraceptionQuestionRes(ContraceptiveEvent.Replacement))
        assertEquals(R.string.daily_log_contraception_any, contraceptionQuestionRes(null))
    }
}
