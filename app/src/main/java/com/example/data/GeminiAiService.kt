package com.example.data

import com.example.model.EqPreset
import com.example.model.ReverbPreset
import com.example.model.interpolate10To31
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiGenerateRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val temperature: Float = 0.45f,
    val responseMimeType: String = "application/json"
)

@JsonClass(generateAdapter = true)
data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate>?
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent?
)

@JsonClass(generateAdapter = true)
data class GeminiModelsListResponse(
    val models: List<GeminiModelInfo>?
)

@JsonClass(generateAdapter = true)
data class GeminiModelInfo(
    val name: String,
    val supportedGenerationMethods: List<String>?
)

/**
 * Structured JSON schema returned by Gemini for "Make Sound with Words".
 * Includes 10-band EQ gains, DSP rack settings, 8D spatial audio parameters, and reverb preset.
 */
@JsonClass(generateAdapter = true)
data class GeminiSoundPresetDto(
    @Json(name = "preset_name") val presetName: String = "AI Custom Sound",
    @Json(name = "description") val description: String = "",
    @Json(name = "band_gains_10") val bandGains10: List<Float> = List(10) { 0f },
    @Json(name = "bass_boost") val bassBoost: Int = 0,
    @Json(name = "treble_boost") val trebleBoost: Float = 0f,
    @Json(name = "virtualizer") val virtualizer: Int = 0,
    @Json(name = "vocal_clarity") val vocalClarity: Float = 0f,
    @Json(name = "loudness_percent") val loudnessPercent: Int = 0,
    @Json(name = "enable_8d") val enable8d: Boolean = false,
    @Json(name = "speed_8d") val speed8d: Float = 0.6f,
    @Json(name = "depth_8d") val depth8d: Float = 0.85f,
    @Json(name = "reverb_preset") val reverbPreset: String = "NONE"
)

/**
 * Strict 31-band Voice-to-EQ JSON schema for Hindi, Hinglish, and English voice commands.
 */
@JsonClass(generateAdapter = true)
data class GeminiVoiceEq31Dto(
    @Json(name = "preset_name") val presetName: String = "Voice EQ",
    @Json(name = "bands_db") val bandsDb: List<Float> = List(31) { 0f },
    @Json(name = "bass_boost") val bassBoost: Int = 0,
    @Json(name = "virtualizer") val virtualizer: Int = 0,
    @Json(name = "enable_8d") val enable8d: Boolean = false
)

interface GeminiRestApi {
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateSoundPreset(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body request: GeminiGenerateRequest
    ): GeminiGenerateResponse

    @GET("v1beta/models")
    suspend fun listModels(
        @Query("key") apiKey: String
    ): GeminiModelsListResponse
}

class GeminiAiService {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val presetAdapter = moshi.adapter(GeminiSoundPresetDto::class.java)
    private val voiceEqAdapter = moshi.adapter(GeminiVoiceEq31Dto::class.java)

    @Volatile
    private var cachedWorkingModel: String? = null

    private val defaultCandidateModels = listOf(
        "gemini-3-flash-preview",
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash",
        "gemini-2.0-flash-lite",
        "gemini-1.5-flash"
    )

    private val excludedModelTokens = listOf(
        "tts", "image", "imagen", "veo", "embedding", "robotics",
        "computer-use", "audio", "live", "dialog", "aqa", "lyria"
    )

    private val api: GeminiRestApi by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl("https://generativelanguage.googleapis.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiRestApi::class.java)
    }

