package com.lockedin.app.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.app.core.BlockingState
import com.lockedin.app.data.Progress
import com.lockedin.app.data.Repo
import com.lockedin.app.data.Settings
import com.lockedin.app.data.StateStore
import com.lockedin.app.gamification.Gamification
import com.lockedin.app.service.FocusTimerService
import com.lockedin.app.ui.components.CountdownRing
import com.lockedin.app.ui.components.EmptyState
import com.lockedin.app.ui.components.PermissionCard
import com.lockedin.app.ui.components.SectionHeader
import com.lockedin.app.ui.components.StatCard
import com.lockedin.app.ui.components.rememberTick
import com.lockedin.app.ui.theme.Amber
import com.lockedin.app.ui.Routes
import com.lockedin.app.util.AccessibilityUtil
import com.lockedin.app.util.TimeUtils
import com.lockedin.app.stats.UsageStatsHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tick = rememberTick()
    val settings by produceState(Settings(), Unit) { value = StateStore.currentSettings() }
    val progress by StateStore.progressFlow().collectAsState(initial = Progress())

    val a11yOk by produceState(false, tick / 10) { value = AccessibilityUtil.isEnabled(ctx) }
    val usageOk by produceState(false, tick / 10) { value = UsageStatsHelper.hasPermission(ctx) }
    val attemptsToday by produceState(0, tick / 10) { value = Repo.attemptsSince(TimeUtils.startOfDayMs()) }
    val focusTodayMin by produceState(0, tick / 10) { value = Repo.lifetimeStats().focusTodayMinutes }
    val activeSchedule by produceState<com.lockedin.app.data.db.ScheduleEntity?>(
        null, tick / 10,
    ) { value = BlockingState.activeScheduleId.takeIf { it != 0L }?.let { Repo.scheduleById(it) } }
    val blockedApps by Repo.blockedAppsFlow.collectAsState(initial = emptyList())

    // Make sure the countdown service is alive whenever a session exists
    // (e.g. after process death).
    androidx.compose.runtime.LaunchedEffect(BlockingState.sessionActive) {
        if (BlockingState.sessionActive) FocusTimerService.startIfSessionActive(ctx)
    }

    if (BlockingState.sessionActive) {
        SessionView(settings = settings, onEnd = { FocusTimerService.requestEnd(ctx) })
        return
    }

    var showQuickDialog by remember { mutableStateOf(false) }
    val level = Gamification.levelInfo(progress.totalXp)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("LockedIn", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChip(if (progress.streak > 0) "🔥 ${progress.streak}d" else "🔥 0d")
                PillChip("Lv ${level.level}")
            }
        }

        if (!a11yOk) {
            PermissionCard(
                title = "Blocking is disabled",
                description = "Enable the LockedIn accessibility service so blocked apps get intercepted. It never reads your screen content.",
                actionText = "Open accessibility settings",
                onAction = { AccessibilityUtil.openSettings(ctx) },
            )
        }

        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                Modifier.padding(20.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (activeSchedule != null) {
                    Text(
                        "🛡️ Auto-block active",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "“${activeSchedule!!.label}” until ${TimeUtils.fmtTimeOfDay(activeSchedule!!.endMinute)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        "What are we locking down?",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { showQuickDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        androidx.compose.material3.Icon(Icons.Filled.Timer, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Quick focus")
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                Repo.beginSession(
                                    BlockingState.TYPE_POMODORO,
                                    settings.workMinutes,
                                    settings.workMinutes,
                                )
                                FocusTimerService.startIfSessionActive(ctx)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        androidx.compose.material3.Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Pomodoro")
                    }
                }
                FilterChip(
                    selected = settings.flipMode,
                    onClick = {
                        scope.launch {
                            StateStore.saveSettings(
                                StateStore.currentSettings().copy(flipMode = !settings.flipMode)
                            )
                        }
                    },
                    label = { Text("📵 Wall timer (face-down alert)") },
                )
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                title = "Focused today",
                value = TimeUtils.fmtMinutes(focusTodayMin.toLong()),
                sub = "1 minute = 1 XP",
                modifier = Modifier.weight(1f),
            )
            StatCard(
                title = "Blocked attempts",
                value = "$attemptsToday",
                sub = "today",
                accent = Amber,
                modifier = Modifier.weight(1f),
            )
        }

        SectionHeader(
            "Blocked apps",
            trailing = { TextButton(onClick = { onNavigate(Routes.APPS) }) { Text("Manage") } },
        )
        if (blockedApps.isEmpty()) {
            EmptyState("No apps blocked yet. Pick your doomscrolling culprits in the Apps tab.")
        } else {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                FlowRow(
                    Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val shown = blockedApps.take(6)
                    shown.forEach { app ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Text(
                                app.appName,
                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    if (blockedApps.size > 6) {
                        Text(
                            "+${blockedApps.size - 6} more",
                            Modifier.padding(vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (!usageOk) {
            PermissionCard(
                title = "Usage access off",
                description = "Grant usage access to see screen-time charts and top apps in Stats.",
                actionText = "Grant access",
                onAction = { UsageStatsHelper.openSettings(ctx) },
            )
        }

        Spacer(Modifier.height(8.dp))
    }

    if (showQuickDialog) {
        QuickFocusDialog(
            onDismiss = { showQuickDialog = false },
            onStart = { minutes ->
                showQuickDialog = false
                scope.launch {
                    Repo.beginSession(BlockingState.TYPE_QUICK, minutes, minutes)
                    FocusTimerService.startIfSessionActive(ctx)
                }
            },
        )
    }
}

@Composable
private fun PillChip(text: String) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun QuickFocusDialog(onDismiss: () -> Unit, onStart: (Int) -> Unit) {
    var minutes by remember { mutableIntStateOf(25) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick focus") },
        text = {
            Column {
                Text(
                    "Lock your blocked apps for…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.size(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 25, 45, 60).forEach { m ->
                        FilterChip(
                            selected = minutes == m,
                            onClick = { minutes = m },
                            label = { Text("${m}m") },
                        )
                    }
                }
                Spacer(Modifier.size(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Custom",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = minutes.toFloat(),
                        onValueChange = { minutes = it.toInt().coerceAtLeast(5) },
                        valueRange = 5f..180f,
                        steps = 34,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                    Text(
                        "${minutes}m",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = { Button(onClick = { onStart(minutes) }) { Text("Lock it in") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SessionView(settings: Settings, onEnd: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    DisposableEffect(settings.keepScreenOn) {
        if (settings.keepScreenOn) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val showEndConfirm = remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val phaseRemainMs = BlockingState.remainingPhaseMs(now)
    val phaseLenMs = (BlockingState.phaseEndMs - BlockingState.phaseStartMs).coerceAtLeast(1L)
    val ringProgress = 1f - (phaseRemainMs.toFloat() / phaseLenMs)
    val isWork = BlockingState.phase == BlockingState.PHASE_WORK

    Box(
        Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = when (BlockingState.phase) {
                    BlockingState.PHASE_WORK ->
                        if (BlockingState.sessionType == BlockingState.TYPE_POMODORO)
                            "Round ${BlockingState.pomodoroRound} of ${settings.roundsPerCycle}"
                        else "Deep work"
                    BlockingState.PHASE_SHORT_BREAK -> "Short break"
                    BlockingState.PHASE_LONG_BREAK -> "Long break"
                    else -> "Focus"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CountdownRing(ringProgress, Modifier.size(280.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        TimeUtils.fmtCountdown(phaseRemainMs),
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = if (isWork) MaterialTheme.colorScheme.primary else Amber,
                    )
                    if (BlockingState.sessionType == BlockingState.TYPE_QUICK) {
                        Text(
                            "of ${BlockingState.plannedMinutes}m",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (!isWork) {
                Text(
                    "Break — blocked apps are free for now",
                    color = Amber,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (settings.flipMode && isWork) {
                Text(
                    "📵 Wall timer on — keep the phone face down",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "🚫 ${BlockingState.distractions} blocked attempts this session",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { showEndConfirm.value = true }) {
                Text("End session")
            }
        }
    }

    if (showEndConfirm.value) {
        AlertDialog(
            onDismissRequest = { showEndConfirm.value = false },
            title = { Text("End session early?") },
            text = {
                Text(
                    "You keep the XP for minutes already focused, but you break the commitment. Future you would rather you stayed.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showEndConfirm.value = false
                    onEnd()
                }) { Text("Yes, end it") }
            },
            dismissButton = {
                Button(onClick = { showEndConfirm.value = false }) { Text("Keep going") }
            },
        )
    }
}
