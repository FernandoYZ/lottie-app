package com.fernandoyz.lottie.presentation.calendar

import com.fernandoyz.lottie.MainDispatcherRule
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.dailylog.FakeDailyLogDao
import com.fernandoyz.lottie.data.history.FakeMenstruationRecordDao
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.HistoryChange
import com.fernandoyz.lottie.domain.CalendarMarks
import com.fernandoyz.lottie.domain.ContraceptionMark
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveEvent
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.domain.HistoryValidationError
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.domain.model.Mood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate
import java.time.YearMonth

/** Synthetic dates only; never real user data. */
class CalendarViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 6, 15)
    private val todayFlow = MutableStateFlow(today)
    private fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2026, month, dayOfMonth)

    private val dao = FakeMenstruationRecordDao()
    private val setupRepository = SetupRepository(InMemoryDataStore())
    private val historyRepository = HistoryRepository(dao, setupRepository)

    private val dailyLogRepository = DailyLogRepository(FakeDailyLogDao())

    // Dispatchers.Main is the test dispatcher, so the month data is ready without waiting.
    private fun viewModel() = CalendarViewModel(historyRepository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main)

    // Edits happen only in edit mode (CALENDAR_VIEW §2).
    private fun editingViewModel() = viewModel().also { it.onEditToggled() }

    @Test
    fun `logged days and the selected day log are known`() = runTest {
        val day = LocalDate.of(2026, 6, 10)
        dailyLogRepository.save(DailyLog(day, moods = setOf(Mood.Calm)))
        val vm = viewModel()

        vm.onDayLongPressed(day)

        assertEquals(setOf(day), vm.uiState.value.logs.keys)
        assertEquals(setOf(Mood.Calm), vm.uiState.value.selectedDayLog?.moods)
    }

    // contraception-calendar: the settings and the logs reach the calendar state.
    @Test
    fun `the contraceptive marks follow the method and the logs`() = runTest {
        val method = ContraceptiveMethod.MonthlyInjection
        val settings = MutableStateFlow(ContraceptionSettings(method, today.minusDays(30)))
        val vm = CalendarViewModel(historyRepository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main, settings)
        val injection = ContraceptionMark.Due(method, ContraceptiveEvent.Injection)
        assertEquals(mapOf(today to injection), vm.uiState.value.contraceptionMarks)

        dailyLogRepository.save(DailyLog(today, contraception = true))
        assertEquals(mapOf(today to ContraceptionMark.Done, today.plusDays(30) to injection), vm.uiState.value.contraceptionMarks)

        settings.value = ContraceptionSettings()
        assertEquals(emptyMap<LocalDate, ContraceptionMark>(), vm.uiState.value.contraceptionMarks)
    }

    // calendar-one-symbol: known from the method alone, with no menstruation registered yet.
    @Test
    fun `the legend hides the ovulation only while the method suppresses it`() = runTest {
        val settings = MutableStateFlow(ContraceptionSettings(ContraceptiveMethod.QuarterlyInjection, today))
        val vm = CalendarViewModel(historyRepository, setupRepository, dailyLogRepository, todayFlow, Dispatchers.Main, settings)
        assertEquals(true, vm.uiState.value.ovulationHidden)

        settings.value = ContraceptionSettings(ContraceptiveMethod.Iud, today, durationYears = 5)
        assertEquals(false, vm.uiState.value.ovulationHidden)

        settings.value = ContraceptionSettings()
        assertEquals(false, vm.uiState.value.ovulationHidden)
    }

    private suspend fun stored(): List<MenstruationRecord> = historyRepository.records.first()

    // smooth-ui S2: every month the calendar can show, the whole years of the "Año" view included, is ready.
    @Test
    fun `every calendar month is computed once when the data loads`() = runTest {
        historyRepository.add(LocalDate.of(2026, 3, 3), LocalDate.of(2026, 3, 7), LocalDate.of(2026, 6, 15))
        val state = viewModel().uiState.value

        assertEquals(YearMonth.of(2026, 1), state.monthData.keys.min())
        assertEquals(YearMonth.of(2027, 12), state.monthData.keys.max())
        val march = YearMonth.of(2026, 3)
        assertEquals(CalendarMarks.marksFor(march, state.records, state.estimate, state.today), state.marksFor(march))
        assertEquals(DayMark.Registered, state.marksFor(march)[LocalDate.of(2026, 3, 3)])
    }

    // past-periods S1: reaching the top loads one more year, computed with the rest.
    @Test
    fun `loading earlier adds a computed year before the first one`() = runTest {
        historyRepository.add(LocalDate.of(2026, 3, 3), LocalDate.of(2026, 3, 7), LocalDate.of(2026, 6, 15))
        val vm = viewModel()

        vm.onLoadEarlier()
        vm.onLoadEarlier()

        val state = vm.uiState.value
        assertEquals(YearMonth.of(2024, 3), state.loadedFrom)
        assertEquals(YearMonth.of(2024, 1), state.monthData.keys.min())
        assertEquals(YearMonth.of(2024, 3), state.months.first())
    }

    @Test
    fun `an old day loaded earlier can be registered in edit mode`() = runTest {
        historyRepository.add(LocalDate.of(2026, 3, 3), LocalDate.of(2026, 3, 7), LocalDate.of(2026, 6, 15))
        val vm = editingViewModel()
        repeat(15) { vm.onLoadEarlier() }

        vm.onDayTapped(LocalDate.of(2011, 5, 2))

        assertEquals(LocalDate.of(2011, 5, 2), stored().minOf { it.startDate })
        assertEquals(YearMonth.of(2011, 1), vm.uiState.value.monthData.keys.min())
    }

    // day-detail-actions: acting from the day detail closes it, writes and offers undo, without edit mode.
    @Test
    fun `started here from the day detail registers and offers undo`() = runTest {
        val vm = viewModel()
        vm.onDayTapped(day(6, 1))
        val action = vm.uiState.value.selectedDayActions.single()

        vm.onDetailAction(action)

        assertEquals(listOf(day(6, 1) to day(6, 6)), stored().map { it.startDate to it.endDate })
        assertEquals(null, vm.uiState.value.selectedDay)
        assertEquals(false, vm.uiState.value.isEditing)
        assertEquals(true, vm.uiState.value.undo != null)
    }

    @Test
    fun `delete from the day detail removes the menstruation and undo brings it back`() = runTest {
        historyRepository.add(day(5, 10), day(5, 14), today)
        val vm = viewModel()
        vm.onDayTapped(day(5, 10))

        vm.onDetailAction(vm.uiState.value.selectedDayActions.single())
        assertEquals(emptyList<MenstruationRecord>(), stored())

        vm.onUndo()
        assertEquals(listOf(day(5, 10) to day(5, 14)), stored().map { it.startDate to it.endDate })
    }

    @Test
    fun `opens on the current month and follows the shown month`() {
        val vm = viewModel()
        assertEquals(YearMonth.of(2026, 6), vm.uiState.value.month)

        vm.onMonthChanged(YearMonth.of(2026, 4))

        assertEquals(YearMonth.of(2026, 4), vm.uiState.value.month)
    }

    @Test
    fun `marks are available for any month shown while swiping`() = runTest {
        historyRepository.add(day(5, 30), day(6, 2), today)
        val vm = viewModel()

        assertEquals(DayMark.Registered, vm.uiState.value.marksFor(YearMonth.of(2026, 5))[day(5, 31)])
    }

    @Test
    fun `shows registered and estimated days with the 28 day default`() = runTest {
        historyRepository.add(day(6, 1), day(6, 4), today)
        val vm = viewModel()

        assertEquals(DayMark.Registered, vm.uiState.value.marksFor(YearMonth.of(2026, 6))[day(6, 2)])
        assertEquals(DayMark.Estimated, vm.uiState.value.marksFor(YearMonth.of(2026, 6))[day(6, 29)]) // 01/06 + 28
        assertEquals(DayMark.Estimated, vm.uiState.value.marksFor(YearMonth.of(2026, 6))[day(6, 30)])
    }

    @Test
    fun `tapping an empty day registers six days`() = runTest {
        val vm = editingViewModel()

        vm.onDayTapped(day(6, 10))

        assertEquals(listOf(MenstruationRecord(1, day(6, 10), day(6, 15))), stored())
    }

    @Test
    fun `the fill adapts to the mean of finished records`() = runTest {
        historyRepository.add(day(5, 1), day(5, 4), today) // 4 days
        val vm = editingViewModel()

        vm.onDayTapped(day(6, 1))

        assertEquals(day(6, 4), stored().first().endDate)
    }

    @Test
    fun `tapping a marked day ends the menstruation the day before`() = runTest {
        val vm = editingViewModel()
        vm.onDayTapped(day(6, 10))

        vm.onDayTapped(day(6, 13))

        assertEquals(day(6, 12), stored().single().endDate)
    }

    // undo-snackbars S2: no confirmation; "Deshacer" brings it back.
    @Test
    fun `tapping the start day deletes at once and undo brings it back`() = runTest {
        val vm = editingViewModel()
        vm.onDayTapped(day(6, 10))
        val added = stored().single()

        vm.onDayTapped(day(6, 10))
        assertTrue(stored().isEmpty())
        assertTrue(vm.uiState.value.undo is HistoryChange.Deleted)

        vm.onUndo()
        assertEquals(listOf(added), stored())
        assertNull(vm.uiState.value.undo)
    }

    @Test
    fun `adding offers undo and dismissing it keeps the change`() = runTest {
        val vm = editingViewModel()
        vm.onDayTapped(day(6, 10))
        assertTrue(vm.uiState.value.undo is HistoryChange.Added)

        vm.onUndoDismissed()

        assertNull(vm.uiState.value.undo)
        assertEquals(1, stored().size)
    }

    @Test
    fun `tapping an empty future day is rejected and stores nothing`() = runTest {
        val vm = editingViewModel()

        vm.onDayTapped(day(6, 20))

        assertEquals(HistoryValidationError.StartInFuture, vm.uiState.value.rejection)
        assertTrue(stored().isEmpty())
    }

    @Test
    fun `days auto-filled after today are shown as upcoming`() = runTest {
        val vm = editingViewModel()

        vm.onDayTapped(today)

        assertEquals(DayMark.Registered, vm.uiState.value.marksFor(YearMonth.of(2026, 6))[today])
        assertEquals(DayMark.Upcoming, vm.uiState.value.marksFor(YearMonth.of(2026, 6))[day(6, 20)])
    }

    @Test
    fun `long press opens the day detail with its cycle phase and changes nothing`() = runTest {
        historyRepository.add(day(5, 18), day(5, 21), today) // next start estimated 15/06, ovulation 01/06
        val vm = viewModel()

        vm.onDayLongPressed(day(6, 1))

        assertEquals(day(6, 1), vm.uiState.value.selectedDay)
        assertEquals(CyclePhase.Ovulation, vm.uiState.value.selectedDayInfo?.phase)
        // 29/06 is the ovulation of the repeated estimated cycle (PREDICTIONS §2).
        assertEquals(setOf(day(6, 1), day(6, 29)), vm.uiState.value.ovulationDaysFor(YearMonth.of(2026, 6)))
        assertEquals(1, stored().size)

        vm.onDismissDayDetail()
        assertNull(vm.uiState.value.selectedDay)
    }

    @Test
    fun `write failure is reported`() = runTest {
        val vm = editingViewModel()
        dao.failWrites = true

        vm.onDayTapped(day(6, 10))

        assertTrue(vm.uiState.value.writeFailed)
    }

    @Test
    fun `a tap outside edit mode opens the day detail and changes nothing`() = runTest {
        val vm = viewModel()

        vm.onDayTapped(day(6, 10))

        assertEquals(day(6, 10), vm.uiState.value.selectedDay)
        assertTrue(stored().isEmpty())
        assertEquals(false, vm.uiState.value.isEditing)
    }

    @Test
    fun `edit mode is entered and left with the same button`() = runTest {
        val vm = viewModel()

        vm.onEditToggled()
        assertTrue(vm.uiState.value.isEditing)
        vm.onDayTapped(day(6, 10))
        assertNull(vm.uiState.value.selectedDay)
        assertEquals(1, stored().size)

        vm.onEditToggled()
        assertEquals(false, vm.uiState.value.isEditing)
    }

    @Test
    fun `today follows a date change while the screen is open`() = runTest {
        historyRepository.add(day(6, 1), day(6, 4), today)
        val vm = viewModel()

        todayFlow.value = day(6, 16)

        assertEquals(day(6, 16), vm.uiState.value.today)
    }
}
