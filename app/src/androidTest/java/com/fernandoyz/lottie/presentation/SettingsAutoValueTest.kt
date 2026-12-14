package com.fernandoyz.lottie.presentation

import androidx.compose.ui.test.onNodeWithTag
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.presentation.settings.SettingsScreen
import com.fernandoyz.lottie.presentation.settings.SettingsUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** settings-day-detail S1: the value Lottie uses is visible without opening the field; the long hints sit behind ⓘ. */
@RunWith(AndroidJUnit4::class)
class SettingsAutoValueTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    private fun auto(days: Int) = context.resources.getQuantityString(R.plurals.settings_auto_value, days, days)
    private fun days(n: Int) = context.resources.getQuantityString(R.plurals.history_days, n, n)

    private fun setSettings(state: SettingsUiState) {
        composeRule.setContent {
            LottieTheme { SettingsScreen(uiState = state, onCycleLengthChanged = {}, onSave = {}) }
        }
    }

    @Test
    fun eachFieldShowsTheValueInUseWithoutFocus() {
        setSettings(SettingsUiState(isLoading = false, learnedCycleLengthDays = 31, learnedIsDefault = false, learnedPeriodDays = 5))

        // settings-cycle-rows: each row shows the value in use, calculated by Lottie.
        composeRule.onNodeWithText(days(31)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(days(5)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(days(14)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_cycle_row").performScrollTo().performClick()
        composeRule.onNodeWithText(auto(31)).assertIsDisplayed()
    }

    @Test
    fun theValueInUseStaysVisibleNextToAManualValue() {
        setSettings(SettingsUiState(isLoading = false, cycleLengthInput = "30", learnedCycleLengthDays = 31, learnedIsDefault = false))

        composeRule.onNodeWithText(days(30)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.settings_value_manual)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_cycle_row").performScrollTo().performClick()
        composeRule.onNodeWithText(auto(31)).assertIsDisplayed()
    }

    @Test
    fun theLongHintsOpenFromTheInfoButton() {
        setSettings(SettingsUiState(isLoading = false))

        composeRule.onNodeWithText(text(R.string.setup_cycle_hint), substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.settings_luteal_hint)).assertDoesNotExist()

        composeRule.onNodeWithTag("settings_luteal_row").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription(text(R.string.settings_info_action, text(R.string.settings_luteal_label))).performClick()
        composeRule.onNodeWithText(text(R.string.settings_luteal_hint)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_close)).performClick()
        composeRule.onNodeWithText(text(R.string.action_cancel)).performClick()

        composeRule.onNodeWithTag("settings_cycle_row").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription(text(R.string.settings_info_action, text(R.string.setup_cycle_label))).performClick()
        composeRule.onNodeWithText(text(R.string.setup_cycle_hint), substring = true).assertIsDisplayed()
    }

    @Test
    fun errorsStillShowBelowTheField() {
        setSettings(SettingsUiState(isLoading = false, periodLengthInput = "13"))

        composeRule.onNodeWithTag("settings_period_row").performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.settings_period_error_range), substring = true).assertIsDisplayed()
    }
}
