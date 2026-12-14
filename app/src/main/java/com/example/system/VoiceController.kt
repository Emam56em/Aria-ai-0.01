package com.example.system

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.ActionDirectiveParser
import com.example.model.AegisLanguage
import com.example.model.SynthesizedSpeech
import com.example.model.VoiceProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.math.min
import kotlin.math.sqrt

private const val TAG = "VoiceController"
private val SAMPLE_RATE_REGEX = Regex("""rate=(\d+)""", RegexOption.IGNORE_CASE)
private val CHANNELS_REGEX = Regex("""channels=(\d+)""", RegexOption.IGNORE_CASE)

private val PREFERRED_FEMALE_VOICE_TOKENS = listOf(
    "female", "woman", "bnf", "bnx", "sfg", "sfb", "sfc", "tpf", "tpc", "iob", "iof", "ahp",
    "wavenet-a", "wavenet-c", "standard-a", "standard-c", "neural2-a", "neural2-c",
)
private val EXCLUDED_MALE_VOICE_TOKENS = listOf(
    "male", "man", "ban", "bnc", "bnd", "bnm", "iol", "iom", "tpd", "sfd", "sfe",
    "wavenet-b", "wavenet-d", "standard-b", "standard-d", "neural2-b", "neural2-d",
)

private data class DecodedPcm(
    val source: ByteArray,
    val offset: Int,
    val length: Int,
    val sampleRate: Int,
    val channelCount: Int,
    val bitsPerSample: Int,
)

private data class PendingTtsRequest(
    val text: String,
    val language: AegisLanguage,
    val speechRate: Float,
    val voiceProfile: VoiceProfile,
    val messageId: String?,
)

