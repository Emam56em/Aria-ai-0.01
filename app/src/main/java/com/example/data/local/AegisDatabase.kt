package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

const val ARIA_DB_NAME = "aegis_ai_local.db"
const val ARIA_DB_VERSION = 4

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val lastPreview: String,
    val messageCount: Long,
    val pinned: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatThreadEntity::class,
            parentColumns = ["id"],
            childColumns = ["threadId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["threadId", "createdAtMillis"])],
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val threadId: String,
    val role: String,
    val text: String,
    val hasAttachment: Boolean,
    val attachmentLabel: String?,
    val modelTag: String?,
    val actionType: String?,
    val actionSummary: String?,
    val createdAtMillis: Long,
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val category: String,
    val pinned: Boolean,
    val source: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val isSensitive: Boolean = false,
    val encryptedPayload: String? = null,
)

@Entity(tableName = "missions")
data class MissionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String,
    val priority: String,
    val completed: Boolean,
    val dueLabel: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(tableName = "protocols")
data class ProtocolEntity(
    @PrimaryKey val id: String,
    val codeName: String,
    val title: String,
    val promptTemplate: String,
    val iconKey: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "notes",
    indices = [Index(value = ["pinned", "updatedAtMillis"])],
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val pinned: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "routine_signals",
    indices = [Index(value = ["timeBucket", "updatedAtMillis"])],
)
data class RoutineSignalEntity(
    @PrimaryKey val id: String,
    val timeBucket: String,
    val typicalHour24: Int,
    val dayMask: String,
    val activitySummary: String,
    val preferenceNote: String,
    val occurrences: Int,
    val lastSeenDayKey: String,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "audit_events",
    indices = [Index(value = ["createdAtMillis"])],
)
data class AuditEventEntity(
    @PrimaryKey val id: String,
    val eventType: String,
    val target: String,
    val decision: String,
    val detail: String,
    val createdAtMillis: Long,
)

@Entity(
    tableName = "agent_runs",
    indices = [Index(value = ["updatedAtMillis"])],
)
data class AgentRunEntity(
    @PrimaryKey val id: String,
    val goal: String,
    val providerTag: String,
    val status: String,
    val stepsJson: String,
    val finalResult: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "kg_entities",
    indices = [Index(value = ["name", "entityType"])],
)
data class KnowledgeEntityEntity(
    @PrimaryKey val id: String,
    val name: String,
    val entityType: String,
    val summary: String,
    val confidence: Float,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "kg_edges",
    indices = [Index(value = ["sourceEntityId", "targetEntityId"])],
)
data class KnowledgeEdgeEntity(
    @PrimaryKey val id: String,
    val sourceEntityId: String,
    val relation: String,
    val targetEntityId: String,
    val weight: Float,
    val updatedAtMillis: Long,
)

@Entity(tableName = "plugin_definitions")
data class PluginDefinitionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val pluginType: String,
    val endpointOrAction: String,
    val templatePayload: String,
    val enabled: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Entity(
    tableName = "captured_notifications",
    indices = [Index(value = ["postedAtMillis"])],
)
data class CapturedNotificationEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val canReply: Boolean,
    val postedAtMillis: Long,
)

@Dao
interface AegisDao {
    // Threads
    @Query("SELECT * FROM chat_threads ORDER BY pinned DESC, updatedAtMillis DESC")
    fun observeThreads(): Flow<List<ChatThreadEntity>>

    @Query(
        """
        SELECT DISTINCT t.* FROM chat_threads t
        LEFT JOIN chat_messages m ON m.threadId = t.id
        WHERE t.title LIKE '%' || :query || '%'
           OR t.lastPreview LIKE '%' || :query || '%'
           OR m.text LIKE '%' || :query || '%'
        ORDER BY t.pinned DESC, t.updatedAtMillis DESC
        """,
    )
    suspend fun searchThreads(query: String): List<ChatThreadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThread(thread: ChatThreadEntity)

    @Query(
        "UPDATE chat_threads SET lastPreview = :preview, messageCount = :count, updatedAtMillis = :updatedAt WHERE id = :threadId",
    )
    suspend fun updateThreadActivity(threadId: String, preview: String, count: Long, updatedAt: Long)

    @Query(
        "UPDATE chat_threads SET title = :title, lastPreview = :preview, messageCount = :count, updatedAtMillis = :updatedAt WHERE id = :threadId",
    )
    suspend fun updateThreadActivityWithTitle(
        threadId: String,
        title: String,
        preview: String,
        count: Long,
        updatedAt: Long,
    )

