package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onFirst
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.PeriodEstimation
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.SexActivity
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.calendar.CalendarScreen
import com.fernandoyz.lottie.presentation.calendar.CalendarUiState
import com.fernandoyz.lottie.presentation.common.CalendarLegend
import com.fernandoyz.lottie.presentation.common.LocalHideSexualContent
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** CALENDAR_VIEW §6. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class CalendarMonthYearScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)

    private val today = LocalDate.of(2026, 6, 15)
    private val records = listOf(
        MenstruationRecord(2, LocalDate.of(2026, 3, 3), LocalDate.of(2026, 3, 7)),
        MenstruationRecord(1, LocalDate.of(2025, 9, 1), LocalDate.of(2025, 9, 5)),
    )

    private fun setCalendar() {
        val state = CalendarUiState(today = today, isLoading = false, records = records, estimate = PeriodEstimation.estimate(records, null, today))
        composeRule.setContent {
            LottieTheme {
                CalendarScreen(
                    uiState = state, onMonthChanged = {}, onDayTapped = {}, onDayLongPressed = {}, onDismissDayDetail = {},
                )
            }
        }
    }

    @Test
    fun opensOnTheCurrentMonthWithoutTheTodayButton() {
        setCalendar()

        composeRule.onNodeWithText("Junio de 2026").assertExists()
        composeRule.onNodeWithContentDescription(text(R.string.calendar_today)).assertDoesNotExist()
    }

    @Test
    fun scrollingAwayShowsTodayAndTappingItComesBack() {
        setCalendar()

        // The list starts in September 2025, the month of the first menstruation.
        composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToIndex(0)
        composeRule.onNodeWithContentDescription(text(R.string.calendar_today)).performClick()

        composeRule.onNodeWithText("Junio de 2026").assertExists()
        composeRule.onNodeWithContentDescription(text(R.string.calendar_today)).assertDoesNotExist()
    }

    @Test
    fun theYearViewDescribesEachMonthAndOpensIt() {
        setCalendar()

        composeRule.onNodeWithText(text(R.string.calendar_tab_year)).performClick()
        val march = text(R.string.calendar_year_month, "Marzo de 2026", text(R.string.calendar_year_registered_range, 3, 7))
        // The 183-day gap is left out of the mean (past-periods S2), so March may also hold an estimate.
        composeRule.onNodeWithContentDescription(march, substring = true).performScrollTo().performClick()

        composeRule.onNodeWithText("Marzo de 2026").assertExists()
        composeRule.onNodeWithText(text(R.string.calendar_edit)).assertExists()
    }

    /** calendar-one-symbol: the full legend names only the symbols on screen, and never sex while it is hidden. */
    private fun setLegend(hideSexualContent: Boolean) {
        val logs = listOf(
            DailyLog(LocalDate.of(2026, 6, 3), sex = setOf(SexActivity.Protected), note = "x"),
            DailyLog(LocalDate.of(2026, 6, 4), note = "x"),
        )
        composeRule.setContent {
            LottieTheme {
                CompositionLocalProvider(LocalHideSexualContent provides hideSexualContent) { CalendarLegend(logs = logs) }
            }
        }
    }

    @Test
    fun theLegendNamesTheHeartAndTheDot() {
        setLegend(hideSexualContent = false)

        composeRule.onNodeWithText(text(R.string.calendar_legend_sex)).assertExists()
        composeRule.onNodeWithText(text(R.string.calendar_legend_logs)).assertExists()
    }

    @Test
    fun theLegendLeavesSexOutWhileItIsHidden() {
        setLegend(hideSexualContent = true)

        composeRule.onNodeWithText(text(R.string.calendar_legend_sex)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.calendar_legend_logs)).assertExists()
    }

    private val ovulationMarks = listOf(
        R.string.calendar_legend_follicular, R.string.calendar_legend_ovulation, R.string.calendar_legend_luteal, R.string.calendar_legend_fertile,
    )

    private fun openLegend(ovulationHidden: Boolean) {
        composeRule.setContent {
            LottieTheme {
                CalendarScreen(
                    uiState = CalendarUiState(today = today, isLoading = false, records = records, ovulationHidden = ovulationHidden),
                    onMonthChanged = {}, onDayTapped = {}, onDayLongPressed = {}, onDismissDayDetail = {},
                )
            }
        }
        composeRule.onNodeWithContentDescription(text(R.string.calendar_legend_action)).performClick()
    }

    /** calendar-one-symbol: with a hormonal method the legend says why there is no ovulation instead of listing it. */
    @Test
    fun theLegendExplainsWhyTheOvulationIsHidden() {
        openLegend(ovulationHidden = true)

        composeRule.onNodeWithText(text(R.string.contraception_ovulation_hidden)).assertExists()
        composeRule.onNodeWithText(text(R.string.calendar_legend_estimated)).assertExists()
        ovulationMarks.forEach { composeRule.onNodeWithText(text(it)).assertDoesNotExist() }
    }

    @Test
    fun theLegendListsTheOvulationWithoutAHormonalMethod() {
        openLegend(ovulationHidden = false)

        composeRule.onNodeWithText(text(R.string.contraception_ovulation_hidden)).assertDoesNotExist()
        ovulationMarks.forEach { composeRule.onNodeWithText(text(it)).assertExists() }
    }
}
