package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.audio.SonicForegroundService
import com.example.audio.SonicNotificationListenerService
import com.example.model.AccentTheme
import com.example.ui.PermissionRationaleType
import com.example.ui.SonicViewModel
import com.example.ui.components.GeminiSoundWordsSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.PermissionExplanationSheet
import com.example.ui.screens.AutoSwitchScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PresetsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoundFxScreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.Sonic31ProTheme
import kotlinx.serialization.Serializable

@Serializable object RouteEqualizer
@Serializable object RouteSoundFx
@Serializable object RoutePresets
@Serializable object RouteAutoSwitch
@Serializable object RouteSettings

private data class NavTabItem<T : Any>(
    val route: T,
    val labelRes: Int,
    val icon: ImageVector,
    val tag: String
)

class MainActivity : ComponentActivity() {

    private var deepLinkPromptState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        SonicForegroundService.start(this)
        extractDeepLinkPrompt(intent)

        setContent {
            val vm: SonicViewModel = viewModel()
            val accentId by vm.accentThemeId.collectAsStateWithLifecycle()
            val accentTheme = remember(accentId) { AccentTheme.fromId(accentId) }
            val pendingDeepLink by deepLinkPromptState

            androidx.compose.runtime.LaunchedEffect(pendingDeepLink) {
                val cmd = pendingDeepLink
                if (!cmd.isNullOrBlank()) {
                    deepLinkPromptState.value = null
                    vm.onVoiceSpeechResult(cmd)
                }
            }

            Sonic31ProTheme(accentTheme = accentTheme) {
                SonicMainApp(vm = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLinkPrompt(intent)
    }

    private fun extractDeepLinkPrompt(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "sonic31" && data.host == "tune") {
            val prompt = data.getQueryParameter("prompt")
                ?: data.getQueryParameter("command")
                ?: data.getQueryParameter("text")
            if (!prompt.isNullOrBlank()) {
                deepLinkPromptState.value = prompt
            }
        }
    }
}

@Composable
private fun SonicMainApp(vm: SonicViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val effectState by vm.effectState.collectAsStateWithLifecycle()
    val spectrumBins by vm.spectrumBins.collectAsStateWithLifecycle()
    val eightDAngleDeg by vm.eightDAngleDeg.collectAsStateWithLifecycle()
    val eightDPan by vm.eightDPan.collectAsStateWithLifecycle()
    val outputDevice by vm.outputDevice.collectAsStateWithLifecycle()
    val diagnostics by vm.diagnostics.collectAsStateWithLifecycle()
    val presets by vm.allPresets.collectAsStateWithLifecycle()
    val autoEqProfiles by vm.autoEqProfiles.collectAsStateWithLifecycle()
    val activeAutoEq by vm.activeAutoEq.collectAsStateWithLifecycle()
    val autoSwitchRules by vm.autoSwitchRules.collectAsStateWithLifecycle()
    val geminiApiKey by vm.geminiApiKey.collectAsStateWithLifecycle()
    val geminiState by vm.geminiState.collectAsStateWithLifecycle()
    val accentId by vm.accentThemeId.collectAsStateWithLifecycle()
    val onboardingDone by vm.onboardingDone.collectAsStateWithLifecycle()
    val remindersEnabled by vm.remindersEnabled.collectAsStateWithLifecycle()
    val reminderIntervalMin by vm.reminderIntervalMin.collectAsStateWithLifecycle()
    val listeningMinutesToday by vm.listeningMinutesToday.collectAsStateWithLifecycle()
    val sleepTimerRemainingSec by vm.sleepTimerRemainingSec.collectAsStateWithLifecycle()
    val earRestAlertVisible by vm.earRestAlertVisible.collectAsStateWithLifecycle()
    val activeSample by vm.activeSample.collectAsStateWithLifecycle()
    val isTonePlaying by vm.isTonePlaying.collectAsStateWithLifecycle()
    val nowPlaying by vm.nowPlaying.collectAsStateWithLifecycle()
    val activePermissionSheet by vm.activePermissionSheet.collectAsStateWithLifecycle()
    val isFullScreenEq by vm.isFullScreenEq.collectAsStateWithLifecycle()
    val isVoiceListening by vm.isVoiceListening.collectAsStateWithLifecycle()
    val isVoiceProcessing by vm.isVoiceProcessing.collectAsStateWithLifecycle()
    val voiceTranscript by vm.voiceTranscript.collectAsStateWithLifecycle()

    var showGeminiSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        vm.voiceStatusEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasPostNotif by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    var hasNotifListener by remember {
        mutableStateOf(SonicNotificationListenerService.isPermissionGranted(context))
    }
    var isBatteryIgnored by remember {
        mutableStateOf(
            (context.getSystemService(PowerManager::class.java))
                ?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        )
    }

    // Pause Visualizer and 8D UI radar automatically when backgrounded or paused
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    vm.setUiVisible(true)
                    hasMicPermission = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    hasNotifListener = SonicNotificationListenerService.isPermissionGranted(context)
                    isBatteryIgnored = (context.getSystemService(PowerManager::class.java))
                        ?.isIgnoringBatteryOptimizations(context.packageName) ?: true
                }
                Lifecycle.Event.ON_STOP -> vm.setUiVisible(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMicPermission = granted
        vm.setUiVisible(true)
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPostNotif = granted
    }

