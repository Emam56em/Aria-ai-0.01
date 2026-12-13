package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AegisCopy
import com.example.model.AegisLanguage
import com.example.model.AegisTab
import com.example.model.CoreOrbState
import com.example.model.DeviceTelemetry
import com.example.model.InstalledAppInfo
import com.example.model.VoiceServiceMode
import com.example.model.WeatherUiState
import com.example.ui.components.AegisGlassCard
import com.example.ui.components.HolographicCore
import com.example.ui.theme.AegisTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    callSign: String,
    language: AegisLanguage,
    orbState: CoreOrbState,
    amplitude: Float,
    voiceServiceMode: VoiceServiceMode,
    wakeWordEnabled: Boolean,
    telemetry: DeviceTelemetry,
    weatherState: WeatherUiState,
    isTorchOn: Boolean,
    hasFlash: Boolean,
    favoriteApps: List<InstalledAppInfo>,
    memoryCount: Int,
    pendingMissionCount: Int,
    noteCount: Int,
    onOrbTap: () -> Unit,
    onNavigate: (AegisTab) -> Unit,
    onToggleFlashlight: () -> Unit,
    onPickDocument: () -> Unit,
    onRequestWeatherPermission: () -> Unit,
    onRefreshWeather: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onNewNote: () -> Unit,
) {
    val extended = AegisTheme.extended
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val remainder = 1_000L - (nowMillis % 1_000L)
            delay(remainder.coerceIn(250L, 1_000L))
        }
    }

    val locale = remember(language) {
        if (language == AegisLanguage.BN) Locale.forLanguageTag("bn-BD") else Locale.getDefault()
    }
    val timeText = remember(nowMillis / 1000L, locale) {
        SimpleDateFormat("hh:mm a", locale).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis / 60_000L, locale) {
        SimpleDateFormat("EEEE, d MMMM yyyy", locale).format(Date(nowMillis))
    }
    val hour24 = remember(nowMillis / 60_000L) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
    }

    val statusText = when {
        voiceServiceMode == VoiceServiceMode.LISTENING -> AegisCopy.t(language, "লাইভ শুনছি", "LIVE LISTENING")
        voiceServiceMode == VoiceServiceMode.PAUSED -> AegisCopy.t(language, "বিরতিতে", "PAUSED")
        orbState == CoreOrbState.LISTENING -> AegisCopy.t(language, "শুনছি…", "LISTENING")
        orbState == CoreOrbState.THINKING || orbState == CoreOrbState.STREAMING -> AegisCopy.t(language, "বিশ্লেষণ করছি…", "THINKING")
        orbState == CoreOrbState.SPEAKING -> AegisCopy.t(language, "কথা বলছি", "SPEAKING")
        orbState == CoreOrbState.ERROR -> AegisCopy.t(language, "সংযোগ ত্রুটি", "ERROR")
        telemetry.online -> AegisCopy.t(language, "অনলাইন • প্রস্তুত", "ONLINE • READY")
        else -> AegisCopy.t(language, "অফলাইন", "OFFLINE")
    }
    val statusColor = when {
        orbState == CoreOrbState.ERROR -> extended.crimson
        !telemetry.online -> extended.gold
        voiceServiceMode == VoiceServiceMode.LISTENING || orbState == CoreOrbState.LISTENING -> extended.cyanGlow
        orbState == CoreOrbState.SPEAKING -> extended.violetBright
        else -> extended.emerald
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("home_dashboard_list"),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. ARIA AI header & live status pill
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "ARIA AI",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = statusColor.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, statusColor.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(statusColor),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (telemetry.batteryPercent >= 0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = extended.glassCard,
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (telemetry.charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                        contentDescription = null,
                                        tint = if (telemetry.batteryPercent <= 20) extended.crimson else extended.emerald,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${telemetry.batteryPercent}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        IconButton(
                            onClick = { onNavigate(AegisTab.SYSTEM) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = AegisCopy.t(language, "সেটিংস", "Settings"),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // 2. Dynamic clock, date & 3. Central animated AI orb & 4. Personalized greeting
            item(key = "hero_orb") {
                AegisGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentBorder = extended.cyanHairline,
                    containerColor = extended.deepHull.copy(alpha = 0.72f),
                    cornerRadius = 26.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        HolographicCore(
                            state = orbState,
                            amplitude = amplitude,
                            size = 188.dp,
                            onClick = onOrbTap,
                            contentDescriptionText = AegisCopy.t(
                                language,
                                "আরিয়ার সাথে কথা বলতে ট্যাপ করুন",
                                "Tap to speak with Aria AI",
                            ),
                            modifier = Modifier.testTag("home_aria_orb"),
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "${AegisCopy.greetingForHour(language, hour24)}, $callSign",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (orbState == CoreOrbState.SPEAKING) {
                                AegisCopy.t(language, "কথা থামাতে অর্বে ট্যাপ করুন", "Tap the orb to interrupt")
                            } else {
                                AegisCopy.t(
                                    language,
                                    "দ্রুত কথা বলতে অর্বে ট্যাপ করুন — আমি শুনছি।",
                                    "Tap the orb to speak — Aria is standing by.",
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // 5. Quick Actions Grid (6 real actions)
            item(key = "quick_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = AegisCopy.t(language, "দ্রুত অ্যাকশন", "QUICK ACTIONS"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickActionTile(
                            icon = Icons.AutoMirrored.Filled.Chat,
                            label = AegisCopy.t(language, "এআই চ্যাট", "AI Chat"),
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = { onNavigate(AegisTab.CORE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_chat_btn"),
                        )
                        QuickActionTile(
                            icon = Icons.Filled.Mic,
                            label = AegisCopy.t(language, "লাইভ ভয়েস", "Live Voice"),
                            accent = extended.violetBright,
                            onClick = { onNavigate(AegisTab.VOICE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_voice_btn"),
                        )
                        QuickActionTile(
                            icon = Icons.Filled.CameraAlt,
                            label = AegisCopy.t(language, "ক্যামেরা ভিশন", "Vision"),
                            accent = extended.cyanGlow,
                            onClick = { onNavigate(AegisTab.VISION) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_vision_btn"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickActionTile(
                            icon = if (isTorchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                            label = if (isTorchOn) {
                                AegisCopy.t(language, "ফ্ল্যাশ চালু", "Torch ON")
                            } else {
                                AegisCopy.t(language, "ফ্ল্যাশলাইট", "Flashlight")
                            },
                            accent = if (isTorchOn) extended.goldBright else if (hasFlash) extended.gold else extended.mutedText,
                            onClick = onToggleFlashlight,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_torch_btn"),
                        )
                        QuickActionTile(
                            icon = Icons.Filled.Description,
                            label = AegisCopy.t(language, "ডকুমেন্ট", "Document"),
                            accent = extended.emerald,
                            onClick = onPickDocument,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_doc_btn"),
                        )
                        QuickActionTile(
                            icon = Icons.Filled.SettingsRemote,
                            label = AegisCopy.t(language, "ফোন কন্ট্রোল", "Controls"),
                            accent = extended.neuralBlue,
                            onClick = { onNavigate(AegisTab.PHONE_CONTROL) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_control_btn"),
                        )
                    }
                }
            }

            // 6. Live Weather Card
            item(key = "weather") {
                WeatherCard(
                    language = language,
                    state = weatherState,
                    onRequestPermission = onRequestWeatherPermission,
                    onRefresh = onRefreshWeather,
                )
            }

            // 7. Favorite Android Apps
            item(key = "favorite_apps") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = AegisCopy.t(language, "প্রিয় অ্যাপস", "FAVORITE APPS"),
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.violetBright,
                        )
                        Surface(
                            onClick = { onNavigate(AegisTab.PHONE_CONTROL) },
                            shape = RoundedCornerShape(999.dp),
                            color = extended.violetContainer,
                            border = BorderStroke(0.8.dp, extended.violetHairline),
                            modifier = Modifier.testTag("home_manage_apps_btn"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Apps,
                                    contentDescription = null,
                                    tint = extended.violetBright,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = AegisCopy.t(language, "সব অ্যাপ", "Manage"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.violetBright,
                                )
                            }
                        }
                    }

                    if (favoriteApps.isEmpty()) {
                        AegisGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentBorder = extended.violetHairline,
                            onClick = { onNavigate(AegisTab.PHONE_CONTROL) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = extended.violetBright,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = AegisCopy.t(
                                        language,
                                        "ফোন কন্ট্রোল থেকে আপনার প্রিয় অ্যাপ স্টার করে এখানে পিন করুন।",
                                        "Star apps in Phone Control to pin instant shortcuts here.",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(favoriteApps, key = { it.packageName }) { app ->
                                AegisGlassCard(
                                    modifier = Modifier
                                        .width(82.dp)
                                        .testTag("fav_app_${app.packageName}"),
                                    accentBorder = MaterialTheme.colorScheme.outline,
                                    cornerRadius = 16.dp,
                                    onClick = { onLaunchApp(app.packageName) },
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        if (app.icon != null) {
                                            Image(
                                                bitmap = app.icon.asImageBitmap(),
                                                contentDescription = app.label,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(RoundedCornerShape(10.dp)),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Apps,
                                                contentDescription = app.label,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(36.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 8. Voice Assistant status card & 9. Memory / Productivity status card
            item(key = "status_cards") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AegisGlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_voice_status_card"),
                        accentBorder = extended.violetHairline,
                        onClick = { onNavigate(AegisTab.VOICE) },
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = extended.violetBright,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = AegisCopy.t(language, "ভয়েস অ্যাসিস্ট্যান্ট", "Voice Assistant"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (voiceServiceMode) {
                                    VoiceServiceMode.LISTENING -> AegisCopy.t(language, "চালু আছে", "Active")
                                    VoiceServiceMode.PAUSED -> AegisCopy.t(language, "বিরতিতে", "Paused")
                                    VoiceServiceMode.STOPPED -> AegisCopy.t(language, "বন্ধ আছে", "Standby")
                                } + if (wakeWordEnabled) {
                                    AegisCopy.t(language, " • ওয়েক-ওয়ার্ড", " • Wake word")
                                } else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    AegisGlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_protocols_card"),
                        accentBorder = extended.goldHairline,
                        onClick = { onNavigate(AegisTab.PROTOCOLS) },
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = extended.gold,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = AegisCopy.t(language, "নিউরাল প্রোটোকল", "Neural Modes"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = AegisCopy.t(language, "ব্রিফিং, কোড, ফোকাস", "Briefing, code, focus"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "memory_summary") {
                AegisGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_memory_status_card"),
                    accentBorder = extended.cyanHairline,
                    onClick = { onNavigate(AegisTab.MISSIONS) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            MiniStat(
                                icon = Icons.Filled.TaskAlt,
                                value = pendingMissionCount.toString(),
                                label = AegisCopy.t(language, "কাজ", "Tasks"),
                                tint = extended.gold,
                            )
                            MiniStat(
                                icon = Icons.Filled.Psychology,
                                value = memoryCount.toString(),
                                label = AegisCopy.t(language, "মেমোরি", "Memory"),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            MiniStat(
                                icon = Icons.Filled.Bookmark,
                                value = noteCount.toString(),
                                label = AegisCopy.t(language, "নোট", "Notes"),
                                tint = extended.emerald,
                            )
                        }
                        FilledTonalButton(
                            onClick = onNewNote,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("home_new_note_btn"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(AegisCopy.t(language, "নোট", "Note"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AegisGlassCard(
        modifier = modifier.height(84.dp),
        accentBorder = accent.copy(alpha = 0.34f),
        cornerRadius = 18.dp,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WeatherCard(
    language: AegisLanguage,
    state: WeatherUiState,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
) {
    val extended = AegisTheme.extended
    AegisGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_weather_card"),
        accentBorder = extended.cyanHairline,
    ) {
        when (state) {
            WeatherUiState.PermissionRequired -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = AegisCopy.t(language, "লাইভ আবহাওয়া", "Live Weather"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = AegisCopy.t(
                                    language,
                                    "আবহাওয়া জানতে লোকেশন অনুমতি দিন।",
                                    "Grant coarse location to load current weather.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onRequestPermission,
                        modifier = Modifier.testTag("weather_allow_btn"),
                    ) {
                        Text(AegisCopy.t(language, "চালু", "Allow"))
                    }
                }
            }

            WeatherUiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = AegisCopy.t(language, "আবহাওয়া লোড হচ্ছে…", "Fetching live weather…"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            is WeatherUiState.Error -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AegisCopy.t(language, "আবহাওয়া পাওয়া যায়নি", "Weather Unavailable"),
                            style = MaterialTheme.typography.titleSmall,
                            color = extended.gold,
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("weather_retry_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = AegisCopy.t(language, "পুনরায় চেষ্টা", "Retry"),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            is WeatherUiState.Ready -> {
                val data = state.data
                val icon = if (data.weatherCode in 0..1) Icons.Filled.WbSunny else Icons.Filled.Cloud
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (data.weatherCode in 0..1) extended.goldBright else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${data.temperatureC.roundToInt()}°C",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = AegisCopy.weatherConditionLabel(language, data.weatherCode),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 3.dp),
                                )
                            }
                            Text(
                                text = "${data.locationLabel} • ${data.updatedAtLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.WaterDrop,
                                    contentDescription = null,
                                    tint = extended.mutedText,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${data.humidityPercent}%  •  ${data.windKmh.roundToInt()} km/h  •  ${AegisCopy.t(language, "অনুভূত", "Feels")} ${data.feelsLikeC.roundToInt()}°C",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.mutedText,
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("weather_refresh_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = AegisCopy.t(language, "রিফ্রেশ", "Refresh"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Column {
            Text(text = value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
