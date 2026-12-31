package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioEffectState
import com.example.model.AutoSwitchRule
import com.example.model.EqPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.sonicDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonic_31_pro_prefs")

class DataStoreRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val EFFECT_STATE_JSON = stringPreferencesKey("effect_state_json")
        val CUSTOM_PRESETS_JSON = stringPreferencesKey("custom_presets_json")
        val AUTO_SWITCH_RULES_JSON = stringPreferencesKey("auto_switch_rules_json")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val ACCENT_THEME_ID = stringPreferencesKey("accent_theme_id")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_INTERVAL_MIN = intPreferencesKey("reminder_interval_min")
        val LISTENING_MINUTES_TODAY = intPreferencesKey("listening_minutes_today")
    }

    val effectStateFlow: Flow<AudioEffectState> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.EFFECT_STATE_JSON]?.let { raw ->
            runCatching { json.decodeFromString<AudioEffectState>(raw) }.getOrNull()
        } ?: AudioEffectState()
    }

    val customPresetsFlow: Flow<List<EqPreset>> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_PRESETS_JSON]?.let { raw ->
            runCatching { json.decodeFromString<List<EqPreset>>(raw) }.getOrNull()
        } ?: emptyList()
    }

    val autoSwitchRulesFlow: Flow<List<AutoSwitchRule>> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.AUTO_SWITCH_RULES_JSON]?.let { raw ->
            runCatching { json.decodeFromString<List<AutoSwitchRule>>(raw) }.getOrNull()
        } ?: PresetCatalog.defaultAutoSwitchRules
    }

    val geminiApiKeyFlow: Flow<String> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.GEMINI_API_KEY] ?: ""
    }

    val accentThemeIdFlow: Flow<String> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.ACCENT_THEME_ID] ?: "neon_cyan"
    }

    val onboardingDoneFlow: Flow<Boolean> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_DONE] ?: false
    }

    val remindersEnabledFlow: Flow<Boolean> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.REMINDERS_ENABLED] ?: true
    }

    val reminderIntervalMinFlow: Flow<Int> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.REMINDER_INTERVAL_MIN] ?: 60
    }

    val listeningMinutesTodayFlow: Flow<Int> = context.sonicDataStore.data.map { prefs ->
        prefs[Keys.LISTENING_MINUTES_TODAY] ?: 0
    }

    suspend fun saveEffectState(state: AudioEffectState) {
        context.sonicDataStore.edit { prefs ->
            prefs[Keys.EFFECT_STATE_JSON] = json.encodeToString(state)
        }
    }

    suspend fun saveCustomPresets(presets: List<EqPreset>) {
        context.sonicDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_PRESETS_JSON] = json.encodeToString(presets)
        }
    }

    suspend fun saveAutoSwitchRules(rules: List<AutoSwitchRule>) {
        context.sonicDataStore.edit { prefs ->
            prefs[Keys.AUTO_SWITCH_RULES_JSON] = json.encodeToString(rules)
        }
    }

    suspend fun saveGeminiApiKey(apiKey: String) {
        context.sonicDataStore.edit { prefs ->
            prefs[Keys.GEMINI_API_KEY] = apiKey.trim()
        }
    }

    suspend fun saveAccentThemeId(themeId: String) {
        context.sonicDataStore.edit { prefs ->
            prefs[Keys.ACCENT_THEME_ID] = themeId
        }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.sonicDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = done
        }
    }

    suspend fun saveReminderSettings(enabled: Boolean, intervalMinutes: Int) {
        context.sonicDataStore.edit { prefs ->
            prefs[Keys.REMINDERS_ENABLED] = enabled
            prefs[Keys.REMINDER_INTERVAL_MIN] = intervalMinutes
        }
    }

    suspend fun addListeningMinute() {
        context.sonicDataStore.edit { prefs ->
            val current = prefs[Keys.LISTENING_MINUTES_TODAY] ?: 0
            prefs[Keys.LISTENING_MINUTES_TODAY] = current + 1
        }
    }

    fun exportPresetJson(preset: EqPreset): String = json.encodeToString(preset)

    fun importPresetJson(raw: String): EqPreset? = runCatching {
        json.decodeFromString<EqPreset>(raw.trim()).copy(
            id = "imported_${System.currentTimeMillis()}",
            isCustom = true
        )
    }.getOrNull()
}
