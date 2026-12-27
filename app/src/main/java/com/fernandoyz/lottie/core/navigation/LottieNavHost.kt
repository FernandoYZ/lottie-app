package com.fernandoyz.lottie.core.navigation

import androidx.compose.ui.unit.Dp
import com.fernandoyz.lottie.presentation.common.LocalNavBarSpace
import com.fernandoyz.lottie.presentation.common.NavBarSpace
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavBackStackEntry
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fernandoyz.lottie.LottieApplication
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.core.time.LocalToday
import com.fernandoyz.lottie.core.time.Today
import com.fernandoyz.lottie.presentation.common.NavBarLabel
import androidx.compose.runtime.remember
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.fernandoyz.lottie.data.backup.BackupService
import com.fernandoyz.lottie.data.updates.UpdateRepository
import com.fernandoyz.lottie.data.contraception.ContraceptionRepository
import com.fernandoyz.lottie.data.dailylog.DailyLogRepository
import com.fernandoyz.lottie.data.dailylog.LogLayoutRepository
import com.fernandoyz.lottie.domain.ContraceptionSettings
import kotlinx.coroutines.flow.flowOf
import com.fernandoyz.lottie.data.reminders.ReminderRepository
import com.fernandoyz.lottie.domain.ReminderSettings
import com.fernandoyz.lottie.data.history.HistoryRepository
import com.fernandoyz.lottie.data.privacy.DataEraser
import com.fernandoyz.lottie.data.privacy.PrivacyRepository
import com.fernandoyz.lottie.security.DeviceAuthenticator
import com.fernandoyz.lottie.presentation.dailylog.DailyLogRoute
import com.fernandoyz.lottie.presentation.dailylog.DailyLogViewModel
import java.time.LocalDate
import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.presentation.calendar.CalendarRoute
import com.fernandoyz.lottie.presentation.calendar.CalendarViewModel
import com.fernandoyz.lottie.presentation.history.CycleSummaryRoute
import com.fernandoyz.lottie.presentation.history.HistoryRoute
import com.fernandoyz.lottie.presentation.history.HistoryViewModel
import com.fernandoyz.lottie.presentation.home.HomeRoute
import com.fernandoyz.lottie.presentation.onboarding.setup.SetupRoute
import com.fernandoyz.lottie.presentation.onboarding.setup.SetupViewModel
import com.fernandoyz.lottie.presentation.onboarding.welcome.WelcomeScreen
import com.fernandoyz.lottie.presentation.settings.ContraceptionRoute
import com.fernandoyz.lottie.presentation.settings.ContraceptionViewModel
import com.fernandoyz.lottie.presentation.settings.SettingsRoute
import com.fernandoyz.lottie.presentation.settings.SettingsViewModel
import java.time.Clock
import kotlinx.coroutines.flow.Flow

/** Route constants (NAVIGATION.md). */
object LottieDestinations {
    const val WELCOME = "welcome"
    const val INITIAL_SETUP = "initial_setup"
    const val HOME = "home"
    const val CALENDAR = "calendar"
    const val CALENDAR_EDIT = "edit"
    /** Calendar tab; with edit=true it opens in edit mode (HOME §7.1). */
    const val CALENDAR_ROUTE = "calendar?$CALENDAR_EDIT={$CALENDAR_EDIT}"
    const val CALENDAR_EDITING = "calendar?$CALENDAR_EDIT=true"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    /** home-actions S3: the contraceptive method, its data and its reminder, opened from Settings. */
    const val CONTRACEPTION = "contraception"
    const val DAILY_LOG_EPOCH_DAY = "epochDay"
    const val DAILY_LOG = "daily_log/{$DAILY_LOG_EPOCH_DAY}"

    fun dailyLog(date: LocalDate) = "daily_log/${date.toEpochDay()}"

    const val CYCLE_START_EPOCH_DAY = "cycleStart"
    const val CYCLE_SUMMARY = "cycle_summary/{$CYCLE_START_EPOCH_DAY}"

