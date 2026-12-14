package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AegisCopy
import com.example.model.AegisLanguage
import com.example.model.AegisTab
import com.example.model.ImageAspectOption
import com.example.model.ImageGenUiState
import com.example.model.SandboxPluginItem
import com.example.model.ToolResultUiState
import com.example.system.DeviceActionExecutor
import com.example.ui.components.AegisGlassCard
import com.example.ui.components.AegisMarkdownText
import com.example.ui.theme.AegisTheme

private enum class ActiveToolSheet {
    IMAGE_GEN,
    TRANSLATE,
    SUMMARIZE,
    WEB_SEARCH,
    PDF_EXPORT,
}

private data class ToolTile(
    val id: String,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    language: AegisLanguage,
    imageGenState: ImageGenUiState,
    toolTextState: ToolResultUiState,
    onBack: () -> Unit,
    onNavigate: (AegisTab) -> Unit,
    onPickDocument: () -> Unit,
    onNewNote: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenMaps: () -> Unit,
    onWebSearch: (String) -> Unit,
    onRefreshWeatherAndHome: () -> Unit,
    onGenerateImage: (String, ImageAspectOption) -> Unit,
    onResetImageGen: () -> Unit,
    onShareBitmap: (Bitmap) -> Unit,
    onRunTranslate: (String, String) -> Unit,
    onRunSummarize: (String) -> Unit,
    onResetToolText: () -> Unit,
    onNotify: (String) -> Unit,
    plugins: List<SandboxPluginItem> = emptyList(),
    onGeneratePdf: (String, String) -> Unit = { _, _ -> },
    onAddPlugin: () -> Unit = {},
    onTogglePlugin: (SandboxPluginItem) -> Unit = {},
    onRunPlugin: (SandboxPluginItem, String) -> Unit = { _, _ -> },
    onDeletePlugin: (SandboxPluginItem) -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val extended = AegisTheme.extended
    var activeSheet by remember { mutableStateOf<ActiveToolSheet?>(null) }
    var runningPluginTarget by remember { mutableStateOf<SandboxPluginItem?>(null) }

    val hubItems = listOf(
        ToolTile(
            id = "image_gen",
            icon = Icons.Filled.Image,
            title = AegisCopy.t(language, "ছবি তৈরি (AI)", "Image Generator"),
            subtitle = AegisCopy.t(language, "Gemini দিয়ে টেক্সট থেকে ছবি", "Create images with Gemini"),
            accent = extended.violetBright,
            onClick = { activeSheet = ActiveToolSheet.IMAGE_GEN },
        ),
        ToolTile(
            id = "translate",
            icon = Icons.Filled.Translate,
            title = AegisCopy.t(language, "অনুবাদক", "Translator"),
            subtitle = AegisCopy.t(language, "বাংলা, ইংরেজি, আরবি, হিন্দি ও আরও", "Multilingual live translation"),
            accent = MaterialTheme.colorScheme.primary,
            onClick = {
                onResetToolText()
                activeSheet = ActiveToolSheet.TRANSLATE
            },
        ),
        ToolTile(
            id = "summarize",
            icon = Icons.Filled.Summarize,
            title = AegisCopy.t(language, "সারাংশ তৈরি", "Summarizer"),
            subtitle = AegisCopy.t(language, "বড় লেখা থেকে মূল পয়েন্ট বের করুন", "Distill long notes & articles"),
            accent = extended.emerald,
            onClick = {
                onResetToolText()
                activeSheet = ActiveToolSheet.SUMMARIZE
            },
        ),
        ToolTile(
            id = "web_search",
            icon = Icons.Filled.Public,
            title = AegisCopy.t(language, "ওয়েব সার্চ", "Web Search"),
            subtitle = AegisCopy.t(language, "সরাসরি ব্রাউজারে খুঁজুন", "Search directly in browser"),
            accent = extended.cyanGlow,
            onClick = { activeSheet = ActiveToolSheet.WEB_SEARCH },
        ),
        ToolTile(
            id = "document",
            icon = Icons.Filled.Description,
            title = AegisCopy.t(language, "ডকুমেন্ট বিশ্লেষণ", "Document Reader"),
            subtitle = AegisCopy.t(language, "PDF, TXT, CSV, JSON আপলোড", "Analyze PDF, TXT, CSV, JSON"),
            accent = extended.gold,
            onClick = onPickDocument,
        ),
        ToolTile(
            id = "pdf_export",
            icon = Icons.Filled.PictureAsPdf,
            title = AegisCopy.t(language, "PDF রিপোর্ট তৈরি", "PDF Generator"),
            subtitle = AegisCopy.t(language, "মাল্টি-পেজ PDF ডকুমেন্ট এক্সপোর্ট", "Export & share multi-page PDF"),
            accent = extended.crimson,
            onClick = { activeSheet = ActiveToolSheet.PDF_EXPORT },
        ),
        ToolTile(
            id = "vision",
            icon = Icons.Filled.CameraAlt,
            title = AegisCopy.t(language, "ইমেজ স্ক্যানার", "Camera Vision"),
            subtitle = AegisCopy.t(language, "ছবি বিশ্লেষণ ও OCR লেখা পড়া", "Object vision & text OCR"),
            accent = MaterialTheme.colorScheme.primary,
            onClick = { onNavigate(AegisTab.VISION) },
        ),
        ToolTile(
            id = "live_voice",
            icon = Icons.Filled.GraphicEq,
            title = AegisCopy.t(language, "লাইভ ভয়েস", "Voice Assistant"),
            subtitle = AegisCopy.t(language, "হ্যান্ডস-ফ্রি কথোপকথন ও বিরতি", "Hands-free live voice mode"),
            accent = extended.violetBright,
            onClick = { onNavigate(AegisTab.VOICE) },
        ),
        ToolTile(
            id = "phone_control",
            icon = Icons.Filled.SettingsRemote,
            title = AegisCopy.t(language, "ফোন কন্ট্রোল", "Phone Control"),
            subtitle = AegisCopy.t(language, "ফ্ল্যাশলাইট, সেটিংস ও অ্যাপস", "Torch, settings & app launcher"),
            accent = extended.neuralBlue,
            onClick = { onNavigate(AegisTab.PHONE_CONTROL) },
        ),
        ToolTile(
            id = "protocols",
            icon = Icons.Filled.AutoAwesome,
            title = AegisCopy.t(language, "নিউরাল প্রোটোকল", "Neural Modes"),
            subtitle = AegisCopy.t(language, "ডেইলি ব্রিফিং, কোড ও ফোকাস", "Briefing, code & focus presets"),
            accent = extended.goldBright,
            onClick = { onNavigate(AegisTab.PROTOCOLS) },
        ),
        ToolTile(
            id = "new_note",
            icon = Icons.Filled.BookmarkAdd,
            title = AegisCopy.t(language, "দ্রুত নোট", "Quick Note"),
            subtitle = AegisCopy.t(language, "অফলাইন লোকাল ডাটাবেজে সেভ", "Save to on-device notes vault"),
            accent = extended.emerald,
            onClick = onNewNote,
        ),
        ToolTile(
            id = "weather",
            icon = Icons.Filled.WbSunny,
            title = AegisCopy.t(language, "আবহাওয়া", "Weather"),
            subtitle = AegisCopy.t(language, "হোমে লাইভ আবহাওয়া আপডেট", "Refresh live forecast on Home"),
            accent = extended.gold,
            onClick = onRefreshWeatherAndHome,
        ),
        ToolTile(
            id = "calculator",
            icon = Icons.Filled.Calculate,
            title = AegisCopy.t(language, "ক্যালকুলেটর", "Calculator"),
            subtitle = AegisCopy.t(language, "ফোনের ক্যালকুলেটর খুলুন", "Open device calculator"),
            accent = MaterialTheme.colorScheme.primary,
            onClick = onOpenCalculator,
        ),
        ToolTile(
            id = "maps",
            icon = Icons.Filled.Map,
            title = AegisCopy.t(language, "ম্যাপস", "Maps"),
            subtitle = AegisCopy.t(language, "নেভিগেশন ও লোকেশন খুঁজুন", "Launch maps application"),
            accent = extended.emerald,
            onClick = onOpenMaps,
        ),
        ToolTile(
            id = "settings",
            icon = Icons.Filled.Settings,
            title = AegisCopy.t(language, "সেটিংস ও ভয়েস", "Settings & Voice"),
            subtitle = AegisCopy.t(language, "কণ্ঠ, ভাষা, ডায়াগনস্টিক", "Voice studio, language & status"),
            accent = extended.mutedText,
            onClick = { onNavigate(AegisTab.SYSTEM) },
        ),
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("tools_hub_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column {
                    Text(
                        text = "AEGIS SUITE",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.violetBright,
                    )
                    Text(
                        text = AegisCopy.t(language, "এআই টুলস ও মডিউল", "AI Tools & Modules"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            items(hubItems.chunked(2), key = { row -> row.joinToString("_") { it.id } }) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { tile ->
                        AegisGlassCard(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_card_${tile.id}"),
                            accentBorder = tile.accent.copy(alpha = 0.34f),
                            onClick = tile.onClick,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = tile.icon,
                                    contentDescription = tile.title,
                                    tint = tile.accent,
                                    modifier = Modifier.size(26.dp),
                                )
                                Text(
                                    text = tile.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = tile.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (row.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Declarative Sandbox Plugin Studio
            item(key = "plugins_header") {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SANDBOX PLUGIN STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.cyanGlow,
                        )
                        Text(
                            text = AegisCopy.t(language, "কাস্টম প্লাগইন (${plugins.size})", "Custom Plugins (${plugins.size})"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    OutlinedButton(
                        onClick = onAddPlugin,
                        modifier = Modifier.testTag("tools_add_plugin_btn"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AegisCopy.t(language, "নতুন প্লাগইন", "Add Plugin"))
                    }
                }
            }

            if (plugins.isEmpty()) {
                item(key = "plugins_empty") {
                    AegisGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Filled.Extension, contentDescription = null, tint = extended.violetBright)
                            Text(
                                text = AegisCopy.t(
                                    language,
                                    "HTTPS ওয়েবহুক, অ্যাপ শর্টকাট বা প্রম্পট ম্যাক্রো প্লাগইন যোগ করুন (কোনো এক্সিকিউটেবল কোড লোডিং নয়)।",
                                    "Create declarative HTTPS webhooks, Intent URL shortcuts, or prompt macros with zero dynamic code loading.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(plugins, key = { "plugin_${it.id}" }) { plugin ->
                    AegisGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentBorder = if (plugin.enabled) extended.cyanHairline else MaterialTheme.colorScheme.outline,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = plugin.pluginType.wire,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.cyanGlow,
                                )
                                Text(
                                    text = plugin.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = plugin.description.ifBlank { plugin.endpointOrAction },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            Switch(
                                checked = plugin.enabled,
                                onCheckedChange = { onTogglePlugin(plugin) },
                            )
                            IconButton(
                                onClick = {
                                    if (plugin.templatePayload.contains("{{input}}") || plugin.endpointOrAction.contains("{{input}}")) {
                                        runningPluginTarget = plugin
                                    } else {
                                        onRunPlugin(plugin, "")
                                    }
                                },
                                enabled = plugin.enabled,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = AegisCopy.t(language, "চালান", "Run plugin"),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(onClick = { onDeletePlugin(plugin) }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = AegisCopy.t(language, "মুছুন", "Delete plugin"),
                                    tint = extended.mutedText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    when (activeSheet) {
        ActiveToolSheet.IMAGE_GEN -> {
            ImageGeneratorSheet(
                language = language,
                state = imageGenState,
                onDismiss = { activeSheet = null },
                onGenerate = onGenerateImage,
                onClear = onResetImageGen,
                onShare = onShareBitmap,
            )
        }
        ActiveToolSheet.TRANSLATE -> {
            TranslatorSheet(
                language = language,
                state = toolTextState,
                onDismiss = { activeSheet = null },
                onTranslate = onRunTranslate,
                onCopy = {
                    DeviceActionExecutor.copyToClipboard(context, it, "Aegis Translation")
                    onNotify(AegisCopy.t(language, "অনুবাদ কপি হয়েছে।", "Translation copied."))
                },
                onShare = { DeviceActionExecutor.shareText(context, it) },
            )
        }
        ActiveToolSheet.SUMMARIZE -> {
            SummarizerSheet(
                language = language,
                state = toolTextState,
                onDismiss = { activeSheet = null },
                onSummarize = onRunSummarize,
                onCopy = {
                    DeviceActionExecutor.copyToClipboard(context, it, "Aegis Summary")
                    onNotify(AegisCopy.t(language, "সারাংশ কপি হয়েছে।", "Summary copied."))
                },
                onShare = { DeviceActionExecutor.shareText(context, it) },
            )
        }
        ActiveToolSheet.WEB_SEARCH -> {
            WebSearchSheet(
                language = language,
                onDismiss = { activeSheet = null },
                onSearch = { q ->
                    activeSheet = null
                    onWebSearch(q)
                },
            )
        }
        ActiveToolSheet.PDF_EXPORT -> {
            PdfGeneratorSheet(
                language = language,
                onDismiss = { activeSheet = null },
                onGeneratePdf = { title, body ->
                    activeSheet = null
                    onGeneratePdf(title, body)
                },
            )
        }
        null -> Unit
    }

    runningPluginTarget?.let { target ->
        var pluginInput by remember(target) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { runningPluginTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(target.name) },
            text = {
                OutlinedTextField(
                    value = pluginInput,
                    onValueChange = { if (it.length <= 500) pluginInput = it },
                    label = { Text(AegisCopy.t(language, "ইনপুট প্যারামিটার", "Input parameter")) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        runningPluginTarget = null
                        onRunPlugin(target, pluginInput.trim())
                    },
                ) {
                    Text(AegisCopy.t(language, "চালান", "Run"))
                }
            },
            dismissButton = {
                TextButton(onClick = { runningPluginTarget = null }) {
                    Text(AegisCopy.t(language, "বাতিল", "Cancel"))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImageGeneratorSheet(
    language: AegisLanguage,
    state: ImageGenUiState,
    onDismiss: () -> Unit,
    onGenerate: (String, ImageAspectOption) -> Unit,
    onClear: () -> Unit,
    onShare: (Bitmap) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var prompt by rememberSaveable { mutableStateOf("") }
    var aspect by rememberSaveable { mutableStateOf(ImageAspectOption.SQUARE) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = AegisCopy.t(language, "AI ছবি জেনারেটর", "AI Image Generator"),
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(
                value = prompt,
                onValueChange = { if (it.length <= 600) prompt = it },
                label = { Text(AegisCopy.t(language, "কেমন ছবি চান লিখুন…", "Describe the image to generate…")) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_gen_prompt_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ImageAspectOption.entries.forEach { opt ->
                    FilterChip(
                        selected = aspect == opt,
                        onClick = { aspect = opt },
                        label = { Text(opt.label) },
                    )
                }
            }
            Button(
                onClick = { onGenerate(prompt.trim(), aspect) },
                enabled = prompt.trim().isNotEmpty() && state !is ImageGenUiState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("image_gen_submit_btn"),
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(AegisCopy.t(language, "ছবি তৈরি করুন", "Generate Image"))
            }

            when (state) {
                ImageGenUiState.Idle -> Unit
                ImageGenUiState.Loading -> {
                    AegisGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = AegisCopy.t(
                                    language,
                                    "Gemini ছবি তৈরি করছে… ৩০ থেকে ৬০ সেকেন্ড লাগতে পারে।",
                                    "Generating image with Gemini… this may take 30–60 seconds.",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                is ImageGenUiState.Error -> {
                    AegisGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentBorder = AegisTheme.extended.crimson.copy(alpha = 0.6f),
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = AegisTheme.extended.crimson,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                is ImageGenUiState.Success -> {
                    Image(
                        bitmap = state.bitmap.asImageBitmap(),
                        contentDescription = state.prompt,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp)),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onShare(state.bitmap) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(AegisCopy.t(language, "শেয়ার / সংরক্ষণ", "Share / Save"))
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = onClear,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Text(AegisCopy.t(language, "মুছুন", "Clear"))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TranslatorSheet(
    language: AegisLanguage,
    state: ToolResultUiState,
    onDismiss: () -> Unit,
    onTranslate: (String, String) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var source by rememberSaveable { mutableStateOf("") }
    val targets = listOf("English", "বাংলা", "Arabic", "Hindi", "Japanese")
    var targetLang by rememberSaveable { mutableStateOf(if (language == AegisLanguage.BN) "English" else "বাংলা") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = AegisCopy.t(language, "AI অনুবাদক", "AI Translator"),
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(
                value = source,
                onValueChange = { if (it.length <= 4000) source = it },
                label = { Text(AegisCopy.t(language, "অনুবাদের লেখা দিন", "Text to translate")) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("translate_input"),
            )
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(targets) { langOption ->
                    FilterChip(
                        selected = targetLang == langOption,
                        onClick = { targetLang = langOption },
                        label = { Text(langOption) },
                    )
                }
            }
            Button(
                onClick = { onTranslate(source.trim(), targetLang) },
                enabled = source.trim().isNotEmpty() && state !is ToolResultUiState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("translate_submit_btn"),
            ) {
                Text(AegisCopy.t(language, "অনুবাদ করুন", "Translate"))
            }
            ToolTextOutputCard(language = language, state = state, onCopy = onCopy, onShare = onShare)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SummarizerSheet(
    language: AegisLanguage,
    state: ToolResultUiState,
    onDismiss: () -> Unit,
    onSummarize: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var source by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = AegisCopy.t(language, "AI সারাংশ তৈরি", "AI Summarizer"),
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(
                value = source,
                onValueChange = { if (it.length <= 12000) source = it },
                label = { Text(AegisCopy.t(language, "দীর্ঘ লেখা পেস্ট করুন", "Paste long text to summarize")) },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("summarize_input"),
            )
            Button(
                onClick = { onSummarize(source.trim()) },
                enabled = source.trim().isNotEmpty() && state !is ToolResultUiState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("summarize_submit_btn"),
            ) {
                Text(AegisCopy.t(language, "সারাংশ তৈরি করুন", "Summarize"))
            }
            ToolTextOutputCard(language = language, state = state, onCopy = onCopy, onShare = onShare)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebSearchSheet(
    language: AegisLanguage,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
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
                text = AegisCopy.t(language, "ওয়েব সার্চ", "Web Search"),
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(
                value = query,
                onValueChange = { if (it.length <= 300) query = it },
                singleLine = true,
                label = { Text(AegisCopy.t(language, "কী খুঁজতে চান?", "What would you like to search?")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("web_search_input"),
            )
            Button(
                onClick = { onSearch(query.trim()) },
                enabled = query.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("web_search_submit_btn"),
            ) {
                Icon(Icons.Filled.Public, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(AegisCopy.t(language, "ব্রাউজারে খুঁজুন", "Search in Browser"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfGeneratorSheet(
    language: AegisLanguage,
    onDismiss: () -> Unit,
    onGeneratePdf: (String, String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = AegisCopy.t(language, "PDF ডকুমেন্ট তৈরি", "Generate PDF Report"),
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 120) title = it },
                singleLine = true,
                label = { Text(AegisCopy.t(language, "রিপোর্টের শিরোনাম", "Report title")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pdf_export_title_input"),
            )
            OutlinedTextField(
                value = body,
                onValueChange = { if (it.length <= 12000) body = it },
                minLines = 5,
                maxLines = 10,
                label = { Text(AegisCopy.t(language, "ডকুমেন্টের বিষয়বস্তু", "Document content")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pdf_export_body_input"),
            )
            Button(
                onClick = { onGeneratePdf(title.trim().ifBlank { "Aegis Report" }, body.trim()) },
                enabled = body.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pdf_export_submit_btn"),
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(AegisCopy.t(language, "PDF তৈরি ও শেয়ার করুন", "Export & Share PDF"))
            }
        }
    }
}

@Composable
private fun ToolTextOutputCard(
    language: AegisLanguage,
    state: ToolResultUiState,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
) {
    when (state) {
        ToolResultUiState.Idle -> Unit
        ToolResultUiState.Loading -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text(AegisCopy.t(language, "প্রক্রিয়াকরণ চলছে…", "Processing…"))
            }
        }
        is ToolResultUiState.Error -> {
            Text(text = state.message, color = AegisTheme.extended.crimson, style = MaterialTheme.typography.bodySmall)
        }
        is ToolResultUiState.Streaming,
        is ToolResultUiState.Success -> {
            val isStreaming = state is ToolResultUiState.Streaming
            val output = if (state is ToolResultUiState.Streaming) state.text else (state as ToolResultUiState.Success).text
            AegisGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentBorder = AegisTheme.extended.cyanHairline,
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AegisMarkdownText(text = output, showCursor = isStreaming)
                    if (!isStreaming && output.isNotBlank()) {
                        Row {
                            IconButton(onClick = { onCopy(output) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = AegisCopy.t(language, "কপি", "Copy"))
                            }
                            IconButton(onClick = { onShare(output) }) {
                                Icon(Icons.Filled.Share, contentDescription = AegisCopy.t(language, "শেয়ার", "Share"))
                            }
                        }
                    }
                }
            }
        }
    }
}
