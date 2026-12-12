package com.vipul.locktfin.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vipul.locktfin.analytics.UsageStatsHelper
import com.vipul.locktfin.data.AmbientSoundMode
import com.vipul.locktfin.data.AppCategory
import com.vipul.locktfin.data.AppUsageSummary
import com.vipul.locktfin.data.BlockedAppRule
import com.vipul.locktfin.data.BrowserChoice
import com.vipul.locktfin.data.InstalledAppInfo
import com.vipul.locktfin.data.LocktfinPreferences
import com.vipul.locktfin.data.LocktfinState
import com.vipul.locktfin.data.MotivationalFactCard
import com.vipul.locktfin.data.PomodoroPhase
import com.vipul.locktfin.data.PomodoroPreset
import com.vipul.locktfin.data.SimpleTimerDirection
import com.vipul.locktfin.service.PomodoroRuntimeHolder
import com.vipul.locktfin.service.PomodoroRuntimeState
import com.vipul.locktfin.service.PomodoroService
import com.vipul.locktfin.util.BrowserLaunchResult
import com.vipul.locktfin.util.StudyBrowserLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

data class StartReminderPopupState(
    val freezesLeft: Int,
    val card: MotivationalFactCard
)

data class StreakCelebrationPopupState(
    val streakCount: Int,
    val unlockedNewStreakToday: Boolean,
    val dailyFocusMinutes: Int,
    val quote: String
)

