package com.vipul.locktfin.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipul.locktfin.data.AmbientSoundMode
import com.vipul.locktfin.data.LocktfinState
import com.vipul.locktfin.data.MotivationalFactCard
import com.vipul.locktfin.data.PomodoroPhase
import com.vipul.locktfin.data.PomodoroPreset
import com.vipul.locktfin.data.SimpleTimerDirection
import com.vipul.locktfin.service.PomodoroRuntimeState
import com.vipul.locktfin.ui.StartReminderPopupState
import com.vipul.locktfin.ui.StreakCelebrationPopupState
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: LocktfinState,
    runtime: PomodoroRuntimeState,
    blockerReady: Boolean,
    activeMotivationalCard: MotivationalFactCard?,
    startReminderPopup: StartReminderPopupState?,
    celebrationPopup: StreakCelebrationPopupState?,
    blockerGateDialogVisible: Boolean,
    onSelectPreset: (PomodoroPreset) -> Unit,
    onUpdateCustom: (Int, Int) -> Unit,
    onUpdateSimpleTimer: (SimpleTimerDirection, Int) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onCompleteNow: () -> Unit,
    onSelectAmbient: (AmbientSoundMode) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onDismissStartReminder: () -> Unit,
    onDismissCelebration: () -> Unit,
    onDismissBlockerGate: () -> Unit,
    onEnableBlockerSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val detoxScore = state.computeDopamineDetoxScore()
    val scoreColor = when {
        detoxScore >= 75 -> colors.primary
        detoxScore >= 50 -> colors.tertiary
        else -> colors.onBackground
    }

    LaunchedEffect(startReminderPopup) {
        if (startReminderPopup != null) {
            delay(7000L)
            onDismissStartReminder()
        }
    }

    val isStopwatch = state.preset == PomodoroPreset.SIMPLE_TIMER &&
        state.simpleTimerDirection == SimpleTimerDirection.STOPWATCH

    val displaySeconds = if (isStopwatch) runtime.elapsedStopwatchSeconds else runtime.remainingSeconds
    val progress = when {
        isStopwatch -> ((runtime.elapsedStopwatchSeconds % 60) / 60f).coerceIn(0.05f, 1f)
        runtime.totalPhaseSeconds > 0 -> runtime.remainingSeconds.toFloat() / runtime.totalPhaseSeconds.toFloat()
        else -> 1f
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Dopamine Detox Score & Daily Streak Card (zero static rule text)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceVariant,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Dopamine Detox Score",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                                Text(
                                    text = "$detoxScore / 100",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = scoreColor
                                )
                                Text(
                                    text = "${state.dailyFocusMinutes}m focused today · ${state.todayShortsBlocked} shorts blocked",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Daily Streak",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                                Text(
                                    text = "${state.dailyFocusStreak}d",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.secondary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AcUnit,
                                        contentDescription = null,
                                        tint = colors.secondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${state.remainingStreakFreezes}/3 freezes",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active Motivational & Compounding Fact Banner shown when starting Timer / Stopwatch
            if (activeMotivationalCard != null && runtime.isRunning) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = activeMotivationalCard.category,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = activeMotivationalCard.quote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface
                            )
                        }
                    }
                }
            }

            // Pomodoro & Simple Study Timer Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (!blockerReady) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.tertiary.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, colors.tertiary.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Reels/Shorts Blocker OFF — enable to unlock Start",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.tertiary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onEnableBlockerSettings) {
                                        Text("Turn On")
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PomodoroPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = state.preset == preset,
                                    onClick = { onSelectPreset(preset) },
                                    label = { Text(preset.label) },
                                    modifier = Modifier.weight(1f),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.primaryContainer,
                                        selectedLabelColor = colors.primary
                                    )
                                )
                            }
                        }

                        if (state.preset == PomodoroPreset.CUSTOM) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Focus: ${state.customFocusMinutes}m · Break: ${state.customBreakMinutes}m",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                                Slider(
                                    value = state.customFocusMinutes.toFloat(),
                                    onValueChange = {
                                        onUpdateCustom(it.toInt(), state.customBreakMinutes)
                                    },
                                    valueRange = 5f..120f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = colors.primary,
                                        activeTrackColor = colors.primary
                                    )
                                )
                            }
                        }

                        if (state.preset == PomodoroPreset.SIMPLE_TIMER) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SimpleTimerDirection.entries.forEach { dir ->
                                        FilterChip(
                                            selected = state.simpleTimerDirection == dir,
                                            onClick = { onUpdateSimpleTimer(dir, state.simpleTimerMinutes) },
                                            label = { Text(dir.label) },
                                            modifier = Modifier.weight(1f),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = colors.primaryContainer,
                                                selectedLabelColor = colors.primary
                                            )
                                        )
                                    }
                                }
                                if (state.simpleTimerDirection == SimpleTimerDirection.COUNTDOWN) {
                                    Text(
                                        text = "Simple Countdown: ${state.simpleTimerMinutes} mins (no break cycles)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                    Slider(
                                        value = state.simpleTimerMinutes.toFloat(),
                                        onValueChange = {
                                            onUpdateSimpleTimer(state.simpleTimerDirection, it.toInt())
                                        },
                                        valueRange = 5f..120f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = colors.primary,
                                            activeTrackColor = colors.primary
                                        )
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.size(204.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val ringColor = if (runtime.phase == PomodoroPhase.FOCUS) colors.primary else colors.secondary
                            val trackColor = colors.outline
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 14f, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    style = Stroke(width = 14f, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = when {
                                        isStopwatch -> "STUDY STOPWATCH"
                                        state.preset == PomodoroPreset.SIMPLE_TIMER -> "SIMPLE TIMER"
                                        runtime.phase == PomodoroPhase.FOCUS -> "DEEP FOCUS"
                                        else -> "REST BREAK"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                                val mins = displaySeconds / 60
                                val secs = displaySeconds % 60
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d", mins, secs),
                                    style = MaterialTheme.typography.displayLarge,
                                    color = colors.onBackground
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onToggleTimer,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                            ) {
                                Icon(
                                    imageVector = if (runtime.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (runtime.isRunning) "Pause" else "Start")
                            }

                            OutlinedButton(
                                onClick = onResetTimer,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reset Timer")
                            }

                            OutlinedButton(
                                onClick = onCompleteNow,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "Complete Session")
                            }
                        }
                    }
                }
            }

            // Deep Focus Soundscapes (Clean student-friendly copy + all 10 offline modes)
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.VolumeUp, contentDescription = null, tint = colors.primary)
                            Column {
                                Text(
                                    text = "Deep Focus Soundscapes",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Calming offline sounds to block out noise & lock in",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AmbientSoundMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.ambientSoundMode == mode,
                                    onClick = { onSelectAmbient(mode) },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.primaryContainer,
                                        selectedLabelColor = colors.primary
                                    )
                                )
                            }
                        }

                        if (state.ambientSoundMode != AmbientSoundMode.OFF) {
                            HorizontalDivider(color = colors.outline)
                            Text(
                                text = "${state.ambientSoundMode.label}: ${state.ambientSoundMode.subtitle} · Volume ${(state.ambientVolume * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                            Slider(
                                value = state.ambientVolume,
                                onValueChange = onVolumeChange,
                                valueRange = 0.05f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.primary,
                                    activeTrackColor = colors.primary
                                )
                            )
                        }
                    }
                }
            }
        }

        // Popup 1 (On Timer / Stopwatch Start): Reminder + Compounding Fact
        AnimatedVisibility(
            visible = startReminderPopup != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(16.dp)
        ) {
            startReminderPopup?.let { popup ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceVariant,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, colors.primary)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Complete 10 mins of focus today (before 12:00 AM) to earn +1 Streak! (Freezes left: ${popup.freezesLeft}/3)",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissStartReminder, modifier = Modifier.size(26.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss reminder",
                                    tint = colors.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = popup.card.quote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurface
                        )
                    }
                }
            }
        }

        // Popup 2 (On 10m Cross / Timer Complete): Celebratory streak dialog
        celebrationPopup?.let { popup ->
            val headline = when {
                popup.unlockedNewStreakToday -> "🔥 ${popup.streakCount} Day Streak Unlocked!"
                popup.streakCount > 0 -> "🔥 ${popup.streakCount} Day Streak Active!"
                else -> "Focus Session Complete!"
            }
            AlertDialog(
                onDismissRequest = onDismissCelebration,
                title = {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primary
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "${popup.dailyFocusMinutes} mins focused today · ${state.remainingStreakFreezes}/3 freezes left",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "\"${popup.quote}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = colors.onSurface,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onDismissCelebration,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                    ) {
                        Text("Keep Locking In")
                    }
                }
            )
        }

        // Blocker Gate Dialog when trying to Start Timer / Stopwatch without Accessibility Blocker enabled
        if (blockerGateDialogVisible) {
            AlertDialog(
                onDismissRequest = onDismissBlockerGate,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = colors.tertiary
                    )
                },
                title = { Text("Turn On Reels & Shorts Blocker First") },
                text = {
                    Text(
                        text = "Enable Locktfin Accessibility Blocker before starting your Timer or Stopwatch so YouTube Shorts, Instagram Reels, Snapchat Spotlight, Facebook Reels, and adult sites stay blocked while you study.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onDismissBlockerGate()
                            onEnableBlockerSettings()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                    ) {
                        Text("Turn On Blocker")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissBlockerGate) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
