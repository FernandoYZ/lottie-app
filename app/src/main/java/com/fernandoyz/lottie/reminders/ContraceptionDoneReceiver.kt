package com.fernandoyz.lottie.reminders

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import com.fernandoyz.lottie.LottieApplication
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.domain.ContraceptiveEvent
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.model.DailyLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * home-actions S3: the button of the contraception reminder. It logs the day without opening the app, except on
 * the notices before the day, where "Listo" only dismisses the notification.
 */
internal object ContraceptionDoneAction {

    /** Distinct from the content intents, whose request codes are the reminder ordinals. */
    const val REQUEST_CODE = 1_000

    /** The dismiss-only button has its own request code, so its extra never overwrites the done button's. */
    const val DISMISS_REQUEST_CODE = 1_001

    const val EXTRA_LOG_DAY = "com.fernandoyz.lottie.CONTRACEPTION_LOG_DAY"

    /** The button label for [event]. */
    @StringRes
    fun labelRes(event: ContraceptiveEvent): Int = when (event) {
        ContraceptiveEvent.TakePill, ContraceptiveEvent.StartNewPack -> R.string.reminder_action_taken
        ContraceptiveEvent.NewPatch, ContraceptiveEvent.ChangePatch, ContraceptiveEvent.InsertRing,
        ContraceptiveEvent.Injection, ContraceptiveEvent.Replacement,
        -> R.string.reminder_action_put_on
        ContraceptiveEvent.RemovePatch, ContraceptiveEvent.RemoveRing, ContraceptiveEvent.Custom,
        ContraceptiveEvent.InjectionSoon, ContraceptiveEvent.ReplacementSoon,
        -> R.string.reminder_action_done
    }

    /** False for the notices: logged as done, they would move the next injection, which counts from the logged day. */
    fun logsDay(event: ContraceptiveEvent): Boolean =
        event != ContraceptiveEvent.InjectionSoon && event != ContraceptiveEvent.ReplacementSoon

    /** What the button does before the notification is removed: marks [day] as done only when [logDay]. */
    suspend fun run(repository: DailyLogRepository, day: LocalDate, logDay: Boolean) {
        if (logDay) markDone(repository, day)
    }

    /** Marks [day]'s log as done and keeps everything else in it. */
    suspend fun markDone(repository: DailyLogRepository, day: LocalDate) {
        val current = repository.logs.first()[day] ?: DailyLog(day)
        repository.save(current.copy(contraception = true))
    }

    fun pendingIntent(context: Context, event: ContraceptiveEvent): PendingIntent {
        val logDay = logsDay(event)
        return PendingIntent.getBroadcast(
            context,
            if (logDay) REQUEST_CODE else DISMISS_REQUEST_CODE,
            Intent(context, ContraceptionDoneReceiver::class.java).putExtra(EXTRA_LOG_DAY, logDay),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    val notificationId: Int get() = Reminder.Pill.ordinal + 1
}

/** Runs the button of [ContraceptionDoneAction]: logs today when it should, and removes the reminder. */
class ContraceptionDoneReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as LottieApplication
        val logDay = intent.getBooleanExtra(ContraceptionDoneAction.EXTRA_LOG_DAY, true)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ContraceptionDoneAction.run(app.dailyLogRepository, LocalDate.now(app.clock), logDay)
                NotificationManagerCompat.from(app).cancel(ContraceptionDoneAction.notificationId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Do not log the exception: it may reference personal data. The notification stays, so it can be tried again.
            } finally {
                pending.finish()
            }
        }
    }
}
