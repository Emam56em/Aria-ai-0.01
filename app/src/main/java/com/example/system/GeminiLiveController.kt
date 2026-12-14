package com.example.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AegisCopy
import com.example.model.AegisLanguage
import com.example.model.VoiceProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.ContextWindowCompressionConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveAudioConversationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiLiveCtrl"
private const val LIVE_MODEL_PRIMARY = "gemini-2.5-flash-native-audio-preview-12-2025"
private const val LIVE_MODEL_FALLBACK = "gemini-3.8-live"

@OptIn(PublicPreviewAPI::class)
class GeminiLiveController(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _liveActive = MutableStateFlow(false)
    val liveActive: StateFlow<Boolean> = _liveActive.asStateFlow()

    private val _liveConnecting = MutableStateFlow(false)
    val liveConnecting: StateFlow<Boolean> = _liveConnecting.asStateFlow()

    private val _liveStatus = MutableStateFlow("")
    val liveStatus: StateFlow<String> = _liveStatus.asStateFlow()

    private val _liveInputTranscript = MutableStateFlow("")
    val liveInputTranscript: StateFlow<String> = _liveInputTranscript.asStateFlow()

    private val _liveOutputTranscript = MutableStateFlow("")
    val liveOutputTranscript: StateFlow<String> = _liveOutputTranscript.asStateFlow()

    @Volatile
    private var activeSession: LiveSession? = null
    private var sessionJob: Job? = null

    fun startLiveSession(
        callSign: String,
        language: AegisLanguage,
        voiceProfile: VoiceProfile,
        contextSummary: String,
        onError: (String) -> Unit,
    ) {
        if (_liveActive.value || _liveConnecting.value) return
        val micGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!micGranted) {
            onError(
                AegisCopy.t(
                    language,
                    "জেমিনি লাইভ ভয়েসের জন্য মাইক্রোফোন অনুমতি প্রয়োজন।",
                    "Microphone permission is required to start Gemini Live.",
                ),
            )
            return
        }

        val langPrompt = if (language == AegisLanguage.BN) {
            "Speak naturally in sweet, expressive, gentle Bengali (বাংলা) or English matching the user ($callSign). Keep replies conversational and concise so barge-in feels effortless."
        } else {
            "Speak in a gentle, warm, empathetic feminine voice as Aegis AI talking live with $callSign. Keep replies natural and conversational."
        }
        val sysInstruction = content {
            text(
                buildString {
                    appendLine("You are Aegis AI (এজিস), a warm, emotionally perceptive feminine personal companion.")
                    appendLine(langPrompt)
                    if (contextSummary.isNotBlank()) {
                        appendLine("Personal user context:")
                        appendLine(contextSummary.take(1200))
                    }
                },
            )
        }

        _liveConnecting.value = true
        _liveStatus.value = AegisCopy.t(language, "জেমিনি লাইভ সংযোগ হচ্ছে…", "Connecting Gemini Live…")
        _liveInputTranscript.value = ""
        _liveOutputTranscript.value = ""

        sessionJob = scope.launch {
            var session: LiveSession? = null
            try {
                session = connectWithFallback(voiceProfile, sysInstruction)
                activeSession = session
                _liveConnecting.value = false
                _liveActive.value = true
                _liveStatus.value = AegisCopy.t(
                    language,
                    "ফুল-ডুপ্লেক্স লাইভ সক্রিয় — স্বাভাবিকভাবে কথা বলুন বা থামান",
                    "Full-duplex live active — speak or interrupt naturally",
                )

                val convConfig = liveAudioConversationConfig {
                    enableInterruptions = true
                    transcriptHandler = { inputT, outputT ->
                        val inTxt = inputT?.text?.trim().orEmpty()
                        if (inTxt.isNotEmpty()) {
                            _liveInputTranscript.value = inTxt
                        }
                        val outTxt = outputT?.text?.trim().orEmpty()
                        if (outTxt.isNotEmpty()) {
                            _liveOutputTranscript.value = outTxt
                        }
                    }
                    goAwayHandler = {
                        _liveStatus.value = AegisCopy.t(
                            language,
                            "সেশন সময়সীমা কাছাকাছি — প্রয়োজনে পুনরায় চালু করুন।",
                            "Live session nearing server limit — reconnect when ready.",
                        )
                    }
                }
                session.startAudioConversation(convConfig)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live session error", e)
                val msg = e.localizedMessage ?: AegisCopy.t(
                    language,
                    "জেমিনি লাইভ সংযোগ ব্যর্থ হয়েছে। স্ট্যান্ডার্ড ভয়েস ব্যবহার করুন।",
                    "Gemini Live connection failed. You can use Continuous Voice.",
                )
                _liveStatus.value = msg
                onError(msg)
            } finally {
                runCatching { session?.stopAudioConversation() }
                runCatching { session?.close() }
                activeSession = null
                _liveConnecting.value = false
                _liveActive.value = false
            }
        }
    }

    private suspend fun connectWithFallback(
        voiceProfile: VoiceProfile,
        sysInstruction: com.google.firebase.ai.type.Content,
    ): LiveSession {
        val genCfg = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice(voiceProfile.apiName))
            inputAudioTranscription = AudioTranscriptionConfig()
            outputAudioTranscription = AudioTranscriptionConfig()
            contextWindowCompression = ContextWindowCompressionConfig()
        }
        return try {
            val primary = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                modelName = LIVE_MODEL_PRIMARY,
                generationConfig = genCfg,
                systemInstruction = sysInstruction,
            )
            withTimeout(12_000L) { primary.connect() }
        } catch (e: CancellationException) {
            throw e
        } catch (primaryErr: Exception) {
            Log.w(TAG, "Primary Live model failed ($LIVE_MODEL_PRIMARY); trying fallback $LIVE_MODEL_FALLBACK", primaryErr)
            val fallback = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                modelName = LIVE_MODEL_FALLBACK,
                generationConfig = genCfg,
                systemInstruction = sysInstruction,
            )
            withTimeout(12_000L) { fallback.connect() }
        }
    }

    fun stopLiveSession() {
        val s = activeSession
        activeSession = null
        sessionJob?.cancel()
        sessionJob = null
        _liveConnecting.value = false
        _liveActive.value = false
        _liveStatus.value = ""
        scope.launch {
            runCatching { s?.stopAudioConversation() }
            runCatching { s?.close() }
        }
    }

    fun release() {
        stopLiveSession()
    }
}
