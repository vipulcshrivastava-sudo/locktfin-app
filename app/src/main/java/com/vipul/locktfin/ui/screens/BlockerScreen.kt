package com.vipul.locktfin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vipul.locktfin.data.BlockedAppRule
import com.vipul.locktfin.data.InstalledAppInfo
import com.vipul.locktfin.data.LocktfinState
import com.vipul.locktfin.ui.PermissionHealth
import java.util.Locale

@Composable
fun BlockerScreen(
    state: LocktfinState,
    installedApps: List<InstalledAppInfo>,
    permissions: PermissionHealth,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onUpdateShorts: (Boolean?, Boolean?, Boolean?, Boolean?, Boolean?) -> Unit,
    onToggleAdultBlocker: (Boolean) -> Unit,
    onToggleEducationalFilter: (Boolean) -> Unit,
    onToggleBlockedApp: (InstalledAppInfo) -> Unit,
    onUpdateRule: (BlockedAppRule) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var searchQuery by remember { mutableStateOf("") }
    var pendingAppToBlock by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var showPermissionDialog by remember { mutableStateOf(false) }

    val filteredApps = remember(installedApps, searchQuery) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.appName.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    val attemptBlockToggle: (InstalledAppInfo) -> Unit = { app ->
        val alreadyBlocked = state.blockedApps.any { it.packageName == app.packageName }
        if (!alreadyBlocked && !permissions.accessibilityEnabled) {
            pendingAppToBlock = app
            showPermissionDialog = true
        } else {
            onToggleBlockedApp(app)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!permissions.accessibilityEnabled || !permissions.usageStatsEnabled) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceVariant,
                    border = BorderStroke(1.dp, colors.tertiary)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Essential Blocker & Screen Time Permissions",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.tertiary
                        )
                        Text(
                            text = "Locktfin only uses Accessibility (Shorts, Reels, adult sites & app blocking) and Usage Access (daily screen time insights).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        PermissionActionRow(
                            label = "Accessibility Service",
                            granted = permissions.accessibilityEnabled,
                            onGrant = onOpenAccessibilitySettings
                        )
                        PermissionActionRow(
                            label = "Usage Access",
                            granted = permissions.usageStatsEnabled,
                            onGrant = onOpenUsageSettings
                        )
                    }
                }
            }
        }

        // Surgical Shorts, Reels & Adult Website Blocker Section
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reels, Shorts & Adult Site Blocker",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Blocks short-form feeds even outside active timers while keeping DMs & Search usable.",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.shortsConfig.masterEnabled,
                            onCheckedChange = { checked ->
                                if (checked && !permissions.accessibilityEnabled) {
                                    showPermissionDialog = true
                                } else {
                                    onUpdateShorts(checked, null, null, null, null)
                                }
                            }
                        )
                    }

                    HorizontalDivider(color = colors.outline)

                    ShortsToggleRow(
                        title = "YouTube Shorts",
                        subtitle = "com.google.android.youtube · Preserves Lectures & Search",
                        checked = state.shortsConfig.youtubeShorts && state.shortsConfig.masterEnabled,
                        enabled = state.shortsConfig.masterEnabled,
                        onCheckedChange = { onUpdateShorts(null, it, null, null, null) }
                    )
                    ShortsToggleRow(
                        title = "Instagram Reels",
                        subtitle = "com.instagram.android · Preserves Direct Messages",
                        checked = state.shortsConfig.instagramReels && state.shortsConfig.masterEnabled,
                        enabled = state.shortsConfig.masterEnabled,
                        onCheckedChange = { onUpdateShorts(null, null, it, null, null) }
                    )
                    ShortsToggleRow(
                        title = "Snapchat Spotlight",
                        subtitle = "com.snapchat.android · Preserves Chat & Camera",
                        checked = state.shortsConfig.snapchatSpotlight && state.shortsConfig.masterEnabled,
                        enabled = state.shortsConfig.masterEnabled,
                        onCheckedChange = { onUpdateShorts(null, null, null, it, null) }
                    )
                    ShortsToggleRow(
                        title = "Facebook Reels",
                        subtitle = "com.facebook.katana · Blocks short-form reel viewer",
                        checked = state.shortsConfig.facebookReels && state.shortsConfig.masterEnabled,
                        enabled = state.shortsConfig.masterEnabled,
                        onCheckedChange = { onUpdateShorts(null, null, null, null, it) }
                    )

                    HorizontalDivider(color = colors.outline)

                    ShortsToggleRow(
                        title = "Adult Website & Keyword Blocker",
                        subtitle = "Blocks explicit adult domains in browsers & in-app Lectures",
                        checked = state.adultContentBlockerEnabled,
                        enabled = true,
                        onCheckedChange = onToggleAdultBlocker
                    )
                    ShortsToggleRow(
                        title = "Educational-Only Study Filter",
                        subtitle = "Blocks non-study entertainment & social feeds during study",
                        checked = state.educationalOnlyFilterEnabled,
                        enabled = true,
                        onCheckedChange = onToggleEducationalFilter
                    )
                }
            }
        }

        // Progressive Friction & App Blocker Rules
        if (state.blockedApps.isNotEmpty()) {
            item {
                Text(
                    text = "Active App Rules (${state.blockedApps.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(state.blockedApps, key = { "rule_${it.packageName}" }) { rule ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceVariant,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.appName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Attempts today: ${state.dailyAppAttempts[rule.packageName] ?: 0}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = true,
                                onCheckedChange = {
                                    onToggleBlockedApp(InstalledAppInfo(rule.packageName, rule.appName))
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Progressive Friction (5s -> 15s -> 30s + Intention)",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = rule.progressiveFrictionEnabled,
                                onCheckedChange = {
                                    onUpdateRule(rule.copy(progressiveFrictionEnabled = it))
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val scheduleText = String.format(
                                Locale.US,
                                "Schedule (%02d:%02d–%02d:%02d)",
                                rule.scheduleStartHour,
                                rule.scheduleStartMinute,
                                rule.scheduleEndHour,
                                rule.scheduleEndMinute
                            )
                            Text(
                                text = scheduleText,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                            Switch(
                                checked = rule.scheduleEnabled,
                                onCheckedChange = {
                                    onUpdateRule(rule.copy(scheduleEnabled = it))
                                }
                            )
                        }
                    }
                }
            }
        }

        // Installed Apps Picker
        item {
            Text(
                text = "Select Installed Apps to Guard",
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )
        }

        items(filteredApps.take(60), key = { "installed_${it.packageName}" }) { app ->
            val isBlocked = state.blockedApps.any { it.packageName == app.packageName }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.appName, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            app.packageName,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isBlocked,
                        onCheckedChange = { attemptBlockToggle(app) }
                    )
                }
            }
        }
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = {
                showPermissionDialog = false
                pendingAppToBlock = null
            },
            title = { Text("Enable Accessibility Blocker") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Turn on Locktfin Accessibility Service to block ${pendingAppToBlock?.appName ?: "Shorts, Reels, and distracting apps"}.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    PermissionActionRow(
                        label = "Accessibility Service",
                        granted = permissions.accessibilityEnabled,
                        onGrant = onOpenAccessibilitySettings
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingAppToBlock?.let { onToggleBlockedApp(it) }
                        pendingAppToBlock = null
                        showPermissionDialog = false
                    }
                ) {
                    Text("Save Rule")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingAppToBlock = null
                        showPermissionDialog = false
                    }
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun PermissionActionRow(
    label: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (granted) "Granted" else "Permission needed",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) colors.primary else colors.tertiary
            )
        }
        if (!granted) {
            Button(
                onClick = onGrant,
                colors = ButtonDefaults.buttonColors(containerColor = colors.tertiary)
            ) {
                Text("Grant")
            }
        }
    }
}

@Composable
private fun ShortsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}
