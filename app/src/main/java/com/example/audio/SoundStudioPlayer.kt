package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.StudioSampleType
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
import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates clean, zero-dependency real-time PCM audio streams on Dispatchers.Default for:
 * 1. Built-in Sound Studio samples (EDM, Rock, Jazz, Vocal, Movie, Game) so users can test EQ/8D immediately.
 * 2. Calibrated Hearing Test ("Tune by Ear") pure sine tones for L/R ear threshold calibration.
 * 3. Optional Silent Keep-Alive stream to keep Android AudioEffects attached between tracks.
 */
class SoundStudioPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var sampleJob: Job? = null
    private var keepAliveJob: Job? = null
    private var toneJob: Job? = null

    private val _activeSample = MutableStateFlow<StudioSampleType?>(null)
    val activeSample: StateFlow<StudioSampleType?> = _activeSample.asStateFlow()

    private val _isTonePlaying = MutableStateFlow(false)
    val isTonePlaying: StateFlow<Boolean> = _isTonePlaying.asStateFlow()

    @Volatile
    private var currentSampleSessionId: Int = 0

    fun getActiveSessionId(): Int = currentSampleSessionId

    fun toggleSample(type: StudioSampleType, onSessionReady: (Int) -> Unit) {
        if (_activeSample.value == type) {
            stopSample()
        } else {
            startSample(type, onSessionReady)
        }
    }

    fun startSample(type: StudioSampleType, onSessionReady: (Int) -> Unit) {
        stopSample()
        stopTone()
        _activeSample.value = type
        sampleJob = scope.launch {
            val sampleRate = 44100
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            currentSampleSessionId = track.audioSessionId
            onSessionReady(track.audioSessionId)
            track.play()

            val frameCount = 1024
            val buffer = ShortArray(frameCount * 2)
            var t = 0.0
            val dt = 1.0 / sampleRate

            try {
                while (isActive) {
                    for (i in 0 until frameCount) {
                        val (l, r) = synthesizeSampleFrame(type, t)
                        buffer[i * 2] = (l.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                        buffer[i * 2 + 1] = (r.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                        t += dt
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
                currentSampleSessionId = 0
                if (_activeSample.value == type) {
                    _activeSample.value = null
                }
            }
        }
    }

    fun stopSample() {
        sampleJob?.cancel()
        sampleJob = null
        _activeSample.value = null
    }

    /**
     * Plays a calibrated sine tone for the "Tune by Ear" Hearing Test.
     * [earChannel] = -1 (Left), 0 (Both), +1 (Right)
     */
    fun playCalibrationTone(freqHz: Int, gainLinear: Float, earChannel: Int, onSessionReady: (Int) -> Unit) {
        stopTone()
        stopSample()
        _isTonePlaying.value = true
        toneJob = scope.launch {
            val sampleRate = 44100
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            onSessionReady(track.audioSessionId)
            track.play()

            val frameCount = 1024
            val buffer = ShortArray(frameCount * 2)
            var phase = 0.0
            val phaseInc = 2.0 * PI * freqHz / sampleRate
            val amp = gainLinear.coerceIn(0.02f, 0.55f).toDouble()
            val lMult = if (earChannel <= 0) 1.0 else 0.0
            val rMult = if (earChannel >= 0) 1.0 else 0.0

            try {
                while (isActive) {
                    for (i in 0 until frameCount) {
                        val s = sin(phase) * amp
                        buffer[i * 2] = (s * lMult * Short.MAX_VALUE).toInt().toShort()
                        buffer[i * 2 + 1] = (s * rMult * Short.MAX_VALUE).toInt().toShort()
                        phase += phaseInc
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
                _isTonePlaying.value = false
            }
        }
    }

    fun stopTone() {
        toneJob?.cancel()
        toneJob = null
        _isTonePlaying.value = false
    }

    fun setSilentKeepAlive(enabled: Boolean) {
        if (enabled && keepAliveJob?.isActive == true) return
        keepAliveJob?.cancel()
        keepAliveJob = null
        if (!enabled) return

        keepAliveJob = scope.launch {
            val sampleRate = 8000
            val bufSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build()
                    )
                    .setBufferSizeInBytes(bufSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            val silentBuffer = ShortArray(1024)
            runCatching { track.play() }
            try {
                while (isActive) {
                    track.write(silentBuffer, 0, silentBuffer.size)
                    delay(120L)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    private fun synthesizeSampleFrame(type: StudioSampleType, t: Double): Pair<Double, Double> {
        val twoPi = 2.0 * PI
        return when (type) {
            StudioSampleType.EDM -> {
                val beat = (t * 2.133) % 1.0 // ~128 BPM
                val kickEnv = kotlin.math.exp(-beat * 10.0)
                val kickFreq = 48.0 + 110.0 * kotlin.math.exp(-beat * 26.0)
                val kick = sin(twoPi * kickFreq * t) * kickEnv * 0.55
                val subBass = sin(twoPi * 55.0 * t) * 0.25
                val arpNote = when (((t * 4.266).toInt()) % 4) {
                    0 -> 220.0
                    1 -> 261.63
                    2 -> 329.63
                    else -> 392.0
                }
                val lead = (sin(twoPi * arpNote * t) + 0.4 * sin(twoPi * arpNote * 2.0 * t)) * 0.16
                val hihat = if (((t * 8.53) % 1.0) < 0.04) sin(twoPi * 9500.0 * t) * 0.12 else 0.0
                val l = kick + subBass + lead * 0.9 + hihat * 0.7
                val r = kick + subBass + lead * 1.1 + hihat * 1.2
                l to r
            }
            StudioSampleType.ROCK -> {
                val beat = (t * 2.0) % 1.0
                val drum = sin(twoPi * 68.0 * t) * kotlin.math.exp(-beat * 12.0) * 0.42
                val chord = (sin(twoPi * 110.0 * t) + sin(twoPi * 164.8 * t) + sin(twoPi * 220.0 * t)) / 3.0
                val crunch = kotlin.math.tanh(chord * 2.8) * 0.28
                val shimmer = sin(twoPi * 3200.0 * t) * 0.06 * kotlin.math.exp(-((t * 4.0) % 1.0) * 14.0)
                (drum + crunch + shimmer * 0.8) to (drum + crunch + shimmer * 1.1)
            }
            StudioSampleType.JAZZ -> {
                val walkStep = ((t * 2.0).toInt()) % 4
                val bassFreq = listOf(73.42, 87.31, 98.0, 82.41)[walkStep]
                val upright = sin(twoPi * bassFreq * t) * 0.34 + sin(twoPi * bassFreq * 2.0 * t) * 0.1
                val warmPad = (sin(twoPi * 293.66 * t) + sin(twoPi * 349.23 * t) + sin(twoPi * 440.0 * t) + sin(twoPi * 523.25 * t)) * 0.08
                val l = upright + warmPad * 0.9
                val r = upright + warmPad * 1.1
                l to r
            }
            StudioSampleType.VOCAL -> {
                val formant1 = sin(twoPi * 220.0 * t) * 0.24
                val formant2 = sin(twoPi * 660.0 * t) * 0.12
                val presence = sin(twoPi * 2850.0 * t) * 0.08 * (0.5 + 0.5 * sin(twoPi * 2.5 * t))
                val guitar = (sin(twoPi * 196.0 * t) + sin(twoPi * 293.66 * t) + sin(twoPi * 392.0 * t)) * 0.11
                (formant1 + formant2 + presence + guitar) to (formant1 + formant2 + presence + guitar * 0.95)
            }
            StudioSampleType.MOVIE -> {
                val swell = 0.5 + 0.5 * sin(twoPi * 0.22 * t)
                val sub = sin(twoPi * 45.0 * t) * 0.35 * swell
                val strings = (sin(twoPi * 220.0 * t) + sin(twoPi * 329.63 * t) + sin(twoPi * 493.88 * t)) * 0.14 * swell
                val brass = sin(twoPi * 146.83 * t) * 0.18
                (sub + strings * 1.1 + brass) to (sub + strings * 0.9 + brass)
            }
            StudioSampleType.GAME -> {
                val pulse = ((t * 3.0) % 1.0)
                val step = if (pulse < 0.08) sin(twoPi * 1400.0 * t) * 0.22 else 0.0
                val ambient = sin(twoPi * 90.0 * t) * 0.2 + sin(twoPi * 3500.0 * t) * 0.06
                val pan = 0.5 + 0.5 * sin(twoPi * 0.75 * t)
                (ambient + step * pan) to (ambient + step * (1.0 - pan))
            }
        }
    }

    fun release() {
        stopSample()
        stopTone()
        setSilentKeepAlive(false)
    }
}
