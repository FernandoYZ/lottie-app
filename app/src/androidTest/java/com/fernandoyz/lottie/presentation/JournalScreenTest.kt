package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.PeriodEstimation
import com.fernandoyz.lottie.domain.SummaryRange
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.dailylog.DailyLogScreen
import com.fernandoyz.lottie.presentation.dailylog.DailyLogSummary
import com.fernandoyz.lottie.presentation.dailylog.DailyLogUiState
import com.fernandoyz.lottie.presentation.history.CycleSummaryScreen
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** DAILY_LOG §11. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class JournalScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int) = context.getString(id)
    private val today = LocalDate.of(2026, 7, 10)

    @Test
    fun theJournalCardSavesItsTitle() {
        var state by mutableStateOf(DailyLogUiState(today, today, isLoading = false))
        composeRule.setContent {
            LottieTheme {
                DailyLogScreen(
                    uiState = state, onBack = {}, onPreviousDay = {}, onNextDay = {}, onRetry = {},
                    onEdit = { edit -> state = state.copy(log = edit(state.log)) },
                )
            }
        }

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text(R.string.daily_log_note_title)))
        composeRule.onNodeWithText(text(R.string.daily_log_note_title)).performScrollTo().performTextInput("Un buen día")

        assertEquals("Un buen día", state.log.noteTitle)
    }

    @Test
    fun theDayDetailShowsTheTitleAboveTheText() {
        composeRule.setContent { LottieTheme { DailyLogSummary(DailyLog(today, noteTitle = "Viaje", note = "Fuimos a la playa")) } }

        composeRule.onNodeWithText("Viaje", substring = true).assertExists()
        composeRule.onNodeWithText("Fuimos a la playa").assertExists()
    }

    @Test
    fun theCycleSummaryListsEntriesAndOpensTheDay() {
        val records = listOf(
            MenstruationRecord(2, LocalDate.of(2026, 6, 29), LocalDate.of(2026, 7, 2)),
            MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5)),
        )
        val logs = listOf(
            DailyLog(LocalDate.of(2026, 6, 3), note = "Sin título todavía"),
            DailyLog(LocalDate.of(2026, 6, 10), noteTitle = "Viaje", note = "Fuimos a la playa"),
        ).associateBy { it.date }
        val state = HistoryUiState(today = today, isLoading = false, records = records, estimate = PeriodEstimation.estimate(records, null, today), logs = logs)
        var opened: LocalDate? = null
        composeRule.setContent {
            LottieTheme {
                CycleSummaryScreen(
                    state, LocalDate.of(2026, 6, 1), SummaryRange.WholeCycle,
                    onCycleChanged = {}, onRangeChanged = {}, onBack = {}, onOpenDailyLog = { opened = it },
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.journal_untitled)).performScrollTo().assertExists()
        composeRule.onNodeWithText("Viaje").performScrollTo().performClick()

        assertEquals(LocalDate.of(2026, 6, 10), opened)
    }
}
