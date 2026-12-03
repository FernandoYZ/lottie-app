package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.LogCategory
import com.fernandoyz.lottie.domain.LogLayout
import com.fernandoyz.lottie.presentation.dailylog.DailyLogScreen
import com.fernandoyz.lottie.presentation.dailylog.DailyLogUiState
import com.fernandoyz.lottie.presentation.dailylog.LogCategoriesEditor
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** DAILY_LOG §9. */
@RunWith(AndroidJUnit4::class)
class LogCategoriesScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    private val today = LocalDate.of(2026, 6, 15)

    @Test
    fun theLogShowsOnlyVisibleCardsAndOffersTheEditor() {
        var opened = false
        composeRule.setContent {
            LottieTheme {
                DailyLogScreen(
                    uiState = DailyLogUiState(today, today, isLoading = false, layout = LogLayout.ALL.hide(LogCategory.Water)),
                    onBack = {}, onPreviousDay = {}, onNextDay = {}, onRetry = {}, onEdit = {},
                    onEditCategories = { opened = true },
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.daily_log_water)).assertDoesNotExist()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text(R.string.log_categories_title)))
        composeRule.onNodeWithText(text(R.string.log_categories_title)).performScrollTo().performClick()
        assertEquals(true, opened)
    }

    @Test
    fun theEditorMovesHidesAndShowsCards() {
        var layout by mutableStateOf(LogLayout.ALL.hide(LogCategory.Water))
        var done = false
        composeRule.setContent {
            LottieTheme {
                LogCategoriesEditor(
                    draft = layout,
                    confirmReset = false,
                    saveFailed = false,
                    onChange = { layout = it(layout) },
                    onDone = { done = true },
                    onCancel = {}, onResetRequested = {}, onResetConfirmed = {}, onResetDismissed = {},
                )
            }
        }
        val mood = text(R.string.daily_log_mood)
        val water = text(R.string.daily_log_water)

        composeRule.onNodeWithContentDescription(text(R.string.log_categories_move_up, mood)).performScrollTo().performClick()
        composeRule.onNodeWithContentDescription(text(R.string.log_categories_hide, mood)).performScrollTo().performClick()
        composeRule.onNodeWithContentDescription(text(R.string.log_categories_show, water)).performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.log_categories_done)).performClick()

        assertEquals(LogLayout.ALL.hide(LogCategory.Water).moveUp(LogCategory.Mood).hide(LogCategory.Mood).show(LogCategory.Water), layout)
        assertEquals(true, done)
    }

    @Test
    fun theLastVisibleCardCannotBeRemoved() {
        var layout by mutableStateOf(LogLayout(listOf(LogCategory.Note)))
        composeRule.setContent {
            LottieTheme {
                LogCategoriesEditor(
                    draft = layout, confirmReset = false, saveFailed = false,
                    onChange = { layout = it(layout) },
                    onDone = {}, onCancel = {}, onResetRequested = {}, onResetConfirmed = {}, onResetDismissed = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription(text(R.string.log_categories_hide, text(R.string.daily_log_note))).assertIsNotEnabled()
    }
}
