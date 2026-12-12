package com.vipul.locktfin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipul.locktfin.data.LocktfinState
import com.vipul.locktfin.ui.PermissionHealth

@Composable
fun StudentProfileScreen(
    state: LocktfinState,
    permissions: PermissionHealth,
    onPickGoogleAccount: () -> Unit,
    onManualSignIn: (String, String?) -> Unit,
    onSignOut: () -> Unit,
    onOpenLecture: (String) -> Unit,
    onReopenOnboarding: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var showEmailDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Student Account Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceVariant,
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.studentProfile?.displayName ?: "Student Profile",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = state.studentProfile?.email ?: "Not signed in · Local study stats active",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    if (state.studentProfile == null) {
                        Button(
                            onClick = onPickGoogleAccount,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                        ) {
                            Text("Sign In with Google Email")
                        }
                        OutlinedButton(
                            onClick = { showEmailDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Enter Study Gmail Manually")
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onPickGoogleAccount,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Switch Account")
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Sign Out")
                            }
                        }
                    }
                }
            }
        }

        // Personal Focus Metrics
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Personal Focus Stats", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ProfileStatTile("Current Streak", "${state.dailyFocusStreak}d", Modifier.weight(1f))
                        ProfileStatTile("Best Streak", "${state.bestStreak}d", Modifier.weight(1f))
                        ProfileStatTile("Total Focus", "${state.totalFocusMinutesAllTime}m", Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ProfileStatTile("Detox Score", "${state.computeDopamineDetoxScore()}/100", Modifier.weight(1f))
                        ProfileStatTile("Freezes Left", "${state.remainingStreakFreezes}/3", Modifier.weight(1f))
                        ProfileStatTile("Blocked", "${state.totalDistractionsBlockedAllTime}", Modifier.weight(1f))
                    }
                }
            }
        }

        // Streak History
        item {
            Text(
                text = "Daily Streak History (${state.streakHistory.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (state.streakHistory.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Text(
                        text = "Complete 10+ minutes in Timer or Stopwatch to record your first daily streak entry.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(state.streakHistory, key = { it.epochDay }) { record ->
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
                        Column {
                            Text(record.dateLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = "${record.minutesFocused} mins focused",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (record.streakEarned) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                Text("+1 Streak", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                            }
                        }
                    }
                }
            }
        }

        // Saved Lectures Snapshot
        item {
            Text(
                text = "Your Saved Lectures (${state.savedLectures.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(state.savedLectures.take(8), key = { "prof_${it.id}" }) { lecture ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceVariant,
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Bookmark, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Text(lecture.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    }
                    OutlinedButton(onClick = { onOpenLecture(lecture.url) }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Open")
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onReopenOnboarding,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (permissions.accessibilityEnabled && permissions.usageStatsEnabled) {
                        "View Permission Onboarding Guide"
                    } else {
                        "Open Permission Setup Wizard"
                    }
                )
            }
        }
    }

    if (showEmailDialog) {
        var emailInput by remember { mutableStateOf("") }
        var nameInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEmailDialog = false },
            title = { Text("Student Study Login") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Sign in with a study-focused Google email to personalize your Locktfin profile locally.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Google Email (e.g. name.study@gmail.com)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name (optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onManualSignIn(emailInput, nameInput.ifBlank { null })
                        showEmailDialog = false
                    },
                    enabled = emailInput.contains("@") && emailInput.trim().length >= 5
                ) {
                    Text("Sign In")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmailDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProfileStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.padding(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
    }
}
