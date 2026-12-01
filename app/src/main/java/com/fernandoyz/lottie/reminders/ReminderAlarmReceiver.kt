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
 */
class ReminderRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        val app = context.applicationContext as LottieApplication
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ReminderRun.reschedule(app)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
