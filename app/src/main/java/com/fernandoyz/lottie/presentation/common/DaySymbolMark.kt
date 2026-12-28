package com.fernandoyz.lottie.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.DaySymbol

/**
 * calendar-one-symbol: the heart or the dot under a day of the month. Decorative: the day's description
 * already says it has a log.
 */
@Composable
internal fun DaySymbolMark(symbol: DaySymbol, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(LOG_DISC_SIZE), contentAlignment = Alignment.Center) {
        when (symbol) {
            DaySymbol.Heart -> Icon(
                painterResource(R.drawable.ic_day_sex),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.loggedDot,
                modifier = Modifier.size(12.dp),
            )
            DaySymbol.Dot -> Box(Modifier.size(5.dp).background(MaterialTheme.colorScheme.secondary, CircleShape))
        }
    }
}
