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
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** undo-snackbars: verifier probes kept as regression tests. Synthetic data only. */
class CalendarUndoTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val today = LocalDate.of(2026, 6, 15)
    private val zone = ZoneId.of("America/Lima")
    private val clock = Clock.fixed(today.atStartOfDay(zone).plusHours(10).toInstant(), zone)
    private fun day(m: Int, d: Int) = LocalDate.of(2026, m, d)
    private val dao = FakeMenstruationRecordDao()
    private val setup = SetupRepository(InMemoryDataStore())
    private val history = HistoryRepository(dao, setup)
    private fun vm() = CalendarViewModel(history, setup, DailyLogRepository(FakeDailyLogDao()), clock, Dispatchers.Main).also { it.onEditToggled() }
    private suspend fun stored() = history.records.first()

    @Test fun `a later add replaces the delete undo, so the stale delete is not undone`() = runTest {
        val vm = vm()
        vm.onDayTapped(day(5, 1)); vm.onDayTapped(day(6, 10))
        val may = stored().first { it.startDate == day(5, 1) }
        vm.onDayTapped(day(5, 1))
        assertTrue(vm.uiState.value.undo is HistoryChange.Deleted)
        vm.onDayTapped(day(4, 1))
        assertTrue(vm.uiState.value.undo is HistoryChange.Added)
        vm.onUndo()
        assertTrue(stored().none { it.startDate == day(4, 1) })
        assertTrue(stored().none { it.id == may.id })
    }

    @Test fun `delete then undo keeps the id and its exclusion`() = runTest {
        val vm = vm()
        vm.onDayTapped(day(5, 1)); vm.onDayTapped(day(6, 10))
        val may = stored().first { it.startDate == day(5, 1) }
        setup.setCycleExcluded(may.id, true)
        vm.onDayTapped(day(5, 1)); vm.onUndo()
        assertEquals(may, stored().first { it.startDate == day(5, 1) })
        assertTrue(may.id in setup.predictionAdjustments.first().excludedRecordIds)
        assertNull(vm.uiState.value.rejection); assertEquals(false, vm.uiState.value.writeFailed)
    }

    @Test fun `stale changed undo that breaks rules shows rejection and writes nothing`() = runTest {
        val vm = vm()
        vm.onDayTapped(day(6, 1))
        val june = stored().single()
        vm.onDayTapped(june.endDate!!.minusDays(1))
        assertTrue(vm.uiState.value.undo is HistoryChange.Changed)
        val newEnd = stored().single().endDate!!
        history.add(newEnd.plusDays(1), newEnd.plusDays(1), today)
        val before = stored()
        vm.onUndo()
        assertEquals(HistoryValidationError.Overlap, vm.uiState.value.rejection)
        assertEquals(before, stored())
        assertNull(vm.uiState.value.undo)
    }

    // Verifier advisory 2: "Deshacer" waits while another write runs.
    @Test fun `undo does nothing while a write is running`() = runTest {
        val vm = vm()
        vm.onDayTapped(day(6, 10))
        dao.blockWrites = true
        vm.onDayTapped(day(5, 1))
        assertTrue(vm.uiState.value.isWriting)

        vm.onUndo()

        assertTrue(vm.uiState.value.undo != null)
        dao.blockWrites = false
    }
}
