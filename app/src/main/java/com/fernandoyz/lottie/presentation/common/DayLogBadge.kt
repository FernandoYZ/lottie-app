package com.fernandoyz.lottie.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.model.DailyLog
import java.time.LocalDate

/**
 * The single icon a calendar day shows for what was logged on it. The drawables are placeholders
 * with stable names (ic_day_*), so the designer's SVGs can replace them without code changes.
 */
enum class DayLogBadge(@DrawableRes val icon: Int) {
    Sex(R.drawable.ic_day_sex),
    Mood(R.drawable.ic_day_mood),
    Several(R.drawable.ic_day_several),
    Other(R.drawable.ic_day_logged),
}

/** The badge of each logged day, recomputed only when the logs or the privacy setting change. */
@Composable
fun rememberLogBadges(logs: Map<LocalDate, DailyLog>): Map<LocalDate, DayLogBadge> {
    val hideSexualContent = LocalHideSexualContent.current
    return remember(logs, hideSexualContent) {
        buildMap { logs.forEach { (date, log) -> log.badge(hideSexualContent)?.let { put(date, it) } } }
    }
}

/**
 * Sex and mood get their own icon; anything else counts as one "other" kind. Two or more kinds show
 * [DayLogBadge.Several]. With sexual content hidden, sex counts as "other", so the heart never shows.
 * Null for an empty day.
 */
fun DailyLog.badge(hideSexualContent: Boolean): DayLogBadge? {
    if (isEmpty) return null
    val hasSex = sex.isNotEmpty() || sexDrive != null
    val hasMood = moods.isNotEmpty() || moodLevel != null
    val sexShown = hasSex && !hideSexualContent
    val hasOther = (hasSex && hideSexualContent) || !copy(sex = emptySet(), sexDrive = null, moods = emptySet(), moodLevel = null).isEmpty
    val kinds = listOf(sexShown, hasMood, hasOther).count { it }
    return when {
        kinds >= 2 -> DayLogBadge.Several
        sexShown -> DayLogBadge.Sex
        hasMood -> DayLogBadge.Mood
        else -> DayLogBadge.Other
    }
}
