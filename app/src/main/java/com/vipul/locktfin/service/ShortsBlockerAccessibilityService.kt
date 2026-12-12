package com.vipul.locktfin.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.vipul.locktfin.data.LocktfinPreferences
import com.vipul.locktfin.ui.FrictionOverlayActivity
import com.vipul.locktfin.util.ContentSafetyFilter
import java.util.ArrayDeque

/**
 * Surgical Shorts/Reels blocker, Browser Adult & Educational-Only URL guard, and App Blocker.
 * Uses bounded BFS view-ID inspection so DMs, Search, and normal YouTube Lectures stay usable.
 */
class ShortsBlockerAccessibilityService : AccessibilityService() {

    private var lastBackActionMillis = 0L
    private var lastOverlayLaunchMillis = 0L
    private var lastEvaluatedPackage = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        LocktfinPreferences.init(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        LocktfinPreferences.init(this)
        val state = LocktfinPreferences.state.value
        val root = rootInActiveWindow ?: return

        // 1. Browser Adult Website & Educational-Only URL Guard (works across Brave, Chrome, Firefox, Edge, Samsung Internet)
        if (pkg in BROWSER_PACKAGES && (state.adultContentBlockerEnabled || state.educationalOnlyFilterEnabled || state.shortsConfig.masterEnabled)) {
            if (isUnsafeBrowserUrlVisible(root, state.adultContentBlockerEnabled, state.shortsConfig.masterEnabled, state.educationalOnlyFilterEnabled)) {
                val now = System.currentTimeMillis()
                if (now - lastBackActionMillis > BACK_DEBOUNCE_MS) {
                    lastBackActionMillis = now
                    LocktfinPreferences.incrementShortsBlocked(this)
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
                return
            }
        }

        // 2. Surgical Short-Form Video Blocker (works whenever toggled ON, even outside active timer)
        if (state.shortsConfig.masterEnabled) {
            val shouldBlockShort = when (pkg) {
                PKG_YOUTUBE -> state.shortsConfig.youtubeShorts && isYouTubeShortsActive(root)
                PKG_INSTAGRAM -> state.shortsConfig.instagramReels && isInstagramReelsActive(root)
                PKG_SNAPCHAT -> state.shortsConfig.snapchatSpotlight && isSnapchatSpotlightActive(root)
                PKG_FACEBOOK, PKG_FACEBOOK_LITE -> state.shortsConfig.facebookReels && isFacebookReelsActive(root)
                else -> false
            }

            if (shouldBlockShort) {
                val now = System.currentTimeMillis()
                if (now - lastBackActionMillis > BACK_DEBOUNCE_MS) {
                    lastBackActionMillis = now
                    LocktfinPreferences.incrementShortsBlocked(this)
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
                return
            }
        }

        // 3. App Blocker & Progressive Friction on Window State Change
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg != lastEvaluatedPackage) {
            lastEvaluatedPackage = pkg
            val rule = state.blockedApps.firstOrNull { it.packageName == pkg } ?: return
            if (LocktfinPreferences.isAppCurrentlyBlocked(rule, state)) {
                val now = System.currentTimeMillis()
                if (now - lastOverlayLaunchMillis > OVERLAY_DEBOUNCE_MS) {
                    lastOverlayLaunchMillis = now
                    val attempt = if (rule.progressiveFrictionEnabled) {
                        LocktfinPreferences.incrementAppAttempt(this, pkg)
                    } else 1
                    val hardBlocked = !rule.progressiveFrictionEnabled

                    val overlayIntent = Intent(this, FrictionOverlayActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                        putExtra(FrictionOverlayActivity.EXTRA_PACKAGE_NAME, rule.packageName)
                        putExtra(FrictionOverlayActivity.EXTRA_APP_NAME, rule.appName)
                        putExtra(FrictionOverlayActivity.EXTRA_ATTEMPT_COUNT, attempt)
                        putExtra(FrictionOverlayActivity.EXTRA_HARD_BLOCKED, hardBlocked)
                    }
                    startActivity(overlayIntent)
                }
            }
        }
    }

    private fun isUnsafeBrowserUrlVisible(
        root: AccessibilityNodeInfo,
        adultBlockerEnabled: Boolean,
        shortsBlockerEnabled: Boolean,
        educationalOnlyEnabled: Boolean
    ): Boolean {
        return bfsMatch(root, maxNodes = 80) { node ->
            val viewId = node.viewIdResourceName ?: ""
            val isAddressBar = viewId.contains("url_bar") ||
                viewId.contains("location_bar") ||
                viewId.contains("url_field") ||
                viewId.contains("address_bar")
            if (!isAddressBar || node.isFocused) return@bfsMatch false
            val text = node.text?.toString() ?: return@bfsMatch false
            ContentSafetyFilter.evaluateBrowserBarText(
                rawText = text,
                adultBlockerEnabled = adultBlockerEnabled,
                shortsBlockerEnabled = shortsBlockerEnabled,
                educationalOnlyEnabled = educationalOnlyEnabled
            ).blocked
        }
    }

    private fun isYouTubeShortsActive(root: AccessibilityNodeInfo): Boolean {
        val safeIds = setOf(
            "com.google.android.youtube:id/search_edit_text",
            "com.google.android.youtube:id/watch_player",
            "com.google.android.youtube:id/next_gen_watch_layout"
        )
        val shortsPlayerIds = setOf(
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_watch_fragment_root",
            "com.google.android.youtube:id/shorts_player_view",
            "com.google.android.youtube:id/reel_player_overlay"
        )
        var sawSafe = false
        var sawShorts = false
        bfsInspect(root, maxNodes = 160) { node ->
            val viewId = node.viewIdResourceName ?: ""
            if (viewId in safeIds) sawSafe = true
            if (viewId in shortsPlayerIds && node.isVisibleToUser) sawShorts = true
        }
        return sawShorts && !sawSafe
    }

    private fun isInstagramReelsActive(root: AccessibilityNodeInfo): Boolean {
        val safeDmOrSearchIds = setOf(
            "com.instagram.android:id/direct_inbox_list",
            "com.instagram.android:id/direct_thread_recycler_view",
            "com.instagram.android:id/row_thread_composer_edittext",
            "com.instagram.android:id/action_bar_search_edit_text"
        )
        val reelsIds = setOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_video_container",
            "com.instagram.android:id/reel_viewer_root",
            "com.instagram.android:id/clips_author_info_container"
        )
        var sawSafe = false
        var sawReels = false
        bfsInspect(root, maxNodes = 160) { node ->
            val viewId = node.viewIdResourceName ?: ""
            if (viewId in safeDmOrSearchIds && node.isVisibleToUser) sawSafe = true
            if (viewId in reelsIds && node.isVisibleToUser) sawReels = true
        }
        return sawReels && !sawSafe
    }

