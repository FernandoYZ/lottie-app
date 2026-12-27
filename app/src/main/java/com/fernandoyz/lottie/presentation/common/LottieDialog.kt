package com.fernandoyz.lottie.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * ios-dialogs: Lottie's alert, in the iOS 26 style. A white card with large rounded corners, the title and
 * message centred, and the actions as two equal capsules side by side: Cancel on grey, the main action
 * filled in rose (red when [destructive]).
 *
 * It takes the same slots as Material's AlertDialog, so the buttons stay the callers' TextButtons with their
 * tags: each capsule stretches its button to fill it, and recolours it through the theme (the rose and red
 * a button reads become white on the filled capsule, and dark grey on the Cancel one).
 * With an [alternativeButton] there are three actions, too many for one row: they stack, each at full width.
 * [wide] gives a time or date picker the room it needs.
 */
@Composable
fun LottieAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    alternativeButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    destructive: Boolean = false,
    wide: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = DialogShape,
            color = colors.surfaceContainerLowest,
            shadowElevation = 12.dp,
            modifier = modifier
                .fillMaxWidth(if (wide) 0.94f else 0.86f)
                .widthIn(max = if (wide) 400.dp else 340.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = if (wide) 12.dp else 20.dp, vertical = 20.dp),
            ) {
                if (title != null) {
                    ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center, color = colors.onSurface)) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { title() }
                    }
                }
                if (text != null) {
                    // The grey goes through LocalContentColor, not the style, so buttons inside keep their own colour.
                    CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                                .padding(top = if (title != null) 10.dp else 4.dp, start = 4.dp, end = 4.dp),
                        ) { text() }
                    }
                    }
                }
                val confirm: @Composable (Modifier) -> Unit = {
                    Capsule(
                        background = if (destructive) colors.error else colors.primary,
                        content = if (destructive) colors.onError else colors.onPrimary,
                        modifier = it,
                        slot = confirmButton,
                    )
                }
                val grey: @Composable (Modifier, @Composable () -> Unit) -> Unit = { capsule, slot ->
                    Capsule(background = colors.surfaceContainerHighest, content = colors.onSurface, modifier = capsule, slot = slot)
                }
                val actions = Modifier.fillMaxWidth().padding(top = 20.dp, start = if (wide) 8.dp else 0.dp, end = if (wide) 8.dp else 0.dp)
                if (alternativeButton != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = actions) {
                        confirm(Modifier.fillMaxWidth())
                        grey(Modifier.fillMaxWidth(), alternativeButton)
                        dismissButton?.let { grey(Modifier.fillMaxWidth(), it) }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = actions) {
                        dismissButton?.let { grey(Modifier.weight(1f), it) }
                        confirm(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** One action capsule: it stretches the caller's button to its size and recolours its text. */
@Composable
private fun Capsule(background: Color, content: Color, modifier: Modifier, slot: @Composable () -> Unit) {
    val theme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
        modifier = modifier.heightIn(min = 48.dp).clip(CapsuleShape).background(background),
    ) {
        MaterialTheme(
            colorScheme = theme.copy(primary = content, error = content),
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
        ) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)) { slot() }
        }
    }
}

private val DialogShape = RoundedCornerShape(32.dp)
private val CapsuleShape = RoundedCornerShape(percent = 50)
