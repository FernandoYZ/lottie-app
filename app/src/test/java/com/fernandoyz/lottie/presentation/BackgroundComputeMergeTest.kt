package com.fernandoyz.lottie.presentation

import com.fernandoyz.lottie.MainDispatcherRule
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.dailylog.FakeDailyLogDao
import com.fernandoyz.lottie.data.history.FakeMenstruationRecordDao
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.presentation.calendar.CalendarViewModel
import com.fernandoyz.lottie.presentation.history.HistoryViewModel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Smooth UI S2-S3: user actions made while the background computation is pending survive its result. */
class BackgroundComputeMergeTest {
    @get:Rule val main = MainDispatcherRule()
    private val today = LocalDate.of(2026, 6, 15)
    private val zone = ZoneId.of("America/Lima")
    private val clock = Clock.fixed(today.atStartOfDay(zone).plusHours(10).toInstant(), zone)
    private val setup = SetupRepository(InMemoryDataStore())
    private val history = HistoryRepository(FakeMenstruationRecordDao(), setup)
    private val logs = DailyLogRepository(FakeDailyLogDao())

    @Test
    fun calendarUserStateSurvivesPendingEmission() = runTest {
        history.add(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4), today)
        val compute = StandardTestDispatcher(testScheduler)
        val vm = CalendarViewModel(history, setup, logs, clock, compute)
        assertTrue(vm.uiState.value.isLoading)
        vm.onStartEditing()
        vm.onMonthChanged(YearMonth.of(2026, 3))
        testScheduler.advanceUntilIdle()
        val s = vm.uiState.value
        assertFalse(s.isLoading)
        assertTrue(s.isEditing)
        assertEquals(YearMonth.of(2026, 3), s.month)
        assertEquals(1, s.records.size)
        assertTrue(s.monthData.isNotEmpty())
    }

    @Test
    fun historySelectionSurvivesPendingEmission() = runTest {
        history.add(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4), today)
        val compute = StandardTestDispatcher(testScheduler)
        val vm = HistoryViewModel(history, setup, logs, clock, compute)
        testScheduler.advanceUntilIdle()
        vm.onDayTapped(LocalDate.of(2026, 6, 10))
        setup.setManualCycleLength(30)
        testScheduler.advanceUntilIdle()
        val s = vm.uiState.value
        assertEquals(LocalDate.of(2026, 6, 10), s.selectedDay)
        assertEquals(LocalDate.of(2026, 7, 1), s.estimate!!.start)
    }
}
