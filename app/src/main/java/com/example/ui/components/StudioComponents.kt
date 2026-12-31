package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.NowPlayingInfo
import com.example.model.StudioSampleType
import com.example.ui.GeminiUiState
import com.example.ui.PermissionRationaleType
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.StudioSuccess
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    glowAccent: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val borderColor = if (glowAccent) accent.copy(alpha = 0.55f) else accent.copy(alpha = 0.16f)
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier
        ),
        shape = shape,
        color = ObsidianCard.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

/**
 * High-performance Canvas drawing the real-time EQ spline curve + Live Spectrum Visualizer bars.
 * Remembers Path objects to prevent allocations during recomposition/redraws.
 */
@Composable
fun EqCurveAndSpectrumCanvas(
    effectiveGains31: FloatArray,
    spectrumBins: FloatArray,
    masterEnabled: Boolean,
    bypassOriginal: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val activeColor = if (masterEnabled && !bypassOriginal) accent else Color(0xFF64748B)
    val linePath = remember { Path() }
    val fillPath = remember { Path() }

    val fillBrush = remember(activeColor) {
        Brush.verticalGradient(
            colors = listOf(activeColor.copy(alpha = 0.32f), Color.Transparent)
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Draw subtle dB grid lines (-12, -6, 0, +6, +12)
        val gridSteps = 4
        for (g in 0..gridSteps) {
            val y = h * (g.toFloat() / gridSteps)
            drawLine(
                color = if (g == 2) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (g == 2) 1.5f else 1f
            )
        }

        // Draw Live Spectrum Visualizer bars softly behind the curve
        val barWidth = (w / 31f) * 0.56f
        val stepX = w / 31f
        for (i in 0 until 31) {
            val mag = spectrumBins.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            if (mag > 0.01f) {
                val barH = mag * h * 0.85f
                drawRoundRect(
                    color = secondary.copy(alpha = 0.24f),
                    topLeft = Offset(i * stepX + (stepX - barWidth) / 2f, h - barH),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }

        // Build smooth Bezier EQ response spline
        linePath.reset()
        fillPath.reset()

        val points = List(31) { idx ->
            val x = (idx / 30f) * w
            val gain = if (masterEnabled && !bypassOriginal) effectiveGains31.getOrElse(idx) { 0f } else 0f
            val normY = 0.5f - (gain.coerceIn(-15f, 15f) / 30f)
            Offset(x, normY * h)
        }

        linePath.moveTo(points.first().x, points.first().y)
        fillPath.moveTo(points.first().x, h)
        fillPath.lineTo(points.first().x, points.first().y)

        for (i in 0 until points.size - 1) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val midX = (p0.x + p1.x) / 2f
            linePath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            fillPath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
        }

        fillPath.lineTo(points.last().x, h)
        fillPath.close()

        drawPath(path = fillPath, brush = fillBrush)
        drawPath(
            path = linePath,
            color = activeColor,
            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Animated 360° 8D Spatial Radar Ring synced in real time with L/R panning angle.
 */
@Composable
fun EightDRadarVisualizer(
    enabled: Boolean,
    angleDeg: Float,
    pan: Float,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = (size.minDimension / 2f) - 18f

            // Concentric radar rings
            val ringColor = if (enabled) accent else Color.White.copy(alpha = 0.25f)
            listOf(0.45f, 0.72f, 1.0f).forEachIndexed { idx, factor ->
                drawCircle(
                    color = ringColor.copy(alpha = if (enabled) 0.22f + idx * 0.1f else 0.12f),
                    radius = maxR * factor,
                    center = Offset(cx, cy),
                    style = Stroke(width = if (idx == 2) 3f else 1.5f)
                )
            }

            // Crosshair L/R & F/B axes
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(cx - maxR, cy),
                end = Offset(cx + maxR, cy),
                strokeWidth = 1.5f
            )
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(cx, cy - maxR),
                end = Offset(cx, cy + maxR),
                strokeWidth = 1.5f
            )

            if (enabled) {
                val rad = (angleDeg - 90f) * (PI / 180.0)
                val orbitR = maxR * 0.86f
                val dotX = cx + (cos(rad) * orbitR).toFloat()
                val dotY = cy + (sin(rad) * orbitR).toFloat()

                // Trailing arc glow
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, secondary.copy(alpha = 0.5f), accent),
                        center = Offset(cx, cy)
                    ),
                    startAngle = angleDeg - 140f,
                    sweepAngle = 55f,
                    useCenter = false,
                    topLeft = Offset(cx - orbitR, cy - orbitR),
                    size = Size(orbitR * 2, orbitR * 2),
                    style = Stroke(width = 7f, cap = StrokeCap.Round)
                )

                // Outer halo
                drawCircle(
                    color = accent.copy(alpha = 0.35f),
                    radius = 22f,
                    center = Offset(dotX, dotY)
                )
                // Core orbiting sound orb
                drawCircle(
                    color = accent,
                    radius = 10f,
                    center = Offset(dotX, dotY)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ObsidianCardElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = "8D Spatial Headphones",
                    tint = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            val panLabel = when {
                !enabled -> "8D OFF"
                pan < -0.25f -> "L ${(kotlin.math.abs(pan) * 100).toInt()}%"
                pan > 0.25f -> "R ${(kotlin.math.abs(pan) * 100).toInt()}%"
                else -> "CENTER"
            }
            Text(
                text = panLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MiniPlayerBar(
    nowPlaying: NowPlayingInfo,
    activeSample: StudioSampleType?,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPlaying = activeSample != null || nowPlaying.isPlaying
    val title = activeSample?.title ?: nowPlaying.title
    val subtitle = if (activeSample != null) "Sound Studio • ${activeSample.subtitle}" else nowPlaying.artist
    val accent = MaterialTheme.colorScheme.primary

    val infiniteTransition = rememberInfiniteTransition(label = "mini_bars")
    val barPulse by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
        label = "bar_pulse"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianCardElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = if (isPlaying) 0.4f else 0.14f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Now playing indicator",
                    tint = if (isPlaying) accent.copy(alpha = barPulse) else accent.copy(alpha = 0.6f),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onPlayPause,
                modifier = Modifier.testTag("mini_player_play_pause")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = accent
                )
            }
            IconButton(
                onClick = onNext,
                modifier = Modifier.testTag("mini_player_next")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next track or sample",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeminiSoundWordsSheet(
    apiKey: String,
    geminiState: GeminiUiState,
    onGenerate: (prompt: String, keyInput: String) -> Unit,
    onTogglePreview: (Boolean) -> Unit,
    onApplySave: () -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit
) {
    var promptText by remember { mutableStateOf("") }
    var keyInput by remember(apiKey) { mutableStateOf(apiKey) }
    val examples = listOf(
        "8D concert vibe with heavy bass",
        "Punchy boom bass with crisp vocals",
        "Warm late-night lo-fi vinyl chill",
        "Competitive FPS footsteps & wide stage"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text("Make Sound with Words", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                "Describe the sound profile you want. Gemini AI generates a custom EQ, Sound FX, Reverb, and 8D Spatial preset.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                label = { Text("Describe your ideal sound...") },
                placeholder = { Text("e.g., 8D concert vibe with heavy bass") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gemini_prompt_input"),
                minLines = 2
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                examples.forEach { sample ->
                    FilterChip(
                        selected = promptText == sample,
                        onClick = { promptText = sample },
                        label = { Text(sample, style = MaterialTheme.typography.bodyMedium) }
                    )
                }
            }

            if (apiKey.isBlank()) {
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text("Gemini API Key (saved locally in DataStore)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_key_inline_input")
                )
            }

            when (geminiState) {
                is GeminiUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Designing acoustic curve with Gemini...")
                    }
                }
                is GeminiUiState.Error -> {
                    Text(
                        geminiState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                is GeminiUiState.PreviewReady -> {
                    GlassCard(glowAccent = true) {
                        Text(geminiState.preset.name, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            geminiState.preset.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "8D: ${if (geminiState.preset.eightDEnabled) "ON (${geminiState.preset.eightDSpeed}x)" else "OFF"} • Reverb: ${geminiState.preset.reverbPreset.label} • Bass: ${geminiState.preset.bassBoostStrength / 10}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Live Audio Preview", style = MaterialTheme.typography.labelLarge)
                            Switch(
                                checked = geminiState.isPreviewing,
                                onCheckedChange = onTogglePreview
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDiscard,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Discard")
                            }
                            Button(
                                onClick = {
                                    onApplySave()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gemini_apply_button")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Apply & Save")
                            }
                        }
                    }
                }
                GeminiUiState.Idle -> Unit
            }

            if (geminiState !is GeminiUiState.PreviewReady) {
                Button(
                    onClick = { onGenerate(promptText.ifBlank { examples.first() }, keyInput) },
                    enabled = geminiState !is GeminiUiState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("gemini_generate_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Generate Sonic Preset")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionExplanationSheet(
    type: PermissionRationaleType,
    onGrant: () -> Unit,
    onDismiss: () -> Unit
) {
    val (icon, title, body, cta) = when (type) {
        PermissionRationaleType.RECORD_AUDIO -> listOf(
            Icons.Rounded.Mic,
            "Live Spectrum Visualizer",
            "Android's Visualizer API requires Microphone permission solely to read your device's audio output mix FFT frequencies. Sonic 31 Pro never records or transmits audio.",
            "Enable Visualizer"
        )
        PermissionRationaleType.NOTIFICATION_LISTENER -> listOf(
            Icons.Rounded.GraphicEq,
            "Track Sync & App Auto-Switch",
            "Allow Notification Listener access so Sonic 31 Pro can show the current Spotify or YouTube track in the Mini-Player and switch EQ presets automatically per app.",
            "Open Notification Access"
        )
        PermissionRationaleType.POST_NOTIFICATIONS -> listOf(
            Icons.Rounded.NotificationsActive,
            "Engine Controls & Ear Reminders",
            "Notifications keep the persistent equalizer controls in your shade and deliver healthy listening break reminders.",
            "Allow Notifications"
        )
        PermissionRationaleType.BATTERY_OPTIMIZATION -> listOf(
            Icons.Rounded.BatteryChargingFull,
            "Uninterrupted Background DSP",
            "Exempting Sonic 31 Pro from aggressive battery killing prevents Android from stopping your EQ and 8D Audio effects while your screen is off.",
            "Allow Background Engine"
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianCard) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon as androidx.compose.ui.graphics.vector.ImageVector,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(title as String, style = MaterialTheme.typography.titleLarge)
            Text(
                body as String,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Not Now")
                }
                Button(onClick = { onGrant(); onDismiss() }, modifier = Modifier.weight(1f)) {
                    Text(cta as String)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun PresetShareQrDialog(
    presetName: String,
    jsonPayload: String,
    generateQr: suspend (String) -> Bitmap?,
    onDismiss: () -> Unit
) {
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(jsonPayload) {
        qrBitmap = generateQr(jsonPayload)
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(glowAccent = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Share: $presetName", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap!!.asImageBitmap(),
                        contentDescription = "Preset QR Code",
                        modifier = Modifier.size(190.dp)
                    )
                } else {
                    CircularProgressIndicator()
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    clipboard.setText(AnnotatedString(jsonPayload))
                    copied = true
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (copied) StudioSuccess else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(if (copied) "JSON Copied to Clipboard" else "Copy Preset JSON")
            }
        }
    }
}
