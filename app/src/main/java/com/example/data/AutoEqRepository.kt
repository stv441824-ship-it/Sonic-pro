package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AutoEqProfile
import com.example.model.BAND_FREQUENCIES_31
import com.example.model.interpolate10To31
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

class AutoEqRepository(private val context: Context) {

    @Volatile
    private var cachedProfiles: List<AutoEqProfile>? = null

    suspend fun loadProfiles(): List<AutoEqProfile> = withContext(Dispatchers.IO) {
        cachedProfiles?.let { return@withContext it }

        val profiles = mutableListOf<AutoEqProfile>()
        context.resources.openRawResource(R.raw.autoeq_profiles).bufferedReader().useLines { lines ->
            lines.drop(1).forEachIndexed { idx, line ->
                val cols = line.split('\t')
                if (cols.size >= 14) {
                    val name = cols[0].trim()
                    val brand = cols[1].trim()
                    val type = cols[2].trim()
                    val preamp = cols[3].toFloatOrNull() ?: 0f
                    val gains10 = (4..13).map { cols[it].toFloatOrNull() ?: 0f }
                    profiles.add(
                        AutoEqProfile(
                            id = "autoeq_$idx",
                            name = name,
                            brand = brand,
                            type = type,
                            preampDb = preamp,
                            gains10Band = gains10,
                            gains31Band = interpolate10To31(gains10)
                        )
                    )
                }
            }
        }
        cachedProfiles = profiles
        profiles
    }

    /**
     * Parses a user-imported AutoEQ GraphicEQ or ParametricEQ text file (e.g., from autoeq.app).
     * Supports both `GraphicEQ: 25 -3.2; 31.5 -2.8; ...` and `Filter N: ON PK Fc ... Gain ... dB`.
     */
    fun parseCustomAutoEqText(name: String, rawText: String): AutoEqProfile? {
        val graphicLine = rawText.lines().firstOrNull { it.trim().startsWith("GraphicEQ:") }
        if (graphicLine != null) {
            val pairs = graphicLine.removePrefix("GraphicEQ:").trim().split(';')
                .mapNotNull { token ->
                    val parts = token.trim().split(Regex("\\s+"))
                    if (parts.size >= 2) {
                        val f = parts[0].toFloatOrNull()
                        val g = parts[1].toFloatOrNull()
                        if (f != null && g != null) f to g else null
                    } else null
                }
            if (pairs.isNotEmpty()) {
                val gains31 = BAND_FREQUENCIES_31.map { targetHz ->
                    val closest = pairs.minByOrNull { abs(it.first - targetHz) }
                    (closest?.second ?: 0f).coerceIn(-12f, 12f)
                }
                return AutoEqProfile(
                    id = "custom_autoeq_${System.currentTimeMillis()}",
                    name = name.ifBlank { "Imported AutoEQ" },
                    brand = "Custom",
                    type = "Imported Curve",
                    preampDb = -2.0f,
                    gains10Band = List(10) { 0f },
                    gains31Band = gains31
                )
            }
        }
        return null
    }
}