    @Query("UPDATE chat_threads SET pinned = :pinned, updatedAtMillis = :updatedAt WHERE id = :threadId")
    suspend fun updateThreadPin(threadId: String, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE chat_threads SET title = :title, updatedAtMillis = :updatedAt WHERE id = :threadId")
    suspend fun renameThread(threadId: String, title: String, updatedAt: Long)

    @Query("DELETE FROM chat_threads WHERE id = :threadId")
    suspend fun deleteThread(threadId: String)

    // Messages
    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAtMillis ASC")
    fun observeMessages(threadId: String): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Transaction
    suspend fun appendMessageAndUpdateThread(
        message: ChatMessageEntity,
        preview: String,
        newCount: Long,
        updatedTitle: String?,
    ) {
        insertMessage(message)
        if (!updatedTitle.isNullOrBlank()) {
            updateThreadActivityWithTitle(message.threadId, updatedTitle, preview, newCount, message.createdAtMillis)
        } else {
            updateThreadActivity(message.threadId, preview, newCount, message.createdAtMillis)
        }
    }

    // Memories
    @Query("SELECT * FROM memories ORDER BY pinned DESC, updatedAtMillis DESC")
    fun observeMemories(): Flow<List<MemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity)

    @Query(
        "UPDATE memories SET title = :title, content = :content, category = :category, pinned = :pinned, isSensitive = :isSensitive, encryptedPayload = :encryptedPayload, updatedAtMillis = :updatedAt WHERE id = :id",
    )
    suspend fun updateMemory(
        id: String,
        title: String,
        content: String,
        category: String,
        pinned: Boolean,
        isSensitive: Boolean,
        encryptedPayload: String?,
        updatedAt: Long,
    )

