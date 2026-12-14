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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AegisCopy
import com.example.model.AegisLanguage
import com.example.model.DataUiState
import com.example.model.KnowledgeEdgeItem
import com.example.model.KnowledgeEntityItem
import com.example.model.MemoryCategory
import com.example.model.MemoryItem
import com.example.model.MissionItem
import com.example.model.MissionPriority
import com.example.model.NoteItem
import com.example.model.RoutineSignalItem
import com.example.ui.components.AegisGlassCard
import com.example.ui.theme.AegisTheme
import java.util.Locale

@Composable
fun VaultScreen(
    language: AegisLanguage,
    missionsState: DataUiState<List<MissionItem>>,
    memoriesState: DataUiState<List<MemoryItem>>,
    notesState: DataUiState<List<NoteItem>>,
    routineSignalsState: DataUiState<List<RoutineSignalItem>> = DataUiState.Success(emptyList()),
    onBack: () -> Unit,
    onAddMission: () -> Unit,
    onEditMission: (MissionItem) -> Unit,
    onToggleMission: (MissionItem) -> Unit,
    onDeleteMission: (MissionItem) -> Unit,
    onAddMemory: () -> Unit,
    onEditMemory: (MemoryItem) -> Unit,
    onToggleMemoryPin: (MemoryItem) -> Unit,
    onDeleteMemory: (MemoryItem) -> Unit,
    onDeleteRoutineSignal: (String) -> Unit = {},
    onAddNote: () -> Unit,
    onEditNote: (NoteItem) -> Unit,
    onToggleNotePin: (NoteItem) -> Unit,
    onDeleteNote: (NoteItem) -> Unit,
    kgEntities: List<KnowledgeEntityItem> = emptyList(),
    kgEdges: List<KnowledgeEdgeItem> = emptyList(),
    onDeleteKgEntity: (String) -> Unit = {},
) {
    BackHandler(onBack = onBack)
    var sectionIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = Tasks, 1 = Memory, 2 = Notes
    var missionFilter by rememberSaveable { mutableIntStateOf(0) } // 0 = All, 1 = Active, 2 = Done
    var memoryCategoryFilter by remember { mutableStateOf<MemoryCategory?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val missions = (missionsState as? DataUiState.Success)?.data.orEmpty()
    val memories = (memoriesState as? DataUiState.Success)?.data.orEmpty()
    val notes = (notesState as? DataUiState.Success)?.data.orEmpty()
    val routineSignals = (routineSignalsState as? DataUiState.Success)?.data.orEmpty()
    val pendingCount = remember(missions) { missions.count { !it.completed } }
    val normalizedQuery = remember(searchQuery) { searchQuery.trim().lowercase(Locale.getDefault()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 820.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "AEGIS PERSONAL ARCHIVE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = AegisCopy.t(language, "কাজ, মেমোরি ও নোট", "Tasks, Memory & Notes"),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = AegisTheme.extended.glassCard,
                border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    SegmentTabButton(
                        selected = sectionIndex == 0,
                        label = "${AegisCopy.t(language, "কাজ", "Tasks")} ($pendingCount)",
                        icon = Icons.Filled.TaskAlt,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_tab_missions"),
                        onClick = { sectionIndex = 0 },
                    )
                    SegmentTabButton(
                        selected = sectionIndex == 1,
                        label = "${AegisCopy.t(language, "মেমোরি", "Memory")} (${memories.size})",
                        icon = Icons.Filled.Psychology,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_tab_memories"),
                        onClick = { sectionIndex = 1 },
                    )
                    SegmentTabButton(
                        selected = sectionIndex == 2,
                        label = "${AegisCopy.t(language, "নোট", "Notes")} (${notes.size})",
                        icon = Icons.Filled.Bookmark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_tab_notes"),
                        onClick = { sectionIndex = 2 },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { if (it.length <= 120) searchQuery = it },
                singleLine = true,
                placeholder = {
                    Text(AegisCopy.t(language, "কাজ, মেমোরি বা নোট খুঁজুন…", "Search tasks, memory, or notes…"))
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = AegisCopy.t(language, "মুছুন", "Clear"))
                        }
                    }
                } else null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_search_input"),
            )

            Spacer(Modifier.height(10.dp))

            when (sectionIndex) {
                0 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = missionFilter == 0,
                            onClick = { missionFilter = 0 },
                            label = { Text(AegisCopy.t(language, "সব", "All")) },
                        )
                        FilterChip(
                            selected = missionFilter == 1,
                            onClick = { missionFilter = 1 },
                            label = { Text(AegisCopy.t(language, "চলমান", "Active")) },
                        )
                        FilterChip(
                            selected = missionFilter == 2,
                            onClick = { missionFilter = 2 },
                            label = { Text(AegisCopy.t(language, "সম্পন্ন", "Done")) },
                        )
                    }
                    Spacer(Modifier.height(8.dp))

                    when (missionsState) {
                        is DataUiState.Loading -> CenteredLoader()
                        is DataUiState.Error -> InlineErrorState(missionsState.message)
                        is DataUiState.Success -> {
                            val filtered = remember(missions, missionFilter, normalizedQuery) {
                                missions.filter { item ->
                                    val statusOk = when (missionFilter) {
                                        1 -> !item.completed
                                        2 -> item.completed
                                        else -> true
                                    }
                                    val queryOk = normalizedQuery.isEmpty() ||
                                        item.title.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                                        item.notes.lowercase(Locale.getDefault()).contains(normalizedQuery)
                                    statusOk && queryOk
                                }
                            }
                            if (filtered.isEmpty()) {
                                EmptyVaultCard(
                                    icon = Icons.Filled.TaskAlt,
                                    title = AegisCopy.t(language, "কোনো কাজ বা রিমাইন্ডার নেই", "No tasks or reminders"),
                                    subtitle = AegisCopy.t(
                                        language,
                                        "নিচের + বাটনে চাপুন অথবা এজিসকে বলুন: \"আমার জন্য একটি কাজ যোগ করো\"।",
                                        "Tap + below or ask Aegis in chat to add a task or reminder.",
                                    ),
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(bottom = 96.dp, top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(filtered, key = { it.id }) { mission ->
                                        MissionCard(
                                            language = language,
                                            mission = mission,
                                            onToggle = { onToggleMission(mission) },
                                            onClick = { onEditMission(mission) },
                                            onDelete = { onDeleteMission(mission) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    Text(
                        text = AegisCopy.t(
                            language,
                            "এজিস প্রতিদিন আপনার কাজের ধরণ, পছন্দ-অপছন্দ ও সময়ভিত্তিক রুটিন নিজে থেকেই শেখে এবং প্রতি উত্তরে প্রয়োগ করে।",
                            "Aegis continuously learns your work style, likes, dislikes, and daily routines and adapts every reply.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = memoryCategoryFilter == null,
                                onClick = { memoryCategoryFilter = null },
                                label = { Text(AegisCopy.t(language, "সব", "All")) },
                            )
                        }
                        items(MemoryCategory.entries) { cat ->
                            FilterChip(
                                selected = memoryCategoryFilter == cat,
                                onClick = { memoryCategoryFilter = cat },
                                label = { Text(AegisCopy.memoryCategoryLabel(language, cat)) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    when (memoriesState) {
                        is DataUiState.Loading -> CenteredLoader()
                        is DataUiState.Error -> InlineErrorState(memoriesState.message)
                        is DataUiState.Success -> {
                            val filtered = remember(memories, memoryCategoryFilter, normalizedQuery) {
                                val target = memoryCategoryFilter
                                memories.filter { item ->
                                    val catOk = target == null || MemoryCategory.fromWire(item.category) == target
                                    val queryOk = normalizedQuery.isEmpty() ||
                                        item.title.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                                        item.content.lowercase(Locale.getDefault()).contains(normalizedQuery)
                                    catOk && queryOk
                                }
                            }
                            val visibleRoutines = remember(routineSignals, memoryCategoryFilter, normalizedQuery) {
                                if (memoryCategoryFilter != null && memoryCategoryFilter != MemoryCategory.ROUTINE) {
                                    emptyList()
                                } else {
                                    routineSignals.filter { r ->
                                        normalizedQuery.isEmpty() ||
                                            r.activitySummary.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                                            r.preferenceNote.lowercase(Locale.getDefault()).contains(normalizedQuery)
                                    }
                                }
                            }
                            val visibleEntities = remember(kgEntities, normalizedQuery) {
                                kgEntities.filter { ent ->
                                    normalizedQuery.isEmpty() ||
                                        ent.name.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                                        ent.entityType.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                                        ent.summary.lowercase(Locale.getDefault()).contains(normalizedQuery)
                                }
                            }
                            if (filtered.isEmpty() && visibleRoutines.isEmpty() && visibleEntities.isEmpty()) {
                                EmptyVaultCard(
                                    icon = Icons.Filled.Psychology,
                                    title = AegisCopy.t(language, "মেমোরি ভল্ট খালি", "Memory vault is empty"),
                                    subtitle = AegisCopy.t(
                                        language,
                                        "এজিসের সাথে কথা বললেই ও আপনার কাজের ধরণ, পছন্দ-অপছন্দ ও দৈনন্দিন রুটিন নিজে থেকে শিখে নেবে—অথবা নিচের + বাটনে যোগ করুন।",
                                        "Just talk with Aegis and it will learn your habits, preferences, and daily routines automatically—or tap + to add one.",
                                    ),
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(bottom = 96.dp, top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (visibleRoutines.isNotEmpty()) {
                                        item(key = "adaptive_routines_header") {
                                            Text(
                                                text = AegisCopy.t(
                                                    language,
                                                    "দৈনন্দিন সময়ভিত্তিক রুটিন (${visibleRoutines.size})",
                                                    "LEARNED TIME-OF-DAY ROUTINES (${visibleRoutines.size})",
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AegisTheme.extended.gold,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }
                                        items(visibleRoutines, key = { "routine_${it.id}" }) { signal ->
                                            RoutineSignalCard(
                                                language = language,
                                                signal = signal,
                                                onDelete = { onDeleteRoutineSignal(signal.id) },
                                            )
                                        }
                                    }
                                    if (visibleEntities.isNotEmpty()) {
                                        item(key = "kg_header") {
                                            Text(
                                                text = AegisCopy.t(
                                                    language,
                                                    "পার্সোনাল নলেজ গ্রাফ (${visibleEntities.size})",
                                                    "PERSONAL KNOWLEDGE GRAPH (${visibleEntities.size})",
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AegisTheme.extended.violetBright,
                                                modifier = Modifier.padding(top = 6.dp),
                                            )
                                        }
                                        items(visibleEntities, key = { "kg_${it.id}" }) { entity ->
                                            KnowledgeEntityCard(
                                                language = language,
                                                entity = entity,
                                                allEntities = kgEntities,
                                                allEdges = kgEdges,
                                                onDelete = { onDeleteKgEntity(entity.id) },
                                            )
                                        }
                                    }
                                    items(filtered, key = { it.id }) { mem ->
                                        MemoryCard(
                                            language = language,
                                            item = mem,
                                            onClick = { onEditMemory(mem) },
                                            onTogglePin = { onToggleMemoryPin(mem) },
                                            onDelete = { onDeleteMemory(mem) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    when (notesState) {
                        is DataUiState.Loading -> CenteredLoader()
                        is DataUiState.Error -> InlineErrorState(notesState.message)
                        is DataUiState.Success -> {
                            val filtered = remember(notes, normalizedQuery) {
                                notes.filter { item ->
                                    normalizedQuery.isEmpty() ||
                                        item.title.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                                        item.body.lowercase(Locale.getDefault()).contains(normalizedQuery)
                                }
                            }
                            if (filtered.isEmpty()) {
                                EmptyVaultCard(
                                    icon = Icons.Filled.Bookmark,
                                    title = AegisCopy.t(language, "কোনো নোট নেই", "No notes saved yet"),
                                    subtitle = AegisCopy.t(
                                        language,
                                        "নিচের + বাটনে ট্যাপ করে ব্যক্তিগত নোট লিখুন অথবা এজিসকে নোট সেভ করতে বলুন।",
                                        "Tap + below to create a note or ask Aegis in chat to save one.",
                                    ),
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(bottom = 96.dp, top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(filtered, key = { it.id }) { note ->
                                        NoteCard(
                                            language = language,
                                            note = note,
                                            onClick = { onEditNote(note) },
                                            onTogglePin = { onToggleNotePin(note) },
                                            onDelete = { onDeleteNote(note) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                when (sectionIndex) {
                    0 -> onAddMission()
                    1 -> onAddMemory()
                    else -> onAddNote()
                }
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("vault_add_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = when (sectionIndex) {
                    0 -> AegisCopy.t(language, "নতুন কাজ", "Add task")
                    1 -> AegisCopy.t(language, "নতুন মেমোরি", "Add memory")
                    else -> AegisCopy.t(language, "নতুন নোট", "Add note")
                },
            )
        }
    }
}

@Composable
private fun SegmentTabButton(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else AegisTheme.extended.glassCard,
        border = if (selected) BorderStroke(0.9.dp, AegisTheme.extended.cyanHairline) else null,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NoteCard(
    language: AegisLanguage,
    note: NoteItem,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    AegisGlassCard(
        onClick = onClick,
        accentBorder = if (note.pinned) AegisTheme.extended.emerald.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = AegisCopy.t(language, "নোট", "NOTE"),
                    style = MaterialTheme.typography.labelSmall,
                    color = AegisTheme.extended.emerald,
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onTogglePin, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = AegisCopy.t(language, "পিন", "Pin note"),
                        tint = if (note.pinned) AegisTheme.extended.emerald else AegisTheme.extended.mutedText,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = AegisCopy.t(language, "মুছুন", "Delete note"),
                        tint = AegisTheme.extended.mutedText,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 10.dp),
            )
            if (note.body.isNotBlank()) {
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun MissionCard(
    language: AegisLanguage,
    mission: MissionItem,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val priority = MissionPriority.fromWire(mission.priority)
    val priorityColor = when (priority) {
        MissionPriority.CRITICAL -> AegisTheme.extended.crimson
        MissionPriority.HIGH -> AegisTheme.extended.gold
        MissionPriority.NORMAL -> MaterialTheme.colorScheme.primary
    }

    AegisGlassCard(
        onClick = onClick,
        accentBorder = if (mission.completed) MaterialTheme.colorScheme.outline else priorityColor.copy(alpha = 0.42f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (mission.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = AegisCopy.t(language, "অবস্থা পরিবর্তন", "Toggle completion"),
                    tint = if (mission.completed) AegisTheme.extended.emerald else priorityColor,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = mission.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (mission.completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (mission.completed) AegisTheme.extended.mutedText else MaterialTheme.colorScheme.onSurface,
                )
                if (mission.notes.isNotBlank()) {
                    Text(
                        text = mission.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(
                        text = AegisCopy.priorityLabel(language, priority),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = priorityColor,
                    )
                    mission.dueLabel?.takeIf { it.isNotBlank() }?.let { due ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = AegisTheme.extended.mutedText,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = due,
                                style = MaterialTheme.typography.labelSmall,
                                color = AegisTheme.extended.mutedText,
                            )
                        }
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = AegisCopy.t(language, "মুছুন", "Delete task"),
                    tint = AegisTheme.extended.mutedText,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun MemoryCard(
    language: AegisLanguage,
    item: MemoryItem,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    val category = MemoryCategory.fromWire(item.category)
    AegisGlassCard(
        onClick = onClick,
        accentBorder = if (item.pinned) AegisTheme.extended.goldHairline else MaterialTheme.colorScheme.outline,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = AegisCopy.memoryCategoryLabel(language, category).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (item.source == "AI") {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = AegisTheme.extended.gold,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = AegisTheme.extended.gold,
                    )
                }
                if (item.isSensitive) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = AegisCopy.t(language, "এনক্রিপ্টেড মেমোরি", "Encrypted with Android Keystore"),
                        tint = AegisTheme.extended.emerald,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onTogglePin, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = if (item.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = AegisCopy.t(language, "পিন করুন", "Pin memory"),
                        tint = if (item.pinned) AegisTheme.extended.gold else AegisTheme.extended.mutedText,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = AegisCopy.t(language, "মুছুন", "Delete memory"),
                        tint = AegisTheme.extended.mutedText,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 10.dp),
            )
            Text(
                text = item.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 10.dp),
            )
        }
    }
}

@Composable
private fun RoutineSignalCard(
    language: AegisLanguage,
    signal: RoutineSignalItem,
    onDelete: () -> Unit,
) {
    val windowLabel = AegisCopy.timeBucketLabel(language, signal.timeBucket)
    AegisGlassCard(
        accentBorder = AegisTheme.extended.cyanHairline,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "$windowLabel • ~${"%02d:00".format(Locale.US, signal.typicalHour24)} (${signal.occurrences}x)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = AegisCopy.t(language, "রুটিন মুছুন", "Delete routine"),
                        tint = AegisTheme.extended.mutedText,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = signal.activitySummary,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 10.dp),
            )
            if (signal.preferenceNote.isNotBlank() || signal.dayMask.isNotBlank()) {
                val detail = buildString {
                    if (signal.preferenceNote.isNotBlank()) append(signal.preferenceNote)
                    if (signal.dayMask.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(signal.dayMask)
                    }
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun KnowledgeEntityCard(
    language: AegisLanguage,
    entity: KnowledgeEntityItem,
    allEntities: List<KnowledgeEntityItem>,
    allEdges: List<KnowledgeEdgeItem>,
    onDelete: () -> Unit,
) {
    val entityById = remember(allEntities) { allEntities.associateBy { it.id } }
    val relations = remember(entity.id, allEdges, entityById) {
        allEdges.filter { it.sourceEntityId == entity.id || it.targetEntityId == entity.id }.take(3).map { edge ->
            if (edge.sourceEntityId == entity.id) {
                "${edge.relation} -> ${entityById[edge.targetEntityId]?.name ?: edge.targetEntityId}"
            } else {
                "${entityById[edge.sourceEntityId]?.name ?: edge.sourceEntityId} -> ${edge.relation}"
            }
        }
    }
    AegisGlassCard(
        accentBorder = AegisTheme.extended.violetHairline,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Hub,
                    contentDescription = null,
                    tint = AegisTheme.extended.violetBright,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = entity.entityType,
                    style = MaterialTheme.typography.labelSmall,
                    color = AegisTheme.extended.violetBright,
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = AegisCopy.t(language, "নলেজ এন্টিটি মুছুন", "Delete graph node"),
                        tint = AegisTheme.extended.mutedText,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = entity.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 10.dp),
            )
            if (entity.summary.isNotBlank()) {
                Text(
                    text = entity.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
            if (relations.isNotEmpty()) {
                Text(
                    text = relations.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyVaultCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    AegisGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
            )
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CenteredLoader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 64.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun InlineErrorState(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.error),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(16.dp),
        )
    }
}
