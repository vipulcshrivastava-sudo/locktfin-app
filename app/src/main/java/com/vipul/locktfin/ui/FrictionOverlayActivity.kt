package com.vipul.locktfin.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vipul.locktfin.data.LocktfinPreferences
import com.vipul.locktfin.ui.theme.LocktfinTheme
import kotlinx.coroutines.delay

class FrictionOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocktfinPreferences.init(this)

        val pkgName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: "Blocked App"
        val attemptCount = intent.getIntExtra(EXTRA_ATTEMPT_COUNT, 1)
        val hardBlocked = intent.getBooleanExtra(EXTRA_HARD_BLOCKED, false)
        val requiredWaitSeconds = LocktfinPreferences.waitSecondsForAttempt(attemptCount)
        val useDark = LocktfinPreferences.state.value.isDarkTheme

        setContent {
            LocktfinTheme(darkTheme = useDark) {
                BackHandler {
                    exitToHome(pkgName, appName)
                }

                FrictionGateScreen(
                    appName = appName,
                    attemptCount = attemptCount,
                    requiredWaitSeconds = requiredWaitSeconds,
                    hardBlocked = hardBlocked,
                    onStayFocused = { exitToHome(pkgName, appName) },
                    onProceedWithIntention = { reason ->
                        LocktfinPreferences.grantTemporaryUnlock(
                            context = this,
                            packageName = pkgName,
                            appName = appName,
                            reason = reason,
                            graceMinutes = 5L
                        )
                        val launchIntent = packageManager.getLaunchIntentForPackage(pkgName)?.apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                        }
                        if (launchIntent != null) {
                            startActivity(launchIntent)
                        }
                        finish()
                    }
                )
            }
        }
    }

    private fun exitToHome(packageName: String, appName: String) {
        if (packageName.isNotEmpty()) {
            LocktfinPreferences.recordFrictionResisted(this, packageName, appName)
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_ATTEMPT_COUNT = "extra_attempt_count"
        const val EXTRA_HARD_BLOCKED = "extra_hard_blocked"
    }
}

@Composable
private fun FrictionGateScreen(
    appName: String,
    attemptCount: Int,
    requiredWaitSeconds: Int,
    hardBlocked: Boolean,
    onStayFocused: () -> Unit,
    onProceedWithIntention: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var secondsLeft by remember { mutableIntStateOf(requiredWaitSeconds) }
    var intentionText by remember { mutableStateOf("") }

    LaunchedEffect(requiredWaitSeconds, hardBlocked) {
        if (!hardBlocked) {
            while (secondsLeft > 0) {
                delay(1000L)
                secondsLeft--
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceVariant,
            border = BorderStroke(1.dp, colors.outline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = if (hardBlocked) Icons.Default.Lock else Icons.Default.Shield,
                    contentDescription = null,
                    tint = if (hardBlocked) colors.error else colors.tertiary,
                    modifier = Modifier.size(44.dp)
                )

                Text(
                    text = if (hardBlocked) "$appName is Locked" else "Pause Before Opening $appName",
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (hardBlocked) {
                        "Your active focus schedule prevents opening $appName right now."
                    } else {
                        "Attempt #$attemptCount today · Wait penalty: ${requiredWaitSeconds}s"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (!hardBlocked) {
                    if (secondsLeft > 0) {
                        Text(
                            text = "${secondsLeft}s",
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.tertiary
                        )
                        Text(
                            text = "Take a slow breath. Do you really need this app right now?",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        OutlinedTextField(
                            value = intentionText,
                            onValueChange = { intentionText = it },
                            label = { Text("Why are you opening this app?") },
                            placeholder = { Text("e.g., Reply to mentor message") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onStayFocused,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                ) {
                    Text("Stay Focused & Go Back", fontWeight = FontWeight.SemiBold)
                }

                if (!hardBlocked) {
                    val canProceed = secondsLeft == 0 && intentionText.trim().length >= 8
                    Row(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onProceedWithIntention(intentionText.trim()) },
                            enabled = canProceed,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Text(
                                if (secondsLeft > 0) "Wait ${secondsLeft}s..."
                                else if (intentionText.trim().length < 8) "Enter reason (8+ chars) to unlock 5m"
                                else "Open $appName for 5 minutes"
                            )
                        }
                    }
                }
            }
        }
    }
}
