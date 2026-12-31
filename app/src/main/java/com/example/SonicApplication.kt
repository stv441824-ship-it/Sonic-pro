package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.audio.DspEngineController
import com.example.audio.SonicForegroundService
import com.example.audio.SonicNotificationListenerService
import com.example.audio.SoundStudioPlayer
import com.example.audio.VoiceFeedbackManager
import com.example.data.AutoEqRepository
import com.example.data.DataStoreRepository
import com.example.data.GeminiAiService
import com.example.data.PresetCatalog
import com.example.model.AudioEffectState
import com.example.model.AutoEqProfile
import com.example.model.AutoSwitchRule
import com.example.model.EqPreset
import com.example.model.OutputDeviceType
import com.example.model.RuleTriggerType
import com.example.widget.SonicLargeWidgetProvider
import com.example.widget.SonicSmallWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

class SonicApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(private val app: Application) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val dataStore = DataStoreRepository(app)
    val autoEqRepository = AutoEqRepository(app)
    val geminiAiService = GeminiAiService()
    val soundStudioPlayer = SoundStudioPlayer()
    val dspEngine = DspEngineController(app, soundStudioPlayer)
    val voiceFeedback = VoiceFeedbackManager(app)

    private val _voiceStatusEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val voiceStatusEvents: SharedFlow<String> = _voiceStatusEvents.asSharedFlow()

    private val _effectState = MutableStateFlow(AudioEffectState())
    val effectState: StateFlow<AudioEffectState> = _effectState.asStateFlow()

    private val _autoEqProfiles = MutableStateFlow<List<AutoEqProfile>>(emptyList())
    val autoEqProfiles: StateFlow<List<AutoEqProfile>> = _autoEqProfiles.asStateFlow()

    private val _activeAutoEq = MutableStateFlow<AutoEqProfile?>(null)
    val activeAutoEq: StateFlow<AutoEqProfile?> = _activeAutoEq.asStateFlow()

    private val _sleepTimerRemainingSec = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSec: StateFlow<Int?> = _sleepTimerRemainingSec.asStateFlow()

    private val _earRestAlertVisible = MutableStateFlow(false)
    val earRestAlertVisible: StateFlow<Boolean> = _earRestAlertVisible.asStateFlow()

    private val _activeAppPackage = MutableStateFlow("")
    val activeAppPackage: StateFlow<String> = _activeAppPackage.asStateFlow()

    val customPresets: StateFlow<List<EqPreset>> = dataStore.customPresetsFlow
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val allPresets: StateFlow<List<EqPreset>> = combine(customPresets) { custom ->
        custom[0] + PresetCatalog.defaultPresets
    }.stateIn(scope, SharingStarted.Eagerly, PresetCatalog.defaultPresets)

    val autoSwitchRules: StateFlow<List<AutoSwitchRule>> = dataStore.autoSwitchRulesFlow
        .stateIn(scope, SharingStarted.Eagerly, PresetCatalog.defaultAutoSwitchRules)

    val geminiApiKey: StateFlow<String> = dataStore.geminiApiKeyFlow
        .stateIn(scope, SharingStarted.Eagerly, "")

    val accentThemeId: StateFlow<String> = dataStore.accentThemeIdFlow
        .stateIn(scope, SharingStarted.Eagerly, "neon_cyan")

    val onboardingDone: StateFlow<Boolean> = dataStore.onboardingDoneFlow
        .stateIn(scope, SharingStarted.Eagerly, false)

    val remindersEnabled: StateFlow<Boolean> = dataStore.remindersEnabledFlow
        .stateIn(scope, SharingStarted.Eagerly, true)

    val reminderIntervalMin: StateFlow<Int> = dataStore.reminderIntervalMinFlow
        .stateIn(scope, SharingStarted.Eagerly, 60)

    val listeningMinutesToday: StateFlow<Int> = dataStore.listeningMinutesTodayFlow
        .stateIn(scope, SharingStarted.Eagerly, 0)

    private val undoStack = ArrayDeque<AudioEffectState>()
    private val redoStack = ArrayDeque<AudioEffectState>()

    private var sleepTimerJob: Job? = null
    private var lastAutoSwitchedRuleId: String? = null

    init {
        scope.launch {
            val loadedProfiles = autoEqRepository.loadProfiles()
            _autoEqProfiles.value = loadedProfiles

            val savedState = dataStore.effectStateFlow.first()
            _effectState.value = savedState
            _activeAutoEq.value = loadedProfiles.firstOrNull { it.id == savedState.autoEqProfileId }
            dspEngine.applyState(savedState, _activeAutoEq.value)
        }

        // Evaluate Device / Time Auto-Switch rules & listening time wellness tracker
        scope.launch {
            dspEngine.outputDevice.collect { device ->
                evaluateAutoSwitchRules(activeAppPackage.value, device)
            }
        }

        scope.launch {
            var sessionContinuousMin = 0
            while (isActive) {
                delay(60_000L)
                evaluateAutoSwitchRules(activeAppPackage.value, dspEngine.outputDevice.value)
                val playing = soundStudioPlayer.activeSample.value != null ||
                    SonicNotificationListenerService.nowPlaying.value.isPlaying
                if (playing) {
                    dataStore.addListeningMinute()
                    sessionContinuousMin++
                    val enabled = remindersEnabled.value
                    val interval = reminderIntervalMin.value
                    if (enabled && interval > 0 && sessionContinuousMin >= interval) {
                        sessionContinuousMin = 0
                        triggerEarRestReminder(interval)
                    }
                } else {
                    sessionContinuousMin = 0
                }
            }
        }
    }

    fun updateEffectState(recordUndo: Boolean = true, transform: (AudioEffectState) -> AudioEffectState) {
        val prev = _effectState.value
        val next = transform(prev)
        if (prev == next) return
        if (recordUndo) {
            if (undoStack.size >= 30) undoStack.removeFirst()
            undoStack.addLast(prev)
            redoStack.clear()
        }
        _effectState.value = next
        dspEngine.applyState(next, _activeAutoEq.value)
        scope.launch {
            dataStore.saveEffectState(next)
            SonicSmallWidgetProvider.updateAll(app)
            SonicLargeWidgetProvider.updateAll(app)
        }
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_effectState.value)
        _effectState.value = prev
        dspEngine.applyState(prev, _activeAutoEq.value)
        scope.launch { dataStore.saveEffectState(prev) }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_effectState.value)
        _effectState.value = next
        dspEngine.applyState(next, _activeAutoEq.value)
        scope.launch { dataStore.saveEffectState(next) }
    }

    fun toggleMasterPower() {
        updateEffectState(recordUndo = false) { it.copy(masterEnabled = !it.masterEnabled) }
    }

    fun toggleEightD() {
        updateEffectState { it.copy(eightDEnabled = !it.eightDEnabled) }
    }

    fun toggleBypass() {
        updateEffectState(recordUndo = false) { it.copy(bypassOriginal = !it.bypassOriginal) }
    }

    fun setBypassHold(holding: Boolean) {
        updateEffectState(recordUndo = false) { it.copy(bypassOriginal = holding) }
    }

    fun applyPreset(preset: EqPreset) {
        updateEffectState { state ->
            state.copy(
                bandGainsDb = preset.bandGainsDb.take(31).let {
                    if (it.size == 31) it else List(31) { idx -> it.getOrElse(idx) { 0f } }
                },
                bassBoostStrength = preset.bassBoostStrength,
                subBassPunch = preset.subBassPunch,
                trebleBoost = preset.trebleBoost,
                vocalClarity = preset.vocalClarity,
                virtualizerStrength = preset.virtualizerStrength,
                loudnessEnhancerPercent = preset.loudnessEnhancerPercent,
                eightDEnabled = preset.eightDEnabled,
                eightDSpeed = preset.eightDSpeed,
                eightDDepth = preset.eightDDepth,
                reverbPreset = preset.reverbPreset,
                activePresetId = preset.id,
                activePresetName = preset.name
            )
        }
    }

    fun cycleNextPreset() {
        val list = allPresets.value
        if (list.isEmpty()) return
        val curIdx = list.indexOfFirst { it.id == _effectState.value.activePresetId }
        val next = list[(curIdx + 1) % list.size]
        applyPreset(next)
    }

    fun saveCustomPreset(preset: EqPreset) {
        scope.launch {
            val current = customPresets.value.filterNot { it.id == preset.id }
            dataStore.saveCustomPresets(listOf(preset) + current)
        }
    }

    fun deleteCustomPreset(presetId: String) {
        scope.launch {
            dataStore.saveCustomPresets(customPresets.value.filterNot { it.id == presetId })
        }
    }

    fun selectAutoEqProfile(profile: AutoEqProfile?) {
        _activeAutoEq.value = profile
        updateEffectState {
            it.copy(
                autoEqProfileId = profile?.id,
                autoEqProfileName = profile?.name
            )
        }
    }

    fun addImportedAutoEq(profile: AutoEqProfile) {
        _autoEqProfiles.value = listOf(profile) + _autoEqProfiles.value
        selectAutoEqProfile(profile)
    }

    fun onActiveMediaAppDetected(packageName: String) {
        if (packageName == _activeAppPackage.value) return
        _activeAppPackage.value = packageName
        evaluateAutoSwitchRules(packageName, dspEngine.outputDevice.value)
    }

    fun saveAutoSwitchRules(rules: List<AutoSwitchRule>) {
        val reindexed = rules.mapIndexed { index, rule -> rule.copy(priority = index) }
        scope.launch {
            dataStore.saveAutoSwitchRules(reindexed)
            evaluateAutoSwitchRules(_activeAppPackage.value, dspEngine.outputDevice.value)
        }
    }

    private fun evaluateAutoSwitchRules(appPkg: String, device: OutputDeviceType) {
        val rules = autoSwitchRules.value.filter { it.enabled }.sortedBy { it.priority }
        val cal = Calendar.getInstance()
        val curMinOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val matched = rules.firstOrNull { rule ->
            when (rule.triggerType) {
                RuleTriggerType.APP -> appPkg.isNotBlank() && appPkg.contains(rule.matchValue, ignoreCase = true)
                RuleTriggerType.DEVICE -> device.name.equals(rule.matchValue, ignoreCase = true)
                RuleTriggerType.TIME -> isTimeWithinSchedule(curMinOfDay, rule.matchValue)
            }
        }

        if (matched != null && matched.id != lastAutoSwitchedRuleId) {
            val preset = allPresets.value.firstOrNull { it.id == matched.presetId }
            if (preset != null) {
                lastAutoSwitchedRuleId = matched.id
                applyPreset(preset)
            }
        } else if (matched == null) {
            lastAutoSwitchedRuleId = null
        }
    }

    private fun isTimeWithinSchedule(curMin: Int, rangeStr: String): Boolean {
        val parts = rangeStr.split("-")
        if (parts.size != 2) return false
        val start = parseHHMM(parts[0]) ?: return false
        val end = parseHHMM(parts[1]) ?: return false
        return if (start <= end) {
            curMin in start..end
        } else {
            curMin >= start || curMin <= end
        }
    }

    private fun parseHHMM(hhmm: String): Int? {
        val p = hhmm.trim().split(":")
        if (p.size != 2) return null
        val h = p[0].toIntOrNull() ?: return null
        val m = p[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _sleepTimerRemainingSec.value = null
            return
        }
        val totalSec = minutes * 60
        _sleepTimerRemainingSec.value = totalSec
        val originalPreamp = _effectState.value.preampGainDb

        sleepTimerJob = scope.launch {
            var rem = totalSec
            while (rem > 0 && isActive) {
                delay(1000L)
                rem--
                _sleepTimerRemainingSec.value = rem
                // Smooth auto-fade in the final 10 seconds
                if (rem in 1..10) {
                    val fadeDb = originalPreamp - ((10 - rem) * 1.2f)
                    updateEffectState(recordUndo = false) {
                        it.copy(preampGainDb = fadeDb.coerceIn(-12f, 12f))
                    }
                }
            }
            if (rem == 0) {
                soundStudioPlayer.stopSample()
                SonicNotificationListenerService.pausePlaybackForSleepTimer()
                updateEffectState(recordUndo = false) {
                    it.copy(preampGainDb = originalPreamp)
                }
                _sleepTimerRemainingSec.value = null
            }
        }
    }

    fun dismissEarRestAlert() {
        _earRestAlertVisible.value = false
    }

    private fun triggerEarRestReminder(intervalMin: Int) {
        _earRestAlertVisible.value = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                app,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val nm = app.getSystemService(NotificationManager::class.java)
        val n = NotificationCompat.Builder(app, SonicForegroundService.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sonic_tile)
            .setContentTitle("Ear Wellness Break")
            .setContentText("You've been listening for $intervalMin min. Take a 5-minute ear rest.")
            .setAutoCancel(true)
            .build()
        nm.notify(SonicForegroundService.REMINDER_NOTIFICATION_ID, n)
    }

    suspend fun tuneFromVoiceCommand(
        spokenCommand: String,
        speakConfirmation: Boolean = true
    ): Result<EqPreset> {
        val clean = spokenCommand.trim()
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Empty voice command"))
        }
        val result = geminiAiService.generateVoiceEq31FromSpeech(geminiApiKey.value, clean)
        result.onSuccess { preset ->
            saveCustomPreset(preset)
            applyPreset(preset)
            val msg = "${preset.name} applied!"
            _voiceStatusEvents.tryEmit(msg)
            if (speakConfirmation) {
                voiceFeedback.speak(msg)
            }
        }.onFailure { err ->
            val errMsg = err.message ?: "Voice tuning failed"
            _voiceStatusEvents.tryEmit(errMsg)
        }
        return result
    }
}
