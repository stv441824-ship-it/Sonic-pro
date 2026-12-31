package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.AutoSwitchRule
import com.example.model.EqPreset
import com.example.model.RuleTriggerType
import com.example.ui.components.GlassCard
import com.example.ui.theme.StudioSuccess

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoSwitchScreen(
    rules: List<AutoSwitchRule>,
    presets: List<EqPreset>,
    sleepTimerRemainingSec: Int?,
    remindersEnabled: Boolean,
    reminderIntervalMin: Int,
    listeningMinutesToday: Int,
    onSaveRules: (List<AutoSwitchRule>) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onSaveReminderSettings: (Boolean, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Auto-Switch & Wellness", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Higher rules override lower rules automatically",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Rule")
                }
            }
        }

        itemsIndexed(rules, key = { _, r -> r.id }) { idx, rule ->
            GlassCard(glowAccent = rule.enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Rule, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("#${idx + 1} • ${rule.name}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${rule.triggerType.label}: ${rule.matchValue} → ${rule.presetName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = rule.enabled,
                        onCheckedChange = { checked ->
                            onSaveRules(rules.map { if (it.id == rule.id) it.copy(enabled = checked) else it })
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(
                        onClick = {
                            if (idx > 0) {
                                val mutable = rules.toMutableList()
                                val item = mutable.removeAt(idx)
                                mutable.add(idx - 1, item)
                                onSaveRules(mutable)
                            }
                        },
                        enabled = idx > 0
                    ) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move priority up")
                    }
                    IconButton(
                        onClick = {
                            if (idx < rules.lastIndex) {
                                val mutable = rules.toMutableList()
                                val item = mutable.removeAt(idx)
                                mutable.add(idx + 1, item)
                                onSaveRules(mutable)
                            }
                        },
                        enabled = idx < rules.lastIndex
                    ) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move priority down")
                    }
                    IconButton(onClick = { onSaveRules(rules.filterNot { it.id == rule.id }) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete rule", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Sleep Timer with Smooth Auto-Fade & Pause
        item {
            GlassCard(glowAccent = sleepTimerRemainingSec != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bedtime, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Sleep Timer (Auto-Fade)", style = MaterialTheme.typography.titleMedium)
                    }
                    sleepTimerRemainingSec?.let { sec ->
                        Text(
                            String.format("%02d:%02d", sec / 60, sec % 60),
                            style = MaterialTheme.typography.labelLarge,
                            color = StudioSuccess
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m").forEach { (mins, lbl) ->
                        FilterChip(
                            selected = (mins == 0 && sleepTimerRemainingSec == null),
                            onClick = { onStartSleepTimer(mins) },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        }

        // Listening Wellness & Ear-Rest Reminders
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.HealthAndSafety, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Ear Wellness Reminders", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Listened today: $listeningMinutesToday min",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Switch(
                        checked = remindersEnabled,
                        onCheckedChange = { onSaveReminderSettings(it, reminderIntervalMin) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 90).forEach { interval ->
                        FilterChip(
                            selected = reminderIntervalMin == interval,
                            onClick = { onSaveReminderSettings(remindersEnabled, interval) },
                            label = { Text("Every ${interval}m") }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Tip: Follow the 60/60 rule — keep loudness below 60% and rest your ears for 5 minutes every hour.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var trigger by remember { mutableStateOf(RuleTriggerType.APP) }
        var matchVal by remember { mutableStateOf("com.spotify.music") }
        var chosenPreset by remember { mutableStateOf(presets.first()) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Create Auto-Switch Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Rule Name") },
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RuleTriggerType.entries.forEach { t ->
                            FilterChip(
                                selected = trigger == t,
                                onClick = {
                                    trigger = t
                                    matchVal = when (t) {
                                        RuleTriggerType.APP -> "com.spotify.music"
                                        RuleTriggerType.DEVICE -> "BLUETOOTH"
                                        RuleTriggerType.TIME -> "22:00-06:00"
                                    }
                                },
                                label = { Text(t.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = matchVal,
                        onValueChange = { matchVal = it },
                        label = {
                            Text(
                                when (trigger) {
                                    RuleTriggerType.APP -> "Package (e.g. com.spotify.music)"
                                    RuleTriggerType.DEVICE -> "Device (BLUETOOTH / WIRED / SPEAKER)"
                                    RuleTriggerType.TIME -> "Time Window (HH:MM-HH:MM)"
                                }
                            )
                        },
                        singleLine = true
                    )
                    Text("Target Preset: ${chosenPreset.name}", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.take(5).forEach { p ->
                            FilterChip(
                                selected = chosenPreset.id == p.id,
                                onClick = { chosenPreset = p },
                                label = { Text(p.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val newRule = AutoSwitchRule(
                        id = "rule_${System.currentTimeMillis()}",
                        name = name.ifBlank { "${trigger.label} Rule" },
                        triggerType = trigger,
                        matchValue = matchVal.trim(),
                        presetId = chosenPreset.id,
                        presetName = chosenPreset.name,
                        enabled = true,
                        priority = 0
                    )
                    onSaveRules(listOf(newRule) + rules)
                    showAddDialog = false
                }) { Text("Add Rule") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}
