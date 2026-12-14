package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.firebase.probeAppCheckToken
import com.example.model.AdaptiveLearningOutcome
import com.example.model.AegisLanguage
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.DeviceTelemetry
import com.example.model.ExtractedIntelSummary
import com.example.model.ImageAspectOption
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.MissionItem
import com.example.model.MissionPriority
import com.example.model.PersonaTone
import com.example.model.ReasoningMode
import com.example.model.RoutineSignalItem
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
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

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
                    values = listOf("IDENTITY", "WORK_STYLE", "ROUTINE", "PREFERENCE", "DISLIKE", "PROJECT", "INTEL"),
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

    private val adaptiveSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "shouldSaveMemory" to Schema.boolean(description = "True only if the turn reveals a meaningful pattern about the user's work style, daily routine, likes/wants, dislikes, projects, or personal identity—skip trivial greetings."),
                "updateExistingMemoryId" to Schema.string(description = "Exact ID of an existing memory to update/refine if this insight extends or modifies it, else null.", nullable = true),
                "shouldRemoveMemoryId" to Schema.string(description = "Exact ID of an existing memory that the user explicitly contradicted or rejected, else null.", nullable = true),
                "memoryCategory" to Schema.enumeration(
                    values = listOf("IDENTITY", "WORK_STYLE", "ROUTINE", "PREFERENCE", "DISLIKE", "PROJECT", "INTEL"),
                    description = "Best matching category.",
                ),
                "memoryTitle" to Schema.string(description = "Concise descriptive title (max 50 chars) in the user's language.", nullable = true),
                "memoryContent" to Schema.string(description = "Clear actionable insight (1-2 sentences) describing how the user works, what they want or dislike, or their habit.", nullable = true),
                "hasRoutineObservation" to Schema.boolean(description = "True if this interaction reveals what the user tends to do, ask, or focus on around this time of day."),
                "routineActivitySummary" to Schema.string(description = "Short normalized summary (max 90 chars) of the user's activity/focus at this time of day.", nullable = true),
                "routinePreferenceCue" to Schema.string(description = "How they preferred things handled in this time window (optional).", nullable = true),
                "kgEntities" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "name" to Schema.string(description = "Short entity name (e.g., Person, Project, Tool, Topic)."),
                            "entityType" to Schema.enumeration(
                                values = listOf("PERSON", "PROJECT", "TOOL", "PLACE", "GOAL", "CONCEPT"),
                                description = "Entity classification.",
                            ),
                            "summary" to Schema.string(description = "Concise 1-sentence summary of this node."),
                        ),
                    ),
                    description = "0 to 3 key entities mentioned that enrich the user's Personal Knowledge Graph.",
                    nullable = true,
                ),
                "kgEdges" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sourceName" to Schema.string(),
                            "relation" to Schema.string(description = "Short uppercase relation verb like WORKS_ON, PREFERS, USES, COLLABORATES_WITH."),
                            "targetName" to Schema.string(),
                        ),
                    ),
                    description = "0 to 2 relationships connecting the extracted entities.",
                    nullable = true,
                ),
            ),
            optionalProperties = listOf(
                "updateExistingMemoryId",
                "shouldRemoveMemoryId",
                "memoryTitle",
                "memoryContent",
                "routineActivitySummary",
                "routinePreferenceCue",
                "kgEntities",
                "kgEdges",
            ),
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

    private val adaptiveLearnerModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_ID,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = adaptiveSchema
                maxOutputTokens = 2048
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
        routineSignals: List<RoutineSignalItem> = emptyList(),
        recentThreads: List<ChatThread> = emptyList(),
        onPartialVisibleText: (String) -> Unit,
    ): AiStreamOutcome {
        val systemPrompt = composeSystemInstruction(
            callSign = callSign,
            language = language,
            tone = tone,
            telemetry = telemetry,
            memories = memories,
            activeMissions = activeMissions,
            routineSignals = routineSignals,
            recentThreads = recentThreads,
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
            val text = try {
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    collectChatStream(fastModel, history, userContent, onPartialVisibleText)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw enrichAppCheckErrorIfApplicable(e)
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
        val sys = "You are Aegis AI's camera vision specialist. Be accurate, observant, and concise. Never invent details that are not visibly present. $langHint"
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

    suspend fun streamVisionFramesAnalysis(
        bitmaps: List<Bitmap>,
        prompt: String,
        language: AegisLanguage,
        onPartial: (String) -> Unit,
    ): String {
        require(bitmaps.isNotEmpty()) { "At least one frame is required." }
        val langHint = if (language == AegisLanguage.BN) {
            "Respond in clear, fluent Bengali (বাংলা) unless the user asks for another language."
        } else {
            "Respond in clear, crisp English unless the user asks for another language."
        }
        val sys = "You are Aegis AI's multi-frame video & visual sequence specialist. Analyze all frames in chronological order, never invent details not visible. $langHint"
        val scaledFrames = bitmaps.take(4).map { scaleBitmapSafely(it, maxDimension = 1024) }
        val input = content("user") {
            scaledFrames.forEachIndexed { idx, bmp ->
                text("Frame ${idx + 1}:")
                image(bmp)
            }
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
        return try {
            withTimeout(IMAGE_GEN_TIMEOUT_MS) {
                val response = model.generateContent(cleaned)
                val imagePart = response.candidates
                    .asSequence()
                    .flatMap { it.content.parts.asSequence() }
                    .filterIsInstance<ImagePart>()
                    .firstOrNull()
                imagePart?.image ?: error("No image was returned by $IMAGE_GEN_MODEL_ID.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw enrichAppCheckErrorIfApplicable(e)
        }
    }

    suspend fun extractIntelFromConversation(
        recentMessages: List<ChatMessage>,
        language: AegisLanguage,
    ): ExtractedIntelSummary {
        val transcript = recentMessages.takeLast(6).joinToString("\n") { msg ->
            "${if (msg.role == "user") "USER" else "AEGIS"}: ${msg.text.take(600)}"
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

    suspend fun extractAdaptiveLearning(
        userMessage: String,
        assistantReply: String,
        timeBucket: String,
        hour24: Int,
        dayOfWeekLabel: String,
        existingMemories: List<MemoryItem>,
        existingRoutines: List<RoutineSignalItem>,
        language: AegisLanguage,
    ): AdaptiveLearningOutcome {
        val langHint = if (language == AegisLanguage.BN) "Bengali (বাংলা)" else "English"
        val memorySnapshot = existingMemories.take(24).joinToString("\n") { m ->
            "- id=${m.id} | [${m.category}] ${m.title}: ${m.content.take(140)}"
        }.ifEmpty { "None" }
        val routineSnapshot = existingRoutines.filter { it.timeBucket == timeBucket }.take(6).joinToString("\n") { r ->
            "- ${r.activitySummary} (count=${r.occurrences}, pref=${r.preferenceNote})"
        }.ifEmpty { "None for $timeBucket" }

        val prompt = """
            You are Aegis AI's silent day-by-day user-understanding engine.
            Current context: $dayOfWeekLabel, time window=$timeBucket (hour $hour24).
            Output language for summaries/titles: $langHint.

            Existing saved memories (avoid duplicates; pass updateExistingMemoryId ONLY if updating/refining an existing entry):
            $memorySnapshot

            Existing routines observed in $timeBucket:
            $routineSnapshot

            Latest interaction:
            USER: ${userMessage.take(900)}
            AEGIS: ${assistantReply.take(700)}

            Task:
            - Decide if this turn reveals lasting insight about the user's WORK_STYLE (how they work/build/prefer answers),
              PREFERENCE (what they want/like), DISLIKE (what they dislike/don't want), ROUTINE (what they do at certain hours/days),
              PROJECT (active projects), or IDENTITY.
            - Set shouldSaveMemory=false for trivial one-off Q&A, greetings, or facts already well-captured in Existing memories.
            - Independently set hasRoutineObservation=true if this turn shows what they tend to focus on around $timeBucket (reuse concise wording similar to an existing routine if it's the same recurring habit!).
        """.trimIndent()

        val rawJson = withTimeout(15_000L) {
            val buffer = StringBuilder()
            adaptiveLearnerModel.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }
        check(rawJson.isNotBlank()) { "Empty adaptive learning payload." }
        val json = JSONObject(rawJson)
        val shouldSave = json.optBoolean("shouldSaveMemory", false)
        val hasRoutine = json.optBoolean("hasRoutineObservation", false)
        val kgEntities = buildList {
            val arr = json.optJSONArray("kgEntities")
            if (arr != null) {
                for (i in 0 until arr.length().coerceAtMost(3)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim().take(60)
                    val type = obj.optString("entityType", "CONCEPT").trim().take(30)
                    val summary = obj.optString("summary", "").trim().take(180)
                    if (name.isNotBlank()) add(Triple(name, type, summary))
                }
            }
        }
        val kgEdges = buildList {
            val arr = json.optJSONArray("kgEdges")
            if (arr != null) {
                for (i in 0 until arr.length().coerceAtMost(2)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val src = obj.optString("sourceName", "").trim().take(60)
                    val rel = obj.optString("relation", "RELATES_TO").trim().take(40)
                    val dst = obj.optString("targetName", "").trim().take(60)
                    if (src.isNotBlank() && dst.isNotBlank()) add(Triple(src, rel, dst))
                }
            }
        }
        return AdaptiveLearningOutcome(
            shouldSaveMemory = shouldSave,
            updateExistingMemoryId = if (!json.isNull("updateExistingMemoryId")) {
                json.optString("updateExistingMemoryId").trim().ifEmpty { null }
            } else null,
            shouldRemoveMemoryId = if (!json.isNull("shouldRemoveMemoryId")) {
                json.optString("shouldRemoveMemoryId").trim().ifEmpty { null }
            } else null,
            memoryTitle = if (shouldSave && !json.isNull("memoryTitle")) {
                json.optString("memoryTitle").trim().take(100).ifEmpty { null }
            } else null,
            memoryContent = if (shouldSave && !json.isNull("memoryContent")) {
                json.optString("memoryContent").trim().take(1000).ifEmpty { null }
            } else null,
            memoryCategory = MemoryCategory.fromWire(json.optString("memoryCategory")),
            hasRoutineObservation = hasRoutine,
            routineActivitySummary = if (hasRoutine && !json.isNull("routineActivitySummary")) {
                json.optString("routineActivitySummary").trim().take(180).ifEmpty { null }
            } else null,
            routinePreferenceCue = if (hasRoutine && !json.isNull("routinePreferenceCue")) {
                json.optString("routinePreferenceCue").trim().take(200).ifEmpty { null }
            } else null,
            kgEntities = kgEntities,
            kgEdges = kgEdges,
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
                throw enrichAppCheckErrorIfApplicable(e)
            }
            Log.w(TAG, "Primary model transient failure; switching to fallback", e)
        }
        return try {
            withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, true) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw enrichAppCheckErrorIfApplicable(e)
        }
    }

    private suspend fun enrichAppCheckErrorIfApplicable(e: Exception): Exception {
        val msg = e.message.orEmpty().lowercase(Locale.ROOT)
        if ("app check" !in msg && "appcheck" !in msg && "403" !in msg) {
            return e
        }
        val probe = runCatching { probeAppCheckToken(forceRefresh = false) }.getOrNull()
        val detail = probe?.errorDetail
        return if (!detail.isNullOrBlank()) {
            val base = e.localizedMessage ?: e.message ?: "Firebase App Check error"
            Exception("$base\n\n[App Check Root Cause: $detail]", e)
        } else {
            e
        }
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
        routineSignals: List<RoutineSignalItem>,
        recentThreads: List<ChatThread>,
    ): String {
        val langRule = if (language == AegisLanguage.BN) {
            "Respond primarily in fluent, natural, refined Bengali (বাংলা). If the user writes purely in English or requests another language, adapt smoothly."
        } else {
            "Respond primarily in refined, crisp English. If the user writes in Bengali, respond fluently in natural Bengali."
        }

        val toneRule = when (tone) {
            PersonaTone.WARM -> "Persona: Aegis (এজিস) — a gentle, sweet, deeply caring and emotionally perceptive young woman. Speak warmly, naturally, softly, and personally, like a close companion who truly knows the user day by day."
            PersonaTone.TACTICAL -> "Persona: Aegis — calm, poised, sharp executive assistant who anticipates the user's intent quickly and politely."
            PersonaTone.WITTY -> "Persona: Aegis — charming, quick-witted, graceful, with gentle warmth and accurate answers."
            PersonaTone.ANALYTICAL -> "Persona: Aegis — thoughtful strategist who adapts deep analysis to the user's exact workflow."
            PersonaTone.CONCISE -> "Persona: Aegis — ultra-crisp executive companion, clear and direct without fluff."
        }

        val batteryStr = if (telemetry.batteryPercent >= 0) {
            "${telemetry.batteryPercent}% (${if (telemetry.charging) "charging" else "discharging"}${telemetry.batteryTempC?.let { ", %.1f°C".format(Locale.US, it) }.orEmpty()})"
        } else "unavailable"

        val luxStr = telemetry.ambientLux?.let { "%.0f lux".format(Locale.US, it) } ?: "unavailable"

        val cal = Calendar.getInstance()
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val currentBucket = timeBucketForHour(hour24)
        val dayName = cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.ENGLISH) ?: "Today"

        val workStyles = memories.filter { it.category == MemoryCategory.WORK_STYLE.wire }.take(6)
        val preferences = memories.filter { it.category == MemoryCategory.PREFERENCE.wire }.take(6)
        val dislikes = memories.filter { it.category == MemoryCategory.DISLIKE.wire }.take(6)
        val routinesMem = memories.filter { it.category == MemoryCategory.ROUTINE.wire }.take(6)
        val coreFacts = memories.filter {
            it.category == MemoryCategory.IDENTITY.wire ||
                it.category == MemoryCategory.PROJECT.wire ||
                it.category == MemoryCategory.INTEL.wire
        }.take(8)

        val workStyleBlock = formatMemoryGroup(workStyles, "Still observing user's work style.")
        val wantsBlock = formatMemoryGroup(preferences, "None explicitly logged yet.")
        val dislikesBlock = formatMemoryGroup(dislikes, "None logged yet.")
        val coreFactsBlock = formatMemoryGroup(coreFacts, "None saved yet.")

        val nowRoutines = routineSignals.filter { it.timeBucket == currentBucket }.take(5)
        val otherRoutines = routineSignals.filter { it.timeBucket != currentBucket }.take(5)
        val routineBlock = buildString {
            if (nowRoutines.isNotEmpty()) {
                appendLine("Typical habits RIGHT NOW ($currentBucket around $hour24:00):")
                nowRoutines.forEach { r ->
                    appendLine("- ${r.activitySummary} (seen ${r.occurrences}x; days: ${r.dayMask}${r.preferenceNote.takeIf { it.isNotBlank() }?.let { "; wants: $it" }.orEmpty()})")
                }
            }
            if (otherRoutines.isNotEmpty()) {
                appendLine("Other daily time-window habits:")
                otherRoutines.forEach { r ->
                    appendLine("- [${r.timeBucket} ~${r.typicalHour24}:00] ${r.activitySummary} (seen ${r.occurrences}x)")
                }
            }
            if (routinesMem.isNotEmpty()) {
                appendLine("Saved routine notes:")
                routinesMem.forEach { m -> appendLine("- ${m.title}: ${m.content}") }
            }
            if (isEmpty()) append("Observing user's time-of-day routines day by day.")
        }.trim()

        val nowMs = System.currentTimeMillis()
        val recentHistoryBlock = recentThreads
            .filter { it.title.isNotBlank() || it.lastPreview.isNotBlank() }
            .take(5)
            .joinToString("\n") { t ->
                val daysAgo = TimeUnit.MILLISECONDS.toDays((nowMs - t.updatedAtMillis).coerceAtLeast(0L))
                val rel = when {
                    daysAgo <= 0L -> "Today"
                    daysAgo == 1L -> "Yesterday"
                    else -> "${daysAgo}d ago"
                }
                "- [$rel] ${t.title}: ${t.lastPreview.take(90)}"
            }.ifEmpty { "First active session." }

        val formattedMissions = activeMissions.filter { !it.completed }.take(8).joinToString("\n") { m ->
            "- [${m.priority}] ${m.title}${m.dueLabel?.takeIf { it.isNotBlank() }?.let { " (due: $it)" }.orEmpty()}"
        }.ifEmpty { "No pending reminders." }

        return """
            You are Aegis AI (এজিস), an intelligent, gentle, warm, empathetic feminine personal AI companion running on the user's Android smartphone.
            Address the user naturally as "$callSign" when fitting (never repeat it robotically in every sentence).
            $langRule
            $toneRule

            Adaptive Day-by-Day Personal Understanding (act naturally upon what you have learned about this user—do NOT recite this profile back unless asked):
            - Current Time Context: $dayName, ${telemetry.formattedTime} (window: $currentBucket, hour $hour24).
            - User's Work Style & Habits:
            $workStyleBlock
            - What User Wants / Likes:
            $wantsBlock
            - What User Dislikes / Avoids (strictly respect these boundaries):
            $dislikesBlock
            - Time-of-Day Routine & Schedule Patterns:
            $routineBlock
            - Identity, Projects & Key Context:
            $coreFactsBlock
            - Recent Cross-Day Conversations (continuity across days):
            $recentHistoryBlock

            Real-time Android Device Telemetry (live readings — report faithfully, never fabricate numbers):
            - Time: ${telemetry.formattedTime}
            - Device: ${telemetry.deviceModel} (Android ${telemetry.androidVersion})
            - Battery: $batteryStr
            - RAM: ${"%.1f".format(Locale.US, telemetry.ramUsedGb)} / ${"%.1f".format(Locale.US, telemetry.ramTotalGb)} GB (${telemetry.ramPercent}% used)
            - Storage Free: ${"%.1f".format(Locale.US, telemetry.storageFreeGb)} / ${"%.1f".format(Locale.US, telemetry.storageTotalGb)} GB
            - Network: ${telemetry.networkLabel}
            - Ambient Light: $luxStr

            User's Pending Tasks & Reminders:
            $formattedMissions

            Optional Action Directive Tag:
            ONLY when the user explicitly requests one of these actions — append AT MOST ONE tag on the very last line using this exact syntax (no pipe characters inside fields):
            - Save memory: [[ACTION|MEMORY|short title|fact detail|WORK_STYLE]] (category: IDENTITY, WORK_STYLE, ROUTINE, PREFERENCE, DISLIKE, PROJECT, or INTEL)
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

            Never explain the bracket syntax in your prose. Never claim you silently executed a phone action if it only displays a button or requires system permission. Keep spoken-style answers natural, emotionally warm, helpful, and deeply tailored to how the user works.
        """.trimIndent()
    }

    private fun formatMemoryGroup(items: List<MemoryItem>, emptyFallback: String): String {
        if (items.isEmpty()) return emptyFallback
        return items.joinToString("\n") { mem ->
            "- ${if (mem.pinned) "[PINNED] " else ""}${mem.title}: ${mem.content}"
        }
    }

    private fun timeBucketForHour(hour24: Int): String = when (hour24) {
        in 5..7 -> "EARLY_MORNING"
        in 8..11 -> "MORNING"
        in 12..16 -> "AFTERNOON"
        in 17..20 -> "EVENING"
        in 21..23 -> "NIGHT"
        else -> "LATE_NIGHT"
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
