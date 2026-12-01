package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.PeriodEstimation
import com.fernandoyz.lottie.domain.SummaryRange
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.history.CycleSummaryScreen
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** CYCLE_SUMMARY §4. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class BodyChartsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)

    private val today = LocalDate.of(2026, 7, 10)
    private val records = listOf(
        MenstruationRecord(2, LocalDate.of(2026, 6, 29), LocalDate.of(2026, 7, 2)),
        MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5)),
    )

    private fun show(logs: List<DailyLog>) {
        val state = HistoryUiState(
            today = today, isLoading = false, records = records,
            estimate = PeriodEstimation.estimate(records, null, today), logs = logs.associateBy { it.date },
        )
        composeRule.setContent {
            LottieTheme {
                CycleSummaryScreen(state, LocalDate.of(2026, 6, 1), SummaryRange.WholeCycle, onCycleChanged = {}, onRangeChanged = {}, onBack = {})
            }
        }
    }

    @Test
    fun eachSectionSaysItsNumbers() {
        show(
            listOf(
                DailyLog(LocalDate.of(2026, 6, 2), temperatureHundredthsC = 3640, weightTenthsKg = 654, waterMl = 1000),
                DailyLog(LocalDate.of(2026, 6, 20), temperatureHundredthsC = 3690, weightTenthsKg = 660, waterMl = 2000),
            ),
        )

        composeRule.onNodeWithText(text(R.string.summary_temperature_range, "36,40", "36,90")).performScrollTo().assertExists()
        composeRule.onNodeWithContentDescription(text(R.string.summary_weight_change, "65,4", "66,0", "+0,6")).performScrollTo().assertExists()
        composeRule.onNodeWithText(context.resources.getQuantityString(R.plurals.summary_water_average, 2, "1,5", 2)).performScrollTo().assertExists()
    }

    /** weight-headline: the change is the big number; first and last go small under the chart. */
    @Test
    fun theWeightChangeIsTheHeadline() {
        show(
            listOf(
                DailyLog(LocalDate.of(2026, 6, 2), weightTenthsKg = 654),
                DailyLog(LocalDate.of(2026, 6, 20), weightTenthsKg = 660),
            ),
        )

        composeRule.onNodeWithText(text(R.string.summary_weight_headline, "+0,6"), useUnmergedTree = true).performScrollTo().assertExists()
        composeRule.onNodeWithText(text(R.string.summary_weight_range, "65,4", "66,0"), useUnmergedTree = true).assertExists()
    }

    @Test
    fun oneWeightIsTheHeadlineWithoutARange() {
        show(listOf(DailyLog(LocalDate.of(2026, 6, 2), weightTenthsKg = 654)))

        composeRule.onNodeWithText(text(R.string.summary_weight_headline, "65,4"), useUnmergedTree = true).performScrollTo().assertExists()
        composeRule.onNodeWithText(text(R.string.summary_weight_range, "65,4", "65,4"), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun sectionsWithoutValuesDoNotAppear() {
        show(listOf(DailyLog(LocalDate.of(2026, 6, 2), moodLevel = 3)))

        composeRule.onNodeWithText(text(R.string.summary_temperature_title)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.summary_weight_title)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.summary_water_title)).assertDoesNotExist()
    }
}
