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
import com.example.model.ChatThread
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.MissionItem
import com.example.model.MissionPriority
import com.example.model.NoteItem
import com.example.model.ProtocolIconKey
import com.example.model.ProtocolItem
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
                                    "এখনো কোনো চ্যাট লগ নেই। আরিয়ার সাথে কথা বললে এখানে স্বয়ংক্রিয়ভাবে ডিভাইসে সেভ হবে।",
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
    onSave: (title: String, content: String, category: MemoryCategory, pinned: Boolean) -> Unit,
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var content by remember(existing) { mutableStateOf(existing?.content.orEmpty()) }
    var category by remember(existing) { mutableStateOf(MemoryCategory.fromWire(existing?.category)) }
    var pinned by remember(existing) { mutableStateOf(existing?.pinned ?: false) }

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
                    label = { Text(AegisCopy.t(language, "আরিয়া যা মনে রাখবে", "What Aria should remember")) },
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
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim(), content.trim(), category, pinned) },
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
