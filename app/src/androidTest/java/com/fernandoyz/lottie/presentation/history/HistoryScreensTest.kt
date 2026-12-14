package com.fernandoyz.lottie.presentation.history

import androidx.compose.ui.test.onNodeWithTag
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.SummaryRange
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.domain.model.Symptom
import com.fernandoyz.lottie.presentation.common.formatCompactDate
import com.fernandoyz.lottie.presentation.common.formatShortDate
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Synthetic dates only; never real user data. */
@RunWith(AndroidJUnit4::class)
class HistoryScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int) = context.getString(id)

    private val today = LocalDate.of(2026, 6, 15)
    private val current = MenstruationRecord(2, LocalDate.of(2026, 6, 14), LocalDate.of(2026, 6, 19))
    private val closed = MenstruationRecord(1, LocalDate.of(2026, 5, 14), LocalDate.of(2026, 5, 17))

    private fun setHistory(state: HistoryUiState) {
        composeRule.setContent {
            LottieTheme {
                HistoryScreen(uiState = state, onRetry = {})
            }
        }
    }

    @Test
    fun historyShowsAveragesAndOneRowPerCycle() {
        setHistory(HistoryUiState(today = today, isLoading = false, records = listOf(current, closed)))

        // history-tiles: the means are big numbers; screen readers hear the whole sentence.
        composeRule.onNodeWithTag("history_tile_cycle").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.resources.getQuantityString(R.plurals.stats_average_cycle, 31, 31)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.resources.getQuantityString(R.plurals.stats_average_period, 4, 4)).assertIsDisplayed()
        composeRule.onNodeWithText(context.resources.getQuantityString(R.plurals.stats_average_cycle, 31, 31)).assertDoesNotExist()

        // One line per cycle: dates and length; the menstruation days go in the bar.
        val closedRange = context.getString(R.string.history_range, formatCompactDate(closed.startDate, today), formatCompactDate(LocalDate.of(2026, 6, 13), today))
        composeRule.onNodeWithText(closedRange).assertIsDisplayed()
        composeRule.onNodeWithText(context.resources.getQuantityString(R.plurals.history_days, 31, 31)).assertIsDisplayed()
        // history-redesign: the current cycle is its own card; screen readers hear its description, not "Desde …".
        composeRule.onNodeWithTag("history_cycle_${current.startDate}").assertExists()
        composeRule.onNodeWithText(context.resources.getQuantityString(R.plurals.stats_menstruation, 4, 4)).assertDoesNotExist()
        val closedDescription = context.resources.getQuantityString(
            R.plurals.stats_past_cycle, 31, formatShortDate(closed.startDate), formatShortDate(LocalDate.of(2026, 6, 13)), 31,
        ) + ". " + context.resources.getQuantityString(R.plurals.stats_menstruation, 4, 4)
        composeRule.onNodeWithContentDescription(closedDescription, substring = true).assertExists()
    }

    @Test
    fun emptyHistoryShowsEmptyMessage() {
        setHistory(HistoryUiState(today = today, isLoading = false))

        composeRule.onNodeWithText(text(R.string.history_empty)).assertIsDisplayed()
    }

    /** history-empty-action: the empty History leads to marking menstruations in the calendar. */
    @Test
    fun emptyHistoryOpensTheCalendarToMarkMenstruations() {
        var opened = false
        composeRule.setContent {
            LottieTheme {
                HistoryScreen(uiState = HistoryUiState(today = today, isLoading = false), onRetry = {}, onEditMenstruations = { opened = true })
            }
        }

        composeRule.onNodeWithText(text(R.string.history_empty_action)).performClick()
        assertEquals(true, opened)
    }

    @Test
    fun cycleSummaryShowsLoggedDaysAndTheMostLoggedOption() {
        val log = DailyLog(LocalDate.of(2026, 5, 15), symptoms = setOf(Symptom.Cramps), moodLevel = 4)
        composeRule.setContent {
            LottieTheme {
                CycleSummaryScreen(
                    uiState = HistoryUiState(today = today, isLoading = false, records = listOf(current, closed), logs = mapOf(log.date to log)),
                    start = closed.startDate,
                    range = SummaryRange.WholeCycle,
                    onCycleChanged = {},
                    onRangeChanged = {},
                    onBack = {},
                )
            }
        }

        // summary-visuals: "1/31" with a progress bar; the most logged options as bars. Screen readers hear the sentences.
        composeRule.onNodeWithText("1/31").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.resources.getQuantityString(R.plurals.summary_logged_days, 31, 1, 31)).assertExists()
        composeRule.onNodeWithContentDescription(context.getString(R.string.summary_top_item, text(R.string.symptom_cramps), 1)).assertExists()
        composeRule.onNodeWithText(context.getString(R.string.summary_top_item, text(R.string.symptom_cramps), 1)).assertDoesNotExist()
    }

    private fun setSummary(logs: List<DailyLog>, start: LocalDate, onOpenDailyLog: (LocalDate) -> Unit = {}) {
        composeRule.setContent {
            LottieTheme {
                CycleSummaryScreen(
                    uiState = HistoryUiState(today = today, isLoading = false, records = listOf(current, closed), logs = logs.associateBy { it.date }),
                    start = start,
                    range = SummaryRange.WholeCycle,
                    onCycleChanged = {},
                    onRangeChanged = {},
                    onBack = {},
                    onOpenDailyLog = onOpenDailyLog,
                )
            }
        }
    }

    @Test
    fun sectionsWithoutDataAreHidden() {
        setSummary(listOf(DailyLog(LocalDate.of(2026, 5, 15), symptoms = setOf(Symptom.Cramps))), closed.startDate)

        composeRule.onNodeWithText(text(R.string.summary_levels_title)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.summary_top_title)).assertExists()
    }

    @Test
    fun anEmptyCurrentCycleOffersToLogToday() {
        var opened: LocalDate? = null
        setSummary(emptyList(), current.startDate) { opened = it }

        composeRule.onNodeWithText(text(R.string.home_log_today)).performClick()

        assertEquals(today, opened)
    }
}
