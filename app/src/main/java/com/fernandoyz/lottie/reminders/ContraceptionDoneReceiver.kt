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

/** home-actions S3: the button of the contraception reminder that logs the day without opening the app. */
internal object ContraceptionDoneAction {

    /** Distinct from the content intents, whose request codes are the reminder ordinals. */
    const val REQUEST_CODE = 1_000

    /** The button label for [event], or null when it is only a notice and there is nothing to log yet. */
    @StringRes
    fun labelRes(event: ContraceptiveEvent): Int? = when (event) {
        ContraceptiveEvent.TakePill, ContraceptiveEvent.StartNewPack -> R.string.reminder_action_taken
        ContraceptiveEvent.NewPatch, ContraceptiveEvent.ChangePatch, ContraceptiveEvent.InsertRing,
        ContraceptiveEvent.Injection, ContraceptiveEvent.Replacement,
        -> R.string.reminder_action_put_on
        ContraceptiveEvent.RemovePatch, ContraceptiveEvent.RemoveRing, ContraceptiveEvent.Custom -> R.string.reminder_action_done
        // A notice logged as done would move the next injection, which counts from the logged day.
        ContraceptiveEvent.InjectionSoon, ContraceptiveEvent.ReplacementSoon -> null
    }

    /** Marks [day]'s log as done and keeps everything else in it. */
    suspend fun markDone(repository: DailyLogRepository, day: LocalDate) {
        val current = repository.logs.first()[day] ?: DailyLog(day)
        repository.save(current.copy(contraception = true))
    }

    fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, ContraceptionDoneReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    val notificationId: Int get() = Reminder.Pill.ordinal + 1
}

/** Runs the button of [ContraceptionDoneAction]: logs today and removes the reminder. */
class ContraceptionDoneReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as LottieApplication
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ContraceptionDoneAction.markDone(app.dailyLogRepository, LocalDate.now(app.clock))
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
