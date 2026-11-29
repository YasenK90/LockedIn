package com.lockedin.app.ui.screens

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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.app.blocking.BlockOverlayActivity
import com.lockedin.app.core.BlockingState
import com.lockedin.app.data.Settings
import com.lockedin.app.data.StateStore
import com.lockedin.app.ui.components.AppIcon
import com.lockedin.app.ui.components.BreathingCircle
import com.lockedin.app.ui.components.rememberTick
import com.lockedin.app.ui.theme.Amber
import com.lockedin.app.ui.theme.Bg
import com.lockedin.app.util.Quotes
import com.lockedin.app.util.TimeUtils

/**
 * The full-screen interstitial shown over a blocked app (or on phone pickup).
 * Back press routes back to LockedIn, never into the blocked app.
 */
@Composable
fun BlockOverlayScreen(
    blockedPkg: String,
    blockedAppName: String,
    pickup: Boolean,
    onBackToFocus: () -> Unit,
    onGraceRequested: () -> Unit,
) {
    val tick = rememberTick()
    val settings by produceState(Settings(), Unit) { value = StateStore.currentSettings() }

    val now = System.currentTimeMillis()
    val isWork = BlockingState.workActive(now)
    val isSchedule = BlockingState.scheduleActive(now)
    val remainingMs =
        if (isWork) BlockingState.remainingPhaseMs(now)
        else if (isSchedule) BlockingState.remainingScheduleMs(now)
        else 0L
    val graceAvailable =
        !settings.strictMode &&
            (now - BlockingState.lastGraceMs) > BlockOverlayActivity.GRACE_COOLDOWN_MS &&
            !pickup

    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.height(20.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (pickup) {
                    Text("📵", fontSize = 64.sp)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        "Phone up. Eyes forward.",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Your focus window is still running — put it face down.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    AppIcon(blockedPkg, 56.dp)
                    Spacer(Modifier.size(10.dp))
                    Text(
                        "$blockedAppName is locked",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Stay LockedIn.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    remainingMs <= 0L && !pickup -> {
                        Text("🎉", fontSize = 56.sp)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            "Nothing is locked right now — you're free.",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    pickup -> {
                        Spacer(Modifier.height(24.dp))
                        Text(
                            "You said this mattered.",
                            style = MaterialTheme.typography.titleMedium,
                            color = Amber,
                        )
                    }
                    settings.blockStyle == "BREATH" -> {
                        BreathingCircle(Modifier.size(230.dp))
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Unlocks in ${TimeUtils.fmtCountdown(remainingMs)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    settings.blockStyle == "QUOTE" -> {
                        Text(
                            Quotes.random(),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            TimeUtils.fmtCountdown(remainingMs),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    else -> {
                        Text(
                            TimeUtils.fmtCountdown(remainingMs),
                            fontSize = 64.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (settings.quotesEnabled) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                Quotes.random(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onBackToFocus,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Back to focus") }
                if (graceAvailable) {
                    OutlinedButton(
                        onClick = onGraceRequested,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("I need this app for 60 seconds") }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
