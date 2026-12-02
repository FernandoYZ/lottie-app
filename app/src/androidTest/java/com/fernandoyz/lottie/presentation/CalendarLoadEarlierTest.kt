package com.fernandoyz.lottie.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.CalendarNavigation
import com.fernandoyz.lottie.domain.PeriodEstimation
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.calendar.CalendarScreen
import com.fernandoyz.lottie.presentation.calendar.CalendarUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** past-periods S1: no lower bound; reaching the top loads one more year and keeps the position. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class CalendarLoadEarlierTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today = LocalDate.of(2026, 6, 15)
    private val records = listOf(MenstruationRecord(1, LocalDate.of(2025, 9, 1), LocalDate.of(2025, 9, 5)))

    private var loads = 0
    private var state by mutableStateOf(
        CalendarUiState(today = today, isLoading = false, records = records, estimate = PeriodEstimation.estimate(records, null, today)),
    )

    private fun setCalendar() {
        composeRule.setContent {
            LottieTheme {
                CalendarScreen(
                    uiState = state, onMonthChanged = {}, onDayTapped = {}, onDayLongPressed = {}, onDismissDayDetail = {},
                    onLoadEarlier = {
                        loads++
                        state = state.copy(loadedFrom = CalendarNavigation.earlierStart(state.records, state.today, state.loadedFrom))
                    },
                )
            }
        }
    }

    private fun scrollToTop() = composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToIndex(0)

    @Test
    fun theTopOfTheMonthsLoadsAnEarlierYearAndKeepsThePosition() {
        setCalendar()

        scrollToTop()
        composeRule.waitForIdle()

        assertEquals(1, loads)
        composeRule.onNodeWithText("Septiembre de 2025").assertIsDisplayed()

        scrollToTop()
        composeRule.waitForIdle()

        assertEquals(2, loads)
        composeRule.onNodeWithText("Septiembre de 2024").assertIsDisplayed()
    }

    /** micro-interactions: "Año" always opens on the current year, not on an earlier one. */
    @Test
    fun theYearViewOpensOnTheCurrentYear() {
        setCalendar()
        composeRule.onNodeWithText(context.getString(R.string.calendar_tab_year)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("2026").assertIsDisplayed()
        composeRule.onNodeWithText("2025").assertIsNotDisplayed()
    }

    @Test
    fun theTopOfTheYearsLoadsAnEarlierYear() {
        setCalendar()
        composeRule.onNodeWithText(context.getString(R.string.calendar_tab_year)).performClick()

        scrollToTop()
        composeRule.waitForIdle()
        assertEquals(true, loads >= 1)

        // The loaded year sits above the kept position until the list goes up again.
        scrollToTop()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2024").assertIsDisplayed()
    }
}
