package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AppSettingsAlt
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AegisCopy
import com.example.model.AegisLanguage
import com.example.model.DeviceTelemetry
import com.example.model.InstalledAppInfo
import com.example.ui.components.AegisGlassCard
import com.example.ui.theme.AegisTheme
import java.util.Locale

private data class ControlTileSpec(
    val id: String,
    val icon: ImageVector,
    val label: String,
    val tint: Color,
    val onClick: () -> Unit,
)

@Composable
fun PhoneControlScreen(
    language: AegisLanguage,
    telemetry: DeviceTelemetry,
    isTorchOn: Boolean,
    hasFlash: Boolean,
    installedApps: List<InstalledAppInfo>,
    loadingApps: Boolean,
    favoritePackages: Set<String>,
    onLoadApps: () -> Unit,
    onBack: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenAppPermissions: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenMaps: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenAlarm: () -> Unit,
    onPickFile: () -> Unit,
    onShareDeviceSummary: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onToggleFavoriteApp: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val extended = AegisTheme.extended
    var query by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (installedApps.isEmpty()) {
            onLoadApps()
        }
    }

    val filteredApps = remember(installedApps, favoritePackages, query) {
        val q = query.trim().lowercase(Locale.getDefault())
        installedApps
            .filter { q.isEmpty() || it.label.lowercase(Locale.getDefault()).contains(q) || it.packageName.lowercase(Locale.getDefault()).contains(q) }
            .sortedWith(compareByDescending<InstalledAppInfo> { it.packageName in favoritePackages }.thenBy { it.label.lowercase(Locale.getDefault()) })
    }

    val tiles = listOf(
        ControlTileSpec("wifi", Icons.Filled.Public, "Wi-Fi", MaterialTheme.colorScheme.primary, onOpenWifi),
        ControlTileSpec("bt", Icons.Filled.Bluetooth, "Bluetooth", extended.neuralBlue, onOpenBluetooth),
        ControlTileSpec("calc", Icons.Filled.Calculate, AegisCopy.t(language, "ক্যালকুলেটর", "Calculator"), extended.gold, onOpenCalculator),
        ControlTileSpec("maps", Icons.Filled.Map, AegisCopy.t(language, "ম্যাপস", "Maps"), extended.emerald, onOpenMaps),
        ControlTileSpec("browser", Icons.Filled.Public, AegisCopy.t(language, "ব্রাউজার", "Browser"), extended.cyanGlow, onOpenBrowser),
        ControlTileSpec("camera", Icons.Filled.CameraAlt, AegisCopy.t(language, "ক্যামেরা", "Camera"), extended.violetBright, onOpenCamera),
        ControlTileSpec("alarm", Icons.Filled.Alarm, AegisCopy.t(language, "অ্যালার্ম", "Alarm"), extended.goldBright, onOpenAlarm),
        ControlTileSpec("file", Icons.Filled.FolderOpen, AegisCopy.t(language, "ফাইল", "Pick File"), extended.emerald, onPickFile),
        ControlTileSpec("notif", Icons.Filled.NotificationsActive, AegisCopy.t(language, "নোটিফিকেশন", "Notif Access"), extended.violet, onOpenNotificationAccess),
        ControlTileSpec("perms", Icons.Filled.AppSettingsAlt, AegisCopy.t(language, "অনুমতি", "Permissions"), extended.mutedText, onOpenAppPermissions),
        ControlTileSpec("settings", Icons.Filled.Settings, AegisCopy.t(language, "ফোন সেটিংস", "Settings"), MaterialTheme.colorScheme.onSurface, onOpenSettings),
        ControlTileSpec("share", Icons.Filled.Share, AegisCopy.t(language, "তথ্য শেয়ার", "Share Info"), MaterialTheme.colorScheme.primary, onShareDeviceSummary),
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("phone_control_list"),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("phone_control_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = AegisCopy.t(language, "ফিরে যান", "Back"),
                        )
                    }
                    Column {
                        Text(
                            text = AegisCopy.t(language, "ফোন কন্ট্রোল ও অ্যাপস", "Phone Control & Apps"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = AegisCopy.t(language, "অফিশিয়াল Android API নিয়ন্ত্রণ", "Official Android permission-safe controls"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Confirmed Hardware Flashlight Card
            item(key = "flashlight") {
                AegisGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentBorder = if (isTorchOn) extended.goldBright.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (isTorchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                                contentDescription = null,
                                tint = if (isTorchOn) extended.goldBright else extended.mutedText,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = AegisCopy.t(language, "ফ্ল্যাশলাইট", "Flashlight"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = when {
                                        !hasFlash -> AegisCopy.t(language, "এই ডিভাইসে ফ্ল্যাশ নেই", "No flash hardware detected")
                                        isTorchOn -> AegisCopy.t(language, "চালু আছে (নিশ্চিতকৃত)", "ON (hardware confirmed)")
                                        else -> AegisCopy.t(language, "বন্ধ আছে", "OFF")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = isTorchOn,
                            enabled = hasFlash,
                            onCheckedChange = { onToggleFlashlight() },
                            modifier = Modifier.testTag("control_flashlight_switch"),
                        )
                    }
                }
            }

            // Device snapshot card
            item(key = "device_info") {
                AegisGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentBorder = extended.cyanHairline,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (telemetry.charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                            contentDescription = null,
                            tint = extended.emerald,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "${telemetry.deviceModel} • Android ${telemetry.androidVersion}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${AegisCopy.t(language, "ব্যাটারি", "Battery")} ${if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--"} • " +
                                    "RAM ${telemetry.ramPercent}% • " +
                                    "${AegisCopy.t(language, "ফ্রি", "Free")} ${"%.1f".format(Locale.US, telemetry.storageFreeGb)} GB • ${telemetry.networkLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // System launchers grid (3 columns)
            items(tiles.chunked(3), key = { row -> row.joinToString("_") { it.id } }) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowItems.forEach { spec ->
                        AegisGlassCard(
                            modifier = Modifier
                                .weight(1f)
                                .height(78.dp)
                                .testTag("control_tile_${spec.id}"),
                            accentBorder = spec.tint.copy(alpha = 0.28f),
                            cornerRadius = 16.dp,
                            onClick = spec.onClick,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(spec.icon, contentDescription = spec.label, tint = spec.tint, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = spec.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Installed apps section header & search
            item(key = "apps_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = AegisCopy.t(
                            language,
                            "ইনস্টলড অ্যাপস (${installedApps.size}) — প্রিয়তে পিন করতে স্টার চাপুন",
                            "INSTALLED APPS (${installedApps.size}) — STAR TO PIN TO HOME",
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.violetBright,
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = {
                            Text(AegisCopy.t(language, "অ্যাপ খুঁজুন…", "Search apps…"))
                        },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = AegisCopy.t(language, "মুছুন", "Clear"))
                                }
                            }
                        } else null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("control_app_search_input"),
                    )
                }
            }

            if (loadingApps) {
                item(key = "apps_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                items(filteredApps, key = { it.packageName }) { app ->
                    val pinned = app.packageName in favoritePackages
                    AegisGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("installed_app_${app.packageName}"),
                        accentBorder = if (pinned) extended.violetHairline else MaterialTheme.colorScheme.outline,
                        cornerRadius = 14.dp,
                        onClick = { onLaunchApp(app.packageName) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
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
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavoriteApp(app.packageName) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("star_app_${app.packageName}"),
                            ) {
                                Icon(
                                    imageVector = if (pinned) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = if (pinned) {
                                        AegisCopy.t(language, "প্রিয় থেকে সরান", "Unpin favorite")
                                    } else {
                                        AegisCopy.t(language, "প্রিয়তে যোগ করুন", "Pin to home")
                                    },
                                    tint = if (pinned) extended.goldBright else extended.mutedText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
