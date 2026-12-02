package com.fernandoyz.lottie.reminders

import com.fernandoyz.lottie.LottieApplication
import com.fernandoyz.lottie.domain.Reminder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** What a reminder's run does, from WorkManager or from an exact alarm. */
internal object ReminderRun {

    /** Shows the [reminders] that are due and schedules [next]'s following run (null: every reminder). */
    suspend fun run(app: LottieApplication, reminders: Set<Reminder>, next: Reminder?) {
        try {
            val due = app.reminderCheck.run(reminders)
            ReminderNotifier.show(app, due.reminders, app.reminderRepository.settings.first(), due.contraception)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Do not log the exception: it may reference personal data. Try again tomorrow.
        }
        try {
            val settings = app.reminderRepository.settings.first()
            if (next != null) {
                app.reminderScheduler.schedule(next, settings, ReminderScheduler.Mode.AfterCurrent)
            } else {
                // Not schedule(settings, …): it cancels the previous version's work, which may be this run.
                Reminder.entries.forEach { app.reminderScheduler.schedule(it, settings, ReminderScheduler.Mode.KeepPending) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The next app start schedules it again.
        }
    }

    suspend fun run(app: LottieApplication, reminder: Reminder) = run(app, setOf(reminder), reminder)

    suspend fun reschedule(app: LottieApplication, mode: ReminderScheduler.Mode = ReminderScheduler.Mode.KeepPending) {
        try {
            app.reminderScheduler.schedule(app.reminderRepository.settings.first(), mode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Do not log: settings are personal data. The next app start tries again.
        }
    }
}
