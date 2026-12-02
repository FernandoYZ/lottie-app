package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.presentation.home.HomeScreen
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** home-ux: one summary line, short relative dates and the mood scale on Home. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class HomeUxTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    private fun plural(id: Int, count: Int, vararg args: Any) = context.resources.getQuantityString(id, count, *args)

    // 01/06 - 04/06, next start 29/06, ovulation 15/06, fertile 10/06 - 15/06.
    private val record = MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4))
    private val estimate = PeriodEstimate(LocalDate.of(2026, 6, 29), LocalDate.of(2026, 7, 2), isPast = false, isApproximate = false)
    private var mood: Int? = null

    private fun setHome(today: LocalDate, logs: Map<LocalDate, DailyLog> = emptyMap()) {
        composeRule.setContent {
            LottieTheme {
                HomeScreen(
                    uiState = HistoryUiState(today = today, isLoading = false, records = listOf(record), estimate = estimate, logs = logs),
                    onRetry = {}, onMainAction = {}, onOpenDailyLog = {},
                    onTodayMood = { mood = it },
                )
            }
        }
    }

    @Test
    fun theCycleIsOneLineOfText() {
        setHome(LocalDate.of(2026, 6, 15))

        val line = listOf(
            text(R.string.home_cycle_day_of_short, 15, 28),
            text(R.string.phase_ovulation),
            text(R.string.pregnancy_chance_short_high),
        ).joinToString(" · ") { it.replace(' ', ' ') }
        composeRule.onNodeWithText(line).assertIsDisplayed()
    }

    @Test
    fun theNextDatesAreShortAndRelative() {
        setHome(LocalDate.of(2026, 6, 10))

        composeRule.onNodeWithText(plural(R.plurals.home_next_period_in, 19, "29 jun", 19)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.home_fertile_window, "10–15 jun")).assertIsDisplayed()
        composeRule.onNodeWithText("2026", substring = true).assertDoesNotExist()
    }

    @Test
    fun theMoodIsLoggedFromHomeWithOneTap() {
        val today = LocalDate.of(2026, 6, 10)
        setHome(today, logs = mapOf(today to DailyLog(today, moodLevel = 2)))
        val labels = context.resources.getStringArray(R.array.mood_levels)
        fun step(level: Int) = text(R.string.daily_log_level_step, text(R.string.daily_log_mood_level), labels[level - 1])

        composeRule.onNodeWithContentDescription(step(2)).performScrollTo().assertIsSelected()
        composeRule.onNodeWithContentDescription(step(4)).performClick()

        assertEquals(4, mood)
    }
}
