package com.fernandoyz.lottie.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fernandoyz.lottie.LottieApplication

/**
 * v01-readiness S6: once a day, schedules the reminders again. Revoking the alarms permission cancels
 * every exact alarm without a broadcast, so without this the reminders would stop until the app is opened;
 * here they fall back to WorkManager. Pending runs are kept, and the per-reminder last run keeps a
 * rescheduled reminder from notifying twice the same day.
 */
class ReminderRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        ReminderRun.reschedule(applicationContext as LottieApplication)
        return Result.success()
    }
}
