package com.vipul.locktfin.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.vipul.locktfin.LocktfinApplication
import com.vipul.locktfin.MainActivity
import com.vipul.locktfin.R
import com.vipul.locktfin.audio.AmbientNoiseEngine
import com.vipul.locktfin.data.AmbientSoundMode
import com.vipul.locktfin.data.LocktfinPreferences
import com.vipul.locktfin.data.PomodoroPhase
import com.vipul.locktfin.data.PomodoroPreset
import com.vipul.locktfin.data.SimpleTimerDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

data class PomodoroRuntimeState(
    val isRunning: Boolean = false,
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val remainingSeconds: Int = 25 * 60,
    val totalPhaseSeconds: Int = 25 * 60,
    val elapsedStopwatchSeconds: Int = 0,
    val focusElapsedSeconds: Int = 0,
    val creditedMinutesInPhase: Int = 0,
    val lastCompletionNonce: Long = 0L,
    val lastCompletedFocusMinutes: Int = 0
)

object PomodoroRuntimeHolder {
    private val _runtime = MutableStateFlow(PomodoroRuntimeState())
    val runtime: StateFlow<PomodoroRuntimeState> = _runtime.asStateFlow()

    fun update(transform: (PomodoroRuntimeState) -> PomodoroRuntimeState) {
        _runtime.value = transform(_runtime.value)
    }
}

