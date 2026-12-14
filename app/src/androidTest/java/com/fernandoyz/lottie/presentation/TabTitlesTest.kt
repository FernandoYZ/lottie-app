package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.calendar.CalendarScreen
import com.fernandoyz.lottie.presentation.calendar.CalendarUiState
import com.fernandoyz.lottie.presentation.history.HistoryScreen
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.presentation.settings.SettingsScreen
import com.fernandoyz.lottie.presentation.settings.SettingsUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** tab-titles: the tab screens do not repeat the bottom bar label as a big title. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class TabTitlesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int) = context.getString(id)
    private val today = LocalDate.of(2026, 6, 15)
    private val records = listOf(MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5)))

    @Test
    /** settings-redesign: every tab has its large title again, like Home's "Hoy". */
    fun calendarHasItsTitleAndTheLegend() {
        composeRule.setContent {
            LottieTheme {
                CalendarScreen(
                    uiState = CalendarUiState(today = today, isLoading = false, records = records),
                    onMonthChanged = {}, onDayTapped = {}, onDayLongPressed = {}, onDismissDayDetail = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.calendar_title)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(text(R.string.calendar_legend_action)).assertIsDisplayed()
    }

    @Test
    fun historyHasItsTitle() {
        composeRule.setContent {
            LottieTheme { HistoryScreen(uiState = HistoryUiState(today = today, isLoading = false, records = records), onRetry = {}) }
        }

        composeRule.onNodeWithText(text(R.string.history_section)).assertIsDisplayed()
    }

    @Test
    fun settingsHasItsTitle() {
        composeRule.setContent {
            LottieTheme { SettingsScreen(uiState = SettingsUiState(isLoading = false), onCycleLengthChanged = {}, onSave = {}) }
        }

        composeRule.onNodeWithText(text(R.string.settings_title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.reminders_title)).assertIsDisplayed()
    }
}
