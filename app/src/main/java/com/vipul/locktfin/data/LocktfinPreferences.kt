package com.vipul.locktfin.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

object LocktfinPreferences {

    private const val PREFS_NAME = "locktfin_prefs"
    private const val KEY_STATE_JSON = "locktfin_state_v3"

    private val dateFormatter = DateTimeFormatter.ofPattern("MMM dd", Locale.US)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private lateinit var prefs: SharedPreferences
    private val _state = MutableStateFlow(LocktfinState())
    val state: StateFlow<LocktfinState> = _state.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_STATE_JSON, null)
        val loaded = if (raw != null) {
            runCatching { json.decodeFromString<LocktfinState>(raw) }.getOrElse { LocktfinState() }
        } else {
            LocktfinState()
        }
        _state.value = loaded
        rolloverDayIfNeeded(context)
    }

    @Synchronized
    fun update(context: Context, transform: (LocktfinState) -> LocktfinState) {
        init(context)
        rolloverDayIfNeeded(context)
        val updated = transform(_state.value)
        _state.value = updated
        prefs.edit().putString(KEY_STATE_JSON, json.encodeToString(updated)).apply()
    }

    /**
     * Midnight-to-midnight (12:00 AM - 12:00 AM) rollover with 3-freeze protection.
     * Each missed calendar day consumes 1 freeze (up to 3 total). Only resets streak to 0
     * if remaining freezes reach 0 and another day is missed.
     */
    @Synchronized
    fun rolloverDayIfNeeded(context: Context) {
        init(context)
        val today = LocalDate.now().toEpochDay()
        val current = _state.value
        if (current.lastRolloverEpochDay == today) return

        val isFirstRun = current.lastRolloverEpochDay == 0L
        var nextStreak = current.dailyFocusStreak
        var nextFreezes = current.remainingStreakFreezes.coerceIn(0, LocktfinState.MAX_STREAK_FREEZES)
        var frozenDaysApplied = 0
        var streakBroken = false

        if (!isFirstRun && current.dailyFocusStreak > 0 && current.lastFocusDateEpochDay > 0L) {
            val firstUncreditedDay = maxOf(current.lastRolloverEpochDay, current.lastFocusDateEpochDay + 1L)
            val newlyMissedDays = (today - firstUncreditedDay).toInt().coerceAtLeast(0)
            if (newlyMissedDays > 0) {
                if (newlyMissedDays <= nextFreezes) {
                    nextFreezes = (nextFreezes - newlyMissedDays).coerceIn(0, LocktfinState.MAX_STREAK_FREEZES)
                    frozenDaysApplied = newlyMissedDays
                } else {
                    nextFreezes = 0
                    nextStreak = 0
                    streakBroken = true
                }
            }
        }

        val rolled = current.copy(
            lastRolloverEpochDay = today,
            dailyFocusMinutes = if (isFirstRun) current.dailyFocusMinutes else 0,
            todayShortsBlocked = 0,
            todayFrictionResisted = 0,
            todayDistractingMinutes = 0,
            dailyAppAttempts = emptyMap(),
            dailyFocusStreak = nextStreak,
            remainingStreakFreezes = nextFreezes,
            streakFrozenForMissedDays = frozenDaysApplied,
            streakBrokenNotice = streakBroken
        )
        _state.value = rolled
        prefs.edit().putString(KEY_STATE_JSON, json.encodeToString(rolled)).apply()
    }

    /**
     * Credits focus minutes for today (12:00 AM - 12:00 AM) from either Timer or Stopwatch.
     * Studying at least 10 minutes once in a calendar day adds +1 to the streak.
     */
    fun recordCompletedFocusMinutes(context: Context, minutes: Int) {
        if (minutes <= 0) return
        val localToday = LocalDate.now()
        val today = localToday.toEpochDay()
        val todayLabel = localToday.format(dateFormatter)

        update(context) { current ->
            val newDailyMinutes = current.dailyFocusMinutes + minutes
            val alreadyCreditedToday = current.lastFocusDateEpochDay == today
            val qualifiesForStreak = newDailyMinutes >= LocktfinState.MIN_DAILY_STREAK_MINUTES

            val (nextStreak, nextLastDate, nextFreezes) = if (!alreadyCreditedToday && qualifiesForStreak) {
                val restoredFreezes = if (current.dailyFocusStreak == 0) {
                    LocktfinState.MAX_STREAK_FREEZES
                } else {
                    current.remainingStreakFreezes.coerceIn(0, LocktfinState.MAX_STREAK_FREEZES)
                }
                Triple(current.dailyFocusStreak + 1, today, restoredFreezes)
            } else {
                Triple(
                    current.dailyFocusStreak,
                    current.lastFocusDateEpochDay,
                    current.remainingStreakFreezes.coerceIn(0, LocktfinState.MAX_STREAK_FREEZES)
                )
            }

            val updatedRecord = DailyFocusRecord(
                epochDay = today,
                dateLabel = todayLabel,
                minutesFocused = newDailyMinutes,
                streakEarned = newDailyMinutes >= LocktfinState.MIN_DAILY_STREAK_MINUTES
            )
            val nextHistory = (listOf(updatedRecord) + current.streakHistory.filterNot { it.epochDay == today })
                .sortedByDescending { it.epochDay }
                .take(30)

            current.copy(
                dailyFocusMinutes = newDailyMinutes,
                totalFocusMinutesAllTime = current.totalFocusMinutesAllTime + minutes,
                dailyFocusStreak = nextStreak,
                bestStreak = maxOf(current.bestStreak, nextStreak),
                lastFocusDateEpochDay = nextLastDate,
                remainingStreakFreezes = nextFreezes,
                streakFrozenForMissedDays = 0,
                streakBrokenNotice = false,
                streakHistory = nextHistory
            )
        }
    }

    fun incrementShortsBlocked(context: Context) {
        update(context) { current ->
            current.copy(
                todayShortsBlocked = current.todayShortsBlocked + 1,
                totalDistractionsBlockedAllTime = current.totalDistractionsBlockedAllTime + 1
            )
        }
    }

    fun incrementAppAttempt(context: Context, packageName: String): Int {
        var newCount = 1
        update(context) { current ->
            val count = (current.dailyAppAttempts[packageName] ?: 0) + 1
            newCount = count
            current.copy(
                dailyAppAttempts = current.dailyAppAttempts + (packageName to count)
            )
        }
        return newCount
    }

    fun grantTemporaryUnlock(
        context: Context,
        packageName: String,
        appName: String,
        reason: String,
        graceMinutes: Long = 5L
    ) {
        val expiresAt = System.currentTimeMillis() + graceMinutes * 60_000L
        update(context) { current ->
            val log = IntentionLog(
                packageName = packageName,
                appName = appName,
                reason = reason,
                timestampMillis = System.currentTimeMillis(),
                stayedFocused = false
            )
            current.copy(
                tempGraceUnlockUntil = current.tempGraceUnlockUntil + (packageName to expiresAt),
                intentionLogs = (listOf(log) + current.intentionLogs).take(40)
            )
        }
    }

    fun recordFrictionResisted(context: Context, packageName: String, appName: String) {
        update(context) { current ->
            val log = IntentionLog(
                packageName = packageName,
                appName = appName,
                reason = "Chose to stay focused",
                timestampMillis = System.currentTimeMillis(),
                stayedFocused = true
            )
            current.copy(
                todayFrictionResisted = current.todayFrictionResisted + 1,
                totalDistractionsBlockedAllTime = current.totalDistractionsBlockedAllTime + 1,
                intentionLogs = (listOf(log) + current.intentionLogs).take(40)
            )
        }
    }

    fun completeOnboarding(context: Context) {
        update(context) { it.copy(onboardingCompleted = true) }
    }

    fun reopenOnboarding(context: Context) {
        update(context) { it.copy(onboardingCompleted = false) }
    }

    fun saveLecture(context: Context, title: String, url: String, notes: String = "") {
        val cleanTitle = title.trim()
        val cleanUrl = url.trim()
        if (cleanTitle.isEmpty() || cleanUrl.isEmpty()) return
        val normalized = if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) cleanUrl else "https://$cleanUrl"
        update(context) { current ->
            val bookmark = LectureBookmark(
                id = "lec_${UUID.randomUUID().toString().take(8)}",
                title = cleanTitle,
                url = normalized,
                notes = notes.trim()
            )
            val filtered = current.savedLectures.filterNot { it.url == normalized }
            current.copy(savedLectures = (listOf(bookmark) + filtered).take(50))
        }
    }

    fun deleteSavedLecture(context: Context, id: String) {
        update(context) { current ->
            current.copy(savedLectures = current.savedLectures.filterNot { it.id == id })
        }
    }

    fun recordWatchedLecture(context: Context, title: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        val cleanTitle = title.trim()
            .removeSuffix(" - YouTube")
            .ifBlank { "YouTube Study Lecture" }
        update(context) { current ->
            val entry = LectureBookmark(
                id = "hist_${UUID.randomUUID().toString().take(8)}",
                title = cleanTitle,
                url = cleanUrl,
                notes = "Watched via Locktfin Lectures",
                timestampMillis = System.currentTimeMillis()
            )
            val deduped = current.watchedLectures.filterNot { it.url == cleanUrl }
            current.copy(watchedLectures = (listOf(entry) + deduped).take(25))
        }
    }

    fun signInStudent(context: Context, email: String, displayName: String? = null) {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty()) return
        val inferredName = displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: cleanEmail.substringBefore('@')
                .replace('.', ' ')
                .replace('_', ' ')
                .split(' ')
                .filter { it.isNotBlank() }
                .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
                .ifBlank { "Student" }
        update(context) { current ->
            current.copy(
                studentProfile = StudentProfile(
                    email = cleanEmail,
                    displayName = inferredName,
                    signedInAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun signOutStudent(context: Context) {
        update(context) { it.copy(studentProfile = null) }
    }

    fun isAppCurrentlyBlocked(rule: BlockedAppRule, state: LocktfinState): Boolean {
        val graceUntil = state.tempGraceUnlockUntil[rule.packageName] ?: 0L
        if (System.currentTimeMillis() < graceUntil) return false

        if (rule.blockDuringFocus && state.focusSessionActive) {
            return true
        }
        if (rule.scheduleEnabled) {
            val now = LocalTime.now()
            val nowMins = now.hour * 60 + now.minute
            val startMins = rule.scheduleStartHour * 60 + rule.scheduleStartMinute
            val endMins = rule.scheduleEndHour * 60 + rule.scheduleEndMinute
            val inWindow = if (startMins <= endMins) {
                nowMins in startMins..endMins
            } else {
                nowMins >= startMins || nowMins <= endMins
            }
            if (inWindow) return true
        }
        return false
    }

    fun waitSecondsForAttempt(attemptNumber: Int): Int {
        return when {
            attemptNumber <= 1 -> 5
            attemptNumber == 2 -> 15
            else -> 30
        }
    }
}
