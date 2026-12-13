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
const val ARIA_DB_VERSION = 2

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
        "UPDATE memories SET title = :title, content = :content, category = :category, pinned = :pinned, updatedAtMillis = :updatedAt WHERE id = :id",
    )
    suspend fun updateMemory(
        id: String,
        title: String,
        content: String,
        category: String,
        pinned: Boolean,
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
}

@Database(
    entities = [
        ChatThreadEntity::class,
        ChatMessageEntity::class,
        MemoryEntity::class,
        MissionEntity::class,
        ProtocolEntity::class,
        NoteEntity::class,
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

        fun getInstance(context: Context): AegisDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AegisDatabase::class.java,
                    ARIA_DB_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
