package com.fernandoyz.lottie.core.time

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The device clock with the time zone read on every call. `Clock.systemDefaultZone()` keeps the zone of
 * the moment it was created, so a trip or a manual zone change would leave dates and reminders in the old
 * zone until the app restarted (v01-readiness S5).
 */
object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
}

/**
 * The current date for the screens, so a midnight, a clock change or a time-zone change shows up without
 * restarting the app (v01-readiness S4). [refresh] is called when the app comes to the foreground and on
 * the date and time broadcasts while it is there ([followDateChanges]).
 */
class Today(private val clock: Clock) {
    private val _date = MutableStateFlow(LocalDate.now(clock))
    val date: StateFlow<LocalDate> = _date.asStateFlow()

    fun refresh() {
        _date.value = LocalDate.now(clock)
    }
}