class VoiceController(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val trackLock = Any()
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var activeFocusRequest: AudioFocusRequest? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var activeAudioTrack: AudioTrack? = null
    @Volatile
    private var ttsReady = false
    @Volatile
    private var ttsInitFailed = false
    @Volatile
    private var pendingTtsRequest: PendingTtsRequest? = null
    @Volatile
    private var stoppedManually = false
    @Volatile
    private var recognitionSessionId = 0L
    @Volatile
    private var needsRecognizerRebuild = false
    @Volatile
    private var lastSpeechEndedAtMs = 0L

    private var bestPartialTranscript = ""
    private var activeFinalCallback: ((String) -> Unit)? = null
    private var activeErrorCallback: ((Int, String) -> Unit)? = null
    private var readyWatchdog: Runnable? = null
    private var resultWatchdog: Runnable? = null
    private var idleWatchdog: Runnable? = null
    private var pendingRecreateStart: Runnable? = null

    private val _listening = MutableStateFlow(false)
    val listening: StateFlow<Boolean> = _listening.asStateFlow()

    private val _synthesizing = MutableStateFlow(false)
    val synthesizing: StateFlow<Boolean> = _synthesizing.asStateFlow()

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    init {
        textToSpeech = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                ttsInitFailed = false
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _synthesizing.value = false
                        _speaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        lastSpeechEndedAtMs = System.currentTimeMillis()
                        _speaking.value = false
                        _speakingMessageId.value = null
                        _amplitude.value = 0f
                        abandonSpeechAudioFocus()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        lastSpeechEndedAtMs = System.currentTimeMillis()
                        _speaking.value = false
                        _speakingMessageId.value = null
                        _amplitude.value = 0f
                        abandonSpeechAudioFocus()
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        lastSpeechEndedAtMs = System.currentTimeMillis()
                        _speaking.value = false
                        _speakingMessageId.value = null
                        _amplitude.value = 0f
                        abandonSpeechAudioFocus()
                    }

                    override fun onStop(utteranceId: String?, interrupted: Boolean) {
                        lastSpeechEndedAtMs = System.currentTimeMillis()
                        _speaking.value = false
                        _speakingMessageId.value = null
                        _amplitude.value = 0f
                        abandonSpeechAudioFocus()
                    }
                })
                val queued = pendingTtsRequest
                pendingTtsRequest = null
                if (queued != null) {
                    mainHandler.post {
                        speakOfflineFallback(
                            text = queued.text,
                            language = queued.language,
                            speechRate = queued.speechRate,
                            voiceProfile = queued.voiceProfile,
                            messageId = queued.messageId,
                        )
                    }
                }
            } else {
                ttsReady = false
                ttsInitFailed = true
                pendingTtsRequest = null
                lastSpeechEndedAtMs = System.currentTimeMillis()
                _speaking.value = false
                _speakingMessageId.value = null
                _amplitude.value = 0f
            }
        }
    }

    fun millisSinceSpeechEnded(): Long =
        (System.currentTimeMillis() - lastSpeechEndedAtMs).coerceAtLeast(0L)

    fun setSynthesizing(active: Boolean, messageId: String?) {
        _synthesizing.value = active
        if (active) {
            _speaking.value = false
            _speakingMessageId.value = messageId
            _amplitude.value = 0f
        } else if (!_speaking.value && _speakingMessageId.value == messageId) {
            _speakingMessageId.value = null
        }
    }

    fun startListening(
        language: AegisLanguage,
        onFinalResult: (String) -> Unit,
        onError: (errorCode: Int, message: String) -> Unit,
    ) {
        mainHandler.post {
            clearRecognitionWatchdogs()
            pendingRecreateStart?.let { mainHandler.removeCallbacks(it) }
            pendingRecreateStart = null
            stopSpeaking()

            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                onError(
                    SpeechRecognizer.ERROR_CLIENT,
                    if (language == AegisLanguage.BN) {
                        "এই ডিভাইসে ভয়েস রেকগনিশন সার্ভিস উপলব্ধ নয়।"
                    } else {
                        "Voice recognition service is unavailable on this device."
                    },
                )
                return@post
            }

            stoppedManually = false
            val sessionId = ++recognitionSessionId
            activeFinalCallback = onFinalResult
            activeErrorCallback = onError
            bestPartialTranscript = ""
            _partialTranscript.value = ""
            _amplitude.value = 0.08f
            _listening.value = true

            val existing = speechRecognizer
            if (existing == null || needsRecognizerRebuild) {
                val hadOld = existing != null
                if (hadOld) {
                    runCatching { existing.cancel() }
                    runCatching { existing.destroy() }
                    speechRecognizer = null
                }
                needsRecognizerRebuild = false
                if (hadOld) {
                    // Give Android's RecognitionService binder ~220ms to release cleanly before rebinding.
                    val delayed = Runnable {
                        if (sessionId == recognitionSessionId && !stoppedManually) {
                            beginRecognitionSession(sessionId, language, onFinalResult, onError)
                        }
                    }
                    pendingRecreateStart = delayed
                    mainHandler.postDelayed(delayed, 220L)
                    return@post
                }
            } else {
                runCatching { existing.cancel() }
            }

            beginRecognitionSession(sessionId, language, onFinalResult, onError)
        }
    }

    private fun beginRecognitionSession(
        sessionId: Long,
        language: AegisLanguage,
        onFinalResult: (String) -> Unit,
        onError: (errorCode: Int, message: String) -> Unit,
    ) {
        try {
            val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(appContext).also {
                speechRecognizer = it
            }

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (sessionId != recognitionSessionId) return
                    readyWatchdog?.let { mainHandler.removeCallbacks(it) }
                    readyWatchdog = null
                    _listening.value = true
                    armIdleWatchdog(sessionId, language, onFinalResult, onError)
                }

                override fun onBeginningOfSpeech() {
                    if (sessionId != recognitionSessionId) return
                    armIdleWatchdog(sessionId, language, onFinalResult, onError)
                }

                override fun onRmsChanged(rmsdB: Float) {
                    if (sessionId != recognitionSessionId) return
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                    _amplitude.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    if (sessionId != recognitionSessionId) return
                    _amplitude.value = 0f
                    idleWatchdog?.let { mainHandler.removeCallbacks(it) }
                    resultWatchdog?.let { mainHandler.removeCallbacks(it) }
                    val watchdog = Runnable {
                        if (sessionId != recognitionSessionId) return@Runnable
                        val recovered = bestPartialTranscript.ifBlank { _partialTranscript.value }.trim()
                        clearRecognitionWatchdogs()
                        _listening.value = false
                        _amplitude.value = 0f
                        _partialTranscript.value = ""
                        bestPartialTranscript = ""
                        needsRecognizerRebuild = true
                        runCatching { speechRecognizer?.cancel() }
                        if (recovered.isNotEmpty()) {
                            onFinalResult(recovered)
                        } else if (!stoppedManually) {
                            onError(
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                                if (language == AegisLanguage.BN) {
                                    "কথা স্পষ্টভাবে শোনা যায়নি। আবার বলুন।"
                                } else {
                                    "Speech timed out cleanly. Please speak again."
                                },
                            )
                        }
                    }
                    resultWatchdog = watchdog
                    mainHandler.postDelayed(watchdog, 4_200L)
                }

                override fun onError(error: Int) {
                    if (sessionId != recognitionSessionId) return
                    clearRecognitionWatchdogs()
                    val recoveredPartial = bestPartialTranscript.ifBlank { _partialTranscript.value }.trim()
                    _listening.value = false
                    _amplitude.value = 0f
                    _partialTranscript.value = ""
                    bestPartialTranscript = ""

                    if (error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_AUDIO ||
                        error == SpeechRecognizer.ERROR_SERVER
                    ) {
                        needsRecognizerRebuild = true
                    }

                    if (stoppedManually) {
                        if (recoveredPartial.isNotEmpty()) {
                            onFinalResult(recoveredPartial)
                        }
                        return
                    }

                    // Recover captured speech when SpeechRecognizer ends with NO_MATCH/TIMEOUT right after partial speech.
                    if (recoveredPartial.isNotEmpty() &&
                        (error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                            error == SpeechRecognizer.ERROR_CLIENT)
                    ) {
                        onFinalResult(recoveredPartial)
                        return
                    }

                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> if (language == AegisLanguage.BN) {
                            "কোনো কথা শোনা যায়নি। আবার চেষ্টা করুন।"
                        } else {
                            "No speech detected. Tap the orb to try again."
                        }
                        SpeechRecognizer.ERROR_AUDIO -> if (language == AegisLanguage.BN) {
                            "মাইক্রোফোন ইনপুটে সমস্যা হয়েছে।"
                        } else {
                            "Microphone audio error."
                        }
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> if (language == AegisLanguage.BN) {
                            "মাইক্রোফোন ব্যবহারের অনুমতি পাওয়া যায়নি।"
                        } else {
                            "Microphone permission is missing."
                        }
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> if (language == AegisLanguage.BN) {
                            "ভয়েস সার্ভিস ব্যস্ত রয়েছে, পুনরায় সংযোগ হচ্ছে…"
                        } else {
                            "Speech recognizer is busy; reconnecting…"
                        }
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> if (language == AegisLanguage.BN) {
                            "ভয়েস বিশ্লেষণের জন্য নেটওয়ার্ক সংযোগ প্রয়োজন।"
                        } else {
                            "Network unavailable for speech recognition."
                        }
                        else -> if (language == AegisLanguage.BN) {
                            "ভয়েস ইনপুট চালু করা যায়নি (কোড $error)।"
                        } else {
                            "Voice input unavailable (code $error)."
                        }
                    }
                    onError(error, msg)
                }

                override fun onResults(results: Bundle?) {
                    if (sessionId != recognitionSessionId) return
                    clearRecognitionWatchdogs()
                    _listening.value = false
                    _amplitude.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val bestResult = matches?.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
                    val fallbackPartial = bestPartialTranscript.ifBlank { _partialTranscript.value }.trim()
                    val text = when {
                        bestResult.isEmpty() -> fallbackPartial
                        fallbackPartial.length > bestResult.length + 6 &&
                            fallbackPartial.contains(bestResult, ignoreCase = true) -> fallbackPartial
                        else -> bestResult
                    }
                    _partialTranscript.value = ""
                    bestPartialTranscript = ""
                    onFinalResult(text)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (sessionId != recognitionSessionId) return
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
                    if (partial.isNotEmpty()) {
                        if (partial.length >= bestPartialTranscript.length ||
                            !bestPartialTranscript.startsWith(partial, ignoreCase = true)
                        ) {
                            bestPartialTranscript = partial
                        }
                        _partialTranscript.value = bestPartialTranscript
                        armIdleWatchdog(sessionId, language, onFinalResult, onError)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3_000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2_400L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3_200L)
            }

            val readyGuard = Runnable {
                if (sessionId != recognitionSessionId) return@Runnable
                clearRecognitionWatchdogs()
                needsRecognizerRebuild = true
                _listening.value = false
                _amplitude.value = 0f
                _partialTranscript.value = ""
                bestPartialTranscript = ""
                runCatching { speechRecognizer?.cancel() }
                if (!stoppedManually) {
                    onError(
                        SpeechRecognizer.ERROR_CLIENT,
                        if (language == AegisLanguage.BN) {
                            "মাইক্রোফোন সাড়া দিচ্ছে না, পুনরায় চেষ্টা হচ্ছে…"
                        } else {
                            "Microphone failed to become ready; retrying…"
                        },
                    )
                }
            }
            readyWatchdog = readyGuard
            mainHandler.postDelayed(readyGuard, 4_500L)
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            clearRecognitionWatchdogs()
            needsRecognizerRebuild = true
            _listening.value = false
            _amplitude.value = 0f
            _partialTranscript.value = ""
            bestPartialTranscript = ""
            onError(
                SpeechRecognizer.ERROR_CLIENT,
                e.localizedMessage ?: if (language == AegisLanguage.BN) {
                    "মাইক্রোফোন চালু করা যায়নি।"
                } else {
                    "Unable to start microphone."
                },
            )
        }
    }

    private fun armIdleWatchdog(
        sessionId: Long,
        language: AegisLanguage,
        onFinalResult: (String) -> Unit,
        onError: (Int, String) -> Unit,
    ) {
        idleWatchdog?.let { mainHandler.removeCallbacks(it) }
        val guard = Runnable {
            if (sessionId != recognitionSessionId) return@Runnable
            val recovered = bestPartialTranscript.ifBlank { _partialTranscript.value }.trim()
            clearRecognitionWatchdogs()
            _listening.value = false
            _amplitude.value = 0f
            _partialTranscript.value = ""
            bestPartialTranscript = ""
            runCatching { speechRecognizer?.cancel() }
            if (recovered.isNotEmpty()) {
                onFinalResult(recovered)
            } else if (!stoppedManually) {
                onError(
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                    if (language == AegisLanguage.BN) {
                        "কোনো কথা শোনা যায়নি।"
                    } else {
                        "Listening timed out silently."
                    },
                )
            }
        }
        idleWatchdog = guard
        mainHandler.postDelayed(guard, 20_000L)
    }

    private fun clearRecognitionWatchdogs() {
        readyWatchdog?.let { mainHandler.removeCallbacks(it) }
        resultWatchdog?.let { mainHandler.removeCallbacks(it) }
        idleWatchdog?.let { mainHandler.removeCallbacks(it) }
        readyWatchdog = null
        resultWatchdog = null
        idleWatchdog = null
    }

    fun stopListening() {
        stoppedManually = true
        mainHandler.post {
            val capturedSession = recognitionSessionId
            runCatching { speechRecognizer?.stopListening() }
            _listening.value = false
            _amplitude.value = 0f
            // Wait up to 1.8s for Android's onResults; if it stalls, recover best partial cleanly.
            mainHandler.postDelayed({
                if (capturedSession != recognitionSessionId) return@postDelayed
                val recovered = bestPartialTranscript.ifBlank { _partialTranscript.value }.trim()
                clearRecognitionWatchdogs()
                _partialTranscript.value = ""
                bestPartialTranscript = ""
                val callback = activeFinalCallback
                activeFinalCallback = null
                activeErrorCallback = null
                if (recovered.isNotEmpty()) {
                    recognitionSessionId++
                    runCatching { speechRecognizer?.cancel() }
                    callback?.invoke(recovered)
                }
            }, 1_800L)
        }
    }

    fun cancelListening() {
        stoppedManually = true
        recognitionSessionId++
        mainHandler.post {
            pendingRecreateStart?.let { mainHandler.removeCallbacks(it) }
            pendingRecreateStart = null
            clearRecognitionWatchdogs()
            activeFinalCallback = null
            activeErrorCallback = null
            runCatching { speechRecognizer?.cancel() }
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            needsRecognizerRebuild = false
            _listening.value = false
            _amplitude.value = 0f
            _partialTranscript.value = ""
            bestPartialTranscript = ""
        }
    }

    suspend fun playSynthesizedAudio(
        speech: SynthesizedSpeech,
        speechRate: Float,
        messageId: String?,
    ) = withContext(Dispatchers.IO) {
        releaseActiveAudioTrack()
        pendingTtsRequest = null
        runCatching { textToSpeech?.stop() }

        val pcm = parseAudioPayload(speech.bytes, speech.mimeType)
        require(pcm.length > 0) { "Generated audio payload was empty." }

        val channelMask = if (pcm.channelCount >= 2) {
            AudioFormat.CHANNEL_OUT_STEREO
        } else {
            AudioFormat.CHANNEL_OUT_MONO
        }
        val encoding = if (pcm.bitsPerSample == 8) {
            AudioFormat.ENCODING_PCM_8BIT
        } else {
            AudioFormat.ENCODING_PCM_16BIT
        }
        val bytesPerFrame = (pcm.channelCount.coerceAtLeast(1)) * (if (encoding == AudioFormat.ENCODING_PCM_8BIT) 1 else 2)
        val safeRate = pcm.sampleRate.coerceIn(8_000, 48_000)
        val minBuffer = AudioTrack.getMinBufferSize(safeRate, channelMask, encoding).coerceAtLeast(4096)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    AudioAttributes.USAGE_ASSISTANT
                } else {
                    AudioAttributes.USAGE_MEDIA
                },
            )
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(audioAttributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(safeRate)
                    .setChannelMask(channelMask)
                    .setEncoding(encoding)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuffer * 2)
            .build()

        synchronized(trackLock) {
            activeAudioTrack = track
        }

        requestSpeechAudioFocus(audioAttributes)

        val clampedSpeed = speechRate.coerceIn(0.75f, 1.35f)
        runCatching {
            track.playbackParams = track.playbackParams.setSpeed(clampedSpeed)
        }

        _synthesizing.value = false
        _speakingMessageId.value = messageId
        _speaking.value = true

        try {
            track.play()
            val rawChunkSize = (safeRate * bytesPerFrame) / 25 // ~40ms slices for silky orb modulation
            val chunkSize = (rawChunkSize - (rawChunkSize % bytesPerFrame)).coerceAtLeast(bytesPerFrame * 64)
            var cursor = pcm.offset
            val end = pcm.offset + pcm.length

            while (cursor < end && currentCoroutineContext().isActive) {
                val toWrite = min(chunkSize, end - cursor)
                if (encoding == AudioFormat.ENCODING_PCM_16BIT) {
                    _amplitude.value = computePcm16Amplitude(pcm.source, cursor, toWrite)
                } else {
                    _amplitude.value = 0.42f
                }
                val written = track.write(pcm.source, cursor, toWrite, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) break
                cursor += written
            }

            // Allow hardware buffer to drain cleanly so the closing syllable is never clipped.
            val totalFrames = (cursor - pcm.offset) / bytesPerFrame
            val maxDrainMs = ((minBuffer * 2L * 1000L) / (safeRate * bytesPerFrame * clampedSpeed)).toLong()
                .coerceIn(180L, 1_500L)
            val deadline = System.currentTimeMillis() + maxDrainMs
            while (currentCoroutineContext().isActive &&
                track.playbackHeadPosition < totalFrames &&
                System.currentTimeMillis() < deadline
            ) {
                _amplitude.value = (_amplitude.value * 0.82f).coerceAtLeast(0.08f)
                delay(30L)
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            synchronized(trackLock) {
                if (activeAudioTrack === track) {
                    activeAudioTrack = null
                }
            }
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.stop()
            }
            runCatching { track.release() }
            abandonSpeechAudioFocus()
            lastSpeechEndedAtMs = System.currentTimeMillis()
            _amplitude.value = 0f
            if (_speakingMessageId.value == messageId) {
                _speaking.value = false
                _speakingMessageId.value = null
            }
        }
    }

    fun speakOfflineFallback(
        text: String,
        language: AegisLanguage,
        speechRate: Float = 0.98f,
        voiceProfile: VoiceProfile = VoiceProfile.AOEDE,
        messageId: String? = null,
    ): Boolean {
        val cleaned = ActionDirectiveParser.cleanForSpeech(text)
        if (cleaned.isBlank()) return false
        val tts = textToSpeech ?: return false
        if (ttsInitFailed) return false
        if (!ttsReady) {
            pendingTtsRequest = PendingTtsRequest(
                text = cleaned,
                language = language,
                speechRate = speechRate,
                voiceProfile = voiceProfile,
                messageId = messageId,
            )
            _synthesizing.value = false
            _speakingMessageId.value = messageId
            _speaking.value = true
            return true
        }

        pendingTtsRequest = null
        releaseActiveAudioTrack()
        _synthesizing.value = false

        val containsBengali = cleaned.any { it in '\u0980'..'\u09FF' }
        val targetLocale = if (containsBengali || (language == AegisLanguage.BN && cleaned.none { it in 'a'..'z' })) {
            Locale.forLanguageTag("bn-BD")
        } else {
            Locale.US
        }

        val (preferredVoice, confirmedFemale) = selectWarmFeminineVoice(tts, targetLocale)
        if (preferredVoice != null) {
            runCatching { tts.voice = preferredVoice }
            preferredVoice.locale?.let { runCatching { tts.setLanguage(it) } }
        } else {
            val langStatus = tts.setLanguage(targetLocale)
            if (langStatus == TextToSpeech.LANG_MISSING_DATA || langStatus == TextToSpeech.LANG_NOT_SUPPORTED) {
                if (targetLocale.language == "bn") {
                    val indiaBn = tts.setLanguage(Locale.forLanguageTag("bn-IN"))
                    if (indiaBn == TextToSpeech.LANG_MISSING_DATA || indiaBn == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts.setLanguage(Locale.US)
                    }
                }
            }
        }

        val gentleRate = (speechRate * 0.96f).coerceIn(0.75f, 1.32f)
        val femininePitch = if (confirmedFemale) {
            voiceProfile.fallbackPitch.coerceIn(1.10f, 1.24f)
        } else {
            // Soft feminine lift when device TTS does not expose a tagged female voice.
            (voiceProfile.fallbackPitch + 0.14f).coerceIn(1.24f, 1.34f)
        }
        tts.setSpeechRate(gentleRate)
        tts.setPitch(femininePitch)
        requestSpeechAudioFocus(
            AudioAttributes.Builder()
                .setUsage(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        AudioAttributes.USAGE_ASSISTANT
                    } else {
                        AudioAttributes.USAGE_MEDIA
                    },
                )
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        _speakingMessageId.value = messageId
        _speaking.value = true
        _amplitude.value = 0.36f
        val status = tts.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, messageId ?: UUID.randomUUID().toString())
        if (status == TextToSpeech.ERROR) {
            lastSpeechEndedAtMs = System.currentTimeMillis()
            _speaking.value = false
            _speakingMessageId.value = null
            _amplitude.value = 0f
            abandonSpeechAudioFocus()
            return false
        }
        return true
    }

    fun stopSpeaking() {
        pendingTtsRequest = null
        releaseActiveAudioTrack()
        runCatching { textToSpeech?.stop() }
        abandonSpeechAudioFocus()
        if (_speaking.value) {
            lastSpeechEndedAtMs = System.currentTimeMillis()
        }
        _synthesizing.value = false
        _speaking.value = false
        _speakingMessageId.value = null
        _amplitude.value = 0f
    }

    fun release() {
        stoppedManually = true
        recognitionSessionId++
        stopSpeaking()
        mainHandler.post {
            pendingRecreateStart?.let { mainHandler.removeCallbacks(it) }
            pendingRecreateStart = null
            clearRecognitionWatchdogs()
            activeFinalCallback = null
            activeErrorCallback = null
            runCatching { speechRecognizer?.cancel() }
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
        runCatching { textToSpeech?.shutdown() }
        textToSpeech = null
    }

    @Suppress("DEPRECATION")
    private fun requestSpeechAudioFocus(attributes: AudioAttributes) {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setAcceptsDelayedFocusGain(false)
                .setWillPauseWhenDucked(false)
                .build()
            activeFocusRequest = req
            runCatching { am.requestAudioFocus(req) }
        } else {
            runCatching {
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun abandonSpeechAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activeFocusRequest?.let { req ->
                runCatching { am.abandonAudioFocusRequest(req) }
                activeFocusRequest = null
            }
        } else {
            runCatching { am.abandonAudioFocus(null) }
        }
    }

    private fun releaseActiveAudioTrack() {
        val track = synchronized(trackLock) {
            val current = activeAudioTrack
            activeAudioTrack = null
            current
        } ?: return
        runCatching {
            track.pause()
            track.flush()
            track.stop()
        }
        runCatching { track.release() }
    }

    private fun selectWarmFeminineVoice(tts: TextToSpeech, targetLocale: Locale): Pair<Voice?, Boolean> {
        val voices = runCatching { tts.voices }.getOrNull().orEmpty()
        val sameLang = voices.filter { voice ->
            voice.locale?.language.equals(targetLocale.language, ignoreCase = true)
        }
        if (sameLang.isEmpty()) return null to false

        val scored = sameLang.map { voice ->
            val rawName = voice.name.lowercase(Locale.ROOT)
            val featureStr = runCatching { voice.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty() }
                .getOrDefault("")
            val combined = "$rawName $featureStr"
            // Remove "female"/"woman" before scanning male tokens so "female" never matches "male".
            val sanitizedForMaleCheck = combined.replace("female", " ").replace("woman", " ")

            val isFemale = PREFERRED_FEMALE_VOICE_TOKENS.any { it in combined }
            val isMale = EXCLUDED_MALE_VOICE_TOKENS.any { token ->
                Regex("(^|[^a-z])${Regex.escape(token)}([^a-z]|$)").containsMatchIn(sanitizedForMaleCheck)
            }

            var score = voice.quality
            if (!voice.isNetworkConnectionRequired) score += 60
            if (voice.locale?.country.equals(targetLocale.country, ignoreCase = true)) score += 25
            if (isFemale) score += 900
            if (isMale) score -= 2_000
            Triple(voice, score, isFemale)
        }
        val best = scored.maxByOrNull { it.second } ?: return null to false
        return best.first to best.third
    }

    private fun parseAudioPayload(bytes: ByteArray, mimeType: String): DecodedPcm {
        val isRiffWave = bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()

        if (isRiffWave) {
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            var sampleRate = 24_000
            var channels = 1
            var bitsPerSample = 16
            var offset = 12
            while (offset + 8 <= bytes.size) {
                val id = String(bytes, offset, 4, Charsets.US_ASCII)
                val sizeLong = buf.getInt(offset + 4).toLong() and 0xFFFFFFFFL
                val payloadStart = offset + 8
                if (id == "fmt " && payloadStart + 16 <= bytes.size) {
                    channels = (buf.getShort(payloadStart + 2).toInt() and 0xFFFF).coerceIn(1, 2)
                    sampleRate = buf.getInt(payloadStart + 4).coerceIn(8_000, 48_000)
                    bitsPerSample = (buf.getShort(payloadStart + 14).toInt() and 0xFFFF).let {
                        if (it == 8) 8 else 16
                    }
                } else if (id == "data" && payloadStart <= bytes.size) {
                    val safeLen = min(sizeLong, (bytes.size - payloadStart).toLong()).toInt().coerceAtLeast(0)
                    return DecodedPcm(bytes, payloadStart, safeLen, sampleRate, channels, bitsPerSample)
                }
                if (sizeLong > bytes.size.toLong()) break
                val paddedSize = sizeLong.toInt() + (sizeLong.toInt() and 1)
                if (paddedSize < 0) break
                offset = payloadStart + paddedSize
            }
        }

        val parsedRate = SAMPLE_RATE_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24_000
        val parsedChannels = CHANNELS_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
        return DecodedPcm(
            source = bytes,
            offset = 0,
            length = bytes.size,
            sampleRate = parsedRate.coerceIn(8_000, 48_000),
            channelCount = parsedChannels.coerceIn(1, 2),
            bitsPerSample = 16,
        )
    }

    private fun computePcm16Amplitude(data: ByteArray, offset: Int, length: Int): Float {
        var sumSquares = 0.0
        var count = 0
        var i = offset
        val limit = offset + length - 1
        while (i < limit) {
            val sample = (data[i].toInt() and 0xFF) or (data[i + 1].toInt() shl 8)
            val norm = sample.toShort().toDouble() / 32768.0
            sumSquares += norm * norm
            count++
            i += 2
        }
        if (count == 0) return 0.12f
        val rms = sqrt(sumSquares / count).toFloat()
        return (rms * 4.4f).coerceIn(0.12f, 1f)
    }
}
