package com.fernandoyz.lottie.presentation

import com.fernandoyz.lottie.presentation.home.HOME_RING_TAG
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.presentation.home.HomeScreen
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** home-day-focus: tapping a week day shows Home from that day, with a way back to today. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class HomeDayFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    private fun plural(id: Int, count: Int, vararg args: Any) = context.resources.getQuantityString(id, count, *args)

    // 01/06 - 04/06, next start 29/06, ovulation 15/06. Today: Wednesday 10/06; the week is 08/06 - 14/06.
    private val today = LocalDate.of(2026, 6, 10)
    private val record = MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4))
    private val estimate = PeriodEstimate(LocalDate.of(2026, 6, 29), LocalDate.of(2026, 7, 2), isPast = false, isApproximate = false)

    private var state by mutableStateOf(HistoryUiState(today = today, isLoading = false, records = listOf(record), estimate = estimate))
    private var opened: LocalDate? = null

    private fun setHome() {
        composeRule.setContent {
            LottieTheme {
                HomeScreen(
                    uiState = state,
                    onRetry = {}, onMainAction = {}, onOpenDailyLog = {},
                    onDayFocused = { state = state.copy(focusedDay = it.takeIf { day -> day != today }) },
                    onFocusToday = { state = state.copy(focusedDay = null) },
                    onOpenDailyLogFor = { opened = it },
                )
            }
        }
    }

    private fun day(dayOfMonth: Int) = hasContentDescription("$dayOfMonth de junio de 2026", substring = true)

    @Test
    fun aFocusedDayChangesTheCentreAndOffersToGoBackToToday() {
        setHome()
        composeRule.onNodeWithContentDescription(plural(R.plurals.home_headline_ovulation_in, 5, 5)).assertExists()

        composeRule.onNode(day(13)).performClick()

        composeRule.onNode(day(13)).assertIsSelected()
        composeRule.onNodeWithContentDescription(plural(R.plurals.home_headline_ovulation_in, 2, 2)).assertExists()
        composeRule.onNodeWithText(text(R.string.pregnancy_chance_short_high).replace(' ', ' '), substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_button_started_today)).assertDoesNotExist()

        composeRule.onNodeWithText(text(R.string.home_focus_back_to_today)).performClick()

        composeRule.onNodeWithContentDescription(plural(R.plurals.home_headline_ovulation_in, 5, 5)).assertExists()
        composeRule.onNodeWithText(text(R.string.home_button_started_today)).assertIsDisplayed()
    }

    /** home-stable-header: the date line is always there, so focusing a day does not push the ring down. */
    @Test
    fun focusingADayDoesNotMoveTheRing() {
        setHome()
        composeRule.onNodeWithText(text(R.string.home_today_date, "Miércoles 10 jun")).assertIsDisplayed()
        val before = composeRule.onNodeWithTag(HOME_RING_TAG).getUnclippedBoundsInRoot().top

        composeRule.onNode(day(13)).performClick()
        composeRule.waitForIdle()

        assertEquals(before, composeRule.onNodeWithTag(HOME_RING_TAG).getUnclippedBoundsInRoot().top)
        composeRule.onNodeWithText("Sábado 13 jun").assertIsDisplayed()
    }

    @Test
    fun aFocusedPastDayOffersToLogThatDay() {
        setHome()

        composeRule.onNode(day(8)).performClick()
        composeRule.onNodeWithText(text(R.string.home_button_log_day)).performClick()

        assertEquals(LocalDate.of(2026, 6, 8), opened)
    }

    @Test
    fun aFocusedFutureDayHasNoActions() {
        setHome()

        composeRule.onNode(day(12)).performClick()

        composeRule.onNodeWithText(text(R.string.home_button_log_day)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.home_button_menstruation)).assertDoesNotExist()
    }

    // home-actions S2: a forgotten start can be marked on a focused past day.
    @Test
    fun aFocusedPastDayOffersToStartTheMenstruationOnThatDay() {
        setHome()

        composeRule.onNode(day(8)).performClick()

        composeRule.onNodeWithText(text(R.string.home_button_started_this_day)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_button_started_today)).assertDoesNotExist()
    }

    // home-actions S1: the third button is "Sexo", or "Síntomas"/"Anticonceptivo" with sexual content hidden.
    @Test
    fun theThirdButtonFollowsTheSexualContentSetting() {
        setHome()
        composeRule.onNodeWithText(text(R.string.home_button_sex)).assertIsDisplayed()

        state = state.copy(hideSexualContent = true)
        composeRule.onNodeWithText(text(R.string.home_button_sex)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.home_button_symptoms)).assertIsDisplayed()

        state = state.copy(hasContraceptionMethod = true)
        composeRule.onNodeWithText(text(R.string.home_button_contraception)).assertIsDisplayed()
    }
}
