package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AegisCopy
import com.example.model.AegisLanguage
import com.example.model.CoreOrbState
import com.example.model.VoiceEmotion
import com.example.model.VoiceProfile
import com.example.model.VoiceServiceMode
import com.example.ui.components.AegisGlassCard
import com.example.ui.components.HolographicCore
import com.example.ui.theme.AegisTheme

@Composable
fun VoiceAssistantScreen(
    language: AegisLanguage,
    orbState: CoreOrbState,
    amplitude: Float,
    serviceMode: VoiceServiceMode,
    wakeWordEnabled: Boolean,
    isSpeaking: Boolean,
    isSynthesizing: Boolean,
    partialTranscript: String,
    lastUserTranscript: String,
    lastAssistantReply: String,
    voiceProfile: VoiceProfile,
    voiceEmotion: VoiceEmotion,
    onBack: () -> Unit,
    onStartContinuous: () -> Unit,
    onPauseContinuous: () -> Unit,
    onResumeContinuous: () -> Unit,
    onStopContinuous: () -> Unit,
    onInterruptAndListen: () -> Unit,
    onSingleTapOrb: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onOpenVoiceStudio: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val extended = AegisTheme.extended

    val modeHeadline = when {
        orbState == CoreOrbState.LISTENING -> if (wakeWordEnabled && serviceMode == VoiceServiceMode.LISTENING) {
            AegisCopy.t(language, "\"হ্যালো আরিয়া\" বলুন বা নির্দেশ দিন…", "Listening for \"Hello Aria\"…")
        } else {
            AegisCopy.t(language, "মনোযোগ দিয়ে শুনছি…", "Listening carefully…")
        }
        isSynthesizing -> AegisCopy.t(language, "কণ্ঠস্বর প্রস্তুত হচ্ছে…", "Synthesizing voice…")
        isSpeaking -> AegisCopy.t(language, "আরিয়া কথা বলছে", "Aria is speaking")
        orbState == CoreOrbState.THINKING || orbState == CoreOrbState.STREAMING ->
            AegisCopy.t(language, "উত্তর ভাবছি…", "Thinking…")
        serviceMode == VoiceServiceMode.PAUSED -> AegisCopy.t(language, "লিসেনিং বিরতিতে আছে", "Listening paused")
        serviceMode == VoiceServiceMode.LISTENING -> AegisCopy.t(language, "হ্যান্ডস-ফ্রি সক্রিয়", "Hands-free active")
        else -> AegisCopy.t(language, "ভয়েস প্রস্তুত", "Voice standing by")
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("voice_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = AegisCopy.t(language, "ফিরে যান", "Back"),
                        )
                    }
                    Column {
                        Text(
                            text = AegisCopy.t(language, "লাইভ ভয়েস অ্যাসিস্ট্যান্ট", "Live Voice Assistant"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = AegisCopy.t(language, "ফোরগ্রাউন্ড মাইক্রোফোন সার্ভিস", "Foreground microphone service"),
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.violetBright,
                        )
                    }
                }
                Surface(
                    onClick = onOpenVoiceStudio,
                    shape = RoundedCornerShape(999.dp),
                    color = extended.violetContainer,
                    border = BorderStroke(0.8.dp, extended.violetHairline),
                    modifier = Modifier.testTag("voice_studio_shortcut"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = extended.violetBright,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = voiceProfile.apiName,
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.violetBright,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            HolographicCore(
                state = orbState,
                amplitude = amplitude,
                size = 228.dp,
                onClick = if (isSpeaking || isSynthesizing) onInterruptAndListen else onSingleTapOrb,
                contentDescriptionText = modeHeadline,
                modifier = Modifier.testTag("voice_live_orb"),
            )

            Text(
                text = modeHeadline,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Text(
                text = "${AegisCopy.voiceProfileLabel(language, voiceProfile)}  •  ${AegisCopy.voiceEmotionLabel(language, voiceEmotion)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (isSpeaking || isSynthesizing) {
                Button(
                    onClick = onInterruptAndListen,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.crimsonContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    border = BorderStroke(1.dp, extended.crimson.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    modifier = Modifier.testTag("voice_barge_in_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, tint = extended.crimson)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(AegisCopy.t(language, "থামান এবং আমার কথা শুনুন", "Interrupt & Speak"))
                }
            }

            // Genuine Start / Pause / Resume / Stop foreground controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (serviceMode) {
                    VoiceServiceMode.STOPPED -> {
                        Button(
                            onClick = onStartContinuous,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("voice_start_service_btn"),
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(AegisCopy.t(language, "ধারাবাহিক লিসেনিং চালু করুন", "Start Continuous Listening"))
                        }
                    }
                    VoiceServiceMode.LISTENING -> {
                        FilledTonalButton(
                            onClick = onPauseContinuous,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("voice_pause_service_btn"),
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(AegisCopy.t(language, "বিরতি", "Pause"))
                        }
                        OutlinedButton(
                            onClick = onStopContinuous,
                            border = BorderStroke(1.dp, extended.crimson.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("voice_stop_service_btn"),
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, tint = extended.crimson)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(AegisCopy.t(language, "বন্ধ করুন", "Stop"), color = extended.crimson)
                        }
                    }
                    VoiceServiceMode.PAUSED -> {
                        Button(
                            onClick = onResumeContinuous,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("voice_resume_service_btn"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(AegisCopy.t(language, "পুনরায় চালু", "Resume"))
                        }
                        OutlinedButton(
                            onClick = onStopContinuous,
                            border = BorderStroke(1.dp, extended.crimson.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("voice_stop_service_btn"),
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, tint = extended.crimson)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(AegisCopy.t(language, "বন্ধ করুন", "Stop"), color = extended.crimson)
                        }
                    }
                }
            }

            // Live transcript preview
            if (partialTranscript.isNotBlank() || lastUserTranscript.isNotBlank() || lastAssistantReply.isNotBlank()) {
                AegisGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentBorder = extended.cyanHairline,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val userLine = partialTranscript.ifBlank { lastUserTranscript }
                        if (userLine.isNotBlank()) {
                            Column {
                                Text(
                                    text = if (partialTranscript.isNotBlank()) {
                                        AegisCopy.t(language, "লাইভ ইনপুট", "LIVE INPUT")
                                    } else {
                                        AegisCopy.t(language, "আপনি বলেছেন", "YOU SAID")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = userLine,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (lastAssistantReply.isNotBlank()) {
                            Column {
                                Text(
                                    text = "ARIA AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.violetBright,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = lastAssistantReply,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Wake word switch & honest Android disclosure
            AegisGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentBorder = extended.violetHairline,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AegisCopy.t(language, "ওয়েক-ওয়ার্ড: \"হ্যালো আরিয়া\"", "Wake word: \"Hello Aria\""),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = AegisCopy.t(
                                    language,
                                    "চালু থাকলে ধারাবাহিক মোডে শুধু \"Hello Aria\" বা \"হ্যালো আরিয়া\" দিয়ে শুরু হলে উত্তর দেবে।",
                                    "When enabled in continuous mode, Aria only responds to phrases addressed to \"Hello Aria\".",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = wakeWordEnabled,
                            onCheckedChange = onToggleWakeWord,
                            modifier = Modifier.testTag("voice_wake_word_switch"),
                        )
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = extended.gold,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = AegisCopy.t(
                                language,
                                "Android সীমাবদ্ধতা: ধারাবাহিক লিসেনিং একটি স্থায়ী ফোরগ্রাউন্ড নোটিফিকেশনসহ কাজ করে। স্ক্রিন বন্ধ বা ডিপ স্লিপ অবস্থায় সিস্টেম-লেভেল হটওয়ার্ড ডিটেকশন সাধারণ অ্যাপের জন্য Android অনুমোদন করে না।",
                                "Android limitation: Continuous listening runs with a visible foreground notification. Always-on screen-off hotword detection requires privileged OS DSP access unavailable to regular apps.",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
