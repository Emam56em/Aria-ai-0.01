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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AegisCopy
import com.example.data.BuiltinProtocols
import com.example.model.AegisLanguage
import com.example.model.BuiltinProtocol
import com.example.model.DataUiState
import com.example.model.ProtocolIconKey
import com.example.model.ProtocolItem
import com.example.ui.components.AegisGlassCard
import com.example.ui.protocolIconVector
import com.example.ui.theme.AegisTheme

@Composable
fun ProtocolsScreen(
    language: AegisLanguage,
    customProtocolsState: DataUiState<List<ProtocolItem>>,
    onBack: () -> Unit,
    onRunPrompt: (String) -> Unit,
    onCreateProtocol: () -> Unit,
    onEditProtocol: (ProtocolItem) -> Unit,
    onDeleteProtocol: (ProtocolItem) -> Unit,
) {
    BackHandler(onBack = onBack)
    val customProtocols = (customProtocolsState as? DataUiState.Success)?.data.orEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 820.dp),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column {
                    Text(
                        text = "COMMAND SUITE",
                        style = MaterialTheme.typography.labelSmall,
                        color = AegisTheme.extended.gold,
                    )
                    Text(
                        text = AegisCopy.t(language, "ট্যাকটিক্যাল প্রোটোকল", "Tactical Protocols"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = AegisCopy.t(
                            language,
                            "এক ট্যাপেই এজিসের বিশেষায়িত মোড ও নির্দেশনা চালু করুন।",
                            "Launch Aegis AI's specialized modes and workflows in a single tap.",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (customProtocols.isNotEmpty()) {
                item(key = "custom_label") {
                    Text(
                        text = AegisCopy.t(language, "আপনার কাস্টম প্রোটোকল", "YOUR CUSTOM PROTOCOLS").uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = AegisTheme.extended.gold,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(customProtocols, key = { "custom_${it.id}" }) { proto ->
                    CustomProtocolCard(
                        language = language,
                        item = proto,
                        onRun = { onRunPrompt(proto.promptTemplate) },
                        onEdit = { onEditProtocol(proto) },
                        onDelete = { onDeleteProtocol(proto) },
                    )
                }
            }

            item(key = "builtin_label") {
                Text(
                    text = AegisCopy.t(language, "এজিস কোর প্রোটোকল", "AEGIS CORE PROTOCOLS").uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            items(BuiltinProtocols.all, key = { it.id }) { proto ->
                BuiltinProtocolCard(
                    language = language,
                    protocol = proto,
                    onClick = { onRunPrompt(AegisCopy.t(language, proto.promptBn, proto.promptEn)) },
                )
            }
        }

        FloatingActionButton(
            onClick = onCreateProtocol,
            containerColor = AegisTheme.extended.gold,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_protocol_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = AegisCopy.t(language, "নতুন প্রোটোকল", "Create custom protocol"),
            )
        }
    }
}

@Composable
private fun BuiltinProtocolCard(
    language: AegisLanguage,
    protocol: BuiltinProtocol,
    onClick: () -> Unit,
) {
    AegisGlassCard(
        onClick = onClick,
        accentBorder = AegisTheme.extended.cyanHairline,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("protocol_${protocol.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(0.8.dp, AegisTheme.extended.cyanHairline),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = protocolIconVector(protocol.iconKey),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = protocol.codeName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = AegisCopy.t(language, protocol.titleBn, protocol.titleEn),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = AegisCopy.t(language, protocol.subtitleBn, protocol.subtitleEn),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = AegisCopy.t(language, "চালান", "Execute protocol"),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun CustomProtocolCard(
    language: AegisLanguage,
    item: ProtocolItem,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val iconKey = ProtocolIconKey.fromWire(item.iconKey)
    AegisGlassCard(
        onClick = onRun,
        accentBorder = AegisTheme.extended.goldHairline,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AegisTheme.extended.goldContainer,
                border = BorderStroke(0.8.dp, AegisTheme.extended.goldHairline),
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = protocolIconVector(iconKey),
                        contentDescription = null,
                        tint = AegisTheme.extended.gold,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.codeName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = AegisTheme.extended.gold,
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.promptTemplate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = AegisCopy.t(language, "সম্পাদনা", "Edit protocol"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = AegisCopy.t(language, "মুছুন", "Delete protocol"),
                    tint = AegisTheme.extended.mutedText,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
