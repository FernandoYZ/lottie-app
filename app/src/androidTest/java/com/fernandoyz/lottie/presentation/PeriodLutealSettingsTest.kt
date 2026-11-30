package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.presentation.settings.SettingsScreen
import com.fernandoyz.lottie.presentation.settings.SettingsUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** PREDICTIONS §6. */
@RunWith(AndroidJUnit4::class)
class PeriodLutealSettingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int) = context.getString(id)

    @Test
    fun bothFieldsTakeAValue() {
        // Holds the text like the view model does, so moving focus does not clear the first field.
        var state by mutableStateOf(SettingsUiState(isLoading = false))
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = state, onCycleLengthChanged = {}, onSave = {},
                    onPeriodLengthChanged = { state = state.copy(periodLengthInput = it) },
                    onLutealLengthChanged = { state = state.copy(lutealLengthInput = it) },
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.settings_period_label)).performScrollTo().performTextInput("7")
        composeRule.onNodeWithText(text(R.string.settings_advanced)).performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.settings_luteal_label)).performScrollTo().performTextInput("12")

        assertEquals("7", state.periodLengthInput)
        assertEquals("12", state.lutealLengthInput)
    }

    @Test
    fun outOfRangeValuesSayWhy() {
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = SettingsUiState(isLoading = false, periodLengthInput = "13", lutealLengthInput = "20"),
                    onCycleLengthChanged = {}, onSave = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.settings_period_error_range), substring = true).performScrollTo().assertExists()
        composeRule.onNodeWithText(text(R.string.settings_luteal_error_range), substring = true).performScrollTo().assertExists()
    }
}
