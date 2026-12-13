package com.example.data

import com.example.model.ParsedActionDirective
import com.example.model.TacticalActionType

data class ParsedAssistantReply(
    val displayText: String,
    val directive: ParsedActionDirective?,
)

object ActionDirectiveParser {
    private val completeTagRegex = Regex("""\[\[ACTION\|([A-Z_]+)\|([^\|\]]*)\|([^\|\]]*)(?:\|([^\]]*))?\]\]""")
    private val wakeWordRegex = Regex(
        pattern = """(?i)\b(?:hello|hey|hi|ok|okay)\s+aria\b|(?i)^aria[,!\s]+|(?:হ্যালো|হে|ওহে|আরে)\s*(?:আরিয়া|আরিয়া)|^(?:আরিয়া|আরিয়া)[,!\s]+""",
    )

    fun stripForStreaming(raw: String): String {
        val withoutCompleted = completeTagRegex.replace(raw, "")
        val pendingIndex = withoutCompleted.lastIndexOf("[[")
        val cleaned = if (pendingIndex >= 0 && withoutCompleted.indexOf("]]", pendingIndex) == -1) {
            withoutCompleted.substring(0, pendingIndex)
        } else {
            withoutCompleted
        }
        return cleaned.trimEnd()
    }

    fun parseFinal(raw: String): ParsedAssistantReply {
        val match = completeTagRegex.find(raw)
        val directive = match?.let { m ->
            val type = TacticalActionType.fromWire(m.groupValues[1].trim())
            val title = m.groupValues[2].trim().take(120)
            val detail = m.groupValues[3].trim().take(240)
            val extra = m.groupValues.getOrNull(4)?.trim().orEmpty().take(120)
            if (type != TacticalActionType.NONE && (title.isNotEmpty() || detail.isNotEmpty())) {
                ParsedActionDirective(
                    type = type,
                    title = title,
                    detail = detail,
                    extra = extra,
                )
            } else {
                null
            }
        }
        val cleaned = completeTagRegex.replace(raw, "").trim()
        return ParsedAssistantReply(
            displayText = cleaned.ifEmpty { raw.trim() },
            directive = directive,
        )
    }

    /**
     * Checks whether [transcript] invokes the "Hello Aria" / "হ্যালো আরিয়া" wake phrase.
     * Returns null if not triggered, empty string if only the wake phrase was spoken,
     * or the stripped trailing command when spoken in a single utterance.
     */
    fun extractWakeWordCommand(transcript: String): String? {
        val trimmed = transcript.trim()
        if (trimmed.isEmpty()) return null
        val match = wakeWordRegex.find(trimmed) ?: return null
        return trimmed.substring(match.range.last + 1).trimStart(' ', ',', ':', '-', '।', '.', '!', '?').trim()
    }

    fun cleanForSpeech(text: String, maxChars: Int = 950): String {
        val normalized = text
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("(?m)^\\s*[-*•]\\s+"), "")
            .replace(Regex("[*_#~>]+"), "")
            .replace(Regex("\\[([^\\]]+)\\]\\([^)]+\\)"), "$1")
            .replace(Regex("\\n{2,}"), "। ")
            .replace('\n', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalized.length <= maxChars) return normalized
        val slice = normalized.take(maxChars)
        val lastBreak = slice.lastIndexOfAny(charArrayOf('।', '.', '!', '?'))
        return if (lastBreak > maxChars / 2) slice.substring(0, lastBreak + 1).trim() else slice.trim()
    }
}