    private fun isSnapchatSpotlightActive(root: AccessibilityNodeInfo): Boolean {
        val safeChatIds = setOf(
            "com.snapchat.android:id/chat_input_text_field",
            "com.snapchat.android:id/feed_recycler_view"
        )
        val spotlightIds = setOf(
            "com.snapchat.android:id/spotlight_feed_container",
            "com.snapchat.android:id/spotlight_player_view",
            "com.snapchat.android:id/spotlight_chrome_container"
        )
        var sawSafe = false
        var sawSpotlight = false
        bfsInspect(root, maxNodes = 150) { node ->
            val viewId = node.viewIdResourceName ?: ""
            if (viewId in safeChatIds && node.isVisibleToUser) sawSafe = true
            if (viewId in spotlightIds && node.isVisibleToUser) sawSpotlight = true
        }
        return sawSpotlight && !sawSafe
    }

    private fun isFacebookReelsActive(root: AccessibilityNodeInfo): Boolean {
        val reelsIds = setOf(
            "com.facebook.katana:id/reels_viewer_container",
            "com.facebook.katana:id/fb_reels_player",
            "com.facebook.katana:id/short_form_video_player_container",
            "com.facebook.lite:id/reels_viewer_container"
        )
        return bfsMatch(root, maxNodes = 150) { node ->
            val viewId = node.viewIdResourceName ?: ""
            viewId in reelsIds && node.isVisibleToUser
        }
    }

    private fun bfsMatch(
        root: AccessibilityNodeInfo,
        maxNodes: Int,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        var matched = false
        bfsInspect(root, maxNodes) { node ->
            if (!matched && predicate(node)) {
                matched = true
            }
        }
        return matched
    }

    private fun bfsInspect(
        root: AccessibilityNodeInfo,
        maxNodes: Int,
        visitor: (AccessibilityNodeInfo) -> Unit
    ) {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < maxNodes) {
            val current = queue.removeFirst()
            visited++
            visitor(current)
            val count = current.childCount
            for (i in 0 until count) {
                current.getChild(i)?.let { queue.addLast(it) }
            }
        }
    }

    override fun onInterrupt() {
        // Required override
    }

    companion object {
        private const val BACK_DEBOUNCE_MS = 650L
        private const val OVERLAY_DEBOUNCE_MS = 1200L

        private const val PKG_YOUTUBE = "com.google.android.youtube"
        private const val PKG_INSTAGRAM = "com.instagram.android"
        private const val PKG_SNAPCHAT = "com.snapchat.android"
        private const val PKG_FACEBOOK = "com.facebook.katana"
        private const val PKG_FACEBOOK_LITE = "com.facebook.lite"

        private val BROWSER_PACKAGES = setOf(
            "com.brave.browser",
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.microsoft.emmx",
            "com.sec.android.app.sbrowser"
        )
    }
}
