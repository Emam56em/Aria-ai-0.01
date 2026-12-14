package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AegisCopy
import com.example.model.AegisLanguage
import com.example.model.AgentRunItem
import com.example.model.AgentStepItem
import com.example.model.AgentStepStatus
import com.example.model.ChatThread
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.MissionItem
import com.example.model.MissionPriority
import com.example.model.NoteItem
import com.example.model.PendingAgentApproval
import com.example.model.PluginType
import com.example.model.ProtocolIconKey
import com.example.model.ProtocolItem
import com.example.model.SandboxPluginItem
import com.example.ui.theme.AegisTheme

fun protocolIconVector(key: ProtocolIconKey): ImageVector = when (key) {
    ProtocolIconKey.BOLT -> Icons.Filled.Bolt
    ProtocolIconKey.SHIELD -> Icons.Filled.Shield
    ProtocolIconKey.CODE -> Icons.Filled.Code
    ProtocolIconKey.VISION -> Icons.Filled.Visibility
    ProtocolIconKey.BRIEFING -> Icons.Filled.AutoAwesome
    ProtocolIconKey.FOCUS -> Icons.Filled.CenterFocusStrong
    ProtocolIconKey.ROCKET -> Icons.Filled.RocketLaunch
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadsBottomSheet(
    language: AegisLanguage,
    threads: List<ChatThread>,
    searchQuery: String,
    activeThreadId: String?,
    onSearchQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onNewThread: () -> Unit,
    onSelectThread: (String) -> Unit,
    onTogglePin: (ChatThread) -> Unit,
    onDeleteThread: (ChatThread) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "CHAT ARCHIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = AegisCopy.t(language, "সংরক্ষিত কথোপকথন", "Saved Sessions"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Button(
                    onClick = {
                        onNewThread()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("sheet_new_thread_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(AegisCopy.t(language, "নতুন", "New"))
                }
            }
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { if (it.length <= 120) onSearchQueryChange(it) },
                singleLine = true,
                placeholder = { Text(AegisCopy.t(language, "পুরনো মেসেজ খুঁজুন…", "Search conversation history…")) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = AegisCopy.t(language, "মুছুন", "Clear"))
                        }
                    }
                } else null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("threads_search_input"),
            )

            Spacer(Modifier.height(14.dp))

            if (threads.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AegisTheme.extended.glassCard,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                AegisCopy.t(language, "খুঁজে কোনো কথোপকথন পাওয়া যায়নি।", "No matching conversations found.")
                            } else {
                                AegisCopy.t(
                                    language,
                                    "এখনো কোনো চ্যাট লগ নেই। এজিসের সাথে কথা বললে এখানে স্বয়ংক্রিয়ভাবে ডিভাইসে সেভ হবে।",
                                    "No saved logs yet. Start speaking or typing to save sessions on this device.",
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(threads, key = { it.id }) { thread ->
                        val selected = thread.id == activeThreadId
                        Surface(
                            onClick = {
                                onSelectThread(thread.id)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                AegisTheme.extended.glassCard
                            },
                            border = BorderStroke(
                                width = if (selected) 1.1.dp else 0.8.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = thread.title.ifBlank { AegisCopy.t(language, "সেশন", "Session") },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (thread.lastPreview.isNotBlank()) {
                                        Text(
                                            text = thread.lastPreview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                IconButton(onClick = { onTogglePin(thread) }) {
                                    Icon(
                                        imageVector = if (thread.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = AegisCopy.t(language, "পিন", "Pin session"),
                                        tint = if (thread.pinned) AegisTheme.extended.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                IconButton(onClick = { onDeleteThread(thread) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = AegisCopy.t(language, "মুছুন", "Delete session"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisionSourceSheet(
    language: AegisLanguage,
    onDismiss: () -> Unit,
    onPickGallery: () -> Unit,
    onCaptureCamera: () -> Unit,
    onPickDocument: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "ATTACH FILE OR MEDIA",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = AegisCopy.t(language, "ইনপুট নির্বাচন করুন", "Select Input Source"),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VisionOptionTile(
                    icon = Icons.Filled.PhotoLibrary,
                    title = AegisCopy.t(language, "গ্যালারি ছবি", "Photo Library"),
                    subtitle = AegisCopy.t(language, "কোনো পারমিশন ছাড়াই", "Zero-permission picker"),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_gallery_button"),
                    onClick = {
                        onDismiss()
                        onPickGallery()
                    },
                )
                VisionOptionTile(
                    icon = Icons.Filled.CameraAlt,
                    title = AegisCopy.t(language, "ক্যামেরা স্ক্যান", "Camera Scan"),
                    subtitle = AegisCopy.t(language, "সরাসরি ছবি তুলুন", "Capture live frame"),
                    accent = AegisTheme.extended.gold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("capture_camera_button"),
                    onClick = {
                        onDismiss()
                        onCaptureCamera()
                    },
                )
            }
            Surface(
                onClick = {
                    onDismiss()
                    onPickDocument()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pick_document_button"),
                shape = RoundedCornerShape(18.dp),
                color = AegisTheme.extended.glassCard,
                border = BorderStroke(0.9.dp, AegisTheme.extended.emerald.copy(alpha = 0.48f)),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Description,
                        contentDescription = null,
                        tint = AegisTheme.extended.emerald,
                        modifier = Modifier.size(28.dp),
                    )
                    Column {
                        Text(
                            text = AegisCopy.t(language, "ডকুমেন্ট (PDF / TXT / CSV / JSON)", "Document (PDF / TXT / CSV / JSON)"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = AegisCopy.t(language, "সারাংশ, ব্যাখ্যা ও প্রশ্নোত্তর (সর্বোচ্চ 18MB)", "Summarize, inspect & ask questions (up to 18MB)"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VisionOptionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = AegisTheme.extended.glassCard,
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun NoteEditorDialog(
    language: AegisLanguage,
    existing: NoteItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, body: String, pinned: Boolean) -> Unit,
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var body by remember(existing) { mutableStateOf(existing?.body.orEmpty()) }
    var pinned by remember(existing) { mutableStateOf(existing?.pinned ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (existing == null) {
                    AegisCopy.t(language, "নতুন নোট লিখুন", "New Note")
                } else {
                    AegisCopy.t(language, "নোট সম্পাদনা", "Edit Note")
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 160) title = it },
                    label = { Text(AegisCopy.t(language, "শিরোনাম", "Title")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_title_input"),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { if (it.length <= 8000) body = it },
                    label = { Text(AegisCopy.t(language, "বিস্তারিত লেখা", "Note contents")) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_body_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = AegisCopy.t(language, "উপরে পিন করুন", "Pin to top"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim(), body.trim(), pinned) },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("note_save_button"),
            ) {
                Text(AegisCopy.t(language, "সংরক্ষণ", "Save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(AegisCopy.t(language, "বাতিল", "Cancel"))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MissionEditorDialog(
    language: AegisLanguage,
    existing: MissionItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, notes: String, priority: MissionPriority, dueLabel: String?) -> Unit,
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var dueLabel by remember(existing) { mutableStateOf(existing?.dueLabel.orEmpty()) }
    var priority by remember(existing) { mutableStateOf(MissionPriority.fromWire(existing?.priority)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (existing == null) {
                    AegisCopy.t(language, "নতুন কাজ / রিমাইন্ডার", "New Task / Reminder")
                } else {
                    AegisCopy.t(language, "কাজ সম্পাদনা", "Edit Task")
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 140) title = it },
                    label = { Text(AegisCopy.t(language, "কাজের শিরোনাম", "Task title")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mission_title_input"),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 500) notes = it },
                    label = { Text(AegisCopy.t(language, "বিস্তারিত নোট (ঐচ্ছিক)", "Notes (optional)")) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dueLabel,
                    onValueChange = { if (it.length <= 60) dueLabel = it },
                    label = { Text(AegisCopy.t(language, "সময়সীমা (যেমন: আজ রাত ৯টা)", "Schedule (e.g. Tonight 9 PM)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MissionPriority.entries.forEach { level ->
                        FilterChip(
                            selected = priority == level,
                            onClick = { priority = level },
                            label = { Text(AegisCopy.priorityLabel(language, level)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim(), notes.trim(), priority, dueLabel.trim().ifEmpty { null }) },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("mission_save_button"),
            ) {
                Text(AegisCopy.t(language, "সংরক্ষণ", "Save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(AegisCopy.t(language, "বাতিল", "Cancel"))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryEditorDialog(
    language: AegisLanguage,
    existing: MemoryItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, category: MemoryCategory, pinned: Boolean, isSensitive: Boolean) -> Unit,
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var content by remember(existing) { mutableStateOf(existing?.content.orEmpty()) }
    var category by remember(existing) { mutableStateOf(MemoryCategory.fromWire(existing?.category)) }
    var pinned by remember(existing) { mutableStateOf(existing?.pinned ?: false) }
    var isSensitive by remember(existing) { mutableStateOf(existing?.isSensitive ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (existing == null) {
                    AegisCopy.t(language, "নতুন মেমোরি যোগ করুন", "Add Personal Memory")
                } else {
                    AegisCopy.t(language, "মেমোরি সম্পাদনা", "Edit Memory")
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text(AegisCopy.t(language, "শিরোনাম", "Title")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_title_input"),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 1000) content = it },
                    label = { Text(AegisCopy.t(language, "এজিস যা মনে রাখবে", "What Aegis should remember")) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_content_input"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(AegisCopy.memoryCategoryLabel(language, cat)) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = AegisCopy.t(language, "অগ্রাধিকার পিন করুন", "Pin to active context"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AegisCopy.t(language, "Keystore এনক্রিপশন (AES-256)", "Encrypt via Android Keystore"),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = AegisCopy.t(language, "গোপন তথ্যের জন্য এনক্রিপ্টেড ভল্ট", "Encrypt payload at rest"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isSensitive,
                        onCheckedChange = { isSensitive = it },
                        modifier = Modifier.testTag("memory_sensitive_switch"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim(), content.trim(), category, pinned, isSensitive) },
                enabled = title.trim().isNotEmpty() && content.trim().isNotEmpty(),
                modifier = Modifier.testTag("memory_save_button"),
            ) {
                Text(AegisCopy.t(language, "সংরক্ষণ", "Save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(AegisCopy.t(language, "বাতিল", "Cancel"))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProtocolEditorDialog(
    language: AegisLanguage,
    existing: ProtocolItem?,
    onDismiss: () -> Unit,
    onSave: (codeName: String, title: String, prompt: String, iconKey: ProtocolIconKey) -> Unit,
) {
    var codeName by remember(existing) { mutableStateOf(existing?.codeName.orEmpty().ifBlank { "AR-07" }) }
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var prompt by remember(existing) { mutableStateOf(existing?.promptTemplate.orEmpty()) }
    var iconKey by remember(existing) { mutableStateOf(ProtocolIconKey.fromWire(existing?.iconKey)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (existing == null) {
                    AegisCopy.t(language, "কাস্টম প্রোটোকল তৈরি", "Create Custom Protocol")
                } else {
                    AegisCopy.t(language, "প্রোটোকল সম্পাদনা", "Edit Protocol")
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = codeName,
                    onValueChange = { if (it.length <= 40) codeName = it },
                    label = { Text(AegisCopy.t(language, "কোড নাম (যেমন: AR-STUDY)", "Code name (e.g. AR-STUDY)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text(AegisCopy.t(language, "প্রোটোকলের নাম", "Protocol title")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("protocol_title_input"),
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { if (it.length <= 2000) prompt = it },
                    label = { Text(AegisCopy.t(language, "এক ট্যাপে চালানোর নির্দেশনা", "Command instruction prompt")) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("protocol_prompt_input"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProtocolIconKey.entries.forEach { key ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = {
                                Icon(
                                    imageVector = protocolIconVector(key),
                                    contentDescription = key.wire,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(codeName.trim().ifEmpty { "AR-X" }, title.trim(), prompt.trim(), iconKey) },
                enabled = title.trim().isNotEmpty() && prompt.trim().isNotEmpty(),
                modifier = Modifier.testTag("protocol_save_button"),
            ) {
                Text(AegisCopy.t(language, "সংরক্ষণ", "Save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(AegisCopy.t(language, "বাতিল", "Cancel"))
            }
        },
    )
}

@Composable
fun AgentApprovalDialog(
    language: AegisLanguage,
    approval: PendingAgentApproval,
    onDecision: (Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onDecision(false) },
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = AegisTheme.extended.gold,
            )
        },
        title = {
            Text(
                text = AegisCopy.t(language, "এজেন্ট অনুমতি যাচাই", "Agent Action Approval"),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${approval.riskLevel} • ${approval.toolName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AegisTheme.extended.gold,
                )
                Text(
                    text = approval.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (approval.summary.isNotBlank()) {
                    Text(
                        text = approval.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDecision(true) },
                modifier = Modifier.testTag("approval_approve_btn"),
            ) {
                Text(AegisCopy.t(language, "অনুমোদন দিন", "Approve"))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onDecision(false) },
                modifier = Modifier.testTag("approval_deny_btn"),
            ) {
                Text(AegisCopy.t(language, "বাতিল", "Deny"))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentTimelineSheet(
    language: AegisLanguage,
    isRunning: Boolean,
    liveSteps: List<AgentStepItem>,
    recentRuns: List<AgentRunItem>,
    onDismiss: () -> Unit,
    onRunGoal: (String) -> Unit,
) {
    var goalDraft by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "AUTONOMOUS ORCHESTRATOR",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = AegisCopy.t(language, "মাল্টি-স্টেপ এজেন্ট টাইমলাইন", "Agent Execution Timeline"),
                style = MaterialTheme.typography.headlineSmall,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = goalDraft,
                    onValueChange = { if (it.length <= 400) goalDraft = it },
                    placeholder = { Text(AegisCopy.t(language, "যেমন: ব্যাটারি চেক করে PDF রিপোর্ট তৈরি করো", "Goal (e.g. Check battery & create PDF)…")) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("agent_goal_input"),
                )
                Button(
                    onClick = {
                        val g = goalDraft.trim()
                        if (g.isNotEmpty()) {
                            goalDraft = ""
                            onRunGoal(g)
                        }
                    },
                    enabled = goalDraft.trim().isNotEmpty() && !isRunning,
                    modifier = Modifier.testTag("agent_run_btn"),
                ) {
                    Text(AegisCopy.t(language, "চালান", "Run"))
                }
            }

            if (liveSteps.isNotEmpty()) {
                Text(
                    text = AegisCopy.t(language, "চলমান ধাপসমূহ", "LIVE EXECUTION STEPS"),
                    style = MaterialTheme.typography.labelSmall,
                    color = AegisTheme.extended.gold,
                )
                liveSteps.forEach { step ->
                    val statusColor = when (step.status) {
                        AgentStepStatus.VERIFIED, AgentStepStatus.RECOVERED -> AegisTheme.extended.emerald
                        AgentStepStatus.FAILED -> AegisTheme.extended.crimson
                        AgentStepStatus.AWAITING_APPROVAL, AgentStepStatus.RUNNING -> AegisTheme.extended.gold
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AegisTheme.extended.glassCard,
                        border = BorderStroke(0.8.dp, statusColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${step.toolName} • ${step.status.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                            )
                            Text(
                                text = step.detail.ifBlank { step.summary },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(recentRuns.take(10), key = { it.id }) { run ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AegisTheme.extended.glassCard,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${run.providerTag} • ${run.status}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "${run.steps.size} steps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AegisTheme.extended.mutedText,
                                )
                            }
                            Text(
                                text = run.goal,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (run.finalResult.isNotBlank()) {
                                Text(
                                    text = run.finalResult,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PluginEditorDialog(
    language: AegisLanguage,
    existing: SandboxPluginItem?,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, type: PluginType, endpointOrAction: String, templatePayload: String) -> Unit,
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var type by remember(existing) { mutableStateOf(existing?.pluginType ?: PluginType.PROMPT_MACRO) }
    var endpoint by remember(existing) { mutableStateOf(existing?.endpointOrAction.orEmpty()) }
    var payload by remember(existing) { mutableStateOf(existing?.templatePayload.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (existing == null) {
                    AegisCopy.t(language, "নতুন স্যান্ডবক্স প্লাগইন", "New Sandbox Plugin")
                } else {
                    AegisCopy.t(language, "প্লাগইন সম্পাদনা", "Edit Plugin")
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text(AegisCopy.t(language, "নাম", "Plugin name")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plugin_name_input"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PluginType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = {
                                Text(
                                    when (t) {
                                        PluginType.PROMPT_MACRO -> AegisCopy.t(language, "প্রম্পট ম্যাক্রো", "Prompt Macro")
                                        PluginType.INTENT_SHORTCUT -> AegisCopy.t(language, "অ্যাপ শর্টকাট", "Intent URL")
                                        PluginType.HTTPS_WEBHOOK -> AegisCopy.t(language, "HTTPS ওয়েবহুক", "HTTPS Webhook")
                                    },
                                )
                            },
                        )
                    }
                }
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { if (it.length <= 500) endpoint = it },
                    label = {
                        Text(
                            when (type) {
                                PluginType.HTTPS_WEBHOOK -> "HTTPS URL (https://...)"
                                PluginType.INTENT_SHORTCUT -> "URL (https://, geo:, mailto:)"
                                PluginType.PROMPT_MACRO -> AegisCopy.t(language, "ম্যাক্রো ট্রিগার / প্রম্পট", "Macro prompt template")
                            },
                        )
                    },
                    singleLine = type != PluginType.PROMPT_MACRO,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plugin_endpoint_input"),
                )
                OutlinedTextField(
                    value = payload,
                    onValueChange = { if (it.length <= 2000) payload = it },
                    label = {
                        Text(
                            AegisCopy.t(
                                language,
                                "পেলোড টেমপ্লেট (ঐচ্ছিক, {{input}} ব্যবহারযোগ্য)",
                                "Template payload (optional, supports {{input}})",
                            ),
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 240) description = it },
                    label = { Text(AegisCopy.t(language, "বর্ণনা", "Description")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), description.trim(), type, endpoint.trim(), payload.trim()) },
                enabled = name.trim().isNotEmpty() && endpoint.trim().isNotEmpty(),
                modifier = Modifier.testTag("plugin_save_button"),
            ) {
                Text(AegisCopy.t(language, "সংরক্ষণ", "Save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(AegisCopy.t(language, "বাতিল", "Cancel"))
            }
        },
    )
}
