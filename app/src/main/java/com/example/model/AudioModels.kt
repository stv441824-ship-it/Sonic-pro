package com.example.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

/**
 * 31 ISO 1/3-octave center frequencies (Hz) from 20 Hz to 20 kHz.
 */
val BAND_FREQUENCIES_31: List<Int> = listOf(
    20, 25, 31, 40, 50, 63, 80, 100, 125, 160,
    200, 250, 315, 400, 500, 630, 800, 1000, 1250, 1600,
    2000, 2500, 3150, 4000, 5000, 6300, 8000, 10000, 12500, 16000, 20000
)

/** Indices into [BAND_FREQUENCIES_31] for 15-band 2/3-octave mode. */
val BAND_INDICES_15: List<Int> = listOf(
    1, 3, 5, 7, 9, 11, 13, 15, 17, 19, 21, 23, 25, 27, 29
)

/** Indices into [BAND_FREQUENCIES_31] for 10-band 1-octave mode (31 Hz – 16 kHz). */
val BAND_INDICES_10: List<Int> = listOf(
    2, 5, 8, 11, 14, 17, 20, 23, 26, 29
)

fun formatFrequencyHz(hz: Int): String = when {
    hz >= 1000 -> {
        val k = hz / 1000f
        if (k == k.toInt().toFloat()) "${k.toInt()}k" else String.format("%.1fk", k)
    }
    else -> "$hz"
}

@Serializable
enum class EqMode(val label: String) {
    TEN_BAND("10B"),
    FIFTEEN_BAND("15B"),
    THIRTY_ONE_BAND("31B"),
    PARAMETRIC("PEQ")
}

@Serializable
enum class ParametricFilterType(val label: String) {
    PEAKING("Peak"),
    LOW_SHELF("Low Shelf"),
    HIGH_SHELF("High Shelf")
}

@Serializable
data class ParametricFilter(
    val id: String,
    val frequencyHz: Float = 1000f,
    val gainDb: Float = 0f,
    val qFactor: Float = 1.41f,
    val type: ParametricFilterType = ParametricFilterType.PEAKING,
    val enabled: Boolean = true
)

@Serializable
enum class ReverbPreset(val label: String, val androidPreset: Short) {
    NONE("None", 0),
    SMALL_ROOM("Small Room", 1),
    LARGE_HALL("Large Hall", 4),
    CONCERT_ARENA("Concert Arena", 5),
    STUDIO("Studio", 2)
}

@Serializable
enum class ConnectionMode(val label: String, val description: String) {
    GLOBAL_OUTPUT_MIX("Global Output Mix", "Processes all system audio (Spotify, YouTube, Games)"),
    PER_MEDIA_PLAYER("Per Media Player", "Attaches dynamically to active media audio sessions")
}

@Serializable
enum class OutputDeviceType(val label: String) {
    BLUETOOTH("Bluetooth"),
    WIRED("Wired Headphones"),
    SPEAKER("Phone Speaker"),
    UNKNOWN("Audio Output")
}

enum class StudioSampleType(val title: String, val subtitle: String) {
    EDM("Neon Bass EDM", "128 BPM sub-drop & synth lead"),
    ROCK("Arena Rock", "Punchy drums & bright crunch"),
    JAZZ("Midnight Jazz", "Warm upright bass & brass"),
    VOCAL("Acoustic Vocal", "Intimate presence & air"),
    MOVIE("Cinema Score", "Wide 3D dynamic swell"),
    GAME("Tactical FPS", "Crisp footsteps & spatial cues")
}