    @Query("UPDATE memories SET pinned = :pinned, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateMemoryPin(id: String, pinned: Boolean, updatedAt: Long)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemory(id: String)

    // Missions & Reminders
    @Query("SELECT * FROM missions ORDER BY completed ASC, createdAtMillis DESC")
    fun observeMissions(): Flow<List<MissionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMission(mission: MissionEntity)

    @Query("UPDATE missions SET completed = :completed, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateMissionCompleted(id: String, completed: Boolean, updatedAt: Long)

    @Query(
        "UPDATE missions SET title = :title, notes = :notes, priority = :priority, dueLabel = :dueLabel, completed = :completed, updatedAtMillis = :updatedAt WHERE id = :id",
    )
    suspend fun updateMission(
        id: String,
        title: String,
        notes: String,
        priority: String,
        dueLabel: String?,
        completed: Boolean,
        updatedAt: Long,
    )

    @Query("DELETE FROM missions WHERE id = :id")
    suspend fun deleteMission(id: String)

    // Notes
    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAtMillis DESC")
    fun observeNotes(): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity)

    @Query("UPDATE notes SET title = :title, body = :body, pinned = :pinned, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateNote(id: String, title: String, body: String, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET pinned = :pinned, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateNotePin(id: String, pinned: Boolean, updatedAt: Long)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: String)

    // Protocols
    @Query("SELECT * FROM protocols ORDER BY createdAtMillis DESC")
    fun observeProtocols(): Flow<List<ProtocolEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProtocol(protocol: ProtocolEntity)

    @Query(
        "UPDATE protocols SET codeName = :codeName, title = :title, promptTemplate = :promptTemplate, iconKey = :iconKey, updatedAtMillis = :updatedAt WHERE id = :id",
    )
    suspend fun updateProtocol(
        id: String,
        codeName: String,
        title: String,
        promptTemplate: String,
        iconKey: String,
        updatedAt: Long,
    )

    @Query("DELETE FROM protocols WHERE id = :id")
    suspend fun deleteProtocol(id: String)

    // Day-by-Day Adaptive Routine Signals
    @Query("SELECT * FROM routine_signals ORDER BY occurrences DESC, updatedAtMillis DESC")
    fun observeRoutineSignals(): Flow<List<RoutineSignalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutineSignal(signal: RoutineSignalEntity)

    @Query("DELETE FROM routine_signals WHERE id = :id")
    suspend fun deleteRoutineSignal(id: String)

    // Security Audit Events
    @Query("SELECT * FROM audit_events ORDER BY createdAtMillis DESC LIMIT 100")
    fun observeAuditEvents(): Flow<List<AuditEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditEvent(event: AuditEventEntity)

    @Query("DELETE FROM audit_events")
    suspend fun clearAuditEvents()

    // Autonomous Agent Execution History
    @Query("SELECT * FROM agent_runs ORDER BY updatedAtMillis DESC LIMIT 40")
    fun observeAgentRuns(): Flow<List<AgentRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgentRun(run: AgentRunEntity)

    @Query("DELETE FROM agent_runs WHERE id = :id")
    suspend fun deleteAgentRun(id: String)

    // Personal Knowledge Graph
    @Query("SELECT * FROM kg_entities ORDER BY confidence DESC, updatedAtMillis DESC")
    fun observeKgEntities(): Flow<List<KnowledgeEntityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKgEntity(entity: KnowledgeEntityEntity)

    @Query("DELETE FROM kg_entities WHERE id = :id")
    suspend fun deleteKgEntity(id: String)

    @Query("SELECT * FROM kg_edges ORDER BY weight DESC, updatedAtMillis DESC")
    fun observeKgEdges(): Flow<List<KnowledgeEdgeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKgEdge(edge: KnowledgeEdgeEntity)

    @Query("DELETE FROM kg_edges WHERE id = :id OR sourceEntityId = :id OR targetEntityId = :id")
    suspend fun deleteKgEdgesForEntity(id: String)

    // Declarative Sandbox Plugins
    @Query("SELECT * FROM plugin_definitions ORDER BY updatedAtMillis DESC")
    fun observePlugins(): Flow<List<PluginDefinitionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlugin(plugin: PluginDefinitionEntity)

    @Query("UPDATE plugin_definitions SET enabled = :enabled, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun setPluginEnabled(id: String, enabled: Boolean, updatedAt: Long)

    @Query("DELETE FROM plugin_definitions WHERE id = :id")
    suspend fun deletePlugin(id: String)

    // Opt-in Captured Notifications
    @Query("SELECT * FROM captured_notifications ORDER BY postedAtMillis DESC LIMIT 60")
    fun observeCapturedNotifications(): Flow<List<CapturedNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCapturedNotification(item: CapturedNotificationEntity)

    @Query("DELETE FROM captured_notifications WHERE id = :id")
    suspend fun deleteCapturedNotification(id: String)

    @Query("DELETE FROM captured_notifications")
    suspend fun clearCapturedNotifications()
}

@Database(
    entities = [
        ChatThreadEntity::class,
        ChatMessageEntity::class,
        MemoryEntity::class,
        MissionEntity::class,
        ProtocolEntity::class,
        NoteEntity::class,
        RoutineSignalEntity::class,
        AuditEventEntity::class,
        AgentRunEntity::class,
        KnowledgeEntityEntity::class,
        KnowledgeEdgeEntity::class,
        PluginDefinitionEntity::class,
        CapturedNotificationEntity::class,
    ],
    version = ARIA_DB_VERSION,
    exportSchema = false,
)
abstract class AegisDatabase : RoomDatabase() {
    abstract fun dao(): AegisDao

    companion object {
        @Volatile
        private var instance: AegisDatabase? = null

        /** Explicit non-destructive migration preserving all v1 chat history, memories, missions, and protocols. */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notes` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `pinned` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notes_pinned_updatedAtMillis` ON `notes` (`pinned`, `updatedAtMillis`)",
                )
            }
        }

        /** Explicit non-destructive migration adding day-by-day behavioral routine signals while preserving all v2 data. */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routine_signals` (
                        `id` TEXT NOT NULL,
                        `timeBucket` TEXT NOT NULL,
                        `typicalHour24` INTEGER NOT NULL,
                        `dayMask` TEXT NOT NULL,
                        `activitySummary` TEXT NOT NULL,
                        `preferenceNote` TEXT NOT NULL,
                        `occurrences` INTEGER NOT NULL,
                        `lastSeenDayKey` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_routine_signals_timeBucket_updatedAtMillis` ON `routine_signals` (`timeBucket`, `updatedAtMillis`)",
                )
            }
        }

        /** Explicit non-destructive v3->v4 migration adding encrypted memory columns, knowledge graph, agent runs, plugins, notifications & audit logs. */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `isSensitive` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `memories` ADD COLUMN `encryptedPayload` TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audit_events` (
                        `id` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `target` TEXT NOT NULL,
                        `decision` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_audit_events_createdAtMillis` ON `audit_events` (`createdAtMillis`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agent_runs` (
                        `id` TEXT NOT NULL,
                        `goal` TEXT NOT NULL,
                        `providerTag` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `stepsJson` TEXT NOT NULL,
                        `finalResult` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_agent_runs_updatedAtMillis` ON `agent_runs` (`updatedAtMillis`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `kg_entities` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `confidence` REAL NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_kg_entities_name_entityType` ON `kg_entities` (`name`, `entityType`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `kg_edges` (
                        `id` TEXT NOT NULL,
                        `sourceEntityId` TEXT NOT NULL,
                        `relation` TEXT NOT NULL,
                        `targetEntityId` TEXT NOT NULL,
                        `weight` REAL NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_kg_edges_sourceEntityId_targetEntityId` ON `kg_edges` (`sourceEntityId`, `targetEntityId`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `plugin_definitions` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `pluginType` TEXT NOT NULL,
                        `endpointOrAction` TEXT NOT NULL,
                        `templatePayload` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `captured_notifications` (
                        `id` TEXT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `canReply` INTEGER NOT NULL,
                        `postedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_captured_notifications_postedAtMillis` ON `captured_notifications` (`postedAtMillis`)",
                )
            }
        }

        fun getInstance(context: Context): AegisDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AegisDatabase::class.java,
                    ARIA_DB_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
