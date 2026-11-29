package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.data.backup.BackupPasswordError
import com.fernandoyz.lottie.presentation.settings.BackupMessage
import com.fernandoyz.lottie.presentation.settings.SettingsScreen
import com.fernandoyz.lottie.presentation.settings.SettingsUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** SECURITY §3. */
@RunWith(AndroidJUnit4::class)
class BackupScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int) = context.getString(id)

    private fun setScreen(
        state: SettingsUiState,
        onExportRequested: () -> Unit = {},
        onExportPasswordsEntered: (String, String) -> Unit = { _, _ -> },
        onImportConfirmed: (String) -> Unit = {},
    ) {
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(
                    uiState = state, onCycleLengthChanged = {}, onSave = {},
                    onExportRequested = onExportRequested,
                    onExportPasswordsEntered = onExportPasswordsEntered,
                    onImportConfirmed = onImportConfirmed,
                )
            }
        }
    }

    @Test
    fun privacyOffersExportAndImport() {
        var requested = false
        setScreen(SettingsUiState(isLoading = false), onExportRequested = { requested = true })

        composeRule.onNodeWithText(text(R.string.backup_import)).performScrollTo().assertExists()
        composeRule.onNodeWithText(text(R.string.backup_export)).performScrollTo().performClick()

        assertEquals(true, requested)
    }

    @Test
    fun exportAsksThePasswordTwiceAndWarnsItCannotBeRecovered() {
        var entered: Pair<String, String>? = null
        setScreen(
            SettingsUiState(isLoading = false, exportDialogOpen = true, exportPasswordError = BackupPasswordError.Mismatch),
            onExportPasswordsEntered = { p, c -> entered = p to c },
        )

        composeRule.onNodeWithText(text(R.string.backup_export_warning)).assertExists()
        composeRule.onNodeWithText(text(R.string.backup_password_mismatch)).assertExists()
        composeRule.onNodeWithText(text(R.string.backup_password)).performTextInput("clave-1234")
        composeRule.onNodeWithText(text(R.string.backup_password_repeat)).performTextInput("clave-1234")
        composeRule.onNodeWithText(text(R.string.backup_continue)).performClick()

        assertEquals("clave-1234" to "clave-1234", entered)
    }

    @Test
    fun importWarnsThatCurrentDataIsReplaced() {
        var confirmed: String? = null
        setScreen(SettingsUiState(isLoading = false, importDialogOpen = true, importWrongPassword = true), onImportConfirmed = { confirmed = it })

        composeRule.onNodeWithText(text(R.string.backup_import_warning)).assertExists()
        composeRule.onNodeWithText(text(R.string.backup_wrong_password)).assertExists()
        composeRule.onNodeWithText(text(R.string.backup_password)).performTextInput("clave-1234")
        composeRule.onNodeWithText(text(R.string.backup_import_confirm)).performClick()

        assertEquals("clave-1234", confirmed)
    }

    @Test
    fun theResultIsShown() {
        setScreen(SettingsUiState(isLoading = false, backupMessage = BackupMessage.Imported))

        composeRule.onNodeWithText(text(R.string.backup_imported)).performScrollTo().assertExists()
    }
}
