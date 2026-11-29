package com.fernandoyz.lottie.reminders

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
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
 * Schedules each reminder's check with WorkManager (REMINDERS §4 and §6): one pending run per
 * enabled reminder at its own time, which schedules its next one. WorkManager keeps them across
 * reboots; the time is not exact.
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
    }

    fun schedule(reminder: Reminder, settings: ReminderSettings, mode: Mode) {
        val workManager = WorkManager.getInstance(context)
        val name = workName(reminder)
        if (reminder !in settings.enabled) {
            workManager.cancelUniqueWork(name)
            return
        }
        // Zoned, so a daylight-saving change does not shift the run by an hour.
        val now = ZonedDateTime.now(clock)
        val delay = Duration.between(now, ReminderRules.nextRun(now.toLocalDateTime(), settings.timeOf(reminder), afterARun = mode == Mode.AfterCurrent).atZone(now.zone))
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_REMINDER to reminder.name))
            .build()
        val policy = when (mode) {
            Mode.Replace -> ExistingWorkPolicy.REPLACE
            Mode.KeepPending -> ExistingWorkPolicy.KEEP
            Mode.AfterCurrent -> ExistingWorkPolicy.APPEND_OR_REPLACE
        }
        workManager.enqueueUniqueWork(name, policy, request)
    }

    private companion object {
        const val LEGACY_WORK_NAME = "daily_reminders"

        fun workName(reminder: Reminder) = "reminder_${reminder.name}"
    }
}
