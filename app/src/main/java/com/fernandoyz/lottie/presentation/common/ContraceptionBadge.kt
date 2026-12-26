package com.fernandoyz.lottie.presentation.common

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.ContraceptionMark
import com.fernandoyz.lottie.domain.ContraceptiveEvent
import com.fernandoyz.lottie.domain.ContraceptiveMethod

/**
 * contraception-calendar: the chip on the corner of a calendar day. Decorative: the day's description
 * already says it.
 */
@Composable
internal fun ContraceptionBadge(mark: ContraceptionMark, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    // An overdue chip is filled, so it differs from the next date in more than its colour.
    val overdue = mark is ContraceptionMark.Overdue
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(16.dp)
            .background(if (overdue) colors.error else colors.surfaceContainerLowest, CircleShape)
            .border(1.dp, if (overdue) colors.error else colors.outlineVariant, CircleShape),
    ) {
        Icon(painterResource(mark.iconRes()), contentDescription = null, tint = if (overdue) colors.onError else mark.tint(), modifier = Modifier.size(10.dp))
    }
}

@Composable
internal fun ContraceptionMark.tint(): Color = when (this) {
    ContraceptionMark.Done -> MaterialTheme.colorScheme.loggedDot
    is ContraceptionMark.Overdue -> MaterialTheme.colorScheme.error
    is ContraceptionMark.Due -> MaterialTheme.colorScheme.onSurface
}

@DrawableRes
internal fun ContraceptionMark.iconRes(): Int = when (this) {
    ContraceptionMark.Done -> R.drawable.ic_contraception_done
    is ContraceptionMark.Due -> method.iconRes()
    is ContraceptionMark.Overdue -> method.iconRes()
}

@DrawableRes
private fun ContraceptiveMethod.iconRes(): Int = when (this) {
    ContraceptiveMethod.CombinedPill, ContraceptiveMethod.ProgestinPill -> R.drawable.ic_contraception_pill_pack
    ContraceptiveMethod.Patch -> R.drawable.ic_contraception_patch
    ContraceptiveMethod.Ring -> R.drawable.ic_contraception_ring
    ContraceptiveMethod.MonthlyInjection, ContraceptiveMethod.QuarterlyInjection -> R.drawable.ic_contraception_injection
    ContraceptiveMethod.Implant -> R.drawable.ic_contraception_implant
    ContraceptiveMethod.Iud -> R.drawable.ic_contraception_iud
    ContraceptiveMethod.Custom, ContraceptiveMethod.None -> R.drawable.ic_contraception_custom
}

@StringRes
internal fun ContraceptionMark.textRes(): Int = when (this) {
    ContraceptionMark.Done -> R.string.contraception_mark_done
    // Only the methods counted from the last logged day, or replaced once, can be overdue.
    is ContraceptionMark.Overdue -> when (event) {
        ContraceptiveEvent.Injection -> R.string.contraception_mark_injection_overdue
        ContraceptiveEvent.Replacement -> R.string.contraception_mark_replacement_overdue
        else -> R.string.contraception_mark_custom_overdue
    }
    is ContraceptionMark.Due -> when (event) {
        ContraceptiveEvent.StartNewPack -> R.string.contraception_mark_new_pack
        ContraceptiveEvent.NewPatch -> R.string.contraception_mark_new_patch
        ContraceptiveEvent.ChangePatch -> R.string.contraception_mark_change_patch
        ContraceptiveEvent.RemovePatch -> R.string.contraception_mark_remove_patch
        ContraceptiveEvent.InsertRing -> R.string.contraception_mark_insert_ring
        ContraceptiveEvent.RemoveRing -> R.string.contraception_mark_remove_ring
        ContraceptiveEvent.Injection, ContraceptiveEvent.InjectionSoon -> R.string.contraception_mark_injection
        ContraceptiveEvent.Replacement, ContraceptiveEvent.ReplacementSoon -> R.string.contraception_mark_replacement
        ContraceptiveEvent.Custom, ContraceptiveEvent.TakePill -> R.string.contraception_mark_custom
    }
}
