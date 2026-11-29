package com.fernandoyz.lottie.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LockState {
    /** The setting is not read yet: nothing is shown, so no data flashes before the lock. */
    Loading,
    Locked,
    Unlocked,
}

/**
 * When Lottie asks for the phone lock (SECURITY §1): on open and on return from the background while the
 * setting is on. The phone's own lock screen covers the app while it is asked, so that does not count as
 * leaving. Lives in the process: a new process starts locked again.
 */
class AppLock(private val elapsedMillis: () -> Long = { System.nanoTime() / 1_000_000 }) {

    private val _state = MutableStateFlow(LockState.Loading)
    val state: StateFlow<LockState> = _state.asStateFlow()

    private var enabled: Boolean? = null
    private var authenticating = false

    fun onSettingLoaded(value: Boolean) {
        val first = enabled == null
        enabled = value
        when {
            !value -> _state.value = LockState.Unlocked
            // Turning it on from Settings keeps the open app unlocked until it leaves.
            first -> _state.value = LockState.Locked
        }
    }

    fun onBackground() {
        if (enabled == true && !authenticating && !systemScreen) _state.value = LockState.Locked
    }

    // The system file picker for "Exportar copia" and "Importar copia" (SECURITY §3) covers the app at the
    // user's request, like the phone lock screen; locking there would drop the picked file. But the user
    // can leave from the picker itself, and no other onStop comes then: a picker that stayed open longer
    // than a file choice takes counts as having left, and locks on return.
    private var systemScreen = false
    private var systemScreenSince = 0L

    fun onSystemScreenStarted() {
        systemScreen = true
        systemScreenSince = elapsedMillis()
    }

    fun onSystemScreenFinished() {
        val away = elapsedMillis() - systemScreenSince
        systemScreen = false
        if (away > SYSTEM_SCREEN_MAX_MILLIS) onBackground()
    }

    companion object {
        const val SYSTEM_SCREEN_MAX_MILLIS = 2 * 60 * 1000L
    }

    fun onAuthenticationStarted() {
        authenticating = true
    }

    fun onAuthenticationFinished(success: Boolean) {
        authenticating = false
        if (success) _state.value = LockState.Unlocked
    }
}
