package com.fernandoyz.lottie.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import com.fernandoyz.lottie.presentation.settings.SettingsScreen
import com.fernandoyz.lottie.presentation.settings.SettingsUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** exact-reminders: without the alarms permission, Settings says reminders may be late and leads to it. */
@RunWith(AndroidJUnit4::class)
class ReminderLateHintTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val withReminder = SettingsUiState(isLoading = false, reminders = ReminderSettings(enabled = setOf(Reminder.DailyLog)))

    @Test
    fun withoutThePermissionTheHintLeadsToIt() {
        var asked = false
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(uiState = withReminder, onCycleLengthChanged = {}, onSave = {}, remindersMayBeLate = true, onAllowExactAlarms = { asked = true })
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.reminders_may_be_late)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.reminders_allow_alarms)).performClick()
        assertTrue(asked)
    }

    /** v01-readiness S13: TalkBack names each reminder switch, not just "interruptor". */
    @Test
    fun eachReminderSwitchSaysWhichReminderItIs() {
        composeRule.setContent {
            LottieTheme { SettingsScreen(uiState = withReminder, onCycleLengthChanged = {}, onSave = {}) }
        }

        composeRule.onNode(hasContentDescription(context.getString(R.string.reminders_daily_log)) and isToggleable())
            .assertIsOn()
        composeRule.onNode(hasContentDescription(context.getString(R.string.reminders_period_soon)) and isToggleable())
            .assertIsOff()
    }

    @Test
    fun withThePermissionOrNoReminderThereIsNoHint() {
        var late by mutableStateOf(false)
        var state by mutableStateOf(withReminder)
        composeRule.setContent {
            LottieTheme { SettingsScreen(uiState = state, onCycleLengthChanged = {}, onSave = {}, remindersMayBeLate = late) }
        }
        composeRule.onNodeWithText(context.getString(R.string.reminders_may_be_late)).assertDoesNotExist()

        late = true
        state = SettingsUiState(isLoading = false)
        composeRule.onNodeWithText(context.getString(R.string.reminders_may_be_late)).assertDoesNotExist()
    }
}
