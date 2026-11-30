package com.fernandoyz.lottie.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.LogLayout
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.presentation.dailylog.DailyLogScreen
import com.fernandoyz.lottie.presentation.dailylog.DailyLogUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** levels-scale: mood and energy as a 5 step scale; only the chosen step is named. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class DailyLogLevelsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today = LocalDate.of(2026, 6, 15)
    private val mood = context.resources.getStringArray(R.array.mood_levels)
    private val energy = context.resources.getStringArray(R.array.energy_levels)
    private fun step(@androidx.annotation.StringRes title: Int, label: String) =
        context.getString(R.string.daily_log_level_step, context.getString(title), label)

    private var log by mutableStateOf(DailyLog(today, moodLevel = 4))

    private fun setLog() {
        composeRule.setContent {
            LottieTheme {
                DailyLogScreen(
                    uiState = DailyLogUiState(today, today, log = log, isLoading = false, layout = LogLayout.ALL),
                    onBack = {}, onPreviousDay = {}, onNextDay = {}, onRetry = {}, onEdit = { change -> log = change(log) },
                )
            }
        }
    }

    @Test
    fun onlyTheChosenStepIsNamed() {
        setLog()

        composeRule.onNodeWithText(context.getString(R.string.daily_log_levels)).assertExists()
        composeRule.onNodeWithText(mood[3]).assertExists()
        composeRule.onNodeWithText(mood[0]).assertDoesNotExist()
        composeRule.onNodeWithText(energy[0]).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(step(R.string.daily_log_mood_level, mood[3])).assertIsSelected()
        composeRule.onNodeWithContentDescription(step(R.string.daily_log_mood_level, mood[0])).assertIsNotSelected()
    }

    @Test
    fun tappingAStepChoosesItAndTappingItAgainClearsIt() {
        setLog()
        val low = step(R.string.daily_log_energy_level, energy[1])

        composeRule.onNodeWithContentDescription(low).performClick()
        assertEquals(2, log.energyLevel)
        composeRule.onNodeWithText(energy[1]).assertExists()

        composeRule.onNodeWithContentDescription(low).performClick()
        assertEquals(null, log.energyLevel)
    }
}
