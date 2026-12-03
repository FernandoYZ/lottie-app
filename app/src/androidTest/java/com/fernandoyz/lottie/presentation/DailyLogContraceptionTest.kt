package com.fernandoyz.lottie.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.ContraceptiveEvent
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import com.fernandoyz.lottie.domain.LogLayout
import com.fernandoyz.lottie.domain.model.DailyLog
import com.fernandoyz.lottie.presentation.dailylog.DailyLogScreen
import com.fernandoyz.lottie.presentation.dailylog.DailyLogUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** contraception S3: the card asks the day's question and its switch is labelled with it. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class DailyLogContraceptionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today = LocalDate.of(2026, 6, 15)

    private fun show(method: ContraceptiveMethod, event: ContraceptiveEvent?, onEdit: ((DailyLog) -> DailyLog) -> Unit = {}, log: () -> DailyLog = { DailyLog(today) }) {
        composeRule.setContent {
            LottieTheme {
                DailyLogScreen(
                    uiState = DailyLogUiState(
                        today, today, log = log(), isLoading = false, layout = LogLayout.DEFAULT,
                        contraceptionMethod = method, contraceptionEvent = event,
                    ),
                    onBack = {}, onPreviousDay = {}, onNextDay = {}, onRetry = {}, onEdit = onEdit,
                )
            }
        }
    }

    @Test
    fun withoutAMethodThereIsNoCard() {
        show(ContraceptiveMethod.None, null)

        composeRule.onNodeWithText(context.getString(R.string.daily_log_contraception)).assertDoesNotExist()
    }

    @Test
    fun theSwitchIsLabelledWithTheQuestionAndSavesTheDay() {
        var log by mutableStateOf(DailyLog(today))
        show(ContraceptiveMethod.Patch, ContraceptiveEvent.ChangePatch, onEdit = { log = it(log) }, log = { log })
        val question = context.getString(R.string.daily_log_contraception_change_patch)
        val switch = composeRule.onNodeWithText(question)

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(question))
        switch.performScrollTo().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).assertIsOff()
        switch.performClick()

        assertTrue(log.contraception)
        switch.assertIsOn()
    }

    @Test
    fun aDayWithoutAnEventAsksTheGenericQuestion() {
        show(ContraceptiveMethod.MonthlyInjection, null)

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(context.getString(R.string.daily_log_contraception_any)))
        composeRule.onNodeWithText(context.getString(R.string.daily_log_contraception_any)).performScrollTo()
    }
}
