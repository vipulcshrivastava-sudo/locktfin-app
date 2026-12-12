package com.vipul.locktfin.util

import android.net.Uri
import java.net.URLEncoder

data class UrlFilterDecision(
    val blocked: Boolean,
    val category: String,
    val reason: String
)

object ContentSafetyFilter {

    private val ADULT_DOMAINS = setOf(
        "pornhub.com",
        "xvideos.com",
        "xnxx.com",
        "xhamster.com",
        "redtube.com",
        "youporn.com",
        "tube8.com",
        "spankbang.com",
        "onlyfans.com",
        "chaturbate.com",
        "stripchat.com",
        "cam4.com",
        "brazzers.com",
        "bangbros.com",
        "realitykings.com",
        "naughtyamerica.com",
        "rule34.xxx",
        "e621.net",
        "nhentai.net",
        "hanime.tv",
        "hentaihaven.xxx",
        "eporner.com",
        "beeg.com",
        "motherless.com",
        "fapello.com"
    )

    private val ADULT_URL_TOKENS = setOf(
        "porn",
        "pornhub",
        "xvideos",
        "xnxx",
        "xhamster",
        "hentai",
        "nsfw",
        "redtube",
        "youporn",
        "onlyfans",
        "chaturbate",
        "camgirl",
        "xxxvideos",
        "sexvideo",
        "nudevideo"
    )

    private val AD_TRACKER_HOSTS = setOf(
        "doubleclick.net",
        "googleadservices.com",
        "googlesyndication.com",
        "pagead2.googlesyndication.com",
        "adservice.google.com",
        "ads.youtube.com",
        "taboola.com",
        "outbrain.com"
    )

    private val DISTRACTING_NON_STUDY_DOMAINS = setOf(
        "tiktok.com",
        "instagram.com",
        "snapchat.com",
        "facebook.com",
        "twitter.com",
        "x.com",
        "reddit.com",
        "twitch.tv",
        "netflix.com",
        "primevideo.com",
        "hotstar.com"
    )

    private val EDUCATIONAL_WHITELIST_HOSTS = setOf(
        "youtube.com",
        "m.youtube.com",
        "www.youtube.com",
        "youtu.be",
        "accounts.google.com",
        "scholar.google.com",
        "wikipedia.org",
        "en.wikipedia.org",
        "khanacademy.org",
        "coursera.org",
        "edx.org",
        "mit.edu",
        "ocw.mit.edu",
        "arxiv.org",
        "github.com",
        "stackoverflow.com",
        "geeksforgeeks.org",
        "nptel.ac.in",
        "ncert.nic.in",
        "freecodecamp.org"
    )

    fun isAdRequestHost(url: String): Boolean {
        val host = extractHost(url) ?: return false
        return AD_TRACKER_HOSTS.any { ad -> host == ad || host.endsWith(".$ad") }
    }

    fun evaluateUrl(
        rawUrl: String,
        adultBlockerEnabled: Boolean,
        shortsBlockerEnabled: Boolean,
        educationalOnlyEnabled: Boolean
    ): UrlFilterDecision {
        val lower = rawUrl.trim().lowercase()
        if (lower.isEmpty()) {
            return UrlFilterDecision(false, "ALLOW", "Empty URL")
        }

        val host = extractHost(lower)

        if (adultBlockerEnabled) {
            if (host != null && ADULT_DOMAINS.any { d -> host == d || host.endsWith(".$d") }) {
                return UrlFilterDecision(true, "ADULT", "Blocked adult domain: $host")
            }
            val tokens = lower.split('/', '?', '&', '=', '.', '-', '_', ':').filter { it.isNotBlank() }
            if (tokens.any { it in ADULT_URL_TOKENS }) {
                return UrlFilterDecision(true, "ADULT", "Blocked adult keyword in URL")
            }
        }

        if (shortsBlockerEnabled) {
            if (
                lower.contains("/shorts/") ||
                lower.endsWith("/shorts") ||
                lower.contains("youtube.com/shorts") ||
                lower.contains("instagram.com/reels") ||
                lower.contains("facebook.com/reel") ||
                (host != null && (host == "tiktok.com" || host.endsWith(".tiktok.com")))
            ) {
                return UrlFilterDecision(true, "SHORTS", "Blocked short-form distraction URL")
            }
        }

        if (educationalOnlyEnabled && host != null) {
            val isWhitelisted = EDUCATIONAL_WHITELIST_HOSTS.any { allowed ->
                host == allowed || host.endsWith(".$allowed")
            }
            if (!isWhitelisted && DISTRACTING_NON_STUDY_DOMAINS.any { d -> host == d || host.endsWith(".$d") }) {
                return UrlFilterDecision(true, "NON_STUDY", "Blocked non-study platform during Educational Filter: $host")
            }
        }

        return UrlFilterDecision(false, "ALLOW", "Allowed study navigation")
    }

    fun evaluateBrowserBarText(
        rawText: String,
        adultBlockerEnabled: Boolean,
        shortsBlockerEnabled: Boolean,
        educationalOnlyEnabled: Boolean
    ): UrlFilterDecision {
        val clean = rawText.trim().lowercase()
        if (clean.length < 4 || clean.contains(' ')) {
            return UrlFilterDecision(false, "ALLOW", "Not a URL bar entry")
        }
        val normalized = if (clean.startsWith("http://") || clean.startsWith("https://")) clean else "https://$clean"
        return evaluateUrl(normalized, adultBlockerEnabled, shortsBlockerEnabled, educationalOnlyEnabled)
    }

    fun isWatchableLectureUrl(url: String): Boolean {
        val lower = url.lowercase()
        val isYt = lower.contains("youtube.com") || lower.contains("youtu.be")
        return isYt && (lower.contains("/watch?v=") || lower.contains("youtu.be/") || lower.contains("/playlist?list="))
    }

    fun buildLectureSearchOrDirectUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return "https://m.youtube.com"
        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed
        }
        if (lower.contains("youtube.com/") || lower.contains("youtu.be/")) {
            return "https://$trimmed"
        }
        val encoded = URLEncoder.encode("$trimmed lecture", "UTF-8")
        return "https://m.youtube.com/results?search_query=$encoded"
    }

    private fun extractHost(url: String): String? {
        return runCatching {
            val withScheme = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
            Uri.parse(withScheme).host?.lowercase()?.removePrefix("www.")
        }.getOrNull()
    }
}
