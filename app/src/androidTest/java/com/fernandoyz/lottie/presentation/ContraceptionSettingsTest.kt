package com.fernandoyz.lottie.presentation

import androidx.compose.ui.test.onNodeWithTag
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import com.fernandoyz.lottie.presentation.settings.ContraceptionForm
import com.fernandoyz.lottie.presentation.settings.ContraceptionScreen
import com.fernandoyz.lottie.presentation.settings.ContraceptionStep
import com.fernandoyz.lottie.presentation.settings.ContraceptionUiState
import com.fernandoyz.lottie.presentation.settings.PillType
import com.fernandoyz.lottie.presentation.settings.SettingsScreen
import com.fernandoyz.lottie.presentation.settings.SettingsUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** contraception S1, home-actions S3: the Settings row and the 3-step contraception screen. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class ContraceptionSettingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)

    private val start = LocalDate.of(2026, 11, 3)

    private fun setSettings(contraception: ContraceptionSettings = ContraceptionSettings(), pillOn: Boolean = false, onOpen: () -> Unit = {}) {
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = SettingsUiState(
                        isLoading = false, contraception = contraception,
                        reminders = ReminderSettings(enabled = if (pillOn) setOf(Reminder.Pill) else emptySet()),
                    ),
                    onCycleLengthChanged = {},
                    onSave = {},
                    onOpenContraception = onOpen,
                )
            }
        }
    }

    private val chosenMethods = mutableListOf<ContraceptiveMethod>()
    private val chosenPills = mutableListOf<PillType>()
    private val toggles = mutableListOf<Boolean>()
    private var saves = 0
    private var removes = 0

    private fun setScreen(
        step: ContraceptionStep,
        form: ContraceptionForm,
        reminderOn: Boolean = false,
        awaitingMethod: Boolean = false,
        storedMethod: ContraceptiveMethod = ContraceptiveMethod.None,
    ) {
        composeRule.setContent {
            LottieTheme {
                ContraceptionScreen(
                    uiState = ContraceptionUiState(
                        isLoading = false, step = step, form = form, awaitingMethod = awaitingMethod, reminderOn = reminderOn,
                        hasStoredMethod = storedMethod != ContraceptiveMethod.None, storedMethod = storedMethod,
                    ),
                    onBack = {},
                    onMethodChosen = { chosenMethods += it },
                    onPillTypeChosen = { chosenPills += it },
                    onReminderToggled = { toggles += it },
                    onSave = { saves++ },
                    onRemove = { removes++ },
                )
            }
        }
    }

    @Test
    fun theRowIsCalledAnticonceptivoAndShowsTheChoice() {
        setSettings(ContraceptionSettings(ContraceptiveMethod.CombinedPill, start, pillActiveDays = 24, pillBreakDays = 4))

        composeRule.onNodeWithText(text(R.string.reminders_pill)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.contraception_summary, text(R.string.contraception_combined_pill), "24+4"))
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.contraception_modify)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun withTheReminderOnTheRowAddsItsTime() {
        setSettings(ContraceptionSettings(ContraceptiveMethod.CombinedPill, start), pillOn = true)

        val nineAm = LocalTime.of(9, 0).format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"))
        val summary = text(R.string.contraception_summary, text(R.string.contraception_combined_pill), "21+7")
        composeRule.onNodeWithText(text(R.string.contraception_summary, summary, nineAm)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun withoutAMethodTheRowSaysAddAndOpensTheScreen() {
        var opened = false
        setSettings(onOpen = { opened = true })

        composeRule.onNodeWithText(text(R.string.contraception_add)).performScrollTo().performClick()
        assertTrue(opened)
    }

    @Test
    fun theFirstStepShowsTheMethodsAsCards() {
        setScreen(ContraceptionStep.Method, ContraceptionForm(ContraceptiveMethod.CombinedPill))

        composeRule.onNodeWithText(text(R.string.contraception_step, 1, 3)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.contraception_combined_pill)).assertIsSelected()
        composeRule.onNodeWithText(text(R.string.contraception_patch)).performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.contraception_next)).assertIsEnabled()
        assertEquals(listOf(ContraceptiveMethod.Patch), chosenMethods)
    }

    @Test
    fun addingAMethodStartsWithNoCardSelectedAndNextDisabled() {
        setScreen(ContraceptionStep.Method, ContraceptionForm(), awaitingMethod = true)

        composeRule.onNodeWithText(text(R.string.contraception_step, 1, 3)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.contraception_patch)).performScrollTo().assertIsNotSelected()
        // contraception-remove: "Ninguno" is not a method to choose, and there is nothing to remove yet.
        composeRule.onNodeWithText(text(R.string.contraception_none)).assertDoesNotExist()
        composeRule.onNodeWithTag("contraception_remove").assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.contraception_next)).assertIsNotEnabled()
    }

    @Test
    fun theReminderStepEditsTheReminderText() {
        setScreen(ContraceptionStep.Reminder, ContraceptionForm(ContraceptiveMethod.ProgestinPill))

        composeRule.onNodeWithText(text(R.string.reminders_text)).performScrollTo().assertIsDisplayed()
        // The default text is the placeholder, shown once the field has focus.
        composeRule.onNodeWithText(text(R.string.reminders_text)).performClick()
        composeRule.onNodeWithText(text(R.string.reminder_pill)).assertIsDisplayed()
    }

    /** contraception-remove: a saved method offers "Quitar", which asks first and removes only on confirm. */
    @Test
    fun removingASavedMethodAsksFirst() {
        setScreen(ContraceptionStep.Method, ContraceptionForm(ContraceptiveMethod.Implant), storedMethod = ContraceptiveMethod.Implant)

        composeRule.onNodeWithText(text(R.string.contraception_none)).assertDoesNotExist()
        composeRule.onNodeWithTag("contraception_remove").performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.contraception_remove_title, text(R.string.contraception_implant))).assertIsDisplayed()
        composeRule.onNodeWithTag("contraception_remove_cancel").performClick()
        assertEquals(0, removes)

        composeRule.onNodeWithTag("contraception_remove").performScrollTo().performClick()
        composeRule.onNodeWithTag("contraception_remove_confirm").performClick()
        assertEquals(1, removes)
        assertEquals(0, saves)
    }

    @Test
    fun theCombinedPillAsksForThePackStartAndItsType() {
        setScreen(ContraceptionStep.Data, ContraceptionForm(ContraceptiveMethod.CombinedPill, start))

        composeRule.onNodeWithText(text(R.string.contraception_step, 2, 3)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.contraception_pack_start)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.contraception_pill_28)).performScrollTo().performClick()
        assertEquals(listOf(PillType.Continuous28), chosenPills)
    }

    @Test
    fun implantYearsOutOfRangeShowAnErrorAndCannotGoOn() {
        setScreen(ContraceptionStep.Data, ContraceptionForm(ContraceptiveMethod.Implant, start, yearsInput = "30"))

        composeRule.onNodeWithText(text(R.string.contraception_placement)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.contraception_years_error)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.contraception_next)).assertIsNotEnabled()
    }

    @Test
    fun aMethodWithoutAStartDayCannotGoOnUntilOneIsChosen() {
        setScreen(ContraceptionStep.Data, ContraceptionForm(ContraceptiveMethod.Patch))

        composeRule.onNodeWithText(text(R.string.contraception_choose_date)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.contraception_next)).assertIsNotEnabled()
    }

    @Test
    fun theLastStepTurnsTheReminderOnAndSaves() {
        setScreen(ContraceptionStep.Reminder, ContraceptionForm(ContraceptiveMethod.ProgestinPill))

        composeRule.onNodeWithText(text(R.string.contraception_step, 2, 2)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.reminders_enabled)).performClick()
        composeRule.onNodeWithText(text(R.string.settings_save)).performClick()
        assertEquals(listOf(true), toggles)
        assertEquals(1, saves)
    }

    @Test
    fun theInfoSaysItIsNotAContraceptiveNorMedicalAdvice() {
        setScreen(ContraceptionStep.Method, ContraceptionForm())

        composeRule.onNodeWithContentDescription(text(R.string.settings_info_action, text(R.string.contraception_title))).performClick()
        composeRule.onNodeWithText(text(R.string.contraception_info)).assertIsDisplayed()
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
