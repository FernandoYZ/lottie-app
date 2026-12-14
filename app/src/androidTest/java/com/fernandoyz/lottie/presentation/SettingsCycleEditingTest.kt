package com.fernandoyz.lottie.presentation

import androidx.compose.ui.test.onNodeWithTag
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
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

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }

    /**
     * Typing opens the soft keyboard, and the screen's `imePadding()` keeps resizing the layout while it
     * slides in. Compose idling does not wait for that insets animation, so a coordinate click could land
     * where the button was a frame earlier (sometimes on the field itself). The semantic click runs the
     * button's own onClick, whatever its position on screen.
     */
    private fun clickWhileTheKeyboardMoves(label: String) {
        composeRule.onNodeWithText(label).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }

    /** settings-cycle-rows: the cycle length is edited in a dialog opened from its row. */
    private fun openCycleDialog() {
        composeRule.onNodeWithTag("settings_cycle_row").performScrollTo().performClick()
    }

    @Test
    fun savingClosesTheDialog() {
        setSettings()
        openCycleDialog()
        composeRule.onNode(cycleField).performTextInput("30")
        composeRule.onNode(cycleField).assertIsFocused()

        clickWhileTheKeyboardMoves(text(R.string.settings_save))

        composeRule.waitUntil(TIMEOUT_MS) { state.isSaved }
        composeRule.onNode(cycleField).assertDoesNotExist()
    }

    @Test
    fun theKeyboardDoneActionLeavesTheField() {
        setSettings()
        openCycleDialog()
        composeRule.onNode(cycleField).performTextInput("30")

        composeRule.onNode(cycleField).performImeAction()

        composeRule.onNode(cycleField).assertIsNotFocused()
    }

    @Test
    fun cancelClosesTheDialogAndDropsTheEdit() {
        setSettings()
        openCycleDialog()

        composeRule.onNode(cycleField).performTextInput("30")
        clickWhileTheKeyboardMoves(text(R.string.action_cancel))

        composeRule.waitUntil(TIMEOUT_MS) { cancelled == 1 }
        assertEquals(1, cancelled)
        assertEquals("", state.cycleLengthInput)
        composeRule.onNode(cycleField).assertDoesNotExist()
    }
}
