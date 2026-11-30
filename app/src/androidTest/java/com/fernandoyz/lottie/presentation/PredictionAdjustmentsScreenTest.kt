package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.PeriodEstimation
import com.fernandoyz.lottie.domain.PredictionAdjustments
import com.fernandoyz.lottie.domain.SummaryRange
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.history.CycleSummaryScreen
import com.fernandoyz.lottie.presentation.history.HistoryScreen
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.presentation.home.HomeScreen
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** PREDICTIONS §5. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class PredictionAdjustmentsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int) = context.getString(id)

    private val today = LocalDate.of(2026, 6, 15)
    private val april = MenstruationRecord(1, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 5))
    private val may = MenstruationRecord(2, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 5))
    private val records = listOf(may, april)

    // Estimated start 31/05: today is a delay.
    private fun state(adjustments: PredictionAdjustments = PredictionAdjustments()) = HistoryUiState(
        today = today,
        isLoading = false,
        records = records,
        estimate = PeriodEstimation.estimate(records, null, today, adjustments),
        adjustments = adjustments,
    )

    @Test
    fun aLateEstimateCanBeMovedToTomorrow() {
        var moved = false
        composeRule.setContent {
            LottieTheme {
                HomeScreen(
                    uiState = state(), onRetry = {}, onMainAction = {}, onConfirmOneDay = {}, onDismissOneDay = {}, onOpenDailyLog = {},
                    onDelayToTomorrow = { moved = true },
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.home_delay)).performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.home_delay_body)).assertExists()
        composeRule.onNodeWithText(text(R.string.home_delay_move)).performClick()

        assertEquals(true, moved)
    }

    @Test
    fun aPastCycleCanBeExcludedAndHistorySaysSo() {
        var excluded: Boolean? = null
        composeRule.setContent {
            LottieTheme {
                CycleSummaryScreen(
                    uiState = state(), start = april.startDate, range = SummaryRange.WholeCycle,
                    onCycleChanged = {}, onRangeChanged = {}, onBack = {},
                    onExcludedChanged = { excluded = it },
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.summary_exclude)).performClick()
        assertEquals(true, excluded)
    }

    @Test
    fun historyMarksTheExcludedCycle() {
        composeRule.setContent {
            LottieTheme { HistoryScreen(uiState = state(PredictionAdjustments(excludedRecordIds = setOf(april.id))), onRetry = {}) }
        }

        composeRule.onNodeWithText(text(R.string.history_excluded_short)).assertExists()
        // No mean: a dash, and the reason behind ⓘ (history-tiles).
        composeRule.onNodeWithContentDescription(text(R.string.stats_average_cycle_all_excluded)).assertExists()
        composeRule.onNodeWithContentDescription(text(R.string.history_tile_cycle_info)).performClick()
        composeRule.onNodeWithText(text(R.string.stats_average_cycle_all_excluded)).assertIsDisplayed()
    }

    @Test
    fun theSwitchShowsTheStoredExclusion() {
        composeRule.setContent {
            LottieTheme {
                CycleSummaryScreen(
                    uiState = state(PredictionAdjustments(excludedRecordIds = setOf(april.id))), start = april.startDate,
                    range = SummaryRange.WholeCycle, onCycleChanged = {}, onRangeChanged = {}, onBack = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.summary_exclude)).assertIsOn()
    }
}
