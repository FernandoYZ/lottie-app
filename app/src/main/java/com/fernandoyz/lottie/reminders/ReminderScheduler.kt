package com.fernandoyz.lottie.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderRules
import com.fernandoyz.lottie.domain.ReminderSettings
import java.time.Clock
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Schedules each reminder's check (REMINDERS §4 and §6): one pending run per enabled reminder at its own
 * time, which schedules its next one.
 *
 * exact-reminders: with the alarms permission the run is an exact alarm ([ReminderAlarmReceiver]), which
 * Android does not postpone. Without it, WorkManager runs it, and Android may delay that for hours when it
 * thinks the app is rarely used (seen on the S25 on 2026-12-01: 09:00 reminders shown at 11:28).
 */
class ReminderScheduler(private val context: Context, private val clock: Clock) {

    /** How a new run relates to the pending one. */
    enum class Mode {
        /** Settings changed: the new time replaces the pending run. */
        Replace,

        /** App start: keep the pending run if there is one. */
        KeepPending,

        /** From the running check: queue after it, so it does not cancel itself. */
        AfterCurrent,
    }

    /** Schedules every enabled reminder and cancels the others. */
    fun schedule(settings: ReminderSettings, mode: Mode) {
        // The single daily check of the previous version; each reminder has its own work now.
        // Not on app start: WorkManager may have started the process to run that very work, and
        // cancelling it would lose today's reminders. It hands over by itself when it runs, and the
        // per-reminder last run keeps the new works from repeating what it sent.
        if (mode != Mode.KeepPending) WorkManager.getInstance(context).cancelUniqueWork(LEGACY_WORK_NAME)
        Reminder.entries.forEach { schedule(it, settings, mode) }
        scheduleRefresh(enabled = settings.enabled.isNotEmpty())
    }

    /** The daily [ReminderRefreshWorker] while any reminder is on (v01-readiness S6); KEEP leaves a queued one as it is. */
    private fun scheduleRefresh(enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(REFRESH_WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<ReminderRefreshWorker>(1, TimeUnit.DAYS).build()
        workManager.enqueueUniquePeriodicWork(REFRESH_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun schedule(reminder: Reminder, settings: ReminderSettings, mode: Mode) {
        val workManager = WorkManager.getInstance(context)
        val name = workName(reminder)
        if (reminder !in settings.enabled) {
            workManager.cancelUniqueWork(name)
            cancelAlarm(reminder)
            return
        }
        // Zoned, so a daylight-saving change does not shift the run by an hour.
        val now = ZonedDateTime.now(clock)
        val next = ReminderRules.nextRun(now.toLocalDateTime(), settings.timeOf(reminder), afterARun = mode == Mode.AfterCurrent)
            .atZone(now.zone)

        if (ExactAlarms.allowed(context)) {
            // A running work is the one calling with AfterCurrent: cancelling it would stop it midway.
            if (mode != Mode.AfterCurrent) workManager.cancelUniqueWork(name)
            // Setting the same alarm again replaces it, so app starts do not pile alarms up.
            context.getSystemService(AlarmManager::class.java)
                .setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), alarmIntent(context, reminder))
            return
        }

        cancelAlarm(reminder)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_REMINDER to reminder.name))
            .build()
        val policy = when (mode) {
            Mode.Replace -> ExistingWorkPolicy.REPLACE
            Mode.KeepPending -> ExistingWorkPolicy.KEEP
            Mode.AfterCurrent -> ExistingWorkPolicy.APPEND_OR_REPLACE
        }
        workManager.enqueueUniqueWork(name, policy, request)
    }

    private fun cancelAlarm(reminder: Reminder) {
        val pending = existingAlarm(context, reminder) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pending)
        pending.cancel()
    }

    companion object {
        private const val LEGACY_WORK_NAME = "daily_reminders"
        internal const val REFRESH_WORK_NAME = "reminders_refresh"

        private fun workName(reminder: Reminder) = "reminder_${reminder.name}"

        private fun intent(context: Context, reminder: Reminder) =
            Intent(context, ReminderAlarmReceiver::class.java).putExtra(ReminderAlarmReceiver.EXTRA_REMINDER, reminder.name)

        private fun alarmIntent(context: Context, reminder: Reminder): PendingIntent = PendingIntent.getBroadcast(
            context, reminder.ordinal, intent(context, reminder), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** The pending alarm of [reminder], or null when it has none. */
        fun existingAlarm(context: Context, reminder: Reminder): PendingIntent? = PendingIntent.getBroadcast(
            context, reminder.ordinal, intent(context, reminder), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/** Whether Lottie may set exact alarms: always before Android 12, a user permission since. */
object ExactAlarms {
    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}
