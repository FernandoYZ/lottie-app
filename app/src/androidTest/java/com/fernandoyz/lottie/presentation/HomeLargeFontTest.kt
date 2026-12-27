package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.PeriodEstimation
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.presentation.home.HOME_LOG_DAY_BUTTON_TAG
import com.fernandoyz.lottie.presentation.home.HOME_MENSTRUATION_BUTTON_TAG
import com.fernandoyz.lottie.presentation.home.HOME_QUICK_BUTTON_TAG
import com.fernandoyz.lottie.presentation.home.HomeScreen
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Home's words stay whole and readable with a large system font. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class HomeLargeFontTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun node(@StringRes id: Int) = composeRule.onNodeWithText(context.getString(id), useUnmergedTree = true)

    private val today = LocalDate.of(2026, 6, 15)
    private val records = listOf(
        MenstruationRecord(2, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 5)),
        MenstruationRecord(1, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 5)),
    )

    private var registerOpened = false

    private fun showHome(fontScale: Float) = composeRule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            LottieTheme {
                HomeScreen(
                    // Estimated start 31/05: today is a delay, so "¿Retraso?" is offered.
                    uiState = HistoryUiState(
                        today = today, isLoading = false, records = records,
                        estimate = PeriodEstimation.estimate(records, null, today),
                    ),
                    onRetry = {}, onMainAction = {}, onOpenDailyLog = {},
                    onEditMenstruations = { registerOpened = true },
                )
            }
        }
    }

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        return results.single()
    }

    @Test
    fun theMenstruationButtonKeepsItsWordInOneLine() {
        showHome(fontScale = 2f)

        val layout = node(R.string.home_button_menstruation).performScrollTo().layout()
        assertEquals(1, layout.lineCount)
        assertFalse(layout.hasVisualOverflow)
    }

    @Test
    fun theThreeButtonsAreEquallyTall() {
        showHome(fontScale = 2f)

        val heights = listOf(HOME_MENSTRUATION_BUTTON_TAG, HOME_LOG_DAY_BUTTON_TAG, HOME_QUICK_BUTTON_TAG)
            .map { composeRule.onNodeWithTag(it).performScrollTo().fetchSemanticsNode().size.height }
        assertEquals(heights.toString(), 1, heights.distinct().size)
    }

    @Test
    fun everyDelayOptionFitsInOneLine() {
        showHome(fontScale = 1f)
        node(R.string.home_delay).performScrollTo().performClick()

        listOf(R.string.home_delay_move, R.string.home_delay_register, R.string.action_cancel).forEach { option ->
            node(option).assertIsDisplayed()
            assertEquals(context.getString(option), 1, node(option).layout().lineCount)
        }
        node(R.string.home_delay_register).performClick()
        assertEquals(true, registerOpened)
    }
}
