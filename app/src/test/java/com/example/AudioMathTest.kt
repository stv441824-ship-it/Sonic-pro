package com.example

import com.example.model.AudioEffectState
import com.example.model.BAND_INDICES_10
import com.example.model.EqMode
import com.example.model.ParametricFilter
import com.example.model.ParametricFilterType
import com.example.model.computeEffective31BandGains
import com.example.model.evaluateDbAt
import com.example.model.interpolate10To31
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioMathTest {

    @Test
    fun interpolate10To31_preservesAnchorPoints() {
        val ten = listOf(6f, 4f, 2f, 0f, -2f, 0f, 2f, 4f, 3f, 1f)
        val out = interpolate10To31(ten)
        assertEquals(31, out.size)
        BAND_INDICES_10.forEachIndexed { idx, band31Idx ->
            assertEquals(ten[idx], out[band31Idx], 0.01f)
        }
    }

    @Test
    fun parametricPeakingFilter_peaksAtCenterFrequency() {
        val filter = ParametricFilter(
            id = "test",
            frequencyHz = 1000f,
            gainDb = 6f,
            qFactor = 2.0f,
            type = ParametricFilterType.PEAKING
        )
        assertEquals(6f, filter.evaluateDbAt(1000f), 0.05f)
        assertTrue(filter.evaluateDbAt(250f) < 1.5f)
        assertTrue(filter.evaluateDbAt(4000f) < 1.5f)
    }

    @Test
    fun effectiveGains_clampsAndAppliesFxLayers() {
        val state = AudioEffectState(
            eqMode = EqMode.THIRTY_ONE_BAND,
            bandGainsDb = List(31) { 10f },
            preampGainDb = 4f,
            subBassPunch = 1.0f,
            vocalClarity = 1.0f,
            trebleBoost = 1.0f
        )
        val gains = state.computeEffective31BandGains(null)
        assertEquals(31, gains.size)
        assertTrue(gains.all { it in -15f..15f })
    }
}
