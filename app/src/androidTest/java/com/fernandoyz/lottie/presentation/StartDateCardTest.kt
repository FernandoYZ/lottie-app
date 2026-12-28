package com.fernandoyz.lottie.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fernandoyz.lottie.presentation.settings.StartDateCard
import com.fernandoyz.lottie.ui.theme.LottieTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The date picker of the contraceptive's data must fit the screen, whatever its width. */
@RunWith(AndroidJUnit4::class)
class StartDateCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val date = LocalDate.of(2026, 12, 28)
    private var confirmed: LocalDate? = null

    private fun showOnScreenOf(width: Dp) = composeRule.setContent {
        LottieTheme {
            Box(Modifier.requiredWidth(width).testTag("screen")) {
                StartDateCard(initial = date, onConfirm = { confirmed = it }, onDismiss = {})
            }
        }
    }

    /** Left and right edges in the screen's dp: the card has its own density, so the node's dp would not compare. */
    private fun edges(tag: String): ClosedFloatingPointRange<Float> {
        val node = composeRule.onNodeWithTag(tag).fetchSemanticsNode()
        val density = composeRule.density.density
        val left = node.positionInRoot.x / density
        return left..left + node.size.width / density
    }

    @Test
    fun onANarrowScreenTheWholeCardFits() {
        showOnScreenOf(320.dp)

        val screen = edges("screen")
        for (tag in listOf("contraception_date_card", "contraception_date_cancel", "contraception_date_ok")) {
            val node = edges(tag)
            assertTrue("$tag $node is outside $screen", node.start >= screen.start - ROUNDING && node.endInclusive <= screen.endInclusive + ROUNDING)
        }
        composeRule.onNodeWithTag("contraception_date_ok").performClick()
        assertEquals(date, confirmed)
    }

    @Test
    fun onAWiderScreenTheCardKeepsMaterialsWidth() {
        showOnScreenOf(400.dp)

        val card = edges("contraception_date_card")
        assertEquals(360f, card.endInclusive - card.start, ROUNDING)
    }

    private companion object {
        const val ROUNDING = 1f
    }
}