enum class AccentTheme(
    val id: String,
    val displayName: String,
    val primaryColor: Color,
    val secondaryColor: Color
) {
    NEON_CYAN("neon_cyan", "Neon Cyan", Color(0xFF00F0FF), Color(0xFF38BDF8)),
    ELECTRIC_PURPLE("electric_purple", "Electric Purple", Color(0xFFA855F7), Color(0xFFEC4899)),
    AMBER_GOLD("amber_gold", "Amber Gold", Color(0xFFF59E0B), Color(0xFFFBBF24)),
    CRIMSON_PULSE("crimson_pulse", "Crimson Pulse", Color(0xFFEF4444), Color(0xFFF97316)),
    EMERALD_MATRIX("emerald_matrix", "Emerald Matrix", Color(0xFF10B981), Color(0xFF34D399)),
    COBALT_HYPER("cobalt_hyper", "Cobalt Hyper", Color(0xFF3B82F6), Color(0xFF60A5FA)),
    ROSE_MAGENTA("rose_magenta", "Rose Magenta", Color(0xFFEC4899), Color(0xFFF472B6)),
    SOLAR_ORANGE("solar_orange", "Solar Orange", Color(0xFFF97316), Color(0xFFFB923C)),
    MINT_FROST("mint_frost", "Mint Frost", Color(0xFF2DD4BF), Color(0xFF5EEAD4)),
    INDIGO_UV("indigo_uv", "Indigo UV", Color(0xFF6366F1), Color(0xFF818CF8)),
    ACID_LIME("acid_lime", "Acid Lime", Color(0xFF84CC16), Color(0xFFA3E635)),
    TITANIUM_SILVER("titanium_silver", "Titanium Silver", Color(0xFFE2E8F0), Color(0xFF94A3B8));

    companion object {
        fun fromId(id: String): AccentTheme = entries.firstOrNull { it.id == id } ?: NEON_CYAN
    }
}

@Serializable
enum class CompressorPresetMode(
    val displayName: String,
    val description: String,
    val thresholdDb: Float,
    val ratio: Float,
    val attackMs: Float,
    val releaseMs: Float,
    val makeupGainDb: Float,
    val lowTrimDb: Float = 0f,
    val midTrimDb: Float = 0f,
    val highTrimDb: Float = 0f
) {
    GENTLE("Gentle", "Light touch, preserves dynamics", -10f, 1.6f, 20f, 140f, 0.5f),
    BALANCED("Balanced", "Good for everyday listening", -14f, 2.5f, 10f, 100f, 1.5f, 1.0f, 0.5f, 1.0f),
    LOUD("Loud", "Maximum volume and impact", -22f, 5.0f, 4f, 70f, 4.0f, 1.5f, 1.0f, 1.5f),
    BROADCAST("Broadcast", "Consistent levels like radio", -20f, 4.5f, 5f, 85f, 3.5f, 0.5f, 1.5f, 1.0f),
    HEADPHONE_SAFE("Headphone Safe", "Protects your hearing", -8f, 6.0f, 2f, 60f, -1.5f, 0f, 0f, -0.5f),
    PUNCHY("Punchy", "Preserves bass and drum impact", -16f, 3.5f, 28f, 90f, 2.0f, 2.0f, 0f, 1.0f),
    SMOOTH("Smooth", "Natural, warm sound", -13f, 2.0f, 18f, 180f, 1.0f, 1.0f, 0.5f, -0.5f),
    BASS_HEAVY("Bass Heavy", "Optimized for EDM & Hip-Hop", -18f, 4.0f, 22f, 80f, 2.5f, 3.0f, 0f, 0.5f),
    NIGHT_MODE("Night Mode", "Quiet listening, reduced dynamics", -26f, 6.5f, 3f, 130f, 2.5f, 0.5f, 1.0f, 0f),
    MAXIMUM("Maximum", "Aggressive limiting, max loudness", -28f, 8.0f, 1.5f, 50f, 5.5f, 1.5f, 1.5f, 1.5f),
    VOICE("Voice", "Optimized for podcasts & speech", -19f, 4.0f, 6f, 95f, 3.0f, -1.0f, 2.0f, 1.0f),
    CUSTOM("Custom", "Manually adjusted", -14f, 2.5f, 10f, 100f, 1.5f)
}

