package com.vipul.locktfin.data

import kotlinx.serialization.Serializable

@Serializable
enum class PomodoroPreset(val label: String, val focusMinutes: Int, val breakMinutes: Int) {
    FOCUS_25_5("25 / 5", 25, 5),
    DEEP_50_10("50 / 10", 50, 10),
    CUSTOM("Custom", 35, 7),
    SIMPLE_TIMER("Timer", 15, 0)
}

@Serializable
enum class SimpleTimerDirection(val label: String) {
    COUNTDOWN("Countdown"),
    STOPWATCH("Stopwatch")
}

@Serializable
enum class PomodoroPhase {
    FOCUS,
    BREAK
}

@Serializable
enum class AmbientSoundMode(val label: String, val subtitle: String) {
    OFF("Off", "Silent"),
    DEEP_BROWN("Deep Brown", "80–180 Hz warm rumble"),
    SOFT_BROWN("Velvet Brown", "Smooth low-mid blanket"),
    CABIN_HEARTH("Cabin Hearth", "Warm sub-bass tone"),
    STEADY_RAIN("Steady Rain", "Filtered pink + droplets"),
    MONSOON("Monsoon Rain", "Heavy rainfall wash"),
    OCEAN_SURF("Ocean Surf", "Slow tidal wave swell"),
    FOREST_WIND("Forest Wind", "Resonant pine breeze"),
    WATERFALL("Waterfall", "Full-spectrum rush"),
    NIGHT_AMBIENCE("Night Study", "Soft nocturnal floor"),
    LIBRARY_HUM("Library Air", "Subtle acoustic room tone")
}

@Serializable
data class ShortsFilterConfig(
    val masterEnabled: Boolean = true,
    val youtubeShorts: Boolean = true,
    val instagramReels: Boolean = true,
    val snapchatSpotlight: Boolean = true,
    val facebookReels: Boolean = true
)

@Serializable
data class BlockedAppRule(
    val packageName: String,
    val appName: String,
    val blockDuringFocus: Boolean = true,
    val scheduleEnabled: Boolean = false,
    val scheduleStartHour: Int = 9,
    val scheduleStartMinute: Int = 0,
    val scheduleEndHour: Int = 18,
    val scheduleEndMinute: Int = 0,
    val progressiveFrictionEnabled: Boolean = true
)

