package com.fernandoyz.lottie.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.LogLayout
import com.fernandoyz.lottie.presentation.dailylog.DailyLogScreen
import com.fernandoyz.lottie.presentation.dailylog.DailyLogUiState
import com.fernandoyz.lottie.presentation.dailylog.LogCategoriesEditor
import com.fernandoyz.lottie.presentation.settings.SettingsScreen
import com.fernandoyz.lottie.presentation.settings.SettingsUiState
import com.fernandoyz.lottie.domain.LogCategory
import com.fernandoyz.lottie.ui.theme.LottieTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** SECURITY §5. */
@RunWith(AndroidJUnit4::class)
class HideSexualContentScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    // short-daily-log S3: the search field opens from the 🔍 icon.
    private fun openSearch() = composeRule.onNodeWithContentDescription(context.getString(R.string.log_search_open)).performClick()
    private fun text(@StringRes id: Int) = context.getString(id)
    private val today = LocalDate.of(2026, 6, 15)

    @Test
    fun settingsTogglesTheSwitch() {
        var hide: Boolean? = null
        composeRule.setContent {
            LottieTheme {
                SettingsScreen(uiState = SettingsUiState(isLoading = false), onCycleLengthChanged = {}, onSave = {}, onHideSexualContentChanged = { hide = it })
            }
        }

        composeRule.onNodeWithText(text(R.string.privacy_hide_sexual), substring = true).performScrollTo().performClick()

        assertEquals(true, hide)
    }

    @Test
    fun theLogHidesTheCardAndItsSearchResults() {
        composeRule.setContent {
            LottieTheme {
                DailyLogScreen(
                    uiState = DailyLogUiState(today, today, isLoading = false, layout = LogLayout.ALL, hideSexualContent = true),
                    onBack = {}, onPreviousDay = {}, onNextDay = {}, onRetry = {}, onEdit = {},
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.daily_log_sex)).assertDoesNotExist()
        openSearch()
        composeRule.onNodeWithText(text(R.string.log_search_hint)).performTextInput("orgasmo")
        composeRule.onNodeWithText(text(R.string.sex_orgasm)).assertDoesNotExist()
    }

    @Test
    fun theEditorKeepsTheCardInPlaceWithANote() {
        composeRule.setContent {
            LottieTheme {
                LogCategoriesEditor(
                    draft = LogLayout.ALL, confirmReset = false, saveFailed = false,
                    onChange = {}, onDone = {}, onCancel = {}, onResetRequested = {}, onResetConfirmed = {}, onResetDismissed = {},
                    hiddenByPrivacy = setOf(LogCategory.Sex),
                )
            }
        }

        composeRule.onNodeWithText(text(R.string.daily_log_sex)).performScrollTo().assertExists()
        composeRule.onNodeWithText(text(R.string.log_categories_hidden_by_privacy)).assertExists()
    }
}
