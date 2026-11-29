package com.fernandoyz.lottie.presentation.settings

import com.fernandoyz.lottie.MainDispatcherRule
import com.fernandoyz.lottie.data.InMemoryDataStore
import com.fernandoyz.lottie.data.backup.BackupCodec
import com.fernandoyz.lottie.data.backup.BackupPasswordError
import com.fernandoyz.lottie.data.backup.BackupService
import com.fernandoyz.lottie.data.dailylog.DailyLogEntity
import com.fernandoyz.lottie.data.history.FakeMenstruationRecordDao
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.history.MenstruationRecordEntity
import com.fernandoyz.lottie.data.privacy.DataEraser
import com.fernandoyz.lottie.data.privacy.PrivacyRepository
import com.fernandoyz.lottie.data.reminders.ReminderRepository
import com.fernandoyz.lottie.data.repository.SetupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** SECURITY §3 from Settings. Synthetic data only. */
class SettingsBackupTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var records = listOf(MenstruationRecordEntity(3, 20_600, 20_604))
    private var logs = listOf<DailyLogEntity>()
    private val backup = BackupService(
        readDatabase = { records to logs },
        replaceDatabase = { r, l -> records = r; logs = l },
        dataStore = InMemoryDataStore(),
        onImported = {},
        iterations = 1_000,
        dispatcher = Dispatchers.Unconfined,
    )
    private val setup = SetupRepository(InMemoryDataStore())

    private fun viewModel() = SettingsViewModel(
        setup, HistoryRepository(FakeMenstruationRecordDao(), setup), ReminderRepository(InMemoryDataStore()),
        PrivacyRepository(InMemoryDataStore()), DataEraser({}, InMemoryDataStore(), {}), {}, backup,
    )

    private val password = "correcta-1"

    @Test
    fun `export checks the password before asking where to save`() = runTest {
        val vm = viewModel()
        vm.onExportRequested()

        assertFalse(vm.onExportPasswordsEntered("corta", "corta"))
        assertEquals(BackupPasswordError.TooShort, vm.uiState.value.exportPasswordError)
        assertFalse(vm.onExportPasswordsEntered(password, "otra-cosa"))
        assertEquals(BackupPasswordError.Mismatch, vm.uiState.value.exportPasswordError)
        assertTrue(vm.onExportPasswordsEntered(password, password))
        assertFalse(vm.uiState.value.exportDialogOpen)
    }

    @Test
    fun `the chosen file receives a copy that opens with that password`() = runTest {
        val vm = viewModel()
        vm.onExportRequested()
        vm.onExportPasswordsEntered(password, password)
        var written = ByteArray(0)

        vm.onExportFileChosen { written = it }

        assertEquals(records, BackupCodec.decode(written, password.toCharArray()).records)
        assertEquals(BackupMessage.Exported, vm.uiState.value.backupMessage)
    }

    @Test
    fun `a wrong password keeps the import dialog open and changes nothing`() = runTest {
        val file = backup.export(password.toCharArray())
        records = listOf(MenstruationRecordEntity(9, 1, 2))
        val vm = viewModel()

        vm.onImportFileChosen { file }
        assertTrue(vm.uiState.value.importDialogOpen)
        vm.onImportConfirmed("incorrecta")

        assertTrue(vm.uiState.value.importWrongPassword)
        assertTrue(vm.uiState.value.importDialogOpen)
        assertEquals(listOf(MenstruationRecordEntity(9, 1, 2)), records)
    }

    @Test
    fun `the right password replaces the data`() = runTest {
        val file = backup.export(password.toCharArray())
        records = listOf(MenstruationRecordEntity(9, 1, 2))
        val vm = viewModel()

        vm.onImportFileChosen { file }
        vm.onImportConfirmed(password)

        assertEquals(listOf(MenstruationRecordEntity(3, 20_600, 20_604)), records)
        assertFalse(vm.uiState.value.importDialogOpen)
        assertEquals(BackupMessage.Imported, vm.uiState.value.backupMessage)
    }

    @Test
    fun `a file that cannot be written says so`() = runTest {
        val vm = viewModel()
        vm.onExportRequested()
        vm.onExportPasswordsEntered(password, password)

        vm.onExportFileChosen { throw IOException("disk") }

        assertEquals(BackupMessage.FileError, vm.uiState.value.backupMessage)
    }

    @Test
    fun `closing the picker without a file forgets the password`() = runTest {
        val vm = viewModel()
        vm.onExportRequested()
        vm.onExportPasswordsEntered(password, password)
        vm.onExportFileCancelled()
        var written: ByteArray? = null

        vm.onExportFileChosen { written = it }

        assertNull(written)
    }

    @Test
    fun `a phone without a file picker says the file could not be used`() = runTest {
        val vm = viewModel()
        vm.onExportRequested()
        vm.onExportPasswordsEntered(password, password)

        vm.onFilePickerFailed()

        assertEquals(BackupMessage.FileError, vm.uiState.value.backupMessage)
        var written: ByteArray? = null
        vm.onExportFileChosen { written = it }
        assertNull(written)
    }
}