@Serializable
data class AudioEffectState(
    val masterEnabled: Boolean = true,
    val eqMode: EqMode = EqMode.THIRTY_ONE_BAND,
    val bandGainsDb: List<Float> = List(31) { 0f },
    val parametricFilters: List<ParametricFilter> = listOf(
        ParametricFilter("peq_1", 60f, 3.0f, 1.0f, ParametricFilterType.LOW_SHELF),
        ParametricFilter("peq_2", 2800f, 2.0f, 1.4f, ParametricFilterType.PEAKING),
        ParametricFilter("peq_3", 12000f, 1.5f, 0.9f, ParametricFilterType.HIGH_SHELF)
    ),
    val preampGainDb: Float = 0f,
    val bassBoostStrength: Int = 250,
    val subBassPunch: Float = 0.25f,
    val trebleBoost: Float = 0.15f,
    val vocalClarity: Float = 0.20f,
    val virtualizerStrength: Int = 300,
    val loudnessEnhancerPercent: Int = 0,
    val balanceLR: Float = 0f,
    val compressorPresetMode: CompressorPresetMode = CompressorPresetMode.BALANCED,
    val compressorLowGainDb: Float = 1.0f,
    val compressorMidGainDb: Float = 0.5f,
    val compressorHighGainDb: Float = 1.0f,
    val compressorThresholdDb: Float = -14f,
    val compressorRatio: Float = 2.5f,
    val compressorAttackMs: Float = 10f,
    val compressorReleaseMs: Float = 100f,
    val compressorMakeupGainDb: Float = 1.5f,
    val eightDEnabled: Boolean = false,
    val eightDSpeed: Float = 0.6f,
    val eightDDepth: Float = 0.85f,
    val reverbPreset: ReverbPreset = ReverbPreset.NONE,
    val connectionMode: ConnectionMode = ConnectionMode.GLOBAL_OUTPUT_MIX,
    val silentKeepAlive: Boolean = false,
    val bypassOriginal: Boolean = false,
    val precisionMode: Boolean = false,
    val activePresetId: String = "studio_ref",
    val activePresetName: String = "Studio Reference",
    val autoEqProfileId: String? = null,
    val autoEqProfileName: String? = null
)

@Serializable
data class EqPreset(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val bandGainsDb: List<Float>,
    val bassBoostStrength: Int = 0,
    val subBassPunch: Float = 0f,
    val trebleBoost: Float = 0f,
    val vocalClarity: Float = 0f,
    val virtualizerStrength: Int = 0,
    val loudnessEnhancerPercent: Int = 0,
    val eightDEnabled: Boolean = false,
    val eightDSpeed: Float = 0.6f,
    val eightDDepth: Float = 0.85f,
    val reverbPreset: ReverbPreset = ReverbPreset.NONE,
    val isCustom: Boolean = false,
    val artworkKey: String = "studio"
)

data class AutoEqProfile(
    val id: String,
    val name: String,
    val brand: String,
    val type: String,
    val preampDb: Float,
    val gains10Band: List<Float>,
    val gains31Band: List<Float>
)

@Serializable
enum class RuleTriggerType(val label: String) {
    APP("Active App"),
    DEVICE("Output Device"),
    TIME("Time Schedule")
}

@Serializable
data class AutoSwitchRule(
    val id: String,
    val name: String,
    val triggerType: RuleTriggerType,
    val matchValue: String,
    val presetId: String,
    val presetName: String,
    val enabled: Boolean = true,
    val priority: Int = 0
)

data class NowPlayingInfo(
    val title: String = "No Active Track",
    val artist: String = "Play Spotify, YouTube, or Sound Studio",
    val packageName: String = "",
    val isPlaying: Boolean = false,
    val canControl: Boolean = false
)

data class DiagnosticStatus(
    val engineType: String = "Initializing...",
    val dynamicsProcessingSupported: Boolean = false,
    val attachedSessionId: Int = 0,
    val activeSessionsCount: Int = 0,
    val equalizerAttached: Boolean = false,
    val bassBoostAttached: Boolean = false,
    val virtualizerAttached: Boolean = false,
    val loudnessAttached: Boolean = false,
    val reverbAttached: Boolean = false,
    val visualizerAttached: Boolean = false,
    val outputDevice: OutputDeviceType = OutputDeviceType.UNKNOWN,
    val lastError: String? = null
)

/**
 * Expands 10-band gains (31Hz .. 16kHz) smoothly into 31-band ISO gains via log-frequency linear interpolation.
 */
