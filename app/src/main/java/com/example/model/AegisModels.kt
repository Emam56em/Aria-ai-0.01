package com.example.model

import android.graphics.Bitmap

enum class AegisTab {
    HOME,
    CORE,
    VISION,
    TOOLS,
    MISSIONS,
    VOICE,
    PHONE_CONTROL,
    PROTOCOLS,
    SYSTEM,
}

enum class CoreOrbState {
    IDLE,
    LISTENING,
    THINKING,
    STREAMING,
    SPEAKING,
    ERROR,
}

enum class VoiceServiceMode {
    STOPPED,
    LISTENING,
    PAUSED,
}

enum class VisionMode(val wire: String) {
    DESCRIBE("describe"),
    OCR("ocr"),
    OBJECTS("objects"),
    VIDEO("video"),
    DOCUMENT("document"),
    SCREENSHOT("screenshot"),
}

enum class ImageAspectOption(val label: String) {
    SQUARE("1:1"),
    LANDSCAPE("16:9"),
    PORTRAIT("9:16"),
}

enum class AegisLanguage(val code: String, val localeTag: String) {
    BN("bn", "bn-BD"),
    EN("en", "en-US");

    companion object {
        fun fromCode(raw: String?): AegisLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: BN
    }
}

enum class AiProviderChoice(val wire: String, val badge: String) {
    AUTO("auto", "AUTO"),
    GEMINI("gemini", "GEMINI"),
    OPENAI("openai", "OPENAI"),
    CLAUDE("claude", "CLAUDE"),
    OFFLINE("offline", "LOCAL");

