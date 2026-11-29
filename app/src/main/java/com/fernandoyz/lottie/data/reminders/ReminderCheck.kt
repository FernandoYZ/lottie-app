package com.fernandoyz.lottie.data.reminders

import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderRules
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate

/**
 * The check of each reminder at its own time (REMINDERS §1 and §6): which of [reminders] to send
 * today, with the current data, each at most once per day.
 */
class ReminderCheck(
    private val reminderRepository: ReminderRepository,
    private val historyRepository: HistoryRepository,
    private val setupRepository: SetupRepository,
    private val dailyLogRepository: DailyLogRepository,
    private val clock: Clock,
) {
    suspend fun run(reminders: Set<Reminder>): Set<Reminder> {
        val today = LocalDate.now(clock)
        val settings = reminderRepository.settings.first()
        val toCheck = reminders.intersect(settings.enabled).filter { reminderRepository.markRun(it, today) }.toSet()
        if (toCheck.isEmpty()) return emptySet()

        return ReminderRules.due(
            enabled = toCheck,
            records = historyRepository.records.first(),
            manualCycleLengthDays = setupRepository.manualCycleLengthDays.first(),
            loggedToday = today in dailyLogRepository.logs.first(),
            today = today,
            adjustments = setupRepository.predictionAdjustments.first(),
        )
    }
}
