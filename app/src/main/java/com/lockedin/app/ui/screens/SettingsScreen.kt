package com.lockedin.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lockedin.app.data.Settings
import com.lockedin.app.data.StateStore
import com.lockedin.app.ui.components.SectionHeader
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val scope = rememberCoroutineScope()
    val settings by StateStore.settingsFlow().collectAsState(initial = Settings())

    fun update(transform: (Settings) -> Settings) {
        scope.launch { StateStore.saveSettings(transform(StateStore.currentSettings())) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        SectionHeader("Blocking")
        SettingSwitch(
            title = "Strict mode",
            description = "No 60-second escape hatch on the block screen. Maximum commitment.",
            checked = settings.strictMode,
            onChange = { update { it.copy(strictMode = !it.strictMode) } },
        )
        SettingSwitch(
            title = "Wall timer alerts",
            description = "Full-screen warning when you pick the phone up during a focus phase.",
            checked = settings.flipMode,
            onChange = { update { it.copy(flipMode = !it.flipMode) } },
        )
        SettingSwitch(
            title = "Keep screen on",
            description = "The session screen stays awake while a timer runs.",
            checked = settings.keepScreenOn,
            onChange = { update { it.copy(keepScreenOn = !it.keepScreenOn) } },
        )
        SettingSwitch(
            title = "Motivational quotes",
            description = "Show a quote on block screens and under the countdown.",
            checked = settings.quotesEnabled,
            onChange = { update { it.copy(quotesEnabled = !it.quotesEnabled) } },
        )

        SectionHeader("Block screen style")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("COUNTDOWN" to "Countdown", "QUOTE" to "Quote", "BREATH" to "Breathing")
                .forEach { (key, label) ->
                    FilterChip(
                        selected = settings.blockStyle == key,
                        onClick = { update { it.copy(blockStyle = key) } },
                        label = { Text(label) },
                    )
                }
        }

        SectionHeader("Pomodoro")
        StepperRow(
            title = "Focus length",
            value = "${settings.workMinutes} min",
            onMinus = { update { it.copy(workMinutes = (it.workMinutes - 5).coerceAtLeast(5)) } },
            onPlus = { update { it.copy(workMinutes = (it.workMinutes + 5).coerceAtMost(120)) } },
        )
        StepperRow(
            title = "Short break",
            value = "${settings.shortBreakMinutes} min",
            onMinus = { update { it.copy(shortBreakMinutes = (it.shortBreakMinutes - 1).coerceAtLeast(1)) } },
            onPlus = { update { it.copy(shortBreakMinutes = (it.shortBreakMinutes + 1).coerceAtMost(30)) } },
        )
        StepperRow(
            title = "Long break",
            value = "${settings.longBreakMinutes} min",
            onMinus = { update { it.copy(longBreakMinutes = (it.longBreakMinutes - 5).coerceAtLeast(5)) } },
            onPlus = { update { it.copy(longBreakMinutes = (it.longBreakMinutes + 5).coerceAtMost(60)) } },
        )
        StepperRow(
            title = "Rounds per cycle",
            value = "${settings.roundsPerCycle}",
            onMinus = { update { it.copy(roundsPerCycle = (it.roundsPerCycle - 1).coerceAtLeast(2)) } },
            onPlus = { update { it.copy(roundsPerCycle = (it.roundsPerCycle + 1).coerceAtMost(8)) } },
        )

        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Text(
                "LockedIn v1.0 — your attention, reclaimed.\nBlocking runs locally; nothing leaves this device.",
                Modifier.padding(14.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onChange: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(8.dp))
            Switch(checked = checked, onCheckedChange = { onChange() })
        }
    }
}

@Composable
private fun StepperRow(
    title: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    value,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = onMinus) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                }
                Spacer(Modifier.size(8.dp))
                FilledTonalIconButton(onClick = onPlus) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase")
                }
            }
        }
    }
}
