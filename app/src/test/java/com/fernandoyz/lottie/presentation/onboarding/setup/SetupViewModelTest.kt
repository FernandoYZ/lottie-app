package com.fernandoyz.lottie.presentation.onboarding.setup

import androidx.lifecycle.SavedStateHandle
import com.fernandoyz.lottie.MainDispatcherRule
import com.fernandoyz.lottie.data.FailingDataStore
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.history.FakeMenstruationRecordDao
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.domain.HistoryValidationError
import com.fernandoyz.lottie.domain.model.InitialSetup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Synthetic dates only; never real user data. */
class SetupViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 11, 19)
    private val zone = ZoneId.of("America/Lima")
    private val clock = Clock.fixed(today.atStartOfDay(zone).plusHours(10).toInstant(), zone)
    private fun day(month: Int, dayOfMonth: Int) = LocalDate.of(2026, month, dayOfMonth)
    private fun day(dayOfMonth: Int) = day(11, dayOfMonth)

    private val setupRepository = SetupRepository(InMemoryDataStore())
    private val historyRepository = HistoryRepository(FakeMenstruationRecordDao(), setupRepository)

    private fun viewModel(
        history: HistoryRepository = historyRepository,
        savedState: SavedStateHandle = SavedStateHandle(),
        clock: Clock = this.clock,
    ) = SetupViewModel(history, savedState, clock)

    /** What the system restores after process death: the saved values only, no live objects. */
    private fun restored(handle: SavedStateHandle) =
        SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })

    /** A clock the test can move forward, as when midnight passes with the screen open. */
    private class MovingClock(var now: Instant, private val zone: ZoneId) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MovingClock(now, zone)
        override fun instant(): Instant = now
    }
    private fun ranges(vm: SetupViewModel) = vm.uiState.value.menstruations.map { it.startDate to it.endDate }

    @Test
    fun `opens on the current month with nothing marked`() {
        val state = viewModel().uiState.value

        assertEquals(YearMonth.of(2026, 11), state.month)
        assertTrue(state.marks.isEmpty())
        assertFalse(state.canConfirm)
    }

    @Test
    fun `tapping the start fills six days`() {
        val vm = viewModel()

        vm.onDayTapped(day(2))

        assertEquals(listOf(day(2) to day(7)), ranges(vm))
        assertEquals((2..7).map(::day).toSet(), vm.uiState.value.marks.keys)
        assertTrue(vm.uiState.value.canConfirm)
    }

    @Test
    fun `tapping a marked day ends the menstruation the day before`() {
        val vm = viewModel()
        vm.onDayTapped(day(2))

        vm.onDayTapped(day(6))

        assertEquals(listOf(day(2) to day(5)), ranges(vm))
    }

    @Test
    fun `several menstruations can be marked and the fill adapts to them`() {
        val vm = viewModel()
        vm.onDayTapped(day(10, 5))
        vm.onDayTapped(day(10, 9)) // 05/10 - 08/10: 4 days

        vm.onMonthChanged(YearMonth.of(2026, 11))
        vm.onDayTapped(day(2))

        assertEquals(listOf(day(10, 5) to day(10, 8), day(2) to day(5)), ranges(vm).sortedBy { it.first })
    }

    @Test
    fun `tapping a start day removes only that menstruation`() {
        val vm = viewModel()
        vm.onDayTapped(day(10, 5))
        vm.onDayTapped(day(2))

        vm.onDayTapped(day(2))

        assertEquals(listOf(day(10, 5) to day(10, 10)), ranges(vm))
    }

    @Test
    fun `days after today are upcoming when starting today`() {
        val vm = viewModel()

        vm.onDayTapped(today)

        assertEquals(DayMark.Upcoming, vm.uiState.value.marks[day(24)])
    }

    @Test
    fun `future start is rejected`() {
        val vm = viewModel()

        vm.onDayTapped(day(20))

        assertEquals(HistoryValidationError.StartInFuture, vm.uiState.value.rejection)
        assertTrue(vm.uiState.value.menstruations.isEmpty())
    }

    @Test
    fun `confirm saves every marked menstruation to the history`() = runTest {
        val vm = viewModel()
        vm.onDayTapped(day(10, 5))
        vm.onDayTapped(day(2))
        vm.onDayTapped(day(6))

        vm.onConfirm()

        assertTrue(vm.uiState.value.isSaved)
        assertEquals(listOf(day(2), day(10, 5)), historyRepository.records.first().map { it.startDate })
        assertEquals(InitialSetup(day(2), day(5)), setupRepository.initialSetup.first())
    }

    @Test
    fun `save failure is reported and not shown as saved`() = runTest {
        val failing = SetupRepository(FailingDataStore(failWrites = true))
        val vm = viewModel(HistoryRepository(FakeMenstruationRecordDao(), failing))
        vm.onDayTapped(day(2))

        vm.onConfirm()

        assertTrue(vm.uiState.value.saveFailed)
        assertFalse(vm.uiState.value.isSaved)
    }

    @Test
    fun `marked days and the shown month survive process death`() {
        val savedState = SavedStateHandle()
        val before = viewModel(savedState = savedState)
        before.onMonthChanged(YearMonth.of(2026, 10))
        before.onDayTapped(day(10, 5))
        before.onDayTapped(day(10, 9)) // 05/10 - 08/10
        before.onDayTapped(day(10, 20)) // 20/10 - 23/10, the fill adapts to the first one

        val after = viewModel(savedState = restored(savedState))

        assertEquals(listOf(day(10, 5) to day(10, 8), day(10, 20) to day(10, 23)), ranges(after).sortedBy { it.first })
        assertEquals(YearMonth.of(2026, 10), after.uiState.value.month)
        assertTrue(after.uiState.value.canConfirm)
    }

    @Test
    fun `restored menstruations can still be edited`() {
        val savedState = SavedStateHandle()
        viewModel(savedState = savedState).onDayTapped(day(2))
        val after = viewModel(savedState = restored(savedState))

        after.onDayTapped(day(10, 5))
        after.onDayTapped(day(2)) // removes only the restored one

        assertEquals(listOf(day(10, 5) to day(10, 10)), ranges(after))
    }

    @Test
    fun `a tap uses the current day, not the day the screen opened`() {
        val movingClock = MovingClock(clock.instant(), zone)
        val vm = viewModel(clock = movingClock)

        movingClock.now = movingClock.now.plus(Duration.ofDays(1)) // midnight passed with the screen open
        vm.onDayTapped(day(20)) // tomorrow when the screen opened, today now

        assertEquals(day(20), vm.uiState.value.today)
        assertEquals(null, vm.uiState.value.rejection)
        assertEquals(listOf(day(20)), vm.uiState.value.menstruations.map { it.startDate })
    }

    @Test
    fun `resuming picks up a new day`() {
        val movingClock = MovingClock(clock.instant(), zone)
        val vm = viewModel(clock = movingClock)

        movingClock.now = movingClock.now.plus(Duration.ofDays(1))
        vm.onResumed()

        assertEquals(day(20), vm.uiState.value.today)
    }
}