fun interpolate10To31(gains10: List<Float>): List<Float> {
    if (gains10.size != 10) return List(31) { 0f }
    val result = MutableList(31) { 0f }
    for (i in 0 until 31) {
        val f = BAND_FREQUENCIES_31[i].toFloat()
        val logF = ln(f)
        var found = false
        for (j in 0 until 9) {
            val idxA = BAND_INDICES_10[j]
            val idxB = BAND_INDICES_10[j + 1]
            val logA = ln(BAND_FREQUENCIES_31[idxA].toFloat())
            val logB = ln(BAND_FREQUENCIES_31[idxB].toFloat())
            if (logF <= logA) {
                result[i] = gains10[0]
                found = true
                break
            } else if (logF in logA..logB) {
                val t = (logF - logA) / (logB - logA)
                result[i] = gains10[j] + (gains10[j + 1] - gains10[j]) * t
                found = true
                break
            }
        }
        if (!found) {
            result[i] = gains10[9]
        }
    }
    return result
}

/**
 * Evaluates a Parametric EQ filter's approximate dB response at [freqHz] for visual curve & DynamicsProcessing mapping.
 */
fun ParametricFilter.evaluateDbAt(freqHz: Float): Float {
    if (!enabled || gainDb == 0f) return 0f
    val ratio = freqHz / frequencyHz.coerceAtLeast(20f)
    val octaves = ln(ratio) / ln(2f)
    return when (type) {
        ParametricFilterType.PEAKING -> {
            val sigma = (0.65f / qFactor.coerceIn(0.25f, 12f))
            gainDb * exp(-(octaves * octaves) / (2f * sigma * sigma))
        }
        ParametricFilterType.LOW_SHELF -> {
            val slope = (1.5f * qFactor.coerceIn(0.3f, 4f))
            val sig = 1f / (1f + exp(octaves * slope * 2.2f))
            gainDb * sig
        }
        ParametricFilterType.HIGH_SHELF -> {
            val slope = (1.5f * qFactor.coerceIn(0.3f, 4f))
            val sig = 1f / (1f + exp(-octaves * slope * 2.2f))
            gainDb * sig
        }
    }
}

/**
 * Computes the final combined 31-band gain array (dB) combining Graphic/Parametric EQ,
 * AutoEQ headphone curve, Sub-Bass Punch, Vocal Clarity (2kHz-5kHz), and Treble Boost.
 */
fun AudioEffectState.computeEffective31BandGains(autoEqProfile: AutoEqProfile?): FloatArray {
    val out = FloatArray(31)
    for (i in 0 until 31) {
        val freq = BAND_FREQUENCIES_31[i].toFloat()
        var gain = preampGainDb
        if (eqMode == EqMode.PARAMETRIC) {
            for (filter in parametricFilters) {
                gain += filter.evaluateDbAt(freq)
            }
        } else {
            gain += bandGainsDb.getOrElse(i) { 0f }
        }
        if (autoEqProfile != null) {
            gain += autoEqProfile.gains31Band.getOrElse(i) { 0f } + autoEqProfile.preampDb * 0.35f
        }
        // Sub-bass punch (< 90 Hz)
        if (freq <= 100f && subBassPunch > 0f) {
            val weight = ((100f - freq) / 80f).coerceIn(0.15f, 1f)
            gain += subBassPunch * 7.5f * weight
        }
        // Vocal clarity / presence exciter (2 kHz - 5 kHz)
        if (freq in 1600f..6300f && vocalClarity > 0f) {
            val dist = kotlin.math.abs(ln(freq / 3150f))
            val bell = exp(-dist * dist * 2.8f)
            gain += vocalClarity * 6.0f * bell
        }
        // Treble air boost (> 6 kHz)
        if (freq >= 6300f && trebleBoost > 0f) {
            val weight = ((ln(freq) - ln(5000f)) / (ln(20000f) - ln(5000f))).coerceIn(0f, 1f)
            gain += trebleBoost * 7.0f * weight.pow(0.85f)
        }
        out[i] = gain.coerceIn(-15f, 15f)
    }
    return out
}
