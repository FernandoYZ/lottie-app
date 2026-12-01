package com.fernandoyz.lottie.core.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

/** v01-readiness S4-S5: today and the time zone follow the device while the app runs. */
class TodayTest {

    private class MutableClock(var now: Instant, private val zone: ZoneId) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)
        override fun instant(): Instant = now
    }

    private val lima = ZoneId.of("America/Lima")

    @Test
    fun `refreshing after midnight moves today to the new date`() {
        val clock = MutableClock(LocalDate.of(2026, 6, 15).atTime(23, 59).atZone(lima).toInstant(), lima)
        val today = Today(clock)
        assertEquals(LocalDate.of(2026, 6, 15), today.date.value)

        clock.now = clock.now.plusSeconds(120)
        today.refresh()

        assertEquals(LocalDate.of(2026, 6, 16), today.date.value)
    }

    @Test
    fun `refreshing on the same day keeps the date`() {
        val clock = MutableClock(LocalDate.of(2026, 6, 15).atTime(10, 0).atZone(lima).toInstant(), lima)
        val today = Today(clock)

        clock.now = clock.now.plusSeconds(3600)
        today.refresh()

        assertEquals(LocalDate.of(2026, 6, 15), today.date.value)
    }

    @Test
    fun `the device clock reads the time zone on every call`() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Lima"))
            val clock = DeviceClock
            assertEquals(ZoneId.of("America/Lima"), clock.zone)

            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))

            assertEquals(ZoneId.of("Asia/Tokyo"), clock.zone)
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