    fun cycleSummary(start: LocalDate) = "cycle_summary/${start.toEpochDay()}"
}

/**
 * Top-level tabs of the bottom bar (bottom-bar S1). Welcome and setup stay outside it.
 * Solar icons (design S1): Linear when the tab is not selected, Bold when it is.
 */
private enum class Tab(
    val route: String,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
) {
    Home(LottieDestinations.HOME, R.string.home_title, R.drawable.ic_solar_home_smile_linear, R.drawable.ic_solar_home_smile_bold),
    Calendar(LottieDestinations.CALENDAR, R.string.calendar_title, R.drawable.ic_solar_calendar_linear, R.drawable.ic_solar_calendar_bold),

    History(LottieDestinations.HISTORY, R.string.history_section, R.drawable.ic_solar_history_linear, R.drawable.ic_solar_history_bold),
    Settings(LottieDestinations.SETTINGS, R.string.settings_title, R.drawable.ic_solar_settings_linear, R.drawable.ic_solar_settings_bold),
}

private fun NavBackStackEntry.isTab() = Tab.entries.any { it.route == destination.route?.substringBefore('?') }

/** Both ends are bottom bar tabs. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch() = initialState.isTab() && targetState.isTab()

private const val TAB_FADE_MS = 150
private const val SLIDE_MS = 250

@Composable
fun LottieNavHost(
    startDestination: String,
    setupRepository: SetupRepository,
    historyRepository: HistoryRepository,
    dailyLogRepository: DailyLogRepository,
    logLayoutRepository: LogLayoutRepository,
    reminderRepository: ReminderRepository,
    onRemindersChanged: (ReminderSettings) -> Unit,
    privacyRepository: PrivacyRepository,
    dataEraser: DataEraser,
    onDataErased: () -> Unit,
    authenticator: DeviceAuthenticator?,
    clock: Clock,
    modifier: Modifier = Modifier,
    // floating-nav: the system bottom inset, kept by every screen but the tabs, which scroll behind it.
    bottomInset: Dp = 0.dp,
    openDailyLogToday: Boolean = false,
    backup: BackupService? = null,
    updates: UpdateRepository? = null,
    // contraception S1: the app's own repository unless a caller passes one.
    contraceptionRepository: ContraceptionRepository? =
        (LocalContext.current.applicationContext as? LottieApplication)?.contraceptionRepository,
    /** contraception S4; null reads the app's stored method, or no method outside the app. */
    contraceptionSettings: Flow<ContraceptionSettings>? = null,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val contraception = remember(contraceptionSettings) {
        contraceptionSettings
            ?: (context.applicationContext as? LottieApplication)?.contraceptionRepository?.settings
            ?: flowOf(ContraceptionSettings())
    }
    // The app's Today follows date changes (v01-readiness S4); a graph shown outside the app makes its own.
    val ownToday = remember(clock) { Today(clock) }
    val today = (LocalToday.current ?: ownToday).date
    // The daily log reminder opens today's log over Home (REMINDERS §1), once: the app lock
    // (SECURITY §1) removes and restores this composable, and that must not open it again.
    var openedDailyLog by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (openDailyLogToday && !openedDailyLog) {
            openedDailyLog = true
            navController.navigate(LottieDestinations.dailyLog(LocalDate.now(clock)))
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    // Without query arguments, so "calendar?edit=..." still selects the Calendar tab.
    val currentRoute = backStackEntry?.destination?.route?.substringBefore('?')

    // The outer Scaffold in LottieApp already applies the system insets.
    // floating-nav: the bar is drawn over the screens, which scroll behind it and add LocalNavBarSpace at their end.
    val onTab = Tab.entries.any { it.route == currentRoute }
    Box(modifier = modifier.fillMaxSize()) {
      CompositionLocalProvider(LocalNavBarSpace provides NavBarSpace + bottomInset) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.fillMaxSize().padding(bottom = if (onTab) 0.dp else bottomInset),
            // tab-transitions: tabs are siblings, so a quick fade; a screen opened on top slides in from the
            // side and back out, so it reads as one level deeper. The default was a slow 700 ms fade.
            enterTransition = {
                if (isTabSwitch()) fadeIn(tween(TAB_FADE_MS)) else slideInHorizontally(tween(SLIDE_MS)) { it }
            },
            exitTransition = {
                if (isTabSwitch()) fadeOut(tween(TAB_FADE_MS)) else slideOutHorizontally(tween(SLIDE_MS)) { -it / 4 } + fadeOut(tween(SLIDE_MS))
            },
            popEnterTransition = {
                if (isTabSwitch()) fadeIn(tween(TAB_FADE_MS)) else slideInHorizontally(tween(SLIDE_MS)) { -it / 4 } + fadeIn(tween(SLIDE_MS))
            },
            popExitTransition = {
                // predictive-back: while the back gesture is dragged the top screen shrinks a little and slides
                // away (Material predictive back); Navigation seeks this transition with the finger.
                if (isTabSwitch()) {
                    fadeOut(tween(TAB_FADE_MS))
                } else {
                    scaleOut(tween(SLIDE_MS), targetScale = 0.9f) + slideOutHorizontally(tween(SLIDE_MS)) { it / 2 } + fadeOut(tween(SLIDE_MS))
                }
            },
        ) {
            composable(LottieDestinations.WELCOME) {
                WelcomeScreen(onStart = { navController.navigate(LottieDestinations.INITIAL_SETUP) })
            }
            composable(LottieDestinations.INITIAL_SETUP) {
                SetupRoute(
                    viewModel = viewModel(factory = SetupViewModel.factory(historyRepository, clock)),
                    onSetupSaved = {
                        // Clear the onboarding from the back stack so Back does not return to it.
                        navController.navigate(LottieDestinations.HOME) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                    },
                )
            }
            composable(LottieDestinations.HOME) {
                HomeRoute(
                    viewModel = viewModel(
                        factory = HistoryViewModel.factory(
                            historyRepository, setupRepository, dailyLogRepository, today, contraception,
                            hideSexualContent = privacyRepository.hideSexualContent,
                        ),
                    ),
                    onOpenDailyLog = { date -> navController.navigate(LottieDestinations.dailyLog(date)) },
                    onEditMenstruations = {
                        navController.navigate(LottieDestinations.CALENDAR_EDITING) {
                            popUpTo(LottieDestinations.HOME) { saveState = true }
                            launchSingleTop = true
                            // No restoreState: a restored calendar would keep its old, non-editing arguments.
                        }
                    },
                )
            }
            composable(
                route = LottieDestinations.DAILY_LOG,
                arguments = listOf(navArgument(LottieDestinations.DAILY_LOG_EPOCH_DAY) { type = NavType.LongType }),
            ) { entry ->
                val date = LocalDate.ofEpochDay(entry.arguments?.getLong(LottieDestinations.DAILY_LOG_EPOCH_DAY) ?: 0L)
                DailyLogRoute(
                    viewModel = viewModel(
                        factory = DailyLogViewModel.factory(
                            dailyLogRepository, historyRepository, setupRepository, logLayoutRepository, today, date, privacyRepository,
                            contraceptionSettings = contraceptionRepository?.settings ?: flowOf(ContraceptionSettings()),
                        ),
                    ),
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = LottieDestinations.CALENDAR_ROUTE,
                arguments = listOf(navArgument(LottieDestinations.CALENDAR_EDIT) { type = NavType.BoolType; defaultValue = false }),
            ) { entry ->
                CalendarRoute(
                    startEditing = entry.arguments?.getBoolean(LottieDestinations.CALENDAR_EDIT) == true,
                    viewModel = viewModel(factory = CalendarViewModel.factory(historyRepository, setupRepository, dailyLogRepository, today, contraception)),
                    onOpenDailyLog = { date -> navController.navigate(LottieDestinations.dailyLog(date)) },
                )
            }
            composable(LottieDestinations.HISTORY) {
                HistoryRoute(
                    viewModel = viewModel(factory = HistoryViewModel.factory(historyRepository, setupRepository, dailyLogRepository, today, contraception)),
                    onOpenCycle = { start -> navController.navigate(LottieDestinations.cycleSummary(start)) },
                    // history-empty-action: same editing calendar Home opens.
                    onEditMenstruations = {
                        navController.navigate(LottieDestinations.CALENDAR_EDITING) {
                            popUpTo(LottieDestinations.HOME) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            // CYCLE_SUMMARY §2.
            composable(
                route = LottieDestinations.CYCLE_SUMMARY,
                arguments = listOf(navArgument(LottieDestinations.CYCLE_START_EPOCH_DAY) { type = NavType.LongType }),
            ) { entry ->
                CycleSummaryRoute(
                    viewModel = viewModel(factory = HistoryViewModel.factory(historyRepository, setupRepository, dailyLogRepository, today, contraception)),
                    initialStart = LocalDate.ofEpochDay(entry.arguments?.getLong(LottieDestinations.CYCLE_START_EPOCH_DAY) ?: 0L),
                    onBack = { navController.popBackStack() },
                    onOpenDailyLog = { date -> navController.navigate(LottieDestinations.dailyLog(date)) },
                )
            }
            composable(LottieDestinations.SETTINGS) {
                SettingsRoute(
                    authenticator = authenticator,
                    onDataErased = onDataErased,
                    onOpenContraception = { navController.navigate(LottieDestinations.CONTRACEPTION) },
                    viewModel = viewModel(
                        factory = SettingsViewModel.factory(
                            setupRepository,
                            historyRepository,
                            reminderRepository,
                            privacyRepository,
                            dataEraser,
                            onRemindersChanged,
                            backup,
                            contraceptionRepository,
                            updates,
                        ),
                    ),
                )
            }
            composable(LottieDestinations.CONTRACEPTION) {
                val repository = contraceptionRepository
                if (repository == null) {
                    // Only a graph shown outside the app has no repository; there is nothing to edit.
                    LaunchedEffect(Unit) { navController.popBackStack() }
                } else {
                    ContraceptionRoute(
                        viewModel = viewModel(factory = ContraceptionViewModel.factory(repository, reminderRepository, onRemindersChanged)),
                        onClose = { navController.popBackStack() },
                    )
                }
            }
        }
      }
        if (onTab) BottomBar(navController, currentRoute, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset))
    }
}

/**
 * floating-nav: the tabs on a white pill that floats over the page with a soft shadow, inset from the
 * edges; the chosen tab turns rose and bold. Each tab is a selectable with the Tab role.
 */
@Composable
private fun BottomBar(navController: NavController, currentRoute: String?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp)) {
        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = colors.surfaceContainerLowest,
            shadowElevation = 10.dp,
            border = BorderStroke(0.5.dp, colors.onSurface.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                Tab.entries.forEach { tab ->
                    val selected = tab.route == currentRoute
                    val tint by animateColorAsState(if (selected) colors.primary else colors.onSurfaceVariant, label = "tab colour")
                    val interactions = remember { MutableInteractionSource() }
                    val pressed by interactions.collectIsPressedAsState()
                    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, label = "tab press")
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 64.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .selectable(
                                selected = selected,
                                interactionSource = interactions,
                                // No grey ripple: the colour and the press are the feedback.
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        // Home is always the root after the onboarding: keep one copy of each tab.
                                        popUpTo(LottieDestinations.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                            // e2e: "nav_tab_home", "nav_tab_calendar", "nav_tab_history", "nav_tab_settings".
                            .testTag("nav_tab_" + tab.name.lowercase())
                            .graphicsLayer { scaleX = scale; scaleY = scale },
                    ) {
                        Icon(painterResource(if (selected) tab.selectedIcon else tab.icon), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                        ProvideTextStyle(MaterialTheme.typography.labelSmall.copy(color = tint, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold)) {
                            NavBarLabel(stringResource(tab.label))
                        }
                    }
                }
            }
        }
    }
}
