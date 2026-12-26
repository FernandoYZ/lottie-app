package com.fernandoyz.lottie

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.core.app.NotificationManagerCompat
import androidx.room.Room
import com.fernandoyz.lottie.core.time.DeviceClock
import com.fernandoyz.lottie.core.time.Today
import com.fernandoyz.lottie.data.contraception.ContraceptionRepository
import com.fernandoyz.lottie.data.backup.BackupService
import com.fernandoyz.lottie.data.backup.readForBackup
import com.fernandoyz.lottie.data.backup.replaceFromBackup
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.dailylog.LogLayoutRepository
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.history.LottieDatabase
import com.fernandoyz.lottie.data.privacy.DataEraser
import com.fernandoyz.lottie.data.privacy.PrivacyRepository
import com.fernandoyz.lottie.data.reminders.ReminderCheck
import com.fernandoyz.lottie.data.reminders.ReminderRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.data.updates.GitHubReleaseSource
import com.fernandoyz.lottie.data.updates.UpdateRepository
import com.fernandoyz.lottie.domain.AppVersion
import com.fernandoyz.lottie.domain.ReminderSettings
import com.fernandoyz.lottie.presentation.about.appVersionName
import com.fernandoyz.lottie.reminders.ReminderScheduler
import com.fernandoyz.lottie.security.AppLock
import com.fernandoyz.lottie.updates.UpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "lottie_settings")

/** Manual dependency composition (ARCHITECTURE.md §4). */
class LottieApplication : Application() {

    // Reads the time zone on every call, so a zone change applies without restarting (v01-readiness S5).
    val clock: Clock = DeviceClock

    /** The date the screens show; MainActivity keeps it current (v01-readiness S4). */
    val today = Today(clock)

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val setupRepository: SetupRepository by lazy { SetupRepository(settingsDataStore) }

    private val database: LottieDatabase by lazy {
        Room.databaseBuilder(this, LottieDatabase::class.java, "lottie.db").build()
    }

    val historyRepository: HistoryRepository by lazy {
        HistoryRepository(database.menstruationRecordDao(), setupRepository)
    }

    val dailyLogRepository: DailyLogRepository by lazy { DailyLogRepository(database.dailyLogDao()) }

    val logLayoutRepository: LogLayoutRepository by lazy { LogLayoutRepository(settingsDataStore) }

    val reminderRepository: ReminderRepository by lazy { ReminderRepository(settingsDataStore) }

    val privacyRepository: PrivacyRepository by lazy { PrivacyRepository(settingsDataStore) }

    /** contraception S1: the contraceptive method and its schedule. */
    val contraceptionRepository: ContraceptionRepository by lazy { ContraceptionRepository(settingsDataStore) }

    private val updateScheduler: UpdateScheduler by lazy { UpdateScheduler(this) }

    /** app-updates: the monthly check for a new version, Lottie's only connection. */
    val updateRepository: UpdateRepository by lazy {
        UpdateRepository(settingsDataStore, AppVersion.parse(appVersionName(this)), GitHubReleaseSource(), updateScheduler::schedule)
    }

    /** "Borrar todos los datos" (SECURITY §2). Room clears its tables off the main thread. */
    val dataEraser: DataEraser by lazy {
        DataEraser(
            clearDatabase = { withContext(Dispatchers.IO) { database.clearAllTables() } },
            dataStore = settingsDataStore,
            cancelReminders = {
                reminderScheduler.schedule(ReminderSettings(), ReminderScheduler.Mode.Replace)
                // A reminder already on screen would still show after the erase.
                NotificationManagerCompat.from(this).cancelAll()
                // As in a fresh install, the check is on again.
                updateScheduler.schedule(enabled = true)
            },
        )
    }

    /** "Exportar copia" and "Importar copia" (SECURITY §3). */
    val backupService: BackupService by lazy {
        BackupService(
            readDatabase = { withContext(Dispatchers.IO) { database.readForBackup() } },
            replaceDatabase = { records, logs -> withContext(Dispatchers.IO) { database.replaceFromBackup(records, logs) } },
            dataStore = settingsDataStore,
            onImported = {
                reminderScheduler.schedule(reminderRepository.settings.first(), ReminderScheduler.Mode.Replace)
            },
        )
    }

    /** Process-wide, so a new process starts locked again (SECURITY §1). */
    val appLock = AppLock()

    val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(this, clock) }

    val reminderCheck: ReminderCheck by lazy {
        ReminderCheck(reminderRepository, historyRepository, setupRepository, dailyLogRepository, contraceptionRepository, clock)
    }

    override fun onCreate() {
        super.onCreate()
        // Restores the daily check if it was lost; a pending one is kept (REMINDERS §4).
        appScope.launch {
            try {
                reminderScheduler.schedule(reminderRepository.settings.first(), ReminderScheduler.Mode.KeepPending)
            } catch (e: Exception) {
                // Do not log: settings are personal data. The next start tries again.
            }
            try {
                updateScheduler.schedule(updateRepository.enabled.first())
            } catch (e: Exception) {
                // The next start tries again.
            }
        }
    }
}
