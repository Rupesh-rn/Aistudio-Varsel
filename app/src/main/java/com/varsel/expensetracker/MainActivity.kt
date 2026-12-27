package com.varsel.expensetracker

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.varsel.expensetracker.category.CategoryIconCatalog
import com.varsel.expensetracker.data.local.dao.CategoryDao
import com.varsel.expensetracker.data.preference.AppearanceConfig
import com.varsel.expensetracker.data.preference.AppearanceRepository
import com.varsel.expensetracker.data.preference.GeneralConfig
import com.varsel.expensetracker.data.preference.GeneralPreferencesRepository
import com.varsel.expensetracker.security.BiometricAuthManager
import com.varsel.expensetracker.security.BiometricLockOverlay
import com.varsel.expensetracker.ui.motion.AppMotion
import com.varsel.expensetracker.ui.motion.LocalBackdropBlurController
import com.varsel.expensetracker.ui.motion.animatedBackdropBlur
import com.varsel.expensetracker.ui.motion.rememberBackdropBlurController
import com.varsel.expensetracker.ui.navigation.AppDestination
import com.varsel.expensetracker.ui.navigation.AppShell
import com.varsel.expensetracker.ui.navigation.NavGraph
import com.varsel.expensetracker.ui.theme.VarselExpenseTrackerTheme
import androidx.compose.ui.unit.dp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import android.content.Intent
import android.view.WindowManager
import com.varsel.expensetracker.data.local.dao.TransactionDao
import com.varsel.expensetracker.ui.transaction.components.ManualEntryMode
import com.varsel.expensetracker.util.notification.NotificationHelper
import com.varsel.expensetracker.util.notification.NotificationReminderManager
import com.varsel.expensetracker.util.shortcut.QuickActionRouter
import com.varsel.expensetracker.util.shortcut.QuickLaunchAction
import com.varsel.expensetracker.util.widget.SpendingWidgetCalculator
import com.varsel.expensetracker.util.widget.WidgetSnapshotStore
import com.varsel.expensetracker.widget.SpendingWidgetProvider
import com.varsel.expensetracker.ui.changelog.WhatsNewBottomSheet
import com.varsel.expensetracker.ui.welcome.WelcomeScreen
import com.varsel.expensetracker.util.launch.LaunchGateDecision
import com.varsel.expensetracker.util.launch.LaunchGateEvaluator
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var categoryDao: CategoryDao

    @Inject
    lateinit var appearanceRepository: AppearanceRepository

    @Inject
    lateinit var generalPreferencesRepository: GeneralPreferencesRepository

    @Inject
    lateinit var biometricAuthManager: BiometricAuthManager

    @Inject
    lateinit var transactionDao: TransactionDao

    @Inject
    lateinit var notificationReminderManager: NotificationReminderManager

    private var currentTimeout = com.varsel.expensetracker.data.preference.BiometricTimeout.OFF
    private var pendingNavigationRoute by mutableStateOf<String?>(null)
    private var pendingQuickAction by mutableStateOf<QuickLaunchAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize Notification Channels and Schedule Daily Alarms
        NotificationHelper.createNotificationChannels(this)
        notificationReminderManager.scheduleDailyAlarm()
        notificationReminderManager.checkAndTriggerReminders()

        // Capture incoming notification routing or launcher shortcut/widget action
        intent?.getStringExtra(NotificationHelper.EXTRA_NAVIGATE_TO)?.let {
            pendingNavigationRoute = it
        }
        QuickActionRouter.parseAction(intent)?.let {
            pendingQuickAction = it
        }

        // Read fast synchronous preference on launch
        currentTimeout = generalPreferencesRepository.getBiometricTimeoutSync()
        if (currentTimeout == com.varsel.expensetracker.data.preference.BiometricTimeout.OFF) {
            biometricAuthManager.unlockManually()
        } else {
            biometricAuthManager.lockOnAppLaunch(currentTimeout)
        }

        lifecycleScope.launch {
            categoryDao.getAllCategories().collect { categories ->
                CategoryIconCatalog.updateCategories(categories)
            }
        }

        lifecycleScope.launch {
            generalPreferencesRepository.generalConfig.collect { config ->
                currentTimeout = config.biometricTimeout
                if (config.biometricTimeout == com.varsel.expensetracker.data.preference.BiometricTimeout.OFF) {
                    biometricAuthManager.unlockManually()
                }
                applyScreenPrivacy(config.screenPrivacyEnabled)
            }
        }

        // Keep Home Screen Quick-Add Widget synchronized with transactions and Hide Balance state
        lifecycleScope.launch {
            combine(
                transactionDao.getAllTransactions(),
                generalPreferencesRepository.generalConfig.map { it.hideBalance }.distinctUntilChanged()
            ) { transactions, hideBalance ->
                val (monthSpend, todaySpend) = SpendingWidgetCalculator.calculate(transactions)
                Triple(monthSpend, todaySpend, hideBalance)
            }.collect { (monthSpend, todaySpend, hideBalance) ->
                WidgetSnapshotStore.save(
                    context = this@MainActivity,
                    monthSpend = monthSpend,
                    todaySpend = todaySpend,
                    hideBalance = hideBalance
                )
                SpendingWidgetProvider.updateAll(this@MainActivity)
            }
        }

        enableEdgeToEdge()

        setContent {
            val appearanceConfig by appearanceRepository.appearanceConfig.collectAsState(
                initial = AppearanceConfig()
            )
            val loadedGeneralConfig by generalPreferencesRepository.generalConfig.collectAsState(
                initial = null
            )
            val generalConfig = loadedGeneralConfig ?: GeneralConfig()
            val isLocked by biometricAuthManager.isLocked.collectAsState()
            var authErrorMessage by remember { mutableStateOf<String?>(null) }
            var launchDecision by remember { mutableStateOf<LaunchGateDecision?>(null) }
            val scope = rememberCoroutineScope()

            // Evaluate launch gate strictly once after the first real DataStore emission
            // so returning users never briefly flash the Welcome screen.
            LaunchedEffect(loadedGeneralConfig != null) {
                val config = loadedGeneralConfig ?: return@LaunchedEffect
                if (launchDecision != null) return@LaunchedEffect

                val hasExistingData = if (!config.hasCompletedWelcome && config.lastSeenVersionCode == 0) {
                    transactionDao.hasAnyTransactions()
                } else {
                    false
                }

                val decision = LaunchGateEvaluator.evaluate(
                    hasCompletedWelcome = config.hasCompletedWelcome,
                    lastSeenVersionCode = config.lastSeenVersionCode,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    hasExistingUserData = hasExistingData
                )
                if (decision is LaunchGateDecision.ShowChangelog && decision.isUpgradeFromLegacy) {
                    // Mark welcome complete silently while leaving lastSeenVersionCode unset until dismissed
                    generalPreferencesRepository.markVersionSeen(0)
                }
                launchDecision = decision
            }

            // Auto-trigger biometric / credentials prompt when app is locked
            LaunchedEffect(isLocked) {
                if (isLocked && currentTimeout != com.varsel.expensetracker.data.preference.BiometricTimeout.OFF) {
                    authErrorMessage = null
                    biometricAuthManager.authenticate(
                        activity = this@MainActivity,
                        onSuccess = { authErrorMessage = null },
                        onError = { msg -> authErrorMessage = msg }
                    )
                }
            }

            VarselExpenseTrackerTheme(
                themeMode = appearanceConfig.themeMode,
                dynamicColor = appearanceConfig.dynamicColor,
                accentScheme = appearanceConfig.accentScheme,
                amoledDark = appearanceConfig.amoledDark
            ) {
                val navController = rememberNavController()
                val isWelcomeActive = launchDecision is LaunchGateDecision.ShowWelcome

                // Automatic navigation when launched or resumed from a notification
                LaunchedEffect(pendingNavigationRoute, isLocked, isWelcomeActive) {
                    val route = pendingNavigationRoute
                    if (!isLocked && !isWelcomeActive && !route.isNullOrBlank()) {
                        pendingNavigationRoute = null
                        navController.navigate(route)
                    }
                }

                // Lock-aware routing for launcher shortcuts and Home Screen Widget quick-add actions
                var pendingQuickAddMode by remember { mutableStateOf<ManualEntryMode?>(null) }
                LaunchedEffect(pendingQuickAction, isLocked, isWelcomeActive) {
                    val action = pendingQuickAction
                    if (!isLocked && !isWelcomeActive && action != null) {
                        pendingQuickAction = null
                        when (action) {
                            QuickLaunchAction.ADD_EXPENSE -> {
                                navController.navigate(AppDestination.Home.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                                pendingQuickAddMode = ManualEntryMode.EXPENSE
                            }
                            QuickLaunchAction.ADD_INCOME -> {
                                navController.navigate(AppDestination.Home.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                                pendingQuickAddMode = ManualEntryMode.INCOME
                            }
                            QuickLaunchAction.IMPORT_STATEMENT -> {
                                navController.navigate("import_statement") {
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                }
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                // Map 4 configured tab routes to AppDestinations
                val currentNavDestinations = remember(generalConfig.navigationTabs) {
                    generalConfig.navigationTabs.take(4).map { route ->
                        AppDestination.fromRoute(route)
                    }
                }

                var isInitialLoading by remember { mutableStateOf(true) }
                val showBottomBar = !isWelcomeActive &&
                    currentNavDestinations.any { it.route == currentRoute } &&
                    !(currentRoute == AppDestination.Home.route && isInitialLoading)

                val currentDestination = currentNavDestinations.firstOrNull {
                    it.route == currentRoute
                } ?: AppDestination.fromRoute(currentRoute)

                val topLevelRoutes = remember(currentNavDestinations) {
                    currentNavDestinations.map { it.route }.toSet()
                }
                val backdropBlurController = rememberBackdropBlurController()
                val changelogDecision = launchDecision as? LaunchGateDecision.ShowChangelog
                val shellBlurRadius = when {
                    isLocked -> AppMotion.LOCK_BLUR_DP.dp
                    changelogDecision != null -> AppMotion.MODAL_BLUR_DP.dp
                    else -> backdropBlurController.targetRadius
                }

                CompositionLocalProvider(LocalBackdropBlurController provides backdropBlurController) {
                com.varsel.expensetracker.ui.components.keypad.NumericKeypadHost(
                    enabled = generalConfig.useCustomNumericKeypad
                ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .animatedBackdropBlur(shellBlurRadius)
                    ) {
                        AppShell(
                            currentDestination = currentDestination,
                            showBottomBar = showBottomBar,
                            destinations = currentNavDestinations,
                            showNavLabels = generalConfig.showNavLabels,
                            isFloatingNavBar = generalConfig.floatingNavBar,
                            onDestinationSelected = { destination ->
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        ) { padding ->
                            NavGraph(
                                navController = navController,
                                innerPadding = padding,
                                topLevelRoutes = topLevelRoutes,
                                onDashboardLoadingChanged = { loading ->
                                    if (!loading) {
                                        isInitialLoading = false
                                    }
                                },
                                pendingQuickAddMode = pendingQuickAddMode,
                                onConsumeQuickAddMode = { pendingQuickAddMode = null }
                            )
                        }
                    }

                    // Keep a solid background cover for the brief moment DataStore loads
                    if (launchDecision == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        )
                    }

                    // Fresh-install Welcome overlay (always gated behind Biometric Lock)
                    AnimatedVisibility(
                        visible = !isLocked && isWelcomeActive,
                        enter = fadeIn(animationSpec = tween(220)),
                        exit = fadeOut(animationSpec = tween(260)) + scaleOut(targetScale = 0.96f, animationSpec = tween(260))
                    ) {
                        WelcomeScreen(
                            onComplete = {
                                launchDecision = LaunchGateDecision.None
                                scope.launch {
                                    generalPreferencesRepository.completeWelcome(BuildConfig.VERSION_CODE)
                                }
                            }
                        )
                    }

                    // Update-only What's New bottom sheet (always gated behind Biometric Lock)
                    if (!isLocked && changelogDecision != null) {
                        WhatsNewBottomSheet(
                            releases = changelogDecision.releases,
                            isHistoryMode = false,
                            onDismiss = {
                                launchDecision = LaunchGateDecision.None
                                scope.launch {
                                    generalPreferencesRepository.markVersionSeen(BuildConfig.VERSION_CODE)
                                }
                            }
                        )
                    }

                    // Biometric Lock overlay
                    BiometricLockOverlay(
                        isLocked = isLocked,
                        errorMessage = authErrorMessage,
                        onUnlockRequest = {
                            authErrorMessage = null
                            biometricAuthManager.authenticate(
                                activity = this@MainActivity,
                                onSuccess = { authErrorMessage = null },
                                onError = { msg -> authErrorMessage = msg }
                            )
                        }
                    )
                }
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(NotificationHelper.EXTRA_NAVIGATE_TO)?.let {
            pendingNavigationRoute = it
        }
        QuickActionRouter.parseAction(intent)?.let {
            pendingQuickAction = it
        }
    }

    private fun applyScreenPrivacy(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun onResume() {
        super.onResume()
        biometricAuthManager.checkLockOnResume(currentTimeout)
        notificationReminderManager.checkAndTriggerReminders()
    }

    override fun onPause() {
        super.onPause()
        biometricAuthManager.onAppBackgrounded(currentTimeout)
    }

    override fun onDestroy() {
        super.onDestroy()
        biometricAuthManager.onAppClosed(currentTimeout)
    }
}