    companion object {
        fun fromWire(raw: String?): AiProviderChoice =
            entries.firstOrNull { it.wire.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class PersonaTone(val wire: String) {
    WARM("warm"),
    TACTICAL("tactical"),
    WITTY("witty"),
    ANALYTICAL("analytical"),
    CONCISE("concise");

    companion object {
        fun fromWire(raw: String?): PersonaTone =
            entries.firstOrNull { it.wire.equals(raw, ignoreCase = true) } ?: WARM
    }
}

enum class VoiceProfile(val apiName: String, val fallbackPitch: Float) {
    AOEDE("Aoede", 1.16f),
    SULAFAT("Sulafat", 1.15f),
    LEDA("Leda", 1.19f),
    DESPINA("Despina", 1.14f),
    ZEPHYR("Zephyr", 1.18f);

    companion object {
        fun fromApiName(raw: String?): VoiceProfile {
            return when (raw?.trim()?.lowercase()) {
                "sulafat", "kore" -> SULAFAT
                "despina", "vindemiatrix" -> DESPINA
                "leda" -> LEDA
                "zephyr" -> ZEPHYR
                else -> AOEDE
            }
        }
    }
}

enum class VoiceEmotion(val wire: String, val stylePrompt: String) {
    EMPATHETIC(
        wire = "empathetic",
        stylePrompt = "Speak strictly in a sweet, soft, warm young woman's voice like a caring friend named Aegis—tender feminine tone, natural human emotion, gentle melodic flow, delicate natural pauses, and heartfelt warmth.",
    ),
    SOOTHING(
        wire = "soothing",
        stylePrompt = "Speak in an ultra-soft, velvety, soothing young woman's voice—gentle breathy warmth, peaceful unhurried cadence, soft comfort, and tender feminine calmness.",
    ),
    CHEERFUL(
        wire = "cheerful",
        stylePrompt = "Speak as a sweet, bright, smiling young woman filled with affectionate warmth, lively natural emotion, gentle happiness, and soft melodic charm.",
    ),
    POETIC(
        wire = "poetic",
        stylePrompt = "Speak in a deeply expressive, soulful, sweet feminine voice—soft heartfelt emotion, graceful rise and fall, gentle breathing pauses, and intimate human warmth.",
    );

    companion object {
        fun fromWire(raw: String?): VoiceEmotion =
            entries.firstOrNull { it.wire.equals(raw, ignoreCase = true) } ?: EMPATHETIC
    }
}

class SynthesizedSpeech(
    val bytes: ByteArray,
    val mimeType: String,
)

enum class ReasoningMode(val wire: String) {
    BALANCED("balanced"),
    FAST("fast"),
    DEEP("deep");

    companion object {
        fun fromWire(raw: String?): ReasoningMode =
            entries.firstOrNull { it.wire.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

enum class MemoryCategory(val wire: String) {
    IDENTITY("IDENTITY"),
    WORK_STYLE("WORK_STYLE"),
    ROUTINE("ROUTINE"),
    PREFERENCE("PREFERENCE"),
    DISLIKE("DISLIKE"),
    PROJECT("PROJECT"),
    INTEL("INTEL");

    companion object {
        fun fromWire(raw: String?): MemoryCategory =
            entries.firstOrNull { it.wire.equals(raw, ignoreCase = true) } ?: INTEL
    }
}

enum class MissionPriority(val wire: String, val sortWeight: Int) {
    CRITICAL("CRITICAL", 0),
    HIGH("HIGH", 1),
    NORMAL("NORMAL", 2);

    companion object {
        fun fromWire(raw: String?): MissionPriority =
            entries.firstOrNull { it.wire.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

enum class ProtocolIconKey(val wire: String) {
    BOLT("BOLT"),
    SHIELD("SHIELD"),
    CODE("CODE"),
    VISION("VISION"),
    BRIEFING("BRIEFING"),
    FOCUS("FOCUS"),
    ROCKET("ROCKET");

    companion object {
        fun fromWire(raw: String?): ProtocolIconKey =
            entries.firstOrNull { it.wire.equals(raw, ignoreCase = true) } ?: BOLT
    }
}

enum class TacticalActionType(val wire: String) {
    NONE("NONE"),
    MEMORY("MEMORY"),
    MISSION("MISSION"),
    NOTE("NOTE"),
    ALARM("ALARM"),
    TIMER("TIMER"),
    SEARCH("SEARCH"),
    EMAIL("EMAIL"),
    FLASHLIGHT("FLASHLIGHT"),
    OPEN_SETTINGS("OPEN_SETTINGS"),
    OPEN_MAPS("OPEN_MAPS"),
    OPEN_CALCULATOR("OPEN_CALCULATOR"),
    OPEN_BROWSER("OPEN_BROWSER"),
    CALL("CALL"),
    SMS("SMS"),
    CALENDAR("CALENDAR"),
    CREATE_PDF("CREATE_PDF"),
    PLUGIN("PLUGIN");

    companion object {
        fun fromWire(raw: String?): TacticalActionType =
            entries.firstOrNull { it.wire.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class AgentStepStatus {
    PENDING,
    RUNNING,
    AWAITING_APPROVAL,
    VERIFIED,
    RECOVERED,
    FAILED,
    SKIPPED,
}

enum class PluginType(val wire: String) {
    HTTPS_WEBHOOK("HTTPS_WEBHOOK"),
    INTENT_SHORTCUT("INTENT_SHORTCUT"),
    PROMPT_MACRO("PROMPT_MACRO");

    companion object {
        fun fromWire(raw: String?): PluginType =
            entries.firstOrNull { it.wire.equals(raw, ignoreCase = true) } ?: PROMPT_MACRO
    }
}

data class UserProfile(
    val callSign: String = "কমান্ডার",
    val preferredLanguage: String = AegisLanguage.BN.code,
    val personaTone: String = PersonaTone.WARM.wire,
    val reasoningMode: String = ReasoningMode.BALANCED.wire,
    val voiceEnabled: Boolean = true,
    val voiceProfile: String = VoiceProfile.AOEDE.apiName,
    val voiceEmotion: String = VoiceEmotion.EMPATHETIC.wire,
)

data class ChatThread(
    val id: String = "",
    val title: String = "",
    val lastPreview: String = "",
    val messageCount: Long = 0L,
    val pinned: Boolean = false,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

data class ChatMessage(
    val id: String = "",
    val threadId: String = "",
    val role: String = "user",
    val text: String = "",
    val hasAttachment: Boolean = false,
    val attachmentLabel: String? = null,
    val modelTag: String? = null,
    val actionType: String? = null,
    val actionSummary: String? = null,
    val createdAtMillis: Long = 0L,
)

data class MemoryItem(
    val id: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = MemoryCategory.INTEL.wire,
    val pinned: Boolean = false,
    val source: String = "MANUAL",
    val isSensitive: Boolean = false,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

data class MissionItem(
    val id: String = "",
    val title: String = "",
    val notes: String = "",
    val priority: String = MissionPriority.NORMAL.wire,
    val completed: Boolean = false,
    val dueLabel: String? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

data class NoteItem(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val pinned: Boolean = false,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

data class ProtocolItem(
    val id: String = "",
    val codeName: String = "",
    val title: String = "",
    val promptTemplate: String = "",
    val iconKey: String = ProtocolIconKey.BOLT.wire,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

data class AgentStepItem(
    val stepIndex: Int,
    val toolName: String,
    val summary: String,
    val requiresApproval: Boolean = false,
    val status: AgentStepStatus = AgentStepStatus.PENDING,
    val detail: String = "",
)

data class AgentRunItem(
    val id: String = "",
    val goal: String = "",
    val providerTag: String = "",
    val status: String = "",
    val steps: List<AgentStepItem> = emptyList(),
    val finalResult: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

data class AuditEventItem(
    val id: String = "",
    val eventType: String = "",
    val target: String = "",
    val decision: String = "",
    val detail: String = "",
    val createdAtMillis: Long = 0L,
)

data class KnowledgeEntityItem(
    val id: String = "",
    val name: String = "",
    val entityType: String = "CONCEPT",
    val summary: String = "",
    val confidence: Float = 0.8f,
    val updatedAtMillis: Long = 0L,
)

data class KnowledgeEdgeItem(
    val id: String = "",
    val sourceEntityId: String = "",
    val relation: String = "RELATES_TO",
    val targetEntityId: String = "",
    val weight: Float = 1.0f,
    val updatedAtMillis: Long = 0L,
)

data class SandboxPluginItem(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val pluginType: PluginType = PluginType.PROMPT_MACRO,
    val endpointOrAction: String = "",
    val templatePayload: String = "",
    val enabled: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

data class CapturedNotificationItem(
    val id: String = "",
    val packageName: String = "",
    val appLabel: String = "",
    val title: String = "",
    val text: String = "",
    val canReply: Boolean = false,
    val postedAtMillis: Long = 0L,
)

data class PendingAgentApproval(
    val id: String,
    val toolName: String,
    val title: String,
    val summary: String,
    val riskLevel: String = "SENSITIVE",
)

data class PermissionHealthSnapshot(
    val micGranted: Boolean = false,
    val cameraGranted: Boolean = false,
    val locationGranted: Boolean = false,
    val notificationsGranted: Boolean = true,
    val notificationListenerEnabled: Boolean = false,
    val accessibilityEnabled: Boolean = false,
)

data class PendingAttachment(
    val uriString: String,
    val bitmap: Bitmap? = null,
    val documentBytes: ByteArray? = null,
    val documentText: String? = null,
    val mimeType: String = "image/jpeg",
    val label: String,
) {
    val isImage: Boolean get() = bitmap != null
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Bitmap?,
)

data class WeatherSnapshot(
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val weatherCode: Int,
    val locationLabel: String,
    val updatedAtLabel: String,
)

sealed interface WeatherUiState {
    data object PermissionRequired : WeatherUiState
    data object Loading : WeatherUiState
    data class Ready(val data: WeatherSnapshot) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(val bitmap: Bitmap, val prompt: String) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

sealed interface ToolResultUiState {
    data object Idle : ToolResultUiState
    data object Loading : ToolResultUiState
    data class Streaming(val text: String) : ToolResultUiState
    data class Success(val text: String) : ToolResultUiState
    data class Error(val message: String) : ToolResultUiState
}

data class ParsedActionDirective(
    val type: TacticalActionType,
    val title: String,
    val detail: String,
    val extra: String = "",
)

data class DeviceTelemetry(
    val batteryPercent: Int = -1,
    val charging: Boolean = false,
    val batteryTempC: Float? = null,
    val batteryVoltageV: Float? = null,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val ramPercent: Int = 0,
    val storageFreeGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val storagePercent: Int = 0,
    val networkLabel: String = "OFFLINE",
    val online: Boolean = false,
    val ambientLux: Float? = null,
    val deviceModel: String = "",
    val androidVersion: String = "",
    val formattedTime: String = "",
)

data class BuiltinProtocol(
    val id: String,
    val codeName: String,
    val titleBn: String,
    val titleEn: String,
    val subtitleBn: String,
    val subtitleEn: String,
    val promptBn: String,
    val promptEn: String,
    val iconKey: ProtocolIconKey,
)

data class ExtractedIntelSummary(
    val threadTitle: String,
    val memoryTitle: String?,
    val memoryContent: String?,
    val memoryCategory: MemoryCategory,
    val missionTitle: String?,
    val missionPriority: MissionPriority,
)

data class RoutineSignalItem(
    val id: String = "",
    val timeBucket: String = "MORNING",
    val typicalHour24: Int = 9,
    val dayMask: String = "",
    val activitySummary: String = "",
    val preferenceNote: String = "",
    val occurrences: Int = 1,
    val lastSeenDayKey: String = "",
    val updatedAtMillis: Long = 0L,
)

data class AdaptiveLearningOutcome(
    val shouldSaveMemory: Boolean = false,
    val updateExistingMemoryId: String? = null,
    val shouldRemoveMemoryId: String? = null,
    val memoryTitle: String? = null,
    val memoryContent: String? = null,
    val memoryCategory: MemoryCategory = MemoryCategory.INTEL,
    val hasRoutineObservation: Boolean = false,
    val routineActivitySummary: String? = null,
    val routinePreferenceCue: String? = null,
    val kgEntities: List<Triple<String, String, String>> = emptyList(),
    val kgEdges: List<Triple<String, String, String>> = emptyList(),
)

data class FirebaseDiagnostics(
    val initialized: Boolean,
    val projectId: String,
    val applicationId: String,
    val firebaseAppId: String,
    val dbVersion: Int,
    val buildType: String = "",
    val appCheckProvider: String = "",
    val signingSha1: String = "",
    val signingSha256: String = "",
)

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}
