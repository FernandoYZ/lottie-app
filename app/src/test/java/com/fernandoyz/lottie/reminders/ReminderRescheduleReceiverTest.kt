package com.fernandoyz.lottie.reminders

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v01-readiness S5: reminders are scheduled again when the clock or the time zone changes. */
class ReminderRescheduleReceiverTest {

    @Test
    fun `a time zone change replaces the pending runs`() {
        assertEquals(ReminderScheduler.Mode.Replace, ReminderRescheduleReceiver.modeFor(Intent.ACTION_TIMEZONE_CHANGED))
    }

    @Test
    fun `a clock change replaces the pending runs`() {
        assertEquals(ReminderScheduler.Mode.Replace, ReminderRescheduleReceiver.modeFor(Intent.ACTION_TIME_CHANGED))
    }

    @Test
    fun `reboot, update and the alarms permission still keep the pending runs`() {
        listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        ).forEach { assertEquals(it, ReminderScheduler.Mode.KeepPending, ReminderRescheduleReceiver.modeFor(it)) }
    }

    @Test
    fun `other actions are ignored`() {
        assertNull(ReminderRescheduleReceiver.modeFor("android.intent.action.SCREEN_ON"))
        assertNull(ReminderRescheduleReceiver.modeFor(null))
    }
}
