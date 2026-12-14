package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AegisCopy
import com.example.model.AegisLanguage
import com.example.model.AiProviderChoice
import com.example.model.AuditEventItem
import com.example.model.DeviceTelemetry
import com.example.model.FirebaseDiagnostics
import com.example.model.PermissionHealthSnapshot
import com.example.model.PersonaTone
import com.example.model.ReasoningMode
import com.example.model.UserProfile
import com.example.model.VoiceEmotion
import com.example.model.VoiceProfile
import com.example.security.SecretVaultStatus
import com.example.ui.components.AegisGlassCard
import com.example.ui.components.TelemetryArcGauge
import com.example.ui.theme.AegisTheme
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemScreen(
    language: AegisLanguage,
    profile: UserProfile,
    voiceProfile: VoiceProfile,
    voiceEmotion: VoiceEmotion,
    speechRate: Float,
    voiceAutoSpeak: Boolean,
    isSynthesizingVoice: Boolean,
    isTestingVoice: Boolean,
    telemetry: DeviceTelemetry,
    diagnostics: FirebaseDiagnostics,
    appCheckProbeStatus: String = "Not tested yet",
    isProbingAppCheck: Boolean = false,
    threadCount: Int,
    memoryCount: Int,
    missionCount: Int,
    noteCount: Int,
    onBack: () -> Unit,
    onRunDiagnostic: () -> Unit,
    onTestAppCheck: () -> Unit = {},
    onSaveCallSign: (String) -> Unit,
    onSelectLanguage: (AegisLanguage) -> Unit,
    onSelectTone: (PersonaTone) -> Unit,
    onSelectReasoning: (ReasoningMode) -> Unit,
    onSelectVoiceProfile: (VoiceProfile) -> Unit,
    onSelectVoiceEmotion: (VoiceEmotion) -> Unit,
    onToggleVoiceAutoSpeak: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onCopyDiagnosticsFeedback: () -> Unit = {},
    aiProvider: AiProviderChoice = AiProviderChoice.AUTO,
    agentModeEnabled: Boolean = true,
    permissionHealth: PermissionHealthSnapshot = PermissionHealthSnapshot(),
    secretVaultStatus: SecretVaultStatus = SecretVaultStatus(),
    auditEvents: List<AuditEventItem> = emptyList(),
    onSelectAiProvider: (AiProviderChoice) -> Unit = {},
    onToggleAgentMode: (Boolean) -> Unit = {},
    onGrantMicPermission: () -> Unit = {},
    onGrantCameraPermission: () -> Unit = {},
    onOpenNotificationAccess: () -> Unit = {},
    onOpenAccessibilitySettings: () -> Unit = {},
    onSaveApiKey: (AiProviderChoice, String) -> Unit = { _, _ -> },
    onClearApiKey: (AiProviderChoice) -> Unit = {},
    onClearAuditEvents: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    var callSignDraft by remember(profile.callSign) { mutableStateOf(profile.callSign) }
    val activeTone = PersonaTone.fromWire(profile.personaTone)
    val activeReasoning = ReasoningMode.fromWire(profile.reasoningMode)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 820.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "sys_header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("system_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = AegisCopy.t(language, "ফিরে যান", "Back"),
                    )
                }
                Column {
                    Text(
                        text = "AEGIS AI • SETTINGS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = AegisCopy.t(language, "সিস্টেম, ভয়েস ও সেটিংস", "Settings & Diagnostics"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        // Live Android Hardware Telemetry Card
        item(key = "telemetry_card") {
            AegisGlassCard(
                accentBorder = AegisTheme.extended.cyanHairline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "LIVE HARDWARE TELEMETRY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = telemetry.deviceModel.ifBlank { "Android Device" },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (telemetry.online) AegisTheme.extended.emeraldContainer else AegisTheme.extended.crimsonContainer,
                        ) {
                            Text(
                                text = telemetry.networkLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (telemetry.online) AegisTheme.extended.emerald else AegisTheme.extended.crimson,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        val bat = telemetry.batteryPercent
                        TelemetryArcGauge(
                            percent = if (bat >= 0) bat else 0,
                            valueLabel = if (bat >= 0) "$bat%" else "N/A",
                            caption = if (telemetry.charging) "CHG" else "PWR",
                            accent = when {
                                bat in 0..20 -> AegisTheme.extended.crimson
                                telemetry.charging -> AegisTheme.extended.emerald
                                else -> MaterialTheme.colorScheme.primary
                            },
                        )
                        TelemetryArcGauge(
                            percent = telemetry.ramPercent,
                            valueLabel = "${telemetry.ramPercent}%",
                            caption = "RAM",
                            accent = AegisTheme.extended.gold,
                        )
                        TelemetryArcGauge(
                            percent = telemetry.storagePercent,
                            valueLabel = "${"%.0f".format(Locale.US, telemetry.storageFreeGb)}G",
                            caption = "FREE",
                            accent = MaterialTheme.colorScheme.primary,
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MiniMetricTile(
                            icon = Icons.Filled.DeviceThermostat,
                            label = AegisCopy.t(language, "তাপমাত্রা", "Thermal"),
                            value = telemetry.batteryTempC?.let { "%.1f°C".format(Locale.US, it) } ?: "N/A",
                            modifier = Modifier.weight(1f),
                        )
                        MiniMetricTile(
                            icon = Icons.Filled.LightMode,
                            label = AegisCopy.t(language, "আলো", "Ambient"),
                            value = telemetry.ambientLux?.let { "%.0f lx".format(Locale.US, it) } ?: "N/A",
                            modifier = Modifier.weight(1f),
                        )
                        MiniMetricTile(
                            icon = if (telemetry.online) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                            label = "Android",
                            value = telemetry.androidVersion.ifBlank { "--" },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Button(
                        onClick = onRunDiagnostic,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("run_ai_diagnostic_button"),
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(AegisCopy.t(language, "এআই ডায়াগনস্টিক রিপোর্ট নিন", "Run AI System Diagnostic"))
                    }
                }
            }
        }

        // Neural Personality, Language & Reasoning Config
        item(key = "calibration_card") {
            AegisGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = "CORE CALIBRATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = AegisTheme.extended.gold,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = callSignDraft,
                            onValueChange = { if (it.length <= 60) callSignDraft = it },
                            label = { Text(AegisCopy.t(language, "আপনার কল সাইন / নাম", "Preferred call sign")) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("callsign_input"),
                        )
                        Surface(
                            onClick = { onSaveCallSign(callSignDraft) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(0.9.dp, AegisTheme.extended.cyanHairline),
                            modifier = Modifier.size(52.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = AegisCopy.t(language, "নাম সংরক্ষণ", "Save call sign"),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = AegisCopy.t(language, "ভাষা", "Language"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = language == AegisLanguage.BN,
                                onClick = { onSelectLanguage(AegisLanguage.BN) },
                                label = { Text("বাংলা (Bengali)") },
                                modifier = Modifier.testTag("lang_bn_chip"),
                            )
                            FilterChip(
                                selected = language == AegisLanguage.EN,
                                onClick = { onSelectLanguage(AegisLanguage.EN) },
                                label = { Text("English") },
                                modifier = Modifier.testTag("lang_en_chip"),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = AegisCopy.t(language, "ব্যক্তিত্বের ধরন", "Assistant Persona"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PersonaTone.entries.forEach { tone ->
                                FilterChip(
                                    selected = activeTone == tone,
                                    onClick = { onSelectTone(tone) },
                                    label = { Text(AegisCopy.toneLabel(language, tone)) },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = AegisCopy.t(language, "বুদ্ধিমত্তা মোড", "Reasoning Engine"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReasoningMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = activeReasoning == mode,
                                    onClick = { onSelectReasoning(mode) },
                                    label = { Text(AegisCopy.reasoningLabel(language, mode)) },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = AegisCopy.t(language, "এআই মডেল রাউটিং", "AI Provider Routing"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AiProviderChoice.entries.forEach { provider ->
                                FilterChip(
                                    selected = aiProvider == provider,
                                    onClick = { onSelectAiProvider(provider) },
                                    label = { Text(AegisCopy.providerLabel(language, provider)) },
                                    modifier = Modifier.testTag("system_provider_${provider.wire}"),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AegisCopy.t(language, "স্বয়ংক্রিয় এজেন্ট মোড", "Autonomous Agent Mode"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = AegisCopy.t(language, "অনুমোদন সাপেক্ষে মাল্টি-স্টেপ টাস্ক পরিচালনা", "Enable approval-gated multi-step execution"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = agentModeEnabled,
                            onCheckedChange = onToggleAgentMode,
                            modifier = Modifier.testTag("system_agent_mode_switch"),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = AegisCopy.t(language, "আবেগময় নারী কণ্ঠ", "Expressive Voice Studio"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = AegisTheme.extended.emeraldContainer,
                        ) {
                            Text(
                                text = AegisCopy.t(language, "ন্যাচারাল এআই", "NEURAL AI"),
                                style = MaterialTheme.typography.labelSmall,
                                color = AegisTheme.extended.emerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = AegisCopy.t(language, "কণ্ঠের ধরন", "Voice Persona"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoiceProfile.entries.forEach { preset ->
                                FilterChip(
                                    selected = voiceProfile == preset,
                                    onClick = { onSelectVoiceProfile(preset) },
                                    label = { Text(AegisCopy.voiceProfileLabel(language, preset)) },
                                    modifier = Modifier.testTag("voice_profile_${preset.apiName.lowercase()}"),
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = AegisCopy.t(language, "আবেগ ও সুর", "Emotional Expression"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VoiceEmotion.entries.forEach { mood ->
                                FilterChip(
                                    selected = voiceEmotion == mood,
                                    onClick = { onSelectVoiceEmotion(mood) },
                                    label = { Text(AegisCopy.voiceEmotionLabel(language, mood)) },
                                    modifier = Modifier.testTag("voice_emotion_${mood.wire}"),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AegisCopy.t(language, "স্বয়ংক্রিয় ভয়েস উত্তর", "Auto-speak responses"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = AegisCopy.t(language, "প্রতিটি উত্তর শেষ হলে পড়ে শোনাবে", "Speak replies aloud automatically"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = voiceAutoSpeak,
                            onCheckedChange = onToggleVoiceAutoSpeak,
                            modifier = Modifier.testTag("voice_auto_speak_switch"),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${AegisCopy.t(language, "কণ্ঠের গতি", "Speech rate")}  •  ${"%.2fx".format(Locale.US, speechRate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = speechRate,
                            onValueChange = onSpeechRateChange,
                            valueRange = 0.75f..1.35f,
                        )
                    }

                    OutlinedButton(
                        onClick = onTestVoice,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.9.dp, AegisTheme.extended.cyanHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_voice_button"),
                    ) {
                        when {
                            isSynthesizingVoice -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(AegisCopy.t(language, "কণ্ঠ প্রস্তুত হচ্ছে…", "Preparing voice…"))
                            }
                            isTestingVoice -> {
                                Icon(
                                    imageVector = Icons.Filled.StopCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = AegisTheme.extended.gold,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = AegisCopy.t(language, "শোনা বন্ধ করুন", "Stop preview"),
                                    color = AegisTheme.extended.gold,
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Filled.PlayCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(AegisCopy.t(language, "নতুন কণ্ঠ শুনে দেখুন", "Preview expressive voice"))
                            }
                        }
                    }
                }
            }
        }

        // On-Device Local Vault Status Card
        item(key = "local_vault_card") {
            AegisGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Storage,
                                    contentDescription = AegisCopy.t(language, "ডিভাইস স্টোরেজ", "On-device storage"),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AegisCopy.t(language, "লোকাল ভল্ট সক্রিয়", "On-Device Vault Active"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = AegisCopy.t(
                                    language,
                                    "সাইন-ইন ছাড়াই সব চ্যাট, মেমোরি ও মিশন এই ডিভাইসে সংরক্ষিত থাকে।",
                                    "All sessions, memories, and missions stay saved privately on this device.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = AegisCopy.t(language, "প্রাইভেট লোকাল স্টোরেজ", "Private local storage"),
                            tint = AegisTheme.extended.emerald,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiniMetricTile(
                            icon = Icons.Filled.Forum,
                            label = AegisCopy.t(language, "সেশন", "Chats"),
                            value = threadCount.toString(),
                            modifier = Modifier.weight(1f),
                        )
                        MiniMetricTile(
                            icon = Icons.Filled.Psychology,
                            label = AegisCopy.t(language, "মেমোরি", "Memory"),
                            value = memoryCount.toString(),
                            modifier = Modifier.weight(1f),
                        )
                        MiniMetricTile(
                            icon = Icons.Filled.FolderSpecial,
                            label = AegisCopy.t(language, "কাজ", "Tasks"),
                            value = missionCount.toString(),
                            modifier = Modifier.weight(1f),
                        )
                        MiniMetricTile(
                            icon = Icons.Filled.Bookmark,
                            label = AegisCopy.t(language, "নোট", "Notes"),
                            value = noteCount.toString(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Permission Health Dashboard
        item(key = "permission_health_card") {
            AegisGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("permission_health_card"),
                accentBorder = AegisTheme.extended.cyanHairline,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = AegisCopy.t(language, "অনুমতি ও নিরাপত্তা ড্যাশবোর্ড", "Permission Health Dashboard"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    PermissionRow(
                        label = AegisCopy.t(language, "মাইক্রোফোন (ভয়েস)", "Microphone"),
                        granted = permissionHealth.micGranted,
                        actionLabel = AegisCopy.t(language, "অনুমতি দিন", "Grant"),
                        onAction = onGrantMicPermission,
                    )
                    PermissionRow(
                        label = AegisCopy.t(language, "ক্যামেরা (ভিশন)", "Camera"),
                        granted = permissionHealth.cameraGranted,
                        actionLabel = AegisCopy.t(language, "অনুমতি দিন", "Grant"),
                        onAction = onGrantCameraPermission,
                    )
                    PermissionRow(
                        label = AegisCopy.t(language, "লোকেশন (আবহাওয়া)", "Location (Weather)"),
                        granted = permissionHealth.locationGranted,
                    )
                    PermissionRow(
                        label = AegisCopy.t(language, "নোটিফিকেশন লিসেনার", "Notification Access"),
                        granted = permissionHealth.notificationListenerEnabled,
                        actionLabel = AegisCopy.t(language, "সেটিংস", "Settings"),
                        onAction = onOpenNotificationAccess,
                    )
                    PermissionRow(
                        label = AegisCopy.t(language, "অ্যাক্সেসিবিলিটি স্ক্রিন রিডার", "Accessibility Service"),
                        granted = permissionHealth.accessibilityEnabled,
                        actionLabel = AegisCopy.t(language, "সেটিংস", "Settings"),
                        onAction = onOpenAccessibilitySettings,
                    )
                }
            }
        }

        // Encrypted Keystore API Key Vault (OpenAI & Claude optional providers)
        item(key = "secret_vault_card") {
            var openAiDraft by remember { mutableStateOf("") }
            var claudeDraft by remember { mutableStateOf("") }
            AegisGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("secret_vault_card"),
                accentBorder = AegisTheme.extended.goldHairline,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = AegisCopy.t(language, "এনক্রিপ্টেড API কী ভল্ট (Keystore)", "Encrypted API Key Vault (Keystore)"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = AegisCopy.t(
                            language,
                            "OpenAI বা Claude কী শুধুমাত্র ডিভাইসের Android Keystore AES-256 দিয়ে এনক্রিপ্ট হয়ে সংরক্ষিত থাকে।",
                            "Optional OpenAI or Claude API keys are encrypted on-device with Android Keystore AES-256-GCM.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DiagnosticRow(
                        label = "OpenAI",
                        value = if (secretVaultStatus.hasOpenAiKey) (secretVaultStatus.openAiMasked ?: "Configured") else "Not configured",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = openAiDraft,
                            onValueChange = { if (it.length <= 240) openAiDraft = it },
                            label = { Text("OpenAI Key (sk-...)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                onSaveApiKey(AiProviderChoice.OPENAI, openAiDraft)
                                openAiDraft = ""
                            },
                            enabled = openAiDraft.isNotBlank(),
                            modifier = Modifier.testTag("openai_key_save_btn"),
                        ) {
                            Text(AegisCopy.t(language, "সেভ", "Save"))
                        }
                        if (secretVaultStatus.hasOpenAiKey) {
                            OutlinedButton(onClick = { onClearApiKey(AiProviderChoice.OPENAI) }) {
                                Text(AegisCopy.t(language, "মুছুন", "Clear"))
                            }
                        }
                    }

                    DiagnosticRow(
                        label = "Claude",
                        value = if (secretVaultStatus.hasClaudeKey) (secretVaultStatus.claudeMasked ?: "Configured") else "Not configured",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = claudeDraft,
                            onValueChange = { if (it.length <= 240) claudeDraft = it },
                            label = { Text("Claude Key (sk-ant-...)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                onSaveApiKey(AiProviderChoice.CLAUDE, claudeDraft)
                                claudeDraft = ""
                            },
                            enabled = claudeDraft.isNotBlank(),
                            modifier = Modifier.testTag("claude_key_save_btn"),
                        ) {
                            Text(AegisCopy.t(language, "সেভ", "Save"))
                        }
                        if (secretVaultStatus.hasClaudeKey) {
                            OutlinedButton(onClick = { onClearApiKey(AiProviderChoice.CLAUDE) }) {
                                Text(AegisCopy.t(language, "মুছুন", "Clear"))
                            }
                        }
                    }
                }
            }
        }

        // Security Audit Log
        item(key = "audit_log_card") {
            AegisGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_log_card"),
                accentBorder = MaterialTheme.colorScheme.outline,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = AegisCopy.t(language, "নিরাপত্তা অডিট লগ (${auditEvents.size})", "Security Audit Log (${auditEvents.size})"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (auditEvents.isNotEmpty()) {
                            OutlinedButton(onClick = onClearAuditEvents) {
                                Text(AegisCopy.t(language, "পরিষ্কার", "Clear"))
                            }
                        }
                    }
                    if (auditEvents.isEmpty()) {
                        Text(
                            text = AegisCopy.t(language, "এখনো কোনো এজেন্ট বা পারমিশন অডিট লগ নেই।", "No recent security or agent audit events."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        auditEvents.take(8).forEach { ev ->
                            DiagnosticRow(
                                label = "${ev.eventType} (${ev.decision})",
                                value = "${ev.target} — ${ev.detail}".take(80),
                            )
                        }
                    }
                }
            }
        }

        // Transparent Firebase & Build Diagnostics Card
        item(key = "firebase_diagnostics_card") {
            AegisGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("firebase_diagnostics_card"),
                accentBorder = AegisTheme.extended.violetHairline,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (diagnostics.initialized) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = if (diagnostics.initialized) AegisTheme.extended.emerald else AegisTheme.extended.crimson,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = AegisCopy.t(language, "Firebase ও সিস্টেম ডায়াগনস্টিক", "Firebase & System Diagnostics"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DiagnosticRow(
                        label = "Firebase AI Logic",
                        value = if (diagnostics.initialized) {
                            AegisCopy.t(language, "সংযুক্ত (সক্রিয়)", "Initialized")
                        } else {
                            AegisCopy.t(language, "অসংযুক্ত", "Not initialized")
                        },
                    )
                    DiagnosticRow(label = "Project ID", value = diagnostics.projectId)
                    DiagnosticRow(label = "Package ID", value = diagnostics.applicationId)
                    DiagnosticRow(label = "App ID", value = diagnostics.firebaseAppId)
                    DiagnosticRow(
                        label = "Build Variant",
                        value = diagnostics.buildType.ifBlank { "UNKNOWN" },
                    )
                    DiagnosticRow(
                        label = "App Check",
                        value = diagnostics.appCheckProvider.ifBlank { "unconfigured" },
                    )
                    DiagnosticRow(
                        label = "App Check Live",
                        value = appCheckProbeStatus,
                    )
                    DiagnosticRow(
                        label = "Signing SHA-1",
                        value = diagnostics.signingSha1.ifBlank { "unavailable" },
                    )
                    DiagnosticRow(
                        label = "Signing SHA-256",
                        value = diagnostics.signingSha256.ifBlank { "unavailable" },
                    )
                    DiagnosticRow(
                        label = "Local DB",
                        value = "Room SQLite v${diagnostics.dbVersion} (safe migration)",
                    )
                    OutlinedButton(
                        onClick = onTestAppCheck,
                        enabled = !isProbingAppCheck,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.9.dp, AegisTheme.extended.cyanHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_app_check_button"),
                    ) {
                        if (isProbingAppCheck) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(AegisCopy.t(language, "App Check যাচাই হচ্ছে…", "Verifying App Check…"))
                        } else {
                            Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(AegisCopy.t(language, "লাইভ App Check পরীক্ষা করুন", "Verify App Check Live"))
                        }
                    }
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    OutlinedButton(
                        onClick = {
                            val report = buildString {
                                appendLine("Aegis AI Diagnostics")
                                appendLine("Package: ${diagnostics.applicationId}")
                                appendLine("Firebase Project: ${diagnostics.projectId}")
                                appendLine("Build: ${diagnostics.buildType}")
                                appendLine("App Check: ${diagnostics.appCheckProvider}")
                                appendLine("App Check Live: $appCheckProbeStatus")
                                appendLine("SHA-1: ${diagnostics.signingSha1}")
                                appendLine("SHA-256: ${diagnostics.signingSha256}")
                            }
                            com.example.system.DeviceActionExecutor.copyToClipboard(ctx, report, "Aegis Diagnostics")
                            onCopyDiagnosticsFeedback()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copy_diagnostics_button"),
                    ) {
                        Text(AegisCopy.t(language, "সাইনিং ও ডায়াগনস্টিক কপি করুন", "Copy Signing & Diagnostics"))
                    }
                    Text(
                        text = AegisCopy.t(
                            language,
                            "পূর্বের নির্দেশ অনুযায়ী গুগল সাইন-ইন ও ক্লাউড সিঙ্ক বন্ধ রয়েছে; ডেটা লোকাল Room SQLite ডাটাবেজে নিরাপদ মাইগ্রেশনসহ থাকে। বিদ্যমান Firebase ও সাইনিং সামঞ্জস্য রক্ষায় Package ID অপরিবর্তিত রাখা হয়েছে।",
                            "Google Sign-In and cloud sync remain disabled per your prior instruction; data stays in local Room SQLite with explicit non-destructive migration. Package ID is preserved for existing Firebase and signing compatibility.",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    if (value.length > 34) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AegisTheme.extended.mutedText,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AegisTheme.extended.mutedText,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = if (granted) "GRANTED / ACTIVE" else "NOT GRANTED",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) AegisTheme.extended.emerald else AegisTheme.extended.gold,
            )
        }
        if (!granted && actionLabel != null && onAction != null) {
            OutlinedButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun MiniMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AegisTheme.extended.deepHull.copy(alpha = 0.85f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
            Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.labelSmall, color = AegisTheme.extended.mutedText)
        }
    }
}
