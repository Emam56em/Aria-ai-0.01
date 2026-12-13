package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ActionDirectiveParser
import com.example.data.AegisLocalRepository
import com.example.data.local.AegisDatabase
import com.example.model.TacticalActionType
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
    fun migration1To2_preservesAllV1DataAndEnablesNotes() = runBlocking {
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

        // 2. Open with Room at version 2 using explicit MIGRATION_1_2 (no destructive fallback).
        val migrated = Room.databaseBuilder(context, AegisDatabase::class.java, dbName)
            .addMigrations(AegisDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        db = migrated
        val repo = AegisLocalRepository(migrated.dao())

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

        // 6. Verify CASCADE delete removes thread's messages.
        assertTrue(repo.deleteThread("t1").isSuccess)
        assertTrue(repo.observeMessages("t1").first().isEmpty())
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

    @Test
    fun wakeWordParser_handlesEnglishBengaliAndNonMatches() {
        assertEquals("", ActionDirectiveParser.extractWakeWordCommand("Hello Aria"))
        assertEquals("turn on flashlight", ActionDirectiveParser.extractWakeWordCommand("Hey Aria, turn on flashlight"))
        assertEquals("open maps", ActionDirectiveParser.extractWakeWordCommand("Aria open maps"))
        assertEquals("", ActionDirectiveParser.extractWakeWordCommand("হ্যালো আরিয়া"))
        assertEquals("আজকের আবহাওয়া বলো", ActionDirectiveParser.extractWakeWordCommand("হ্যালো আরিয়া, আজকের আবহাওয়া বলো"))
        assertNull(ActionDirectiveParser.extractWakeWordCommand("random background conversation"))
    }
}
