package com.fernandoyz.lottie.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.LogCategory
import com.fernandoyz.lottie.domain.loggedCategories
import com.fernandoyz.lottie.domain.model.DailyLog

/** The icon of a daily-log card, also used for its disc on Home's week. */
@DrawableRes
fun LogCategory.iconRes(): Int = when (this) {
    LogCategory.Levels -> R.drawable.ic_log_levels
    LogCategory.Flow -> R.drawable.ic_log_flow
    LogCategory.Mood -> R.drawable.ic_day_mood
    LogCategory.Symptoms -> R.drawable.ic_log_symptoms
    LogCategory.Discharge -> R.drawable.ic_log_discharge
    LogCategory.Digestion -> R.drawable.ic_log_digestion
    LogCategory.Sex -> R.drawable.ic_day_sex
    LogCategory.PregnancyTest -> R.drawable.ic_log_pregnancy_test
    LogCategory.OvulationTest -> R.drawable.ic_day_ovulation
    LogCategory.Water -> R.drawable.ic_log_water
    LogCategory.Weight -> R.drawable.ic_log_weight
    LogCategory.Temperature -> R.drawable.ic_log_temperature
    LogCategory.Note -> R.drawable.ic_log_note
    LogCategory.Contraception -> R.drawable.ic_contraception_done
}

/**
 * week-discs: what was logged on a day, as small stacked discs no wider than the day's circle. Up to three;
 * with more, two and "+N". The mood shows the face that was chosen. Decorative: the day's description
 * already says it has a log.
 */
@Composable
internal fun LogDiscs(log: DailyLog?, modifier: Modifier = Modifier) {
    val hideSexualContent = LocalHideSexualContent.current
    val categories = log?.loggedCategories(hideSexualContent).orEmpty()
    val shown = if (categories.size > MAX_DISCS) categories.take(MAX_DISCS - 1) else categories
    val hidden = categories.size - shown.size
    Row(modifier = modifier.height(LOG_DISC_SIZE), horizontalArrangement = Arrangement.spacedBy(-DISC_OVERLAP)) {
        shown.forEachIndexed { index, category ->
            // The next disc covers the right edge, so the icon moves into the part that stays visible.
            val covered = index < shown.lastIndex || hidden > 0
            val face = if (category == LogCategory.Levels) log?.moodLevel?.let { MoodFaces[it - 1] } else null
            Disc {
                DiscIcon(face ?: category.iconRes(), covered, size = if (face != null) 11.5.dp else 9.dp)
            }
        }
        if (hidden > 0) {
            Disc {
                // In dp, like the disc: a larger system font would not fit it.
                val size = with(LocalDensity.current) { 8.dp.toSp() }
                Text(
                    text = "+$hidden",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = size, lineHeight = size, fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun DiscIcon(@DrawableRes icon: Int, covered: Boolean, size: Dp = 9.dp) {
    Icon(
        painterResource(icon),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.loggedDot,
        modifier = Modifier.offset(x = if (covered) -COVERED_SHIFT else 0.dp).size(size),
    )
}

@Composable
private fun Disc(content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(LOG_DISC_SIZE)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    ) { content() }
}

/** One disc for the calendar's one-line legend. */
@Composable
internal fun LogDiscSample() = Disc { DiscIcon(R.drawable.ic_log_symptoms, covered = false) }

internal val LOG_DISC_SIZE = 16.dp
private const val MAX_DISCS = 3
private val DISC_OVERLAP = 6.dp
private val COVERED_SHIFT = 1.8.dp
