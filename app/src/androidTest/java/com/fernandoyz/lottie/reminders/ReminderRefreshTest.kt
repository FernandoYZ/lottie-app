package com.fernandoyz.lottie.reminders

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * v01-readiness S6: a daily background check schedules the reminders again, so they come back after the
 * alarms permission is revoked without opening the app. Synthetic settings only.
 */
@RunWith(AndroidJUnit4::class)
class ReminderRefreshTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneId.systemDefault())
    private val scheduler = ReminderScheduler(context, clock)
    private val workManager = WorkManager.getInstance(context)

    @After
    fun cancelEverything() {
        scheduler.schedule(ReminderSettings(), ReminderScheduler.Mode.Replace)
    }

    private fun refreshWorks() = workManager.getWorkInfosForUniqueWork(ReminderScheduler.REFRESH_WORK_NAME).get()
        .filter { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }

    @Test
    fun anEnabledReminderQueuesOneDailyRefresh() {
        val settings = ReminderSettings(enabled = setOf(Reminder.Pill))

        scheduler.schedule(settings, ReminderScheduler.Mode.Replace)
        scheduler.schedule(settings, ReminderScheduler.Mode.KeepPending)

        val works = refreshWorks()
        assertEquals(1, works.size)
        assertTrue(works.single().periodicityInfo!!.repeatIntervalMillis == TimeUnit.DAYS.toMillis(1))
    }

    @Test
    fun withoutRemindersThereIsNoRefresh() {
        scheduler.schedule(ReminderSettings(enabled = setOf(Reminder.Pill)), ReminderScheduler.Mode.Replace)

        scheduler.schedule(ReminderSettings(), ReminderScheduler.Mode.Replace)

        assertEquals(0, refreshWorks().size)
    }
}
