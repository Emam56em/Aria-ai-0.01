package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AgentOrchestrator
import com.example.ai.AgentToolBridge
import com.example.ai.MultiProviderBrain
import com.example.data.AegisAiRepository
import com.example.data.AegisLocalRepository
import com.example.data.local.AegisDatabase
import com.example.model.AegisLanguage
import com.example.model.AgentStepStatus
import com.example.model.AiProviderChoice
import com.example.model.DeviceTelemetry
import com.example.model.KnowledgeEntityItem
import com.example.model.MemoryItem
import com.example.model.PluginType
import com.example.model.SandboxPluginItem
import com.example.plugins.PluginExecutionResult
import com.example.plugins.SandboxPluginEngine
import com.example.security.AesGcmSecretKeyCipher
import com.example.security.EncryptedSecretVault
import com.example.security.PermissionAuditManager
import com.example.system.PdfToolManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AegisUpgradeTests {

    private lateinit var context: Context
    private lateinit var db: AegisDatabase
    private lateinit var cipher: AesGcmSecretKeyCipher
    private lateinit var repo: AegisLocalRepository
    private lateinit var vault: EncryptedSecretVault

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AegisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        cipher = AesGcmSecretKeyCipher()
        repo = AegisLocalRepository(db.dao(), cipher)
        vault = EncryptedSecretVault(context, cipher)
        vault.clearApiKey(AiProviderChoice.OPENAI)
        vault.clearApiKey(AiProviderChoice.CLAUDE)
    }

    @After
    fun tearDown() {
        vault.clearApiKey(AiProviderChoice.OPENAI)
        vault.clearApiKey(AiProviderChoice.CLAUDE)
        db.close()
    }

    @Test
    fun encryptedSecretVault_encryptsMasksAndRejectsShortKeys() {
        val rawPlain = "aegis-secret-payload-bn-বাংলা-2026"
        val enc1 = cipher.encrypt(rawPlain)
        val enc2 = cipher.encrypt(rawPlain)
        assertTrue(enc1.startsWith("v1:"))
        assertNotEquals(enc1, enc2)
        assertEquals(rawPlain, cipher.decrypt(enc1))

        assertTrue(vault.saveApiKey(AiProviderChoice.OPENAI, "short").isFailure)
        assertTrue(vault.saveApiKey(AiProviderChoice.OPENAI, "sk-test-1234567890abcdef").isSuccess)
        assertTrue(vault.saveApiKey(AiProviderChoice.CLAUDE, "sk-ant-api03-abcdef987654").isSuccess)

        val status = vault.status.value
        assertTrue(status.hasOpenAiKey)
        assertTrue(status.hasClaudeKey)
        assertTrue(status.openAiMasked?.contains("••••") == true)
        assertTrue(status.claudeMasked?.contains("••••") == true)
        assertEquals("sk-test-1234567890abcdef", vault.getApiKey(AiProviderChoice.OPENAI))
        assertEquals("sk-ant-api03-abcdef987654", vault.getApiKey(AiProviderChoice.CLAUDE))

        vault.clearApiKey(AiProviderChoice.OPENAI)
        assertFalse(vault.hasKey(AiProviderChoice.OPENAI))
        assertNull(vault.getApiKey(AiProviderChoice.OPENAI))
    }

    @Test
    fun sandboxPluginEngine_blocksSsrfAndExpandsPromptMacro() {
        runBlocking(Dispatchers.Default) {
        val engine = SandboxPluginEngine(
            context = context,
            dnsResolver = { host ->
                when (host) {
                    "api.example.com" -> arrayOf(InetAddress.getByAddress(host, byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34)))
                    "internal.corp" -> arrayOf(InetAddress.getByAddress(host, byteArrayOf(10, 0, 0, 12)))
                    "metadata.cloud" -> arrayOf(InetAddress.getByAddress(host, byteArrayOf(169.toByte(), 254.toByte(), 169.toByte(), 254.toByte())))
                    "lan.home" -> arrayOf(InetAddress.getByAddress(host, byteArrayOf(192.toByte(), 168.toByte(), 1, 50)))
                    "v6ula.internal" -> arrayOf(InetAddress.getByName("fc00::1"))
                    else -> arrayOf(InetAddress.getByAddress(host, byteArrayOf(127, 0, 0, 1)))
                }
            },
        )

        assertTrue(engine.validateHttpsEndpoint("http://api.example.com/hook").isFailure)
        assertTrue(engine.validateHttpsEndpoint("https://localhost/hook").isFailure)
        assertTrue(engine.validateHttpsEndpoint("https://127.0.0.1/hook").isFailure)
        assertTrue(engine.validateHttpsEndpoint("https://internal.corp/hook").isFailure)
        assertTrue(engine.validateHttpsEndpoint("https://metadata.cloud/latest").isFailure)
        assertTrue(engine.validateHttpsEndpoint("https://lan.home/admin").isFailure)
        assertTrue(engine.validateHttpsEndpoint("https://v6ula.internal/hook").isFailure)

        val valid = engine.validateHttpsEndpoint("https://api.example.com/hook")
        assertTrue(valid.isSuccess)

        val macro = SandboxPluginItem(
            id = UUID.randomUUID().toString(),
            name = "Daily Summary",
            description = "Summarize tasks",
            pluginType = PluginType.PROMPT_MACRO,
            endpointOrAction = "PROMPT",
            templatePayload = "Create an executive brief for: {{input}}",
            enabled = true,
        )
        val macroResult = engine.executePlugin(macro, "Quarterly Android release", AegisLanguage.EN).getOrThrow()
        assertTrue(macroResult is PluginExecutionResult.PromptMacroResult)
        assertEquals(
            "Create an executive brief for: Quarterly Android release",
            (macroResult as PluginExecutionResult.PromptMacroResult).expandedPrompt,
        )
        }
    }

    @Test
    fun multiProviderBrain_routesProvidersAndGeneratesOfflineReplies() {
        val brain = MultiProviderBrain(geminiRepo = AegisAiRepository(), secretVault = vault)

        // Without OpenAI/Claude keys configured, routes safely fall back to Gemini; offline forces LOCAL
        assertEquals(
            AiProviderChoice.GEMINI,
            brain.resolveProviderRoute(AiProviderChoice.OPENAI, online = true, hasMediaAttachment = false),
        )
        assertEquals(
            AiProviderChoice.OFFLINE,
            brain.resolveProviderRoute(AiProviderChoice.GEMINI, online = false, hasMediaAttachment = false),
        )

        vault.saveApiKey(AiProviderChoice.OPENAI, "sk-route-test-1234567890")
        assertEquals(
            AiProviderChoice.OPENAI,
            brain.resolveProviderRoute(AiProviderChoice.OPENAI, online = true, hasMediaAttachment = false),
        )
        // Media attachments always route to multimodal Gemini
        assertEquals(
            AiProviderChoice.GEMINI,
            brain.resolveProviderRoute(AiProviderChoice.OPENAI, online = true, hasMediaAttachment = true),
        )

        val telemetry = DeviceTelemetry(
            batteryPercent = 82,
            charging = true,
            ramUsedGb = 3.2f,
            ramTotalGb = 8.0f,
            ramPercent = 40,
            storageFreeGb = 42.5f,
            networkLabel = "OFFLINE",
            online = false,
            formattedTime = "10:15 AM",
        )

        val flashlightReply = brain.generateOfflineReply(
            prompt = "Turn flashlight on",
            callSign = "Commander",
            language = AegisLanguage.EN,
            telemetry = telemetry,
            memories = emptyList(),
            missions = emptyList(),
            notes = emptyList(),
            kgEntities = emptyList(),
            kgEdges = emptyList(),
        )
        assertTrue(flashlightReply.contains("[[ACTION|FLASHLIGHT|"))

        val telemetryReply = brain.generateOfflineReply(
            prompt = "Check battery and RAM status",
            callSign = "Commander",
            language = AegisLanguage.EN,
            telemetry = telemetry,
            memories = emptyList(),
            missions = emptyList(),
            notes = emptyList(),
            kgEntities = emptyList(),
            kgEdges = emptyList(),
        )
        assertTrue(telemetryReply.contains("82%"))
        assertTrue(telemetryReply.contains("40%"))

        val searchReply = brain.generateOfflineReply(
            prompt = "Aegis milestone",
            callSign = "Commander",
            language = AegisLanguage.EN,
            telemetry = telemetry,
            memories = listOf(MemoryItem(id = "1", title = "Aegis roadmap", content = "Target milestone v4 release")),
            missions = emptyList(),
            notes = emptyList(),
            kgEntities = listOf(KnowledgeEntityItem(id = "kg1", name = "Aegis", entityType = "PROJECT", summary = "Milestone target")),
            kgEdges = emptyList(),
        )
        assertTrue(searchReply.contains("Target milestone v4 release"))
        assertTrue(searchReply.contains("Aegis (PROJECT)"))
    }

    @Test
    fun agentOrchestrator_gatesSensitiveToolsAndRecoversFailures() {
        runBlocking(Dispatchers.Default) {
        kotlinx.coroutines.withTimeout(15_000L) {
            val audit = PermissionAuditManager(context) { eventType, target, decision, detail ->
                repo.logAuditEvent(eventType, target, decision, detail)
            }
            val bridgeCalls = mutableListOf<String>()
            val fakeBridge = object : AgentToolBridge {
                override suspend fun executeTool(
                    toolName: String,
                    title: String,
                    detail: String,
                    extra: String,
                    language: AegisLanguage,
                ): Result<String> {
                    bridgeCalls += toolName
                    return if (toolName == "SET_ALARM") {
                        Result.failure(IllegalStateException("Clock permission unavailable in test"))
                    } else {
                        Result.success("Executed $toolName ($detail)")
                    }
                }
            }
            val orchestrator = AgentOrchestrator(
                localRepo = repo,
                permissionAudit = audit,
                toolBridge = fakeBridge,
                plannerModelFn = { _ ->
                    """
                    {
                      "steps": [
                        {"toolName": "DIAL_CALL", "title": "Call Support", "detail": "+8801700000000", "extra": ""},
                        {"toolName": "SET_ALARM", "title": "Morning Alarm", "detail": "07:00", "extra": ""}
                      ]
                    }
                    """.trimIndent()
                },
            )

            // Scenario A: User approves DIAL_CALL, SET_ALARM fails -> RECOVERED into Notes
            val runDeferred = async {
                orchestrator.runGoal(
                    goal = "Call +8801700000000 and set alarm 07:00",
                    language = AegisLanguage.EN,
                    online = true,
                    providerChoice = AiProviderChoice.GEMINI,
                )
            }
            while (audit.pendingApproval.value?.toolName != "DIAL_CALL" && !runDeferred.isCompleted) {
                delay(10)
            }
            assertEquals("DIAL_CALL", audit.pendingApproval.value?.toolName)
            audit.resolveApproval(true)
            while (audit.pendingApproval.value?.toolName != "SET_ALARM" && !runDeferred.isCompleted) {
                delay(10)
            }
            assertEquals("SET_ALARM", audit.pendingApproval.value?.toolName)
            audit.resolveApproval(true)
            val runA = runDeferred.await()

            assertTrue(bridgeCalls.contains("DIAL_CALL"))
            assertEquals(AgentStepStatus.VERIFIED, runA.steps[0].status)
            assertEquals(AgentStepStatus.RECOVERED, runA.steps[1].status)
            assertTrue(repo.observeNotes().first().any { it.title.contains("Recovery:") })
            assertEquals(1, repo.observeAgentRuns().first().size)
            assertTrue(repo.observeAuditEvents().first().any { it.target == "DIAL_CALL" && it.decision == "APPROVED" })

            // Scenario B: User declines DIAL_CALL -> step skipped cleanly
            bridgeCalls.clear()
            val declinedDeferred = async {
                orchestrator.runGoal(
                    goal = "Call +8801700000000",
                    language = AegisLanguage.EN,
                    online = false,
                    providerChoice = AiProviderChoice.OFFLINE,
                )
            }
            while (audit.pendingApproval.value == null && !declinedDeferred.isCompleted) {
                delay(10)
            }
            assertEquals("DIAL_CALL", audit.pendingApproval.value?.toolName)
            audit.resolveApproval(false)
            val runB = declinedDeferred.await()
            assertFalse(bridgeCalls.contains("DIAL_CALL"))
            assertEquals(AgentStepStatus.SKIPPED, runB.steps.first().status)
        }
        }
    }

    @Test
    fun pdfToolManager_generatesMultiPagePdfWithValidHeader() {
        runBlocking(Dispatchers.Default) {
        val longBody = (1..85).joinToString("\n\n") { idx ->
            "Section $idx: Aegis AI automated verification report entry covering encrypted memory, agent timeline, and device health diagnostics."
        }
        val file = PdfToolManager.generatePdfFile(
            context = context,
            title = "Aegis Verification Report",
            bodyText = longBody,
        ).getOrThrow()

        assertTrue(file.exists())
        assertTrue(file.length() > 1000L)
        val header = file.inputStream().use { stream ->
            val buf = ByteArray(4)
            stream.read(buf)
            String(buf, Charsets.US_ASCII)
        }
        assertEquals("%PDF", header)
        file.delete()
        }
    }
}
