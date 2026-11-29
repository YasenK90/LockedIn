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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lockedin.app.data.Repo
import com.lockedin.app.gamification.LifetimeStats
import com.lockedin.app.stats.AppUsage
import com.lockedin.app.stats.DayUsage
import com.lockedin.app.stats.UsageStatsHelper
import com.lockedin.app.ui.components.DayBarChart
import com.lockedin.app.ui.components.EmptyState
import com.lockedin.app.ui.components.PermissionCard
import com.lockedin.app.ui.components.SectionHeader
import com.lockedin.app.ui.components.StatCard
import com.lockedin.app.ui.components.rememberTick
import com.lockedin.app.ui.theme.Amber
import com.lockedin.app.ui.theme.Indigo
import com.lockedin.app.util.TimeUtils
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

@Composable
fun StatsScreen() {
    val ctx = LocalContext.current
    val tick = rememberTick(5000)
    val usageOk by produceState(false, tick) { value = UsageStatsHelper.hasPermission(ctx) }
    val stats by produceState<LifetimeStats?>(null, tick / 6) { value = Repo.lifetimeStats() }
    val dayData by produceState<List<DayUsage>>(emptyList(), tick) {
        if (usageOk) value = UsageStatsHelper.dailyTotals(ctx, 7)
    }
    val topApps by produceState<List<AppUsage>>(emptyList(), tick) {
        if (usageOk) value = UsageStatsHelper.topApps(ctx, TimeUtils.startOfDayMs(), 5)
    }
    val sessions by Repo.recentSessionsFlow.collectAsState(initial = emptyList())
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d · HH:mm") }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Stats", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        if (!usageOk) {
            PermissionCard(
                title = "Screen-time data locked",
                description = "Grant usage access to see where your time actually goes.",
                actionText = "Grant access",
                onAction = { UsageStatsHelper.openSettings(ctx) },
            )
        }

        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Screen time · last 7 days", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        TimeUtils.fmtMinutes(dayData.sumOf { it.totalMs } / 60000),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                DayBarChart(
                    data = dayData.map {
                        it.day.dayOfWeek.getDisplayName(JavaTextStyle.NARROW, Locale.getDefault()) to it.totalMs
                    },
                )
            }
        }

        SectionHeader("Top apps today")
        if (topApps.isEmpty()) {
            EmptyState("No usage data yet (or usage access is off).")
        } else {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    val maxMs = topApps.maxOf { it.ms }.coerceAtLeast(1L)
                    topApps.forEachIndexed { i, app ->
                        AppUsageRow(app, app.ms.toFloat() / maxMs)
                        if (i < topApps.size - 1) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        }
                    }
                }
            }
        }

        SectionHeader("Resistance")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                title = "Blocked attempts",
                value = "${stats?.todayAttempts ?: 0}",
                sub = "today",
                accent = Amber,
                modifier = Modifier.weight(1f),
            )
            StatCard(
                title = "All-time",
                value = "${stats?.totalAttempts ?: 0}",
                sub = "temptations denied",
                accent = Indigo,
                modifier = Modifier.weight(1f),
            )
        }

        SectionHeader("Focus")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                title = "Sessions",
                value = "${stats?.completedSessions ?: 0}",
                sub = "completed",
                modifier = Modifier.weight(1f),
            )
            StatCard(
                title = "Total focus",
                value = TimeUtils.fmtMinutes((stats?.totalMinutes ?: 0).toLong()),
                sub = "all time",
                accent = Indigo,
                modifier = Modifier.weight(1f),
            )
        }

        SectionHeader("Session history")
        if (sessions.isEmpty()) {
            EmptyState("No sessions yet — your first lock-in will show up here.")
        } else {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    sessions.take(10).forEachIndexed { i, s ->
                        SessionHistoryRow(s, dateFmt)
                        if (i < sessions.take(10).size - 1) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun AppUsageRow(app: AppUsage, fraction: Float) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(app.appName, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                trackColor = MaterialTheme.colorScheme.surface,
            )
        }
        Spacer(Modifier.size(12.dp))
        Text(
            TimeUtils.fmtMinutes(app.ms / 60000),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun SessionHistoryRow(
    session: com.lockedin.app.data.db.FocusSessionEntity,
    dateFmt: DateTimeFormatter,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (session.type == "POMODORO") "🍅" else "🎯")
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                Instant.ofEpochMilli(session.startedAt).atZone(ZoneId.systemDefault()).format(dateFmt),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                if (session.completed) "Completed" else "Ended early",
                style = MaterialTheme.typography.labelSmall,
                color = if (session.completed) MaterialTheme.colorScheme.primary else Amber,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "${session.focusMinutes}m",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "+${session.xpEarned} XP",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
