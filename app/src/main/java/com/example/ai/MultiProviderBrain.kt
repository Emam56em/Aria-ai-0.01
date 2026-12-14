package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AegisAiRepository
import com.example.data.AiStreamOutcome
import com.example.model.AegisLanguage
import com.example.model.AiProviderChoice
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.DeviceTelemetry
import com.example.model.KnowledgeEdgeItem
import com.example.model.KnowledgeEntityItem
import com.example.model.MemoryItem
import com.example.model.MissionItem
import com.example.model.NoteItem
import com.example.model.PersonaTone
import com.example.model.ReasoningMode
import com.example.model.RoutineSignalItem
import com.example.security.EncryptedSecretVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "MultiProviderBrain"
private const val OPENAI_ENDPOINT = "https://api.openai.com/v1/chat/completions"
private const val CLAUDE_ENDPOINT = "https://api.anthropic.com/v1/messages"

class MultiProviderBrain(
    private val geminiRepo: AegisAiRepository,
    private val secretVault: EncryptedSecretVault,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build(),
) {

    fun resolveProviderRoute(
        requested: AiProviderChoice,
        online: Boolean,
        hasMediaAttachment: Boolean,
    ): AiProviderChoice {
        if (!online || requested == AiProviderChoice.OFFLINE) return AiProviderChoice.OFFLINE
        val hasOpenAi = secretVault.hasKey(AiProviderChoice.OPENAI)
        val hasClaude = secretVault.hasKey(AiProviderChoice.CLAUDE)
        if (hasMediaAttachment) {
            return AiProviderChoice.GEMINI
        }
        return when (requested) {
            AiProviderChoice.OPENAI -> if (hasOpenAi) AiProviderChoice.OPENAI else AiProviderChoice.GEMINI
            AiProviderChoice.CLAUDE -> if (hasClaude) AiProviderChoice.CLAUDE else AiProviderChoice.GEMINI
            AiProviderChoice.GEMINI -> AiProviderChoice.GEMINI
            AiProviderChoice.AUTO -> AiProviderChoice.GEMINI
            AiProviderChoice.OFFLINE -> AiProviderChoice.OFFLINE
        }
    }

    suspend fun streamReply(
        requestedProvider: AiProviderChoice,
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
        notes: List<NoteItem> = emptyList(),
        routineSignals: List<RoutineSignalItem> = emptyList(),
        recentThreads: List<ChatThread> = emptyList(),
        kgEntities: List<KnowledgeEntityItem> = emptyList(),
        kgEdges: List<KnowledgeEdgeItem> = emptyList(),
        onPartialVisibleText: (String) -> Unit,
    ): AiStreamOutcome {
        val hasMedia = attachmentBitmap != null || documentBytes != null
        val primaryRoute = resolveProviderRoute(requestedProvider, telemetry.online, hasMedia)

        if (primaryRoute == AiProviderChoice.OFFLINE) {
            val offline = generateOfflineReply(
                prompt = userPrompt,
                callSign = callSign,
                language = language,
                telemetry = telemetry,
                memories = memories,
                missions = activeMissions,
                notes = notes,
                kgEntities = kgEntities,
                kgEdges = kgEdges,
                offlineReason = if (!telemetry.online) "NO_NETWORK" else "USER_LOCAL",
            )
            onPartialVisibleText(offline)
            return AiStreamOutcome(rawText = offline, modelTag = "LOCAL-OFFLINE")
        }

        val kgContext = buildKnowledgeGraphSummary(kgEntities, kgEdges)
        val enrichedPrompt = if (kgContext.isNotBlank() && primaryRoute == AiProviderChoice.GEMINI) {
            "$userPrompt\n\n[Personal Knowledge Graph Context]\n$kgContext"
        } else {
            userPrompt
        }

        val systemInstruction = buildExternalSystemPrompt(
            callSign = callSign,
            language = language,
            tone = tone,
            telemetry = telemetry,
            memories = memories,
            activeMissions = activeMissions,
            kgSummary = kgContext,
        )

        return when (primaryRoute) {
            AiProviderChoice.OPENAI -> try {
                val reply = callOpenAi(
                    apiKey = requireNotNull(secretVault.getApiKey(AiProviderChoice.OPENAI)),
                    model = if (reasoningMode == ReasoningMode.DEEP) "gpt-4o" else "gpt-4o-mini",
                    systemPrompt = systemInstruction,
                    history = historyMessages,
                    userPrompt = attachDocText(userPrompt, documentText, documentLabel),
                )
                onPartialVisibleText(reply)
                AiStreamOutcome(rawText = reply, modelTag = "OPENAI")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "OpenAI failed, failing over to Gemini", e)
                runGeminiWithOfflineFallback(
                    enrichedPrompt, attachmentBitmap, documentBytes, documentMimeType, documentText, documentLabel,
                    historyMessages, callSign, language, tone, reasoningMode, telemetry, memories, activeMissions,
                    notes, routineSignals, recentThreads, kgEntities, kgEdges, onPartialVisibleText,
                )
            }

            AiProviderChoice.CLAUDE -> try {
                val reply = callClaude(
                    apiKey = requireNotNull(secretVault.getApiKey(AiProviderChoice.CLAUDE)),
                    model = if (reasoningMode == ReasoningMode.FAST) "claude-3-5-haiku-latest" else "claude-3-5-sonnet-latest",
                    systemPrompt = systemInstruction,
                    history = historyMessages,
                    userPrompt = attachDocText(userPrompt, documentText, documentLabel),
                )
                onPartialVisibleText(reply)
                AiStreamOutcome(rawText = reply, modelTag = "CLAUDE")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Claude failed, failing over to Gemini", e)
                runGeminiWithOfflineFallback(
                    enrichedPrompt, attachmentBitmap, documentBytes, documentMimeType, documentText, documentLabel,
                    historyMessages, callSign, language, tone, reasoningMode, telemetry, memories, activeMissions,
                    notes, routineSignals, recentThreads, kgEntities, kgEdges, onPartialVisibleText,
                )
            }

            else -> runGeminiWithOfflineFallback(
                enrichedPrompt, attachmentBitmap, documentBytes, documentMimeType, documentText, documentLabel,
                historyMessages, callSign, language, tone, reasoningMode, telemetry, memories, activeMissions,
                notes, routineSignals, recentThreads, kgEntities, kgEdges, onPartialVisibleText,
            )
        }
    }

    private suspend fun runGeminiWithOfflineFallback(
        userPrompt: String,
        attachmentBitmap: Bitmap?,
        documentBytes: ByteArray?,
        documentMimeType: String?,
        documentText: String?,
        documentLabel: String?,
        historyMessages: List<ChatMessage>,
        callSign: String,
        language: AegisLanguage,
        tone: PersonaTone,
        reasoningMode: ReasoningMode,
        telemetry: DeviceTelemetry,
        memories: List<MemoryItem>,
        activeMissions: List<MissionItem>,
        notes: List<NoteItem>,
        routineSignals: List<RoutineSignalItem>,
        recentThreads: List<ChatThread>,
        kgEntities: List<KnowledgeEntityItem>,
        kgEdges: List<KnowledgeEdgeItem>,
        onPartialVisibleText: (String) -> Unit,
    ): AiStreamOutcome {
        return try {
            geminiRepo.streamReply(
                userPrompt = userPrompt,
                attachmentBitmap = attachmentBitmap,
                documentBytes = documentBytes,
                documentMimeType = documentMimeType,
                documentText = documentText,
                documentLabel = documentLabel,
                historyMessages = historyMessages,
                callSign = callSign,
                language = language,
                tone = tone,
                reasoningMode = reasoningMode,
                telemetry = telemetry,
                memories = memories,
                activeMissions = activeMissions,
                routineSignals = routineSignals,
                recentThreads = recentThreads,
                onPartialVisibleText = onPartialVisibleText,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (geminiErr: Exception) {
            // If user configured OpenAI or Claude in AUTO mode, try them before dropping to deterministic offline mode.
            val openAiKey = secretVault.getApiKey(AiProviderChoice.OPENAI)
            if (!openAiKey.isNullOrBlank() && telemetry.online) {
                runCatching {
                    val sys = buildExternalSystemPrompt(
                        callSign, language, tone, telemetry, memories, activeMissions,
                        buildKnowledgeGraphSummary(kgEntities, kgEdges),
                    )
                    val out = callOpenAi(openAiKey, "gpt-4o-mini", sys, historyMessages, attachDocText(userPrompt, documentText, documentLabel))
                    onPartialVisibleText(out)
                    return AiStreamOutcome(out, "OPENAI-FB")
                }
            }
            val claudeKey = secretVault.getApiKey(AiProviderChoice.CLAUDE)
            if (!claudeKey.isNullOrBlank() && telemetry.online) {
                runCatching {
                    val sys = buildExternalSystemPrompt(
                        callSign, language, tone, telemetry, memories, activeMissions,
                        buildKnowledgeGraphSummary(kgEntities, kgEdges),
                    )
                    val out = callClaude(claudeKey, "claude-3-5-haiku-latest", sys, historyMessages, attachDocText(userPrompt, documentText, documentLabel))
                    onPartialVisibleText(out)
                    return AiStreamOutcome(out, "CLAUDE-FB")
                }
            }
            if (!telemetry.online) {
                val offline = generateOfflineReply(
                    prompt = userPrompt,
                    callSign = callSign,
                    language = language,
                    telemetry = telemetry,
                    memories = memories,
                    missions = activeMissions,
                    notes = notes,
                    kgEntities = kgEntities,
                    kgEdges = kgEdges,
                    offlineReason = "FALLBACK_OFFLINE",
                )
                onPartialVisibleText(offline)
                return AiStreamOutcome(offline, "LOCAL-OFFLINE")
            }
            throw geminiErr
        }
    }

    private suspend fun callOpenAi(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        userPrompt: String,
    ): String = withContext(Dispatchers.IO) {
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.takeLast(10).filter { it.text.isNotBlank() }.forEach { msg ->
                val r = if (msg.role == "assistant") "assistant" else "user"
                put(JSONObject().put("role", r).put("content", msg.text.take(3000)))
            }
            put(JSONObject().put("role", "user").put("content", userPrompt.take(12000)))
        }
        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("temperature", 0.65)
            .toString()

        val req = Request.Builder()
            .url(OPENAI_ENDPOINT)
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("OpenAI HTTP ${resp.code}: ${raw.take(220)}")
            }
            val json = JSONObject(raw)
            json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: error("OpenAI returned empty content.")
        }
    }

    private suspend fun callClaude(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        userPrompt: String,
    ): String = withContext(Dispatchers.IO) {
        val messages = JSONArray().apply {
            history.takeLast(10).filter { it.text.isNotBlank() }.forEach { msg ->
                val r = if (msg.role == "assistant") "assistant" else "user"
                put(JSONObject().put("role", r).put("content", msg.text.take(3000)))
            }
            put(JSONObject().put("role", "user").put("content", userPrompt.take(12000)))
        }
        val payload = JSONObject()
            .put("model", model)
            .put("max_tokens", 2048)
            .put("system", systemPrompt)
            .put("messages", messages)
            .toString()

        val req = Request.Builder()
            .url(CLAUDE_ENDPOINT)
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("Claude HTTP ${resp.code}: ${raw.take(220)}")
            }
            val json = JSONObject(raw)
            val arr = json.optJSONArray("content")
            buildString {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val part = arr.optJSONObject(i)
                        if (part?.optString("type") == "text") {
                            append(part.optString("text"))
                        }
                    }
                }
            }.trim().takeIf { it.isNotEmpty() } ?: error("Claude returned empty content.")
        }
    }

    /**
     * Real deterministic local engine: answers device status, searches local Room vault
     * (memories, knowledge graph, notes, tasks), and emits valid action directives offline.
     */
    fun generateOfflineReply(
        prompt: String,
        callSign: String,
        language: AegisLanguage,
        telemetry: DeviceTelemetry,
        memories: List<MemoryItem>,
        missions: List<MissionItem>,
        notes: List<NoteItem>,
        kgEntities: List<KnowledgeEntityItem>,
        kgEdges: List<KnowledgeEdgeItem>,
        offlineReason: String = "LOCAL",
    ): String {
        val isBn = language == AegisLanguage.BN
        val clean = prompt.trim()
        val lower = clean.lowercase(Locale.ROOT)

        // Direct local device action intents work 100% offline
        if ("flashlight" in lower || "torch" in lower || "ফ্ল্যাশ" in clean || "টর্চ" in clean) {
            val mode = when {
                "off" in lower || "বন্ধ" in clean -> "OFF"
                "on" in lower || "চালু" in clean -> "ON"
                else -> "TOGGLE"
            }
            val msg = if (isBn) "অফলাইন লোকাল কমান্ড প্রস্তুত—ফ্ল্যাশলাইট $mode করুন।" else "Local command ready — tap below to set flashlight $mode."
            return "$msg\n[[ACTION|FLASHLIGHT|Flashlight|$mode|]]"
        }
        if ("calculator" in lower || "ক্যালকুলেটর" in clean) {
            val msg = if (isBn) "অফলাইন থেকেই ক্যালকুলেটর খোলা হচ্ছে।" else "Opening Calculator locally."
            return "$msg\n[[ACTION|OPEN_CALCULATOR|Calculator||]]"
        }
        if ("wifi" in lower || "bluetooth" in lower || "settings" in lower || "সেটিংস" in clean) {
            val section = when {
                "wifi" in lower -> "wifi"
                "bluetooth" in lower -> "bluetooth"
                "battery" in lower -> "battery"
                else -> "main"
            }
            val msg = if (isBn) "ডিভাইস সেটিংস ($section) খোলার বোতাম প্রস্তুত।" else "Ready to open device settings ($section)."
            return "$msg\n[[ACTION|OPEN_SETTINGS|Open Settings|$section|]]"
        }

        // Device telemetry reporting
        if ("battery" in lower || "ram" in lower || "storage" in lower || "ব্যাটারি" in clean || "স্টোরেজ" in clean || "status" in lower) {
            return if (isBn) {
                "অফলাইন ডিভাইস রিপোর্ট ($callSign):\n• সময়: ${telemetry.formattedTime}\n• ব্যাটারি: ${telemetry.batteryPercent}% (${if (telemetry.charging) "চার্জিং" else "ডিসচার্জিং"})\n• RAM: ${"%.1f".format(Locale.US, telemetry.ramUsedGb)} / ${"%.1f".format(Locale.US, telemetry.ramTotalGb)} GB (${telemetry.ramPercent}%)\n• ফ্রি স্টোরেজ: ${"%.1f".format(Locale.US, telemetry.storageFreeGb)} GB\n• নেটওয়ার্ক: ${telemetry.networkLabel}"
            } else {
                "Local Device Report ($callSign):\n• Time: ${telemetry.formattedTime}\n• Battery: ${telemetry.batteryPercent}% (${if (telemetry.charging) "charging" else "discharging"})\n• RAM: ${"%.1f".format(Locale.US, telemetry.ramUsedGb)} / ${"%.1f".format(Locale.US, telemetry.ramTotalGb)} GB (${telemetry.ramPercent}%)\n• Free Storage: ${"%.1f".format(Locale.US, telemetry.storageFreeGb)} GB\n• Network: ${telemetry.networkLabel}"
            }
        }

        // Local semantic keyword search across memories, KG, tasks, notes
        val tokens = lower.split(Regex("""[\s,।.?!]+""")).filter { it.length >= 2 }.take(8)
        val matchedMemories = memories.filter { m ->
            tokens.any { tk -> m.title.lowercase(Locale.ROOT).contains(tk) || m.content.lowercase(Locale.ROOT).contains(tk) }
        }.take(4)
        val matchedNotes = notes.filter { n ->
            tokens.any { tk -> n.title.lowercase(Locale.ROOT).contains(tk) || n.body.lowercase(Locale.ROOT).contains(tk) }
        }.take(3)
        val matchedMissions = missions.filter { !it.completed }.filter { ms ->
            tokens.isEmpty() || tokens.any { tk -> ms.title.lowercase(Locale.ROOT).contains(tk) || ms.notes.lowercase(Locale.ROOT).contains(tk) }
        }.take(4)
        val matchedEntities = kgEntities.filter { e ->
            tokens.any { tk -> e.name.lowercase(Locale.ROOT).contains(tk) || e.summary.lowercase(Locale.ROOT).contains(tk) }
        }.take(4)

        val header = if (isBn) {
            "আমি এখন অফলাইন লোকাল মোডে আছি ($offlineReason) — ক্লাউড ছাড়াই আপনার লোকাল ভল্ট ও ডিভাইস থেকে যা পেলাম:"
        } else {
            "Running in Local Offline Mode ($offlineReason) — here is what I found in your on-device vault:"
        }

        return buildString {
            appendLine(header)
            if (matchedMemories.isNotEmpty()) {
                appendLine()
                appendLine(if (isBn) "স্মৃতি ভল্ট:" else "Matched Memories:")
                matchedMemories.forEach { appendLine("• ${it.title}: ${it.content.take(160)}") }
            }
            if (matchedEntities.isNotEmpty()) {
                appendLine()
                appendLine(if (isBn) "নলেজ গ্রাফ:" else "Knowledge Graph:")
                matchedEntities.forEach { ent ->
                    val edgeHint = kgEdges.firstOrNull { it.sourceEntityId == ent.id }
                        ?.let { " [${it.relation}]" }.orEmpty()
                    appendLine("• ${ent.name} (${ent.entityType})$edgeHint: ${ent.summary.take(120)}")
                }
            }
            if (matchedNotes.isNotEmpty()) {
                appendLine()
                appendLine(if (isBn) "নোটস:" else "Matched Notes:")
                matchedNotes.forEach { appendLine("• ${it.title}: ${it.body.take(140)}") }
            }
            if (matchedMissions.isNotEmpty()) {
                appendLine()
                appendLine(if (isBn) "বাকি কাজ:" else "Pending Tasks:")
                matchedMissions.forEach { appendLine("• [${it.priority}] ${it.title}") }
            }
            if (matchedMemories.isEmpty() && matchedNotes.isEmpty() && matchedEntities.isEmpty()) {
                appendLine()
                appendLine(
                    if (isBn) {
                        "এই বিষয়ে লোকাল ভল্টে সরাসরি কোনো এন্ট্রি পাওয়া যায়নি। অনলাইনে যুক্ত হলে পূর্ণ ক্লাউড বিশ্লেষণ পাওয়া যাবে অথবা ফ্ল্যাশলাইট/সেটিংস/টেলিমেট্রি অফলাইনেই ব্যবহার করতে পারেন।"
                    } else {
                        "No exact entries matched in your local vault yet. Connect online for cloud reasoning, or ask about battery/RAM/storage, flashlight, calculator, or settings offline."
                    },
                )
            }
        }.trim()
    }

    private fun buildKnowledgeGraphSummary(
        entities: List<KnowledgeEntityItem>,
        edges: List<KnowledgeEdgeItem>,
    ): String {
        if (entities.isEmpty()) return ""
        val byId = entities.associateBy { it.id }
        return buildString {
            entities.take(12).forEach { e ->
                appendLine("- Node ${e.name} [${e.entityType}]: ${e.summary}")
            }
            edges.take(12).forEach { edge ->
                val src = byId[edge.sourceEntityId]?.name ?: edge.sourceEntityId
                val dst = byId[edge.targetEntityId]?.name ?: edge.targetEntityId
                appendLine("- Edge: $src --(${edge.relation})--> $dst")
            }
        }.trim()
    }

    private fun buildExternalSystemPrompt(
        callSign: String,
        language: AegisLanguage,
        tone: PersonaTone,
        telemetry: DeviceTelemetry,
        memories: List<MemoryItem>,
        activeMissions: List<MissionItem>,
        kgSummary: String,
    ): String {
        val langHint = if (language == AegisLanguage.BN) {
            "Respond naturally in fluent Bengali (বাংলা) unless the user asks in English."
        } else {
            "Respond clearly in English unless the user asks in Bengali."
        }
        val memLines = memories.take(10).joinToString("\n") { "- ${it.title}: ${it.content.take(140)}" }
        val taskLines = activeMissions.filter { !it.completed }.take(6).joinToString("\n") { "- [${it.priority}] ${it.title}" }
        return """
            You are Aegis AI, a warm, empathetic feminine personal AI assistant for $callSign on Android.
            $langHint Tone: ${tone.wire}.
            Device telemetry: ${telemetry.deviceModel}, Battery ${telemetry.batteryPercent}%, RAM ${telemetry.ramPercent}%, Network ${telemetry.networkLabel}.
            Saved memories:
            ${memLines.ifEmpty { "None" }}
            Pending tasks:
            ${taskLines.ifEmpty { "None" }}
            Knowledge graph:
            ${kgSummary.ifEmpty { "None" }}
        """.trimIndent()
    }

    private fun attachDocText(userPrompt: String, documentText: String?, documentLabel: String?): String {
        if (documentText.isNullOrBlank()) return userPrompt
        return "Document (${documentLabel.orEmpty().ifBlank { "text" }}):\n${documentText.take(24_000)}\n\nRequest:\n$userPrompt"
    }
}
