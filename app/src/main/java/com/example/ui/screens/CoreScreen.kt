package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AegisCopy
import com.example.model.AegisLanguage
import com.example.model.AiProviderChoice
import com.example.model.ChatMessage
import com.example.model.CoreOrbState
import com.example.model.DeviceTelemetry
import com.example.model.DataUiState
import com.example.model.PendingAttachment
import com.example.model.TacticalActionType
import com.example.system.DeviceActionExecutor
import com.example.ui.components.AegisMarkdownText
import com.example.ui.components.HolographicCore
import com.example.ui.theme.AegisTheme
import java.util.Calendar

private data class QuickSuggestion(
    val labelBn: String,
    val labelEn: String,
    val promptBn: String,
    val promptEn: String,
    val opensVision: Boolean = false,
)

@Composable
fun CoreScreen(
    language: AegisLanguage,
    callSign: String,
    telemetry: DeviceTelemetry,
    orbState: CoreOrbState,
    voiceAmplitude: Float,
    partialTranscript: String,
    voiceAutoSpeak: Boolean,
    speakingMessageId: String?,
    isSpeaking: Boolean,
    isThinking: Boolean,
    streamingText: String,
    aiError: String?,
    isExtractingIntel: Boolean,
    messagesState: DataUiState<List<ChatMessage>>,
    executedDirectiveKeys: Set<String>,
    composerText: String,
    pendingAttachment: PendingAttachment?,
    onOpenThreads: () -> Unit,
    onNewThread: () -> Unit,
    onToggleVoiceAutoSpeak: () -> Unit,
    onExtractIntel: () -> Unit,
    onComposerChange: (String) -> Unit,
    onOpenVisionPicker: () -> Unit,
    onClearAttachment: () -> Unit,
    onMicClick: () -> Unit,
    onSendClick: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onRetryError: () -> Unit,
    onDismissError: () -> Unit,
    onSpeakMessage: (ChatMessage) -> Unit,
    onExecuteDirective: (ChatMessage) -> Unit,
    onCopiedFeedback: () -> Unit,
    aiProvider: AiProviderChoice = AiProviderChoice.AUTO,
    agentModeEnabled: Boolean = true,
    isAgentRunning: Boolean = false,
    onSelectAiProvider: (AiProviderChoice) -> Unit = {},
    onOpenAgentTimeline: () -> Unit = {},
    onRunAgentGoal: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val messages = (messagesState as? DataUiState.Success)?.data.orEmpty()
    val hasConversation = messages.isNotEmpty() || isThinking || streamingText.isNotEmpty()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingText.length, isThinking) {
        if (hasConversation) {
            val total = messages.size + (if (isThinking || streamingText.isNotEmpty()) 1 else 0)
            if (total > 0) {
                listState.animateScrollToItem(total - 1)
            }
        }
    }

    val statusLine = remember(orbState, telemetry.batteryPercent, telemetry.networkLabel) {
        when (orbState) {
            CoreOrbState.LISTENING -> "LISTENING • MIC LIVE"
            CoreOrbState.THINKING -> "SYNTHESIZING…"
            CoreOrbState.STREAMING -> "STREAMING RESPONSE"
            CoreOrbState.SPEAKING -> "VOICE OUTPUT ACTIVE"
            CoreOrbState.ERROR -> "LINK ALERT"
            CoreOrbState.IDLE -> {
                val bat = if (telemetry.batteryPercent >= 0) "BAT ${telemetry.batteryPercent}%" else "CORE READY"
                "${telemetry.networkLabel} • $bat"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 820.dp),
    ) {
        // Sleek compact HUD top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onOpenThreads,
                modifier = Modifier.testTag("threads_drawer_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Menu,
                    contentDescription = AegisCopy.t(language, "চ্যাট লগ", "Open saved sessions"),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                AnimatedVisibility(visible = hasConversation) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HolographicCore(
                            state = orbState,
                            amplitude = voiceAmplitude,
                            size = 34.dp,
                            compact = true,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "AEGIS AI",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (orbState) {
                            CoreOrbState.THINKING, CoreOrbState.SPEAKING -> AegisTheme.extended.gold
                            CoreOrbState.ERROR -> AegisTheme.extended.crimson
                            CoreOrbState.LISTENING -> AegisTheme.extended.cyanGlow
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (messages.size >= 2) {
                IconButton(
                    onClick = onExtractIntel,
                    enabled = !isExtractingIntel && !isThinking,
                    modifier = Modifier.testTag("extract_intel_button"),
                ) {
                    if (isExtractingIntel) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = AegisTheme.extended.gold,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = AegisCopy.t(
                                language,
                                "মেমোরি ও মিশন সারসংক্ষেপ সংরক্ষণ",
                                "Save key memory & mission insights",
                            ),
                            tint = AegisTheme.extended.gold,
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleVoiceAutoSpeak,
                modifier = Modifier.testTag("voice_toggle_button"),
            ) {
                Icon(
                    imageVector = if (voiceAutoSpeak) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = AegisCopy.t(language, "ভয়েস উত্তর চালু/বন্ধ", "Toggle voice replies"),
                    tint = if (voiceAutoSpeak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (hasConversation) {
                IconButton(
                    onClick = onNewThread,
                    modifier = Modifier.testTag("new_thread_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.EditNote,
                        contentDescription = AegisCopy.t(language, "নতুন চ্যাট", "New conversation"),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Compact Provider Router & Autonomous Agent Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            var providerMenuOpen by remember { mutableStateOf(false) }
            Box {
                Surface(
                    onClick = { providerMenuOpen = true },
                    shape = CircleShape,
                    color = AegisTheme.extended.glassCard,
                    border = BorderStroke(0.8.dp, AegisTheme.extended.cyanHairline),
                    modifier = Modifier.testTag("core_provider_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = aiProvider.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                DropdownMenu(
                    expanded = providerMenuOpen,
                    onDismissRequest = { providerMenuOpen = false },
                ) {
                    AiProviderChoice.entries.forEach { choice ->
                        DropdownMenuItem(
                            text = { Text("${choice.badge} • ${AegisCopy.providerLabel(language, choice)}") },
                            onClick = {
                                providerMenuOpen = false
                                onSelectAiProvider(choice)
                            },
                        )
                    }
                }
            }

            Surface(
                onClick = onOpenAgentTimeline,
                shape = CircleShape,
                color = if (isAgentRunning) AegisTheme.extended.gold.copy(alpha = 0.2f) else AegisTheme.extended.violetContainer,
                border = BorderStroke(0.8.dp, AegisTheme.extended.violetHairline),
                modifier = Modifier.testTag("core_agent_timeline_btn"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (isAgentRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.6.dp,
                            color = AegisTheme.extended.gold,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.SmartToy,
                            contentDescription = null,
                            tint = AegisTheme.extended.violetBright,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = if (isAgentRunning) {
                            AegisCopy.t(language, "এজেন্ট চলছে", "Agent Live")
                        } else {
                            AegisCopy.t(language, "এজেন্ট টাইমলাইন", "Agent")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAgentRunning) AegisTheme.extended.gold else AegisTheme.extended.violetBright,
                    )
                }
            }

            if (agentModeEnabled && composerText.isNotBlank() && !isThinking && !isAgentRunning) {
                Surface(
                    onClick = { onRunAgentGoal(composerText.trim()) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("core_run_agent_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Build,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = AegisCopy.t(language, "এজেন্ট রান", "Run Agent"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Main flexible center stage: Standby Core vs Conversation Feed
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (messagesState is DataUiState.Error) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.error),
                    ) {
                        Text(
                            text = messagesState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            } else if (!hasConversation) {
                StandbyHeroCanvas(
                    language = language,
                    callSign = callSign,
                    telemetry = telemetry,
                    orbState = orbState,
                    voiceAmplitude = voiceAmplitude,
                    partialTranscript = partialTranscript,
                    onCoreClick = onMicClick,
                    onQuickPrompt = onQuickPrompt,
                    onOpenVision = onOpenVisionPicker,
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(messages, key = { it.id.ifBlank { "${it.role}_${it.text.hashCode()}" } }) { msg ->
                        if (msg.role == "user") {
                            UserMessageBubble(message = msg)
                        } else {
                            val cacheKey = "${TacticalActionType.fromWire(msg.actionType).wire}|${msg.actionSummary.orEmpty()}"
                            AssistantMessageBlock(
                                language = language,
                                message = msg,
                                isCurrentlySpeaking = isSpeaking && speakingMessageId == msg.id,
                                directiveExecuted = cacheKey in executedDirectiveKeys,
                                onToggleSpeak = { onSpeakMessage(msg) },
                                onCopy = {
                                    DeviceActionExecutor.copyToClipboard(context, msg.text)
                                    onCopiedFeedback()
                                },
                                onShare = { DeviceActionExecutor.shareText(context, msg.text) },
                                onExecuteDirective = { onExecuteDirective(msg) },
                                onCodeCopied = onCopiedFeedback,
                            )
                        }
                    }

                    if (isThinking || streamingText.isNotEmpty()) {
                        item(key = "live_streaming_turn") {
                            StreamingAssistantBlock(
                                language = language,
                                orbState = orbState,
                                streamingText = streamingText,
                                onCodeCopied = onCopiedFeedback,
                            )
                        }
                    }
                }
            }
        }

        // Live transparent voice transcript bar when speaking mid-conversation
        AnimatedVisibility(
            visible = hasConversation && orbState == CoreOrbState.LISTENING,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = null,
                        tint = AegisTheme.extended.cyanGlow,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = partialTranscript.ifBlank {
                            AegisCopy.t(language, "শুনছি, বলুন…", "Listening, speak now…")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Transparent AI error banner with Retry
        AnimatedVisibility(
            visible = !aiError.isNullOrBlank(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = aiError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRetryError) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = AegisCopy.t(language, "আবার", "Retry"),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                    IconButton(onClick = onDismissError, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss error",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Queued visual scan preview pill
        AnimatedVisibility(
            visible = pendingAttachment != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            pendingAttachment?.let { att ->
                val bmp = att.bitmap
                val imgBitmap = remember(bmp) { bmp?.asImageBitmap() }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AegisTheme.extended.glassCard,
                    border = BorderStroke(
                        0.9.dp,
                        if (imgBitmap != null) AegisTheme.extended.cyanHairline else AegisTheme.extended.emerald.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (imgBitmap != null) {
                            Image(
                                bitmap = imgBitmap,
                                contentDescription = att.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AegisTheme.extended.emeraldContainer,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Description,
                                        contentDescription = att.label,
                                        tint = AegisTheme.extended.emerald,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = if (imgBitmap != null) "OPTICAL FRAME" else "DOCUMENT",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (imgBitmap != null) MaterialTheme.colorScheme.primary else AegisTheme.extended.emerald,
                            )
                            Text(
                                text = att.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onClearAttachment, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = AegisCopy.t(language, "ফাইল সরান", "Remove attachment"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Floating glass command composer
        val busy = isThinking || streamingText.isNotEmpty()
        val canSend = composerText.isNotBlank() || pendingAttachment != null
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = AegisTheme.extended.glassElevated.copy(alpha = 0.94f),
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    orbState == CoreOrbState.LISTENING -> AegisTheme.extended.cyanGlow
                    canSend -> AegisTheme.extended.cyanHairline
                    else -> MaterialTheme.colorScheme.outline
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onOpenVisionPicker,
                    enabled = !busy,
                    modifier = Modifier.testTag("vision_attach_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = AegisCopy.t(language, "ছবি স্ক্যান করুন", "Attach image to scan"),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (composerText.isEmpty()) {
                        Text(
                            text = AegisCopy.t(language, "আদেশ দিন বা প্রশ্ন করুন…", "Ask or command Aegis…"),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AegisTheme.extended.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = composerText,
                        onValueChange = { if (it.length <= 4000) onComposerChange(it) },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Send,
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = { if (canSend && !busy) onSendClick() },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("command_input"),
                    )
                }

                val actionBg = when {
                    busy -> AegisTheme.extended.gold
                    canSend -> MaterialTheme.colorScheme.primary
                    orbState == CoreOrbState.LISTENING -> AegisTheme.extended.crimson
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val actionTint = when {
                    busy || canSend -> MaterialTheme.colorScheme.onPrimary
                    orbState == CoreOrbState.LISTENING -> MaterialTheme.colorScheme.onError
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    onClick = {
                        when {
                            busy -> onStopGeneration()
                            canSend -> onSendClick()
                            else -> onMicClick()
                        }
                    },
                    shape = CircleShape,
                    color = actionBg,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(
                            when {
                                busy -> "stop_generation_button"
                                canSend -> "send_message_button"
                                else -> "mic_button"
                            },
                        ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                busy || orbState == CoreOrbState.LISTENING -> Icons.Filled.Stop
                                canSend -> Icons.AutoMirrored.Filled.Send
                                else -> Icons.Filled.Mic
                            },
                            contentDescription = when {
                                busy -> AegisCopy.t(language, "থামান", "Stop generating")
                                canSend -> AegisCopy.t(language, "পাঠান", "Send message")
                                orbState == CoreOrbState.LISTENING -> AegisCopy.t(language, "শোনা বন্ধ করুন", "Stop listening")
                                else -> AegisCopy.t(language, "ভয়েস কমান্ড", "Start voice command")
                            },
                            tint = actionTint,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StandbyHeroCanvas(
    language: AegisLanguage,
    callSign: String,
    telemetry: DeviceTelemetry,
    orbState: CoreOrbState,
    voiceAmplitude: Float,
    partialTranscript: String,
    onCoreClick: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onOpenVision: () -> Unit,
) {
    val greeting = remember(language, callSign) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val safeName = callSign.ifBlank { AegisCopy.t(language, "কমান্ডার", "Commander") }
        when {
            hour < 12 -> AegisCopy.t(language, "সুপ্রভাত, $safeName", "Good morning, $safeName")
            hour < 17 -> AegisCopy.t(language, "শুভ অপরাহ্ণ, $safeName", "Good afternoon, $safeName")
            else -> AegisCopy.t(language, "শুভ সন্ধ্যা, $safeName", "Good evening, $safeName")
        }
    }

    val suggestions = remember {
        listOf(
            QuickSuggestion(
                labelBn = "আজকের ব্রিফিং",
                labelEn = "Daily briefing",
                promptBn = "আমাকে আমার সক্রিয় মিশন ও বর্তমান সময় অনুযায়ী আজকের ট্যাকটিক্যাল ব্রিফিং দাও।",
                promptEn = "Give me a concise tactical briefing based on my active missions and current time.",
            ),
            QuickSuggestion(
                labelBn = "ডিভাইস স্ক্যান",
                labelEn = "Device status",
                promptBn = "আমার ফোনের বর্তমান ব্যাটারি, তাপমাত্রা, র‍্যাম ও স্টোরেজ রিপোর্ট বিশ্লেষণ করো।",
                promptEn = "Analyze my phone's live battery, temperature, RAM, and storage status.",
            ),
            QuickSuggestion(
                labelBn = "ছবি বিশ্লেষণ",
                labelEn = "Scan visual",
                promptBn = "",
                promptEn = "",
                opensVision = true,
            ),
            QuickSuggestion(
                labelBn = "২৫ মি. ফোকাস টাইমার",
                labelEn = "25m focus timer",
                promptBn = "আমার কাজের জন্য ২৫ মিনিটের একটি ফোকাস টাইমার সেট করে দাও।",
                promptEn = "Set a 25-minute focus timer for my current work session.",
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.weight(1f))

        HolographicCore(
            state = orbState,
            amplitude = voiceAmplitude,
            size = 212.dp,
            onClick = onCoreClick,
            contentDescriptionText = AegisCopy.t(language, "কথা বলতে কোর ট্যাপ করুন", "Tap neural core to speak"),
            modifier = Modifier.testTag("hero_core_orb"),
        )

        Spacer(Modifier.height(18.dp))

        Text(
            text = when {
                orbState == CoreOrbState.LISTENING && partialTranscript.isNotBlank() -> partialTranscript
                orbState == CoreOrbState.LISTENING -> AegisCopy.t(language, "শুনছি… আপনার নির্দেশ বলুন", "Listening… state your directive")
                else -> greeting
            },
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = if (orbState == CoreOrbState.LISTENING) {
                AegisCopy.t(language, "থামাতে আবার ট্যাপ করুন", "Tap orb again to finish")
            } else {
                AegisCopy.t(
                    language,
                    "কথা বলতে কোর ট্যাপ করুন, অথবা নিচে নির্দেশ লিখুন",
                    "Tap the core to speak, or type a directive below",
                )
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(16.dp))

        // Quiet single-line live hardware readout
        val batText = if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--"
        Text(
            text = "PWR $batText  ·  RAM ${telemetry.ramPercent}%  ·  ${telemetry.networkLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = AegisTheme.extended.mutedText,
        )

        Spacer(Modifier.weight(1f))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(suggestions) { item ->
                Surface(
                    onClick = {
                        if (item.opensVision) {
                            onOpenVision()
                        } else {
                            onQuickPrompt(AegisCopy.t(language, item.promptBn, item.promptEn))
                        }
                    },
                    shape = CircleShape,
                    color = AegisTheme.extended.glassCard.copy(alpha = 0.88f),
                    border = BorderStroke(0.85.dp, AegisTheme.extended.cyanHairline),
                ) {
                    Text(
                        text = AegisCopy.t(language, item.labelBn, item.labelEn),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun UserMessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.84f),
            border = BorderStroke(0.85.dp, AegisTheme.extended.cyanHairline),
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (message.hasAttachment) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AegisTheme.extended.deepHull.copy(alpha = 0.7f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = message.attachmentLabel ?: "Optical scan",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun AssistantMessageBlock(
    language: AegisLanguage,
    message: ChatMessage,
    isCurrentlySpeaking: Boolean,
    directiveExecuted: Boolean,
    onToggleSpeak: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onExecuteDirective: () -> Unit,
    onCodeCopied: () -> Unit,
) {
    val actionType = TacticalActionType.fromWire(message.actionType)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isCurrentlySpeaking) AegisTheme.extended.gold else MaterialTheme.colorScheme.primary),
            )
            Text(
                text = "AEGIS",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
            message.modelTag?.takeIf { it.isNotBlank() }?.let { tag ->
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = AegisTheme.extended.mutedText,
                )
            }
        }

        AegisMarkdownText(
            text = message.text,
            onCodeCopied = onCodeCopied,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp),
        )

        if (actionType != TacticalActionType.NONE && !message.actionSummary.isNullOrBlank()) {
            DirectiveActionChip(
                language = language,
                type = actionType,
                summary = message.actionSummary,
                executed = directiveExecuted,
                onClick = onExecuteDirective,
                modifier = Modifier.padding(start = 16.dp, top = 2.dp),
            )
        }

        Row(
            modifier = Modifier.padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(onClick = onToggleSpeak, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (isCurrentlySpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = AegisCopy.t(language, "পড়ে শোনান", "Read aloud"),
                    tint = if (isCurrentlySpeaking) AegisTheme.extended.gold else AegisTheme.extended.mutedText,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onCopy, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = AegisCopy.t(language, "কপি", "Copy reply"),
                    tint = AegisTheme.extended.mutedText,
                    modifier = Modifier.size(17.dp),
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = AegisCopy.t(language, "শেয়ার", "Share reply"),
                    tint = AegisTheme.extended.mutedText,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

@Composable
private fun StreamingAssistantBlock(
    language: AegisLanguage,
    orbState: CoreOrbState,
    streamingText: String,
    onCodeCopied: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(12.dp),
                strokeWidth = 1.8.dp,
                color = if (orbState == CoreOrbState.THINKING) AegisTheme.extended.gold else MaterialTheme.colorScheme.primary,
            )
            Text(
                text = if (streamingText.isEmpty()) {
                    AegisCopy.t(language, "এজিস বিশ্লেষণ করছে…", "AEGIS THINKING…")
                } else {
                    "AEGIS"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (streamingText.isEmpty()) AegisTheme.extended.gold else MaterialTheme.colorScheme.primary,
            )
        }
        if (streamingText.isNotEmpty()) {
            AegisMarkdownText(
                text = streamingText,
                showCursor = true,
                onCodeCopied = onCodeCopied,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp),
            )
        }
    }
}

@Composable
private fun DirectiveActionChip(
    language: AegisLanguage,
    type: TacticalActionType,
    summary: String,
    executed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val icon: ImageVector = when (type) {
        TacticalActionType.MEMORY -> if (executed) Icons.Filled.BookmarkAdded else Icons.Filled.Psychology
        TacticalActionType.MISSION -> if (executed) Icons.Filled.CheckCircle else Icons.Filled.TaskAlt
        TacticalActionType.NOTE -> if (executed) Icons.Filled.BookmarkAdded else Icons.Filled.Bookmark
        TacticalActionType.ALARM -> Icons.Filled.Alarm
        TacticalActionType.TIMER -> Icons.Filled.Timer
        TacticalActionType.SEARCH -> Icons.Filled.Search
        TacticalActionType.EMAIL -> Icons.Filled.Email
        TacticalActionType.FLASHLIGHT -> Icons.Filled.FlashlightOn
        TacticalActionType.OPEN_SETTINGS -> Icons.Filled.Settings
        TacticalActionType.OPEN_MAPS -> Icons.Filled.Map
        TacticalActionType.OPEN_CALCULATOR -> Icons.Filled.Calculate
        TacticalActionType.OPEN_BROWSER -> Icons.Filled.Public
        TacticalActionType.CALL -> Icons.Filled.Call
        TacticalActionType.SMS -> Icons.Filled.Sms
        TacticalActionType.CALENDAR -> Icons.Filled.Event
        TacticalActionType.CREATE_PDF -> Icons.Filled.PictureAsPdf
        TacticalActionType.PLUGIN -> Icons.Filled.Extension
        TacticalActionType.NONE -> Icons.Filled.AutoAwesome
    }
    val label = when (type) {
        TacticalActionType.MEMORY -> if (executed) {
            AegisCopy.t(language, "মেমোরিতে সংরক্ষিত", "SAVED TO MEMORY")
        } else {
            AegisCopy.t(language, "মেমোরিতে রাখুন", "SAVE MEMORY")
        }
        TacticalActionType.MISSION -> if (executed) {
            AegisCopy.t(language, "কাজে যুক্ত হয়েছে", "ADDED TO TASKS")
        } else {
            AegisCopy.t(language, "কাজ যুক্ত করুন", "ADD TASK")
        }
        TacticalActionType.NOTE -> if (executed) {
            AegisCopy.t(language, "নোটে সংরক্ষিত", "SAVED TO NOTES")
        } else {
            AegisCopy.t(language, "নোট সেভ করুন", "SAVE NOTE")
        }
        TacticalActionType.ALARM -> AegisCopy.t(language, "অ্যালার্ম খুলুন", "SET ALARM")
        TacticalActionType.TIMER -> AegisCopy.t(language, "টাইমার চালু করুন", "START TIMER")
        TacticalActionType.SEARCH -> AegisCopy.t(language, "ওয়েবে খুঁজুন", "WEB SEARCH")
        TacticalActionType.EMAIL -> AegisCopy.t(language, "ইমেইল ড্রাফট", "DRAFT EMAIL")
        TacticalActionType.FLASHLIGHT -> AegisCopy.t(language, "ফ্ল্যাশলাইট", "FLASHLIGHT")
        TacticalActionType.OPEN_SETTINGS -> AegisCopy.t(language, "সেটিংস খুলুন", "OPEN SETTINGS")
        TacticalActionType.OPEN_MAPS -> AegisCopy.t(language, "ম্যাপস খুলুন", "OPEN MAPS")
        TacticalActionType.OPEN_CALCULATOR -> AegisCopy.t(language, "ক্যালকুলেটর", "CALCULATOR")
        TacticalActionType.OPEN_BROWSER -> AegisCopy.t(language, "ব্রাউজার খুলুন", "OPEN BROWSER")
        TacticalActionType.CALL -> AegisCopy.t(language, "কল ডায়াল", "DIAL CALL")
        TacticalActionType.SMS -> AegisCopy.t(language, "মেসেজ লিখুন", "COMPOSE SMS")
        TacticalActionType.CALENDAR -> AegisCopy.t(language, "ক্যালেন্ডার ইভেন্ট", "ADD CALENDAR EVENT")
        TacticalActionType.CREATE_PDF -> if (executed) {
            AegisCopy.t(language, "PDF তৈরি হয়েছে", "PDF GENERATED")
        } else {
            AegisCopy.t(language, "PDF রিপোর্ট তৈরি", "EXPORT PDF")
        }
        TacticalActionType.PLUGIN -> AegisCopy.t(language, "প্লাগইন চালান", "RUN PLUGIN")
        TacticalActionType.NONE -> ""
    }
    val accent = when {
        executed && (type == TacticalActionType.MEMORY || type == TacticalActionType.MISSION || type == TacticalActionType.NOTE) -> AegisTheme.extended.emerald
        type == TacticalActionType.ALARM || type == TacticalActionType.TIMER || type == TacticalActionType.FLASHLIGHT -> AegisTheme.extended.gold
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = AegisTheme.extended.glassCard,
        border = BorderStroke(0.95.dp, accent.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
