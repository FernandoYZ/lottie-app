package com.fernandoyz.lottie.presentation

import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.presentation.settings.ContraceptionForm
import com.fernandoyz.lottie.presentation.settings.PillType
import com.fernandoyz.lottie.presentation.settings.SettingsScreen
import com.fernandoyz.lottie.presentation.settings.SettingsUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** contraception S1: the method picker in Settings. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class ContraceptionSettingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)

    private val start = LocalDate.of(2026, 11, 3)
    private val saved = mutableListOf<ContraceptionForm>()

    private fun setSettings(contraception: ContraceptionSettings = ContraceptionSettings(), pillOn: Boolean = false) {
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = SettingsUiState(
                        isLoading = false, contraception = contraception,
                        reminders = ReminderSettings(enabled = if (pillOn) setOf(Reminder.Pill) else emptySet()),
                    ),
                    onCycleLengthChanged = {},
                    onSave = {},
                    onContraceptionSaved = { saved += it },
                )
            }
        }
    }

    // The screen behind the dialog also shows "Guardar" and the summary, so look only inside the dialog.
    private fun inDialog(value: String) = composeRule.onNode(hasText(value) and hasAnyAncestor(isDialog()))
    private fun inDialog(@StringRes id: Int) = inDialog(text(id))

    private fun openPicker() = composeRule.onNodeWithText(text(R.string.contraception_title)).performScrollTo().performClick()

    @Test
    fun theReminderIsCalledAnticonceptivoAndTheRowShowsTheChoice() {
        setSettings(ContraceptionSettings(ContraceptiveMethod.CombinedPill, start, pillActiveDays = 24, pillBreakDays = 4))

        composeRule.onNodeWithText(text(R.string.reminders_pill)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.contraception_summary, text(R.string.contraception_combined_pill), "24+4"))
            .performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theCombinedPillAsksForThePackStartAndItsType() {
        setSettings(ContraceptionSettings(ContraceptiveMethod.CombinedPill, start))
        openPicker()

        inDialog(R.string.contraception_combined_pill).assertIsSelected()
        inDialog(R.string.contraception_pack_start).performScrollTo().assertIsDisplayed()
        inDialog(R.string.contraception_pill_28).performScrollTo().performClick()
        inDialog(R.string.settings_save).performClick()

        assertEquals(listOf(ContraceptionForm(ContraceptiveMethod.CombinedPill, start, PillType.Continuous28)), saved)
    }

    @Test
    fun implantYearsOutOfRangeShowAnErrorAndCannotBeSaved() {
        setSettings(ContraceptionSettings(ContraceptiveMethod.Implant, start, durationYears = 3))
        openPicker()

        inDialog(R.string.contraception_placement).performScrollTo().assertIsDisplayed()
        inDialog("3").performTextReplacement("30")
        inDialog(R.string.contraception_years_error).performScrollTo().assertIsDisplayed()
        inDialog(R.string.settings_save).assertIsNotEnabled()
    }

    @Test
    fun aMethodWithoutAStartDayCannotBeSavedUntilOneIsChosen() {
        setSettings()
        openPicker()

        inDialog(R.string.contraception_none).assertIsSelected()
        inDialog(R.string.settings_save).assertIsEnabled()
        inDialog(R.string.contraception_patch).performScrollTo().performClick()
        inDialog(R.string.contraception_choose_date).performScrollTo().assertIsDisplayed()
        inDialog(R.string.settings_save).assertIsNotEnabled()
    }

    @Test
    fun theInfoSaysItIsNotAContraceptiveNorMedicalAdvice() {
        setSettings()
        openPicker()

        composeRule.onNodeWithContentDescription(text(R.string.settings_info_action, text(R.string.contraception_title))).performClick()
        inDialog(R.string.contraception_info).assertIsDisplayed()
    }

    /** contraception: the reminder is on but no method is chosen, so it would never ring; say how to fix it. */
    @Test
    fun anEnabledReminderWithoutAMethodAsksToChooseOne() {
        setSettings(pillOn = true)

        composeRule.onNodeWithText(context.getString(R.string.contraception_choose_method_hint)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun withAMethodThereIsNoHint() {
        setSettings(ContraceptionSettings(ContraceptiveMethod.ProgestinPill), pillOn = true)

        composeRule.onNodeWithText(context.getString(R.string.contraception_choose_method_hint)).assertDoesNotExist()
    }
}
