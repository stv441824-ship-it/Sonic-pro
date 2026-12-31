package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioEffectState
import com.example.model.AutoEqProfile
import com.example.model.BAND_FREQUENCIES_31
import com.example.model.BAND_INDICES_10
import com.example.model.BAND_INDICES_15
import com.example.model.EqMode
import com.example.model.ParametricFilter
import com.example.model.ParametricFilterType
import com.example.model.computeEffective31BandGains
import com.example.model.formatFrequencyHz
import com.example.ui.PermissionRationaleType
import com.example.ui.components.EqCurveAndSpectrumCanvas
import com.example.ui.components.GlassCard
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.StudioSuccess
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun EqualizerScreen(
    state: AudioEffectState,
    activeAutoEq: AutoEqProfile?,
    spectrumBins: FloatArray,
    hasMicPermission: Boolean,
    isFullScreenEq: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onToggleMaster: () -> Unit,
    onSetBypassHold: (Boolean) -> Unit,
    onSelectEqMode: (EqMode) -> Unit,
    onTogglePrecision: () -> Unit,
    onSetBandGain: (Int, Float) -> Unit,
    onSetPreamp: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
    onSavePreset: (String) -> Unit,
    onToggleFullScreen: () -> Unit,
    onOpenGeminiSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestMicPermission: (PermissionRationaleType) -> Unit,
    onAddPeqFilter: () -> Unit,
    onUpdatePeqFilter: (ParametricFilter) -> Unit,
    onDeletePeqFilter: (String) -> Unit,
    isVoiceListening: Boolean = false,
    isVoiceProcessing: Boolean = false,
    voiceTranscript: String = "",
    onVoiceMicClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showSaveDialog by remember { mutableStateOf(false) }

    val effectiveGains31 by remember(state, activeAutoEq) {
        derivedStateOf { state.computeEffective31BandGains(activeAutoEq) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        // Top Bar: Master Power + Active Preset Pill + Hold-to-Compare A/B + Quick Settings
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onToggleMaster,
                shape = CircleShape,
                color = if (state.masterEnabled) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                } else {
                    ObsidianCardElevated
                },
                border = BorderStroke(
                    1.5.dp,
                    if (state.masterEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.15f)
                ),
                modifier = Modifier.testTag("master_power_button")
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Master DSP Power",
                        tint = if (state.masterEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                onClick = onOpenGeminiSheet,
                shape = RoundedCornerShape(14.dp),
                color = ObsidianCardElevated,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("active_preset_pill")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "AI Sound Designer",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.bypassOriginal) "ORIGINAL (BYPASS)" else state.activePresetName,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeAutoEq?.let { "AutoEQ: ${it.name}" } ?: "Tap for AI Sound Words",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Hold-to-Compare A/B Original Button
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (state.bypassOriginal) {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
                } else {
                    ObsidianCardElevated
                },
                border = BorderStroke(
                    1.dp,
                    if (state.bypassOriginal) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.14f)
                ),
                modifier = Modifier
                    .height(48.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onSetBypassHold(true)
                                tryAwaitRelease()
                                onSetBypassHold(false)
                            }
                        )
                    }
                    .testTag("ab_compare_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CompareArrows,
                        contentDescription = "Hold to compare original audio",
                        modifier = Modifier.size(18.dp),
                        tint = if (state.bypassOriginal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("A/B", style = MaterialTheme.typography.labelLarge)
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("quick_settings_shortcut")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Quick Settings"
                )
            }
        }

        // Mode Switcher + Precision + Undo/Redo/Reset/Save/FullScreen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EqMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.eqMode == mode,
                    onClick = { onSelectEqMode(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("eq_mode_${mode.name.lowercase()}")
                )
            }
            FilterChip(
                selected = state.precisionMode,
                onClick = onTogglePrecision,
                label = { Text("0.1dB", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("precision_mode_toggle")
            )
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
            }
            IconButton(onClick = onReset) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset EQ")
            }
            IconButton(onClick = { showSaveDialog = true }) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save Preset")
            }
            IconButton(onClick = onToggleFullScreen) {
                Icon(
                    imageVector = if (isFullScreenEq) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = "Toggle Fullscreen EQ"
                )
            }
        }

        // Main EQ Canvas + Faders (Graphic EQ or Parametric EQ)
        if (state.eqMode == EqMode.PARAMETRIC) {
            GlassCard(
                glowAccent = state.masterEnabled && !state.bypassOriginal,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                EqCurveAndSpectrumCanvas(
                    effectiveGains31 = effectiveGains31,
                    spectrumBins = spectrumBins,
                    masterEnabled = state.masterEnabled,
                    bypassOriginal = state.bypassOriginal,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Parametric Filters (${state.parametricFilters.size}/10)",
                    style = MaterialTheme.typography.titleMedium
                )
                Button(
                    onClick = onAddPeqFilter,
                    modifier = Modifier.testTag("add_peq_filter_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Band")
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.parametricFilters, key = { it.id }) { filter ->
                    ParametricFilterCard(
                        filter = filter,
                        onUpdate = onUpdatePeqFilter,
                        onDelete = { onDeletePeqFilter(filter.id) }
                    )
                }
            }
        } else {
            // Graphic EQ (10-band, 15-band, or 31-band) with real-time curve blended seamlessly behind glowing sliders
            val indices = when (state.eqMode) {
                EqMode.TEN_BAND -> BAND_INDICES_10
                EqMode.FIFTEEN_BAND -> BAND_INDICES_15
                else -> (0 until 31).toList()
            }

            GlassCard(
                glowAccent = state.masterEnabled && !state.bypassOriginal,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Real-time EQ Curve + Spectrum Visualizer seamlessly behind sliders
                    EqCurveAndSpectrumCanvas(
                        effectiveGains31 = effectiveGains31,
                        spectrumBins = spectrumBins,
                        masterEnabled = state.masterEnabled,
                        bypassOriginal = state.bypassOriginal,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 26.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (state.eqMode == EqMode.THIRTY_ONE_BAND) {
                                    Modifier.horizontalScroll(rememberScrollState())
                                } else {
                                    Modifier
                                }
                            ),
                        horizontalArrangement = if (state.eqMode == EqMode.THIRTY_ONE_BAND) {
                            Arrangement.spacedBy(4.dp)
                        } else {
                            Arrangement.SpaceEvenly
                        }
                    ) {
                        indices.forEach { bandIdx ->
                            val gain = state.bandGainsDb.getOrElse(bandIdx) { 0f }
                            val freqHz = BAND_FREQUENCIES_31[bandIdx]
                            VerticalGlowingFader(
                                freqLabel = formatFrequencyHz(freqHz),
                                gainDb = gain,
                                enabled = state.masterEnabled && !state.bypassOriginal,
                                precisionMode = state.precisionMode,
                                onGainChange = { newGain -> onSetBandGain(bandIdx, newGain) },
                                modifier = if (state.eqMode == EqMode.THIRTY_ONE_BAND) {
                                    Modifier.width(34.dp).fillMaxHeight()
                                } else {
                                    Modifier.weight(1f).fillMaxHeight()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Preamp + Optional Mic Visualizer chip
        if (!isFullScreenEq) {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Preamp", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(10.dp))
                    Slider(
                        value = state.preampGainDb,
                        onValueChange = onSetPreamp,
                        valueRange = -12f..12f,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = String.format("%+.1f dB", state.preampGainDb),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!hasMicPermission) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Enable live spectrum visualizer",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { onRequestMicPermission(PermissionRationaleType.RECORD_AUDIO) }) {
                            Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Enable")
                        }
                    }
                }
            }
        }
        } // end Column

        // Live Voice Listening / Gemini Processing status pill + Floating Mic Button
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 16.dp,
                    bottom = if (isFullScreenEq) 16.dp else if (!hasMicPermission) 118.dp else 78.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isVoiceListening || isVoiceProcessing) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCardElevated,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = when {
                            isVoiceProcessing -> "Gemini tuning: \"$voiceTranscript\""
                            voiceTranscript.isNotBlank() -> voiceTranscript
                            else -> "Listening (Hindi / Hinglish / EN)..."
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            FloatingActionButton(
                onClick = onVoiceMicClick,
                shape = CircleShape,
                containerColor = if (isVoiceListening) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                contentColor = Color(0xFF06080D),
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .size(56.dp)
                    .testTag("voice_eq_mic_fab")
            ) {
                when {
                    isVoiceProcessing -> CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = Color(0xFF06080D)
                    )
                    isVoiceListening -> Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Stop voice listening"
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Voice to EQ (Hindi, Hinglish, English)"
                    )
                }
            }
        }
    } // end Box

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save EQ Preset") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSavePreset(presetName)
                    showSaveDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun VerticalGlowingFader(
    freqLabel: String,
    gainDb: Float,
    enabled: Boolean,
    precisionMode: Boolean,
    onGainChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val activeColor = if (enabled) accent else Color(0xFF64748B)

    Column(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (precisionMode) String.format("%+.1f", gainDb) else String.format("%+.0f", gainDb),
            style = MaterialTheme.typography.labelSmall,
            color = if (gainDb != 0f && enabled) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(enabled) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val norm = 1f - (change.position.y / h).coerceIn(0f, 1f)
                        val db = (norm * 24f) - 12f
                        onGainChange(db)
                    }
                }
                .pointerInput(enabled) {
                    detectTapGestures(
                        onDoubleTap = { onGainChange(0f) },
                        onTap = { pos ->
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val norm = 1f - (pos.y / h).coerceIn(0f, 1f)
                            onGainChange((norm * 24f) - 12f)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val trackW = 6f
                val h = size.height
                val norm = ((gainDb + 12f) / 24f).coerceIn(0f, 1f)
                val thumbY = h * (1f - norm)
                val midY = h * 0.5f

                // Track background
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.12f),
                    topLeft = Offset(cx - trackW / 2f, 8f),
                    size = Size(trackW, h - 16f),
                    cornerRadius = CornerRadius(3f, 3f)
                )

                // Active gain bar from 0dB center
                val barTop = minOf(midY, thumbY)
                val barH = kotlin.math.abs(thumbY - midY).coerceAtLeast(2f)
                drawRoundRect(
                    color = activeColor.copy(alpha = 0.85f),
                    topLeft = Offset(cx - trackW / 2f, barTop),
                    size = Size(trackW, barH),
                    cornerRadius = CornerRadius(3f, 3f)
                )

                // Glow halo & thumb knob
                drawCircle(
                    color = activeColor.copy(alpha = 0.28f),
                    radius = 16f,
                    center = Offset(cx, thumbY)
                )
                drawCircle(
                    color = activeColor,
                    radius = 9f,
                    center = Offset(cx, thumbY)
                )
            }
        }

        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun ParametricFilterCard(
    filter: ParametricFilter,
    onUpdate: (ParametricFilter) -> Unit,
    onDelete: () -> Unit
) {
    // Log slider position 0..1 mapped to 20Hz..20000Hz
    val logMin = ln(20f)
    val logMax = ln(20000f)
    val freqNorm = ((ln(filter.frequencyHz.coerceIn(20f, 20000f)) - logMin) / (logMax - logMin)).coerceIn(0f, 1f)

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ParametricFilterType.entries.forEach { t ->
                    FilterChip(
                        selected = filter.type == t,
                        onClick = { onUpdate(filter.copy(type = t)) },
                        label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete PEQ filter", tint = MaterialTheme.colorScheme.error)
            }
        }

        Text(
            "Freq: ${filter.frequencyHz.toInt()} Hz  •  Gain: ${String.format("%+.1f dB", filter.gainDb)}  •  Q: ${String.format("%.2f", filter.qFactor)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )

        Slider(
            value = freqNorm,
            onValueChange = { v ->
                val hz = kotlin.math.exp(logMin + v * (logMax - logMin))
                onUpdate(filter.copy(frequencyHz = hz))
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Gain", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = filter.gainDb,
                    onValueChange = { onUpdate(filter.copy(gainDb = it)) },
                    valueRange = -12f..12f
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Q Factor", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = filter.qFactor,
                    onValueChange = { onUpdate(filter.copy(qFactor = it)) },
                    valueRange = 0.3f..10f
                )
            }
        }
    }
}