@Serializable
data class LectureBookmark(
    val id: String,
    val title: String,
    val url: String,
    val notes: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

@Serializable
data class StudentProfile(
    val email: String,
    val displayName: String,
    val signedInAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class DailyFocusRecord(
    val epochDay: Long,
    val dateLabel: String,
    val minutesFocused: Int,
    val streakEarned: Boolean
)

@Serializable
enum class BrowserChoice(val label: String, val packageName: String?) {
    BRAVE("Brave Browser", "com.brave.browser"),
    CHROME("Google Chrome", "com.android.chrome"),
    FIREFOX("Firefox", "org.mozilla.firefox"),
    EDGE("Microsoft Edge", "com.microsoft.emmx"),
    SYSTEM_DEFAULT("System Default", null)
}

@Serializable
enum class AppCategory {
    PRODUCTIVE,
    DISTRACTING,
    NEUTRAL
}

@Serializable
data class IntentionLog(
    val packageName: String,
    val appName: String,
    val reason: String,
    val timestampMillis: Long,
    val stayedFocused: Boolean
)

data class AppUsageSummary(
    val packageName: String,
    val appName: String,
    val foregroundMillis: Long,
    val openCount: Int,
    val category: AppCategory
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String
)

data class MotivationalFactCard(
    val category: String,
    val quote: String
)

@Serializable
data class LocktfinState(
    val isDarkTheme: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val preset: PomodoroPreset = PomodoroPreset.FOCUS_25_5,
    val simpleTimerDirection: SimpleTimerDirection = SimpleTimerDirection.COUNTDOWN,
    val simpleTimerMinutes: Int = 15,
    val customFocusMinutes: Int = 35,
    val customBreakMinutes: Int = 7,
    val ambientSoundMode: AmbientSoundMode = AmbientSoundMode.OFF,
    val ambientVolume: Float = 0.65f,
    val dailyFocusMinutes: Int = 0,
    val dailyFocusStreak: Int = 0,
    val bestStreak: Int = 0,
    val totalFocusMinutesAllTime: Int = 0,
    val totalDistractionsBlockedAllTime: Int = 0,
    val remainingStreakFreezes: Int = MAX_STREAK_FREEZES,
    val streakFrozenForMissedDays: Int = 0,
    val streakBrokenNotice: Boolean = false,
    val lastFocusDateEpochDay: Long = 0L,
    val lastRolloverEpochDay: Long = 0L,
    val streakHistory: List<DailyFocusRecord> = emptyList(),
    val todayShortsBlocked: Int = 0,
    val todayFrictionResisted: Int = 0,
    val todayDistractingMinutes: Int = 0,
    val shortsConfig: ShortsFilterConfig = ShortsFilterConfig(),
    val adultContentBlockerEnabled: Boolean = true,
    val educationalOnlyFilterEnabled: Boolean = true,
    val blockedApps: List<BlockedAppRule> = emptyList(),
    val dailyAppAttempts: Map<String, Int> = emptyMap(),
    val tempGraceUnlockUntil: Map<String, Long> = emptyMap(),
    val intentionLogs: List<IntentionLog> = emptyList(),
    val savedLectures: List<LectureBookmark> = defaultSavedLectures(),
    val watchedLectures: List<LectureBookmark> = emptyList(),
    val preferredBrowser: BrowserChoice = BrowserChoice.BRAVE,
    val customAppCategories: Map<String, AppCategory> = emptyMap(),
    val studentProfile: StudentProfile? = null,
    val focusSessionActive: Boolean = false
) {
    fun hasEarnedTodayStreak(): Boolean = dailyFocusMinutes >= MIN_DAILY_STREAK_MINUTES

    fun computeDopamineDetoxScore(): Int {
        val focusPoints = (dailyFocusMinutes * 1.1f).toInt().coerceAtMost(65)
        val guardPoints = ((todayShortsBlocked + todayFrictionResisted) * 5).coerceAtMost(35)
        val distractionPenalty = (todayDistractingMinutes * 0.35f).toInt().coerceAtMost(40)
        return (focusPoints + guardPoints - distractionPenalty).coerceIn(0, 100)
    }

    companion object {
        const val MIN_DAILY_STREAK_MINUTES = 10
        const val MAX_STREAK_FREEZES = 3

        val MOTIVATIONAL_CARDS = listOf(
            MotivationalFactCard(
                "Compounding Growth",
                "If you improve by just 1% every day for a year, you don't end up 365% better—you become 37x (3,700%) better because growth compounds."
            ),
            MotivationalFactCard(
                "Attention Science",
                "Neuroscience shows one quick 30-second Shorts scroll creates 'attention residue' that cuts your exam problem-solving focus for the next 23 minutes."
            ),
            MotivationalFactCard(
                "Exam Memory",
                "Two 25-minute deep focus blocks with zero phone checks build stronger neural myelination than 3 hours of distracted, tab-switching study."
            ),
            MotivationalFactCard(
                "Dopamine Reset",
                "Boredom during the first 8 minutes of studying is just your dopamine baseline recalibrating. Push past minute 10 and flow state kicks in."
            ),
            MotivationalFactCard(
                "Prefrontal Strength",
                "Every time you resist an urge to scroll, you physically strengthen the anterior mid-cingulate cortex—the brain's willpower engine."
            ),
            MotivationalFactCard(
                "Compounding Hours",
                "Just 10 focused minutes a day feels tiny tonight, but compounds into 60+ hours of pure uninterrupted mastery before finals."
            ),
            MotivationalFactCard(
                "Deep Work",
                "Discipline is choosing between what you want right now and what you want most when exam results arrive."
            ),
            MotivationalFactCard(
                "Active Recall",
                "Focus blocks paired with active recall boost long-term retention by up to 50% compared to passive rereading while half-watching notifications."
            ),
            MotivationalFactCard(
                "Sleep & Memory",
                "Clean daytime focus without late-night Reels overstimulation doubles overnight memory consolidation in the hippocampus."
            ),
            MotivationalFactCard(
                "Consistency Rule",
                "Amateurs wait for bursts of motivation; top scorers protect their daily 10-minute minimum no matter how tired they feel."
            ),
            MotivationalFactCard(
                "Zero Regret",
                "Nobody ever regretted closing social apps for an hour to finish a lecture—every unlocked streak proves you kept a promise to yourself."
            ),
            MotivationalFactCard(
                "Monotasking",
                "Human brains cannot multitask; rapid task-switching drains glucose 40% faster. Single-tab Brave lectures keep your stamina high."
            ),
            MotivationalFactCard(
                "Small Wins",
                "Win the next 25 minutes, and the week takes care of itself. Unbreakable confidence is built one timer block at a time."
            ),
            MotivationalFactCard(
                "Edge Effect",
                "While 95% of students lose 2+ hours daily to algorithmic feeds, reclaiming even 45 focused minutes puts you ahead of almost everyone."
            )
        )

        val MOTIVATIONAL_QUOTES: List<String> = MOTIVATIONAL_CARDS.map { it.quote }

        fun defaultSavedLectures(): List<LectureBookmark> = listOf(
            LectureBookmark(
                id = "lec_mit_algo",
                title = "MIT 6.006 Introduction to Algorithms",
                url = "https://www.youtube.com/playlist?list=PLUl4u3cNGP63EdVPNLG3ToM6LaEUuStEY",
                notes = "Algorithms, heaps, graphs & dynamic programming"
            ),
            LectureBookmark(
                id = "lec_os_course",
                title = "Operating Systems Full University Course",
                url = "https://www.youtube.com/watch?v=vBURTt97EkA",
                notes = "CPU scheduling, deadlocks & virtual memory"
            )
        )
    }
}
