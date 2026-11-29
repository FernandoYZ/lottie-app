package com.fernandoyz.lottie.data.dailylog

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyLogDao {

    @Query("SELECT * FROM daily_logs ORDER BY epoch_day")
    fun observeAll(): Flow<List<DailyLogEntity>>

    @Upsert
    suspend fun upsert(log: DailyLogEntity)

    @Query("DELETE FROM daily_logs WHERE epoch_day = :epochDay")
    suspend fun deleteByDay(epochDay: Long)

    // Copy of the data (SECURITY §3).
    @Query("SELECT * FROM daily_logs ORDER BY epoch_day")
    suspend fun getAll(): List<DailyLogEntity>

    @Query("DELETE FROM daily_logs")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(logs: List<DailyLogEntity>)
}