data class PermissionHealth(
    val accessibilityEnabled: Boolean = false,
    val usageStatsEnabled: Boolean = false
) {
    val blockerReady: Boolean
        get() = accessibilityEnabled
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context get() = getApplication()

    val appState: StateFlow<LocktfinState> = LocktfinPreferences.state
    val pomodoroRuntime: StateFlow<PomodoroRuntimeState> = PomodoroRuntimeHolder.runtime

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _usageSummaries = MutableStateFlow<List<AppUsageSummary>>(emptyList())
    val usageSummaries: StateFlow<List<AppUsageSummary>> = _usageSummaries.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionHealth())
    val permissions: StateFlow<PermissionHealth> = _permissions.asStateFlow()

    private val _lastBrowserLaunch = MutableStateFlow<BrowserLaunchResult?>(null)
    val lastBrowserLaunch: StateFlow<BrowserLaunchResult?> = _lastBrowserLaunch.asStateFlow()

    private val _startReminderPopup = MutableStateFlow<StartReminderPopupState?>(null)
    val startReminderPopup: StateFlow<StartReminderPopupState?> = _startReminderPopup.asStateFlow()

    private val _celebrationPopup = MutableStateFlow<StreakCelebrationPopupState?>(null)
    val celebrationPopup: StateFlow<StreakCelebrationPopupState?> = _celebrationPopup.asStateFlow()

    private val _blockerGateDialogVisible = MutableStateFlow(false)
    val blockerGateDialogVisible: StateFlow<Boolean> = _blockerGateDialogVisible.asStateFlow()

    private val _activeMotivationalCard = MutableStateFlow<MotivationalFactCard?>(null)
    val activeMotivationalCard: StateFlow<MotivationalFactCard?> = _activeMotivationalCard.asStateFlow()

    private var lastCelebratedStreakEpochDay: Long = -1L
    private var lastSeenCompletionNonce: Long = 0L
    private var quoteIndexCounter: Int = 0

    init {
        LocktfinPreferences.init(context)
        val initial = appState.value
        if (initial.hasEarnedTodayStreak()) {
            lastCelebratedStreakEpochDay = LocalDate.now().toEpochDay()
        }
        lastSeenCompletionNonce = pomodoroRuntime.value.lastCompletionNonce
        refreshAll()
        startMidnightRolloverTicker()
        observeStreakMilestones()
    }

    private fun observeStreakMilestones() {
        viewModelScope.launch {
            appState.collect { state ->
                val today = LocalDate.now().toEpochDay()
                if (state.hasEarnedTodayStreak() && lastCelebratedStreakEpochDay != today) {
                    lastCelebratedStreakEpochDay = today
                    _startReminderPopup.value = null
                    _celebrationPopup.value = StreakCelebrationPopupState(
                        streakCount = state.dailyFocusStreak,
                        unlockedNewStreakToday = true,
                        dailyFocusMinutes = state.dailyFocusMinutes,
                        quote = pickCard(state.dailyFocusStreak + state.dailyFocusMinutes).quote
                    )
                }
            }
        }
        viewModelScope.launch {
            pomodoroRuntime.collect { rt ->
                if (rt.lastCompletionNonce > 0L && rt.lastCompletionNonce != lastSeenCompletionNonce) {
                    lastSeenCompletionNonce = rt.lastCompletionNonce
                    val state = appState.value
                    val today = LocalDate.now().toEpochDay()
                    val justEarnedNow = state.hasEarnedTodayStreak() && lastCelebratedStreakEpochDay != today
                    if (justEarnedNow) {
                        lastCelebratedStreakEpochDay = today
                    }
                    if (_celebrationPopup.value == null) {
                        _startReminderPopup.value = null
                        _celebrationPopup.value = StreakCelebrationPopupState(
                            streakCount = state.dailyFocusStreak,
                            unlockedNewStreakToday = justEarnedNow,
                            dailyFocusMinutes = state.dailyFocusMinutes,
                            quote = pickCard(state.dailyFocusMinutes + rt.lastCompletedFocusMinutes).quote
                        )
                    }
                }
            }
        }
    }

    private fun pickCard(seed: Int): MotivationalFactCard {
        val cards = LocktfinState.MOTIVATIONAL_CARDS
        return cards[kotlin.math.abs(seed) % cards.size]
    }

    private fun startMidnightRolloverTicker() {
        viewModelScope.launch {
            while (true) {
                LocktfinPreferences.rolloverDayIfNeeded(context)
                delay(1000L)
            }
        }
    }

    fun refreshAll() {
        refreshPermissions()
        loadInstalledApps()
        refreshUsageStats()
    }

    fun refreshPermissions() {
        val usageEnabled = UsageStatsHelper.hasUsageStatsPermission(context)
        val accessibilityEnabled = isAccessibilityServiceEnabled()
        _permissions.value = PermissionHealth(
            accessibilityEnabled = accessibilityEnabled,
            usageStatsEnabled = usageEnabled
        )
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains("${context.packageName}/")
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = UsageStatsHelper.listLaunchableApps(context)
        }
    }

    fun refreshUsageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            _usageSummaries.value = UsageStatsHelper.getTodayUsageSummaries(context)
        }
    }

    fun completeOnboarding() = LocktfinPreferences.completeOnboarding(context)

    fun reopenOnboarding() = LocktfinPreferences.reopenOnboarding(context)

    fun toggleTheme() {
        LocktfinPreferences.update(context) { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun selectPreset(preset: PomodoroPreset) {
        LocktfinPreferences.update(context) { it.copy(preset = preset) }
        PomodoroService.sendAction(context, PomodoroService.ACTION_SYNC_PRESET)
    }

    fun updateCustomTimer(focusMinutes: Int, breakMinutes: Int) {
        LocktfinPreferences.update(context) {
            it.copy(
                preset = PomodoroPreset.CUSTOM,
                customFocusMinutes = focusMinutes.coerceIn(5, 180),
                customBreakMinutes = breakMinutes.coerceIn(1, 60)
            )
        }
        PomodoroService.sendAction(context, PomodoroService.ACTION_SYNC_PRESET)
    }

    fun updateSimpleTimer(direction: SimpleTimerDirection, minutes: Int) {
        LocktfinPreferences.update(context) {
            it.copy(
                preset = PomodoroPreset.SIMPLE_TIMER,
                simpleTimerDirection = direction,
                simpleTimerMinutes = minutes.coerceIn(1, 240)
            )
        }
        PomodoroService.sendAction(context, PomodoroService.ACTION_SYNC_PRESET)
    }

    /**
     * Enforces Accessibility Blocker gate before starting Timer or Stopwatch so users cannot
     * run focus sessions while scrolling Reels/Shorts.
     */
    fun togglePomodoro() {
        refreshPermissions()
        val rt = pomodoroRuntime.value
        if (rt.isRunning) {
            PomodoroService.sendAction(context, PomodoroService.ACTION_PAUSE)
            return
        }

        if (!_permissions.value.accessibilityEnabled) {
            _blockerGateDialogVisible.value = true
            return
        }

        if (rt.phase == PomodoroPhase.FOCUS) {
            val card = pickCard(quoteIndexCounter++)
            _activeMotivationalCard.value = card
            _startReminderPopup.value = StartReminderPopupState(
                freezesLeft = appState.value.remainingStreakFreezes,
                card = card
            )
        }
        PomodoroService.sendAction(context, PomodoroService.ACTION_START_OR_RESUME)
    }

    fun dismissBlockerGateDialog() {
        _blockerGateDialogVisible.value = false
    }

    fun dismissStartReminderPopup() {
        _startReminderPopup.value = null
    }

    fun dismissCelebrationPopup() {
        _celebrationPopup.value = null
    }

    fun resetPomodoro() {
        PomodoroService.sendAction(context, PomodoroService.ACTION_RESET)
    }

    fun completePomodoroNow() {
        PomodoroService.sendAction(context, PomodoroService.ACTION_COMPLETE_NOW)
    }

    fun setAmbientSound(mode: AmbientSoundMode) {
        LocktfinPreferences.update(context) { it.copy(ambientSoundMode = mode) }
        PomodoroService.sendAction(context, PomodoroService.ACTION_SYNC_AUDIO)
    }

    fun setAmbientVolume(volume: Float) {
        LocktfinPreferences.update(context) { it.copy(ambientVolume = volume.coerceIn(0f, 1f)) }
        PomodoroService.sendAction(context, PomodoroService.ACTION_SYNC_AUDIO)
    }

    fun updateShortsConfig(
        master: Boolean? = null,
        youtube: Boolean? = null,
        instagram: Boolean? = null,
        snapchat: Boolean? = null,
        facebook: Boolean? = null
    ) {
        LocktfinPreferences.update(context) { current ->
            val cfg = current.shortsConfig
            current.copy(
                shortsConfig = cfg.copy(
                    masterEnabled = master ?: cfg.masterEnabled,
                    youtubeShorts = youtube ?: cfg.youtubeShorts,
                    instagramReels = instagram ?: cfg.instagramReels,
                    snapchatSpotlight = snapchat ?: cfg.snapchatSpotlight,
                    facebookReels = facebook ?: cfg.facebookReels
                )
            )
        }
    }

    fun toggleAdultBlocker(enabled: Boolean) {
        LocktfinPreferences.update(context) { it.copy(adultContentBlockerEnabled = enabled) }
    }

    fun toggleEducationalFilter(enabled: Boolean) {
        LocktfinPreferences.update(context) { it.copy(educationalOnlyFilterEnabled = enabled) }
    }

    fun toggleBlockedApp(app: InstalledAppInfo) {
        LocktfinPreferences.update(context) { current ->
            val exists = current.blockedApps.any { it.packageName == app.packageName }
            val nextList = if (exists) {
                current.blockedApps.filterNot { it.packageName == app.packageName }
            } else {
                current.blockedApps + BlockedAppRule(
                    packageName = app.packageName,
                    appName = app.appName,
                    blockDuringFocus = true,
                    scheduleEnabled = true,
                    progressiveFrictionEnabled = true
                )
            }
            current.copy(blockedApps = nextList)
        }
    }

    fun updateBlockedRule(rule: BlockedAppRule) {
        LocktfinPreferences.update(context) { current ->
            current.copy(
                blockedApps = current.blockedApps.map {
                    if (it.packageName == rule.packageName) rule else it
                }
            )
        }
    }

    fun saveLecture(title: String, url: String, notes: String = "") =
        LocktfinPreferences.saveLecture(context, title, url, notes)

    fun deleteSavedLecture(id: String) =
        LocktfinPreferences.deleteSavedLecture(context, id)

    fun onLectureWatched(title: String, url: String) =
        LocktfinPreferences.recordWatchedLecture(context, title, url)

    fun onBlockedDomainInLectureBrowser() =
        LocktfinPreferences.incrementShortsBlocked(context)

    fun setPreferredBrowser(choice: BrowserChoice) {
        LocktfinPreferences.update(context) { it.copy(preferredBrowser = choice) }
    }

    fun openLectureInBrowser(url: String) {
        val choice = appState.value.preferredBrowser
        _lastBrowserLaunch.value = StudyBrowserLauncher.openStudyUrl(context, url, choice)
    }

    fun signInStudent(email: String, displayName: String? = null) =
        LocktfinPreferences.signInStudent(context, email, displayName)

    fun signOutStudent() =
        LocktfinPreferences.signOutStudent(context)

    fun setAppCategory(packageName: String, category: AppCategory) {
        LocktfinPreferences.update(context) { current ->
            current.copy(customAppCategories = current.customAppCategories + (packageName to category))
        }
        refreshUsageStats()
    }

    fun openAccessibilitySettings() {
        context.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    fun openUsageStatsSettings() {
        context.startActivity(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}
