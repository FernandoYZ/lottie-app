package com.fernandoyz.lottie.data.history

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.data.dailylog.DailyLogEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** DAILY_LOG §6: version 1 → 2 adds `daily_logs` and leaves the history untouched. Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class LottieDatabaseMigrationTest {

    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), LottieDatabase::class.java)

    @Test
    fun migrationFrom1To2KeepsMenstruationsAndAddsDailyLogs() = runBlocking {
        helper.createDatabase(dbName, 1).apply {
            execSQL("INSERT INTO menstruation_records (start_epoch_day, end_epoch_day) VALUES (100, 104)")
            execSQL("INSERT INTO menstruation_records (start_epoch_day, end_epoch_day) VALUES (130, NULL)")
            close()
        }

        // Validates the migrated schema against the exported 2.json.
        helper.runMigrationsAndValidate(dbName, 2, true).close()

        val database = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            LottieDatabase::class.java,
            dbName,
        ).build()
        try {
            val records = database.menstruationRecordDao().getAll().map { it.startEpochDay to it.endEpochDay }
            assertEquals(listOf(130L to null, 100L to 104L), records)

            val log = DailyLogEntity(120, "Light", true, "Calm", "", "", "", "", null, "")
            database.dailyLogDao().upsert(log)
            assertEquals(listOf(log), database.dailyLogDao().observeAll().first())
        } finally {
            database.close()
        }
    }

    /** DAILY_LOG §8: version 2 → 3 adds empty columns and keeps every existing log and menstruation. */
    @Test
    fun migrationFrom2To3KeepsLogsAndMenstruations() = runBlocking {
        helper.createDatabase(dbName, 2).apply {
            execSQL("INSERT INTO menstruation_records (start_epoch_day, end_epoch_day) VALUES (100, 104)")
            execSQL(
                "INSERT INTO daily_logs (epoch_day, menstrual_flow, clots, moods, symptoms, discharge, digestion, sex, sex_drive, note) " +
                    "VALUES (120, 'Light', 1, 'Calm', '', '', '', '', NULL, 'nota')",
            )
            close()
        }

        // Validates the migrated schema against the exported 3.json.
        helper.runMigrationsAndValidate(dbName, 3, true).close()

        val database = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            LottieDatabase::class.java,
            dbName,
        ).build()
        try {
            assertEquals(listOf(100L to 104L), database.menstruationRecordDao().getAll().map { it.startEpochDay to it.endEpochDay })
            assertEquals(
                listOf(DailyLogEntity(120, "Light", true, "Calm", "", "", "", "", null, "nota")),
                database.dailyLogDao().observeAll().first(),
            )
        } finally {
            database.close()
        }
    }

    /** CYCLE_SUMMARY §1: version 3 → 4 adds empty level columns and keeps every existing log. */
    @Test
    fun migrationFrom3To4KeepsLogs() = runBlocking {
        helper.createDatabase(dbName, 3).apply {
            execSQL("INSERT INTO menstruation_records (start_epoch_day, end_epoch_day) VALUES (100, 104)")
            execSQL(
                "INSERT INTO daily_logs (epoch_day, menstrual_flow, clots, moods, symptoms, discharge, digestion, sex, sex_drive, note, water_ml, weight_tenths_kg) " +
                    "VALUES (120, NULL, 0, '', 'Cramps', '', '', '', NULL, '', 500, 654)",
            )
            close()
        }

        helper.runMigrationsAndValidate(dbName, 4, true).close()

        val database = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            LottieDatabase::class.java,
            dbName,
        ).build()
        try {
            assertEquals(listOf(100L to 104L), database.menstruationRecordDao().getAll().map { it.startEpochDay to it.endEpochDay })
            assertEquals(
                listOf(DailyLogEntity(120, null, false, "", "Cramps", "", "", "", null, "", waterMl = 500, weightTenthsKg = 654)),
                database.dailyLogDao().observeAll().first(),
            )
        } finally {
            database.close()
        }
    }

    @Test
    fun migrationFrom4To5KeepsNotesAndAddsAnEmptyTitle() = runBlocking {
        helper.createDatabase(dbName, 4).apply {
            execSQL("INSERT INTO menstruation_records (start_epoch_day, end_epoch_day) VALUES (100, 104)")
            execSQL(
                "INSERT INTO daily_logs (epoch_day, menstrual_flow, clots, moods, symptoms, discharge, digestion, sex, sex_drive, note, water_ml, mood_level) " +
                    "VALUES (120, NULL, 0, '', '', '', '', '', NULL, 'Nota vieja', 0, 3)",
            )
            close()
        }

        helper.runMigrationsAndValidate(dbName, 5, true).close()

        val database = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            LottieDatabase::class.java,
            dbName,
        ).build()
        try {
            assertEquals(listOf(100L to 104L), database.menstruationRecordDao().getAll().map { it.startEpochDay to it.endEpochDay })
            assertEquals(
                listOf(DailyLogEntity(120, null, false, "", "", "", "", "", null, "Nota vieja", moodLevel = 3, noteTitle = null)),
                database.dailyLogDao().observeAll().first(),
            )
        } finally {
            database.close()
        }
    }

    // contraception S5: version 6 adds `contraception` with default 0; existing rows keep their values.
    @Test
    fun migrationFrom5To6KeepsLogsWithContraceptionOff() = runBlocking {
        helper.createDatabase(dbName, 5).apply {
            execSQL("INSERT INTO menstruation_records (start_epoch_day, end_epoch_day) VALUES (100, 104)")
            execSQL(
                "INSERT INTO daily_logs (epoch_day, menstrual_flow, clots, moods, symptoms, discharge, digestion, sex, sex_drive, note, water_ml, note_title) " +
                    "VALUES (120, 'Light', 1, 'Calm', '', '', '', '', NULL, 'Nota vieja', 500, 'Título viejo')",
            )
            close()
        }

        helper.runMigrationsAndValidate(dbName, 6, true).close()

        val database = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            LottieDatabase::class.java,
            dbName,
        ).build()
        try {
            assertEquals(listOf(100L to 104L), database.menstruationRecordDao().getAll().map { it.startEpochDay to it.endEpochDay })
            assertEquals(
                listOf(
                    DailyLogEntity(
                        120, "Light", true, "Calm", "", "", "", "", null, "Nota vieja",
                        waterMl = 500, noteTitle = "Título viejo", contraception = false,
                    ),
                ),
                database.dailyLogDao().observeAll().first(),
            )
        } finally {
            database.close()
        }
    }
}
