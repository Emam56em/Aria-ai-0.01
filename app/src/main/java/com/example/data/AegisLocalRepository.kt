package com.example.data

import android.util.Log
import com.example.data.local.AegisDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MissionEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ProtocolEntity
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.MissionItem
import com.example.model.MissionPriority
import com.example.model.NoteItem
import com.example.model.ProtocolIconKey
import com.example.model.ProtocolItem
import com.example.model.TacticalActionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private const val TAG = "AegisLocalRepo"

class AegisLocalRepository(private val dao: AegisDao) {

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
        list.map {
            MemoryItem(
                id = it.id,
                title = it.title,
                content = it.content,
                category = it.category,
                pinned = it.pinned,
                source = it.source,
                createdAtMillis = it.createdAtMillis,
                updatedAtMillis = it.updatedAtMillis,
            )
        }
    }

    suspend fun addMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean = false,
        source: String = "MANUAL",
    ): Result<Unit> = runDb {
        val safeTitle = title.trim().take(100)
        val safeContent = content.trim().take(1000)
        require(safeTitle.isNotEmpty() && safeContent.isNotEmpty())
        val now = System.currentTimeMillis()
        dao.insertMemory(
            MemoryEntity(
                id = UUID.randomUUID().toString(),
                title = safeTitle,
                content = safeContent,
                category = category.wire,
                pinned = pinned,
                source = if (source == "AI") "AI" else "MANUAL",
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
    }

    suspend fun updateMemory(
        memoryId: String,
        title: String,
        content: String,
        category: MemoryCategory,
        pinned: Boolean,
    ): Result<Unit> = runDb {
        val safeTitle = title.trim().take(100)
        val safeContent = content.trim().take(1000)
        require(safeTitle.isNotEmpty() && safeContent.isNotEmpty())
        dao.updateMemory(memoryId, safeTitle, safeContent, category.wire, pinned, System.currentTimeMillis())
    }

    suspend fun toggleMemoryPin(memoryId: String, pinned: Boolean): Result<Unit> = runDb {
        dao.updateMemoryPin(memoryId, pinned, System.currentTimeMillis())
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> = runDb {
        dao.deleteMemory(memoryId)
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

    private inline fun <T> runDb(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Local database operation failed", e)
        Result.failure(e)
    }
}
