package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.presentation.about.AboutScreen
import com.fernandoyz.lottie.presentation.about.openSourceLibraries
import com.fernandoyz.lottie.presentation.settings.SettingsScreen
import com.fernandoyz.lottie.presentation.settings.SettingsUiState
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** v01-readiness S7 and S9: the "data stays on this phone" hint and "Acerca de". Synthetic data only. */
@RunWith(AndroidJUnit4::class)
class AboutScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)

    private fun setAbout() {
        composeRule.setContent { LottieTheme { AboutScreen(versionName = "9.8.7", onClose = {}) } }
    }

    private fun setSettings() {
        composeRule.setContent {
            LottieTheme { SettingsScreen(uiState = SettingsUiState(isLoading = false), onCycleLengthChanged = {}, onSave = {}) }
        }
    }

    // S7
    @Test
    fun settingsSaysTheDataStaysOnThePhoneRightBeforeExport() {
        setSettings()

        val hint = composeRule.onNodeWithText(text(R.string.privacy_local_only)).performScrollTo().assertIsDisplayed()
            .getUnclippedBoundsInRoot().top
        val export = composeRule.onNodeWithText(text(R.string.backup_export)).getUnclippedBoundsInRoot().top
        val hideSexual = composeRule.onNodeWithText(text(R.string.privacy_hide_sexual)).getUnclippedBoundsInRoot().top
        assertTrue("hint at $hint, export at $export, hide sexual at $hideSexual", hint in hideSexual..export)
    }

    // S9
    @Test
    /** settings-redesign: "Borrar todos los datos" closes the screen as red text, right after "Acerca de". */
    fun aboutIsTheLastRowBeforeEraseAndOpensTheAboutScreen() {
        setSettings()

        val about = composeRule.onNodeWithText(text(R.string.about_title)).performScrollTo().getUnclippedBoundsInRoot().top
        val erase = composeRule.onNodeWithText(text(R.string.privacy_erase)).getUnclippedBoundsInRoot().top
        assertTrue("about at $about, erase at $erase", about < erase)

        composeRule.onNodeWithText(text(R.string.about_title)).performClick()
        composeRule.onNodeWithText(text(R.string.about_privacy_body)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(text(R.string.action_close)).performClick()
        composeRule.onNodeWithText(text(R.string.about_privacy_body)).assertDoesNotExist()
    }

    @Test
    fun aboutShowsTheVersion() {
        setAbout()

        composeRule.onNode(hasText(text(R.string.about_title)) and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.about_version, "9.8.7")).assertIsDisplayed()
    }

    @Test
    fun aboutShowsThePrivacyNoteAndWhyEachPermission() {
        setAbout()

        composeRule.onNodeWithText(text(R.string.about_privacy_body)).performScrollTo().assertIsDisplayed()
        listOf(
            R.string.about_permission_notifications,
            R.string.about_permission_alarms,
            R.string.about_permission_boot,
            R.string.about_permission_lock,
        ).forEach { composeRule.onNodeWithText(text(it)).performScrollTo().assertIsDisplayed() }
    }

    @Test
    fun aboutListsTheOpenSourceLibrariesWithTheirLicence() {
        setAbout()

        composeRule.onNode(hasText(text(R.string.about_libraries_title)) and isHeading()).performScrollTo().assertIsDisplayed()
        assertTrue(openSourceLibraries.isNotEmpty())
        openSourceLibraries.forEach { library ->
            // Name and licence are one merged row, read together by TalkBack.
            composeRule.onNode(hasText(library.name) and hasText(text(library.licence))).performScrollTo().assertIsDisplayed()
        }
    }
}
