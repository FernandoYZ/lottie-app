package com.fernandoyz.lottie.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.DailyLogEditing
import com.fernandoyz.lottie.domain.LogLayout
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.presentation.dailylog.DailyLogScreen
import com.fernandoyz.lottie.presentation.dailylog.DailyLogUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** small-cuts: the note counters appear only near the limit. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class DailyLogNoteTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today = LocalDate.of(2026, 6, 15)
    private fun counter(length: Int, max: Int) = context.getString(R.string.daily_log_note_counter, length, max)

    private fun setLog(log: DailyLog) {
        composeRule.setContent {
            LottieTheme {
                DailyLogScreen(
                    uiState = DailyLogUiState(today, today, log = log, isLoading = false, layout = LogLayout.ALL),
                    onBack = {}, onPreviousDay = {}, onNextDay = {}, onRetry = {}, onEdit = {},
                )
            }
        }
    }

    @Test
    fun shortNotesShowNoCounter() {
        setLog(DailyLog(today, note = "Bien", noteTitle = "Hoy"))

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(context.getString(R.string.daily_log_note_title)))
        composeRule.onNodeWithText(context.getString(R.string.daily_log_note_title)).performScrollTo()
        composeRule.onNodeWithText(counter(3, DailyLogEditing.NOTE_TITLE_MAX_LENGTH)).assertDoesNotExist()
        composeRule.onNodeWithText(counter(4, DailyLogEditing.NOTE_MAX_LENGTH)).assertDoesNotExist()
    }

    @Test
    fun aTitleNearTheLimitShowsItsCounter() {
        val title = "a".repeat(50)
        setLog(DailyLog(today, noteTitle = title))

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(context.getString(R.string.daily_log_note_title)))
        composeRule.onNodeWithText(counter(50, DailyLogEditing.NOTE_TITLE_MAX_LENGTH)).performScrollTo().assertIsDisplayed()
    }
}
