package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.EnvironmentalReverb
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.media.audiofx.Visualizer
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.model.AudioEffectState
import com.example.model.AutoEqProfile
import com.example.model.BAND_FREQUENCIES_31
import com.example.model.ConnectionMode
import com.example.model.DiagnosticStatus
import com.example.model.OutputDeviceType
import com.example.model.ReverbPreset
import com.example.model.computeEffective31BandGains
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.sin

/**
 * Core low-overhead DSP Engine running off the Main Thread (Dispatchers.Default).
 *
 * - Uses Android DynamicsProcessing (API 28+) for 31-band Pre-EQ, 3-band Compressor (MBC),
 *   Soft Limiter, and smooth Stereo Balance / 8D LFO Panning.
 * - Falls back gracefully to Equalizer + BassBoost + Virtualizer + LoudnessEnhancer + PresetReverb
 *   on older Android versions or restrictive OEM audio HALs.
 * - Throttles 8D Audio panning modulation to 60ms intervals.
 * - Automatically pauses Visualizer capture & UI radar updates when backgrounded or screen-off.
 */
class DspEngineController(
    private val context: Context,
    private val soundStudioPlayer: SoundStudioPlayer
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val dspMutex = Mutex()

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var presetReverb: PresetReverb? = null
    private var envReverb: EnvironmentalReverb? = null
    private var visualizer: Visualizer? = null

    private var currentSessionId: Int = 0
    private var activeExternalSessions = mutableSetOf<Int>()

    private var eightDJob: Job? = null
    private var eightDPhaseRad: Double = 0.0

    @Volatile
    private var latestState: AudioEffectState = AudioEffectState()

    @Volatile
    private var latestAutoEq: AutoEqProfile? = null

    @Volatile
    private var isUiVisible: Boolean = true

    @Volatile
    private var isScreenOn: Boolean = true

    // Reusable pre-allocated array for Visualizer FFT bins to avoid GC churn
    private val fftBinsBuffer = FloatArray(31)

    private val _spectrumBins = MutableStateFlow(FloatArray(31))
    val spectrumBins: StateFlow<FloatArray> = _spectrumBins.asStateFlow()

    private val _eightDAngleDeg = MutableStateFlow(0f)
    val eightDAngleDeg: StateFlow<Float> = _eightDAngleDeg.asStateFlow()

    private val _eightDPan = MutableStateFlow(0f)
    val eightDPan: StateFlow<Float> = _eightDPan.asStateFlow()

    private val _outputDevice = MutableStateFlow(OutputDeviceType.UNKNOWN)
    val outputDevice: StateFlow<OutputDeviceType> = _outputDevice.asStateFlow()

    private val _diagnostics = MutableStateFlow(DiagnosticStatus())
    val diagnostics: StateFlow<DiagnosticStatus> = _diagnostics.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutputDevice()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutputDevice()
        }
    }

    private val playbackCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                scope.launch {
                    val count = configs?.size ?: 0
                    _diagnostics.value = _diagnostics.value.copy(activeSessionsCount = count)
                    if (latestState.connectionMode == ConnectionMode.PER_MEDIA_PLAYER) {
                        val sampleSession = soundStudioPlayer.getActiveSessionId()
                        val target = if (sampleSession != 0) sampleSession else 0
                        if (target != currentSessionId) {
                            attachToSession(target)
                        }
                    }
                }
            }
        }
    } else null

    init {
        audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && playbackCallback != null) {
            audioManager.registerAudioPlaybackCallback(playbackCallback, mainHandler)
        }
        refreshOutputDevice()
        scope.launch {
            attachToSession(0)
        }
    }

    fun refreshOutputDevice() {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val detected = when {
            devices.any {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            } -> OutputDeviceType.BLUETOOTH
            devices.any {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            } -> OutputDeviceType.WIRED
            devices.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER } -> OutputDeviceType.SPEAKER
            else -> OutputDeviceType.UNKNOWN
        }
        _outputDevice.value = detected
        _diagnostics.value = _diagnostics.value.copy(outputDevice = detected)
    }

    fun setUiVisibility(visible: Boolean) {
        isUiVisible = visible
        scope.launch {
            updateVisualizerState()
        }
    }

    fun setScreenOn(screenOn: Boolean) {
        isScreenOn = screenOn
        scope.launch {
            updateVisualizerState()
        }
    }

    fun onStudioAudioSessionCreated(sessionId: Int) {
        if (sessionId == 0) return
        scope.launch {
            if (latestState.connectionMode == ConnectionMode.PER_MEDIA_PLAYER) {
                attachToSession(sessionId)
            }
        }
    }

    fun applyState(state: AudioEffectState, autoEqProfile: AutoEqProfile?) {
        latestState = state
        latestAutoEq = autoEqProfile
        soundStudioPlayer.setSilentKeepAlive(state.silentKeepAlive && state.masterEnabled)

        scope.launch {
            val targetSession = when (state.connectionMode) {
                ConnectionMode.GLOBAL_OUTPUT_MIX -> 0
                ConnectionMode.PER_MEDIA_PLAYER -> {
                    val studioId = soundStudioPlayer.getActiveSessionId()
                    if (studioId != 0) studioId else 0
                }
            }
            if (targetSession != currentSessionId) {
                attachToSession(targetSession)
            } else {
                applyDspParametersInternal(state, autoEqProfile)
            }
            updateEightDLoop(state)
            updateVisualizerState()
        }
    }

    suspend fun reattachEngine() {
        val target = if (latestState.connectionMode == ConnectionMode.PER_MEDIA_PLAYER) {
            soundStudioPlayer.getActiveSessionId()
        } else 0
        attachToSession(target)
    }

    private suspend fun attachToSession(sessionId: Int) = dspMutex.withLock {
        releaseEffectsInternal()
        currentSessionId = sessionId
        var lastErr: String? = null
        var dpSupported = false
        var eqOk = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val cfg = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2, // Stereo
                    true, 31, // Pre-EQ 31 bands
                    true, 3,  // 3-band Multiband Compressor
                    true, 31, // Post-EQ 31 bands
                    true      // Soft Limiter enabled
                ).setPreferredFrameDuration(10f).build()

                val dp = DynamicsProcessing(0, sessionId, cfg)
                dp.enabled = true
                dynamicsProcessing = dp
                dpSupported = true
                eqOk = true
            } catch (t: Throwable) {
                lastErr = "DynamicsProcessing fallback: ${t.message}"
            }
        }

        if (!dpSupported) {
            try {
                legacyEqualizer = Equalizer(0, sessionId).apply { enabled = true }
                eqOk = true
            } catch (t: Throwable) {
                lastErr = "Equalizer attach error: ${t.message}"
            }
        }

        val bassOk = runCatching {
            bassBoost = BassBoost(0, sessionId).apply { enabled = true }
            true
        }.getOrDefault(false)

        val virtOk = runCatching {
            virtualizer = Virtualizer(0, sessionId).apply { enabled = true }
            true
        }.getOrDefault(false)

        val loudOk = runCatching {
            loudnessEnhancer = LoudnessEnhancer(sessionId).apply { enabled = true }
            true
        }.getOrDefault(false)

        val revOk = runCatching {
            presetReverb = PresetReverb(0, sessionId).apply { enabled = true }
            true
        }.getOrElse {
            runCatching {
                envReverb = EnvironmentalReverb(0, sessionId).apply { enabled = true }
                true
            }.getOrDefault(false)
        }

        _diagnostics.value = _diagnostics.value.copy(
            engineType = if (dpSupported) "DynamicsProcessing 31-Band (API 28+)" else "Legacy Equalizer + FX Fallback",
            dynamicsProcessingSupported = dpSupported,
            attachedSessionId = sessionId,
            equalizerAttached = eqOk,
            bassBoostAttached = bassOk,
            virtualizerAttached = virtOk,
            loudnessAttached = loudOk,
            reverbAttached = revOk,
            lastError = lastErr
        )

        applyDspParametersUnlocked(latestState, latestAutoEq)
        updateVisualizerUnlocked()
    }

    private suspend fun applyDspParametersInternal(
        state: AudioEffectState,
        autoEqProfile: AutoEqProfile?
    ) = dspMutex.withLock {
        applyDspParametersUnlocked(state, autoEqProfile)
    }

    private fun applyDspParametersUnlocked(
        state: AudioEffectState,
        autoEqProfile: AutoEqProfile?
    ) {
        val active = state.masterEnabled && !state.bypassOriginal
        val gains31 = if (active) state.computeEffective31BandGains(autoEqProfile) else FloatArray(31)

        dynamicsProcessing?.let { dp ->
            runCatching {
                dp.enabled = active
                if (active) {
                    for (i in 0 until 31) {
                        val cutoff = BAND_FREQUENCIES_31[i].toFloat()
                        dp.setPreEqBandAllChannelsTo(
                            i,
                            DynamicsProcessing.EqBand(true, cutoff, gains31[i])
                        )
                    }

                    // 3-band Compressor (Low < 250Hz, Mid < 4kHz, High 20kHz)
                    val mbcCutoffs = floatArrayOf(250f, 4000f, 20000f)
                    val mbcGains = floatArrayOf(
                        state.compressorLowGainDb,
                        state.compressorMidGainDb,
                        state.compressorHighGainDb
                    )
                    for (b in 0 until 3) {
                        dp.setMbcBandAllChannelsTo(
                            b,
                            DynamicsProcessing.MbcBand(
                                true,
                                mbcCutoffs[b],
                                state.compressorAttackMs.coerceIn(1f, 80f),
                                state.compressorReleaseMs.coerceIn(20f, 300f),
                                state.compressorRatio.coerceIn(1f, 8f),
                                state.compressorThresholdDb.coerceIn(-40f, 0f),
                                4f,
                                -75f,
                                1f,
                                0f,
                                (mbcGains[b] + state.compressorMakeupGainDb).coerceIn(-6f, 10f)
                            )
                        )
                    }

                    // Soft Limiter to prevent clipping when Loudness Enhancer / Makeup Gain is high
                    dp.setLimiterAllChannelsTo(
                        DynamicsProcessing.Limiter(
                            true,
                            true,
                            0,
                            state.compressorAttackMs.coerceIn(1f, 10f),
                            state.compressorReleaseMs.coerceIn(30f, 200f),
                            10f,
                            -0.5f,
                            0f
                        )
                    )

                    if (!state.eightDEnabled) {
                        applyStereoBalanceToDp(dp, state.balanceLR)
                    }
                } else {
                    dp.setInputGainAllChannelsTo(0f)
                }
            }
        }

        // Legacy Equalizer fallback if DynamicsProcessing unavailable
        legacyEqualizer?.let { eq ->
            runCatching {
                eq.enabled = active
                if (active) {
                    val numBands = eq.numberOfBands.toInt()
                    val minMb = eq.bandLevelRange[0].toInt()
                    val maxMb = eq.bandLevelRange[1].toInt()
                    for (b in 0 until numBands) {
                        val centerHz = eq.getCenterFreq(b.toShort()) / 1000f
                        val nearestIdx = BAND_FREQUENCIES_31.indices.minByOrNull {
                            kotlin.math.abs(BAND_FREQUENCIES_31[it] - centerHz)
                        } ?: 0
                        val targetMb = (gains31[nearestIdx] * 100f).toInt().coerceIn(minMb, maxMb)
                        eq.setBandLevel(b.toShort(), targetMb.toShort())
                    }
                }
            }
        }

        // BassBoost
        bassBoost?.let { bb ->
            runCatching {
                val combinedBass = (state.bassBoostStrength + (state.subBassPunch * 350).toInt())
                    .coerceIn(0, 1000)
                bb.enabled = active && combinedBass > 0
                if (bb.enabled && bb.strengthSupported) {
                    bb.setStrength(combinedBass.toShort())
                }
            }
        }

        // Virtualizer (3D Surround Width)
        virtualizer?.let { virt ->
            runCatching {
                virt.enabled = active && state.virtualizerStrength > 0
                if (virt.enabled && virt.strengthSupported) {
                    virt.setStrength(state.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }

        // Loudness Enhancer (preamp/volume boost 0..100% -> 0..1200 mB, protected by DP soft limiter)
        loudnessEnhancer?.let { le ->
            runCatching {
                le.enabled = active && state.loudnessEnhancerPercent > 0
                if (le.enabled) {
                    val targetGainMb = (state.loudnessEnhancerPercent * 12).coerceIn(0, 1200)
                    le.setTargetGain(targetGainMb)
                }
            }
        }

        // Reverb Environment Presets
        val reverbActive = active && state.reverbPreset != ReverbPreset.NONE
        presetReverb?.let { pr ->
            runCatching {
                pr.enabled = reverbActive
                if (reverbActive) {
                    pr.preset = state.reverbPreset.androidPreset
                }
            }
        }
        envReverb?.let { er ->
            runCatching {
                er.enabled = reverbActive
                if (reverbActive) {
                    val (decayMs, levelMb) = when (state.reverbPreset) {
                        ReverbPreset.SMALL_ROOM -> 450 to -900
                        ReverbPreset.STUDIO -> 700 to -700
                        ReverbPreset.LARGE_HALL -> 1800 to -450
                        ReverbPreset.CONCERT_ARENA -> 2800 to -300
                        ReverbPreset.NONE -> 100 to -2000
                    }
                    er.decayTime = decayMs
                    er.reverbLevel = levelMb.toShort()
                }
            }
        }
    }

    /**
     * Smooth equal-power stereo balance via DynamicsProcessing channel input gain ramping.
     * [pan] in [-1.0 (Full Left) .. +1.0 (Full Right)]
     */
    private fun applyStereoBalanceToDp(dp: DynamicsProcessing, pan: Float) {
        val clamped = pan.coerceIn(-0.96f, 0.96f)
        val angle = (clamped + 1.0) * (PI / 4.0)
        val leftLin = cos(angle).coerceAtLeast(0.05)
        val rightLin = sin(angle).coerceAtLeast(0.05)
        // Normalize so center = 0 dB and attenuated ear drops smoothly up to -24 dB
        val leftDb = (20.0 * log10(leftLin / 0.7071)).toFloat().coerceIn(-24f, 3.0f)
        val rightDb = (20.0 * log10(rightLin / 0.7071)).toFloat().coerceIn(-24f, 3.0f)
        dp.setInputGainbyChannel(0, leftDb)
        dp.setInputGainbyChannel(1, rightDb)
    }

    /**
     * Throttled 8D Audio panning loop (60ms interval on Dispatchers.Default) for ultra-low CPU & battery usage.
     * Continues running cleanly in background service when 8D is active; UI angle updates only when foregrounded.
     */
    private fun updateEightDLoop(state: AudioEffectState) {
        val shouldRun = state.masterEnabled && !state.bypassOriginal && state.eightDEnabled
        if (!shouldRun) {
            eightDJob?.cancel()
            eightDJob = null
            _eightDPan.value = 0f
            _eightDAngleDeg.value = 0f
            scope.launch {
                dspMutex.withLock {
                    dynamicsProcessing?.let { dp ->
                        runCatching { applyStereoBalanceToDp(dp, state.balanceLR) }
                    }
                }
            }
            return
        }

        if (eightDJob?.isActive == true) return

        eightDJob = scope.launch {
            val tickMs = 60L
            while (isActive) {
                val cfg = latestState
                if (!cfg.masterEnabled || cfg.bypassOriginal || !cfg.eightDEnabled) break

                // Speed 0.1x -> ~20s per orbit; Speed 1.0x -> ~5.5s per orbit; Speed 2.0x -> ~2.5s per orbit
                val hz = 0.05 + (cfg.eightDSpeed.coerceIn(0.1f, 2.0f) * 0.175)
                val deltaRad = 2.0 * PI * hz * (tickMs / 1000.0)
                eightDPhaseRad = (eightDPhaseRad + deltaRad) % (2.0 * PI)

                val rawPan = sin(eightDPhaseRad).toFloat() * cfg.eightDDepth.coerceIn(0f, 1f)
                val combinedPan = (rawPan + cfg.balanceLR * 0.35f).coerceIn(-0.96f, 0.96f)

                dspMutex.withLock {
                    dynamicsProcessing?.let { dp ->
                        runCatching { applyStereoBalanceToDp(dp, combinedPan) }
                    }
                }

                // Only emit UI radar state when app is visible and screen is on
                if (isUiVisible && isScreenOn) {
                    val deg = Math.toDegrees(eightDPhaseRad).toFloat()
                    _eightDAngleDeg.value = deg
                    _eightDPan.value = combinedPan
                }

                delay(tickMs)
            }
        }
    }

    private suspend fun updateVisualizerState() = dspMutex.withLock {
        updateVisualizerUnlocked()
    }

    private fun updateVisualizerUnlocked() {
        val hasAudioPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val shouldCapture = hasAudioPerm &&
            isUiVisible &&
            isScreenOn &&
            latestState.masterEnabled

        if (!shouldCapture) {
            runCatching { visualizer?.enabled = false }
            _diagnostics.value = _diagnostics.value.copy(visualizerAttached = false)
            return
        }

        if (visualizer == null) {
            runCatching {
                val capSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(512)
                val viz = Visualizer(currentSessionId).apply {
                    captureSize = capSize
                    setDataCaptureListener(
                        object : Visualizer.OnDataCaptureListener {
                            override fun onWaveFormDataCapture(
                                visualizer: Visualizer?,
                                waveform: ByteArray?,
                                samplingRate: Int
                            ) = Unit

                            override fun onFftDataCapture(
                                visualizer: Visualizer?,
                                fft: ByteArray?,
                                samplingRate: Int
                            ) {
                                if (fft == null || !isUiVisible || !isScreenOn) return
                                processFftTo31Bins(fft)
                            }
                        },
                        Visualizer.getMaxCaptureRate().coerceAtMost(20000),
                        false,
                        true
                    )
                    enabled = true
                }
                visualizer = viz
                _diagnostics.value = _diagnostics.value.copy(visualizerAttached = true)
            }.onFailure {
                _diagnostics.value = _diagnostics.value.copy(visualizerAttached = false)
            }
        } else {
            runCatching {
                visualizer?.enabled = true
                _diagnostics.value = _diagnostics.value.copy(visualizerAttached = true)
            }
        }
    }

    private fun processFftTo31Bins(fft: ByteArray) {
        val n = fft.size / 2
        if (n < 4) return
        for (bin in 0 until 31) {
            // Map logarithmic frequency bands onto FFT buckets
            val frac = bin / 30f
            val idx = (1 + (frac * frac * (n - 2))).toInt().coerceIn(1, n - 1)
            val re = fft[idx * 2].toFloat()
            val im = fft[idx * 2 + 1].toFloat()
            val mag = hypot(re, im)
            val norm = (log10(1.0 + mag) / 2.2).toFloat().coerceIn(0f, 1f)
            fftBinsBuffer[bin] = fftBinsBuffer[bin] * 0.62f + norm * 0.38f
        }
        _spectrumBins.value = fftBinsBuffer.copyOf()
    }

    private fun releaseEffectsInternal() {
        runCatching { visualizer?.enabled = false; visualizer?.release() }
        visualizer = null
        runCatching { dynamicsProcessing?.release() }
        dynamicsProcessing = null
        runCatching { legacyEqualizer?.release() }
        legacyEqualizer = null
        runCatching { bassBoost?.release() }
        bassBoost = null
        runCatching { virtualizer?.release() }
        virtualizer = null
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        runCatching { presetReverb?.release() }
        presetReverb = null
        runCatching { envReverb?.release() }
        envReverb = null
    }

    fun release() {
        eightDJob?.cancel()
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && playbackCallback != null) {
            audioManager.unregisterAudioPlaybackCallback(playbackCallback)
        }
        scope.launch {
            dspMutex.withLock {
                releaseEffectsInternal()
            }
        }
    }
}
