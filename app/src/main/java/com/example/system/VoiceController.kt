package com.example.system

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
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
    "female", "woman", "ban", "bna", "bnf", "bnx", "sfg", "tpf", "iob", "iof", "tpc", "sfb", "sfc",
)
private val EXCLUDED_MALE_VOICE_TOKENS = listOf(
    "male", "man", "bnc", "bnd", "bnm", "iol", "iom", "tpd", "sfd", "sfe",
)

private data class DecodedPcm(
    val source: ByteArray,
    val offset: Int,
    val length: Int,
    val sampleRate: Int,
    val channelCount: Int,
    val bitsPerSample: Int,
)

class VoiceController(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val trackLock = Any()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var activeAudioTrack: AudioTrack? = null
    private var ttsReady = false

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
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _synthesizing.value = false
                        _speaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _speaking.value = false
                        _speakingMessageId.value = null
                        _amplitude.value = 0f
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _speaking.value = false
                        _speakingMessageId.value = null
                        _amplitude.value = 0f
                    }
                })
            }
        }
    }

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
        onError: (String) -> Unit,
    ) {
        mainHandler.post {
            stopSpeaking()
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                onError(
                    if (language == AegisLanguage.BN) {
                        "এই ডিভাইসে ভয়েস রেকগনিশন সার্ভিস উপলব্ধ নয়।"
                    } else {
                        "Voice recognition service is unavailable on this device."
                    },
                )
                return@post
            }

            try {
                speechRecognizer?.destroy()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
                speechRecognizer = recognizer
                _partialTranscript.value = ""
                _amplitude.value = 0.1f
                _listening.value = true

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _listening.value = true
                    }

                    override fun onBeginningOfSpeech() = Unit

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                        _amplitude.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        _amplitude.value = 0f
                    }

                    override fun onError(error: Int) {
                        _listening.value = false
                        _amplitude.value = 0f
                        _partialTranscript.value = ""
                        if (error == SpeechRecognizer.ERROR_CLIENT) return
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
                        onError(msg)
                    }

                    override fun onResults(results: Bundle?) {
                        _listening.value = false
                        _amplitude.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()?.trim().orEmpty()
                        _partialTranscript.value = ""
                        if (text.isNotEmpty()) {
                            onFinalResult(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val partial = matches?.firstOrNull()?.trim().orEmpty()
                        if (partial.isNotEmpty()) {
                            _partialTranscript.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                _listening.value = false
                _amplitude.value = 0f
                onError(e.localizedMessage ?: "Unable to start microphone.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            _listening.value = false
            _amplitude.value = 0f
        }
    }

    suspend fun playSynthesizedAudio(
        speech: SynthesizedSpeech,
        speechRate: Float,
        messageId: String?,
    ) = withContext(Dispatchers.IO) {
        releaseActiveAudioTrack()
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

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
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
    ) {
        val tts = textToSpeech ?: return
        if (!ttsReady) return
        val cleaned = ActionDirectiveParser.cleanForSpeech(text)
        if (cleaned.isBlank()) return

        releaseActiveAudioTrack()
        _synthesizing.value = false

        val containsBengali = cleaned.any { it in '\u0980'..'\u09FF' }
        val targetLocale = if (containsBengali || (language == AegisLanguage.BN && cleaned.none { it in 'a'..'z' })) {
            Locale.forLanguageTag("bn-BD")
        } else {
            Locale.US
        }

        val langStatus = tts.setLanguage(targetLocale)
        if (langStatus == TextToSpeech.LANG_MISSING_DATA || langStatus == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (targetLocale.language == "bn") {
                val indiaBn = tts.setLanguage(Locale.forLanguageTag("bn-IN"))
                if (indiaBn == TextToSpeech.LANG_MISSING_DATA || indiaBn == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.US)
                }
            }
        }

        selectWarmFeminineVoice(tts, targetLocale)?.let { preferred ->
            runCatching { tts.voice = preferred }
        }
        tts.setSpeechRate(speechRate.coerceIn(0.75f, 1.35f))
        tts.setPitch(voiceProfile.fallbackPitch)
        _speakingMessageId.value = messageId
        _speaking.value = true
        _amplitude.value = 0.36f
        tts.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, messageId ?: UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        releaseActiveAudioTrack()
        runCatching { textToSpeech?.stop() }
        _synthesizing.value = false
        _speaking.value = false
        _speakingMessageId.value = null
        _amplitude.value = 0f
    }

    fun release() {
        stopSpeaking()
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
        runCatching { textToSpeech?.shutdown() }
        textToSpeech = null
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

    private fun selectWarmFeminineVoice(tts: TextToSpeech, targetLocale: Locale): Voice? {
        val voices = runCatching { tts.voices }.getOrNull().orEmpty()
        val sameLang = voices.filter { voice ->
            !voice.isNetworkConnectionRequired &&
                voice.locale?.language.equals(targetLocale.language, ignoreCase = true)
        }
        if (sameLang.isEmpty()) return null
        return sameLang.maxByOrNull { voice ->
            val name = voice.name.lowercase(Locale.ROOT)
            var score = voice.quality
            if (voice.locale?.country.equals(targetLocale.country, ignoreCase = true)) score += 120
            if (PREFERRED_FEMALE_VOICE_TOKENS.any { it in name }) score += 350
            if (EXCLUDED_MALE_VOICE_TOKENS.any { token ->
                    name.contains("-$token") || name.contains("_$token") || name.endsWith(token)
                }
            ) {
                score -= 400
            }
            score
        }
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
