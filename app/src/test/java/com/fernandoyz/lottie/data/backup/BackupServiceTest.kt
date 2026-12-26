package com.fernandoyz.lottie.data.backup

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.contraception.ContraceptionRepository
import com.fernandoyz.lottie.domain.ContraceptionSettings
import com.fernandoyz.lottie.domain.ContraceptiveMethod
import java.time.LocalDate
import com.fernandoyz.lottie.data.dailylog.DailyLogEntity
import com.fernandoyz.lottie.data.history.MenstruationRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** SECURITY §3: what a copy carries and what an import replaces. Synthetic data only. */
class BackupServiceTest {

    /** One phone: its two tables, its settings and how many times reminders were rescheduled. */
    private class Phone {
        var records = listOf<MenstruationRecordEntity>()
        var logs = listOf<DailyLogEntity>()
        val dataStore = InMemoryDataStore()
        var rescheduled = 0
        val service = BackupService(
            readDatabase = { records to logs },
            replaceDatabase = { r, l -> records = r; logs = l },
            dataStore = dataStore,
            onImported = { rescheduled++ },
            iterations = 1_000,
            dispatcher = Dispatchers.Unconfined,
        )
    }

    private val password = "correcta-1".toCharArray()
    private val appLock = booleanPreferencesKey("app_lock_enabled")
    private val lastRun = longPreferencesKey("reminder_last_run_epoch_day_Pill")
    private val manualLength = intPreferencesKey("usual_cycle_length_days")
    private val excluded = stringSetPreferencesKey("prediction_excluded_record_ids")
    private val pillText = stringPreferencesKey("reminder_text_Pill")

    private suspend fun source() = Phone().apply {
        records = listOf(MenstruationRecordEntity(7, 20_600, 20_604), MenstruationRecordEntity(8, 20_630, null))
        logs = listOf(DailyLogEntity(20_601, "Heavy", false, "Calm", "", "", "", "", null, "nota"))
        dataStore.edit {
            it[manualLength] = 30
            it[excluded] = setOf("7")
            it[pillText] = "Tómala"
            it[appLock] = true
            it[lastRun] = 20_650
            it[booleanPreferencesKey("hide_sexual_content")] = true
        }
    }

    @Test
    fun `an import brings the menstruations, logs and settings of the copy`() = runTest {
        val from = source()
        val to = Phone().apply {
            records = listOf(MenstruationRecordEntity(1, 10, 12))
            dataStore.edit { it[intPreferencesKey("usual_cycle_length_days")] = 25 }
        }

        to.service.import(from.service.export(password), password)

        assertEquals(from.records, to.records)
        assertEquals(from.logs, to.logs)
        val settings = to.dataStore.data.first()
        assertEquals(30, settings[manualLength])
        assertEquals(setOf("7"), settings[excluded])
        assertEquals("Tómala", settings[pillText])
        assertEquals(1, to.rescheduled)
    }

    // contraception S5: the method lives in the settings DataStore, and the daily-log flag in the logs.
    @Test
    fun `an import brings the contraceptive method and the logged flag`() = runTest {
        val method = ContraceptionSettings(ContraceptiveMethod.Patch, startDate = LocalDate.of(2026, 5, 4))
        val from = source().apply {
            ContraceptionRepository(dataStore).save(method)
            logs = listOf(DailyLogEntity(20_601, null, false, "", "", "", "", "", null, "", contraception = true))
        }
        val to = Phone()

        to.service.import(from.service.export(password), password)

        assertEquals(method, ContraceptionRepository(to.dataStore).settings.first())
        assertTrue(to.logs.single().contraception)
    }

    @Test
    fun `device-only settings neither travel nor get replaced`() = runTest {
        val updateCheck = booleanPreferencesKey("update_check_enabled")
        val from = source().apply { dataStore.edit { it[updateCheck] = true } }
        val to = Phone().apply { dataStore.edit { it[lastRun] = 20_700; it[updateCheck] = false } }

        to.service.import(from.service.export(password), password)

        val settings = to.dataStore.data.first()
        assertNull(settings[appLock])
        assertNull(settings[booleanPreferencesKey("hide_sexual_content")])
        assertEquals(20_700L, settings[lastRun])
        assertEquals(false, settings[updateCheck])
    }

    @Test
    fun `a wrong password changes nothing`() = runTest {
        val from = source()
        val to = Phone().apply {
            records = listOf(MenstruationRecordEntity(1, 10, 12))
            dataStore.edit { it[manualLength] = 25 }
        }
        val before = to.dataStore.data.first()

        assertThrows(BackupFormatException::class.java) {
            kotlinx.coroutines.runBlocking { to.service.import(from.service.export(password), "incorrecta".toCharArray()) }
        }

        assertEquals(listOf(MenstruationRecordEntity(1, 10, 12)), to.records)
        assertEquals(before, to.dataStore.data.first())
        assertEquals(0, to.rescheduled)
    }

    @Test
    fun `the exported file does not reveal the data`() = runTest {
        val bytes = source().service.export(password)
        val text = String(bytes, Charsets.ISO_8859_1)

        assertFalse(text.contains("nota"))
        assertFalse(text.contains("usual_cycle_length_days"))
        assertTrue(bytes.size > 39)
    }

    @Test
    fun `a reminder rescheduling failure does not undo a finished import`() = runTest {
        val from = source()
        val to = Phone()
        val failing = BackupService(
            readDatabase = { to.records to to.logs },
            replaceDatabase = { r, l -> to.records = r; to.logs = l },
            dataStore = to.dataStore,
            onImported = { error("WorkManager") },
            iterations = 1_000,
            dispatcher = Dispatchers.Unconfined,
        )

        failing.import(from.service.export(password), password)

        assertEquals(from.records, to.records)
    }
}
