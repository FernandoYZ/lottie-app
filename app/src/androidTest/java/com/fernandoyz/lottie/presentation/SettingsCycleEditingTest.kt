package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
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

/**
 * settings-cycle-editing: "cuando edito y ya Guardé aun se queda seleccionado el input" and "no es que
 * aparezca un botón para cancelar". Saving, "Listo" on the keyboard and "Cancelar" leave the field.
 */
@RunWith(AndroidJUnit4::class)
class SettingsCycleEditingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int) = context.getString(id)

    private var cancelled = 0
    private var state by mutableStateOf(SettingsUiState(isLoading = false))

    private val cycleField = hasSetTextAction() and hasText(InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.setup_cycle_label))

    private fun setSettings() {
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = state,
                    onCycleLengthChanged = { state = state.copy(cycleLengthInput = it) },
                    onSave = { state = state.copy(savedManualDays = state.cycleLengthInput.toIntOrNull(), isSaved = true) },
                    onCancelCycleEdits = { cancelled++; state = state.copy(cycleLengthInput = state.savedManualDays?.toString().orEmpty()) },
                )
            }
        }
    }

    @Test
    fun savingLeavesTheField() {
        setSettings()
        composeRule.onNode(cycleField).performTextInput("30")
        composeRule.onNode(cycleField).assertIsFocused()

        composeRule.onNodeWithText(text(R.string.settings_save)).performScrollTo().performClick()

        composeRule.onNode(cycleField).assertIsNotFocused()
    }

    @Test
    fun theKeyboardDoneActionLeavesTheField() {
        setSettings()
        composeRule.onNode(cycleField).performTextInput("30")

        composeRule.onNode(cycleField).performImeAction()

        composeRule.onNode(cycleField).assertIsNotFocused()
    }

    @Test
    fun cancelAppearsOnlyWithChangesAndLeavesTheField() {
        setSettings()
        composeRule.onNodeWithText(text(R.string.action_cancel)).assertDoesNotExist()

        composeRule.onNode(cycleField).performTextInput("30")
        composeRule.onNodeWithText(text(R.string.action_cancel)).performScrollTo().performClick()

        assertEquals(1, cancelled)
        composeRule.onNode(cycleField).assertIsNotFocused()
        composeRule.onNodeWithText(text(R.string.action_cancel)).assertDoesNotExist()
    }
}
