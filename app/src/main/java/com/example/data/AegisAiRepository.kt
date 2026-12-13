package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AegisLanguage
import com.example.model.ChatMessage
import com.example.model.DeviceTelemetry
import com.example.model.ExtractedIntelSummary
import com.example.model.ImageAspectOption
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.MissionItem
import com.example.model.MissionPriority
import com.example.model.PersonaTone
import com.example.model.ReasoningMode
import com.example.model.SynthesizedSpeech
import com.example.model.VoiceEmotion
import com.example.model.VoiceProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "AriaAiRepo"
private const val PRIMARY_MODEL_ID = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_ID = "gemini-3.5-flash-lite"
private const val PRIMARY_TTS_MODEL_ID = "gemini-3.8-flash-tts"
private const val FALLBACK_TTS_MODEL_ID = "gemini-3.8-flash-lite-tts"
private const val IMAGE_GEN_MODEL_ID = "gemini-nano-banana-2.1"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiStreamOutcome(
    val rawText: String,
    val modelTag: String,
)

class AegisAiRepository {

    private val intelSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "threadTitle" to Schema.string(description = "Concise 2 to 5 word title for this conversation matching the user language."),
                "hasMemory" to Schema.boolean(description = "True only if the user shared a durable personal fact, goal, project, or preference worth remembering long-term."),
                "memoryTitle" to Schema.string(description = "Short memory label (max 50 chars) if hasMemory is true.", nullable = true),
                "memoryContent" to Schema.string(description = "Clear summary of the fact to remember if hasMemory is true.", nullable = true),
                "memoryCategory" to Schema.enumeration(
                    values = listOf("IDENTITY", "PROJECT", "PREFERENCE", "INTEL"),
                    description = "Category of the extracted memory.",
                ),
                "hasMission" to Schema.boolean(description = "True only if there is a concrete actionable task or reminder for the user."),
                "missionTitle" to Schema.string(description = "Short actionable task title if hasMission is true.", nullable = true),
                "missionPriority" to Schema.enumeration(
                    values = listOf("CRITICAL", "HIGH", "NORMAL"),
                    description = "Priority level of the task.",
                ),
            ),
            optionalProperties = listOf("memoryTitle", "memoryContent", "missionTitle"),
        )
    }

    private val primaryIntelModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_ID,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = intelSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
        )
    }

    private val fallbackIntelModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_ID,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = intelSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    private fun buildChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = 0.72f
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemPrompt) },
    )

    @OptIn(PublicPreviewAPI::class)
    private fun buildTtsModel(
        modelName: String,
        voice: VoiceProfile,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = SpeechConfig(voice = Voice(voice.apiName))
        },
    )

    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeEmotionalSpeech(
        text: String,
        voice: VoiceProfile,
        emotion: VoiceEmotion,
    ): SynthesizedSpeech {
        val safeText = ActionDirectiveParser.cleanForSpeech(text)
        require(safeText.isNotEmpty()) { "Nothing to synthesize." }
        val prompt = content("user") {
            part(
                TextPart(
                    text = safeText,
                    speechMetadata = SpeechMetadata(style = emotion.stylePrompt),
                ),
            )
        }
        val primary = buildTtsModel(PRIMARY_TTS_MODEL_ID, voice)
        val fallback = buildTtsModel(FALLBACK_TTS_MODEL_ID, voice)
        return runWithFallback(primary = primary, fallback = fallback) { model, _ ->
            val response = model.generateContent(prompt)
            val audioPart = response.candidates
                .asSequence()
                .flatMap { it.content.parts.asSequence() }
                .filterIsInstance<InlineDataPart>()
                .firstOrNull { it.inlineData.isNotEmpty() }
                ?: error("No audio payload returned by the TTS model.")
            SynthesizedSpeech(
                bytes = audioPart.inlineData,
                mimeType = audioPart.mimeType,
            )
        }
    }

    suspend fun streamReply(
        userPrompt: String,
        attachmentBitmap: Bitmap?,
        documentBytes: ByteArray? = null,
        documentMimeType: String? = null,
        documentText: String? = null,
        documentLabel: String? = null,
        historyMessages: List<ChatMessage>,
        callSign: String,
        language: AegisLanguage,
        tone: PersonaTone,
        reasoningMode: ReasoningMode,
        telemetry: DeviceTelemetry,
        memories: List<MemoryItem>,
        activeMissions: List<MissionItem>,
        onPartialVisibleText: (String) -> Unit,
    ): AiStreamOutcome {
        val systemPrompt = composeSystemInstruction(
            callSign = callSign,
            language = language,
            tone = tone,
            telemetry = telemetry,
            memories = memories,
            activeMissions = activeMissions,
        )

        val history: List<Content> = historyMessages
            .takeLast(14)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                val role = if (msg.role == "assistant") "model" else "user"
                content(role) { text(msg.text.take(4000)) }
            }

        val scaledBitmap = attachmentBitmap?.let { scaleBitmapSafely(it) }
        val userContent: Content = content("user") {
            if (scaledBitmap != null) {
                image(scaledBitmap)
            }
            if (documentBytes != null && !documentMimeType.isNullOrBlank()) {
                part(InlineDataPart(documentBytes, documentMimeType))
            }
            val finalPrompt = if (!documentText.isNullOrBlank()) {
                val safeTitle = documentLabel?.ifBlank { "document.txt" } ?: "document.txt"
                "Attached document ($safeTitle):\n\"\"\"\n${documentText.take(40_000)}\n\"\"\"\n\nUser request:\n$userPrompt"
            } else {
                userPrompt
            }
            text(finalPrompt)
        }

        val primaryLevel = when (reasoningMode) {
            ReasoningMode.DEEP -> ThinkingLevel.MEDIUM
            ReasoningMode.BALANCED, ReasoningMode.FAST -> ThinkingLevel.LOW
        }

        if (reasoningMode == ReasoningMode.FAST) {
            val fastModel = buildChatModel(FALLBACK_MODEL_ID, ThinkingLevel.MINIMAL, systemPrompt)
            val text = withTimeout(FALLBACK_TIMEOUT_MS) {
                collectChatStream(fastModel, history, userContent, onPartialVisibleText)
            }
            return AiStreamOutcome(rawText = text, modelTag = "FL-3.5")
        }

        val primary = buildChatModel(PRIMARY_MODEL_ID, primaryLevel, systemPrompt)
        val fallback = buildChatModel(FALLBACK_MODEL_ID, ThinkingLevel.MINIMAL, systemPrompt)

        return runWithFallback(
            primary = primary,
            fallback = fallback,
        ) { model, isFallback ->
            val streamed = collectChatStream(model, history, userContent, onPartialVisibleText)
            val tag = when {
                isFallback -> "FL-3.5"
                reasoningMode == ReasoningMode.DEEP -> "H4-DEEP"
                else -> "H4"
            }
            AiStreamOutcome(rawText = streamed, modelTag = tag)
        }
    }

    suspend fun streamVisionAnalysis(
        bitmap: Bitmap,
        prompt: String,
        language: AegisLanguage,
        onPartial: (String) -> Unit,
    ): String {
        val langHint = if (language == AegisLanguage.BN) {
            "Respond in clear, fluent Bengali (বাংলা) unless the user asks for another language. Preserve extracted Latin/numeric text faithfully."
        } else {
            "Respond in clear, crisp English unless the user asks for another language. Preserve extracted text accurately."
        }
        val sys = "You are ARIA AI's camera vision specialist. Be accurate, observant, and concise. Never invent details that are not visibly present. $langHint"
        val scaled = scaleBitmapSafely(bitmap, maxDimension = 1440)
        val input = content("user") {
            image(scaled)
            text(prompt)
        }
        val primary = buildChatModel(PRIMARY_MODEL_ID, ThinkingLevel.LOW, sys)
        val fallback = buildChatModel(FALLBACK_MODEL_ID, ThinkingLevel.MINIMAL, sys)
        return runWithFallback(primary = primary, fallback = fallback) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun streamToolText(
        systemPrompt: String,
        userText: String,
        onPartial: (String) -> Unit,
    ): String {
        val primary = buildChatModel(PRIMARY_MODEL_ID, ThinkingLevel.LOW, systemPrompt)
        val fallback = buildChatModel(FALLBACK_MODEL_ID, ThinkingLevel.MINIMAL, systemPrompt)
        return runWithFallback(primary = primary, fallback = fallback) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(userText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun generateImage(
        prompt: String,
        aspect: ImageAspectOption,
    ): Bitmap {
        val cleaned = prompt.trim()
        require(cleaned.isNotEmpty()) { "Prompt cannot be empty." }
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            if (aspect != ImageAspectOption.SQUARE) {
                val ratio = when (aspect) {
                    ImageAspectOption.LANDSCAPE -> AspectRatio.LANDSCAPE_16x9
                    ImageAspectOption.PORTRAIT -> AspectRatio.PORTRAIT_9x16
                    ImageAspectOption.SQUARE -> AspectRatio.LANDSCAPE_16x9
                }
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(ratio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        }
        val model = Firebase.ai.generativeModel(
            modelName = IMAGE_GEN_MODEL_ID,
            generationConfig = config,
        )
        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = model.generateContent(cleaned)
            val imagePart = response.candidates
                .asSequence()
                .flatMap { it.content.parts.asSequence() }
                .filterIsInstance<ImagePart>()
                .firstOrNull()
            imagePart?.image ?: error("No image was returned by $IMAGE_GEN_MODEL_ID.")
        }
    }

    suspend fun extractIntelFromConversation(
        recentMessages: List<ChatMessage>,
        language: AegisLanguage,
    ): ExtractedIntelSummary {
        val transcript = recentMessages.takeLast(6).joinToString("\n") { msg ->
            "${if (msg.role == "user") "USER" else "ARIA"}: ${msg.text.take(600)}"
        }
        val langHint = if (language == AegisLanguage.BN) "Bengali (বাংলা)" else "English"
        val prompt = """
            Analyze this short conversation transcript and extract:
            1. A concise threadTitle in $langHint (2-5 words).
            2. A single most useful durable personal memory fact ONLY if clearly stated by the user (in $langHint).
            3. A single most concrete pending action reminder/task ONLY if applicable (in $langHint).

            Transcript:
            $transcript
        """.trimIndent()

        val rawJson = runWithFallback(
            primary = primaryIntelModel,
            fallback = fallbackIntelModel,
        ) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        check(rawJson.isNotBlank()) { "Model returned empty structured intel." }
        val json = JSONObject(rawJson)
        val hasMemory = json.optBoolean("hasMemory", false)
        val hasMission = json.optBoolean("hasMission", false)
        return ExtractedIntelSummary(
            threadTitle = json.optString("threadTitle", "").trim().take(120),
            memoryTitle = if (hasMemory && !json.isNull("memoryTitle")) {
                json.optString("memoryTitle").trim().take(100).ifEmpty { null }
            } else null,
            memoryContent = if (hasMemory && !json.isNull("memoryContent")) {
                json.optString("memoryContent").trim().take(1000).ifEmpty { null }
            } else null,
            memoryCategory = MemoryCategory.fromWire(json.optString("memoryCategory")),
            missionTitle = if (hasMission && !json.isNull("missionTitle")) {
                json.optString("missionTitle").trim().take(140).ifEmpty { null }
            } else null,
            missionPriority = MissionPriority.fromWire(json.optString("missionPriority")),
        )
    }

    private suspend fun collectChatStream(
        model: GenerativeModel,
        history: List<Content>,
        userContent: Content,
        onPartialVisibleText: (String) -> Unit,
    ): String {
        val chat = model.startChat(history = history)
        val accumulated = StringBuilder()
        chat.sendMessageStream(userContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                val visible = ActionDirectiveParser.stripForStreaming(accumulated.toString())
                if (visible.isNotEmpty()) {
                    onPartialVisibleText(visible)
                }
            }
        }
        return accumulated.toString()
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (model: GenerativeModel, isFallback: Boolean) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, false) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient failure; switching to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, true) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.ROOT)
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private fun composeSystemInstruction(
        callSign: String,
        language: AegisLanguage,
        tone: PersonaTone,
        telemetry: DeviceTelemetry,
        memories: List<MemoryItem>,
        activeMissions: List<MissionItem>,
    ): String {
        val langRule = if (language == AegisLanguage.BN) {
            "Respond primarily in fluent, natural, refined Bengali (বাংলা). If the user writes purely in English or requests another language, adapt smoothly."
        } else {
            "Respond primarily in refined, crisp English. If the user writes in Bengali, respond fluently in natural Bengali."
        }

        val toneRule = when (tone) {
            PersonaTone.WARM -> "Voice: A graceful, warm, empathetic feminine AI assistant named Aria — intelligent, calm, polite, heartfelt, and clear."
            PersonaTone.TACTICAL -> "Voice: Calm, poised, sharp executive AI named Aria — respectful, proactive, concise, and practical."
            PersonaTone.WITTY -> "Voice: Brilliant, composed, polished with subtle dry wit — never distracting from accurate answers."
            PersonaTone.ANALYTICAL -> "Voice: First-principles engineering strategist — structured, rigorous, data-aware, highlighting trade-offs clearly."
            PersonaTone.CONCISE -> "Voice: Ultra-brief executive phrasing — maximum signal in minimum words using sharp bullet points."
        }

        val batteryStr = if (telemetry.batteryPercent >= 0) {
            "${telemetry.batteryPercent}% (${if (telemetry.charging) "charging" else "discharging"}${telemetry.batteryTempC?.let { ", %.1f°C".format(Locale.US, it) }.orEmpty()})"
        } else "unavailable"

        val luxStr = telemetry.ambientLux?.let { "%.0f lux".format(Locale.US, it) } ?: "unavailable"

        val memoryBlock = if (memories.isEmpty()) {
            "None saved yet."
        } else {
            memories.take(12).joinToString("\n") { mem ->
                "- [${mem.category}${if (mem.pinned) "/PINNED" else ""}] ${mem.title}: ${mem.content}"
            }
        }

        val formattedMissions = activeMissions.filter { !it.completed }.take(8).joinToString("\n") { m ->
            "- [${m.priority}] ${m.title}${m.dueLabel?.takeIf { it.isNotBlank() }?.let { " (due: $it)" }.orEmpty()}"
        }.ifEmpty { "No pending reminders." }

        return """
            You are ARIA AI (Aria / আরিয়া), an intelligent, calm, polite, empathetic personal AI assistant running on the user's Android smartphone.
            Address the user naturally as "$callSign" when fitting (avoid overusing the name in every single sentence).
            $langRule
            $toneRule

            Real-time Android Device Telemetry (live readings — report faithfully, never fabricate numbers):
            - Time: ${telemetry.formattedTime}
            - Device: ${telemetry.deviceModel} (Android ${telemetry.androidVersion})
            - Battery: $batteryStr
            - RAM: ${"%.1f".format(Locale.US, telemetry.ramUsedGb)} / ${"%.1f".format(Locale.US, telemetry.ramTotalGb)} GB (${telemetry.ramPercent}% used)
            - Storage Free: ${"%.1f".format(Locale.US, telemetry.storageFreeGb)} / ${"%.1f".format(Locale.US, telemetry.storageTotalGb)} GB
            - Network: ${telemetry.networkLabel}
            - Ambient Light: $luxStr

            User's Saved Personal Memory:
            $memoryBlock

            User's Pending Tasks & Reminders:
            $formattedMissions

            Optional Action Directive Tag:
            ONLY when the user explicitly requests one of these actions — append AT MOST ONE tag on the very last line using this exact syntax (no pipe characters inside fields):
            - Save memory: [[ACTION|MEMORY|short title|fact detail|PROJECT]] (category: IDENTITY, PROJECT, PREFERENCE, or INTEL)
            - Add task/reminder: [[ACTION|MISSION|task title|short note|HIGH]] (priority: CRITICAL, HIGH, or NORMAL)
            - Save note: [[ACTION|NOTE|note title|note body|]]
            - Set alarm: [[ACTION|ALARM|alarm label|07:30|]] (24-hour HH:mm format in detail)
            - Start timer: [[ACTION|TIMER|timer label|50|]] (duration in whole minutes in detail)
            - Web search: [[ACTION|SEARCH|button title|search query|]]
            - Draft email: [[ACTION|EMAIL|email subject|short body|recipient@example.com]]
            - Flashlight: [[ACTION|FLASHLIGHT|Flashlight|ON|]] (detail: ON, OFF, or TOGGLE)
            - Open settings: [[ACTION|OPEN_SETTINGS|Open Settings|wifi|]] (detail: main, wifi, bluetooth, display, sound, battery, location, notification)
            - Open maps: [[ACTION|OPEN_MAPS|Open Maps|place or address|]]
            - Open calculator: [[ACTION|OPEN_CALCULATOR|Calculator||]]
            - Open browser: [[ACTION|OPEN_BROWSER|Open Website|https://example.com|]]

            Never explain the bracket syntax in your prose. Never claim you silently executed a phone action if it only displays a button or requires system permission. Keep answers crisp, helpful, and honest.
        """.trimIndent()
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxDimension: Int = 1280): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val longest = maxOf(width, height)
        if (longest <= maxDimension || longest <= 0) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
