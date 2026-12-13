package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AegisAiRepository
import com.example.data.AegisCopy
import com.example.data.AegisLocalRepository
import com.example.data.AegisPreferences
import com.example.data.BuiltinProtocols
import com.example.data.local.AegisDatabase
import com.example.firebase.configureAppCheck
import com.example.model.AegisLanguage
import com.example.model.AegisTab
import com.example.model.DataUiState
import com.example.model.MemoryItem
import com.example.model.MissionItem
import com.example.model.NoteItem
import com.example.model.ProtocolItem
import com.example.system.DeviceActionExecutor
import com.example.system.DeviceTelemetryMonitor
import com.example.system.FlashlightController
import com.example.system.VoiceController
import com.example.system.WeatherRepository
import com.example.ui.AegisViewModel
import com.example.ui.MemoryEditorDialog
import com.example.ui.MissionEditorDialog
import com.example.ui.NoteEditorDialog
import com.example.ui.ProtocolEditorDialog
import com.example.ui.ThreadsBottomSheet
import com.example.ui.VisionSourceSheet
import com.example.ui.components.aegisAtmosphere
import com.example.ui.screens.CoreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PhoneControlScreen
import com.example.ui.screens.ProtocolsScreen
import com.example.ui.screens.SystemScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.VisionScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.AegisAiTheme
import com.example.ui.theme.AegisTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Initialize Firebase App Check with launch intent BEFORE Compose UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            AegisAiTheme {
                AriaAppShell()
            }
        }
    }
}

