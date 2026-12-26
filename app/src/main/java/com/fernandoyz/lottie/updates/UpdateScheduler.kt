package com.fernandoyz.lottie.updates

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** app-updates: keeps one check a month pending while the check is on. The day does not have to be exact. */
class UpdateScheduler(private val context: Context) {

    fun schedule(enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(PERIOD_DAYS, TimeUnit.DAYS)
            // Not on the first start: there is time to find the switch before Lottie connects.
            .setInitialDelay(FIRST_DELAY_DAYS, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        // KEEP: opening the app does not start the month again.
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private companion object {
        const val WORK_NAME = "update_check"
        const val PERIOD_DAYS = 30L
        const val FIRST_DELAY_DAYS = 1L
    }
}
