package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ActionDirectiveParser
import com.example.data.AegisLocalRepository
import com.example.data.local.AegisDatabase
import com.example.model.TacticalActionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AriaDatabaseMigrationTest {

    private lateinit var context: Context
    private lateinit var dbName: String
    private var db: AegisDatabase? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbName = "aria_migration_test_${UUID.randomUUID()}.db"
    }

    @After
    fun tearDown() {
        db?.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun migration1To2_preservesAllV1DataAndEnablesNotes() {
        runBlocking(Dispatchers.Default) {
        // 1. Seed a genuine SQLite version 1 database matching AegisDatabase v1 schema.
        val dbFile: File = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            sqlite.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `chat_threads` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `lastPreview` TEXT NOT NULL,
                    `messageCount` INTEGER NOT NULL,
                    `pinned` INTEGER NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `chat_messages` (
                    `id` TEXT NOT NULL,
                    `threadId` TEXT NOT NULL,
                    `role` TEXT NOT NULL,
                    `text` TEXT NOT NULL,
                    `hasAttachment` INTEGER NOT NULL,
                    `attachmentLabel` TEXT,
                    `modelTag` TEXT,
                    `actionType` TEXT,
                    `actionSummary` TEXT,
                    `createdAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`threadId`) REFERENCES `chat_threads`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_chat_messages_threadId_createdAtMillis` ON `chat_messages` (`threadId`, `createdAtMillis`)",
            )
            sqlite.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `memories` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `content` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `pinned` INTEGER NOT NULL,
                    `source` TEXT NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `missions` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `notes` TEXT NOT NULL,
                    `priority` TEXT NOT NULL,
                    `completed` INTEGER NOT NULL,
                    `dueLabel` TEXT,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `protocols` (
                    `id` TEXT NOT NULL,
                    `codeName` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `promptTemplate` TEXT NOT NULL,
                    `iconKey` TEXT NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent(),
            )

            sqlite.execSQL(
                "INSERT INTO chat_threads VALUES ('t1', 'বাংলা পরিকল্পনা', 'শেষ বার্তা', 1, 1, 1000, 2000)",
            )
            sqlite.execSQL(
                "INSERT INTO chat_messages VALUES ('m1', 't1', 'user', 'আমার অ্যান্ড্রয়েড প্রজেক্টের নাম আরিয়া', 0, NULL, NULL, NULL, NULL, 1500)",
            )
            sqlite.execSQL(
                "INSERT INTO memories VALUES ('mem1', 'পছন্দ', 'বাংলা ভাষা প্রথম অগ্রাধিকার', 'PREFERENCE', 1, 'MANUAL', 1000, 1000)",
            )
            sqlite.execSQL(
                "INSERT INTO missions VALUES ('mis1', 'রিলিজ চেক', 'সাইনড APK যাচাই', 'HIGH', 0, 'Tonight', 1000, 1000)",
            )
            sqlite.execSQL(
                "INSERT INTO protocols VALUES ('p1', 'AR-99', 'কাস্টম ব্রিফ', 'সংক্ষিপ্ত আপডেট দাও', 'BOLT', 1000, 1000)",
            )
            sqlite.version = 1
        } finally {
            sqlite.close()
        }

        // 2. Open with Room at version 4 using explicit MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4 (no destructive fallback).
        val migrated = Room.databaseBuilder(context, AegisDatabase::class.java, dbName)
            .addMigrations(
                AegisDatabase.MIGRATION_1_2,
                AegisDatabase.MIGRATION_2_3,
                AegisDatabase.MIGRATION_3_4,
            )
            .allowMainThreadQueries()
            .build()
        db = migrated
        val repo = AegisLocalRepository(migrated.dao(), com.example.security.AesGcmSecretKeyCipher())

        // 3. Assert all v1 rows remain intact verbatim.
        val threads = repo.observeThreads().first()
        assertEquals(1, threads.size)
        assertEquals("বাংলা পরিকল্পনা", threads.first().title)
        assertTrue(threads.first().pinned)

        val messages = repo.observeMessages("t1").first()
        assertEquals(1, messages.size)
        assertTrue(messages.first().text.contains("আরিয়া"))

        assertEquals(1, repo.observeMemories().first().size)
        assertEquals("বাংলা ভাষা প্রথম অগ্রাধিকার", repo.observeMemories().first().first().content)
        assertEquals(1, repo.observeMissions().first().size)
        assertEquals(1, repo.observeProtocols().first().size)

        // 4. Verify searchThreads searches inside message body text.
        val foundByBody = repo.searchThreads("আরিয়া").getOrThrow()
        assertEquals(1, foundByBody.size)
        assertEquals("t1", foundByBody.first().id)

        // 5. Verify new notes table CRUD + pin ordering.
        assertTrue(repo.addNote("First Note", "Body one", pinned = false).isSuccess)
        assertTrue(repo.addNote("Pinned Note", "জরুরি তথ্য", pinned = true).isSuccess)
        val notes = repo.observeNotes().first()
        assertEquals(2, notes.size)
        assertEquals("Pinned Note", notes.first().title)

        val targetId = notes.last().id
        assertTrue(repo.updateNote(targetId, "Updated Title", "Updated body", pinned = true).isSuccess)
        assertTrue(repo.observeNotes().first().any { it.title == "Updated Title" })
        assertTrue(repo.deleteNote(targetId).isSuccess)
        assertEquals(1, repo.observeNotes().first().size)

        // 6. Verify v3 routine_signals table & adaptive memory upsert deduplication across days.
        assertTrue(
            repo.recordRoutineObservation(
                timeBucket = "NIGHT",
                hour24 = 22,
                dayShortLabel = "Sun",
                dayKey = "2026-12-13",
                activitySummary = "Android app voice testing",
                preferenceNote = "Prefers sweet Bengali replies",
            ).isSuccess,
        )
        assertTrue(
            repo.recordRoutineObservation(
                timeBucket = "NIGHT",
                hour24 = 23,
                dayShortLabel = "Mon",
                dayKey = "2026-12-14",
                activitySummary = "Android app voice testing",
                preferenceNote = "",
            ).isSuccess,
        )
        val routines = repo.observeRoutineSignals().first()
        assertEquals(1, routines.size)
        assertEquals(2, routines.first().occurrences)
        assertTrue(routines.first().dayMask.contains("Mon"))

        assertTrue(
            repo.upsertAdaptiveMemory(
                targetMemoryId = null,
                title = "কাজের ধরণ",
                content = "সরাসরি কার্যকর কোড ও সমাধান পছন্দ করেন",
                category = com.example.model.MemoryCategory.WORK_STYLE,
                existingMemories = repo.observeMemories().first(),
            ).isSuccess,
        )
        assertTrue(
            repo.upsertAdaptiveMemory(
                targetMemoryId = null,
                title = "কাজের ধরণ",
                content = "সরাসরি কার্যকর সমাধান ও কোমল নারী কণ্ঠে কথা পছন্দ করেন",
                category = com.example.model.MemoryCategory.WORK_STYLE,
                existingMemories = repo.observeMemories().first(),
            ).isSuccess,
        )
        val workMemories = repo.observeMemories().first().filter {
            it.category == com.example.model.MemoryCategory.WORK_STYLE.wire
        }
        assertEquals(1, workMemories.size)
        assertTrue(workMemories.first().content.contains("কোমল নারী কণ্ঠে"))

        // 7. Verify v4 encrypted sensitive memory, Knowledge Graph, Audit Events, Plugins, Agent Runs, and Notifications.
        assertTrue(
            repo.addMemory(
                title = "Secret Vault PIN",
                content = "Bank locker code 9482",
                category = com.example.model.MemoryCategory.INTEL,
                pinned = true,
                source = "MANUAL",
                isSensitive = true,
            ).isSuccess,
        )
        val rawEntities = migrated.dao().observeMemories().first()
        val rawSecret = rawEntities.first { it.title == "Secret Vault PIN" }
        assertTrue(rawSecret.isSensitive)
        assertEquals("[ENCRYPTED]", rawSecret.content)
        assertTrue(rawSecret.encryptedPayload?.startsWith("v1:") == true)
        val decryptedSecret = repo.observeMemories().first().first { it.title == "Secret Vault PIN" }
        assertEquals("Bank locker code 9482", decryptedSecret.content)

        assertTrue(
            repo.upsertKnowledgeNodeAndRelation(
                sourceName = "Aegis AI",
                sourceType = "PROJECT",
                sourceSummary = "Personal Assistant Android Platform",
                relation = "USES",
                targetName = "Room v4",
                targetType = "TECH",
                targetSummary = "Local encrypted persistence",
            ).isSuccess,
        )
        assertEquals(2, repo.observeKgEntities().first().size)
        assertEquals(1, repo.observeKgEdges().first().size)

        assertTrue(
            repo.savePlugin(
                name = "Weather Hook",
                description = "Fetch forecast summary",
                pluginType = com.example.model.PluginType.PROMPT_MACRO,
                endpointOrAction = "Summarize forecast for {{input}}",
                templatePayload = "Summarize forecast for {{input}}",
            ).isSuccess,
        )
        assertEquals(1, repo.observePlugins().first().size)

        assertTrue(
            repo.recordCapturedNotification(
                com.example.model.CapturedNotificationItem(
                    id = "notif-1",
                    packageName = "com.example.chat",
                    appLabel = "Messenger",
                    title = "Rafi",
                    text = "Meet at 5 PM?",
                    canReply = true,
                    postedAtMillis = 123456L,
                ),
            ).isSuccess,
        )
        assertEquals(1, repo.observeCapturedNotifications().first().size)

        assertTrue(repo.logAuditEvent("PLUGIN", "Weather Hook", "ALLOWED", "Executed macro").isSuccess)
        assertEquals(1, repo.observeAuditEvents().first().size)

        // 8. Verify CASCADE delete removes thread's messages.
        assertTrue(repo.deleteThread("t1").isSuccess)
        assertTrue(repo.observeMessages("t1").first().isEmpty())
        }
    }

    @Test
    fun actionDirectiveParser_parsesDeviceTagsAndStripsStreamingTag() {
        val raw = "Wi-Fi সেটিংস খুলছি।\n[[ACTION|OPEN_SETTINGS|Wi-Fi Settings|wifi|]]"
        val parsed = ActionDirectiveParser.parseFinal(raw)
        assertEquals("Wi-Fi সেটিংস খুলছি।", parsed.displayText)
        assertNotNull(parsed.directive)
        assertEquals(TacticalActionType.OPEN_SETTINGS, parsed.directive?.type)
        assertEquals("wifi", parsed.directive?.detail)

        val partial = "হ্যালো [[ACTION|FLASHLIGHT|Tor"
        assertEquals("হ্যালো", ActionDirectiveParser.stripForStreaming(partial))

        val noteParsed = ActionDirectiveParser.parseFinal("নোট রাখা হলো।\n[[ACTION|NOTE|বাজার তালিকা|চাল, ডাল|]]")
        assertEquals(TacticalActionType.NOTE, noteParsed.directive?.type)
        assertEquals("বাজার তালিকা", noteParsed.directive?.title)
    }
}
