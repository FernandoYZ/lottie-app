package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.LogLayout
import com.fernandoyz.lottie.domain.model.Mood
import com.fernandoyz.lottie.domain.model.Symptom
import com.fernandoyz.lottie.presentation.dailylog.DailyLogScreen
import com.fernandoyz.lottie.presentation.dailylog.DailyLogUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** DAILY_LOG §10. */
@RunWith(AndroidJUnit4::class)
class LogSearchScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    // short-daily-log S3: the search field opens from the 🔍 icon.
    private fun openSearch() = composeRule.onNodeWithContentDescription(context.getString(R.string.log_search_open)).performClick()
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    private val today = LocalDate.of(2026, 6, 15)

    private fun setScreen(initial: DailyLogUiState) {
        var state by mutableStateOf(initial)
        composeRule.setContent {
            LottieTheme {
                DailyLogScreen(
                    uiState = state,
                    onBack = {}, onPreviousDay = {}, onNextDay = {}, onRetry = {},
                    onEdit = { edit -> state = state.copy(log = edit(state.log)) },
                )
            }
        }
    }

    @Test
    fun searchingShowsOnlyMatchingOptionsAndTheyCanBeMarked() {
        setScreen(DailyLogUiState(today, today, isLoading = false))

        openSearch()
        composeRule.onNodeWithText(text(R.string.log_search_hint)).performTextInput("colico")

        composeRule.onNodeWithText(text(R.string.daily_log_mood)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.symptom_cramps)).performClick()
        composeRule.onNodeWithText(text(R.string.symptom_cramps)).assertIsSelected()

        composeRule.onNodeWithContentDescription(text(R.string.log_search_clear)).performClick()
        composeRule.onNodeWithText(text(R.string.daily_log_mood)).assertExists()
    }

    @Test
    fun theSearchFieldOpensFromTheIconAndClosesWithX() {
        setScreen(DailyLogUiState(today, today, isLoading = false))

        composeRule.onNodeWithText(text(R.string.log_search_hint)).assertDoesNotExist()
        openSearch()
        composeRule.onNodeWithText(text(R.string.log_search_hint)).performTextInput("agua")
        composeRule.onNodeWithContentDescription(text(R.string.log_search_clear)).performClick()

        composeRule.onNodeWithText(text(R.string.log_search_hint)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.daily_log_mood)).assertExists()
    }

    @Test
    fun noMatchSaysSo() {
        setScreen(DailyLogUiState(today, today, isLoading = false))

        openSearch()
        composeRule.onNodeWithText(text(R.string.log_search_hint)).performTextInput("xyz")

        composeRule.onNodeWithText(text(R.string.log_search_no_results, "xyz")).assertExists()
    }

    @Test
    fun theQuickRowMarksTheOptionForTheDay() {
        var marked: Set<Mood> = emptySet()
        var state by mutableStateOf(
            DailyLogUiState(today, today, isLoading = false, quickOptions = listOf(Mood.Happy, Symptom.Cramps), quickByPhase = true),
        )
        composeRule.setContent {
            LottieTheme {
                DailyLogScreen(
                    uiState = state,
                    onBack = {}, onPreviousDay = {}, onNextDay = {}, onRetry = {},
                    onEdit = { edit -> state = state.copy(log = edit(state.log)).also { marked = it.log.moods } },
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.log_quick_title_phase)).assertExists()
        // The quick chip comes first on the screen, above the "Estado de ánimo" card.
        composeRule.onAllNodesWithText(text(R.string.mood_happy))[0].performClick()

        assertEquals(setOf(Mood.Happy), marked)
    }
}
