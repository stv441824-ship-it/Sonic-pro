package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioEffectState
import com.example.model.CompressorPresetMode
import com.example.model.OutputDeviceType
import com.example.model.ReverbPreset
import com.example.ui.components.EightDRadarVisualizer
import com.example.ui.components.GlassCard
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioWarning

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SoundFxScreen(
    state: AudioEffectState,
    eightDAngleDeg: Float,
    eightDPan: Float,
    outputDevice: OutputDeviceType,
    onToggleEightD: () -> Unit,
    onSetEightDSpeed: (Float) -> Unit,
    onSetEightDDepth: (Float) -> Unit,
    onSelectReverb: (ReverbPreset) -> Unit,
    onSetBassBoost: (Int) -> Unit,
    onSetSubBassPunch: (Float) -> Unit,
    onSetTrebleBoost: (Float) -> Unit,
    onSetVocalClarity: (Float) -> Unit,
    onSetVirtualizer: (Int) -> Unit,
    onSetLoudness: (Int) -> Unit,
    onSetBalanceLR: (Float) -> Unit,
    onSelectCompressorPreset: (CompressorPresetMode) -> Unit,
    onSetCompressor: (Float, Float, Float, Float, Float, Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("8D Audio & Sound FX", style = MaterialTheme.typography.headlineMedium)

        // 1. Dedicated 8D Audio Engine (360° Moving Sound)
        GlassCard(glowAccent = state.eightDEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("8D Audio Mode", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "360° orbiting stereo soundstage",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = state.eightDEnabled,
                    onCheckedChange = { onToggleEightD() },
                    modifier = Modifier.testTag("toggle_8d_audio")
                )
            }

            if (outputDevice == OutputDeviceType.SPEAKER || outputDevice == OutputDeviceType.UNKNOWN) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StudioWarning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StudioWarning.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = StudioWarning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.speaker_8d_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioWarning
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            EightDRadarVisualizer(
                enabled = state.eightDEnabled && state.masterEnabled && !state.bypassOriginal,
                angleDeg = eightDAngleDeg,
                pan = eightDPan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Rotation Speed", style = MaterialTheme.typography.labelLarge)
                Text(
                    String.format("%.1fx", state.eightDSpeed),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = state.eightDSpeed,
                onValueChange = onSetEightDSpeed,
                valueRange = 0.1f..2.0f,
                modifier = Modifier.testTag("slider_8d_speed")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Orbit Depth / Panning Width", style = MaterialTheme.typography.labelLarge)
                Text(
                    "${(state.eightDDepth * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = state.eightDDepth,
                onValueChange = onSetEightDDepth,
                valueRange = 0f..1f,
                modifier = Modifier.testTag("slider_8d_depth")
            )
        }

        // 2. Reverb / Environment Presets
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SurroundSound, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Reverb / Acoustic Environment", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReverbPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = state.reverbPreset == preset,
                        onClick = { onSelectReverb(preset) },
                        label = { Text(preset.label) },
                        modifier = Modifier.testTag("reverb_${preset.name.lowercase()}")
                    )
                }
            }
        }

        // 3. Bass Punch, Sub-Bass, Treble Boost, Spatial Width, Vocal Clarity
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Speaker, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Bass Punch & Spatial Width", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))

            FxSliderRow("Bass Boost", "${state.bassBoostStrength / 10}%") {
                Slider(
                    value = state.bassBoostStrength.toFloat(),
                    onValueChange = { onSetBassBoost(it.toInt()) },
                    valueRange = 0f..1000f
                )
            }
            FxSliderRow("Sub-Bass Punch (20–80 Hz)", "${(state.subBassPunch * 100).toInt()}%") {
                Slider(
                    value = state.subBassPunch,
                    onValueChange = onSetSubBassPunch,
                    valueRange = 0f..1f
                )
            }
            FxSliderRow("Spatial / 3D Surround Width", "${state.virtualizerStrength / 10}%") {
                Slider(
                    value = state.virtualizerStrength.toFloat(),
                    onValueChange = { onSetVirtualizer(it.toInt()) },
                    valueRange = 0f..1000f
                )
            }
        }

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.RecordVoiceOver, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Vocal Clarity & Air", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))

            FxSliderRow("Vocal Clarity / Exciter (2k–5kHz)", "${(state.vocalClarity * 100).toInt()}%") {
                Slider(
                    value = state.vocalClarity,
                    onValueChange = onSetVocalClarity,
                    valueRange = 0f..1f
                )
            }
            FxSliderRow("Treble Boost / Air (6k–20kHz)", "${(state.trebleBoost * 100).toInt()}%") {
                Slider(
                    value = state.trebleBoost,
                    onValueChange = onSetTrebleBoost,
                    valueRange = 0f..1f
                )
            }
        }

        // 4. Loudness Enhancer + Soft Limiter & L/R Balance
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeUp, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Loudness & Balance", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Soft Limiter Active",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioSuccess
                )
            }
            Spacer(Modifier.height(10.dp))

            FxSliderRow("Loudness Enhancer", "${state.loudnessEnhancerPercent}%") {
                Slider(
                    value = state.loudnessEnhancerPercent.toFloat(),
                    onValueChange = { onSetLoudness(it.toInt()) },
                    valueRange = 0f..100f
                )
            }

            val balLabel = when {
                state.balanceLR < -0.05f -> "L ${(kotlin.math.abs(state.balanceLR) * 100).toInt()}%"
                state.balanceLR > 0.05f -> "R ${(kotlin.math.abs(state.balanceLR) * 100).toInt()}%"
                else -> "Center"
            }
            FxSliderRow("Stereo Balance (L / R)", balLabel) {
                Slider(
                    value = state.balanceLR,
                    onValueChange = onSetBalanceLR,
                    valueRange = -1f..1f
                )
            }
        }

        // 5. Studio Compressor / Limiter with 12 Preset Modes
        GlassCard {
            var presetMenuExpanded by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Compressor / Limiter", style = MaterialTheme.typography.titleMedium)
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${String.format("%.1f:1", state.compressorRatio)} • ${String.format("%+.1f dB", state.compressorMakeupGainDb)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            ExposedDropdownMenuBox(
                expanded = presetMenuExpanded,
                onExpandedChange = { presetMenuExpanded = !presetMenuExpanded }
            ) {
                OutlinedTextField(
                    value = "${state.compressorPresetMode.displayName} — ${state.compressorPresetMode.description}",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Compressor Preset Mode") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = presetMenuExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                        .testTag("compressor_preset_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = presetMenuExpanded,
                    onDismissRequest = { presetMenuExpanded = false },
                    containerColor = ObsidianCardElevated
                ) {
                    CompressorPresetMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        mode.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (mode == state.compressorPresetMode) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        mode.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = {
                                onSelectCompressorPreset(mode)
                                presetMenuExpanded = false
                            },
                            modifier = Modifier.testTag("compressor_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            FxSliderRow("Threshold", "${state.compressorThresholdDb.toInt()} dB") {
                Slider(
                    value = state.compressorThresholdDb,
                    onValueChange = {
                        onSetCompressor(
                            state.compressorLowGainDb,
                            state.compressorMidGainDb,
                            state.compressorHighGainDb,
                            it,
                            state.compressorRatio,
                            state.compressorAttackMs,
                            state.compressorReleaseMs,
                            state.compressorMakeupGainDb
                        )
                    },
                    valueRange = -40f..0f,
                    modifier = Modifier.testTag("slider_compressor_threshold")
                )
            }
            FxSliderRow("Ratio", String.format("%.1f:1", state.compressorRatio)) {
                Slider(
                    value = state.compressorRatio,
                    onValueChange = {
                        onSetCompressor(
                            state.compressorLowGainDb,
                            state.compressorMidGainDb,
                            state.compressorHighGainDb,
                            state.compressorThresholdDb,
                            it,
                            state.compressorAttackMs,
                            state.compressorReleaseMs,
                            state.compressorMakeupGainDb
                        )
                    },
                    valueRange = 1f..8f,
                    modifier = Modifier.testTag("slider_compressor_ratio")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    FxSliderRow("Attack", "${String.format("%.1f", state.compressorAttackMs)} ms") {
                        Slider(
                            value = state.compressorAttackMs,
                            onValueChange = {
                                onSetCompressor(
                                    state.compressorLowGainDb,
                                    state.compressorMidGainDb,
                                    state.compressorHighGainDb,
                                    state.compressorThresholdDb,
                                    state.compressorRatio,
                                    it,
                                    state.compressorReleaseMs,
                                    state.compressorMakeupGainDb
                                )
                            },
                            valueRange = 1f..50f,
                            modifier = Modifier.testTag("slider_compressor_attack")
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    FxSliderRow("Release", "${state.compressorReleaseMs.toInt()} ms") {
                        Slider(
                            value = state.compressorReleaseMs,
                            onValueChange = {
                                onSetCompressor(
                                    state.compressorLowGainDb,
                                    state.compressorMidGainDb,
                                    state.compressorHighGainDb,
                                    state.compressorThresholdDb,
                                    state.compressorRatio,
                                    state.compressorAttackMs,
                                    it,
                                    state.compressorMakeupGainDb
                                )
                            },
                            valueRange = 20f..300f,
                            modifier = Modifier.testTag("slider_compressor_release")
                        )
                    }
                }
            }
            FxSliderRow("Makeup Gain", String.format("%+.1f dB", state.compressorMakeupGainDb)) {
                Slider(
                    value = state.compressorMakeupGainDb,
                    onValueChange = {
                        onSetCompressor(
                            state.compressorLowGainDb,
                            state.compressorMidGainDb,
                            state.compressorHighGainDb,
                            state.compressorThresholdDb,
                            state.compressorRatio,
                            state.compressorAttackMs,
                            state.compressorReleaseMs,
                            it
                        )
                    },
                    valueRange = -6f..6f,
                    modifier = Modifier.testTag("slider_compressor_makeup")
                )
            }

            FxSliderRow("Low / Mid / High Band Trims", "${String.format("%+.1f", state.compressorLowGainDb)} / ${String.format("%+.1f", state.compressorMidGainDb)} / ${String.format("%+.1f", state.compressorHighGainDb)} dB") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Slider(
                        value = state.compressorLowGainDb,
                        onValueChange = {
                            onSetCompressor(
                                it,
                                state.compressorMidGainDb,
                                state.compressorHighGainDb,
                                state.compressorThresholdDb,
                                state.compressorRatio,
                                state.compressorAttackMs,
                                state.compressorReleaseMs,
                                state.compressorMakeupGainDb
                            )
                        },
                        valueRange = -6f..6f,
                        modifier = Modifier.weight(1f)
                    )
                    Slider(
                        value = state.compressorMidGainDb,
                        onValueChange = {
                            onSetCompressor(
                                state.compressorLowGainDb,
                                it,
                                state.compressorHighGainDb,
                                state.compressorThresholdDb,
                                state.compressorRatio,
                                state.compressorAttackMs,
                                state.compressorReleaseMs,
                                state.compressorMakeupGainDb
                            )
                        },
                        valueRange = -6f..6f,
                        modifier = Modifier.weight(1f)
                    )
                    Slider(
                        value = state.compressorHighGainDb,
                        onValueChange = {
                            onSetCompressor(
                                state.compressorLowGainDb,
                                state.compressorMidGainDb,
                                it,
                                state.compressorThresholdDb,
                                state.compressorRatio,
                                state.compressorAttackMs,
                                state.compressorReleaseMs,
                                state.compressorMakeupGainDb
                            )
                        },
                        valueRange = -6f..6f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun FxSliderRow(
    label: String,
    valueText: String,
    slider: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        slider()
    }
}
