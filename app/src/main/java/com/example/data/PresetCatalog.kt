package com.example.data

import com.example.model.AutoSwitchRule
import com.example.model.EqPreset
import com.example.model.ReverbPreset
import com.example.model.RuleTriggerType
import com.example.model.interpolate10To31

object PresetCatalog {

    val defaultPresets: List<EqPreset> = listOf(
        EqPreset(
            id = "studio_ref",
            name = "Studio Reference",
            category = "Reference",
            description = "Transparent mastering response with soft limiter protection.",
            bandGainsDb = List(31) { 0f },
            bassBoostStrength = 0,
            subBassPunch = 0f,
            trebleBoost = 0f,
            vocalClarity = 0.1f,
            virtualizerStrength = 0,
            reverbPreset = ReverbPreset.NONE,
            artworkKey = "studio"
        ),
        EqPreset(
            id = "bass_boost",
            name = "Bass Boost Extreme",
            category = "Bass",
            description = "Deep sub-bass slam with tight mid-bass punch.",
            bandGainsDb = interpolate10To31(listOf(6.5f, 5.5f, 3.8f, 1.5f, 0f, -0.5f, 0.5f, 1.5f, 2.2f, 2.0f)),
            bassBoostStrength = 720,
            subBassPunch = 0.65f,
            trebleBoost = 0.15f,
            vocalClarity = 0.2f,
            virtualizerStrength = 250,
            reverbPreset = ReverbPreset.NONE,
            artworkKey = "bass"
        ),
        EqPreset(
            id = "eight_d_concert",
            name = "8D Concert Arena",
            category = "Spatial 8D",
            description = "360° orbiting soundstage with live arena acoustics.",
            bandGainsDb = interpolate10To31(listOf(3.5f, 2.8f, 1.2f, 0f, 0.5f, 1.5f, 2.5f, 3.2f, 3.5f, 2.8f)),
            bassBoostStrength = 380,
            subBassPunch = 0.35f,
            trebleBoost = 0.30f,
            vocalClarity = 0.40f,
            virtualizerStrength = 820,
            eightDEnabled = true,
            eightDSpeed = 0.75f,
            eightDDepth = 0.90f,
            reverbPreset = ReverbPreset.CONCERT_ARENA,
            artworkKey = "spatial"
        ),
        EqPreset(
            id = "acoustic",
            name = "Acoustic Warmth",
            category = "Acoustic",
            description = "Natural wooden body resonance and silky string harmonics.",
            bandGainsDb = interpolate10To31(listOf(1.5f, 2.0f, 2.2f, 1.2f, 0.5f, 1.0f, 2.4f, 3.0f, 2.5f, 1.8f)),
            bassBoostStrength = 180,
            subBassPunch = 0.15f,
            trebleBoost = 0.25f,
            vocalClarity = 0.35f,
            virtualizerStrength = 220,
            reverbPreset = ReverbPreset.SMALL_ROOM,
            artworkKey = "studio"
        ),
        EqPreset(
            id = "lofi_chill",
            name = "Lo-Fi Midnight",
            category = "Chill",
            description = "Warm analog tape roll-off with cozy sub-lows.",
            bandGainsDb = interpolate10To31(listOf(3.0f, 3.5f, 2.5f, 1.2f, 0.4f, -0.8f, -1.8f, -3.2f, -4.5f, -5.5f)),
            bassBoostStrength = 350,
            subBassPunch = 0.30f,
            trebleBoost = 0f,
            vocalClarity = 0.1f,
            virtualizerStrength = 350,
            reverbPreset = ReverbPreset.SMALL_ROOM,
            artworkKey = "bass"
        ),
        EqPreset(
            id = "pop_sparkle",
            name = "Pop Sparkle",
            category = "Pop",
            description = "Crisp vocal air and modern radio-ready low end.",
            bandGainsDb = interpolate10To31(listOf(2.2f, 3.0f, 1.8f, -0.5f, -1.0f, 0.5f, 2.0f, 3.2f, 3.8f, 3.0f)),
            bassBoostStrength = 300,
            subBassPunch = 0.25f,
            trebleBoost = 0.40f,
            vocalClarity = 0.55f,
            virtualizerStrength = 300,
            loudnessEnhancerPercent = 15,
            reverbPreset = ReverbPreset.STUDIO,
            artworkKey = "studio"
        ),
        EqPreset(
            id = "rock_arena",
            name = "Arena Rock",
            category = "Rock",
            description = "Snappy snare attack, crunching guitars, and stadium lift.",
            bandGainsDb = interpolate10To31(listOf(4.0f, 3.2f, 1.5f, -1.2f, -1.5f, 0.8f, 2.6f, 3.8f, 4.2f, 3.5f)),
            bassBoostStrength = 420,
            subBassPunch = 0.30f,
            trebleBoost = 0.35f,
            vocalClarity = 0.30f,
            virtualizerStrength = 450,
            reverbPreset = ReverbPreset.LARGE_HALL,
            artworkKey = "bass"
        ),
        EqPreset(
            id = "gaming_fps",
            name = "Tactical Gaming",
            category = "Gaming",
            description = "Boosted 2kHz–6kHz footstep cues with wide 3D spatial imaging.",
            bandGainsDb = interpolate10To31(listOf(-2.0f, -1.5f, -0.5f, 0.5f, 1.2f, 2.2f, 4.5f, 5.2f, 4.0f, 2.5f)),
            bassBoostStrength = 100,
            subBassPunch = 0.1f,
            trebleBoost = 0.45f,
            vocalClarity = 0.70f,
            virtualizerStrength = 850,
            reverbPreset = ReverbPreset.NONE,
            artworkKey = "spatial"
        ),
        EqPreset(
            id = "jazz_club",
            name = "Velvet Jazz",
            category = "Jazz",
            description = "Rich upright bass warmth and natural brass shimmer.",
            bandGainsDb = interpolate10To31(listOf(2.5f, 2.8f, 1.8f, 1.0f, 0.2f, 0.8f, 1.6f, 2.2f, 2.0f, 1.5f)),
            bassBoostStrength = 240,
            subBassPunch = 0.20f,
            trebleBoost = 0.20f,
            vocalClarity = 0.25f,
            virtualizerStrength = 320,
            reverbPreset = ReverbPreset.SMALL_ROOM,
            artworkKey = "studio"
        ),
        EqPreset(
            id = "vocal_podcast",
            name = "Podcast & Vocal",
            category = "Vocal",
            description = "Cuts low rumble and isolates crystal-clear speech.",
            bandGainsDb = interpolate10To31(listOf(-4.5f, -3.5f, -1.5f, 0.5f, 1.8f, 3.2f, 4.2f, 3.5f, 1.5f, 0f)),
            bassBoostStrength = 0,
            subBassPunch = 0f,
            trebleBoost = 0.15f,
            vocalClarity = 0.80f,
            virtualizerStrength = 120,
            loudnessEnhancerPercent = 20,
            reverbPreset = ReverbPreset.NONE,
            artworkKey = "spatial"
        )
    )

