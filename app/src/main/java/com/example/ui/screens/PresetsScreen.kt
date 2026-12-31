package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AutoEqProfile
import com.example.model.EqPreset
import com.example.model.StudioSampleType
import com.example.ui.components.GlassCard
import com.example.ui.components.PresetShareQrDialog
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StudioSuccess

private enum class PresetsSection(val label: String) {
    PRESETS("Presets"),
    AUTOEQ("AutoEQ"),
    STUDIO("Sound Studio"),
    HEARING("Tune by Ear")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetsScreen(
    presets: List<EqPreset>,
    activePresetId: String,
    autoEqProfiles: List<AutoEqProfile>,
    activeAutoEq: AutoEqProfile?,
    activeSample: StudioSampleType?,
    isTonePlaying: Boolean,
    onApplyPreset: (EqPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onSelectAutoEq: (AutoEqProfile?) -> Unit,
    onImportAutoEqText: (String, String) -> Boolean,
    onOpenGeminiSheet: () -> Unit,
    onExportJson: (EqPreset) -> String,
    onImportJson: (String) -> Boolean,
    generateQr: suspend (String) -> Bitmap?,
    onToggleSample: (StudioSampleType) -> Unit,
    onPlayHearingTone: (Int, Float, Int) -> Unit,
    onStopHearingTone: () -> Unit,
    onSaveHearingCurve: (List<Float>) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by remember { mutableStateOf(PresetsSection.PRESETS) }
    var sharePresetTarget by remember { mutableStateOf<EqPreset?>(null) }
    var showImportJsonDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Studio Library", style = MaterialTheme.typography.headlineMedium)
            OutlinedButton(onClick = { showImportJsonDialog = true }) {
                Text("Import JSON")
            }
        }

        // Section switcher chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PresetsSection.entries) { sec ->
                FilterChip(
                    selected = activeSection == sec,
                    onClick = { activeSection = sec },
                    label = { Text(sec.label) },
                    modifier = Modifier.testTag("section_${sec.name.lowercase()}")
                )
            }
        }

        when (activeSection) {
            PresetsSection.PRESETS -> {
                PresetsGridSection(
                    presets = presets,
                    activePresetId = activePresetId,
                    onApplyPreset = onApplyPreset,
                    onDeleteCustomPreset = onDeleteCustomPreset,
                    onSharePreset = { sharePresetTarget = it },
                    onOpenGeminiSheet = onOpenGeminiSheet,
                    modifier = Modifier.weight(1f)
                )
            }
            PresetsSection.AUTOEQ -> {
                AutoEqSection(
                    profiles = autoEqProfiles,
                    activeAutoEq = activeAutoEq,
                    onSelectAutoEq = onSelectAutoEq,
                    onImportAutoEqText = onImportAutoEqText,
                    modifier = Modifier.weight(1f)
                )
            }
            PresetsSection.STUDIO -> {
                SoundStudioSection(
                    activeSample = activeSample,
                    onToggleSample = onToggleSample,
                    modifier = Modifier.weight(1f)
                )
            }
            PresetsSection.HEARING -> {
                HearingTestSection(
                    isTonePlaying = isTonePlaying,
                    onPlayTone = onPlayHearingTone,
                    onStopTone = onStopHearingTone,
                    onSaveCurve = onSaveHearingCurve,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    sharePresetTarget?.let { target ->
        PresetShareQrDialog(
            presetName = target.name,
            jsonPayload = onExportJson(target),
            generateQr = { generateQr(it) },
            onDismiss = { sharePresetTarget = null }
        )
    }

    if (showImportJsonDialog) {
        var jsonInput by remember { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showImportJsonDialog = false },
            title = { Text("Import Preset JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it; errorMsg = null },
                        label = { Text("Paste exported preset JSON") },
                        minLines = 4
                    )
                    errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (onImportJson(jsonInput)) {
                        showImportJsonDialog = false
                    } else {
                        errorMsg = "Invalid preset JSON format."
                    }
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportJsonDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PresetsGridSection(
    presets: List<EqPreset>,
    activePresetId: String,
    onApplyPreset: (EqPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onSharePreset: (EqPreset) -> Unit,
    onOpenGeminiSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            GlassCard(
                glowAccent = true,
                onClick = onOpenGeminiSheet,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_gemini_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Make Sound with Words", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Ask Gemini AI for presets, 8D spatial vibes & reverb",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        items(presets, key = { it.id }) { preset ->
            val isSelected = preset.id == activePresetId
            val artRes = when (preset.artworkKey) {
                "bass" -> R.drawable.img_preset_bass
                "spatial" -> R.drawable.img_preset_spatial
                else -> R.drawable.img_preset_studio
            }
            val previewPainter = if (LocalInspectionMode.current) painterResource(artRes) else null

            Surface(
                onClick = { onApplyPreset(preset) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preset_card_${preset.id}")
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    ) {
                        AsyncImage(
                            model = artRes,
                            contentDescription = preset.name,
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.92f))
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(onClick = { onSharePreset(preset) }) {
                                Icon(Icons.Rounded.QrCode2, contentDescription = "Share QR / JSON", tint = Color.White)
                            }
                            if (preset.isCustom) {
                                IconButton(onClick = { onDeleteCustomPreset(preset.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete Preset", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    "${preset.category}${if (preset.eightDEnabled) " • 8D Orbit" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Active preset",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Text(
                        text = preset.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoEqSection(
    profiles: List<AutoEqProfile>,
    activeAutoEq: AutoEqProfile?,
    onSelectAutoEq: (AutoEqProfile?) -> Unit,
    onImportAutoEqText: (String, String) -> Boolean,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current
    var importFeedback by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val ok = onImportAutoEqText("Imported Headphone", text)
                importFeedback = if (ok) "AutoEQ profile loaded!" else "Unsupported AutoEQ format (expects GraphicEQ line)."
            }
        }
    }

    val filtered = remember(profiles, query) {
        if (query.isBlank()) profiles
        else profiles.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.brand.contains(query, ignoreCase = true) ||
                it.type.contains(query, ignoreCase = true)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, "Clear search")
                    }
                }
            },
            label = { Text("Search headphones (Sony, AirPods, Sennheiser...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activeAutoEq?.let { "Active: ${it.name}" } ?: "No headphone correction active",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (activeAutoEq != null) {
                    TextButton(onClick = { onSelectAutoEq(null) }) { Text("Clear") }
                }
                OutlinedButton(onClick = { filePicker.launch(arrayOf("text/*")) }) {
                    Icon(Icons.Rounded.FileOpen, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import .txt")
                }
            }
        }

        importFeedback?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.id }) { profile ->
                val selected = activeAutoEq?.id == profile.id
                GlassCard(
                    glowAccent = selected,
                    onClick = { onSelectAutoEq(if (selected) null else profile) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Headphones, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(profile.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${profile.brand} • ${profile.type} • Preamp ${profile.preampDb} dB",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (selected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = StudioSuccess)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundStudioSection(
    activeSample: StudioSampleType?,
    onToggleSample: (StudioSampleType) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "Audition real-time synthesized tracks directly through Sonic 31 Pro's DSP & 8D Engine.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(StudioSampleType.entries) { sample ->
            val playing = activeSample == sample
            GlassCard(
                glowAccent = playing,
                onClick = { onToggleSample(sample) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Rounded.MusicNote,
                            null,
                            tint = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(sample.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                sample.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { onToggleSample(sample) }) {
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "Stop sample" else "Play sample",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HearingTestSection(
    isTonePlaying: Boolean,
    onPlayTone: (Int, Float, Int) -> Unit,
    onStopTone: () -> Unit,
    onSaveCurve: (List<Float>) -> Unit,
    modifier: Modifier = Modifier
) {
    val testFreqs = listOf(250, 500, 1000, 2000, 4000, 8000, 12000)
    var step by remember { mutableIntStateOf(0) }
    var toneLevel by remember { mutableFloatStateOf(0.18f) }
    val thresholds = remember { mutableStateListOf(0f, 0f, 0f, 0f, 0f, 0f, 0f) }
    var savedMsg by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard(glowAccent = isTonePlaying) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Hearing, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Tune by Ear Calibration", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Step ${step + 1} of ${testFreqs.size}: Testing ${testFreqs[step]} Hz. Adjust volume until you can barely hear the pure tone cleanly, then tap Record.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Tone Level: ${(toneLevel * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Slider(
                value = toneLevel,
                onValueChange = {
                    toneLevel = it
                    if (isTonePlaying) onPlayTone(testFreqs[step], it, 0)
                },
                valueRange = 0.02f..0.55f
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        if (isTonePlaying) onStopTone() else onPlayTone(testFreqs[step], toneLevel, 0)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isTonePlaying) "Stop Tone" else "Play ${testFreqs[step]} Hz")
                }
                Button(
                    onClick = {
                        onStopTone()
                        // Convert threshold sensitivity to gentle compensation dB (-3..+6 dB)
                        val compDb = ((toneLevel - 0.16f) * 20f).coerceIn(-3f, 6f)
                        thresholds[step] = compDb
                        if (step < testFreqs.lastIndex) {
                            step++
                            savedMsg = false
                        } else {
                            // Map 7 tested points to 10-band curve
                            val tenBand = listOf(
                                thresholds[0] * 0.5f,
                                thresholds[0] * 0.7f,
                                thresholds[0] * 0.9f,
                                thresholds[0],
                                thresholds[1],
                                thresholds[2],
                                thresholds[3],
                                thresholds[4],
                                thresholds[5],
                                thresholds[6]
                            )
                            onSaveCurve(tenBand)
                            savedMsg = true
                            step = 0
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (step < testFreqs.lastIndex) "Record & Next" else "Generate Ear Curve")
                }
            }
            if (savedMsg) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Personalized 'My Ear Curve' preset created and applied!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioSuccess
                )
            }
        }
    }
}
