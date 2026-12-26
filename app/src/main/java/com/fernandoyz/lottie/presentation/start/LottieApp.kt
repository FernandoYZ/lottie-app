package com.fernandoyz.lottie.presentation.start

import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.core.navigation.LottieDestinations
import com.fernandoyz.lottie.core.navigation.LottieNavHost
import com.fernandoyz.lottie.data.backup.BackupService
import com.fernandoyz.lottie.data.updates.UpdateRepository
import com.fernandoyz.lottie.presentation.common.LocalHideSexualContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.catch
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.dailylog.LogLayoutRepository
import com.fernandoyz.lottie.data.reminders.ReminderRepository
import com.fernandoyz.lottie.domain.ReminderSettings
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.privacy.DataEraser
import com.fernandoyz.lottie.data.privacy.PrivacyRepository
import com.fernandoyz.lottie.security.DeviceAuthenticator
import com.fernandoyz.lottie.data.repository.SetupRepository
import java.time.Clock

/** App root: waits for the persisted setup before choosing the start destination. */
@Composable
fun LottieApp(
    setupRepository: SetupRepository,
    historyRepository: HistoryRepository,
    dailyLogRepository: DailyLogRepository,
    logLayoutRepository: LogLayoutRepository,
    reminderRepository: ReminderRepository,
    onRemindersChanged: (ReminderSettings) -> Unit,
    clock: Clock,
    openDailyLogToday: Boolean = false,
    privacyRepository: PrivacyRepository,
    dataEraser: DataEraser,
    authenticator: DeviceAuthenticator? = null,
    backup: BackupService? = null,
    updates: UpdateRepository? = null,
) {
    val startViewModel: StartViewModel = viewModel(factory = StartViewModel.factory(setupRepository))
    val startState by startViewModel.startState.collectAsStateWithLifecycle()
    val session by startViewModel.session.collectAsStateWithLifecycle()

    // "Ocultar contenido sexual" (SECURITY §5); hidden until read, and if it cannot be read.
    val hideSexualContent by remember(privacyRepository) { privacyRepository.hideSexualContent.catch { emit(true) } }
        .collectAsStateWithLifecycle(initialValue = true)

    CompositionLocalProvider(LocalHideSexualContent provides hideSexualContent) {
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        // floating-nav: the tabs reach the bottom edge, behind the gesture bar; LottieNavHost keeps that
        // inset for every other screen and for the floating bar.
        val direction = LocalLayoutDirection.current
        val navModifier = Modifier.padding(
            start = innerPadding.calculateStartPadding(direction),
            top = innerPadding.calculateTopPadding(),
            end = innerPadding.calculateEndPadding(direction),
        )
        val bottomInset = innerPadding.calculateBottomPadding()
        // A new session after erasing the data drops the old navigation, back stack included.
        key(session) {
        when (startState) {
            StartState.Loading -> LoadingContent(contentModifier)
            StartState.Error -> ErrorContent(onRetry = startViewModel::retry, modifier = contentModifier)
            StartState.NeedsOnboarding -> LottieNavHost(
                startDestination = LottieDestinations.WELCOME,
                setupRepository = setupRepository,
                historyRepository = historyRepository,
                dailyLogRepository = dailyLogRepository,
                logLayoutRepository = logLayoutRepository,
                reminderRepository = reminderRepository,
                onRemindersChanged = onRemindersChanged,
                privacyRepository = privacyRepository,
                dataEraser = dataEraser,
                // After erasing everything the app starts again from the welcome screen (SECURITY §2).
                onDataErased = startViewModel::onDataErased,
                authenticator = authenticator,
                clock = clock,
                backup = backup,
                updates = updates,
                modifier = navModifier,
                bottomInset = bottomInset,
            )
            StartState.SetupCompleted -> LottieNavHost(
                startDestination = LottieDestinations.HOME,
                setupRepository = setupRepository,
                historyRepository = historyRepository,
                dailyLogRepository = dailyLogRepository,
                logLayoutRepository = logLayoutRepository,
                reminderRepository = reminderRepository,
                onRemindersChanged = onRemindersChanged,
                privacyRepository = privacyRepository,
                dataEraser = dataEraser,
                // After erasing everything the app starts again from the welcome screen (SECURITY §2).
                onDataErased = startViewModel::onDataErased,
                authenticator = authenticator,
                clock = clock,
                backup = backup,
                updates = updates,
                openDailyLogToday = openDailyLogToday,
                modifier = navModifier,
                bottomInset = bottomInset,
            )
        }
        }
    }
    }
}

@Composable
private fun LoadingContent(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.start_loading)
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = description })
    }
}

@Composable
private fun ErrorContent(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.start_load_error))
        Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
    }
}
