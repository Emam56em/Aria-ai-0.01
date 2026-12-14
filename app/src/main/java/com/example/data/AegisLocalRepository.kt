package com.example.data

import android.util.Log
import com.example.data.local.AegisDao
import com.example.data.local.AgentRunEntity
import com.example.data.local.AuditEventEntity
import com.example.data.local.CapturedNotificationEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.KnowledgeEdgeEntity
import com.example.data.local.KnowledgeEntityEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MissionEntity
import com.example.data.local.NoteEntity
import com.example.data.local.PluginDefinitionEntity
import com.example.data.local.ProtocolEntity
import com.example.data.local.RoutineSignalEntity
import com.example.model.AgentRunItem
import com.example.model.AgentStepItem
import com.example.model.AgentStepStatus
import com.example.model.AuditEventItem
import com.example.model.CapturedNotificationItem
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.KnowledgeEdgeItem
import com.example.model.KnowledgeEntityItem
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.MissionItem
import com.example.model.MissionPriority
import com.example.model.NoteItem
import com.example.model.PluginType
import com.example.model.ProtocolIconKey
import com.example.model.ProtocolItem
import com.example.model.RoutineSignalItem
import com.example.model.SandboxPluginItem
import com.example.model.TacticalActionType
import com.example.security.AegisCipher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "AegisLocalRepo"
private const val ENCRYPTED_PLACEHOLDER = "[ENCRYPTED]"

