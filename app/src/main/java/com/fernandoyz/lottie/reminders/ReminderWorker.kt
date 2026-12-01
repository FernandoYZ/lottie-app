package com.fernandoyz.lottie.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fernandoyz.lottie.LottieApplication
import com.fernandoyz.lottie.domain.Reminder

/** Runs one reminder's check, shows it when due and schedules its next check (no alarms permission). */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val name = inputData.getString(KEY_REMINDER)
        // A run without a reminder is the single daily check queued by the previous version:
        // it checks the reminders that version had, once, and hands over to one work per reminder.
        val reminder = Reminder.entries.firstOrNull { it.name == name }
        val reminders = reminder?.let(::setOf) ?: setOf(Reminder.PeriodSoon, Reminder.FertileWindow, Reminder.DailyLog)
        ReminderRun.run(applicationContext as LottieApplication, reminders, reminder)
        return Result.success()
    }

    companion object {
        const val KEY_REMINDER = "reminder"
    }
}