    private suspend fun executeWithModelFallback(
        cleanApiKey: String,
        request: GeminiGenerateRequest
    ): GeminiGenerateResponse {
        val tried = LinkedHashSet<String>()
        val initialQueue = buildList {
            cachedWorkingModel?.let { add(it) }
            addAll(defaultCandidateModels)
        }.distinct()

        var lastErrorMsg: String? = null
        for (modelId in initialQueue) {
            tried.add(modelId)
            try {
                val res = api.generateSoundPreset(model = modelId, apiKey = cleanApiKey, request = request)
                cachedWorkingModel = modelId
                return res
            } catch (e: HttpException) {
                val errBody = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
                if (errBody.contains("API_KEY_INVALID", ignoreCase = true) ||
                    errBody.contains("API key not valid", ignoreCase = true)
                ) {
                    throw IllegalStateException("Invalid Gemini API key. Please check your key in Settings.")
                }
                if (e.code() == 404 || e.code() == 400) {
                    lastErrorMsg = "($modelId -> HTTP ${e.code()})"
                    continue
                }
                throw IllegalStateException("Gemini API error (${e.code()}): ${errBody.take(180).ifBlank { e.message() }}")
            }
        }

        // Fallback: query v1beta/models to auto-discover active text-generation Gemini models
        val discovered = runCatching {
            api.listModels(cleanApiKey).models.orEmpty()
                .filter { info ->
                    info.supportedGenerationMethods?.contains("generateContent") == true
                }
                .map { it.name.removePrefix("models/") }
                .filter { id ->
                    val lower = id.lowercase()
                    lower.contains("gemini") && excludedModelTokens.none { lower.contains(it) }
                }
                .sortedByDescending { id ->
                    val lower = id.lowercase()
                    when {
                        lower.contains("flash") && !lower.contains("lite") -> 4
                        lower.contains("flash") -> 3
                        lower.contains("pro") -> 2
                        else -> 1
                    }
                }
        }.getOrDefault(emptyList())

        for (modelId in discovered) {
            if (!tried.add(modelId)) continue
            try {
                val res = api.generateSoundPreset(model = modelId, apiKey = cleanApiKey, request = request)
                cachedWorkingModel = modelId
                return res
            } catch (e: HttpException) {
                val errBody = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
                if (e.code() == 404 || e.code() == 400) {
                    lastErrorMsg = "($modelId -> HTTP ${e.code()}): ${errBody.take(140)}"
                    continue
                }
                throw IllegalStateException("Gemini API error (${e.code()}): ${errBody.take(180).ifBlank { e.message() }}")
            }
        }

        throw IllegalStateException(
            "No compatible Gemini text model available for this API key ${lastErrorMsg ?: "(HTTP 404)"}."
        )
    }

