package com.fernandoyz.lottie.data.backup

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.data.dailylog.DailyLogEntity
import com.fernandoyz.lottie.data.history.LottieDatabase
import com.fernandoyz.lottie.data.history.MenstruationRecordEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** SECURITY §3 on a real (in-memory) Room database. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class BackupDatabaseTest {

    private val database = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        LottieDatabase::class.java,
    ).build()

    @After
    fun close() = database.close()

    @Test
    fun replacingKeepsTheIdsOfTheCopyAndDropsTheOldData() = runBlocking {
        database.menstruationRecordDao().insert(MenstruationRecordEntity(startEpochDay = 1, endEpochDay = 3))
        database.dailyLogDao().upsert(DailyLogEntity(2, null, false, "", "", "", "", "", null, "vieja"))
        val records = listOf(MenstruationRecordEntity(40, 20_600, 20_604), MenstruationRecordEntity(41, 20_630, null))
        val logs = listOf(DailyLogEntity(20_601, "Heavy", true, "Calm", "", "", "", "", null, "nueva", waterMl = 500))

        database.replaceFromBackup(records, logs)

        val (storedRecords, storedLogs) = database.readForBackup()
        assertEquals(records.sortedByDescending { it.startEpochDay }, storedRecords)
        assertEquals(logs, storedLogs)
    }
}
