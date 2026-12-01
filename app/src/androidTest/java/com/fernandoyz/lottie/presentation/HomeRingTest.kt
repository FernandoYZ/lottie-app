package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.common.formatShortDate
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.presentation.home.HomeScreen
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** home-ring: a big number in the ring, the cycle as chips and the next date once. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class HomeRingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    private fun plural(id: Int, count: Int, vararg args: Any) = context.resources.getQuantityString(id, count, *args)

    private val record = MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4))
    private val estimate = PeriodEstimate(LocalDate.of(2026, 6, 29), LocalDate.of(2026, 7, 2), isPast = false, isApproximate = false)

    private fun setHome(today: LocalDate) {
        composeRule.setContent {
            LottieTheme {
                HomeScreen(
                    uiState = HistoryUiState(today = today, isLoading = false, records = listOf(record), estimate = estimate),
                    onRetry = {}, onMainAction = {}, onOpenDailyLog = {},
                )
            }
        }
    }

    @Test
    fun theDaysToThePeriodAreABigNumberAndTheCardOnlyGivesTheDate() {
        setHome(LocalDate.of(2026, 6, 24))

        composeRule.onNodeWithText("5").assertIsDisplayed()
        composeRule.onNodeWithText(plural(R.plurals.home_ring_period_in_label, 5)).assertIsDisplayed()
        // Screen readers hear the whole sentence.
        composeRule.onNodeWithContentDescription(plural(R.plurals.home_headline_period_in, 5, 5)).assertExists()
        composeRule.onNodeWithText(text(R.string.home_next_period, formatShortDate(estimate.start))).assertIsDisplayed()
        composeRule.onNodeWithText(plural(R.plurals.home_next_period_in, 5, formatShortDate(estimate.start), 5)).assertDoesNotExist()
    }

    @Test
    fun theCycleDayPhaseAndPregnancyChanceAreChips() {
        setHome(LocalDate.of(2026, 6, 15))

        composeRule.onNodeWithText(text(R.string.home_cycle_day_of_short, 15, 28)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.phase_ovulation)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.pregnancy_chance_high)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.day_detail_fertile_short)).assertDoesNotExist()
        composeRule.onNodeWithText("del ciclo", substring = true).assertDoesNotExist()
    }
}
