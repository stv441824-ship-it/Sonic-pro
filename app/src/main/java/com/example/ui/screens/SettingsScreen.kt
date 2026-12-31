package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsInputComponent
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AccentTheme
import com.example.model.AudioEffectState
import com.example.model.ConnectionMode
import com.example.model.DiagnosticStatus
import com.example.ui.PermissionRationaleType
import com.example.ui.components.GlassCard
import com.example.ui.theme.StudioDanger
import com.example.ui.theme.StudioSuccess

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: AudioEffectState,
    accentThemeId: String,
    geminiApiKey: String,
    diagnostics: DiagnosticStatus,
    hasMicPermission: Boolean,
    hasNotificationListener: Boolean,
    hasPostNotifications: Boolean,
    isBatteryOptimizedIgnored: Boolean,
    onSelectAccentTheme: (AccentTheme) -> Unit,
    onSetConnectionMode: (ConnectionMode) -> Unit,
    onSetSilentKeepAlive: (Boolean) -> Unit,
    onSaveGeminiApiKey: (String) -> Unit,
    onRequestPermissionSheet: (PermissionRationaleType) -> Unit,
    onReattachEngine: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    var apiKeyDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var showKey by remember { mutableStateOf(false) }
    var keySavedToast by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Studio Settings", style = MaterialTheme.typography.headlineMedium)

        // 1. 12 Selectable Accent Color Themes
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("12 Obsidian Accent Themes", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AccentTheme.entries.forEach { theme ->
                    val selected = theme.id == accentThemeId
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(theme.primaryColor.copy(alpha = if (selected) 0.95f else 0.72f))
                            .clickable { onSelectAccentTheme(theme) }
                            .testTag("accent_theme_${theme.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = theme.displayName,
                                tint = Color(0xFF0A0A0F)
                            )
                        }
                    }
                }
            }
        }

        // 2. Connection Mode & Silent Track Keep-Alive
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SettingsInputComponent, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Audio Engine Attachment", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ConnectionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.connectionMode == mode,
                        onClick = { onSetConnectionMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
            Text(
                state.connectionMode.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Silent Track Keep-Alive", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Keeps DSP attached cleanly before playback begins",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.silentKeepAlive,
                    onCheckedChange = onSetSilentKeepAlive
                )
            }
        }

        // 3. Gemini API Key (BYOK DataStore)
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Key, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Gemini AI Key (On-Device DataStore)", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = apiKeyDraft,
                onValueChange = { apiKeyDraft = it; keySavedToast = false },
                label = { Text("Your Google Gemini API Key") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle key visibility"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (keySavedToast) "Saved securely to DataStore" else "Used only for Make Sound with Words",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (keySavedToast) StudioSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = {
                    onSaveGeminiApiKey(apiKeyDraft)
                    keySavedToast = true
                }) { Text("Save Key") }
            }
        }

        // 4. Permissions Center
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Security, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("System Permissions", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            PermissionRow("Live Spectrum Visualizer (RECORD_AUDIO)", hasMicPermission) {
                onRequestPermissionSheet(PermissionRationaleType.RECORD_AUDIO)
            }
            PermissionRow("Track Info & App Auto-Switch", hasNotificationListener) {
                onRequestPermissionSheet(PermissionRationaleType.NOTIFICATION_LISTENER)
            }
            PermissionRow("Engine & Ear Wellness Notifications", hasPostNotifications) {
                onRequestPermissionSheet(PermissionRationaleType.POST_NOTIFICATIONS)
            }
            PermissionRow("Unrestricted Background Battery", isBatteryOptimizedIgnored) {
                onRequestPermissionSheet(PermissionRationaleType.BATTERY_OPTIMIZATION)
            }
        }

        // 5. Audio Engine Diagnostics
        GlassCard(glowAccent = diagnostics.equalizerAttached) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BugReport, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("DSP Engine Diagnostics", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = onReattachEngine) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Re-attach DSP Engine")
                }
            }
            Spacer(Modifier.height(6.dp))
            DiagnosticItem("Core Engine", diagnostics.engineType)
            DiagnosticItem("Attached Session ID", diagnostics.attachedSessionId.toString())
            DiagnosticItem("Active Playback Streams", diagnostics.activeSessionsCount.toString())
            DiagnosticItem("Output Route", diagnostics.outputDevice.label)
            DiagnosticBool("31-Band EQ / DynamicsProcessing", diagnostics.equalizerAttached)
            DiagnosticBool("BassBoost Module", diagnostics.bassBoostAttached)
            DiagnosticBool("3D Virtualizer Module", diagnostics.virtualizerAttached)
            DiagnosticBool("Loudness Enhancer", diagnostics.loudnessAttached)
            DiagnosticBool("Reverb Environment", diagnostics.reverbAttached)
            DiagnosticBool("Spectrum Visualizer", diagnostics.visualizerAttached)
            diagnostics.lastError?.let { err ->
                Spacer(Modifier.height(4.dp))
                Text(err, style = MaterialTheme.typography.labelSmall, color = StudioDanger)
            }
        }

        OutlinedButton(
            onClick = onReplayOnboarding,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Show Studio Welcome Tour")
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (granted) {
            Text("Granted", style = MaterialTheme.typography.labelSmall, color = StudioSuccess)
        } else {
            OutlinedButton(onClick = onClick) { Text("Enable") }
        }
    }
}

@Composable
private fun DiagnosticItem(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun DiagnosticBool(label: String, ok: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            if (ok) "ATTACHED" else "STANDBY",
            style = MaterialTheme.typography.labelSmall,
            color = if (ok) StudioSuccess else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
