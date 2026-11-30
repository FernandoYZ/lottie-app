package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.DayAction
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.calendar.DayDetailContent
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** day-detail-actions: the day detail marks the menstruation without edit mode. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class DayDetailActionsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int) = context.getString(id)

    private val day = LocalDate.of(2026, 5, 16)
    private val may = MenstruationRecord(1, LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 14))
    private var chosen: DayAction? = null

    private fun setDetail(actions: List<DayAction>) {
        composeRule.setContent {
            LottieTheme {
                DayDetailContent(date = day, mark = null, info = null, actions = actions, onAction = { chosen = it })
            }
        }
    }

    @Test
    fun startedAndEndedHereAreOfferedAndSendTheirAction() {
        val ended = DayAction.ChangeEnd(may, day)
        setDetail(listOf(DayAction.Add(day, day.plusDays(5)), ended))

        composeRule.onNodeWithText(text(R.string.day_detail_started_here)).assertExists()
        composeRule.onNodeWithText(text(R.string.day_detail_ended_here)).performClick()

        assertEquals(ended, chosen)
    }

    @Test
    fun theStartDayOffersDelete() {
        setDetail(listOf(DayAction.Delete(may)))

        composeRule.onNodeWithText(text(R.string.day_detail_delete)).performClick()

        assertEquals(DayAction.Delete(may), chosen)
    }

    @Test
    fun withoutActionsNoMenstruationButtonShows() {
        setDetail(emptyList())

        composeRule.onNodeWithText(text(R.string.day_detail_started_here)).assertDoesNotExist()
        composeRule.onNodeWithText(text(R.string.day_detail_ended_here)).assertDoesNotExist()
    }
}
