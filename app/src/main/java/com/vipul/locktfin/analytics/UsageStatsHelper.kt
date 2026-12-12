package com.vipul.locktfin.analytics

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import com.vipul.locktfin.data.AppCategory
import com.vipul.locktfin.data.AppUsageSummary
import com.vipul.locktfin.data.InstalledAppInfo
import com.vipul.locktfin.data.LocktfinPreferences
import java.time.LocalDate
import java.time.ZoneId

object UsageStatsHelper {

    private val defaultDistractingPackages = setOf(
        "com.google.android.youtube",
        "com.instagram.android",
        "com.snapchat.android",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.zhiliaoapp.musically",
        "com.twitter.android",
        "com.reddit.frontpage"
    )

    private val defaultProductivePackages = setOf(
        "com.brave.browser",
        "com.android.chrome",
        "com.vipul.locktfin",
        "md.obsidian",
        "com.notion.id",
        "com.ichi2.anki",
        "com.google.android.apps.docs",
        "com.Slack",
        "com.microsoft.teams"
    )

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getTodayUsageSummaries(context: Context): List<AppUsageSummary> {
        if (!hasUsageStatsPermission(context)) return emptyList()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyList()
        val pm = context.packageManager

        val startOfDayMillis = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val nowMillis = System.currentTimeMillis()

        val events = usm.queryEvents(startOfDayMillis, nowMillis)
        val event = UsageEvents.Event()

        val activeStarts = mutableMapOf<String, Long>()
        val durations = mutableMapOf<String, Long>()
        val openCounts = mutableMapOf<String, Int>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    activeStarts[pkg] = event.timeStamp
                    openCounts[pkg] = (openCounts[pkg] ?: 0) + 1
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = activeStarts.remove(pkg)
                    if (start != null && event.timeStamp > start) {
                        durations[pkg] = (durations[pkg] ?: 0L) + (event.timeStamp - start)
                    }
                }
            }
        }

        // Close any currently foregrounded app at nowMillis
        activeStarts.forEach { (pkg, start) ->
            if (nowMillis > start) {
                durations[pkg] = (durations[pkg] ?: 0L) + (nowMillis - start)
            }
        }

        val customCategories = LocktfinPreferences.state.value.customAppCategories
        val summaries = durations.entries
            .filter { (pkg, ms) -> ms >= 15_000L && pkg != context.packageName }
            .map { (pkg, ms) ->
                val label = resolveAppLabel(pm, pkg)
                val cat = customCategories[pkg] ?: inferCategory(pkg)
                AppUsageSummary(
                    packageName = pkg,
                    appName = label,
                    foregroundMillis = ms,
                    openCount = openCounts[pkg] ?: 1,
                    category = cat
                )
            }
            .sortedByDescending { it.foregroundMillis }

        val distractingMins = summaries
            .filter { it.category == AppCategory.DISTRACTING }
            .sumOf { it.foregroundMillis } / 60_000L

        LocktfinPreferences.update(context) {
            it.copy(todayDistractingMinutes = distractingMins.toInt())
        }

        return summaries
    }

    fun listLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val name = info.loadLabel(pm)?.toString() ?: pkg
                InstalledAppInfo(packageName = pkg, appName = name)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase() }
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String): String {
        return runCatching {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString()
        }.getOrDefault(packageName)
    }

    private fun inferCategory(packageName: String): AppCategory {
        return when {
            packageName in defaultDistractingPackages -> AppCategory.DISTRACTING
            packageName in defaultProductivePackages -> AppCategory.PRODUCTIVE
            else -> AppCategory.NEUTRAL
        }
    }
}
