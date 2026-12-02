package com.fernandoyz.lottie.data.reminders

import com.fernandoyz.lottie.data.contraception.ContraceptionRepository
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.ContraceptionReminder
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderRules
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate

/** The reminders to send now; [contraception] is what the Pill reminder says when it is among them (contraception S2). */
data class DueReminders(val reminders: Set<Reminder>, val contraception: ContraceptionReminder?)

/**
 * The check of each reminder at its own time (REMINDERS §1 and §6): which of [reminders] to send
 * today, with the current data, each at most once per day.
 */
class ReminderCheck(
    private val reminderRepository: ReminderRepository,
    private val historyRepository: HistoryRepository,
    private val setupRepository: SetupRepository,
    private val dailyLogRepository: DailyLogRepository,
    private val contraceptionRepository: ContraceptionRepository,
    private val clock: Clock,
) {
    suspend fun run(reminders: Set<Reminder>): DueReminders {
        val today = LocalDate.now(clock)
        val settings = reminderRepository.settings.first()
        val toCheck = reminders.intersect(settings.enabled).filter { reminderRepository.markRun(it, today) }.toSet()
        if (toCheck.isEmpty()) return DueReminders(emptySet(), null)

        val logs = dailyLogRepository.logs.first()
        val contraception = contraceptionRepository.settings.first()
        // contraception S2, S3: the daily log says when the method's event was done.
        val doneToday = logs[today]?.contraception == true
        val lastLogged = logs.filter { (date, log) -> log.contraception && date.isBefore(today) }.keys.maxOrNull()
        val due = ReminderRules.due(
            enabled = toCheck,
            records = historyRepository.records.first(),
            manualCycleLengthDays = setupRepository.manualCycleLengthDays.first(),
            loggedToday = today in logs,
            today = today,
            adjustments = setupRepository.predictionAdjustments.first(),
            contraception = contraception,
            contraceptionDoneToday = doneToday,
            lastContraceptionLogged = lastLogged,
        )
        val pill = if (Reminder.Pill in due) ReminderRules.contraceptionReminder(contraception, today, lastLogged, doneToday) else null
        return DueReminders(due, pill)
    }
}
