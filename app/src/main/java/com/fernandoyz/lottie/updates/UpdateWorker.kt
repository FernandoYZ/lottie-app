package com.fernandoyz.lottie.updates

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fernandoyz.lottie.LottieApplication
import java.io.IOException

/** app-updates: the monthly check. Without an answer it tries a few times more and then waits for the next month. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val updates = (applicationContext as LottieApplication).updateRepository
        return try {
            val version = updates.check()
            if (version != null && UpdateNotifier.show(applicationContext, version)) updates.markNotified(version)
            Result.success()
        } catch (e: IOException) {
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
        }
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