    suspend fun generatePresetFromWords(
        apiKey: String,
        prompt: String
    ): Result<EqPreset> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Add your Gemini API key in Settings or below to generate AI presets.")
            )
        }
        runCatching {
            val systemPrompt = """
                You are Sonic 31 Pro's expert mastering & DSP sound engineer.
                Convert the user's natural-language sound description into a single JSON object with EXACT keys:
                {
                  "preset_name": "short evocative 2-4 word name",
                  "description": "1 sentence describing the sonic signature",
                  "band_gains_10": [10 floats from -12.0 to +12.0 for 31Hz, 63Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz],
                  "bass_boost": integer 0 to 1000,
                  "treble_boost": float 0.0 to 1.0,
                  "virtualizer": integer 0 to 1000,
                  "vocal_clarity": float 0.0 to 1.0,
                  "loudness_percent": integer 0 to 65,
                  "enable_8d": boolean (true if user mentions 8D, 360, orbiting, immersive moving sound, or spatial concert),
                  "speed_8d": float 0.1 to 2.0,
                  "depth_8d": float 0.0 to 1.0,
                  "reverb_preset": one of "HALL", "ROOM", "ARENA", "STUDIO", "NONE"
                }
                User request: "$prompt"
            """.trimIndent()

            val response = executeWithModelFallback(
                cleanApiKey = apiKey.trim().trim('"'),
                request = GeminiGenerateRequest(
                    contents = listOf(GeminiContent(parts = listOf(GeminiPart(systemPrompt)))),
                    generationConfig = GeminiGenerationConfig(
                        temperature = 0.45f,
                        responseMimeType = "application/json"
                    )
                )
            )

            val rawJson = response.candidates
                ?.firstOrNull()
                ?.content
                ?.parts
                ?.firstOrNull()
                ?.text
                ?.trim()
                ?.removePrefix("```json")
                ?.removePrefix("```")
                ?.removeSuffix("```")
                ?.trim()
                ?: error("Gemini returned an empty response.")

            val dto = presetAdapter.fromJson(rawJson)
                ?: error("Could not parse Gemini JSON preset.")

            val padded10 = (0 until 10).map { i ->
                dto.bandGains10.getOrElse(i) { 0f }.coerceIn(-12f, 12f)
            }
            val reverb = when (dto.reverbPreset.uppercase()) {
                "HALL", "LARGE_HALL" -> ReverbPreset.LARGE_HALL
                "ROOM", "SMALL_ROOM" -> ReverbPreset.SMALL_ROOM
                "ARENA", "CONCERT_ARENA" -> ReverbPreset.CONCERT_ARENA
                "STUDIO" -> ReverbPreset.STUDIO
                else -> ReverbPreset.NONE
            }

            EqPreset(
                id = "ai_${System.currentTimeMillis()}",
                name = dto.presetName.ifBlank { "AI Custom Sound" },
                category = "Gemini AI",
                description = dto.description.ifBlank { prompt },
                bandGainsDb = interpolate10To31(padded10),
                bassBoostStrength = dto.bassBoost.coerceIn(0, 1000),
                subBassPunch = (dto.bassBoost / 1200f).coerceIn(0f, 0.85f),
                trebleBoost = dto.trebleBoost.coerceIn(0f, 1f),
                vocalClarity = dto.vocalClarity.coerceIn(0f, 1f),
                virtualizerStrength = dto.virtualizer.coerceIn(0, 1000),
                loudnessEnhancerPercent = dto.loudnessPercent.coerceIn(0, 100),
                eightDEnabled = dto.enable8d,
                eightDSpeed = dto.speed8d.coerceIn(0.1f, 2.0f),
                eightDDepth = dto.depth8d.coerceIn(0f, 1f),
                reverbPreset = reverb,
                isCustom = true,
                artworkKey = if (dto.enable8d) "spatial" else if (dto.bassBoost >= 450) "bass" else "studio"
            )
        }
    }

    /**
     * Parses natural-language voice commands in Hindi, Hinglish, or English into an exact
     * 31-band EQ + BassBoost + Virtualizer + 8D JSON preset.
     */
    suspend fun generateVoiceEq31FromSpeech(
        apiKey: String,
        spokenCommand: String
    ): Result<EqPreset> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Set your Gemini API key in Settings first to use Voice-to-EQ.")
            )
        }
        runCatching {
            val systemInstruction = """
                You are Sonic 31 Pro's real-time Voice-to-EQ DSP interpreter.
                You understand English, Hindi, and Hinglish (e.g., "Mere ko punchy bass pasand hai, punchy bass kar do", "Iske bass ko +6dB aur treble ko +3dB kar do", "8D spatial hall chalu karo").
                Return ONLY valid JSON matching this exact schema (no markdown, no extra text):
                {
                  "preset_name": "Short 2-3 word title like Punchy Bass",
                  "bands_db": [exactly 31 floats between -12.0 and +12.0 for ISO bands: 20, 25, 31, 40, 50, 63, 80, 100, 125, 160, 200, 250, 315, 400, 500, 630, 800, 1k, 1.25k, 1.6k, 2k, 2.5k, 3.15k, 4k, 5k, 6.3k, 8k, 10k, 12.5k, 16k, 20k Hz],
                  "bass_boost": integer 0 to 1000,
                  "virtualizer": integer 0 to 1000,
                  "enable_8d": boolean
                }
                Spoken command: "$spokenCommand"
            """.trimIndent()

            val response = executeWithModelFallback(
                cleanApiKey = apiKey.trim().trim('"'),
                request = GeminiGenerateRequest(
                    contents = listOf(GeminiContent(parts = listOf(GeminiPart(systemInstruction)))),
                    generationConfig = GeminiGenerationConfig(
                        temperature = 0.25f,
                        responseMimeType = "application/json"
                    )
                )
            )

            val rawJson = response.candidates
                ?.firstOrNull()
                ?.content
                ?.parts
                ?.firstOrNull()
                ?.text
                ?.trim()
                ?.removePrefix("```json")
                ?.removePrefix("```")
                ?.removeSuffix("```")
                ?.trim()
                ?: error("Gemini returned an empty voice response.")

            val dto = voiceEqAdapter.fromJson(rawJson)
                ?: error("Could not parse Gemini 31-band Voice JSON.")

            val bands31 = List(31) { idx ->
                dto.bandsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
            }

            EqPreset(
                id = "voice_${System.currentTimeMillis()}",
                name = dto.presetName.ifBlank { "Voice EQ" },
                category = "Voice AI",
                description = spokenCommand,
                bandGainsDb = bands31,
                bassBoostStrength = dto.bassBoost.coerceIn(0, 1000),
                subBassPunch = (dto.bassBoost / 1200f).coerceIn(0f, 0.75f),
                virtualizerStrength = dto.virtualizer.coerceIn(0, 1000),
                eightDEnabled = dto.enable8d,
                isCustom = true,
                artworkKey = if (dto.enable8d) "spatial" else if (dto.bassBoost >= 450) "bass" else "studio"
            )
        }
    }
}