@Composable
private fun AriaAppShell() {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val vm: AegisViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dao = AegisDatabase.getInstance(app).dao()
                AegisViewModel(
                    appContext = app.applicationContext,
                    localRepo = AegisLocalRepository(dao),
                    aiRepo = AegisAiRepository(),
                    preferences = AegisPreferences(app),
                    telemetryMonitor = DeviceTelemetryMonitor(app),
                    voiceController = VoiceController(app),
                    weatherRepository = WeatherRepository(app),
                    flashlightController = FlashlightController(app),
                )
            }
        },
    )

    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AegisLanguage.BN
    val profile by vm.userProfile.collectAsStateWithLifecycle()
    val localPrefs by vm.localPrefs.collectAsStateWithLifecycle()
    val telemetry by vm.telemetry.collectAsStateWithLifecycle()
    val orbState by vm.orbState.collectAsStateWithLifecycle()
    val voiceAmplitude by vm.voiceAmplitude.collectAsStateWithLifecycle()
    val partialTranscript by vm.partialTranscript.collectAsStateWithLifecycle()
    val lastUserTranscript by vm.lastUserTranscript.collectAsStateWithLifecycle()
    val lastAssistantReply by vm.lastAssistantReply.collectAsStateWithLifecycle()
    val voiceServiceMode by vm.voiceServiceMode.collectAsStateWithLifecycle()
    val isSynthesizingVoice by vm.isSynthesizingVoice.collectAsStateWithLifecycle()
    val isSpeaking by vm.isSpeaking.collectAsStateWithLifecycle()
    val speakingMessageId by vm.speakingMessageId.collectAsStateWithLifecycle()
    val isThinking by vm.isThinking.collectAsStateWithLifecycle()
    val streamingText by vm.streamingText.collectAsStateWithLifecycle()
    val aiError by vm.aiError.collectAsStateWithLifecycle()
    val isExtractingIntel by vm.isExtractingIntel.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()
    val activeThreadId by vm.activeThreadId.collectAsStateWithLifecycle()
    val threadSearchQuery by vm.threadSearchQuery.collectAsStateWithLifecycle()
    val filteredThreads by vm.filteredThreads.collectAsStateWithLifecycle()
    val threadsState by vm.threadsState.collectAsStateWithLifecycle()
    val messagesState by vm.messagesState.collectAsStateWithLifecycle()
    val memoriesState by vm.memoriesState.collectAsStateWithLifecycle()
    val missionsState by vm.missionsState.collectAsStateWithLifecycle()
    val notesState by vm.notesState.collectAsStateWithLifecycle()
    val protocolsState by vm.protocolsState.collectAsStateWithLifecycle()
    val executedDirectiveKeys by vm.executedDirectiveKeys.collectAsStateWithLifecycle()
    val composerText by vm.composerText.collectAsStateWithLifecycle()
    val pendingAttachment by vm.pendingAttachment.collectAsStateWithLifecycle()
    val weatherState by vm.weatherState.collectAsStateWithLifecycle()
    val isTorchOn by vm.isTorchOn.collectAsStateWithLifecycle()
    val installedApps by vm.installedApps.collectAsStateWithLifecycle()
    val loadingApps by vm.loadingApps.collectAsStateWithLifecycle()
    val favoriteApps by vm.favoriteApps.collectAsStateWithLifecycle()
    val visionBitmap by vm.visionBitmap.collectAsStateWithLifecycle()
    val visionMode by vm.visionMode.collectAsStateWithLifecycle()
    val visionResultState by vm.visionResultState.collectAsStateWithLifecycle()
    val imageGenState by vm.imageGenState.collectAsStateWithLifecycle()
    val toolTextState by vm.toolTextState.collectAsStateWithLifecycle()

    var showThreadsSheet by remember { mutableStateOf(false) }
    var showVisionSheet by remember { mutableStateOf(false) }
    var editingMission by remember { mutableStateOf<MissionItem?>(null) }
    var showMissionDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryItem?>(null) }
    var showMemoryDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingProtocol by remember { mutableStateOf<ProtocolItem?>(null) }
    var showProtocolDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var galleryTargetVisionScreen by remember { mutableStateOf(false) }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.dismissStatusBanner()
        }
    }

    // Single-turn microphone permission
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            vm.toggleVoiceListening()
        } else {
            vm.notifyMessage(
                AegisCopy.t(
                    language,
                    "ভয়েস কমান্ডের জন্য মাইক্রোফোন অনুমতি প্রয়োজন।",
                    "Microphone permission is required for voice commands.",
                ),
            )
        }
    }

    val triggerVoice = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.toggleVoiceListening()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Continuous foreground voice service permissions (RECORD_AUDIO + optional API 33+ POST_NOTIFICATIONS)
    val continuousVoicePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val micOk = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micOk) {
            vm.startContinuousListening()
        } else {
            vm.notifyMessage(
                AegisCopy.t(
                    language,
                    "ধারাবাহিক ভয়েস লিসেনিংয়ের জন্য মাইক্রোফোন অনুমতি প্রয়োজন।",
                    "Microphone permission is required for continuous listening.",
                ),
            )
        }
    }

    val triggerContinuousVoice = {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isEmpty()) {
            vm.startContinuousListening()
        } else {
            continuousVoicePermissionsLauncher.launch(needed.toTypedArray())
        }
    }

    // Coarse location permission for live Open-Meteo weather
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            vm.refreshWeather()
        } else {
            vm.notifyMessage(
                AegisCopy.t(
                    language,
                    "আবহাওয়া দেখাতে লোকেশন অনুমতি প্রয়োজন।",
                    "Coarse location permission is required for weather.",
                ),
            )
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            if (galleryTargetVisionScreen) {
                vm.setVisionBitmapFromUri(context, uri)
            } else {
                vm.attachImageFromUri(
                    context = context,
                    uri = uri,
                    label = AegisCopy.t(language, "গ্যালারি ছবি", "Gallery frame"),
                )
            }
        }
    }

    // SAF zero-permission document picker (PDF, TXT, CSV, JSON, Markdown)
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            vm.attachDocumentFromUri(context, uri, navigateToChat = true)
        }
    }

    val launchDocumentPicker = {
        documentPickerLauncher.launch(
            arrayOf(
                "application/pdf",
                "text/plain",
                "text/markdown",
                "text/csv",
                "text/comma-separated-values",
                "application/json",
                "text/*",
            ),
        )
    }

    // Camera capture backed by app cache FileProvider (for chat composer attachment)
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            vm.attachImageFromUri(
                context = context,
                uri = uri,
                label = AegisCopy.t(language, "ক্যামেরা স্ক্যান", "Camera capture"),
            )
        }
    }

    val launchCameraCapture = {
        val uri = createTempCaptureUri(context)
        if (uri != null) {
            pendingCameraUri = uri
            cameraCaptureLauncher.launch(uri)
        } else {
            vm.notifyMessage(
                AegisCopy.t(language, "ক্যামেরা ফাইল তৈরি করা যায়নি।", "Could not prepare camera capture file."),
            )
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            vm.notifyMessage(
                AegisCopy.t(language, "ক্যামেরা স্ক্যানের জন্য অনুমতি প্রয়োজন।", "Camera permission is required for live capture."),
            )
        }
    }

    val triggerCamera = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val navItems = remember {
        listOf(
            NavSpec(AegisTab.HOME, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            NavSpec(AegisTab.CORE, Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat, "nav_core"),
            NavSpec(AegisTab.VISION, Icons.Filled.CameraAlt, Icons.Outlined.CameraAlt, "nav_vision"),
            NavSpec(AegisTab.TOOLS, Icons.Filled.Apps, Icons.Outlined.Apps, "nav_tools"),
            NavSpec(AegisTab.MISSIONS, Icons.Filled.FolderSpecial, Icons.Outlined.FolderSpecial, "nav_vault"),
        )
    }

    val allThreads = (threadsState as? DataUiState.Success)?.data.orEmpty()
    val allMemories = (memoriesState as? DataUiState.Success)?.data.orEmpty()
    val allMissions = (missionsState as? DataUiState.Success)?.data.orEmpty()
    val allNotes = (notesState as? DataUiState.Success)?.data.orEmpty()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .aegisAtmosphere(),
    ) {
        val useRail = maxWidth >= 720.dp

        val screenBody: @Composable (Modifier) -> Unit = { contentModifier ->
            Box(
                modifier = contentModifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                when (selectedTab) {
                    AegisTab.HOME -> HomeScreen(
                        callSign = profile.callSign,
                        language = language,
                        orbState = orbState,
                        amplitude = voiceAmplitude,
                        voiceServiceMode = voiceServiceMode,
                        wakeWordEnabled = localPrefs.wakeWordEnabled,
                        telemetry = telemetry,
                        weatherState = weatherState,
                        isTorchOn = isTorchOn,
                        hasFlash = vm.hasFlash,
                        favoriteApps = favoriteApps,
                        memoryCount = allMemories.size,
                        pendingMissionCount = allMissions.count { !it.completed },
                        noteCount = allNotes.size,
                        onOrbTap = triggerVoice,
                        onNavigate = { vm.selectTab(it) },
                        onToggleFlashlight = { vm.toggleFlashlight() },
                        onPickDocument = launchDocumentPicker,
                        onRequestWeatherPermission = {
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        },
                        onRefreshWeather = { vm.refreshWeather() },
                        onLaunchApp = { vm.launchInstalledApp(it) },
                        onNewNote = {
                            editingNote = null
                            showNoteDialog = true
                        },
                    )
                    AegisTab.CORE -> CoreScreen(
                        language = language,
                        callSign = profile.callSign,
                        telemetry = telemetry,
                        orbState = orbState,
                        voiceAmplitude = voiceAmplitude,
                        partialTranscript = partialTranscript,
                        voiceAutoSpeak = localPrefs.voiceAutoSpeak,
                        speakingMessageId = speakingMessageId,
                        isSpeaking = isSpeaking || isSynthesizingVoice,
                        isThinking = isThinking,
                        streamingText = streamingText,
                        aiError = aiError,
                        isExtractingIntel = isExtractingIntel,
                        messagesState = messagesState,
                        executedDirectiveKeys = executedDirectiveKeys,
                        composerText = composerText,
                        pendingAttachment = pendingAttachment,
                        onOpenThreads = { showThreadsSheet = true },
                        onNewThread = { vm.startNewThread() },
                        onToggleVoiceAutoSpeak = { vm.toggleVoiceAutoSpeak() },
                        onExtractIntel = { vm.extractAndSyncIntel() },
                        onComposerChange = { vm.updateComposerText(it) },
                        onOpenVisionPicker = { showVisionSheet = true },
                        onClearAttachment = { vm.clearPendingAttachment() },
                        onMicClick = triggerVoice,
                        onSendClick = { vm.sendMessage() },
                        onQuickPrompt = { vm.sendMessage(it) },
                        onStopGeneration = { vm.stopGeneration() },
                        onRetryError = { vm.retryLastMessage() },
                        onDismissError = { vm.dismissAiError() },
                        onSpeakMessage = { vm.toggleSpeakMessage(it) },
                        onExecuteDirective = { vm.executeMessageDirective(context, it) },
                        onCopiedFeedback = {
                            vm.notifyMessage(AegisCopy.t(language, "ক্লিপবোর্ডে কপি হয়েছে।", "Copied to clipboard."))
                        },
                    )
                    AegisTab.VISION -> VisionScreen(
                        language = language,
                        capturedBitmap = visionBitmap,
                        selectedMode = visionMode,
                        resultState = visionResultState,
                        onBack = { vm.selectTab(AegisTab.HOME) },
                        onSelectMode = { vm.setVisionMode(it) },
                        onSetCapturedBitmap = { vm.setVisionBitmap(it) },
                        onPickGalleryImage = {
                            galleryTargetVisionScreen = true
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onAnalyze = { bmp, prompt -> vm.analyzeVisionBitmap(bmp, prompt) },
                        onSpeakResult = { vm.speakPlainText(it) },
                        onContinueInChat = { bmp, prompt, reply -> vm.continueVisionInChat(bmp, prompt, reply) },
                        onNotify = { vm.notifyMessage(it) },
                    )
                    AegisTab.TOOLS -> ToolsScreen(
                        language = language,
                        imageGenState = imageGenState,
                        toolTextState = toolTextState,
                        onBack = { vm.selectTab(AegisTab.HOME) },
                        onNavigate = { vm.selectTab(it) },
                        onPickDocument = launchDocumentPicker,
                        onNewNote = {
                            editingNote = null
                            showNoteDialog = true
                        },
                        onOpenCalculator = { vm.notifyMessage(DeviceActionExecutor.openCalculator(context, isBn)) },
                        onOpenMaps = { vm.notifyMessage(DeviceActionExecutor.openMaps(context, "", isBn)) },
                        onWebSearch = { q -> vm.notifyMessage(DeviceActionExecutor.launchWebSearch(context, q, isBn)) },
                        onRefreshWeatherAndHome = {
                            vm.refreshWeather()
                            vm.selectTab(AegisTab.HOME)
                        },
                        onGenerateImage = { prompt, aspect -> vm.generateImage(prompt, aspect) },
                        onResetImageGen = { vm.resetImageGen() },
                        onShareBitmap = { vm.shareBitmap(it) },
                        onRunTranslate = { text, target -> vm.runTranslate(text, target) },
                        onRunSummarize = { text -> vm.runSummarize(text) },
                        onResetToolText = { vm.resetToolText() },
                        onNotify = { vm.notifyMessage(it) },
                    )
                    AegisTab.MISSIONS -> VaultScreen(
                        language = language,
                        missionsState = missionsState,
                        memoriesState = memoriesState,
                        notesState = notesState,
                        onBack = { vm.selectTab(AegisTab.HOME) },
                        onAddMission = {
                            editingMission = null
                            showMissionDialog = true
                        },
                        onEditMission = {
                            editingMission = it
                            showMissionDialog = true
                        },
                        onToggleMission = { vm.toggleMissionComplete(it) },
                        onDeleteMission = { vm.deleteMission(it) },
                        onAddMemory = {
                            editingMemory = null
                            showMemoryDialog = true
                        },
                        onEditMemory = {
                            editingMemory = it
                            showMemoryDialog = true
                        },
                        onToggleMemoryPin = { vm.toggleMemoryPin(it) },
                        onDeleteMemory = { vm.deleteMemory(it) },
                        onAddNote = {
                            editingNote = null
                            showNoteDialog = true
                        },
                        onEditNote = {
                            editingNote = it
                            showNoteDialog = true
                        },
                        onToggleNotePin = { vm.toggleNotePin(it) },
                        onDeleteNote = { vm.deleteNote(it) },
                    )
                    AegisTab.VOICE -> VoiceAssistantScreen(
                        language = language,
                        orbState = orbState,
                        amplitude = voiceAmplitude,
                        serviceMode = voiceServiceMode,
                        wakeWordEnabled = localPrefs.wakeWordEnabled,
                        isSpeaking = isSpeaking,
                        isSynthesizing = isSynthesizingVoice,
                        partialTranscript = partialTranscript,
                        lastUserTranscript = lastUserTranscript,
                        lastAssistantReply = lastAssistantReply,
                        voiceProfile = localPrefs.voiceProfile,
                        voiceEmotion = localPrefs.voiceEmotion,
                        onBack = { vm.selectTab(AegisTab.HOME) },
                        onStartContinuous = triggerContinuousVoice,
                        onPauseContinuous = { vm.pauseContinuousListening() },
                        onResumeContinuous = { vm.resumeContinuousListening() },
                        onStopContinuous = { vm.stopContinuousListening() },
                        onInterruptAndListen = { vm.interruptAndListen() },
                        onSingleTapOrb = triggerVoice,
                        onToggleWakeWord = { vm.setWakeWordEnabled(it) },
                        onOpenVoiceStudio = { vm.selectTab(AegisTab.SYSTEM) },
                    )
                    AegisTab.PHONE_CONTROL -> PhoneControlScreen(
                        language = language,
                        telemetry = telemetry,
                        isTorchOn = isTorchOn,
                        hasFlash = vm.hasFlash,
                        installedApps = installedApps,
                        loadingApps = loadingApps,
                        favoritePackages = localPrefs.favoriteApps,
                        onLoadApps = { vm.loadInstalledApps() },
                        onBack = { vm.selectTab(AegisTab.HOME) },
                        onToggleFlashlight = { vm.toggleFlashlight() },
                        onOpenWifi = { vm.notifyMessage(DeviceActionExecutor.openWifiSettings(context, isBn)) },
                        onOpenBluetooth = { vm.notifyMessage(DeviceActionExecutor.openBluetoothSettings(context, isBn)) },
                        onOpenSettings = { vm.notifyMessage(DeviceActionExecutor.openSettings(context, "", isBn)) },
                        onOpenNotificationAccess = { vm.notifyMessage(DeviceActionExecutor.openNotificationAccessSettings(context, isBn)) },
                        onOpenAppPermissions = { vm.notifyMessage(DeviceActionExecutor.openAppSettings(context, isBn)) },
                        onOpenCalculator = { vm.notifyMessage(DeviceActionExecutor.openCalculator(context, isBn)) },
                        onOpenMaps = { vm.notifyMessage(DeviceActionExecutor.openMaps(context, "", isBn)) },
                        onOpenBrowser = { vm.notifyMessage(DeviceActionExecutor.openBrowser(context, "", isBn)) },
                        onOpenCamera = { vm.notifyMessage(DeviceActionExecutor.openCameraApp(context, isBn)) },
                        onOpenAlarm = { vm.notifyMessage(DeviceActionExecutor.launchAlarm(context, "Aria AI", "", isBn)) },
                        onPickFile = launchDocumentPicker,
                        onShareDeviceSummary = { vm.shareDeviceSummary() },
                        onLaunchApp = { vm.launchInstalledApp(it) },
                        onToggleFavoriteApp = { vm.toggleFavoriteApp(it) },
                    )
                    AegisTab.PROTOCOLS -> ProtocolsScreen(
                        language = language,
                        customProtocolsState = protocolsState,
                        onBack = { vm.selectTab(AegisTab.HOME) },
                        onRunPrompt = { vm.launchProtocol(it) },
                        onCreateProtocol = {
                            editingProtocol = null
                            showProtocolDialog = true
                        },
                        onEditProtocol = {
                            editingProtocol = it
                            showProtocolDialog = true
                        },
                        onDeleteProtocol = { vm.deleteProtocol(it) },
                    )
                    AegisTab.SYSTEM -> SystemScreen(
                        language = language,
                        profile = profile,
                        voiceProfile = localPrefs.voiceProfile,
                        voiceEmotion = localPrefs.voiceEmotion,
                        speechRate = localPrefs.speechRate,
                        voiceAutoSpeak = localPrefs.voiceAutoSpeak,
                        isSynthesizingVoice = isSynthesizingVoice && speakingMessageId == "voice_test",
                        isTestingVoice = isSpeaking && speakingMessageId == "voice_test",
                        telemetry = telemetry,
                        diagnostics = vm.diagnostics,
                        threadCount = allThreads.size,
                        memoryCount = allMemories.size,
                        missionCount = allMissions.size,
                        noteCount = allNotes.size,
                        onBack = { vm.selectTab(AegisTab.HOME) },
                        onRunDiagnostic = {
                            val diag = BuiltinProtocols.all.first { it.id == "diagnostic" }
                            vm.launchProtocol(AegisCopy.t(language, diag.promptBn, diag.promptEn))
                        },
                        onSaveCallSign = { vm.updateSettings(callSign = it, showToast = true) },
                        onSelectLanguage = { vm.updateSettings(newLanguage = it) },
                        onSelectTone = { vm.updateSettings(tone = it) },
                        onSelectReasoning = { vm.updateSettings(reasoningMode = it) },
                        onSelectVoiceProfile = { vm.updateSettings(voiceProfile = it) },
                        onSelectVoiceEmotion = { vm.updateSettings(voiceEmotion = it) },
                        onToggleVoiceAutoSpeak = { vm.updateSettings(voiceEnabled = it) },
                        onSpeechRateChange = { vm.updateSpeechRate(it) },
                        onTestVoice = { vm.testVoicePlayback() },
                    )
                }
            }
        }

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = AegisTheme.extended.deepHull,
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    navItems.forEach { item ->
                        val selected = selectedTab == item.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { vm.selectTab(item.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.activeIcon else item.idleIcon,
                                    contentDescription = AegisCopy.tabLabel(language, item.tab.name),
                                )
                            },
                            label = {
                                Text(
                                    text = AegisCopy.tabLabel(language, item.tab.name),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.testTag(item.tag),
                        )
                    }
                }
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    contentWindowInsets = WindowInsets.statusBars,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                ) { innerPadding ->
                    screenBody(
                        Modifier
                            .padding(innerPadding)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .imePadding(),
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets.statusBars,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(
                        containerColor = AegisTheme.extended.deepHull.copy(alpha = 0.96f),
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        navItems.forEach { item ->
                            val selected = selectedTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.activeIcon else item.idleIcon,
                                        contentDescription = AegisCopy.tabLabel(language, item.tab.name),
                                    )
                                },
                                label = {
                                    Text(
                                        text = AegisCopy.tabLabel(language, item.tab.name),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(item.tag),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                screenBody(
                    Modifier
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding(),
                )
            }
        }
    }

    if (showThreadsSheet) {
        ThreadsBottomSheet(
            language = language,
            threads = filteredThreads,
            searchQuery = threadSearchQuery,
            activeThreadId = activeThreadId,
            onSearchQueryChange = { vm.updateThreadSearchQuery(it) },
            onDismiss = {
                vm.updateThreadSearchQuery("")
                showThreadsSheet = false
            },
            onNewThread = { vm.startNewThread() },
            onSelectThread = { vm.selectThread(it) },
            onTogglePin = { vm.toggleThreadPin(it) },
            onDeleteThread = { vm.deleteThread(it) },
        )
    }

    if (showVisionSheet) {
        VisionSourceSheet(
            language = language,
            onDismiss = { showVisionSheet = false },
            onPickGallery = {
                galleryTargetVisionScreen = false
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onCaptureCamera = triggerCamera,
            onPickDocument = launchDocumentPicker,
        )
    }

    if (showMissionDialog) {
        MissionEditorDialog(
            language = language,
            existing = editingMission,
            onDismiss = { showMissionDialog = false },
            onSave = { title, notes, priority, dueLabel ->
                vm.saveMission(
                    existingId = editingMission?.id,
                    title = title,
                    notes = notes,
                    priority = priority,
                    dueLabel = dueLabel,
                    completed = editingMission?.completed ?: false,
                )
                showMissionDialog = false
            },
        )
    }

    if (showMemoryDialog) {
        MemoryEditorDialog(
            language = language,
            existing = editingMemory,
            onDismiss = { showMemoryDialog = false },
            onSave = { title, content, category, pinned ->
                vm.saveMemory(
                    existingId = editingMemory?.id,
                    title = title,
                    content = content,
                    category = category,
                    pinned = pinned,
                )
                showMemoryDialog = false
            },
        )
    }

    if (showNoteDialog) {
        NoteEditorDialog(
            language = language,
            existing = editingNote,
            onDismiss = { showNoteDialog = false },
            onSave = { title, body, pinned ->
                vm.saveNote(
                    existingId = editingNote?.id,
                    title = title,
                    body = body,
                    pinned = pinned,
                )
                showNoteDialog = false
            },
        )
    }

    if (showProtocolDialog) {
        ProtocolEditorDialog(
            language = language,
            existing = editingProtocol,
            onDismiss = { showProtocolDialog = false },
            onSave = { codeName, title, prompt, iconKey ->
                vm.saveProtocol(
                    existingId = editingProtocol?.id,
                    codeName = codeName,
                    title = title,
                    promptTemplate = prompt,
                    iconKey = iconKey,
                )
                showProtocolDialog = false
            },
        )
    }
}

private data class NavSpec(
    val tab: AegisTab,
    val activeIcon: ImageVector,
    val idleIcon: ImageVector,
    val tag: String,
)

private fun createTempCaptureUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, "vision_captures").apply { mkdirs() }
    val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()
