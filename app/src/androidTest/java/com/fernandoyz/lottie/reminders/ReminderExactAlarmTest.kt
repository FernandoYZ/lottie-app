package com.fernandoyz.lottie.reminders

import android.app.AlarmManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * exact-reminders: with the alarms permission, each reminder is an exact alarm at its time, so Android
 * cannot postpone it for hours like a background job. Synthetic settings only.
 */
@RunWith(AndroidJUnit4::class)
class ReminderExactAlarmTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val zone = ZoneId.systemDefault()
    private val clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), zone)
    private val scheduler = ReminderScheduler(context, clock)
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    @Before
    fun allowExactAlarms() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            instrumentation.uiAutomation.executeShellCommand("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow").close()
            Thread.sleep(500)
        }
    }

    @After
    fun cancelEverything() {
        scheduler.schedule(ReminderSettings(), ReminderScheduler.Mode.Replace)
    }

    @Test
    fun anEnabledReminderIsAnExactAlarmAndNotABackgroundJob() {
        assertTrue(ExactAlarms.allowed(context))

        scheduler.schedule(ReminderSettings(enabled = setOf(Reminder.DailyLog), times = mapOf(Reminder.DailyLog to LocalTime.of(21, 0))), ReminderScheduler.Mode.Replace)

        assertNotNull(ReminderScheduler.existingAlarm(context, Reminder.DailyLog))
        assertNull(ReminderScheduler.existingAlarm(context, Reminder.Pill))
        val works = WorkManager.getInstance(context).getWorkInfosForUniqueWork("reminder_DailyLog").get()
        assertFalse(works.any { it.state == WorkInfo.State.ENQUEUED })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) assertTrue(alarmManager.canScheduleExactAlarms())
    }

    @Test
    fun turningAReminderOffRemovesItsAlarm() {
        val on = ReminderSettings(enabled = setOf(Reminder.Pill))
        scheduler.schedule(on, ReminderScheduler.Mode.Replace)
        assertNotNull(ReminderScheduler.existingAlarm(context, Reminder.Pill))

        scheduler.schedule(on.copy(enabled = emptySet()), ReminderScheduler.Mode.Replace)

        assertNull(ReminderScheduler.existingAlarm(context, Reminder.Pill))
        assertEquals(0, WorkManager.getInstance(context).getWorkInfosForUniqueWork("reminder_Pill").get().count { it.state == WorkInfo.State.ENQUEUED })
    }
}