    val defaultAutoSwitchRules: List<AutoSwitchRule> = listOf(
        AutoSwitchRule(
            id = "rule_spotify",
            name = "Spotify Hi-Fi",
            triggerType = RuleTriggerType.APP,
            matchValue = "com.spotify.music",
            presetId = "pop_sparkle",
            presetName = "Pop Sparkle",
            enabled = false,
            priority = 0
        ),
        AutoSwitchRule(
            id = "rule_youtube",
            name = "YouTube & Podcasts",
            triggerType = RuleTriggerType.APP,
            matchValue = "com.google.android.youtube",
            presetId = "vocal_podcast",
            presetName = "Podcast & Vocal",
            enabled = false,
            priority = 1
        ),
        AutoSwitchRule(
            id = "rule_bt",
            name = "Bluetooth Spatial",
            triggerType = RuleTriggerType.DEVICE,
            matchValue = "BLUETOOTH",
            presetId = "eight_d_concert",
            presetName = "8D Concert Arena",
            enabled = false,
            priority = 2
        ),
        AutoSwitchRule(
            id = "rule_night",
            name = "Late Night Mode (22:00 - 06:00)",
            triggerType = RuleTriggerType.TIME,
            matchValue = "22:00-06:00",
            presetId = "lofi_chill",
            presetName = "Lo-Fi Midnight",
            enabled = false,
            priority = 3
        )
    )
}
