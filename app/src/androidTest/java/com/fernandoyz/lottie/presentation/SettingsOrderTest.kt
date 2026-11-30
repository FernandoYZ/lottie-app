package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** settings-order: reminders first, the luteal phase under "Avanzado", the privacy hint behind ⓘ. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class SettingsOrderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)

    private fun setSettings(state: SettingsUiState = SettingsUiState(isLoading = false)) {
        composeRule.setContent {
            LottieTheme { SettingsScreen(uiState = state, onCycleLengthChanged = {}, onSave = {}) }
        }
    }

    @Test
    fun remindersComeBeforeTheCycle() {
        setSettings()

        val reminders = composeRule.onNodeWithText(text(R.string.reminders_title)).getUnclippedBoundsInRoot().top
        val cycle = composeRule.onNodeWithText(text(R.string.settings_cycle_title)).getUnclippedBoundsInRoot().top
        assertTrue("reminders at $reminders, cycle at $cycle", reminders < cycle)
    }

    @Test
    fun theLutealPhaseOpensFromAdvanced() {
        setSettings()

        composeRule.onNodeWithText(text(R.string.settings_luteal_label)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.settings_advanced)).performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.settings_luteal_label)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aSavedLutealPhaseIsShownWithoutOpeningAdvanced() {
        setSettings(SettingsUiState(isLoading = false, lutealLengthInput = "12"))

        composeRule.onNodeWithText(text(R.string.settings_luteal_label)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun thePrivacyHintOpensFromTheInfoButton() {
        setSettings()

        composeRule.onNodeWithText(text(R.string.privacy_hide_sexual_hint)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(R.string.settings_info_action, text(R.string.privacy_hide_sexual)))
            .performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.privacy_hide_sexual_hint)).assertIsDisplayed()
    }
}
