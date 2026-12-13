package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.system.DeviceActionExecutor
import com.example.ui.theme.AegisTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

private sealed interface MarkdownBlock {
    data class Heading(val text: String) : MarkdownBlock
    data class Bullet(val text: String) : MarkdownBlock
    data class Numbered(val marker: String, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class Code(val language: String, val code: String) : MarkdownBlock
}

@Composable
fun AegisMarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    showCursor: Boolean = false,
    onCodeCopied: () -> Unit = {},
) {
    val context = LocalContext.current
    val blocks = remember(text) { parseMarkdownBlocks(text) }
    val primary = MaterialTheme.colorScheme.primary
    val codeBg = AegisTheme.extended.deepHull
    val codeBorder = AegisTheme.extended.cyanHairline

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        blocks.forEachIndexed { index, block ->
            val appendCursor = showCursor && index == blocks.lastIndex
            when (block) {
                is MarkdownBlock.Heading -> {
                    Text(
                        text = buildInlineStyled(block.text, primary, codeBg, appendCursor),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = if (index == 0) 0.dp else 4.dp),
                    )
                }
                is MarkdownBlock.Bullet -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "▸",
                            style = MaterialTheme.typography.bodyMedium,
                            color = primary,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = buildInlineStyled(block.text, primary, codeBg, appendCursor),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is MarkdownBlock.Numbered -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.labelMedium,
                            color = AegisTheme.extended.gold,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = buildInlineStyled(block.text, primary, codeBg, appendCursor),
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInlineStyled(block.text, primary, codeBg, appendCursor),
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor,
                    )
                }
                is MarkdownBlock.Code -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = codeBg,
                        border = BorderStroke(0.8.dp, codeBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = block.language.uppercase().ifBlank { "CODE" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primary,
                                )
                                IconButton(
                                    onClick = {
                                        DeviceActionExecutor.copyToClipboard(context, block.code, "Code")
                                        onCodeCopied()
                                    },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "Copy code",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    lineHeight = 19.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val result = mutableListOf<MarkdownBlock>()
    val lines = raw.replace("\r\n", "\n").split("\n")
    var inCode = false
    var codeLang = ""
    val codeBuf = mutableListOf<String>()
    val numberedRegex = Regex("^(\\d+\\.)\\s+(.*)$")

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            if (inCode) {
                result.add(MarkdownBlock.Code(codeLang, codeBuf.joinToString("\n")))
                codeBuf.clear()
                codeLang = ""
                inCode = false
            } else {
                inCode = true
                codeLang = trimmed.removePrefix("```").trim()
            }
            continue
        }
        if (inCode) {
            codeBuf.add(line)
            continue
        }
        if (trimmed.isEmpty()) continue
        when {
            trimmed.startsWith("#") -> {
                result.add(MarkdownBlock.Heading(trimmed.trimStart('#').trim()))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                result.add(MarkdownBlock.Bullet(trimmed.drop(2).trim()))
            }
            numberedRegex.matches(trimmed) -> {
                val m = numberedRegex.find(trimmed)!!
                result.add(MarkdownBlock.Numbered(m.groupValues[1], m.groupValues[2].trim()))
            }
            else -> {
                result.add(MarkdownBlock.Paragraph(trimmed))
            }
        }
    }
    if (inCode && codeBuf.isNotEmpty()) {
        result.add(MarkdownBlock.Code(codeLang, codeBuf.joinToString("\n")))
    }
    return result
}

private fun buildInlineStyled(
    input: String,
    accent: Color,
    codeBg: Color,
    appendCursor: Boolean,
): AnnotatedString = buildAnnotatedString {
    val tokenRegex = Regex("(`[^`]+`|\\*\\*[^*]+\\*\\*|\\*[^*]+\\*)")
    var cursor = 0
    for (match in tokenRegex.findAll(input)) {
        if (match.range.first > cursor) {
            append(input.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("`") && token.endsWith("`") && token.length >= 2 -> {
                withStyle(
                    SpanStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = accent,
                        background = codeBg,
                        fontSize = 13.5.sp,
                    ),
                ) {
                    append(" ${token.substring(1, token.length - 1)} ")
                }
            }
            token.startsWith("**") && token.endsWith("**") && token.length >= 4 -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("*") && token.endsWith("*") && token.length >= 2 -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(token.substring(1, token.length - 1))
                }
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < input.length) {
        append(input.substring(cursor))
    }
    if (appendCursor) {
        withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) {
            append(" ▍")
        }
    }
}
