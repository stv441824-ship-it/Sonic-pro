package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SonicApplication
import com.example.audio.SonicNotificationListenerService
import com.example.model.AccentTheme
import com.example.model.AudioEffectState
import com.example.model.AutoEqProfile
import com.example.model.AutoSwitchRule
import com.example.model.CompressorPresetMode
import com.example.model.ConnectionMode
import com.example.model.DiagnosticStatus
import com.example.model.EqMode
import com.example.model.EqPreset
import com.example.model.NowPlayingInfo
import com.example.model.OutputDeviceType
import com.example.model.ParametricFilter
import com.example.model.ParametricFilterType
import com.example.model.ReverbPreset
import com.example.model.StudioSampleType
import com.example.model.interpolate10To31
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface GeminiUiState {
    data object Idle : GeminiUiState
    data object Loading : GeminiUiState
    data class PreviewReady(
        val preset: EqPreset,
        val isPreviewing: Boolean,
        val previousState: AudioEffectState
    ) : GeminiUiState
    data class Error(val message: String) : GeminiUiState
}

enum class PermissionRationaleType {
    RECORD_AUDIO,
    NOTIFICATION_LISTENER,
    POST_NOTIFICATIONS,
    BATTERY_OPTIMIZATION
}

class SonicViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as SonicApplication).container

    val effectState: StateFlow<AudioEffectState> = container.effectState
    val spectrumBins: StateFlow<FloatArray> = container.dspEngine.spectrumBins
    val eightDAngleDeg: StateFlow<Float> = container.dspEngine.eightDAngleDeg
    val eightDPan: StateFlow<Float> = container.dspEngine.eightDPan
    val outputDevice: StateFlow<OutputDeviceType> = container.dspEngine.outputDevice
    val diagnostics: StateFlow<DiagnosticStatus> = container.dspEngine.diagnostics

    val allPresets: StateFlow<List<EqPreset>> = container.allPresets
    val autoEqProfiles: StateFlow<List<AutoEqProfile>> = container.autoEqProfiles
    val activeAutoEq: StateFlow<AutoEqProfile?> = container.activeAutoEq
    val autoSwitchRules: StateFlow<List<AutoSwitchRule>> = container.autoSwitchRules
    val geminiApiKey: StateFlow<String> = container.geminiApiKey
    val accentThemeId: StateFlow<String> = container.accentThemeId
    val onboardingDone: StateFlow<Boolean> = container.onboardingDone
    val remindersEnabled: StateFlow<Boolean> = container.remindersEnabled
    val reminderIntervalMin: StateFlow<Int> = container.reminderIntervalMin
    val listeningMinutesToday: StateFlow<Int> = container.listeningMinutesToday
    val sleepTimerRemainingSec: StateFlow<Int?> = container.sleepTimerRemainingSec
    val earRestAlertVisible: StateFlow<Boolean> = container.earRestAlertVisible

    val activeSample: StateFlow<StudioSampleType?> = container.soundStudioPlayer.activeSample
    val isTonePlaying: StateFlow<Boolean> = container.soundStudioPlayer.isTonePlaying
    val nowPlaying: StateFlow<NowPlayingInfo> = SonicNotificationListenerService.nowPlaying

    private val _geminiState = MutableStateFlow<GeminiUiState>(GeminiUiState.Idle)
    val geminiState: StateFlow<GeminiUiState> = _geminiState.asStateFlow()

    private val _activePermissionSheet = MutableStateFlow<PermissionRationaleType?>(null)
    val activePermissionSheet: StateFlow<PermissionRationaleType?> = _activePermissionSheet.asStateFlow()

    private val _isFullScreenEq = MutableStateFlow(false)
    val isFullScreenEq: StateFlow<Boolean> = _isFullScreenEq.asStateFlow()

    val voiceStatusEvents = container.voiceStatusEvents

    private val _isVoiceListening = MutableStateFlow(false)
    val isVoiceListening: StateFlow<Boolean> = _isVoiceListening.asStateFlow()

    private val _isVoiceProcessing = MutableStateFlow(false)
    val isVoiceProcessing: StateFlow<Boolean> = _isVoiceProcessing.asStateFlow()

    private val _voiceTranscript = MutableStateFlow("")
    val voiceTranscript: StateFlow<String> = _voiceTranscript.asStateFlow()

    fun setUiVisible(visible: Boolean) {
        container.dspEngine.setUiVisibility(visible)
    }

    fun toggleFullScreenEq() {
        _isFullScreenEq.value = !_isFullScreenEq.value
    }

    fun showPermissionSheet(type: PermissionRationaleType?) {
        _activePermissionSheet.value = type
    }

    fun toggleMasterPower() = container.toggleMasterPower()
    fun setBypassHold(holding: Boolean) = container.setBypassHold(holding)
    fun toggleBypass() = container.toggleBypass()
    fun undo() = container.undo()
    fun redo() = container.redo()
    fun canUndo(): Boolean = container.canUndo()
    fun canRedo(): Boolean = container.canRedo()

    fun resetEq() {
        container.updateEffectState {
            it.copy(
                bandGainsDb = List(31) { 0f },
                preampGainDb = 0f,
                activePresetId = "studio_ref",
                activePresetName = "Custom Flat"
            )
        }
    }

    fun setEqMode(mode: EqMode) {
        container.updateEffectState(recordUndo = false) { it.copy(eqMode = mode) }
    }

    fun togglePrecisionMode() {
        container.updateEffectState(recordUndo = false) { it.copy(precisionMode = !it.precisionMode) }
    }

    fun setBandGain(index31: Int, gainDb: Float) {
        val precision = effectState.value.precisionMode
        val snapped = if (precision) {
            (kotlin.math.round(gainDb * 10f) / 10f)
        } else {
            (kotlin.math.round(gainDb * 2f) / 2f)
        }.coerceIn(-12f, 12f)

        container.updateEffectState(recordUndo = false) { state ->
            val updated = state.bandGainsDb.toMutableList()
            if (index31 in updated.indices) {
                updated[index31] = snapped
            }
            state.copy(
                bandGainsDb = updated,
                activePresetName = "Custom"
            )
        }
    }

    fun commitUndoSnapshot() {
        // Trigger a no-op state copy if needed or handled by discrete controls
    }

    fun setPreamp(db: Float) {
        container.updateEffectState(recordUndo = false) { it.copy(preampGainDb = db.coerceIn(-12f, 12f)) }
    }

    fun addParametricFilter() {
        container.updateEffectState { state ->
            if (state.parametricFilters.size >= 10) return@updateEffectState state
            val newFilter = ParametricFilter(
                id = "peq_${System.currentTimeMillis()}",
                frequencyHz = 1000f,
                gainDb = 0f,
                qFactor = 1.4f,
                type = ParametricFilterType.PEAKING
            )
            state.copy(parametricFilters = state.parametricFilters + newFilter)
        }
    }

    fun updateParametricFilter(filter: ParametricFilter) {
        container.updateEffectState(recordUndo = false) { state ->
            state.copy(
                parametricFilters = state.parametricFilters.map {
                    if (it.id == filter.id) filter else it
                }
            )
        }
    }

    fun deleteParametricFilter(filterId: String) {
        container.updateEffectState { state ->
            state.copy(parametricFilters = state.parametricFilters.filterNot { it.id == filterId })
        }
    }

    // Sound FX & 8D Audio controls
    fun toggleEightD() = container.toggleEightD()

    fun setEightDSpeed(speed: Float) {
        container.updateEffectState(recordUndo = false) {
            it.copy(eightDSpeed = speed.coerceIn(0.1f, 2.0f))
        }
    }

    fun setEightDDepth(depth: Float) {
        container.updateEffectState(recordUndo = false) {
            it.copy(eightDDepth = depth.coerceIn(0f, 1f))
        }
    }

    fun setReverbPreset(preset: ReverbPreset) {
        container.updateEffectState { it.copy(reverbPreset = preset) }
    }

    fun setBassBoost(strength: Int) {
        container.updateEffectState(recordUndo = false) { it.copy(bassBoostStrength = strength.coerceIn(0, 1000)) }
    }

    fun setSubBassPunch(punch: Float) {
        container.updateEffectState(recordUndo = false) { it.copy(subBassPunch = punch.coerceIn(0f, 1f)) }
    }

    fun setTrebleBoost(treble: Float) {
        container.updateEffectState(recordUndo = false) { it.copy(trebleBoost = treble.coerceIn(0f, 1f)) }
    }

    fun setVocalClarity(clarity: Float) {
        container.updateEffectState(recordUndo = false) { it.copy(vocalClarity = clarity.coerceIn(0f, 1f)) }
    }

    fun setVirtualizer(strength: Int) {
        container.updateEffectState(recordUndo = false) { it.copy(virtualizerStrength = strength.coerceIn(0, 1000)) }
    }

    fun setLoudnessEnhancer(percent: Int) {
        container.updateEffectState(recordUndo = false) { it.copy(loudnessEnhancerPercent = percent.coerceIn(0, 100)) }
    }

    fun setBalanceLR(balance: Float) {
        container.updateEffectState(recordUndo = false) { it.copy(balanceLR = balance.coerceIn(-1f, 1f)) }
    }

    fun selectCompressorPreset(mode: CompressorPresetMode) {
        if (mode == CompressorPresetMode.CUSTOM) {
            container.updateEffectState(recordUndo = false) {
                it.copy(compressorPresetMode = CompressorPresetMode.CUSTOM)
            }
            return
        }
        container.updateEffectState {
            it.copy(
                compressorPresetMode = mode,
                compressorThresholdDb = mode.thresholdDb,
                compressorRatio = mode.ratio,
                compressorAttackMs = mode.attackMs,
                compressorReleaseMs = mode.releaseMs,
                compressorMakeupGainDb = mode.makeupGainDb,
                compressorLowGainDb = mode.lowTrimDb,
                compressorMidGainDb = mode.midTrimDb,
                compressorHighGainDb = mode.highTrimDb
            )
        }
    }

    fun setCompressor(
        low: Float,
        mid: Float,
        high: Float,
        threshold: Float,
        ratio: Float,
        attackMs: Float,
        releaseMs: Float,
        makeupGainDb: Float
    ) {
        container.updateEffectState(recordUndo = false) {
            it.copy(
                compressorPresetMode = CompressorPresetMode.CUSTOM,
                compressorLowGainDb = low.coerceIn(-6f, 6f),
                compressorMidGainDb = mid.coerceIn(-6f, 6f),
                compressorHighGainDb = high.coerceIn(-6f, 6f),
                compressorThresholdDb = threshold.coerceIn(-40f, 0f),
                compressorRatio = ratio.coerceIn(1f, 8f),
                compressorAttackMs = attackMs.coerceIn(1f, 50f),
                compressorReleaseMs = releaseMs.coerceIn(20f, 300f),
                compressorMakeupGainDb = makeupGainDb.coerceIn(-6f, 6f)
            )
        }
    }

    fun applyPreset(preset: EqPreset) = container.applyPreset(preset)

    fun saveCurrentAsPreset(name: String) {
        val s = effectState.value
        val preset = EqPreset(
            id = "custom_${System.currentTimeMillis()}",
            name = name.ifBlank { "My Studio Preset" },
            category = "Custom",
            description = "Saved ${s.eqMode.label} profile",
            bandGainsDb = s.bandGainsDb,
            bassBoostStrength = s.bassBoostStrength,
            subBassPunch = s.subBassPunch,
            trebleBoost = s.trebleBoost,
            vocalClarity = s.vocalClarity,
            virtualizerStrength = s.virtualizerStrength,
            loudnessEnhancerPercent = s.loudnessEnhancerPercent,
            eightDEnabled = s.eightDEnabled,
            eightDSpeed = s.eightDSpeed,
            eightDDepth = s.eightDDepth,
            reverbPreset = s.reverbPreset,
            isCustom = true,
            artworkKey = if (s.eightDEnabled) "spatial" else if (s.bassBoostStrength > 450) "bass" else "studio"
        )
        container.saveCustomPreset(preset)
        container.applyPreset(preset)
    }

    fun deleteCustomPreset(id: String) = container.deleteCustomPreset(id)

    fun selectAutoEqProfile(profile: AutoEqProfile?) = container.selectAutoEqProfile(profile)

    fun importAutoEqText(name: String, content: String): Boolean {
        val parsed = container.autoEqRepository.parseCustomAutoEqText(name, content) ?: return false
        container.addImportedAutoEq(parsed)
        return true
    }

    // Gemini AI "Make Sound with Words"
    fun saveGeminiApiKey(key: String) {
        viewModelScope.launch {
            container.dataStore.saveGeminiApiKey(key)
        }
    }

    fun generateSoundWithWords(prompt: String, overrideApiKey: String? = null) {
        val key = (overrideApiKey ?: geminiApiKey.value).trim()
        if (!overrideApiKey.isNullOrBlank()) {
            saveGeminiApiKey(overrideApiKey)
        }
        val prevSnapshot = effectState.value
        _geminiState.value = GeminiUiState.Loading
        viewModelScope.launch {
            val result = container.geminiAiService.generatePresetFromWords(key, prompt)
            _geminiState.value = result.fold(
                onSuccess = { preset ->
                    container.applyPreset(preset)
                    GeminiUiState.PreviewReady(
                        preset = preset,
                        isPreviewing = true,
                        previousState = prevSnapshot
                    )
                },
                onFailure = { err ->
                    GeminiUiState.Error(err.message ?: "Gemini generation failed.")
                }
            )
        }
    }

    fun toggleGeminiPreview(previewOn: Boolean) {
        val cur = _geminiState.value as? GeminiUiState.PreviewReady ?: return
        if (previewOn) {
            container.applyPreset(cur.preset)
        } else {
            container.updateEffectState(recordUndo = false) { cur.previousState }
        }
        _geminiState.value = cur.copy(isPreviewing = previewOn)
    }

    fun applyAndSaveGeminiPreset() {
        val cur = _geminiState.value as? GeminiUiState.PreviewReady ?: return
        container.saveCustomPreset(cur.preset)
        container.applyPreset(cur.preset)
        _geminiState.value = GeminiUiState.Idle
    }

    fun discardGeminiPreset() {
        val cur = _geminiState.value as? GeminiUiState.PreviewReady
        if (cur != null) {
            container.updateEffectState(recordUndo = false) { cur.previousState }
        }
        _geminiState.value = GeminiUiState.Idle
    }

    fun resetGeminiState() {
        _geminiState.value = GeminiUiState.Idle
    }

    fun setVoiceListeningState(listening: Boolean, transcript: String = _voiceTranscript.value) {
        _isVoiceListening.value = listening
        _voiceTranscript.value = transcript
    }

    fun onVoiceSpeechResult(spokenText: String) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) {
            _isVoiceListening.value = false
            return
        }
        _isVoiceListening.value = false
        _voiceTranscript.value = clean
        _isVoiceProcessing.value = true
        viewModelScope.launch {
            try {
                container.tuneFromVoiceCommand(clean, speakConfirmation = true)
            } finally {
                _isVoiceProcessing.value = false
            }
        }
    }

    // Sound Studio & Hearing Test
    fun toggleStudioSample(sample: StudioSampleType) {
        container.soundStudioPlayer.toggleSample(sample) { sessionId ->
            container.dspEngine.onStudioAudioSessionCreated(sessionId)
        }
    }

    fun playHearingTone(freqHz: Int, gainLinear: Float, earChannel: Int) {
        container.soundStudioPlayer.playCalibrationTone(freqHz, gainLinear, earChannel) { sessionId ->
            container.dspEngine.onStudioAudioSessionCreated(sessionId)
        }
    }

    fun stopHearingTone() {
        container.soundStudioPlayer.stopTone()
    }

    fun applyHearingCalibrationCurve(offsets10: List<Float>) {
        val gains31 = interpolate10To31(offsets10)
        val preset = EqPreset(
            id = "ear_tune_${System.currentTimeMillis()}",
            name = "My Ear Curve",
            category = "Hearing Tune",
            description = "Personalized Tune-by-Ear hearing compensation profile",
            bandGainsDb = gains31,
            vocalClarity = 0.25f,
            isCustom = true,
            artworkKey = "spatial"
        )
        container.saveCustomPreset(preset)
        container.applyPreset(preset)
    }

    // Mini-player controls
    fun toggleMiniPlayerPlayPause() {
        if (activeSample.value != null) {
            container.soundStudioPlayer.stopSample()
        } else if (nowPlaying.value.canControl) {
            SonicNotificationListenerService.togglePlayPause()
        } else {
            toggleStudioSample(StudioSampleType.EDM)
        }
    }

    fun skipMiniPlayerNext() {
        if (activeSample.value != null) {
            val all = StudioSampleType.entries
            val nextIdx = (all.indexOf(activeSample.value) + 1) % all.size
            toggleStudioSample(all[nextIdx])
        } else {
            SonicNotificationListenerService.skipToNext()
        }
    }

    // Auto-Switch Rules
    fun saveRules(rules: List<AutoSwitchRule>) = container.saveAutoSwitchRules(rules)

    // Settings, Theme, Diagnostics, Sleep Timer
    fun setAccentTheme(theme: AccentTheme) {
        viewModelScope.launch { container.dataStore.saveAccentThemeId(theme.id) }
    }

    fun setConnectionMode(mode: ConnectionMode) {
        container.updateEffectState(recordUndo = false) { it.copy(connectionMode = mode) }
    }

    fun setSilentKeepAlive(enabled: Boolean) {
        container.updateEffectState(recordUndo = false) { it.copy(silentKeepAlive = enabled) }
    }

    fun setOnboardingDone(done: Boolean) {
        viewModelScope.launch { container.dataStore.setOnboardingDone(done) }
    }

    fun startSleepTimer(minutes: Int) = container.startSleepTimer(minutes)

    fun saveReminderSettings(enabled: Boolean, intervalMinutes: Int) {
        viewModelScope.launch { container.dataStore.saveReminderSettings(enabled, intervalMinutes) }
    }

    fun dismissEarRestAlert() = container.dismissEarRestAlert()

    fun reattachDspEngine() {
        viewModelScope.launch { container.dspEngine.reattachEngine() }
    }

    fun exportPresetAsJson(preset: EqPreset): String = container.dataStore.exportPresetJson(preset)

    fun importPresetFromJson(raw: String): Boolean {
        val preset = container.dataStore.importPresetJson(raw) ?: return false
        container.saveCustomPreset(preset)
        container.applyPreset(preset)
        return true
    }

    suspend fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? = withContext(Dispatchers.Default) {
        runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }
}
