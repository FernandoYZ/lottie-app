package com.fernandoyz.lottie.data.backup

import androidx.room.withTransaction
import com.fernandoyz.lottie.data.dailylog.DailyLogEntity
import com.fernandoyz.lottie.data.history.LottieDatabase
import com.fernandoyz.lottie.data.history.MenstruationRecordEntity

/** Both tables as stored, for "Exportar copia" (SECURITY §3). */
suspend fun LottieDatabase.readForBackup(): Pair<List<MenstruationRecordEntity>, List<DailyLogEntity>> =
    withTransaction { menstruationRecordDao().getAll() to dailyLogDao().getAll() }

/** "Importar copia": both tables at once, keeping the record ids of the copy; a failure leaves the old data. */
suspend fun LottieDatabase.replaceFromBackup(records: List<MenstruationRecordEntity>, logs: List<DailyLogEntity>) {
    withTransaction {
        menstruationRecordDao().deleteAll()
        menstruationRecordDao().insertAll(records)
        dailyLogDao().deleteAll()
        dailyLogDao().insertAll(logs)
    }
}
