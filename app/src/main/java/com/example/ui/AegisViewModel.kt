package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.ActionDirectiveParser
import com.example.data.AegisAiRepository
import com.example.data.AegisCopy
import com.example.data.AegisLocalRepository
import com.example.data.AegisPreferences
import com.example.data.LocalPrefsSnapshot
import com.example.data.local.ARIA_DB_VERSION
import com.example.model.AegisLanguage
import com.example.model.AegisTab
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.CoreOrbState
import com.example.model.DataUiState
import com.example.model.DeviceTelemetry
import com.example.model.FirebaseDiagnostics
import com.example.model.ImageAspectOption
import com.example.model.ImageGenUiState
import com.example.model.InstalledAppInfo
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.MissionItem
import com.example.model.MissionPriority
import com.example.model.NoteItem
import com.example.model.ParsedActionDirective
import com.example.model.PendingAttachment
import com.example.model.PersonaTone
import com.example.model.ProtocolIconKey
import com.example.model.ProtocolItem
import com.example.model.ReasoningMode
import com.example.model.SynthesizedSpeech
import com.example.model.TacticalActionType
import com.example.model.ToolResultUiState
import com.example.model.UserProfile
import com.example.model.VisionMode
import com.example.model.VoiceEmotion
import com.example.model.VoiceProfile
import com.example.model.VoiceServiceMode
import com.example.model.WeatherUiState
import com.example.system.AriaVoiceForegroundService
import com.example.system.DeviceActionExecutor
import com.example.system.DeviceTelemetryMonitor
import com.example.system.FlashlightController
import com.example.system.InstalledAppsProvider
import com.example.system.VoiceController
import com.example.system.WeatherRepository
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale

private const val TAG = "AriaViewModel"
private const val STREAM_STOP_TIMEOUT_MS = 5_000L
private const val MAX_INLINE_DOC_BYTES = 18 * 1024 * 1024 // 18 MB inline guard
private const val MAX_TEXT_DOC_CHARS = 40_000

