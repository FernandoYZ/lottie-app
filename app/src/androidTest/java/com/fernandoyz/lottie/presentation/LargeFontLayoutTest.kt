package com.fernandoyz.lottie.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.PeriodEstimate
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import com.fernandoyz.lottie.presentation.common.DayCellLayout
import com.fernandoyz.lottie.presentation.common.cycleDayStyle
import com.fernandoyz.lottie.presentation.common.NavBarLabel
import com.fernandoyz.lottie.presentation.history.HistoryUiState
import com.fernandoyz.lottie.presentation.home.HomeScreen
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.hypot

/** S13: the bottom bar, the calendar cells and the home ring stay readable at 200% font size. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class LargeFontLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun setScaledContent(fontScale: Float, content: @Composable () -> Unit) {
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                LottieTheme(content = content)
            }
        }
    }

    private fun textLayout(text: String): TextLayoutResult {
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    private val tabLabels = listOf(R.string.home_title, R.string.calendar_title, R.string.history_section, R.string.settings_title)
        .map { context.getString(it) }

    private fun setBottomBar(fontScale: Float) {
        setScaledContent(fontScale) {
            NavigationBar(modifier = Modifier.fillMaxWidth()) {
                tabLabels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = index == 0,
                        onClick = {},
                        icon = { Icon(painterResource(R.drawable.ic_solar_home_smile_linear), contentDescription = null) },
                        label = { NavBarLabel(label) },
                    )
                }
            }
        }
    }

    @Test
    fun bottomBarLabelsStayOnOneWholeLineAtDoubleFontSize() {
        setBottomBar(fontScale = 2f)

        // The semantics layout result is rebuilt at the full available width, so its didOverflowWidth is
        // always true for one-line text narrower than the tab. Compare the text's natural width with the
        // width the label node actually got instead: a cut label gets less than it needs.
        tabLabels.forEach { label ->
            val layout = textLayout(label)
            val nodeWidth = composeRule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode().size.width
            val textWidth = ceil(layout.multiParagraph.intrinsics.maxIntrinsicWidth).toInt()
            assertEquals("\"$label\" lines", 1, layout.lineCount)
            assertTrue("\"$label\" is cut: needs $textWidth px, has $nodeWidth px", textWidth <= nodeWidth)
        }
    }

    @Test
    fun bottomBarLabelsKeepTheSystemSizeBelowTheCap() {
        setBottomBar(fontScale = 1.2f)

        tabLabels.forEach { label -> assertEquals(1.2f, textLayout(label).layoutInput.density.fontScale, 0.001f) }
    }

    private fun setDayCell(fontScale: Float) {
        setScaledContent(fontScale) {
            Box(modifier = Modifier.size(48.dp)) {
                DayCellLayout(
                    background = { Box(modifier = Modifier.size(48.dp)) },
                    center = { Text("28", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag(DAY)) },
                    badge = { Text("28", style = cycleDayStyle(), modifier = Modifier.testTag(CYCLE_DAY)) },
                )
            }
        }
    }

    private fun isPlaced(tag: String) =
        composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().any { it.layoutInfo.isPlaced }

    private fun bounds(tag: String) = composeRule.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun DpRect.intersects(other: DpRect) = left < other.right && other.left < right && top < other.bottom && other.top < bottom

    @Test
    fun theCycleDayNeverOverlapsTheDayNumberAtDoubleFontSize() {
        setDayCell(fontScale = 2f)

        assertTrue(isPlaced(DAY))
        if (isPlaced(CYCLE_DAY)) assertFalse(bounds(CYCLE_DAY).intersects(bounds(DAY)))
    }

    @Test
    fun theCycleDayShowsAboveTheDayNumberAtNormalFontSize() {
        setDayCell(fontScale = 1f)

        assertTrue(isPlaced(CYCLE_DAY))
        assertFalse(bounds(CYCLE_DAY).intersects(bounds(DAY)))
    }

    @Test
    fun theRingCenterStaysInsideTheRingAtDoubleFontSize() {
        val record = MenstruationRecord(1, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 4))
        val estimate = PeriodEstimate(LocalDate.of(2026, 6, 29), LocalDate.of(2026, 7, 2), isPast = false, isApproximate = false)
        setScaledContent(fontScale = 2f) {
            HomeScreen(
                uiState = HistoryUiState(today = LocalDate.of(2026, 6, 24), isLoading = false, records = listOf(record), estimate = estimate),
                onRetry = {}, onMainAction = {}, onOpenDailyLog = {},
            )
        }
        val sentence = context.resources.getQuantityString(R.plurals.home_headline_period_in, 5, 5)
        val label = context.resources.getQuantityString(R.plurals.home_ring_period_in_label, 5)

        // The center column is centered in the 240 dp ring; the track's inner edge is 98 dp from the center
        // and today's marker reaches 2 dp further in.
        // Each line's own box (its glyph extent, not the whole text box) must stay inside that circle.
        val center = composeRule.onNodeWithContentDescription(sentence).fetchSemanticsNode().boundsInRoot.center
        val limit = INNER_RADIUS_DP * composeRule.density.density
        listOf("5", label).forEach { text ->
            val origin = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.topLeft
            val layout = textLayout(text)
            for (line in 0 until layout.lineCount) {
                val xs = listOf(layout.getLineLeft(line), layout.getLineRight(line))
                val ys = listOf(layout.getLineTop(line), layout.getLineBottom(line))
                xs.forEach { x ->
                    ys.forEach { y ->
                        val distance = hypot(origin.x + x - center.x, origin.y + y - center.y)
                        assertTrue("\"$text\" line $line reaches $distance px, limit $limit px", distance <= limit)
                    }
                }
            }
        }
        assertTrue(textLayout(label).lineCount <= 2)
    }

    private companion object {
        const val DAY = "day"
        const val CYCLE_DAY = "cycleDay"
        const val INNER_RADIUS_DP = 96f
    }
}
