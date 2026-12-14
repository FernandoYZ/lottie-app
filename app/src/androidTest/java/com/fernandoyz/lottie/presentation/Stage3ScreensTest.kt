package com.fernandoyz.lottie.presentation

import androidx.compose.ui.test.onNodeWithTag
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.CycleDayInfo
import com.fernandoyz.lottie.domain.PregnancyChance
import com.fernandoyz.lottie.domain.CyclePhase
import com.fernandoyz.lottie.domain.HistoryChange
import com.fernandoyz.lottie.domain.DayMark
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.presentation.calendar.DayDetailContent
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.domain.model.Mood
import com.fernandoyz.lottie.presentation.calendar.CalendarScreen
import com.fernandoyz.lottie.presentation.calendar.CalendarUiState
import com.fernandoyz.lottie.presentation.common.formatLongDate
import com.fernandoyz.lottie.presentation.home.HomeScreen
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.presentation.settings.SettingsScreen
import com.fernandoyz.lottie.presentation.settings.SettingsUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import android.text.format.DateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Estimate, calendar and settings screens (STAGE_3, STAGE_4). Synthetic dates only; never real user data. */
@RunWith(AndroidJUnit4::class)
class Stage3ScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    // Settings shows the time in the phone format: "09:00" or "9:00 a. m.".
    private val nineAm = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a").format(LocalTime.of(9, 0))
    private fun text(@StringRes id: Int) = context.getString(id)

    private val today = LocalDate.of(2026, 6, 15)
    private val record = MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4))
    private val estimate = PeriodEstimate(LocalDate.of(2026, 6, 29), LocalDate.of(2026, 7, 2), isPast = false, isApproximate = false)

    private val nextPeriod get() = text(R.string.home_next_period).substringBefore('%').trim()

    private fun setHome(
        estimate: PeriodEstimate?,
        records: List<MenstruationRecord> = listOf(record),
        homeToday: LocalDate = today,
        onEditMenstruations: () -> Unit = {},
    ) {
        composeRule.setContent {
            LottieTheme {
                HomeScreen(
                    uiState = HistoryUiState(today = homeToday, isLoading = false, records = records, estimate = estimate),
                    onEditMenstruations = onEditMenstruations,
                    onRetry = {},
                    onMainAction = {},
                    onOpenDailyLog = {},
                )
            }
        }
    }

    @Test
    fun homeShowsTodayPhaseAndEstimateWithDisclaimer() {
        setHome(estimate)

        composeRule.onNodeWithText(nextPeriod, substring = true).assertIsDisplayed()
        // home-less-text: the disclaimer is behind ⓘ, not always on screen.
        composeRule.onNodeWithText(text(R.string.estimate_disclaimer)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(R.string.home_estimate_info_action)).performClick()
        composeRule.onNodeWithText(text(R.string.estimate_disclaimer)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_close)).performClick()
        composeRule.onNodeWithText(text(R.string.estimate_past)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.estimate_approximate)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.home_cycle_day_of_short, 15, 28).replace(' ', ' '), substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_headline_ovulation_today)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_button_started_today)).assertIsDisplayed()
    }

    @Test
    fun pastAndApproximateEstimateShowNotes() {
        setHome(estimate.copy(isPast = true, isApproximate = true))

        composeRule.onNodeWithText(text(R.string.estimate_past)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(text(R.string.home_estimate_info_action)).performClick()
        composeRule.onNodeWithText(text(R.string.estimate_approximate)).assertIsDisplayed()
    }

    @Test
    fun noEstimateHidesCard() {
        setHome(null)

        composeRule.onNodeWithText(nextPeriod, substring = true).assertDoesNotExist()
    }

    @Test
    fun homeOffersToEditAMenstruationThatEndsToday() {
        var edited = false
        setHome(estimate, records = listOf(MenstruationRecord(1, LocalDate.of(2026, 6, 12), today)), onEditMenstruations = { edited = true })

        composeRule.onNodeWithText(text(R.string.home_button_finished_today)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.home_button_edit)).performScrollTo().performClick()
        assertEquals(true, edited)
    }

    private fun setCalendar(
        state: CalendarUiState,
        onDayTapped: (LocalDate) -> Unit = {},
        onEditToggled: () -> Unit = {},
        onUndo: () -> Unit = {},
        onUndoDismissed: () -> Unit = {},
    ) {
        composeRule.setContent {
            LottieTheme {
                CalendarScreen(
                    uiState = state,
                    onMonthChanged = {},
                    onDayTapped = onDayTapped,
                    onDayLongPressed = {},
                    onDismissDayDetail = {},
                    onEditToggled = onEditToggled,
                    onUndo = onUndo,
                    onUndoDismissed = onUndoDismissed,
                )
            }
        }
    }

    @Test
    fun calendarMarksRegisteredUpcomingAndEstimatedDaysWithLegend() {
        val current = MenstruationRecord(2, LocalDate.of(2026, 6, 14), LocalDate.of(2026, 6, 17))
        setCalendar(CalendarUiState(today = today, isLoading = false, records = listOf(record, current), estimate = estimate))

        composeRule.onNodeWithContentDescription(
            context.getString(R.string.calendar_day_registered, formatLongDate(LocalDate.of(2026, 6, 2))),
        ).assertExists()
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.calendar_day_upcoming, formatLongDate(LocalDate.of(2026, 6, 16))),
        ).assertExists()
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.calendar_day_estimated, formatLongDate(LocalDate.of(2026, 6, 29))),
        ).assertExists()
        composeRule.onNodeWithContentDescription(text(R.string.calendar_legend_action)).performClick()
        composeRule.onNodeWithText(text(R.string.calendar_legend_registered)).assertExists()
        composeRule.onNodeWithText(text(R.string.calendar_legend_upcoming)).assertExists()
        composeRule.onNodeWithText(text(R.string.calendar_legend_estimated)).assertExists()
    }

    @Test
    fun tappingADaySendsThatDate() {
        var tapped: LocalDate? = null
        setCalendar(CalendarUiState(today = today, isLoading = false), onDayTapped = { tapped = it })

        composeRule.onNodeWithContentDescription(formatLongDate(LocalDate.of(2026, 6, 10))).performClick()

        assertEquals(LocalDate.of(2026, 6, 10), tapped)
    }

    @Test
    fun calendarMarksTodayAndTogglesEditMode() {
        var toggled = false
        setCalendar(CalendarUiState(today = today, isLoading = false), onEditToggled = { toggled = true })

        composeRule.onNodeWithContentDescription(context.getString(R.string.calendar_day_today, formatLongDate(today))).assertExists()
        composeRule.onNodeWithText(text(R.string.calendar_edit_hint)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.calendar_edit)).performClick()
        assertEquals(true, toggled)
    }

    @Test
    fun calendarInEditModeShowsTheHintAndDone() {
        setCalendar(CalendarUiState(today = today, isLoading = false, isEditing = true))

        composeRule.onNodeWithText(text(R.string.calendar_edit_hint)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.calendar_edit_done)).assertExists()
    }

    // undo-snackbars S1: "Menstruación" can be undone from Home.
    @Test
    fun homeOffersUndoAfterTheMainAction() {
        var undone = false
        composeRule.setContent {
            LottieTheme {
                HomeScreen(
                    uiState = HistoryUiState(today = today, isLoading = false, records = listOf(record), undo = HistoryChange.Added(record.id)),
                    onRetry = {}, onMainAction = {}, onOpenDailyLog = {},
                    onUndo = { undone = true },
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.undo_added)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.undo_action)).performClick()
        assertEquals(true, undone)
    }

    // undo-snackbars S1-S2: a deletion shows "Menstruación borrada · Deshacer" instead of a confirmation.
    @Test
    fun aDeletionOffersUndo() {
        var undone = false
        setCalendar(
            CalendarUiState(today = today, isLoading = false, undo = HistoryChange.Deleted(record)),
            onUndo = { undone = true },
        )

        composeRule.onNodeWithText(text(R.string.undo_deleted)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.undo_action)).performClick()
        assertEquals(true, undone)
    }

    @Test
    fun closingTheSnackbarKeepsTheChange() {
        var dismissed = false
        setCalendar(
            CalendarUiState(today = today, isLoading = false, records = listOf(record), undo = HistoryChange.Added(record.id)),
            onUndoDismissed = { dismissed = true },
        )

        composeRule.onNodeWithText(text(R.string.undo_added)).assertIsDisplayed()
        // It stays a few seconds, then closes by itself and the change stays.
        composeRule.mainClock.advanceTimeBy(11_000)
        composeRule.waitUntil(5_000) { dismissed }
    }

    // settings-day-detail S2: short chips; the explanations and the disclaimer open from ⓘ.
    @Test
    fun dayDetailShowsChipsAndExplainsThemBehindInfo() {
        composeRule.setContent {
            LottieTheme {
                DayDetailContent(
                    date = LocalDate.of(2026, 6, 15),
                    mark = DayMark.Estimated,
                    info = CycleDayInfo(
                        cycleDay = 15, phase = CyclePhase.Ovulation, basedOnEstimate = true, inFertileWindow = true,
                        pregnancyChance = PregnancyChance.High,
                    ),
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.day_detail_mark_estimated)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.day_detail_cycle_day_short, 15)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.phase_ovulation)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.pregnancy_chance_high)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.day_detail_estimated_short)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.day_detail_disclaimer)).assertDoesNotExist()

        composeRule.onNodeWithContentDescription(text(R.string.day_detail_info_action)).performClick()
        composeRule.onNodeWithText(text(R.string.day_detail_disclaimer)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.day_detail_based_on_estimate)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.pregnancy_chance_info)).assertIsDisplayed()
    }

    @Test
    fun aMenstruationDayDoesNotRepeatItsPhase() {
        composeRule.setContent {
            LottieTheme {
                DayDetailContent(
                    date = LocalDate.of(2026, 6, 3),
                    mark = DayMark.Registered,
                    info = CycleDayInfo(cycleDay = 3, phase = CyclePhase.Menstrual, basedOnEstimate = false),
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.day_detail_mark_registered)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.day_detail_cycle_day_short, 3)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.phase_menstrual)).assertDoesNotExist()
    }

    @Test
    fun dayDetailSaysWhenThePhaseIsUnavailable() {
        composeRule.setContent {
            LottieTheme {
                DayDetailContent(
                    date = LocalDate.of(2026, 6, 15),
                    mark = null,
                    info = CycleDayInfo(cycleDay = 9, phase = null, basedOnEstimate = false),
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.day_detail_phase_unavailable_short)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(text(R.string.day_detail_info_action)).performClick()
        composeRule.onNodeWithText(text(R.string.day_detail_phase_unavailable)).assertIsDisplayed()
    }

    @Test
    fun dayDetailShowsTheDailyLogAndOpensIt() {
        var opened = false
        composeRule.setContent {
            LottieTheme {
                DayDetailContent(
                    date = LocalDate.of(2026, 6, 10),
                    mark = null,
                    info = null,
                    log = DailyLog(LocalDate.of(2026, 6, 10), moods = setOf(Mood.Calm), moodLevel = 4),
                    onOpenDailyLog = { opened = true },
                )
            }
        }

        // Chips: the value alone for moods, "Categoría: valor" for levels (settings-day-detail S2).
        composeRule.onNodeWithText(text(R.string.mood_calm)).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.day_detail_log_item, text(R.string.daily_log_mood_level), context.resources.getStringArray(R.array.mood_levels)[3]),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.day_detail_log_action)).performClick()
        assertEquals(true, opened)
    }

    @Test
    fun settingsRejectsOutOfRange() {
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = SettingsUiState(isLoading = false, cycleLengthInput = "100"),
                    onCycleLengthChanged = {},
                    onSave = {},
                )
            }
        }

        // settings-cycle-rows: the field and its error live in the dialog of the cycle row.
        composeRule.onNodeWithTag("settings_cycle_row").performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.setup_cycle_error_out_of_range), substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_cycle_save").assertIsNotEnabled()
    }

    @Test
    fun settingsShowsRemindersOffAndSendsTheToggle() {
        var toggled: Pair<Reminder, Boolean>? = null
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = SettingsUiState(isLoading = false, notificationPermissionDenied = true),
                    onCycleLengthChanged = {},
                    onSave = {},
                    onReminderToggled = { reminder, enabled -> toggled = reminder to enabled },
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.reminders_title)).assertExists()
        // home-actions S3: the "Anticonceptivo" reminder lives in the contraception row, which shows no time while it is off.
        composeRule.onAllNodesWithText(nineAm, substring = true).assertCountEquals(Reminder.entries.size - 1)
        composeRule.onNodeWithText(text(R.string.reminders_permission_denied)).assertExists()
        composeRule.onNodeWithText(text(R.string.reminders_pill)).assertExists()
        // Tapping the row opens its detail (REMINDERS §6.1); its switch sends the toggle.
        composeRule.onNodeWithText(text(R.string.reminders_daily_log)).performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.reminders_enabled)).performClick()
        assertEquals(Reminder.DailyLog to true, toggled)
    }

    @Test
    fun settingsReminderDetailSendsTheEditedTextWhenClosing() {
        var edited: Pair<Reminder, String>? = null
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = SettingsUiState(isLoading = false),
                    onCycleLengthChanged = {},
                    onSave = {},
                    onReminderTextChanged = { reminder, text -> edited = reminder to text },
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.reminders_daily_log)).performScrollTo().performClick()
        composeRule.onNodeWithText(text(R.string.reminders_text)).performTextInput("a".repeat(120))
        composeRule.onNodeWithText("100/100").assertExists()
        composeRule.onNodeWithText(text(R.string.action_close)).performClick()
        assertEquals(Reminder.DailyLog to "a".repeat(100), edited)
    }

    @Test
    fun settingsShowsLearnedLengthAndAllowsSavingAManualValue() {
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = SettingsUiState(isLoading = false, learnedCycleLengthDays = 29, learnedIsDefault = false, cycleLengthInput = "30"),
                    onCycleLengthChanged = {},
                    onSave = {},
                )
            }
        }

        // The value in use is visible; what empty does opens from ⓘ (settings-day-detail S1).
        composeRule.onNodeWithTag("settings_cycle_row").performScrollTo().performClick()
        composeRule.onNodeWithText(context.resources.getQuantityString(R.plurals.settings_auto_value, 29, 29)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.settings_info_action, text(R.string.setup_cycle_label))).performClick()
        composeRule.onNodeWithText(text(R.string.settings_cycle_empty_learned), substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_close)).performClick()
        composeRule.onNodeWithTag("settings_cycle_save").assertIsEnabled()
    }

    @Test
    fun withoutEnoughHistoryTheEmptyFieldSaysTheDefaultIsUsed() {
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = SettingsUiState(isLoading = false, learnedCycleLengthDays = 28, learnedIsDefault = true),
                    onCycleLengthChanged = {},
                    onSave = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_cycle_row").performScrollTo().performClick()
        composeRule.onNodeWithText(context.resources.getQuantityString(R.plurals.settings_auto_value, 28, 28)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.settings_info_action, text(R.string.setup_cycle_label))).performClick()
        val hint = context.resources.getQuantityString(R.plurals.settings_cycle_learned_default, 28, 28)
        composeRule.onNodeWithText(hint, substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_close)).performClick()
        composeRule.onNodeWithText(text(R.string.action_cancel)).performClick()
        composeRule.onNodeWithText(text(R.string.settings_cycle_title)).performScrollTo().assertIsDisplayed()
    }
}
