package com.vipul.locktfin.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vipul.locktfin.data.BrowserChoice
import com.vipul.locktfin.data.LectureBookmark
import com.vipul.locktfin.data.LocktfinState
import com.vipul.locktfin.util.BrowserLaunchResult
import com.vipul.locktfin.util.ContentSafetyFilter
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LecturesScreen(
    state: LocktfinState,
    lastLaunchResult: BrowserLaunchResult?,
    onOpenInBrave: (String) -> Unit,
    onSelectBrowser: (BrowserChoice) -> Unit,
    onLectureWatched: (String, String) -> Unit,
    onSaveLecture: (String, String, String) -> Unit,
    onDeleteSavedLecture: (String) -> Unit,
    onBlockedNavigation: () -> Unit,
    onOpenGoogleLogin: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var searchOrUrlInput by remember { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf("https://m.youtube.com") }
    var currentTitle by remember { mutableStateOf("YouTube Study Feed") }
    var blockedNotice by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val filteredSaved = remember(state.savedLectures, searchOrUrlInput) {
        if (searchOrUrlInput.isBlank()) state.savedLectures
        else state.savedLectures.filter {
            it.title.contains(searchOrUrlInput, ignoreCase = true) ||
                it.url.contains(searchOrUrlInput, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Creative Brave-mode focus & study-only Google account banner
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, colors.primary)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = colors.primary
                        )
                        Text(
                            text = "Brave-Mode Study YouTube",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Powered with Brave-mode focus — zero ad interruptions, pure deep learning. Pro tip: Sign in with a fresh study-only Google account so your YouTube feed recommends 100% educational videos!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val ytLogin = "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com"
                                currentUrl = ytLogin
                                webViewRef?.loadUrl(ytLogin)
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                        ) {
                            Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("YouTube Sign In")
                        }
                        OutlinedButton(
                            onClick = {
                                onSelectBrowser(BrowserChoice.BRAVE)
                                onOpenInBrave(currentUrl)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Open in Brave")
                        }
                    }
                    if (state.studentProfile == null) {
                        OutlinedButton(
                            onClick = onOpenGoogleLogin,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Link Study Google Account to Locktfin Profile")
                        }
                    } else {
                        Text(
                            text = "Study Account: ${state.studentProfile.email}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.secondary
                        )
                    }
                    if (lastLaunchResult != null) {
                        Text(
                            text = if (lastLaunchResult.success) {
                                "Opened in ${lastLaunchResult.launchedBrowserLabel}" +
                                    if (lastLaunchResult.fallbackUsed) " (fallback)" else ""
                            } else {
                                "No compatible external browser found."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.secondary
                        )
                    }
                }
            }
        }

        // Quick Search & Save Lecture to App bar
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceVariant,
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Search & Save Lecture to App",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedTextField(
                        value = searchOrUrlInput,
                        onValueChange = { searchOrUrlInput = it },
                        placeholder = { Text("Search topic (e.g. Calculus) or paste YouTube URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val target = ContentSafetyFilter.buildLectureSearchOrDirectUrl(searchOrUrlInput)
                                val check = ContentSafetyFilter.evaluateUrl(
                                    rawUrl = target,
                                    adultBlockerEnabled = state.adultContentBlockerEnabled,
                                    shortsBlockerEnabled = state.shortsConfig.masterEnabled,
                                    educationalOnlyEnabled = state.educationalOnlyFilterEnabled
                                )
                                if (check.blocked) {
                                    blockedNotice = check.reason
                                    onBlockedNavigation()
                                } else {
                                    blockedNotice = null
                                    currentUrl = target
                                    webViewRef?.loadUrl(target)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.secondary)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Search YouTube")
                        }
                        Button(
                            onClick = {
                                val urlToSave = if (searchOrUrlInput.contains("http") || searchOrUrlInput.contains("youtu")) {
                                    ContentSafetyFilter.buildLectureSearchOrDirectUrl(searchOrUrlInput)
                                } else currentUrl
                                val titleToSave = if (searchOrUrlInput.isNotBlank() && !searchOrUrlInput.contains("http")) {
                                    searchOrUrlInput.trim()
                                } else currentTitle
                                onSaveLecture(titleToSave, urlToSave, "Saved from Locktfin Lectures")
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Save to App")
                        }
                    }
                    if (blockedNotice != null) {
                        Text(
                            text = blockedNotice!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.error
                        )
                    }
                }
            }
        }

        // Ad-Blocked, Shorts-Filtered Embedded YouTube Lectures Player
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentTitle.take(44),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                currentUrl = "https://m.youtube.com"
                                webViewRef?.loadUrl("https://m.youtube.com")
                            }
                        ) {
                            Text("Home")
                        }
                    }

                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                CookieManager.getInstance().setAcceptCookie(true)
                                webViewClient = object : WebViewClient() {
                                    override fun shouldInterceptRequest(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): WebResourceResponse? {
                                        val reqUrl = request?.url?.toString() ?: return null
                                        if (ContentSafetyFilter.isAdRequestHost(reqUrl)) {
                                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                        }
                                        return super.shouldInterceptRequest(view, request)
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val target = request?.url?.toString() ?: return false
                                        val decision = ContentSafetyFilter.evaluateUrl(
                                            rawUrl = target,
                                            adultBlockerEnabled = state.adultContentBlockerEnabled,
                                            shortsBlockerEnabled = state.shortsConfig.masterEnabled,
                                            educationalOnlyEnabled = state.educationalOnlyFilterEnabled
                                        )
                                        if (decision.blocked) {
                                            blockedNotice = decision.reason
                                            onBlockedNavigation()
                                            return true
                                        }
                                        currentUrl = target
                                        return false
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        val loadedUrl = url ?: return
                                        currentUrl = loadedUrl
                                        val title = view?.title?.removeSuffix(" - YouTube")?.trim().orEmpty()
                                        if (title.isNotBlank()) currentTitle = title

                                        // Strip YouTube Shorts shelves & ad overlays via Brave-style DOM filter
                                        view?.evaluateJavascript(
                                            """
                                            (function(){
                                              var st = document.getElementById('locktfin-style');
                                              if(!st){
                                                st = document.createElement('style');
                                                st.id = 'locktfin-style';
                                                st.innerHTML = 'ytm-reel-shelf-renderer, ytm-pivot-bar-item-renderer a[href*="/shorts"], ytd-reel-shelf-renderer, [href*="/shorts/"], .ytp-ad-module, .ad-showing .video-ads { display: none !important; }';
                                                document.head.appendChild(st);
                                              }
                                            })();
                                            """.trimIndent(),
                                            null
                                        )

                                        if (ContentSafetyFilter.isWatchableLectureUrl(loadedUrl)) {
                                            onLectureWatched(title.ifBlank { "YouTube Lecture" }, loadedUrl)
                                        }
                                    }
                                }
                                webViewRef = this
                                loadUrl(currentUrl)
                            }
                        }
                    )
                }
            }
        }

        // Saved Lectures Section
        item {
            Text(
                text = "Saved Lectures (${filteredSaved.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (filteredSaved.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Text(
                        text = "No matching saved lectures. Search above or tap Save to App while watching a lecture.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredSaved, key = { it.id }) { lecture ->
                LectureRowCard(
                    lecture = lecture,
                    isSaved = true,
                    onPlay = {
                        currentUrl = lecture.url
                        currentTitle = lecture.title
                        webViewRef?.loadUrl(lecture.url)
                    },
                    onOpenBrave = { onOpenInBrave(lecture.url) },
                    onSaveOrDelete = { onDeleteSavedLecture(lecture.id) }
                )
            }
        }

        // Auto-Tracked Watched Lectures Section
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Auto-Tracked Watched Lectures (${state.watchedLectures.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        if (state.watchedLectures.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Text(
                        text = "Lectures you watch in the YouTube study player above appear here automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(state.watchedLectures, key = { it.id }) { watched ->
                LectureRowCard(
                    lecture = watched,
                    isSaved = false,
                    onPlay = {
                        currentUrl = watched.url
                        currentTitle = watched.title
                        webViewRef?.loadUrl(watched.url)
                    },
                    onOpenBrave = { onOpenInBrave(watched.url) },
                    onSaveOrDelete = { onSaveLecture(watched.title, watched.url, "Saved from watched history") }
                )
            }
        }
    }
}

@Composable
private fun LectureRowCard(
    lecture: LectureBookmark,
    isSaved: Boolean,
    onPlay: () -> Unit,
    onOpenBrave: () -> Unit,
    onSaveOrDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val timeLabel = remember(lecture.timestampMillis) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(lecture.timestampMillis))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(lecture.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "$timeLabel · ${lecture.url}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(onClick = onSaveOrDelete) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Delete else Icons.Default.BookmarkAdd,
                        contentDescription = if (isSaved) "Remove lecture" else "Save to App",
                        tint = if (isSaved) colors.onSurfaceVariant else colors.primary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPlay,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Watch Here")
                }
                OutlinedButton(
                    onClick = onOpenBrave,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Brave")
                }
            }
        }
    }
}
