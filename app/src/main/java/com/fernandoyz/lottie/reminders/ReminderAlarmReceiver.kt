package com.fernandoyz.lottie.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fernandoyz.lottie.LottieApplication
import com.fernandoyz.lottie.domain.Reminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** exact-reminders: one reminder's exact alarm went off; runs its check and sets the next alarm. */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminder = Reminder.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_REMINDER) } ?: return
        val app = context.applicationContext as LottieApplication
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ReminderRun.run(app, reminder)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_REMINDER = "reminder"
    }
}

/**
 * exact-reminders: alarms do not survive a reboot or an app update, and a newly granted alarms permission
 * should move the reminders from WorkManager to alarms. Schedules them again in all three cases.
 *
 * v01-readiness S5: a clock or time-zone change moves the reminder times, so those replace the pending
 * runs, computed again in the current zone. The per-reminder last run keeps a same-day rerun from
 * notifying twice.
 */
class ReminderRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val mode = modeFor(intent.action) ?: return
        val app = context.applicationContext as LottieApplication
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ReminderRun.reschedule(app, mode)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val KEEP_PENDING = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
        private val REPLACE = setOf(Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED)

        /** How [action] reschedules the reminders, or null when it is not one this receiver handles. */
        internal fun modeFor(action: String?): ReminderScheduler.Mode? = when (action) {
            in REPLACE -> ReminderScheduler.Mode.Replace
            in KEEP_PENDING -> ReminderScheduler.Mode.KeepPending
            else -> null
        }
    }
}
