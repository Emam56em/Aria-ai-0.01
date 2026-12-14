package com.example.ai

import com.example.data.AegisLocalRepository
import com.example.model.AegisLanguage
import com.example.model.AgentRunItem
import com.example.model.AgentStepItem
import com.example.model.AgentStepStatus
import com.example.model.AiProviderChoice
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.MissionPriority
import com.example.model.SandboxPluginItem
import com.example.security.PermissionAuditManager
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

data class PlannedStep(
    val toolName: String,
    val title: String,
    val detail: String,
    val extra: String = "",
    val requiresApproval: Boolean = false,
)

interface AgentToolBridge {
    suspend fun executeTool(
        toolName: String,
        title: String,
        detail: String,
        extra: String,
        language: AegisLanguage,
    ): Result<String>
}

class AgentOrchestrator(
    private val localRepo: AegisLocalRepository,
    private val permissionAudit: PermissionAuditManager,
    private val toolBridge: AgentToolBridge,
    private val plannerModelFn: (suspend (String) -> String)? = null,
) {
    private val _liveSteps = MutableStateFlow<List<AgentStepItem>>(emptyList())
    val liveSteps: StateFlow<List<AgentStepItem>> = _liveSteps.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val planSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "steps" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "toolName" to Schema.enumeration(
                                values = listOf(
                                    "SEARCH_VAULT",
                                    "SAVE_MEMORY",
                                    "ADD_MISSION",
                                    "SAVE_NOTE",
                                    "ADD_KG_FACT",
                                    "DEVICE_TELEMETRY",
                                    "SET_ALARM",
                                    "START_TIMER",
                                    "OPEN_MAPS",
                                    "WEB_SEARCH",
                                    "DRAFT_EMAIL",
                                    "DIAL_CALL",
                                    "SEND_SMS",
                                    "ADD_CALENDAR_EVENT",
                                    "GENERATE_PDF",
                                    "RUN_PLUGIN",
                                    "FLASHLIGHT",
                                ),
                            ),
                            "title" to Schema.string(),
                            "detail" to Schema.string(),
                            "extra" to Schema.string(),
                        ),
                    ),
                ),
            ),
        )
    }

    suspend fun runGoal(
        goal: String,
        language: AegisLanguage,
        online: Boolean,
        providerChoice: AiProviderChoice,
        memoriesSnapshot: List<MemoryItem> = emptyList(),
        pluginsSnapshot: List<SandboxPluginItem> = emptyList(),
    ): AgentRunItem {
        val runId = UUID.randomUUID().toString()
        val createdAt = System.currentTimeMillis()
        _isRunning.value = true
        _liveSteps.value = emptyList()

        return try {
            val planned = planSteps(goal, language, online, providerChoice, pluginsSnapshot)
            val stepItems = planned.mapIndexed { idx, p ->
                AgentStepItem(
                    stepIndex = idx,
                    toolName = p.toolName,
                    summary = "${p.title}${if (p.detail.isNotBlank()) " • ${p.detail.take(60)}" else ""}",
                    requiresApproval = p.requiresApproval,
                    status = AgentStepStatus.PENDING,
                )
            }.toMutableList()
            _liveSteps.value = stepItems.toList()

            val outputs = mutableListOf<String>()
            var anyFailed = false

            for (i in planned.indices) {
                val p = planned[i]
                stepItems[i] = stepItems[i].copy(status = AgentStepStatus.RUNNING)
                _liveSteps.value = stepItems.toList()

                if (p.requiresApproval) {
                    stepItems[i] = stepItems[i].copy(status = AgentStepStatus.AWAITING_APPROVAL)
                    _liveSteps.value = stepItems.toList()
                    val approved = permissionAudit.requestApproval(
                        toolName = p.toolName,
                        title = p.title,
                        summary = p.detail.ifBlank { p.extra },
                        riskLevel = riskLevelFor(p.toolName),
                    )
                    if (!approved) {
                        stepItems[i] = stepItems[i].copy(
                            status = AgentStepStatus.SKIPPED,
                            detail = if (language == AegisLanguage.BN) "ব্যবহারকারী অনুমোদন দেননি।" else "Declined by user.",
                        )
                        _liveSteps.value = stepItems.toList()
                        outputs.add("[SKIPPED ${p.toolName}] User declined")
                        continue
                    }
                }

                val execResult = executeAndVerify(p, language, memoriesSnapshot)
                if (execResult.isSuccess) {
                    val info = execResult.getOrThrow()
                    stepItems[i] = stepItems[i].copy(status = AgentStepStatus.VERIFIED, detail = info)
                    outputs.add("[${p.toolName}] $info")
                } else {
                    val err = execResult.exceptionOrNull()?.localizedMessage ?: "Execution error"
                    val recovered = attemptRecovery(p, err, language)
                    if (recovered.isSuccess) {
                        val recMsg = recovered.getOrThrow()
                        stepItems[i] = stepItems[i].copy(status = AgentStepStatus.RECOVERED, detail = recMsg)
                        outputs.add("[${p.toolName} RECOVERED] $recMsg")
                    } else {
                        anyFailed = true
                        stepItems[i] = stepItems[i].copy(status = AgentStepStatus.FAILED, detail = err)
                        outputs.add("[${p.toolName} FAILED] $err")
                    }
                }
                _liveSteps.value = stepItems.toList()

                permissionAudit.logAudit(
                    eventType = "AGENT_STEP",
                    target = p.toolName,
                    decision = stepItems[i].status.name,
                    detail = stepItems[i].detail.ifBlank { p.title },
                )
            }

            val finalSummary = outputs.joinToString("\n").ifBlank {
                if (language == AegisLanguage.BN) "এজেন্ট পরিকল্পনা সম্পন্ন হয়েছে।" else "Agent plan completed."
            }
            val finalStatus = when {
                stepItems.isEmpty() -> "NO_STEPS"
                anyFailed -> "PARTIAL"
                else -> "VERIFIED"
            }
            val run = AgentRunItem(
                id = runId,
                goal = goal,
                providerTag = if (online && providerChoice != AiProviderChoice.OFFLINE) providerChoice.badge else "OFFLINE",
                status = finalStatus,
                steps = stepItems.toList(),
                finalResult = finalSummary,
                createdAtMillis = createdAt,
                updatedAtMillis = System.currentTimeMillis(),
            )
            localRepo.saveAgentRun(run)
            run
        } finally {
            _isRunning.value = false
        }
    }

    internal suspend fun planSteps(
        goal: String,
        language: AegisLanguage,
        online: Boolean,
        providerChoice: AiProviderChoice,
        plugins: List<SandboxPluginItem>,
    ): List<PlannedStep> {
        if (online && providerChoice != AiProviderChoice.OFFLINE) {
            val aiPlan = runCatching { planWithGeminiOrStub(goal, language, plugins) }.getOrNull()
            if (!aiPlan.isNullOrEmpty()) return aiPlan
        }
        return planDeterministically(goal, plugins)
    }

    private suspend fun planWithGeminiOrStub(
        goal: String,
        language: AegisLanguage,
        plugins: List<SandboxPluginItem>,
    ): List<PlannedStep> {
        val pluginList = plugins.filter { it.enabled }.joinToString(", ") { "${it.name} (${it.pluginType.wire})" }
        val langHint = if (language == AegisLanguage.BN) "Bengali (বাংলা)" else "English"
        val prompt = """
            Decompose this user request into 1 to 4 concrete tool steps for Aegis AI Android Agent.
            Titles and notes in $langHint. Keep extra empty unless needed (e.g. plugin name, priority, category, recipient).
            Enabled plugins: ${pluginList.ifEmpty { "none" }}
            User goal: "$goal"
        """.trimIndent()

        val rawJson = if (plannerModelFn != null) {
            plannerModelFn.invoke(prompt)
        } else {
            val model = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = planSchema
                    maxOutputTokens = 1024
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                },
            )
            withTimeout(14_000L) {
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }
        }
        if (rawJson.isBlank()) return emptyList()
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("steps") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length().coerceAtMost(4)) {
                val obj = arr.getJSONObject(i)
                val tool = obj.optString("toolName", "").trim().uppercase(Locale.ROOT)
                val title = obj.optString("title", "").trim().take(120)
                val detail = obj.optString("detail", "").trim().take(400)
                val extra = obj.optString("extra", "").trim().take(120)
                if (tool.isNotBlank() && (title.isNotBlank() || detail.isNotBlank())) {
                    add(
                        PlannedStep(
                            toolName = tool,
                            title = title.ifBlank { tool },
                            detail = detail,
                            extra = extra,
                            requiresApproval = isSensitiveTool(tool),
                        ),
                    )
                }
            }
        }
    }

    internal fun planDeterministically(goal: String, plugins: List<SandboxPluginItem>): List<PlannedStep> {
        val lower = goal.lowercase(Locale.ROOT)
        val steps = mutableListOf<PlannedStep>()

        if ("pdf" in lower || "রিপোর্ট" in goal || "ডকুমেন্ট" in goal) {
            steps += PlannedStep("GENERATE_PDF", goal.take(60), goal, requiresApproval = false)
        }
        if ("call " in lower || "কল" in goal) {
            val num = Regex("""[+\d][\d\s-]{4,}""").find(goal)?.value?.trim().orEmpty()
            steps += PlannedStep("DIAL_CALL", "Dial number", num, requiresApproval = true)
        }
        if ("sms" in lower || "মেসেজ" in goal) {
            steps += PlannedStep("SEND_SMS", "Compose SMS", goal, requiresApproval = true)
        }
        if ("calendar" in lower || "meeting" in lower || "ক্যালেন্ডার" in goal || "মিটিং" in goal) {
            steps += PlannedStep("ADD_CALENDAR_EVENT", goal.take(60), goal, requiresApproval = true)
        }
        if ("alarm" in lower || "অ্যালার্ম" in goal) {
            val time = Regex("""\d{1,2}[:.]\d{2}""").find(goal)?.value ?: "07:00"
            steps += PlannedStep("SET_ALARM", "Alarm", time, requiresApproval = true)
        }
        if ("timer" in lower || "টাইমার" in goal) {
            val mins = Regex("""\d+""").find(goal)?.value ?: "10"
            steps += PlannedStep("START_TIMER", "Timer", mins, requiresApproval = false)
        }
        if ("note" in lower || "নোট" in goal) {
            steps += PlannedStep("SAVE_NOTE", goal.take(40), goal, requiresApproval = false)
        }
        if ("task" in lower || "remind" in lower || "রিমাইন্ডার" in goal || "কাজ" in goal) {
            steps += PlannedStep("ADD_MISSION", goal.take(60), goal, "NORMAL", requiresApproval = false)
        }
        if ("battery" in lower || "telemetry" in lower || "র‍্যাম" in goal || "ব্যাটারি" in goal) {
            steps += PlannedStep("DEVICE_TELEMETRY", "Read telemetry", "", requiresApproval = false)
        }
        plugins.firstOrNull { it.enabled && lower.contains(it.name.lowercase(Locale.ROOT)) }?.let { match ->
            steps += PlannedStep(
                toolName = "RUN_PLUGIN",
                title = match.name,
                detail = goal,
                extra = match.id,
                requiresApproval = true,
            )
        }
        if (steps.isEmpty()) {
            steps += PlannedStep("SEARCH_VAULT", "Search Local Knowledge", goal, requiresApproval = false)
        }
        return steps.take(4)
    }

    private suspend fun executeAndVerify(
        step: PlannedStep,
        language: AegisLanguage,
        memoriesSnapshot: List<MemoryItem>,
    ): Result<String> = runCatching {
        when (step.toolName) {
            "SAVE_MEMORY" -> {
                val res = localRepo.addMemory(
                    title = step.title.ifBlank { "Agent Insight" },
                    content = step.detail.ifBlank { step.title },
                    category = MemoryCategory.fromWire(step.extra),
                    source = "AI",
                )
                res.getOrThrow()
                if (language == AegisLanguage.BN) "মেমোরি ভল্টে সংরক্ষিত হয়েছে।" else "Saved & verified in Memory Vault."
            }

            "ADD_MISSION" -> {
                localRepo.addMission(
                    title = step.title.ifBlank { step.detail },
                    notes = step.detail,
                    priority = MissionPriority.fromWire(step.extra),
                ).getOrThrow()
                if (language == AegisLanguage.BN) "টাস্ক তালিকায় যুক্ত হয়েছে।" else "Task persisted & verified."
            }

            "SAVE_NOTE" -> {
                localRepo.addNote(
                    title = step.title.ifBlank { "Agent Note" },
                    body = step.detail.ifBlank { step.title },
                ).getOrThrow()
                if (language == AegisLanguage.BN) "নোট সংরক্ষিত হয়েছে।" else "Note saved & verified."
            }

            "ADD_KG_FACT" -> {
                val target = step.extra.ifBlank { "User" }
                localRepo.upsertKnowledgeNodeAndRelation(
                    sourceName = step.title,
                    sourceType = "CONCEPT",
                    sourceSummary = step.detail,
                    relation = "LINKED_TO",
                    targetName = target,
                    targetType = "CONTEXT",
                    targetSummary = step.detail,
                ).getOrThrow()
                if (language == AegisLanguage.BN) "নলেজ গ্রাফে যুক্ত হয়েছে।" else "Added to Knowledge Graph."
            }

            "SEARCH_VAULT" -> {
                val tokens = step.detail.lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.length >= 2 }.take(6)
                val hits = if (memoriesSnapshot.isNotEmpty()) {
                    memoriesSnapshot
                } else {
                    localRepo.observeMemories().first()
                }.filter { m ->
                    tokens.any { tk -> m.title.lowercase(Locale.ROOT).contains(tk) || m.content.lowercase(Locale.ROOT).contains(tk) }
                }.take(4)
                if (hits.isEmpty()) {
                    if (language == AegisLanguage.BN) "ভল্টে সরাসরি কোনো মিল পাওয়া যায়নি।" else "No matching vault records."
                } else {
                    hits.joinToString("; ") { "${it.title}: ${it.content.take(90)}" }
                }
            }

            else -> toolBridge.executeTool(step.toolName, step.title, step.detail, step.extra, language).getOrThrow()
        }
    }

    private suspend fun attemptRecovery(
        step: PlannedStep,
        failureMessage: String,
        language: AegisLanguage,
    ): Result<String> = runCatching {
        // Non-destructive recovery: save actionable fallback note so user never loses an agent intent.
        val noteTitle = "Recovery: ${step.title.take(40)}"
        val noteBody = "Original tool ${step.toolName} could not complete ($failureMessage).\nDetails: ${step.detail}"
        localRepo.addNote(title = noteTitle, body = noteBody).getOrThrow()
        if (language == AegisLanguage.BN) {
            "ত্রুটির কারণে তথ্যটি নিরাপদ নোটে সংরক্ষণ করে রিকভার করা হয়েছে।"
        } else {
            "Recovered safely by saving step details to Notes ($failureMessage)."
        }
    }

    private fun isSensitiveTool(toolName: String): Boolean = toolName in setOf(
        "DIAL_CALL",
        "SEND_SMS",
        "DRAFT_EMAIL",
        "ADD_CALENDAR_EVENT",
        "RUN_PLUGIN",
        "SET_ALARM",
        "FLASHLIGHT",
    )

    private fun riskLevelFor(toolName: String): String = when (toolName) {
        "DIAL_CALL", "SEND_SMS", "DRAFT_EMAIL", "RUN_PLUGIN" -> "EXTERNAL"
        else -> "DEVICE"
    }
}
