package com.lockedin.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lockedin.app.data.Repo
import com.lockedin.app.data.db.ScheduleEntity
import com.lockedin.app.ui.components.EmptyState
import com.lockedin.app.ui.components.SectionHeader
import com.lockedin.app.ui.components.rememberTick
import com.lockedin.app.ui.theme.Red
import com.lockedin.app.util.TimeUtils
import kotlinx.coroutines.launch

@Composable
fun PlansScreen() {
    val scope = rememberCoroutineScope()
    val schedules by Repo.schedulesFlow.collectAsState(initial = emptyList())
    val tick = rememberTick(10000)
    var editorInitial by remember { mutableStateOf<ScheduleEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Plans", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            TextButton(onClick = { editorInitial = null; showEditor = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.size(4.dp))
                Text("New")
            }
        }
        Text(
            "Auto-block windows run without starting a timer. During a window, session-mode apps stay locked.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (schedules.isEmpty()) {
            EmptyState("No schedules yet — try “Deep work · Mon–Fri · 09:00–12:00”.")
        } else {
            schedules.forEach { s ->
                ScheduleRow(
                    schedule = s,
                    onToggle = { enabled ->
                        scope.launch {
                            Repo.saveSchedule(s.copy(enabled = enabled))
                            Repo.evaluateSchedules()
                        }
                    },
                    onEdit = { editorInitial = s; showEditor = true },
                    onDelete = {
                        scope.launch {
                            Repo.deleteSchedule(s.id)
                            Repo.evaluateSchedules()
                        }
                    },
                )
            }
        }

        if (tick > 0) Unit // keep the screen fresh for schedule state
        Spacer(Modifier.size(20.dp))
    }

    if (showEditor) {
        ScheduleEditorDialog(
            initial = editorInitial,
            onDismiss = { showEditor = false },
            onSave = { s ->
                scope.launch {
                    Repo.saveSchedule(s)
                    Repo.evaluateSchedules()
                    showEditor = false
                }
            },
        )
    }
}

@Composable
private fun ScheduleRow(
    schedule: ScheduleEntity,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).clickable { onEdit() }) {
                Text(
                    schedule.label.ifBlank { "Schedule" },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "${TimeUtils.fmtTimeOfDay(schedule.startMinute)} – ${TimeUtils.fmtTimeOfDay(schedule.endMinute)} · ${TimeUtils.dayNames(schedule.daysMask)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Red)
            }
            Switch(checked = schedule.enabled, onCheckedChange = onToggle)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleEditorDialog(
    initial: ScheduleEntity?,
    onDismiss: () -> Unit,
    onSave: (ScheduleEntity) -> Unit,
) {
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var daysMask by remember { mutableIntStateOf(initial?.daysMask ?: 0b0011111) }
    val startState = rememberTimePickerState(
        initialHour = initial?.startMinute?.div(60) ?: 9,
        initialMinute = initial?.startMinute?.rem(60) ?: 0,
        is24Hour = true,
    )
    val endState = rememberTimePickerState(
        initialHour = initial?.endMinute?.div(60) ?: 17,
        initialMinute = initial?.endMinute?.rem(60) ?: 0,
        is24Hour = true,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New schedule" else "Edit schedule") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Label") },
                    placeholder = { Text("Deep work") },
                )
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                        val selected = (daysMask shr i) and 1 == 1
                        FilterChip(
                            selected = selected,
                            onClick = {
                                daysMask =
                                    if (selected) daysMask and (1 shl i).inv()
                                    else daysMask or (1 shl i)
                            },
                            label = { Text(d) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "From",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TimeInput(startState)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "To",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TimeInput(endState)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val start = startState.hour * 60 + startState.minute
                val end = endState.hour * 60 + endState.minute
                if (daysMask == 0 || start == end) return@Button
                onSave(
                    ScheduleEntity(
                        id = initial?.id ?: 0,
                        label = label.ifBlank { "Schedule" },
                        daysMask = daysMask,
                        startMinute = start,
                        endMinute = end,
                        enabled = initial?.enabled ?: true,
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
