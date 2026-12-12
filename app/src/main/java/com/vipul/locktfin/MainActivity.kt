package com.vipul.locktfin

import android.Manifest
import android.accounts.AccountManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import com.vipul.locktfin.ui.MainViewModel
import com.vipul.locktfin.ui.screens.AnalyticsScreen
import com.vipul.locktfin.ui.screens.BlockerScreen
import com.vipul.locktfin.ui.screens.DashboardScreen
import com.vipul.locktfin.ui.screens.LecturesScreen
import com.vipul.locktfin.ui.screens.OnboardingScreen
import com.vipul.locktfin.ui.screens.StudentProfileScreen
import com.vipul.locktfin.ui.theme.LocktfinTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private val googleAccountPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val email = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!email.isNullOrBlank()) {
                viewModel.signInStudent(email)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val appState by viewModel.appState.collectAsState()
            LocktfinTheme(darkTheme = appState.isDarkTheme) {
                LocktfinRootApp(
                    viewModel = viewModel,
                    onPickGoogleAccount = { launchGoogleAccountChooser() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAll()
    }

    private fun launchGoogleAccountChooser() {
        val intent = AccountManager.newChooseAccountIntent(
            null,
            null,
            arrayOf("com.google"),
            null,
            null,
            null,
            null
        )
        googleAccountPickerLauncher.launch(intent)
    }
}

private enum class LocktfinTab(val label: String, val icon: ImageVector) {
    FOCUS("Focus", Icons.Default.Timer),
    BLOCKER("Blocker", Icons.Default.Shield),
    LECTURES("Lectures", Icons.Default.OndemandVideo),
    STATS("Stats", Icons.Default.BarChart)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocktfinRootApp(
    viewModel: MainViewModel,
    onPickGoogleAccount: () -> Unit
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showProfileScreen by rememberSaveable { mutableStateOf(false) }

    val appState by viewModel.appState.collectAsState()
    val runtime by viewModel.pomodoroRuntime.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val usageSummaries by viewModel.usageSummaries.collectAsState()
    val permissions by viewModel.permissions.collectAsState()
    val lastLaunchResult by viewModel.lastBrowserLaunch.collectAsState()
    val activeMotivationalCard by viewModel.activeMotivationalCard.collectAsState()
    val startReminderPopup by viewModel.startReminderPopup.collectAsState()
    val celebrationPopup by viewModel.celebrationPopup.collectAsState()
    val blockerGateDialogVisible by viewModel.blockerGateDialogVisible.collectAsState()

    if (!appState.onboardingCompleted) {
        OnboardingScreen(
            permissions = permissions,
            onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
            onOpenUsageSettings = viewModel::openUsageStatsSettings,
            onFinishOnboarding = viewModel::completeOnboarding
        )
        return
    }

    val tabs = LocktfinTab.entries
    val colors = MaterialTheme.colorScheme

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (showProfileScreen) {
                        IconButton(onClick = { showProfileScreen = false }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                title = {
                    Text(
                        text = if (showProfileScreen) "Student Profile" else "Locktfin",
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                actions = {
                    IconButton(onClick = { showProfileScreen = !showProfileScreen }) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "Student Profile & Google Login",
                            tint = if (appState.studentProfile != null) colors.primary else colors.onSurface
                        )
                    }
                    IconButton(onClick = viewModel::toggleTheme) {
                        Icon(
                            imageVector = if (appState.isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = if (appState.isDarkTheme) "Switch to Light Mode" else "Switch to Dark Mode"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surface,
                    titleContentColor = colors.onSurface,
                    actionIconContentColor = colors.onSurface
                )
            )
        },
        bottomBar = {
            if (!showProfileScreen) {
                NavigationBar(containerColor = colors.surface) {
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            if (showProfileScreen) {
                StudentProfileScreen(
                    state = appState,
                    permissions = permissions,
                    onPickGoogleAccount = onPickGoogleAccount,
                    onManualSignIn = viewModel::signInStudent,
                    onSignOut = viewModel::signOutStudent,
                    onOpenLecture = { url ->
                        viewModel.openLectureInBrowser(url)
                    },
                    onReopenOnboarding = {
                        showProfileScreen = false
                        viewModel.reopenOnboarding()
                    }
                )
            } else {
                when (tabs[selectedTabIndex]) {
                    LocktfinTab.FOCUS -> DashboardScreen(
                        state = appState,
                        runtime = runtime,
                        blockerReady = permissions.accessibilityEnabled,
                        activeMotivationalCard = activeMotivationalCard,
                        startReminderPopup = startReminderPopup,
                        celebrationPopup = celebrationPopup,
                        blockerGateDialogVisible = blockerGateDialogVisible,
                        onSelectPreset = viewModel::selectPreset,
                        onUpdateCustom = viewModel::updateCustomTimer,
                        onUpdateSimpleTimer = viewModel::updateSimpleTimer,
                        onToggleTimer = viewModel::togglePomodoro,
                        onResetTimer = viewModel::resetPomodoro,
                        onCompleteNow = viewModel::completePomodoroNow,
                        onSelectAmbient = viewModel::setAmbientSound,
                        onVolumeChange = viewModel::setAmbientVolume,
                        onDismissStartReminder = viewModel::dismissStartReminderPopup,
                        onDismissCelebration = viewModel::dismissCelebrationPopup,
                        onDismissBlockerGate = viewModel::dismissBlockerGateDialog,
                        onEnableBlockerSettings = viewModel::openAccessibilitySettings
                    )

                    LocktfinTab.BLOCKER -> BlockerScreen(
                        state = appState,
                        installedApps = installedApps,
                        permissions = permissions,
                        onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                        onOpenUsageSettings = viewModel::openUsageStatsSettings,
                        onUpdateShorts = viewModel::updateShortsConfig,
                        onToggleAdultBlocker = viewModel::toggleAdultBlocker,
                        onToggleEducationalFilter = viewModel::toggleEducationalFilter,
                        onToggleBlockedApp = viewModel::toggleBlockedApp,
                        onUpdateRule = viewModel::updateBlockedRule
                    )

                    LocktfinTab.LECTURES -> LecturesScreen(
                        state = appState,
                        lastLaunchResult = lastLaunchResult,
                        onOpenInBrave = viewModel::openLectureInBrowser,
                        onSelectBrowser = viewModel::setPreferredBrowser,
                        onLectureWatched = viewModel::onLectureWatched,
                        onSaveLecture = viewModel::saveLecture,
                        onDeleteSavedLecture = viewModel::deleteSavedLecture,
                        onBlockedNavigation = viewModel::onBlockedDomainInLectureBrowser,
                        onOpenGoogleLogin = { showProfileScreen = true }
                    )

                    LocktfinTab.STATS -> AnalyticsScreen(
                        summaries = usageSummaries,
                        permissions = permissions,
                        onRequestUsageAccess = viewModel::openUsageStatsSettings,
                        onRefresh = viewModel::refreshUsageStats,
                        onChangeCategory = viewModel::setAppCategory
                    )
                }
            }
        }
    }
}