class PomodoroService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null
    private val audioEngine = AmbientNoiseEngine()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        LocktfinPreferences.init(this)

        when (intent?.action) {
            ACTION_START_OR_RESUME -> startTimer()
            ACTION_PAUSE -> pauseTimer()
            ACTION_RESET -> resetTimer()
            ACTION_SYNC_PRESET -> syncPresetDuration()
            ACTION_SYNC_AUDIO -> syncAudioOnly()
            ACTION_COMPLETE_NOW -> completeCurrentPhase()
            ACTION_STOP_ALL -> {
                pauseTimer()
                audioEngine.stop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val state = LocktfinPreferences.state.value
        val rt = PomodoroRuntimeHolder.runtime.value
        if (rt.isRunning || state.ambientSoundMode != AmbientSoundMode.OFF) {
            promoteToForeground(buildNotification(rt))
        }

        return START_STICKY
    }

    private fun startTimer() {
        if (timerJob?.isActive == true) return

        val rt = PomodoroRuntimeHolder.runtime.value
        PomodoroRuntimeHolder.update { it.copy(isRunning = true) }
        LocktfinPreferences.update(this) {
            it.copy(focusSessionActive = rt.phase == PomodoroPhase.FOCUS)
        }
        syncAudioOnly()

        timerJob = serviceScope.launch {
            while (PomodoroRuntimeHolder.runtime.value.isRunning) {
                delay(1000L)
                val prefs = LocktfinPreferences.state.value
                val current = PomodoroRuntimeHolder.runtime.value
                if (!current.isRunning) break

                val isStopwatch = prefs.preset == PomodoroPreset.SIMPLE_TIMER &&
                    prefs.simpleTimerDirection == SimpleTimerDirection.STOPWATCH

                if (isStopwatch) {
                    val nextElapsed = current.elapsedStopwatchSeconds + 1
                    val next = current.copy(elapsedStopwatchSeconds = nextElapsed)
                    PomodoroRuntimeHolder.update { next }
                    if (nextElapsed % 60 == 0) {
                        LocktfinPreferences.recordCompletedFocusMinutes(this@PomodoroService, 1)
                    }
                    updateNotification(next)
                } else if (current.remainingSeconds > 1) {
                    val isFocusPhase = current.phase == PomodoroPhase.FOCUS
                    val nextFocusElapsed = if (isFocusPhase) current.focusElapsedSeconds + 1 else current.focusElapsedSeconds
                    val hitMinute = isFocusPhase && nextFocusElapsed % 60 == 0
                    if (hitMinute) {
                        LocktfinPreferences.recordCompletedFocusMinutes(this@PomodoroService, 1)
                    }
                    val next = current.copy(
                        remainingSeconds = current.remainingSeconds - 1,
                        focusElapsedSeconds = nextFocusElapsed,
                        creditedMinutesInPhase = if (hitMinute) current.creditedMinutesInPhase + 1 else current.creditedMinutesInPhase
                    )
                    PomodoroRuntimeHolder.update { next }
                    updateNotification(next)
                } else {
                    completeCurrentPhase()
                }
            }
        }
    }

    private fun pauseTimer() {
        timerJob?.cancel()
        timerJob = null
        PomodoroRuntimeHolder.update { it.copy(isRunning = false) }
        LocktfinPreferences.update(this) { it.copy(focusSessionActive = false) }
        syncAudioOnly()
        val rt = PomodoroRuntimeHolder.runtime.value
        if (LocktfinPreferences.state.value.ambientSoundMode == AmbientSoundMode.OFF) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            updateNotification(rt)
        }
    }

    private fun resetTimer() {
        timerJob?.cancel()
        timerJob = null
        val prefs = LocktfinPreferences.state.value
        val focusSeconds = resolveFocusSeconds(prefs)
        PomodoroRuntimeHolder.update {
            PomodoroRuntimeState(
                isRunning = false,
                phase = PomodoroPhase.FOCUS,
                remainingSeconds = focusSeconds,
                totalPhaseSeconds = focusSeconds,
                elapsedStopwatchSeconds = 0,
                focusElapsedSeconds = 0,
                creditedMinutesInPhase = 0,
                lastCompletionNonce = it.lastCompletionNonce,
                lastCompletedFocusMinutes = it.lastCompletedFocusMinutes
            )
        }
        LocktfinPreferences.update(this) { it.copy(focusSessionActive = false) }
        if (prefs.ambientSoundMode == AmbientSoundMode.OFF) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    private fun syncPresetDuration() {
        val prefs = LocktfinPreferences.state.value
        val rt = PomodoroRuntimeHolder.runtime.value
        if (!rt.isRunning) {
            val seconds = if (rt.phase == PomodoroPhase.FOCUS) {
                resolveFocusSeconds(prefs)
            } else {
                resolveBreakSeconds(prefs)
            }
            PomodoroRuntimeHolder.update {
                it.copy(
                    remainingSeconds = seconds,
                    totalPhaseSeconds = seconds,
                    elapsedStopwatchSeconds = 0,
                    focusElapsedSeconds = 0,
                    creditedMinutesInPhase = 0
                )
            }
        }
    }

    private fun completeCurrentPhase() {
        val prefs = LocktfinPreferences.state.value
        val current = PomodoroRuntimeHolder.runtime.value
        val isStopwatch = prefs.preset == PomodoroPreset.SIMPLE_TIMER &&
            prefs.simpleTimerDirection == SimpleTimerDirection.STOPWATCH

        if (isStopwatch) {
            val remainingUnsavedSecs = current.elapsedStopwatchSeconds % 60
            val alreadyCredited = current.elapsedStopwatchSeconds / 60
            val bonusMin = if (remainingUnsavedSecs >= 30 || alreadyCredited == 0) 1 else 0
            if (bonusMin > 0) {
                LocktfinPreferences.recordCompletedFocusMinutes(this, bonusMin)
            }
            val totalMins = alreadyCredited + bonusMin
            timerJob?.cancel()
            timerJob = null
            val next = PomodoroRuntimeState(
                isRunning = false,
                phase = PomodoroPhase.FOCUS,
                remainingSeconds = 0,
                totalPhaseSeconds = 0,
                elapsedStopwatchSeconds = 0,
                focusElapsedSeconds = 0,
                creditedMinutesInPhase = 0,
                lastCompletionNonce = System.currentTimeMillis(),
                lastCompletedFocusMinutes = totalMins
            )
            PomodoroRuntimeHolder.update { next }
            LocktfinPreferences.update(this) { it.copy(focusSessionActive = false) }
            updateNotification(next)
            return
        }

        if (current.phase == PomodoroPhase.FOCUS) {
            val targetPhaseMins = (current.totalPhaseSeconds / 60).coerceAtLeast(1)
            val remainingToCredit = (targetPhaseMins - current.creditedMinutesInPhase).coerceAtLeast(0)
            if (remainingToCredit > 0) {
                LocktfinPreferences.recordCompletedFocusMinutes(this, remainingToCredit)
            }
            val completionNonce = System.currentTimeMillis()

            if (prefs.preset == PomodoroPreset.SIMPLE_TIMER) {
                timerJob?.cancel()
                timerJob = null
                val focusSeconds = resolveFocusSeconds(prefs)
                val next = PomodoroRuntimeState(
                    isRunning = false,
                    phase = PomodoroPhase.FOCUS,
                    remainingSeconds = focusSeconds,
                    totalPhaseSeconds = focusSeconds,
                    elapsedStopwatchSeconds = 0,
                    focusElapsedSeconds = 0,
                    creditedMinutesInPhase = 0,
                    lastCompletionNonce = completionNonce,
                    lastCompletedFocusMinutes = targetPhaseMins
                )
                PomodoroRuntimeHolder.update { next }
                LocktfinPreferences.update(this) { it.copy(focusSessionActive = false) }
                updateNotification(next)
            } else {
                val breakSeconds = resolveBreakSeconds(prefs)
                val next = PomodoroRuntimeState(
                    isRunning = current.isRunning,
                    phase = PomodoroPhase.BREAK,
                    remainingSeconds = breakSeconds,
                    totalPhaseSeconds = breakSeconds,
                    focusElapsedSeconds = 0,
                    creditedMinutesInPhase = 0,
                    lastCompletionNonce = completionNonce,
                    lastCompletedFocusMinutes = targetPhaseMins
                )
                PomodoroRuntimeHolder.update { next }
                LocktfinPreferences.update(this) { it.copy(focusSessionActive = false) }
                updateNotification(next)
            }
        } else {
            val focusSeconds = resolveFocusSeconds(prefs)
            val next = PomodoroRuntimeState(
                isRunning = false,
                phase = PomodoroPhase.FOCUS,
                remainingSeconds = focusSeconds,
                totalPhaseSeconds = focusSeconds,
                focusElapsedSeconds = 0,
                creditedMinutesInPhase = 0,
                lastCompletionNonce = current.lastCompletionNonce,
                lastCompletedFocusMinutes = current.lastCompletedFocusMinutes
            )
            timerJob?.cancel()
            timerJob = null
            PomodoroRuntimeHolder.update { next }
            LocktfinPreferences.update(this) { it.copy(focusSessionActive = false) }
            updateNotification(next)
        }
    }

    private fun syncAudioOnly() {
        val prefs = LocktfinPreferences.state.value
        val shouldPlayAudio = prefs.ambientSoundMode != AmbientSoundMode.OFF
        if (shouldPlayAudio) {
            audioEngine.configure(prefs.ambientSoundMode, prefs.ambientVolume)
        } else {
            audioEngine.stop()
        }
    }

    private fun resolveFocusSeconds(state: com.vipul.locktfin.data.LocktfinState): Int {
        return when (state.preset) {
            PomodoroPreset.CUSTOM -> state.customFocusMinutes.coerceIn(5, 180) * 60
            PomodoroPreset.SIMPLE_TIMER -> state.simpleTimerMinutes.coerceIn(1, 240) * 60
            else -> state.preset.focusMinutes * 60
        }
    }

    private fun resolveBreakSeconds(state: com.vipul.locktfin.data.LocktfinState): Int {
        return when (state.preset) {
            PomodoroPreset.CUSTOM -> state.customBreakMinutes.coerceIn(1, 60) * 60
            PomodoroPreset.SIMPLE_TIMER -> 0
            else -> state.preset.breakMinutes * 60
        }
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(rt: PomodoroRuntimeState) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(rt))
    }

    private fun buildNotification(rt: PomodoroRuntimeState): Notification {
        val prefs = LocktfinPreferences.state.value
        val isStopwatch = prefs.preset == PomodoroPreset.SIMPLE_TIMER &&
            prefs.simpleTimerDirection == SimpleTimerDirection.STOPWATCH
        val displaySeconds = if (isStopwatch) rt.elapsedStopwatchSeconds else rt.remainingSeconds
        val mins = displaySeconds / 60
        val secs = displaySeconds % 60
        val timeText = String.format(Locale.US, "%02d:%02d", mins, secs)
        val phaseLabel = when {
            prefs.preset == PomodoroPreset.SIMPLE_TIMER -> "Simple Timer"
            rt.phase == PomodoroPhase.FOCUS -> "Focus Session"
            else -> "Rest Break"
        }
        val soundMode = prefs.ambientSoundMode

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PomodoroService::class.java).apply {
                action = if (rt.isRunning) ACTION_PAUSE else ACTION_START_OR_RESUME
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val subtitle = buildString {
            append(
                when {
                    isStopwatch && rt.isRunning -> "$timeText elapsed"
                    isStopwatch -> "$timeText paused"
                    rt.isRunning -> "$timeText remaining"
                    else -> "$timeText paused"
                }
            )
            if (soundMode != AmbientSoundMode.OFF) {
                append(" · ${soundMode.label}")
            }
        }

        return NotificationCompat.Builder(this, LocktfinApplication.CHANNEL_POMODORO)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Locktfin · $phaseLabel")
            .setContentText(subtitle)
            .setOngoing(rt.isRunning || soundMode != AmbientSoundMode.OFF)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(
                0,
                if (rt.isRunning) "Pause" else "Resume",
                toggleIntent
            )
            .build()
    }

    override fun onDestroy() {
        timerJob?.cancel()
        audioEngine.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 1042
        const val ACTION_START_OR_RESUME = "com.vipul.locktfin.action.START"
        const val ACTION_PAUSE = "com.vipul.locktfin.action.PAUSE"
        const val ACTION_RESET = "com.vipul.locktfin.action.RESET"
        const val ACTION_SYNC_PRESET = "com.vipul.locktfin.action.SYNC_PRESET"
        const val ACTION_SYNC_AUDIO = "com.vipul.locktfin.action.SYNC_AUDIO"
        const val ACTION_COMPLETE_NOW = "com.vipul.locktfin.action.COMPLETE_NOW"
        const val ACTION_STOP_ALL = "com.vipul.locktfin.action.STOP_ALL"

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, PomodoroService::class.java).apply {
                this.action = action
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