@OptIn(ExperimentalCoroutinesApi::class)
class AegisViewModel(
    private val appContext: Context,
    private val localRepo: AegisLocalRepository,
    private val aiRepo: AegisAiRepository,
    private val preferences: AegisPreferences,
    telemetryMonitor: DeviceTelemetryMonitor,
    private val voiceController: VoiceController,
    private val weatherRepository: WeatherRepository,
    private val flashlightController: FlashlightController,
) : ViewModel() {

    private var activeGenerationJob: Job? = null
    private var activeSpeechJob: Job? = null
    private var activeVisionJob: Job? = null
    private var activeToolJob: Job? = null
    private var activeImageGenJob: Job? = null
    private var continuousRearmJob: Job? = null

    private var lastFailedPrompt: String? = null
    private var lastFailedAttachment: PendingAttachment? = null
    private val speechCache = object : LinkedHashMap<String, SynthesizedSpeech>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SynthesizedSpeech>?): Boolean =
            size > 8
    }

    private val _selectedTab = MutableStateFlow(AegisTab.HOME)
    val selectedTab: StateFlow<AegisTab> = _selectedTab.asStateFlow()

    private val _activeThreadId = MutableStateFlow<String?>(null)
    val activeThreadId: StateFlow<String?> = _activeThreadId.asStateFlow()

    private val _threadSearchQuery = MutableStateFlow("")
    val threadSearchQuery: StateFlow<String> = _threadSearchQuery.asStateFlow()

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
    val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isExtractingIntel = MutableStateFlow(false)
    val isExtractingIntel: StateFlow<Boolean> = _isExtractingIntel.asStateFlow()

    private val _liveDirectives = MutableStateFlow<Map<String, ParsedActionDirective>>(emptyMap())
    val liveDirectives: StateFlow<Map<String, ParsedActionDirective>> = _liveDirectives.asStateFlow()

    private val _executedDirectiveKeys = MutableStateFlow<Set<String>>(emptySet())
    val executedDirectiveKeys: StateFlow<Set<String>> = _executedDirectiveKeys.asStateFlow()

    private val _lastUserTranscript = MutableStateFlow("")
    val lastUserTranscript: StateFlow<String> = _lastUserTranscript.asStateFlow()

    private val _lastAssistantReply = MutableStateFlow("")
    val lastAssistantReply: StateFlow<String> = _lastAssistantReply.asStateFlow()

    // Weather
    private val _weatherState = MutableStateFlow<WeatherUiState>(
        if (weatherRepository.hasLocationPermission()) WeatherUiState.Loading else WeatherUiState.PermissionRequired,
    )
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    // Installed apps & torch
    val isTorchOn: StateFlow<Boolean> = flashlightController.isTorchOn
    val hasFlash: Boolean = flashlightController.hasFlash

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _loadingApps = MutableStateFlow(false)
    val loadingApps: StateFlow<Boolean> = _loadingApps.asStateFlow()

    // Camera Vision module
    private val _visionBitmap = MutableStateFlow<Bitmap?>(null)
    val visionBitmap: StateFlow<Bitmap?> = _visionBitmap.asStateFlow()

    private val _visionMode = MutableStateFlow(VisionMode.DESCRIBE)
    val visionMode: StateFlow<VisionMode> = _visionMode.asStateFlow()

    private val _visionResultState = MutableStateFlow<ToolResultUiState>(ToolResultUiState.Idle)
    val visionResultState: StateFlow<ToolResultUiState> = _visionResultState.asStateFlow()

    // AI Tools module
    private val _imageGenState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val imageGenState: StateFlow<ImageGenUiState> = _imageGenState.asStateFlow()

    private val _toolTextState = MutableStateFlow<ToolResultUiState>(ToolResultUiState.Idle)
    val toolTextState: StateFlow<ToolResultUiState> = _toolTextState.asStateFlow()

    // Live Voice state
    val isListening: StateFlow<Boolean> = voiceController.listening
    val isSynthesizingVoice: StateFlow<Boolean> = voiceController.synthesizing
    val isSpeaking: StateFlow<Boolean> = voiceController.speaking
    val speakingMessageId: StateFlow<String?> = voiceController.speakingMessageId
    val voiceAmplitude: StateFlow<Float> = voiceController.amplitude
    val partialTranscript: StateFlow<String> = voiceController.partialTranscript
    val voiceServiceMode: StateFlow<VoiceServiceMode> = AriaVoiceForegroundService.mode

    val localPrefs: StateFlow<LocalPrefsSnapshot> = preferences.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), LocalPrefsSnapshot())

    val favoriteApps: StateFlow<List<InstalledAppInfo>> = combine(_installedApps, localPrefs) { apps, prefs ->
        val pinned = prefs.favoriteApps
        apps.filter { it.packageName in pinned }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), emptyList())

    val telemetry: StateFlow<DeviceTelemetry> = telemetryMonitor.observeTelemetry()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS),
            telemetryMonitor.readSnapshot(),
        )

    val userProfile: StateFlow<UserProfile> = localPrefs
        .map { prefs ->
            UserProfile(
                callSign = prefs.callSign,
                preferredLanguage = prefs.language.code,
                personaTone = prefs.personaTone.wire,
                reasoningMode = prefs.reasoningMode.wire,
                voiceEnabled = prefs.voiceAutoSpeak,
                voiceProfile = prefs.voiceProfile.apiName,
                voiceEmotion = prefs.voiceEmotion.wire,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), UserProfile())

    val language: StateFlow<AegisLanguage> = localPrefs
        .map { it.language }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), AegisLanguage.BN)

    val threadsState: StateFlow<DataUiState<List<ChatThread>>> = localRepo.observeThreads()
        .map<List<ChatThread>, DataUiState<List<ChatThread>>> { DataUiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(DataUiState.Error(error.localizedMessage ?: "Failed to load threads."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), DataUiState.Loading)

    val filteredThreads: StateFlow<List<ChatThread>> = combine(threadsState, _threadSearchQuery) { state, q ->
        state to q.trim()
    }.flatMapLatest { (state, trimmed) ->
        if (trimmed.isEmpty()) {
            flowOf((state as? DataUiState.Success)?.data.orEmpty())
        } else {
            flow {
                delay(180L)
                val res = localRepo.searchThreads(trimmed)
                emit(res.getOrDefault(emptyList()))
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), emptyList())

    val messagesState: StateFlow<DataUiState<List<ChatMessage>>> = _activeThreadId
        .flatMapLatest { threadId ->
            if (threadId.isNullOrBlank()) {
                flowOf<DataUiState<List<ChatMessage>>>(DataUiState.Success(emptyList()))
            } else {
                localRepo.observeMessages(threadId)
                    .map<List<ChatMessage>, DataUiState<List<ChatMessage>>> { DataUiState.Success(it) }
                    .catch { error ->
                        if (error is CancellationException) throw error
                        emit(DataUiState.Error(error.localizedMessage ?: "Failed to load messages."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), DataUiState.Success(emptyList()))

    val memoriesState: StateFlow<DataUiState<List<MemoryItem>>> = localRepo.observeMemories()
        .map<List<MemoryItem>, DataUiState<List<MemoryItem>>> { DataUiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(DataUiState.Error(error.localizedMessage ?: "Failed to load memory vault."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), DataUiState.Loading)

    val missionsState: StateFlow<DataUiState<List<MissionItem>>> = localRepo.observeMissions()
        .map<List<MissionItem>, DataUiState<List<MissionItem>>> { DataUiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(DataUiState.Error(error.localizedMessage ?: "Failed to load tasks."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), DataUiState.Loading)

    val notesState: StateFlow<DataUiState<List<NoteItem>>> = localRepo.observeNotes()
        .map<List<NoteItem>, DataUiState<List<NoteItem>>> { DataUiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(DataUiState.Error(error.localizedMessage ?: "Failed to load notes."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), DataUiState.Loading)

    val protocolsState: StateFlow<DataUiState<List<ProtocolItem>>> = localRepo.observeProtocols()
        .map<List<ProtocolItem>, DataUiState<List<ProtocolItem>>> { DataUiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(DataUiState.Error(error.localizedMessage ?: "Failed to load custom protocols."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), DataUiState.Loading)

    val orbState: StateFlow<CoreOrbState> = combine(
        combine(isListening, _isThinking, isSynthesizingVoice) { l, t, synth -> Triple(l, t, synth) },
        combine(_streamingText, isSpeaking, _aiError) { st, sp, err -> Triple(st, sp, err) },
    ) { (listening, thinking, synth), (streaming, speaking, error) ->
        when {
            listening -> CoreOrbState.LISTENING
            streaming.isNotEmpty() -> CoreOrbState.STREAMING
            speaking -> CoreOrbState.SPEAKING
            thinking || synth -> CoreOrbState.THINKING
            !error.isNullOrBlank() -> CoreOrbState.ERROR
            else -> CoreOrbState.IDLE
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STREAM_STOP_TIMEOUT_MS), CoreOrbState.IDLE)

    val diagnostics: FirebaseDiagnostics by lazy { readFirebaseDiagnostics(appContext) }

    init {
        if (weatherRepository.hasLocationPermission()) {
            refreshWeather()
        }
        loadInstalledApps()

        // Drive continuous hands-free SpeechRecognizer safely whenever the foreground service is LISTENING.
        viewModelScope.launch {
            voiceServiceMode.collect { mode ->
                when (mode) {
                    VoiceServiceMode.LISTENING -> scheduleContinuousListenCycle(delayMs = 250L)
                    VoiceServiceMode.PAUSED, VoiceServiceMode.STOPPED -> {
                        continuousRearmJob?.cancel()
                        continuousRearmJob = null
                        if (isListening.value) {
                            voiceController.stopListening()
                        }
                    }
                }
            }
        }
    }

    fun selectTab(tab: AegisTab) {
        _selectedTab.value = tab
    }

    fun updateComposerText(value: String) {
        _composerText.value = value
    }

    fun updateThreadSearchQuery(query: String) {
        _threadSearchQuery.value = query
    }

    fun dismissStatusBanner() {
        _statusBanner.value = null
    }

    fun dismissAiError() {
        _aiError.value = null
    }

    fun clearPendingAttachment() {
        _pendingAttachment.value = null
    }

    // --- Weather & Device Control ---

    fun refreshWeather() {
        if (!weatherRepository.hasLocationPermission()) {
            _weatherState.value = WeatherUiState.PermissionRequired
            return
        }
        val lang = language.value
        viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading
            val res = weatherRepository.fetchCurrentWeather(lang)
            _weatherState.value = res.fold(
                onSuccess = { WeatherUiState.Ready(it) },
                onFailure = { WeatherUiState.Error(it.message ?: AegisCopy.t(lang, "আবহাওয়া লোড করা যায়নি।", "Weather unavailable.")) },
            )
        }
    }

    fun toggleFlashlight() {
        val lang = language.value
        val res = flashlightController.toggle(lang)
        _statusBanner.value = res.fold(
            onSuccess = { it },
            onFailure = { it.message ?: AegisCopy.t(lang, "ফ্ল্যাশলাইট ত্রুটি।", "Flashlight error.") },
        )
    }

    fun loadInstalledApps() {
        if (_loadingApps.value) return
        viewModelScope.launch {
            _loadingApps.value = true
            try {
                _installedApps.value = InstalledAppsProvider.loadLaunchableApps(appContext)
            } finally {
                _loadingApps.value = false
            }
        }
    }

    fun toggleFavoriteApp(packageName: String) {
        viewModelScope.launch {
            preferences.toggleFavoriteApp(packageName)
        }
    }

    fun launchInstalledApp(packageName: String) {
        val isBn = language.value == AegisLanguage.BN
        val feedback = DeviceActionExecutor.launchApp(appContext, packageName, isBn)
        if (!feedback.contains("খোলা") && !feedback.contains("launched")) {
            _statusBanner.value = feedback
        }
    }

    fun shareDeviceSummary() {
        val t = telemetry.value
        val summary = buildString {
            appendLine("ARIA AI — Device Snapshot")
            appendLine("Device: ${t.deviceModel} (Android ${t.androidVersion})")
            if (t.batteryPercent >= 0) {
                appendLine("Battery: ${t.batteryPercent}% (${if (t.charging) "charging" else "discharging"})")
            }
            appendLine("RAM: ${"%.1f".format(Locale.US, t.ramUsedGb)} / ${"%.1f".format(Locale.US, t.ramTotalGb)} GB (${t.ramPercent}%)")
            appendLine("Storage Free: ${"%.1f".format(Locale.US, t.storageFreeGb)} / ${"%.1f".format(Locale.US, t.storageTotalGb)} GB")
            appendLine("Network: ${t.networkLabel}")
        }
        DeviceActionExecutor.shareText(appContext, summary)
    }

    // --- Attachments (Image + SAF Document) ---

    fun attachImageFromUri(context: Context, uri: Uri, label: String) {
        val ctx = context.applicationContext
        val lang = language.value
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) { decodeSampledBitmap(ctx, uri, 1280) }
            if (bitmap != null) {
                _pendingAttachment.value = PendingAttachment(
                    uriString = uri.toString(),
                    bitmap = bitmap,
                    mimeType = "image/jpeg",
                    label = label.take(100),
                )
            } else {
                _statusBanner.value = AegisCopy.t(
                    lang,
                    "ছবিটি লোড করা যায়নি। অন্য একটি ছবি চেষ্টা করুন।",
                    "Could not decode the selected image.",
                )
            }
        }
    }

    fun attachDocumentFromUri(context: Context, uri: Uri, navigateToChat: Boolean = true) {
        val ctx = context.applicationContext
        val lang = language.value
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { readDocumentSafely(ctx, uri, lang) }
            result.fold(
                onSuccess = { att ->
                    _pendingAttachment.value = att
                    if (navigateToChat) {
                        _selectedTab.value = AegisTab.CORE
                    }
                    _statusBanner.value = AegisCopy.t(
                        lang,
                        "ডকুমেন্ট যুক্ত হয়েছে: ${att.label}",
                        "Document attached: ${att.label}",
                    )
                },
                onFailure = { err ->
                    _statusBanner.value = err.message ?: AegisCopy.t(
                        lang,
                        "ডকুমেন্ট পড়া যায়নি।",
                        "Could not read selected document.",
                    )
                },
            )
        }
    }

    // --- Camera Vision Screen ---

    fun setVisionMode(mode: VisionMode) {
        _visionMode.value = mode
    }

    fun setVisionBitmap(bitmap: Bitmap?) {
        _visionBitmap.value = bitmap
        if (bitmap == null) {
            activeVisionJob?.cancel()
            _visionResultState.value = ToolResultUiState.Idle
        }
    }

    fun setVisionBitmapFromUri(context: Context, uri: Uri) {
        val ctx = context.applicationContext
        val lang = language.value
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) { decodeSampledBitmap(ctx, uri, 1440) }
            if (bmp != null) {
                _visionBitmap.value = bmp
                analyzeVisionBitmap(bmp, AegisCopy.visionDefaultPrompt(lang, _visionMode.value))
            } else {
                _statusBanner.value = AegisCopy.t(lang, "ছবিটি লোড করা যায়নি।", "Could not decode image.")
            }
        }
    }

    fun analyzeVisionBitmap(bitmap: Bitmap, prompt: String) {
        activeVisionJob?.cancel()
        val lang = language.value
        activeVisionJob = viewModelScope.launch {
            _visionResultState.value = ToolResultUiState.Loading
            try {
                val final = aiRepo.streamVisionAnalysis(
                    bitmap = bitmap,
                    prompt = prompt,
                    language = lang,
                    onPartial = { partial ->
                        _visionResultState.value = ToolResultUiState.Streaming(partial)
                    },
                )
                if (final.isBlank()) {
                    _visionResultState.value = ToolResultUiState.Error(
                        AegisCopy.t(lang, "মডেল কোনো ফলাফল দেয়নি।", "Model returned an empty response."),
                    )
                } else {
                    _visionResultState.value = ToolResultUiState.Success(final)
                }
            } catch (e: TimeoutCancellationException) {
                _visionResultState.value = ToolResultUiState.Error(
                    AegisCopy.t(lang, "বিশ্লেষণ টাইমআউট হয়েছে। আবার চেষ্টা করুন।", "Vision analysis timed out. Please retry."),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision analysis failed", e)
                _visionResultState.value = ToolResultUiState.Error(
                    e.localizedMessage ?: AegisCopy.t(lang, "ছবি বিশ্লেষণে ত্রুটি।", "Vision analysis failed."),
                )
            }
        }
    }

    fun continueVisionInChat(bitmap: Bitmap, prompt: String, analysis: String) {
        viewModelScope.launch {
            val title = prompt.replace('\n', ' ').take(44).ifBlank { "Vision Scan" }
            val created = localRepo.createThread(title = title, initialPreview = analysis.take(160))
            val threadId = created.getOrNull() ?: return@launch
            localRepo.appendMessage(
                threadId = threadId,
                role = "user",
                text = prompt,
                newMessageCount = 1L,
                hasAttachment = true,
                attachmentLabel = "Camera Vision",
            )
            localRepo.appendMessage(
                threadId = threadId,
                role = "assistant",
                text = analysis,
                newMessageCount = 2L,
                modelTag = "VISION",
            )
            _activeThreadId.value = threadId
            _pendingAttachment.value = PendingAttachment(
                uriString = "vision://memory",
                bitmap = bitmap,
                label = "Vision follow-up",
            )
            _selectedTab.value = AegisTab.CORE
        }
    }

    // --- AI Tools (Image Generation, Translation, Summarization) ---

    fun generateImage(prompt: String, aspect: ImageAspectOption) {
        activeImageGenJob?.cancel()
        val lang = language.value
        activeImageGenJob = viewModelScope.launch {
            _imageGenState.value = ImageGenUiState.Loading
            try {
                val bmp = aiRepo.generateImage(prompt = prompt, aspect = aspect)
                _imageGenState.value = ImageGenUiState.Success(bitmap = bmp, prompt = prompt)
            } catch (e: TimeoutCancellationException) {
                _imageGenState.value = ImageGenUiState.Error(
                    AegisCopy.t(lang, "৬০ সেকেন্ডে ছবি তৈরি হয়নি। আবার চেষ্টা করুন।", "Image generation timed out after 60 seconds."),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageGenState.value = ImageGenUiState.Error(
                    e.localizedMessage ?: AegisCopy.t(lang, "ছবি তৈরি করা যায়নি।", "Image generation failed."),
                )
            }
        }
    }

    fun resetImageGen() {
        activeImageGenJob?.cancel()
        _imageGenState.value = ImageGenUiState.Idle
    }

    fun shareBitmap(bitmap: Bitmap) {
        val isBn = language.value == AegisLanguage.BN
        viewModelScope.launch {
            val feedback = DeviceActionExecutor.saveAndShareBitmap(appContext, bitmap, isBn)
            _statusBanner.value = feedback
        }
    }

    fun runTranslate(sourceText: String, targetLanguage: String) {
        val sys = "You are a precise bilingual translator for ARIA AI. Translate the user's text faithfully and naturally into $targetLanguage. Return only the clean translated text without preamble."
        runStreamingTool(sys, sourceText)
    }

    fun runSummarize(sourceText: String) {
        val langHint = if (language.value == AegisLanguage.BN) "Bengali (বাংলা)" else "English"
        val sys = "You are a concise summarization assistant for ARIA AI. Summarize the provided text into clear, accurate bullet points in the same language as the source (default $langHint if mixed). Never invent facts."
        runStreamingTool(sys, sourceText)
    }

    fun resetToolText() {
        activeToolJob?.cancel()
        _toolTextState.value = ToolResultUiState.Idle
    }

    private fun runStreamingTool(systemPrompt: String, input: String) {
        activeToolJob?.cancel()
        val lang = language.value
        activeToolJob = viewModelScope.launch {
            _toolTextState.value = ToolResultUiState.Loading
            try {
                val out = aiRepo.streamToolText(systemPrompt, input) { partial ->
                    _toolTextState.value = ToolResultUiState.Streaming(partial)
                }
                if (out.isBlank()) {
                    _toolTextState.value = ToolResultUiState.Error(
                        AegisCopy.t(lang, "কোনো উত্তর পাওয়া যায়নি।", "Empty output returned."),
                    )
                } else {
                    _toolTextState.value = ToolResultUiState.Success(out)
                }
            } catch (e: TimeoutCancellationException) {
                _toolTextState.value = ToolResultUiState.Error(
                    AegisCopy.t(lang, "টাইমআউট হয়েছে। আবার চেষ্টা করুন।", "Request timed out. Please retry."),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI tool failed", e)
                _toolTextState.value = ToolResultUiState.Error(
                    e.localizedMessage ?: AegisCopy.t(lang, "প্রক্রিয়াকরণে ত্রুটি হয়েছে।", "Processing failed."),
                )
            }
        }
    }

    // --- Threads ---

    fun startNewThread() {
        stopGeneration()
        stopSpeaking()
        _activeThreadId.value = null
        _aiError.value = null
        _streamingText.value = ""
        _pendingAttachment.value = null
        _selectedTab.value = AegisTab.CORE
    }

    fun selectThread(threadId: String) {
        stopGeneration()
        stopSpeaking()
        _activeThreadId.value = threadId
        _aiError.value = null
        _streamingText.value = ""
        _selectedTab.value = AegisTab.CORE
    }

    fun toggleThreadPin(thread: ChatThread) {
        if (thread.id.isBlank()) return
        viewModelScope.launch {
            val res = localRepo.toggleThreadPin(thread.id, !thread.pinned)
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun deleteThread(thread: ChatThread) {
        if (thread.id.isBlank()) return
        viewModelScope.launch {
            if (_activeThreadId.value == thread.id) {
                _activeThreadId.value = null
            }
            val res = localRepo.deleteThread(thread.id)
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun launchProtocol(prompt: String) {
        _selectedTab.value = AegisTab.CORE
        sendMessage(promptOverride = prompt)
    }

    // --- Voice Assistant & Foreground Continuous Listening ---

    fun startContinuousListening() {
        val isBn = language.value == AegisLanguage.BN
        val ok = AriaVoiceForegroundService.start(appContext, isBn)
        if (!ok) {
            _statusBanner.value = AegisCopy.t(
                language.value,
                "লাইভ ভয়েস সার্ভিস শুরু করতে মাইক্রোফোন অনুমতি প্রয়োজন।",
                "Microphone permission is required to start live voice listening.",
            )
        }
    }

    fun pauseContinuousListening() {
        AriaVoiceForegroundService.pause(appContext, language.value == AegisLanguage.BN)
    }

    fun resumeContinuousListening() {
        AriaVoiceForegroundService.resume(appContext, language.value == AegisLanguage.BN)
    }

    fun stopContinuousListening() {
        continuousRearmJob?.cancel()
        continuousRearmJob = null
        voiceController.stopListening()
        AriaVoiceForegroundService.stop(appContext)
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setWakeWordEnabled(enabled)
        }
    }

    fun interruptAndListen() {
        stopSpeaking()
        stopGeneration()
        if (voiceServiceMode.value == VoiceServiceMode.LISTENING) {
            scheduleContinuousListenCycle(delayMs = 150L)
        } else {
            toggleVoiceListening()
        }
    }

    private fun scheduleContinuousListenCycle(delayMs: Long) {
        continuousRearmJob?.cancel()
        continuousRearmJob = viewModelScope.launch {
            delay(delayMs)
            while (voiceServiceMode.value == VoiceServiceMode.LISTENING) {
                if (!_isThinking.value && !isSpeaking.value && !isSynthesizingVoice.value && !isListening.value && _streamingText.value.isEmpty()) {
                    val lang = language.value
                    voiceController.startListening(
                        language = lang,
                        onFinalResult = { spoken ->
                            handleContinuousTranscript(spoken, lang)
                        },
                        onError = { _ ->
                            if (voiceServiceMode.value == VoiceServiceMode.LISTENING) {
                                scheduleContinuousListenCycle(delayMs = 1_100L)
                            }
                        },
                    )
                    return@launch
                }
                delay(400L)
            }
        }
    }

    private fun handleContinuousTranscript(spoken: String, lang: AegisLanguage) {
        val trimmed = spoken.trim()
        if (trimmed.isEmpty()) {
            scheduleContinuousListenCycle(delayMs = 800L)
            return
        }
        val requireWake = localPrefs.value.wakeWordEnabled
        val effectiveCommand = if (requireWake) {
            val extracted = ActionDirectiveParser.extractWakeWordCommand(trimmed)
            if (extracted == null) {
                // Phrase didn't address Aria — quietly keep listening
                scheduleContinuousListenCycle(delayMs = 700L)
                return
            }
            if (extracted.isEmpty()) {
                _lastUserTranscript.value = trimmed
                val ack = AegisCopy.t(lang, "হ্যাঁ, বলুন—আমি শুনছি।", "Yes, I'm listening.")
                _lastAssistantReply.value = ack
                speakExpressively(ack, "wake_ack_${System.currentTimeMillis()}", rearmContinuous = true)
                return
            }
            extracted
        } else {
            trimmed
        }
        _lastUserTranscript.value = effectiveCommand
        sendMessage(promptOverride = effectiveCommand, forceSpeakReply = true, rearmContinuous = true)
    }

    fun toggleVoiceListening() {
        if (isSpeaking.value || isSynthesizingVoice.value) {
            stopSpeaking()
            return
        }
        if (isListening.value) {
            voiceController.stopListening()
            return
        }
        val lang = language.value
        voiceController.startListening(
            language = lang,
            onFinalResult = { spoken ->
                _composerText.value = ""
                _lastUserTranscript.value = spoken
                sendMessage(promptOverride = spoken, forceSpeakReply = true)
            },
            onError = { message ->
                _statusBanner.value = message
            },
        )
    }

    fun speakPlainText(text: String) {
        speakExpressively(text = text, messageId = "tool_${text.hashCode()}")
    }

    fun toggleSpeakMessage(message: ChatMessage) {
        val activeForThis = (isSpeaking.value || isSynthesizingVoice.value) && speakingMessageId.value == message.id
        if (activeForThis) {
            stopSpeaking()
        } else {
            speakExpressively(text = message.text, messageId = message.id)
        }
    }

    fun stopSpeaking() {
        activeSpeechJob?.cancel()
        activeSpeechJob = null
        voiceController.stopSpeaking()
    }

    fun testVoicePlayback() {
        if ((isSpeaking.value || isSynthesizingVoice.value) && speakingMessageId.value == "voice_test") {
            stopSpeaking()
            return
        }
        val lang = language.value
        val callSign = userProfile.value.callSign.ifBlank { AegisCopy.t(lang, "কমান্ডার", "Commander") }
        val sample = AegisCopy.t(
            lang,
            "হ্যালো $callSign… আমি আরিয়া। তুমি কেমন আছো? যখনই তোমার পাশে একজন বুদ্ধিমান ও আন্তরিক সহায়তাকারী প্রয়োজন হবে, শুধু একবার ডেকো—আমি পুরো মন দিয়ে তোমার সাথেই আছি।",
            "Hello $callSign… I'm Aria. How are you doing today? Whenever you need a calm, warm voice beside you, just call—I'm right here.",
        )
        speakExpressively(text = sample, messageId = "voice_test")
    }

    private fun speakExpressively(
        text: String,
        messageId: String,
        rearmContinuous: Boolean = false,
    ) {
        val cleaned = ActionDirectiveParser.cleanForSpeech(text)
        if (cleaned.isBlank()) {
            if (rearmContinuous && voiceServiceMode.value == VoiceServiceMode.LISTENING) {
                scheduleContinuousListenCycle(delayMs = 700L)
            }
            return
        }
        val prefs = localPrefs.value
        val lang = prefs.language

        stopSpeaking()
        if (!telemetry.value.online) {
            voiceController.speakOfflineFallback(
                text = cleaned,
                language = lang,
                speechRate = prefs.speechRate,
                voiceProfile = prefs.voiceProfile,
                messageId = messageId,
            )
            if (rearmContinuous && voiceServiceMode.value == VoiceServiceMode.LISTENING) {
                scheduleContinuousListenCycle(delayMs = 1_200L)
            }
            return
        }

        val cacheKey = "${prefs.voiceProfile.apiName}|${prefs.voiceEmotion.wire}|$cleaned"
        activeSpeechJob = viewModelScope.launch {
            try {
                val cached = synchronized(speechCache) { speechCache[cacheKey] }
                val audio = if (cached != null) {
                    cached
                } else {
                    voiceController.setSynthesizing(true, messageId)
                    val synthesized = aiRepo.synthesizeEmotionalSpeech(
                        text = cleaned,
                        voice = prefs.voiceProfile,
                        emotion = prefs.voiceEmotion,
                    )
                    synchronized(speechCache) {
                        speechCache[cacheKey] = synthesized
                    }
                    synthesized
                }
                voiceController.playSynthesizedAudio(
                    speech = audio,
                    speechRate = localPrefs.value.speechRate,
                    messageId = messageId,
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Neural voice synthesis timed out", e)
                voiceController.setSynthesizing(false, messageId)
                voiceController.speakOfflineFallback(cleaned, lang, prefs.speechRate, prefs.voiceProfile, messageId)
            } catch (e: CancellationException) {
                voiceController.setSynthesizing(false, messageId)
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Neural voice synthesis failed", e)
                voiceController.setSynthesizing(false, messageId)
                _statusBanner.value = e.localizedMessage ?: AegisCopy.t(
                    lang,
                    "ভয়েস প্লে করা যায়নি। আবার চেষ্টা করুন।",
                    "Could not generate expressive voice. Please retry.",
                )
            } finally {
                if (rearmContinuous && voiceServiceMode.value == VoiceServiceMode.LISTENING) {
                    scheduleContinuousListenCycle(delayMs = 650L)
                }
            }
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _isThinking.value = false
        _streamingText.value = ""
    }

    fun retryLastMessage() {
        val prompt = lastFailedPrompt ?: return
        val attachment = lastFailedAttachment
        _aiError.value = null
        if (attachment != null && _pendingAttachment.value == null) {
            _pendingAttachment.value = attachment
        }
        sendMessage(promptOverride = prompt)
    }

    fun sendMessage(
        promptOverride: String? = null,
        forceSpeakReply: Boolean = false,
        rearmContinuous: Boolean = false,
    ) {
        if (_isThinking.value || _streamingText.value.isNotEmpty()) return
        val lang = language.value
        val attachment = _pendingAttachment.value
        val rawText = (promptOverride ?: _composerText.value).trim()
        val finalPrompt = when {
            rawText.isNotEmpty() -> rawText
            attachment != null && attachment.isImage -> AegisCopy.t(
                lang,
                "এই ছবিটি মনোযোগ দিয়ে স্ক্যান ও বিশ্লেষণ করে গুরুত্বপূর্ণ তথ্যগুলো তুলে ধরো।",
                "Scan and analyze this image carefully and report the key details.",
            )
            attachment != null -> AegisCopy.t(
                lang,
                "এই ডকুমেন্টটি পড়ে মূল বিষয়বস্তু ও সহজ সারাংশ তৈরি করে দাও।",
                "Read this document and summarize the key points clearly.",
            )
            else -> return
        }

        stopSpeaking()
        _aiError.value = null
        if (promptOverride == null) _composerText.value = ""
        _pendingAttachment.value = null
        lastFailedPrompt = finalPrompt
        lastFailedAttachment = attachment

        val priorMessages = (messagesState.value as? DataUiState.Success)?.data.orEmpty()
        val profile = userProfile.value
        val memories = (memoriesState.value as? DataUiState.Success)?.data.orEmpty()
        val missions = (missionsState.value as? DataUiState.Success)?.data.orEmpty()
        val liveTelemetry = telemetry.value

        activeGenerationJob = viewModelScope.launch {
            _isThinking.value = true
            _streamingText.value = ""
            var triggeredSpeech = false
            try {
                var threadId = _activeThreadId.value
                var count = priorMessages.size.toLong()
                var autoTitle: String? = null

                if (threadId.isNullOrBlank()) {
                    val seedTitle = finalPrompt.replace('\n', ' ').take(48).trim()
                    val createResult = localRepo.createThread(
                        title = seedTitle.ifEmpty { AegisCopy.t(lang, "নতুন সেশন", "New Session") },
                        initialPreview = finalPrompt.take(160),
                    )
                    threadId = createResult.getOrElse { err ->
                        _aiError.value = err.localizedMessage ?: AegisCopy.t(
                            lang,
                            "নতুন চ্যাট সেশন শুরু করা যায়নি।",
                            "Unable to start chat session.",
                        )
                        return@launch
                    }
                    _activeThreadId.value = threadId
                    count = 0L
                } else if (count == 0L) {
                    autoTitle = finalPrompt.replace('\n', ' ').take(48).trim()
                }

                count += 1L
                val userSave = localRepo.appendMessage(
                    threadId = threadId,
                    role = "user",
                    text = finalPrompt,
                    newMessageCount = count,
                    updatedTitle = autoTitle,
                    hasAttachment = attachment != null,
                    attachmentLabel = attachment?.label,
                )
                if (userSave.isFailure) {
                    showError(userSave.exceptionOrNull()?.localizedMessage)
                }

                val outcome = aiRepo.streamReply(
                    userPrompt = finalPrompt,
                    attachmentBitmap = attachment?.bitmap,
                    documentBytes = attachment?.documentBytes,
                    documentMimeType = attachment?.mimeType,
                    documentText = attachment?.documentText,
                    documentLabel = attachment?.label,
                    historyMessages = priorMessages,
                    callSign = profile.callSign.ifBlank { AegisCopy.t(lang, "কমান্ডার", "Commander") },
                    language = lang,
                    tone = PersonaTone.fromWire(profile.personaTone),
                    reasoningMode = ReasoningMode.fromWire(profile.reasoningMode),
                    telemetry = liveTelemetry,
                    memories = memories,
                    activeMissions = missions,
                    onPartialVisibleText = { visible ->
                        _streamingText.value = visible
                    },
                )

                val parsed = ActionDirectiveParser.parseFinal(outcome.rawText)
                if (parsed.displayText.isBlank()) {
                    _aiError.value = AegisCopy.t(
                        lang,
                        "এআই থেকে কোনো উত্তর পাওয়া যায়নি। আবার চেষ্টা করুন।",
                        "Empty response returned from the model. Please retry.",
                    )
                    return@launch
                }

                val directive = parsed.directive
                val actionSummary = directive?.let { buildDirectiveSummary(it) }
                if (directive != null && actionSummary != null) {
                    val cacheKey = "${directive.type.wire}|$actionSummary"
                    _liveDirectives.value = _liveDirectives.value + (cacheKey to directive)
                    when (directive.type) {
                        TacticalActionType.MEMORY -> {
                            val memRes = localRepo.addMemory(
                                title = directive.title.ifBlank { AegisCopy.t(lang, "নতুন তথ্য", "Saved Memory") },
                                content = directive.detail.ifBlank { directive.title },
                                category = MemoryCategory.fromWire(directive.extra),
                                pinned = false,
                                source = "AI",
                            )
                            if (memRes.isSuccess) {
                                _executedDirectiveKeys.value = _executedDirectiveKeys.value + cacheKey
                            }
                        }
                        TacticalActionType.MISSION -> {
                            val misRes = localRepo.addMission(
                                title = directive.title.ifBlank { directive.detail },
                                notes = directive.detail,
                                priority = MissionPriority.fromWire(directive.extra),
                            )
                            if (misRes.isSuccess) {
                                _executedDirectiveKeys.value = _executedDirectiveKeys.value + cacheKey
                            }
                        }
                        TacticalActionType.NOTE -> {
                            val noteRes = localRepo.addNote(
                                title = directive.title.ifBlank { AegisCopy.t(lang, "নোট", "Note") },
                                body = directive.detail.ifBlank { directive.title },
                            )
                            if (noteRes.isSuccess) {
                                _executedDirectiveKeys.value = _executedDirectiveKeys.value + cacheKey
                            }
                        }
                        else -> Unit
                    }
                }

                count += 1L
                val aiSave = localRepo.appendMessage(
                    threadId = threadId,
                    role = "assistant",
                    text = parsed.displayText,
                    newMessageCount = count,
                    modelTag = outcome.modelTag,
                    actionType = directive?.type,
                    actionSummary = actionSummary,
                )
                if (aiSave.isFailure) {
                    showError(aiSave.exceptionOrNull()?.localizedMessage)
                }

                _lastAssistantReply.value = parsed.displayText
                lastFailedPrompt = null
                lastFailedAttachment = null

                if (forceSpeakReply || localPrefs.value.voiceAutoSpeak) {
                    triggeredSpeech = true
                    speakExpressively(
                        text = parsed.displayText,
                        messageId = "latest_$count",
                        rearmContinuous = rearmContinuous,
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI streaming timed out after fallback", e)
                _aiError.value = AegisCopy.t(
                    lang,
                    "উত্তর আসতে বেশি সময় লেগেছে। ইন্টারনেট যাচাই করে আবার চেষ্টা করুন।",
                    "Response timed out after failover. Please retry.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI streaming failed", e)
                _aiError.value = e.localizedMessage ?: AegisCopy.t(
                    lang,
                    "এআই সংযোগে ত্রুটি হয়েছে। আবার চেষ্টা করুন।",
                    "AI generation failed. Please try again.",
                )
            } finally {
                _isThinking.value = false
                _streamingText.value = ""
                activeGenerationJob = null
                if (!triggeredSpeech && rearmContinuous && voiceServiceMode.value == VoiceServiceMode.LISTENING) {
                    scheduleContinuousListenCycle(delayMs = 900L)
                }
            }
        }
    }

    fun executeMessageDirective(context: Context, message: ChatMessage) {
        val type = TacticalActionType.fromWire(message.actionType)
        val summary = message.actionSummary.orEmpty()
        if (type == TacticalActionType.NONE || summary.isBlank()) return
        val cacheKey = "${type.wire}|$summary"
        val directive = _liveDirectives.value[cacheKey] ?: ParsedActionDirective(
            type = type,
            title = summary.substringBefore(" • ").trim(),
            detail = summary.substringAfter(" • ", summary).trim(),
        )
        val lang = language.value
        when (type) {
            TacticalActionType.MEMORY -> {
                if (cacheKey in _executedDirectiveKeys.value) {
                    _selectedTab.value = AegisTab.MISSIONS
                    return
                }
                viewModelScope.launch {
                    val res = localRepo.addMemory(
                        title = directive.title,
                        content = directive.detail.ifBlank { directive.title },
                        category = MemoryCategory.fromWire(directive.extra),
                        source = "AI",
                    )
                    if (res.isSuccess) {
                        _executedDirectiveKeys.value = _executedDirectiveKeys.value + cacheKey
                        _statusBanner.value = AegisCopy.t(lang, "মেমোরি ভল্টে সংরক্ষিত হয়েছে।", "Saved to Memory Vault.")
                    } else {
                        showError(res.exceptionOrNull()?.localizedMessage)
                    }
                }
            }
            TacticalActionType.MISSION -> {
                if (cacheKey in _executedDirectiveKeys.value) {
                    _selectedTab.value = AegisTab.MISSIONS
                    return
                }
                viewModelScope.launch {
                    val res = localRepo.addMission(
                        title = directive.title,
                        notes = directive.detail,
                        priority = MissionPriority.fromWire(directive.extra),
                    )
                    if (res.isSuccess) {
                        _executedDirectiveKeys.value = _executedDirectiveKeys.value + cacheKey
                        _statusBanner.value = AegisCopy.t(lang, "নতুন কাজ যুক্ত হয়েছে।", "Added to Tasks.")
                    } else {
                        showError(res.exceptionOrNull()?.localizedMessage)
                    }
                }
            }
            TacticalActionType.NOTE -> {
                if (cacheKey in _executedDirectiveKeys.value) {
                    _selectedTab.value = AegisTab.MISSIONS
                    return
                }
                viewModelScope.launch {
                    val res = localRepo.addNote(
                        title = directive.title,
                        body = directive.detail.ifBlank { directive.title },
                    )
                    if (res.isSuccess) {
                        _executedDirectiveKeys.value = _executedDirectiveKeys.value + cacheKey
                        _statusBanner.value = AegisCopy.t(lang, "নোট সংরক্ষিত হয়েছে।", "Saved to Notes.")
                    } else {
                        showError(res.exceptionOrNull()?.localizedMessage)
                    }
                }
            }
            TacticalActionType.FLASHLIGHT -> {
                val mode = directive.detail.uppercase(Locale.ROOT)
                val res = when {
                    "ON" in mode -> flashlightController.setTorchEnabled(true, lang)
                    "OFF" in mode -> flashlightController.setTorchEnabled(false, lang)
                    else -> flashlightController.toggle(lang)
                }
                _executedDirectiveKeys.value = _executedDirectiveKeys.value + cacheKey
                _statusBanner.value = res.fold(
                    onSuccess = { it },
                    onFailure = { it.message ?: AegisCopy.t(lang, "ফ্ল্যাশলাইট ত্রুটি।", "Flashlight error.") },
                )
            }
            else -> {
                val feedback = DeviceActionExecutor.executeSystemIntent(context, directive, lang)
                _executedDirectiveKeys.value = _executedDirectiveKeys.value + cacheKey
                _statusBanner.value = feedback
            }
        }
    }

    fun extractAndSyncIntel() {
        val threadId = _activeThreadId.value ?: return
        val messages = (messagesState.value as? DataUiState.Success)?.data.orEmpty()
        if (messages.size < 2 || _isExtractingIntel.value) return
        val lang = language.value

        viewModelScope.launch {
            _isExtractingIntel.value = true
            try {
                val intel = aiRepo.extractIntelFromConversation(messages, lang)
                var savedParts = 0
                if (intel.threadTitle.isNotBlank()) {
                    localRepo.renameThread(threadId, intel.threadTitle)
                }
                if (!intel.memoryTitle.isNullOrBlank() && !intel.memoryContent.isNullOrBlank()) {
                    val res = localRepo.addMemory(
                        title = intel.memoryTitle,
                        content = intel.memoryContent,
                        category = intel.memoryCategory,
                        pinned = false,
                        source = "AI",
                    )
                    if (res.isSuccess) savedParts++
                }
                if (!intel.missionTitle.isNullOrBlank()) {
                    val res = localRepo.addMission(
                        title = intel.missionTitle,
                        notes = intel.threadTitle,
                        priority = intel.missionPriority,
                    )
                    if (res.isSuccess) savedParts++
                }
                _statusBanner.value = when {
                    savedParts > 0 -> AegisCopy.t(
                        lang,
                        "স্মার্ট সিঙ্ক সম্পন্ন: ${savedParts}টি তথ্য ভল্টে যুক্ত হয়েছে।",
                        "Neural sync complete: $savedParts insight(s) saved.",
                    )
                    intel.threadTitle.isNotBlank() -> AegisCopy.t(
                        lang,
                        "সেশনের শিরোনাম আপডেট হয়েছে: ${intel.threadTitle}",
                        "Session titled: ${intel.threadTitle}",
                    )
                    else -> AegisCopy.t(lang, "নতুন কোনো গুরুত্বপূর্ণ তথ্য পাওয়া যায়নি।", "No new facts or tasks detected.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Intel extraction timed out", e)
                _statusBanner.value = AegisCopy.t(lang, "বিশ্লেষণ টাইমআউট হয়েছে। আবার চেষ্টা করুন।", "Sync timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Intel extraction failed", e)
                showError(e.localizedMessage)
            } finally {
                _isExtractingIntel.value = false
            }
        }
    }

    // --- Memory, Mission, Note & Protocol CRUD ---

    fun saveMemory(
        existingId: String?,
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean,
    ) {
        viewModelScope.launch {
            val res = if (existingId.isNullOrBlank()) {
                localRepo.addMemory(title, content, category, pinned, "MANUAL")
            } else {
                localRepo.updateMemory(existingId, title, content, category, pinned)
            }
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun toggleMemoryPin(item: MemoryItem) {
        if (item.id.isBlank()) return
        viewModelScope.launch {
            val res = localRepo.toggleMemoryPin(item.id, !item.pinned)
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun deleteMemory(item: MemoryItem) {
        if (item.id.isBlank()) return
        viewModelScope.launch {
            val res = localRepo.deleteMemory(item.id)
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun saveMission(
        existingId: String?,
        title: String,
        notes: String,
        priority: MissionPriority,
        dueLabel: String?,
        completed: Boolean = false,
    ) {
        viewModelScope.launch {
            val res = if (existingId.isNullOrBlank()) {
                localRepo.addMission(title, notes, priority, dueLabel)
            } else {
                localRepo.updateMission(existingId, title, notes, priority, dueLabel, completed)
            }
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun toggleMissionComplete(item: MissionItem) {
        if (item.id.isBlank()) return
        viewModelScope.launch {
            val res = localRepo.toggleMissionComplete(item.id, !item.completed)
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun deleteMission(item: MissionItem) {
        if (item.id.isBlank()) return
        viewModelScope.launch {
            val res = localRepo.deleteMission(item.id)
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun saveNote(existingId: String?, title: String, body: String, pinned: Boolean) {
        val lang = language.value
        viewModelScope.launch {
            val res = if (existingId.isNullOrBlank()) {
                localRepo.addNote(title, body, pinned)
            } else {
                localRepo.updateNote(existingId, title, body, pinned)
            }
            if (res.isSuccess) {
                _statusBanner.value = AegisCopy.t(lang, "নোট সংরক্ষিত হয়েছে।", "Note saved.")
            } else {
                showError(res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    fun toggleNotePin(item: NoteItem) {
        if (item.id.isBlank()) return
        viewModelScope.launch {
            val res = localRepo.toggleNotePin(item.id, !item.pinned)
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun deleteNote(item: NoteItem) {
        if (item.id.isBlank()) return
        viewModelScope.launch {
            val res = localRepo.deleteNote(item.id)
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun saveProtocol(
        existingId: String?,
        codeName: String,
        title: String,
        promptTemplate: String,
        iconKey: ProtocolIconKey,
    ) {
        viewModelScope.launch {
            val res = localRepo.saveProtocol(existingId, codeName, title, promptTemplate, iconKey)
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    fun deleteProtocol(item: ProtocolItem) {
        if (item.id.isBlank()) return
        viewModelScope.launch {
            val res = localRepo.deleteProtocol(item.id)
            if (res.isFailure) showError(res.exceptionOrNull()?.localizedMessage)
        }
    }

    // --- Profile & Settings ---

    fun updateSettings(
        callSign: String = localPrefs.value.callSign,
        newLanguage: AegisLanguage = localPrefs.value.language,
        tone: PersonaTone = localPrefs.value.personaTone,
        reasoningMode: ReasoningMode = localPrefs.value.reasoningMode,
        voiceEnabled: Boolean = localPrefs.value.voiceAutoSpeak,
        voiceProfile: VoiceProfile = localPrefs.value.voiceProfile,
        voiceEmotion: VoiceEmotion = localPrefs.value.voiceEmotion,
        showToast: Boolean = false,
    ) {
        val safeCallSign = callSign.trim().take(60).ifEmpty { localPrefs.value.callSign.ifBlank { "কমান্ডার" } }
        viewModelScope.launch {
            if (!voiceEnabled) stopSpeaking()
            try {
                preferences.updateProfile(
                    callSign = safeCallSign,
                    language = newLanguage,
                    tone = tone,
                    reasoningMode = reasoningMode,
                    voiceAutoSpeak = voiceEnabled,
                    voiceProfile = voiceProfile,
                    voiceEmotion = voiceEmotion,
                )
                if (showToast) {
                    _statusBanner.value = AegisCopy.t(newLanguage, "সেটিংস সংরক্ষিত হয়েছে।", "Settings saved.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update local preferences", e)
                showError(e.localizedMessage)
            }
        }
    }

    fun updateSpeechRate(rate: Float) {
        viewModelScope.launch {
            preferences.setSpeechRate(rate)
        }
    }

    fun toggleVoiceAutoSpeak() {
        updateSettings(voiceEnabled = !localPrefs.value.voiceAutoSpeak)
    }

    fun notifyMessage(text: String) {
        _statusBanner.value = text
    }

    private fun buildDirectiveSummary(directive: ParsedActionDirective): String {
        return when {
            directive.title.isNotBlank() && directive.detail.isNotBlank() && directive.title != directive.detail ->
                "${directive.title} • ${directive.detail}"
            directive.title.isNotBlank() -> directive.title
            else -> directive.detail
        }.take(240)
    }

    private fun showError(raw: String?) {
        _statusBanner.value = raw ?: AegisCopy.t(
            language.value,
            "একটি ত্রুটি হয়েছে। আবার চেষ্টা করুন।",
            "An error occurred. Please try again.",
        )
    }

    private fun readDocumentSafely(context: Context, uri: Uri, lang: AegisLanguage): Result<PendingAttachment> = runCatching {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)?.lowercase(Locale.ROOT) ?: "application/octet-stream"
        var displayName = "document"
        var declaredSize = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) declaredSize = cursor.getLong(sizeIdx)
            }
        }
        if (declaredSize > MAX_INLINE_DOC_BYTES) {
            error(
                AegisCopy.t(
                    lang,
                    "ফাইলটি ১৮ এমবি-র চেয়ে বড়। দয়া করে ছোট ফাইল নির্বাচন করুন।",
                    "File exceeds the 18 MB limit. Please choose a smaller file.",
                ),
            )
        }

        val bytes = resolver.openInputStream(uri)?.use { stream ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_INLINE_DOC_BYTES) {
                    error(
                        AegisCopy.t(
                            lang,
                            "ফাইলটি ১৮ এমবি-র চেয়ে বড়।",
                            "File exceeds the 18 MB limit.",
                        ),
                    )
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        } ?: error(AegisCopy.t(lang, "ফাইলটি খোলা যায়নি।", "Could not open file."))

        val lowerName = displayName.lowercase(Locale.ROOT)
        val isTextLike = mime.startsWith("text/") ||
            mime == "application/json" ||
            mime == "application/xml" ||
            lowerName.endsWith(".txt") ||
            lowerName.endsWith(".md") ||
            lowerName.endsWith(".csv") ||
            lowerName.endsWith(".json") ||
            lowerName.endsWith(".kt") ||
            lowerName.endsWith(".java") ||
            lowerName.endsWith(".py") ||
            lowerName.endsWith(".xml")

        val isPdf = mime == "application/pdf" || lowerName.endsWith(".pdf")
        when {
            isTextLike -> {
                val text = String(bytes, Charsets.UTF_8).take(MAX_TEXT_DOC_CHARS)
                PendingAttachment(
                    uriString = uri.toString(),
                    documentText = text,
                    mimeType = mime,
                    label = displayName.take(100),
                )
            }
            isPdf -> {
                PendingAttachment(
                    uriString = uri.toString(),
                    documentBytes = bytes,
                    mimeType = "application/pdf",
                    label = displayName.take(100),
                )
            }
            else -> error(
                AegisCopy.t(
                    lang,
                    "শুধুমাত্র PDF, TXT, MD, CSV, JSON বা কোড ফাইল সমর্থিত।",
                    "Only PDF, TXT, MD, CSV, JSON, or text code files are supported.",
                ),
            )
        }
    }

    private fun readFirebaseDiagnostics(context: Context): FirebaseDiagnostics {
        val app = runCatching { FirebaseApp.getApps(context).firstOrNull() }.getOrNull()
        val opts = app?.options
        val rawAppId = opts?.applicationId.orEmpty()
        val maskedAppId = if (rawAppId.length > 22) {
            "${rawAppId.take(14)}…${rawAppId.takeLast(6)}"
        } else {
            rawAppId.ifEmpty { "unavailable" }
        }
        return FirebaseDiagnostics(
            initialized = app != null,
            projectId = opts?.projectId.orEmpty().ifEmpty { "unconfigured" },
            applicationId = BuildConfig.APPLICATION_ID,
            firebaseAppId = maskedAppId,
            dbVersion = ARIA_DB_VERSION,
        )
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > maxDim) {
                    val scale = maxDim.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (longest / (sampleSize * 2) >= maxDim) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Bitmap decode failed for $uri", e)
        null
    }

    override fun onCleared() {
        super.onCleared()
        activeGenerationJob?.cancel()
        activeSpeechJob?.cancel()
        activeVisionJob?.cancel()
        activeToolJob?.cancel()
        activeImageGenJob?.cancel()
        continuousRearmJob?.cancel()
        voiceController.release()
        flashlightController.release()
    }
}
