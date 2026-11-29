package com.lockedin.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.app.core.BlockingState
import com.lockedin.app.data.Repo
import com.lockedin.app.data.db.BlockedAppEntity
import com.lockedin.app.ui.components.AppIcon
import com.lockedin.app.ui.components.PermissionCard
import com.lockedin.app.ui.components.rememberTick
import com.lockedin.app.ui.theme.Amber
import com.lockedin.app.util.AccessibilityUtil
import com.lockedin.app.stats.UsageStatsHelper
import com.lockedin.app.util.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppRowInfo(val pkg: String, val label: String, val usageMs: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tick = rememberTick(5000)
    val blocked by Repo.blockedAppsFlow.collectAsState(initial = emptyList())
    val blockedMap = remember(blocked) { blocked.associateBy { it.packageName } }
    val a11yOk by produceState(false, tick) { value = AccessibilityUtil.isEnabled(ctx) }

    var query by rememberSaveable { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<AppRowInfo>?>(null) }
    var pendingUnblock by remember { mutableStateOf<AppRowInfo?>(null) }

    LaunchedEffect(tick / 12) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val usageMap = if (UsageStatsHelper.hasPermission(ctx)) {
                UsageStatsHelper.topApps(ctx, TimeUtils.startOfDayMs(), 1000)
                    .associate { it.packageName to it.ms }
            } else {
                emptyMap()
            }
            pm.queryIntentActivities(intent, 0).mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == ctx.packageName) return@mapNotNull null
                AppRowInfo(pkg, ri.loadLabel(pm).toString(), usageMap[pkg] ?: 0L)
            }.sortedBy { it.label.lowercase() }
        }
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Apps", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        if (!a11yOk) {
            PermissionCard(
                title = "Blocking engine off",
                description = "LockedIn needs its accessibility service to intercept blocked apps. It never reads your screen content.",
                actionText = "Enable in accessibility settings",
                onAction = { AccessibilityUtil.openSettings(ctx) },
            )
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search apps") },
            leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
        )

        if (apps == null) {
            Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val filtered = apps!!.filter {
                it.label.contains(query, ignoreCase = true) || it.pkg.contains(query, ignoreCase = true)
            }
            val sorted = filtered.sortedWith(
                compareByDescending<AppRowInfo> { blockedMap[it.pkg] != null }
                    .thenByDescending { it.usageMs }
                    .thenBy { it.label.lowercase() }
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sorted, key = { it.pkg }) { row ->
                    AppRowItem(
                        row = row,
                        blocked = blockedMap[row.pkg],
                        onToggle = { on ->
                            if (on) {
                                scope.launch {
                                    Repo.setAppBlocked(row.pkg, row.label, BlockingState.MODE_SESSIONS)
                                }
                            } else if (BlockingState.workActive()) {
                                pendingUnblock = row
                            } else {
                                scope.launch { Repo.removeAppBlocked(row.pkg) }
                            }
                        },
                        onToggleAlways = {
                            val newMode =
                                if (blockedMap[row.pkg]?.mode == BlockingState.MODE_ALWAYS) {
                                    BlockingState.MODE_SESSIONS
                                } else {
                                    BlockingState.MODE_ALWAYS
                                }
                            scope.launch { Repo.setAppBlocked(row.pkg, row.label, newMode) }
                        },
                    )
                }
            }
        }
    }

    pendingUnblock?.let { row ->
        AlertDialog(
            onDismissRequest = { pendingUnblock = null },
            title = { Text("Session in progress") },
            text = {
                Text(
                    "Unblocking “${row.label}” mid-session defeats the whole point. " +
                        "End the session from Home if you really want out — or stick with it. 💪"
                )
            },
            confirmButton = {
                Button(onClick = { pendingUnblock = null }) { Text("Stay locked in") }
            },
            dismissButton = {
                TextButton(onClick = {
                    scope.launch { Repo.removeAppBlocked(row.pkg) }
                    pendingUnblock = null
                }) { Text("Unblock anyway") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRowItem(
    row: AppRowInfo,
    blocked: BlockedAppEntity?,
    onToggle: (Boolean) -> Unit,
    onToggleAlways: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(row.pkg, 38.dp)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    row.label,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (row.usageMs > 0) "Used ${TimeUtils.fmtMinutes(row.usageMs / 60000)} today" else row.pkg,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Switch(checked = blocked != null, onCheckedChange = onToggle)
                if (blocked != null) {
                    FilterChip(
                        selected = blocked.mode == BlockingState.MODE_ALWAYS,
                        onClick = onToggleAlways,
                        label = {
                            Text(
                                if (blocked.mode == BlockingState.MODE_ALWAYS) "24/7" else "Sessions",
                                color = if (blocked.mode == BlockingState.MODE_ALWAYS) Amber
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                }
            }
        }
    }
}
