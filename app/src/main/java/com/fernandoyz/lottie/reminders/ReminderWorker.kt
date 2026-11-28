package com.fernandoyz.lottie.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fernandoyz.lottie.LottieApplication
import com.fernandoyz.lottie.domain.Reminder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** Runs one reminder's check, shows it when due and schedules its next check. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as LottieApplication
        val name = inputData.getString(KEY_REMINDER)
        // A run without a reminder is the single daily check queued by the previous version:
        // it checks the reminders that version had, once, and hands over to one work per reminder.
        val reminder = Reminder.entries.firstOrNull { it.name == name }
        val reminders = reminder?.let(::setOf) ?: setOf(Reminder.PeriodSoon, Reminder.FertileWindow, Reminder.DailyLog)
        try {
            val due = app.reminderCheck.run(reminders)
            ReminderNotifier.show(applicationContext, due, app.reminderRepository.settings.first())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Do not log the exception: it may reference personal data. Try again tomorrow.
        }
        try {
            val settings = app.reminderRepository.settings.first()
            if (reminder != null) {
                app.reminderScheduler.schedule(reminder, settings, ReminderScheduler.Mode.AfterCurrent)
            } else {
                // Not schedule(settings, …): it cancels the previous version's work, which is this run.
                Reminder.entries.forEach { app.reminderScheduler.schedule(it, settings, ReminderScheduler.Mode.KeepPending) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The next app start schedules it again.
        }
        return Result.success()
    }

    companion object {
        const val KEY_REMINDER = "reminder"
    }
}
