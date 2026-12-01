package com.fernandoyz.lottie.core.time

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Keeps [Today] current while [owner] is visible: a refresh when it comes back to the foreground (the
 * date may have changed in the background) and on every date, clock and time-zone broadcast meanwhile.
 * TIME_TICK arrives each minute and also covers a missed DATE_CHANGED.
 */
fun Today.followDateChanges(context: Context, owner: LifecycleOwner) {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_TIME_TICK)
        addAction(Intent.ACTION_DATE_CHANGED)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }
    owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            refresh()
            // System broadcasts still arrive at a receiver that is not exported.
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }

        override fun onStop(owner: LifecycleOwner) {
            context.unregisterReceiver(receiver)
        }
    })
}

/** The app's [Today] for the navigation graph; null outside the app, where the graph makes its own. */
val LocalToday = staticCompositionLocalOf<Today?> { null }