class AegisLocalRepository(
    private val dao: AegisDao,
    private val cipher: AegisCipher? = null,
) {

    fun observeThreads(): Flow<List<ChatThread>> = dao.observeThreads().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun searchThreads(query: String): Result<List<ChatThread>> = runDb {
        val safe = query.trim().take(120)
        if (safe.isEmpty()) emptyList() else dao.searchThreads(safe).map { it.toDomain() }
    }

    private fun ChatThreadEntity.toDomain() = ChatThread(
        id = id,
        title = title,
        lastPreview = lastPreview,
        messageCount = messageCount,
        pinned = pinned,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
    )

    fun observeMessages(threadId: String): Flow<List<ChatMessage>> = dao.observeMessages(threadId).map { list ->
        list.map {
            ChatMessage(
                id = it.id,
                threadId = it.threadId,
                role = it.role,
                text = it.text,
                hasAttachment = it.hasAttachment,
                attachmentLabel = it.attachmentLabel,
                modelTag = it.modelTag,
                actionType = it.actionType,
                actionSummary = it.actionSummary,
                createdAtMillis = it.createdAtMillis,
            )
        }
    }

    suspend fun createThread(title: String, initialPreview: String = ""): Result<String> = runDb {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        dao.insertThread(
            ChatThreadEntity(
                id = id,
                title = title.trim().take(120).ifEmpty { "নতুন সেশন" },
                lastPreview = initialPreview.trim().take(280),
                messageCount = 0L,
                pinned = false,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
        id
    }

    suspend fun appendMessage(
        threadId: String,
        role: String,
        text: String,
        newMessageCount: Long,
        updatedTitle: String? = null,
        hasAttachment: Boolean = false,
        attachmentLabel: String? = null,
        modelTag: String? = null,
        actionType: TacticalActionType? = null,
        actionSummary: String? = null,
    ): Result<Unit> = runDb {
        val safeText = text.trim().take(12000)
        require(safeText.isNotEmpty()) { "Message text cannot be blank." }
        val now = System.currentTimeMillis()
        dao.appendMessageAndUpdateThread(
            message = ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                threadId = threadId,
                role = role,
                text = safeText,
                hasAttachment = hasAttachment,
                attachmentLabel = attachmentLabel?.trim()?.take(120)?.ifEmpty { null },
                modelTag = modelTag?.trim()?.take(60)?.ifEmpty { null },
                actionType = actionType?.takeIf { it != TacticalActionType.NONE }?.wire,
                actionSummary = actionSummary?.trim()?.take(240)?.ifEmpty { null },
                createdAtMillis = now,
            ),
            preview = safeText.replace('\n', ' ').take(280),
            newCount = newMessageCount.coerceAtLeast(0L),
            updatedTitle = updatedTitle?.trim()?.take(120)?.ifEmpty { null },
        )
    }

    suspend fun toggleThreadPin(threadId: String, pinned: Boolean): Result<Unit> = runDb {
        dao.updateThreadPin(threadId, pinned, System.currentTimeMillis())
    }

    suspend fun renameThread(threadId: String, title: String): Result<Unit> = runDb {
        val safe = title.trim().take(120)
        require(safe.isNotEmpty())
        dao.renameThread(threadId, safe, System.currentTimeMillis())
    }

    suspend fun deleteThread(threadId: String): Result<Unit> = runDb {
        dao.deleteThread(threadId)
    }

    fun observeMemories(): Flow<List<MemoryItem>> = dao.observeMemories().map { list ->
        list.map { entity ->
            val clearContent = if (entity.isSensitive && !entity.encryptedPayload.isNullOrBlank()) {
                val activeCipher = cipher
                if (activeCipher != null) {
                    runCatching { activeCipher.decrypt(entity.encryptedPayload) }.getOrElse { "[Keystore locked]" }
                } else {
                    "[Encrypted]"
                }
            } else {
                entity.content
            }
            MemoryItem(
                id = entity.id,
                title = entity.title,
                content = clearContent,
                category = entity.category,
                pinned = entity.pinned,
                source = entity.source,
                isSensitive = entity.isSensitive,
                createdAtMillis = entity.createdAtMillis,
                updatedAtMillis = entity.updatedAtMillis,
            )
        }
    }

    suspend fun addMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean = false,
        source: String = "MANUAL",
        isSensitive: Boolean = false,
    ): Result<Unit> = runDb {
        val safeTitle = title.trim().take(100)
        val safeContent = content.trim().take(1000)
        require(safeTitle.isNotEmpty() && safeContent.isNotEmpty())
        val (storedContent, encryptedPayload) = encodeMemoryPayload(safeContent, isSensitive)
        val now = System.currentTimeMillis()
        dao.insertMemory(
            MemoryEntity(
                id = UUID.randomUUID().toString(),
                title = safeTitle,
                content = storedContent,
                category = category.wire,
                pinned = pinned,
                source = if (source == "AI") "AI" else "MANUAL",
                createdAtMillis = now,
                updatedAtMillis = now,
                isSensitive = isSensitive,
                encryptedPayload = encryptedPayload,
            ),
        )
    }

    suspend fun updateMemory(
        memoryId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean,
        isSensitive: Boolean = false,
    ): Result<Unit> = runDb {
        val safeTitle = title.trim().take(100)
        val safeContent = content.trim().take(1000)
        require(safeTitle.isNotEmpty() && safeContent.isNotEmpty())
        val (storedContent, encryptedPayload) = encodeMemoryPayload(safeContent, isSensitive)
        dao.updateMemory(
            id = memoryId,
            title = safeTitle,
            content = storedContent,
            category = category.wire,
            pinned = pinned,
            isSensitive = isSensitive,
            encryptedPayload = encryptedPayload,
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun encodeMemoryPayload(plainContent: String, isSensitive: Boolean): Pair<String, String?> {
        if (!isSensitive) return plainContent to null
        val activeCipher = cipher ?: error("Keystore cipher unavailable for sensitive memory encryption.")
        return ENCRYPTED_PLACEHOLDER to activeCipher.encrypt(plainContent)
    }

    suspend fun toggleMemoryPin(memoryId: String, pinned: Boolean): Result<Unit> = runDb {
        dao.updateMemoryPin(memoryId, pinned, System.currentTimeMillis())
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> = runDb {
        dao.deleteMemory(memoryId)
    }

    suspend fun upsertAdaptiveMemory(
        targetMemoryId: String?,
        title: String,
        content: String,
        category: MemoryCategory,
        existingMemories: List<MemoryItem>,
    ): Result<Unit> = runDb {
        val safeTitle = title.trim().take(100)
        val safeContent = content.trim().take(1000)
        require(safeTitle.isNotEmpty() && safeContent.isNotEmpty())
        val now = System.currentTimeMillis()
        val matched = targetMemoryId?.takeIf { it.isNotBlank() }?.let { id ->
            existingMemories.firstOrNull { it.id == id }
        } ?: existingMemories.firstOrNull { existing ->
            existing.category == category.wire &&
                existing.title.trim().equals(safeTitle, ignoreCase = true)
        }
        if (matched != null) {
            val (storedContent, encryptedPayload) = encodeMemoryPayload(safeContent, matched.isSensitive)
            dao.updateMemory(
                id = matched.id,
                title = safeTitle,
                content = storedContent,
                category = category.wire,
                pinned = matched.pinned,
                isSensitive = matched.isSensitive,
                encryptedPayload = encryptedPayload,
                updatedAt = now,
            )
        } else {
            dao.insertMemory(
                MemoryEntity(
                    id = UUID.randomUUID().toString(),
                    title = safeTitle,
                    content = safeContent,
                    category = category.wire,
                    pinned = false,
                    source = "AI",
                    createdAtMillis = now,
                    updatedAtMillis = now,
                ),
            )
        }
    }

    fun observeMissions(): Flow<List<MissionItem>> = dao.observeMissions().map { list ->
        list.map {
            MissionItem(
                id = it.id,
                title = it.title,
                notes = it.notes,
                priority = it.priority,
                completed = it.completed,
                dueLabel = it.dueLabel,
                createdAtMillis = it.createdAtMillis,
                updatedAtMillis = it.updatedAtMillis,
            )
        }.sortedWith(
            compareBy<MissionItem> { it.completed }
                .thenBy { MissionPriority.fromWire(it.priority).sortWeight }
                .thenByDescending { it.createdAtMillis },
        )
    }

    suspend fun addMission(
        title: String,
        notes: String = "",
        priority: MissionPriority = MissionPriority.NORMAL,
        dueLabel: String? = null,
    ): Result<Unit> = runDb {
        val safeTitle = title.trim().take(140)
        require(safeTitle.isNotEmpty())
        val now = System.currentTimeMillis()
        dao.insertMission(
            MissionEntity(
                id = UUID.randomUUID().toString(),
                title = safeTitle,
                notes = notes.trim().take(500),
                priority = priority.wire,
                completed = false,
                dueLabel = dueLabel?.trim()?.take(60)?.ifEmpty { null },
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
    }

    suspend fun toggleMissionComplete(missionId: String, completed: Boolean): Result<Unit> = runDb {
        dao.updateMissionCompleted(missionId, completed, System.currentTimeMillis())
    }

    suspend fun updateMission(
        missionId: String,
        title: String,
        notes: String,
        priority: MissionPriority,
        dueLabel: String?,
        completed: Boolean,
    ): Result<Unit> = runDb {
        val safeTitle = title.trim().take(140)
        require(safeTitle.isNotEmpty())
        dao.updateMission(
            id = missionId,
            title = safeTitle,
            notes = notes.trim().take(500),
            priority = priority.wire,
            dueLabel = dueLabel?.trim()?.take(60)?.ifEmpty { null },
            completed = completed,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun deleteMission(missionId: String): Result<Unit> = runDb {
        dao.deleteMission(missionId)
    }

    fun observeNotes(): Flow<List<NoteItem>> = dao.observeNotes().map { list ->
        list.map {
            NoteItem(
                id = it.id,
                title = it.title,
                body = it.body,
                pinned = it.pinned,
                createdAtMillis = it.createdAtMillis,
                updatedAtMillis = it.updatedAtMillis,
            )
        }
    }

    suspend fun addNote(title: String, body: String, pinned: Boolean = false): Result<Unit> = runDb {
        val safeTitle = title.trim().take(120)
        val safeBody = body.trim().take(8000)
        require(safeTitle.isNotEmpty() || safeBody.isNotEmpty())
        val now = System.currentTimeMillis()
        dao.insertNote(
            NoteEntity(
                id = UUID.randomUUID().toString(),
                title = safeTitle.ifEmpty { safeBody.take(40) },
                body = safeBody,
                pinned = pinned,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
    }

    suspend fun updateNote(noteId: String, title: String, body: String, pinned: Boolean): Result<Unit> = runDb {
        val safeTitle = title.trim().take(120)
        val safeBody = body.trim().take(8000)
        require(safeTitle.isNotEmpty() || safeBody.isNotEmpty())
        dao.updateNote(noteId, safeTitle.ifEmpty { safeBody.take(40) }, safeBody, pinned, System.currentTimeMillis())
    }

    suspend fun toggleNotePin(noteId: String, pinned: Boolean): Result<Unit> = runDb {
        dao.updateNotePin(noteId, pinned, System.currentTimeMillis())
    }

    suspend fun deleteNote(noteId: String): Result<Unit> = runDb {
        dao.deleteNote(noteId)
    }

    fun observeProtocols(): Flow<List<ProtocolItem>> = dao.observeProtocols().map { list ->
        list.map {
            ProtocolItem(
                id = it.id,
                codeName = it.codeName,
                title = it.title,
                promptTemplate = it.promptTemplate,
                iconKey = it.iconKey,
                createdAtMillis = it.createdAtMillis,
                updatedAtMillis = it.updatedAtMillis,
            )
        }
    }

    suspend fun saveProtocol(
        existingId: String? = null,
        codeName: String,
        title: String,
        promptTemplate: String,
        iconKey: ProtocolIconKey,
    ): Result<Unit> = runDb {
        val safeCode = codeName.trim().take(40).ifEmpty { "MK-X" }
        val safeTitle = title.trim().take(100)
        val safePrompt = promptTemplate.trim().take(2000)
        require(safeTitle.isNotEmpty() && safePrompt.isNotEmpty())
        val now = System.currentTimeMillis()
        if (existingId.isNullOrBlank()) {
            dao.insertProtocol(
                ProtocolEntity(
                    id = UUID.randomUUID().toString(),
                    codeName = safeCode,
                    title = safeTitle,
                    promptTemplate = safePrompt,
                    iconKey = iconKey.wire,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                ),
            )
        } else {
            dao.updateProtocol(existingId, safeCode, safeTitle, safePrompt, iconKey.wire, now)
        }
    }

    suspend fun deleteProtocol(protocolId: String): Result<Unit> = runDb {
        dao.deleteProtocol(protocolId)
    }

    fun observeRoutineSignals(): Flow<List<RoutineSignalItem>> = dao.observeRoutineSignals().map { list ->
        list.map {
            RoutineSignalItem(
                id = it.id,
                timeBucket = it.timeBucket,
                typicalHour24 = it.typicalHour24,
                dayMask = it.dayMask,
                activitySummary = it.activitySummary,
                preferenceNote = it.preferenceNote,
                occurrences = it.occurrences,
                lastSeenDayKey = it.lastSeenDayKey,
                updatedAtMillis = it.updatedAtMillis,
            )
        }
    }

    suspend fun recordRoutineObservation(
        timeBucket: String,
        hour24: Int,
        dayShortLabel: String,
        dayKey: String,
        activitySummary: String,
        preferenceNote: String,
    ): Result<Unit> = runDb {
        val safeActivity = activitySummary.trim().take(180)
        require(safeActivity.isNotEmpty())
        val safePref = preferenceNote.trim().take(200)
        val normalizedKey = safeActivity.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), "_")
            .trim('_')
            .take(48)
            .ifEmpty { "general" }
        val deterministicId = "${timeBucket.uppercase()}|$normalizedKey"
        val currentList = dao.observeRoutineSignals().first()
        val existing = currentList.firstOrNull { it.id == deterministicId }
            ?: currentList.firstOrNull {
                it.timeBucket.equals(timeBucket, ignoreCase = true) &&
                    (it.activitySummary.equals(safeActivity, ignoreCase = true) ||
                        it.activitySummary.contains(safeActivity, ignoreCase = true) ||
                        safeActivity.contains(it.activitySummary, ignoreCase = true))
            }
        val now = System.currentTimeMillis()
        if (existing != null) {
            val mergedDays = existing.dayMask.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
                .apply { if (dayShortLabel.isNotBlank()) add(dayShortLabel.trim()) }
                .take(7)
                .joinToString(", ")
            val sameDayAlreadyCounted = existing.lastSeenDayKey == dayKey
            val nextCount = if (sameDayAlreadyCounted) existing.occurrences else existing.occurrences + 1
            val blendedHour = ((existing.typicalHour24 * existing.occurrences) + hour24) / (existing.occurrences + 1)
            dao.upsertRoutineSignal(
                existing.copy(
                    typicalHour24 = blendedHour.coerceIn(0, 23),
                    dayMask = mergedDays,
                    activitySummary = safeActivity,
                    preferenceNote = safePref.ifEmpty { existing.preferenceNote },
                    occurrences = nextCount,
                    lastSeenDayKey = dayKey,
                    updatedAtMillis = now,
                ),
            )
        } else {
            dao.upsertRoutineSignal(
                RoutineSignalEntity(
                    id = deterministicId,
                    timeBucket = timeBucket.uppercase(),
                    typicalHour24 = hour24.coerceIn(0, 23),
                    dayMask = dayShortLabel.trim(),
                    activitySummary = safeActivity,
                    preferenceNote = safePref,
                    occurrences = 1,
                    lastSeenDayKey = dayKey,
                    updatedAtMillis = now,
                ),
            )
        }
    }

    suspend fun deleteRoutineSignal(signalId: String): Result<Unit> = runDb {
        dao.deleteRoutineSignal(signalId)
    }

    // --- Audit History ---

    fun observeAuditEvents(): Flow<List<AuditEventItem>> = dao.observeAuditEvents().map { list ->
        list.map {
            AuditEventItem(
                id = it.id,
                eventType = it.eventType,
                target = it.target,
                decision = it.decision,
                detail = it.detail,
                createdAtMillis = it.createdAtMillis,
            )
        }
    }

    suspend fun logAuditEvent(
        eventType: String,
        target: String,
        decision: String,
        detail: String,
    ): Result<Unit> = runDb {
        dao.insertAuditEvent(
            AuditEventEntity(
                id = UUID.randomUUID().toString(),
                eventType = eventType.trim().take(40),
                target = target.trim().take(80),
                decision = decision.trim().take(40),
                detail = detail.trim().take(360),
                createdAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun clearAuditEvents(): Result<Unit> = runDb { dao.clearAuditEvents() }

    // --- Agent Execution Runs ---

    fun observeAgentRuns(): Flow<List<AgentRunItem>> = dao.observeAgentRuns().map { list ->
        list.map { entity ->
            AgentRunItem(
                id = entity.id,
                goal = entity.goal,
                providerTag = entity.providerTag,
                status = entity.status,
                steps = decodeAgentSteps(entity.stepsJson),
                finalResult = entity.finalResult,
                createdAtMillis = entity.createdAtMillis,
                updatedAtMillis = entity.updatedAtMillis,
            )
        }
    }

    suspend fun saveAgentRun(run: AgentRunItem): Result<Unit> = runDb {
        val now = System.currentTimeMillis()
        dao.upsertAgentRun(
            AgentRunEntity(
                id = run.id.ifBlank { UUID.randomUUID().toString() },
                goal = run.goal.trim().take(500),
                providerTag = run.providerTag.trim().take(40),
                status = run.status.trim().take(32),
                stepsJson = encodeAgentSteps(run.steps),
                finalResult = run.finalResult.trim().take(4000),
                createdAtMillis = if (run.createdAtMillis > 0L) run.createdAtMillis else now,
                updatedAtMillis = now,
            ),
        )
    }

    suspend fun deleteAgentRun(runId: String): Result<Unit> = runDb { dao.deleteAgentRun(runId) }

    // --- Personal Knowledge Graph ---

    fun observeKgEntities(): Flow<List<KnowledgeEntityItem>> = dao.observeKgEntities().map { list ->
        list.map {
            KnowledgeEntityItem(
                id = it.id,
                name = it.name,
                entityType = it.entityType,
                summary = it.summary,
                confidence = it.confidence,
                updatedAtMillis = it.updatedAtMillis,
            )
        }
    }

    fun observeKgEdges(): Flow<List<KnowledgeEdgeItem>> = dao.observeKgEdges().map { list ->
        list.map {
            KnowledgeEdgeItem(
                id = it.id,
                sourceEntityId = it.sourceEntityId,
                relation = it.relation,
                targetEntityId = it.targetEntityId,
                weight = it.weight,
                updatedAtMillis = it.updatedAtMillis,
            )
        }
    }

    suspend fun upsertKnowledgeNodeAndRelation(
        sourceName: String,
        sourceType: String,
        sourceSummary: String,
        relation: String? = null,
        targetName: String? = null,
        targetType: String? = null,
        targetSummary: String? = null,
    ): Result<Unit> = runDb {
        val now = System.currentTimeMillis()
        val srcId = normalizeEntityId(sourceName, sourceType)
        dao.upsertKgEntity(
            KnowledgeEntityEntity(
                id = srcId,
                name = sourceName.trim().take(80),
                entityType = sourceType.trim().uppercase().take(32).ifEmpty { "CONCEPT" },
                summary = sourceSummary.trim().take(240),
                confidence = 0.85f,
                updatedAtMillis = now,
            ),
        )
        if (!relation.isNullOrBlank() && !targetName.isNullOrBlank()) {
            val tType = targetType?.trim()?.uppercase()?.take(32)?.ifEmpty { "CONCEPT" } ?: "CONCEPT"
            val dstId = normalizeEntityId(targetName, tType)
            dao.upsertKgEntity(
                KnowledgeEntityEntity(
                    id = dstId,
                    name = targetName.trim().take(80),
                    entityType = tType,
                    summary = targetSummary?.trim()?.take(240).orEmpty(),
                    confidence = 0.8f,
                    updatedAtMillis = now,
                ),
            )
            val edgeId = "$srcId|${relation.trim().uppercase().take(32)}|$dstId"
            dao.upsertKgEdge(
                KnowledgeEdgeEntity(
                    id = edgeId,
                    sourceEntityId = srcId,
                    relation = relation.trim().uppercase().take(32),
                    targetEntityId = dstId,
                    weight = 1.0f,
                    updatedAtMillis = now,
                ),
            )
        }
    }

    suspend fun deleteKnowledgeEntity(entityId: String): Result<Unit> = runDb {
        dao.deleteKgEdgesForEntity(entityId)
        dao.deleteKgEntity(entityId)
    }

    // --- Declarative Sandbox Plugins ---

    fun observePlugins(): Flow<List<SandboxPluginItem>> = dao.observePlugins().map { list ->
        list.map {
            SandboxPluginItem(
                id = it.id,
                name = it.name,
                description = it.description,
                pluginType = PluginType.fromWire(it.pluginType),
                endpointOrAction = it.endpointOrAction,
                templatePayload = it.templatePayload,
                enabled = it.enabled,
                createdAtMillis = it.createdAtMillis,
                updatedAtMillis = it.updatedAtMillis,
            )
        }
    }

    suspend fun savePlugin(
        existingId: String? = null,
        name: String,
        description: String,
        pluginType: PluginType,
        endpointOrAction: String,
        templatePayload: String,
        enabled: Boolean = true,
    ): Result<Unit> = runDb {
        val safeName = name.trim().take(80)
        val safeEndpoint = endpointOrAction.trim().take(500)
        require(safeName.isNotEmpty() && safeEndpoint.isNotEmpty())
        val now = System.currentTimeMillis()
        dao.upsertPlugin(
            PluginDefinitionEntity(
                id = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                name = safeName,
                description = description.trim().take(240),
                pluginType = pluginType.wire,
                endpointOrAction = safeEndpoint,
                templatePayload = templatePayload.trim().take(2000),
                enabled = enabled,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
    }

    suspend fun setPluginEnabled(pluginId: String, enabled: Boolean): Result<Unit> = runDb {
        dao.setPluginEnabled(pluginId, enabled, System.currentTimeMillis())
    }

    suspend fun deletePlugin(pluginId: String): Result<Unit> = runDb { dao.deletePlugin(pluginId) }

    // --- Opt-in Captured Notifications ---

    fun observeCapturedNotifications(): Flow<List<CapturedNotificationItem>> =
        dao.observeCapturedNotifications().map { list ->
            list.map {
                CapturedNotificationItem(
                    id = it.id,
                    packageName = it.packageName,
                    appLabel = it.appLabel,
                    title = it.title,
                    text = it.text,
                    canReply = it.canReply,
                    postedAtMillis = it.postedAtMillis,
                )
            }
        }

    suspend fun recordCapturedNotification(item: CapturedNotificationItem): Result<Unit> = runDb {
        dao.upsertCapturedNotification(
            CapturedNotificationEntity(
                id = item.id,
                packageName = item.packageName.take(120),
                appLabel = item.appLabel.take(60),
                title = item.title.take(140),
                text = item.text.take(600),
                canReply = item.canReply,
                postedAtMillis = item.postedAtMillis,
            ),
        )
    }

    suspend fun deleteCapturedNotification(id: String): Result<Unit> = runDb {
        dao.deleteCapturedNotification(id)
    }

    suspend fun clearCapturedNotifications(): Result<Unit> = runDb {
        dao.clearCapturedNotifications()
    }

    private fun normalizeEntityId(name: String, type: String): String {
        val cleanName = name.trim().lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "_").trim('_').take(48)
        return "${type.trim().uppercase()}|${cleanName.ifEmpty { "node" }}"
    }

    private fun encodeAgentSteps(steps: List<AgentStepItem>): String {
        val arr = JSONArray()
        steps.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("i", s.stepIndex)
                    put("t", s.toolName)
                    put("s", s.summary)
                    put("a", s.requiresApproval)
                    put("st", s.status.name)
                    put("d", s.detail)
                },
            )
        }
        return arr.toString()
    }

    private fun decodeAgentSteps(json: String): List<AgentStepItem> = runCatching {
        val arr = JSONArray(json)
        buildList {
            for (idx in 0 until arr.length()) {
                val obj = arr.getJSONObject(idx)
                add(
                    AgentStepItem(
                        stepIndex = obj.optInt("i", idx),
                        toolName = obj.optString("t", ""),
                        summary = obj.optString("s", ""),
                        requiresApproval = obj.optBoolean("a", false),
                        status = runCatching { AgentStepStatus.valueOf(obj.optString("st", "PENDING")) }
                            .getOrDefault(AgentStepStatus.PENDING),
                        detail = obj.optString("d", ""),
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())

    private inline fun <T> runDb(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Local database operation failed", e)
        Result.failure(e)
    }
}