    val speechIntentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val spoken = matches?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            vm.onVoiceSpeechResult(spoken)
        } else {
            vm.setVoiceListeningState(false, "")
        }
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                vm.setVoiceListeningState(true, "")
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onError(error: Int) {
                vm.setVoiceListeningState(false, "")
            }
            override fun onResults(results: Bundle?) {
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty()
                if (text.isNotBlank()) vm.onVoiceSpeechResult(text)
                else vm.setVoiceListeningState(false, "")
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    vm.setVoiceListeningState(true, partial)
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun launchVoiceToEqInput() {
        if (isVoiceListening) {
            runCatching { speechRecognizer?.stopListening() }
            vm.setVoiceListeningState(false)
            return
        }
        val recogIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in Hindi, Hinglish, or English...")
        }
        if (hasMicPermission && speechRecognizer != null) {
            vm.setVoiceListeningState(true, "")
            runCatching { speechRecognizer.startListening(recogIntent) }.onFailure {
                vm.setVoiceListeningState(false, "")
                runCatching { speechIntentLauncher.launch(recogIntent) }
            }
        } else {
            runCatching { speechIntentLauncher.launch(recogIntent) }.onFailure {
                vm.showPermissionSheet(PermissionRationaleType.RECORD_AUDIO)
            }
        }
    }

    if (!onboardingDone) {
        OnboardingScreen(onFinish = { vm.setOnboardingDone(true) })
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val tabs = remember {
        listOf(
            NavTabItem(RouteEqualizer, R.string.tab_equalizer, Icons.Rounded.GraphicEq, "nav_equalizer"),
            NavTabItem(RouteSoundFx, R.string.tab_sound_fx, Icons.Rounded.Radar, "nav_sound_fx"),
            NavTabItem(RoutePresets, R.string.tab_presets, Icons.Rounded.LibraryMusic, "nav_presets"),
            NavTabItem(RouteAutoSwitch, R.string.tab_auto_switch, Icons.Rounded.AutoAwesomeMotion, "nav_auto_switch"),
            NavTabItem(RouteSettings, R.string.tab_settings, Icons.Rounded.Settings, "nav_settings")
        )
    }

    fun navigateTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = ObsidianBg,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !isFullScreenEq) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        MiniPlayerBar(
                            nowPlaying = nowPlaying,
                            activeSample = activeSample,
                            onPlayPause = vm::toggleMiniPlayerPlayPause,
                            onNext = vm::skipMiniPlayerNext,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                        NavigationBar(
                            containerColor = ObsidianSurface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentDest?.hasRoute(tab.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isFullScreenEq) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = RouteEqualizer
                    ) {
                        composable<RouteEqualizer> {
                            EqualizerScreen(
                                state = effectState,
                                activeAutoEq = activeAutoEq,
                                spectrumBins = spectrumBins,
                                hasMicPermission = hasMicPermission,
                                isFullScreenEq = isFullScreenEq,
                                canUndo = vm.canUndo(),
                                canRedo = vm.canRedo(),
                                onToggleMaster = vm::toggleMasterPower,
                                onSetBypassHold = vm::setBypassHold,
                                onSelectEqMode = vm::setEqMode,
                                onTogglePrecision = vm::togglePrecisionMode,
                                onSetBandGain = vm::setBandGain,
                                onSetPreamp = vm::setPreamp,
                                onUndo = vm::undo,
                                onRedo = vm::redo,
                                onReset = vm::resetEq,
                                onSavePreset = vm::saveCurrentAsPreset,
                                onToggleFullScreen = vm::toggleFullScreenEq,
                                onOpenGeminiSheet = { showGeminiSheet = true },
                                onOpenSettings = { navigateTab(RouteSettings) },
                                onRequestMicPermission = vm::showPermissionSheet,
                                onAddPeqFilter = vm::addParametricFilter,
                                onUpdatePeqFilter = vm::updateParametricFilter,
                                onDeletePeqFilter = vm::deleteParametricFilter,
                                isVoiceListening = isVoiceListening,
                                isVoiceProcessing = isVoiceProcessing,
                                voiceTranscript = voiceTranscript,
                                onVoiceMicClick = { launchVoiceToEqInput() }
                            )
                        }
                        composable<RouteSoundFx> {
                            SoundFxScreen(
                                state = effectState,
                                eightDAngleDeg = eightDAngleDeg,
                                eightDPan = eightDPan,
                                outputDevice = outputDevice,
                                onToggleEightD = vm::toggleEightD,
                                onSetEightDSpeed = vm::setEightDSpeed,
                                onSetEightDDepth = vm::setEightDDepth,
                                onSelectReverb = vm::setReverbPreset,
                                onSetBassBoost = vm::setBassBoost,
                                onSetSubBassPunch = vm::setSubBassPunch,
                                onSetTrebleBoost = vm::setTrebleBoost,
                                onSetVocalClarity = vm::setVocalClarity,
                                onSetVirtualizer = vm::setVirtualizer,
                                onSetLoudness = vm::setLoudnessEnhancer,
                                onSetBalanceLR = vm::setBalanceLR,
                                onSelectCompressorPreset = vm::selectCompressorPreset,
                                onSetCompressor = vm::setCompressor
                            )
                        }
                        composable<RoutePresets> {
                            PresetsScreen(
                                presets = presets,
                                activePresetId = effectState.activePresetId,
                                autoEqProfiles = autoEqProfiles,
                                activeAutoEq = activeAutoEq,
                                activeSample = activeSample,
                                isTonePlaying = isTonePlaying,
                                onApplyPreset = vm::applyPreset,
                                onDeleteCustomPreset = vm::deleteCustomPreset,
                                onSelectAutoEq = vm::selectAutoEqProfile,
                                onImportAutoEqText = vm::importAutoEqText,
                                onOpenGeminiSheet = { showGeminiSheet = true },
                                onExportJson = vm::exportPresetAsJson,
                                onImportJson = vm::importPresetFromJson,
                                generateQr = { vm.generateQrBitmap(it) },
                                onToggleSample = vm::toggleStudioSample,
                                onPlayHearingTone = vm::playHearingTone,
                                onStopHearingTone = vm::stopHearingTone,
                                onSaveHearingCurve = vm::applyHearingCalibrationCurve
                            )
                        }
                        composable<RouteAutoSwitch> {
                            AutoSwitchScreen(
                                rules = autoSwitchRules,
                                presets = presets,
                                sleepTimerRemainingSec = sleepTimerRemainingSec,
                                remindersEnabled = remindersEnabled,
                                reminderIntervalMin = reminderIntervalMin,
                                listeningMinutesToday = listeningMinutesToday,
                                onSaveRules = vm::saveRules,
                                onStartSleepTimer = vm::startSleepTimer,
                                onSaveReminderSettings = vm::saveReminderSettings
                            )
                        }
                        composable<RouteSettings> {
                            SettingsScreen(
                                state = effectState,
                                accentThemeId = accentId,
                                geminiApiKey = geminiApiKey,
                                diagnostics = diagnostics,
                                hasMicPermission = hasMicPermission,
                                hasNotificationListener = hasNotifListener,
                                hasPostNotifications = hasPostNotif,
                                isBatteryOptimizedIgnored = isBatteryIgnored,
                                onSelectAccentTheme = vm::setAccentTheme,
                                onSetConnectionMode = vm::setConnectionMode,
                                onSetSilentKeepAlive = vm::setSilentKeepAlive,
                                onSaveGeminiApiKey = vm::saveGeminiApiKey,
                                onRequestPermissionSheet = vm::showPermissionSheet,
                                onReattachEngine = vm::reattachDspEngine,
                                onReplayOnboarding = { vm.setOnboardingDone(false) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGeminiSheet) {
        GeminiSoundWordsSheet(
            apiKey = geminiApiKey,
            geminiState = geminiState,
            onGenerate = vm::generateSoundWithWords,
            onTogglePreview = vm::toggleGeminiPreview,
            onApplySave = vm::applyAndSaveGeminiPreset,
            onDiscard = vm::discardGeminiPreset,
            onDismiss = {
                vm.resetGeminiState()
                showGeminiSheet = false
            }
        )
    }

    activePermissionSheet?.let { permType ->
        PermissionExplanationSheet(
            type = permType,
            onGrant = {
                when (permType) {
                    PermissionRationaleType.RECORD_AUDIO ->
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    PermissionRationaleType.POST_NOTIFICATIONS ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    PermissionRationaleType.NOTIFICATION_LISTENER -> {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    }
                    PermissionRationaleType.BATTERY_OPTIMIZATION -> {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                            )
                        }
                    }
                }
            },
            onDismiss = { vm.showPermissionSheet(null) }
        )
    }

    if (earRestAlertVisible) {
        AlertDialog(
            onDismissRequest = vm::dismissEarRestAlert,
            title = { Text("Ear Wellness Reminder") },
            text = {
                Text("You've been listening continuously for $reminderIntervalMin minutes. Give your ears a quick 5-minute break to protect your hearing.")
            },
            confirmButton = {
                Button(onClick = vm::dismissEarRestAlert) { Text("Got It") }
            }
        )
    }
}
