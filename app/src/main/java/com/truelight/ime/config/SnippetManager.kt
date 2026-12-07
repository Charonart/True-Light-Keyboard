package com.truelight.ime.config

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SnippetEntry(val trigger: String, val expansion: String)

data class ExpandedSnippet(val text: String, val cursorBackOffset: Int)

/**
 * Offline text-snippet parser, serializer, and placeholder expander.
 * Supports `{{date}}`, `{{date:PATTERN}}`, `{{time}}`, `{{time:PATTERN}}`,
 * `{{clip}}`, and `{{cursor}}` with zero external dependencies and full JVM unit-testability.
 */
object SnippetManager {

    private const val DEFAULT_DATE_PATTERN = "yyyy-MM-dd"
    private const val DEFAULT_TIME_PATTERN = "HH:mm"

    fun parse(json: String): List<SnippetEntry> {
        if (json.isBlank()) return emptyList()
        return try {
            val parser = TinyJsonArrayParser(json)
            parser.parseEntries()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serialize(entries: List<SnippetEntry>): String {
        val sb = StringBuilder(entries.size * 32 + 2)
        sb.append('[')
        var first = true
        for (i in 0 until entries.size) {
            val entry = entries[i]
            val trigger = entry.trigger.trim()
            if (trigger.isEmpty()) continue
            if (!first) sb.append(',')
            first = false
            sb.append("{\"t\":")
            appendJsonString(sb, trigger)
            sb.append(",\"v\":")
            appendJsonString(sb, entry.expansion)
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun expand(
        word: String,
        entries: Map<String, String>,
        clipboardLatest: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): ExpandedSnippet? {
        val template = entries[word] ?: return null
        if (!template.contains("{{")) {
            return ExpandedSnippet(template, 0)
        }

        val sb = StringBuilder(template.length + 16)
        var cursorPos = -1
        var i = 0
        val len = template.length
        while (i < len) {
            val openIdx = template.indexOf("{{", i)
            if (openIdx < 0) {
                sb.append(template, i, len)
                break
            }
            if (openIdx > i) {
                sb.append(template, i, openIdx)
            }
            val closeIdx = template.indexOf("}}", openIdx + 2)
            if (closeIdx < 0) {
                sb.append(template, openIdx, len)
                break
            }
            val token = template.substring(openIdx + 2, closeIdx)
            when {
                token == "cursor" -> {
                    if (cursorPos < 0) {
                        cursorPos = sb.length
                    }
                }
                token == "clip" -> {
                    if (!clipboardLatest.isNullOrEmpty()) {
                        sb.append(clipboardLatest)
                    }
                }
                token == "date" -> {
                    sb.append(formatDateSafe(DEFAULT_DATE_PATTERN, DEFAULT_DATE_PATTERN, nowMs))
                }
                token.startsWith("date:") -> {
                    val pattern = token.substring(5)
                    sb.append(formatDateSafe(pattern, DEFAULT_DATE_PATTERN, nowMs))
                }
                token == "time" -> {
                    sb.append(formatDateSafe(DEFAULT_TIME_PATTERN, DEFAULT_TIME_PATTERN, nowMs))
                }
                token.startsWith("time:") -> {
                    val pattern = token.substring(5)
                    sb.append(formatDateSafe(pattern, DEFAULT_TIME_PATTERN, nowMs))
                }
                else -> {
                    sb.append(template, openIdx, closeIdx + 2)
                }
            }
            i = closeIdx + 2
        }

        val expandedText = sb.toString()
        val backOffset = if (cursorPos >= 0) (expandedText.length - cursorPos).coerceAtLeast(0) else 0
        return ExpandedSnippet(expandedText, backOffset)
    }

    private fun formatDateSafe(pattern: String, fallbackPattern: String, nowMs: Long): String {
        val date = Date(nowMs)
        val effective = pattern.ifBlank { fallbackPattern }
        return try {
            SimpleDateFormat(effective, Locale.US).format(date)
        } catch (_: Exception) {
            try {
                SimpleDateFormat(fallbackPattern, Locale.US).format(date)
            } catch (_: Exception) {
                ""
            }
        }
    }

    private fun appendJsonString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (i in 0 until value.length) {
            when (val ch = value[i]) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u")
                        val hex = ch.code.toString(16)
                        for (pad in hex.length until 4) sb.append('0')
                        sb.append(hex)
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    /**
     * Minimal RFC-8259 JSON parser for `[{"t":"...","v":"..."}, ...]`.
     * Pure Kotlin stdlib so it works identically on Android and local JVM unit tests.
     */
    private class TinyJsonArrayParser(private val src: String) {
        private var pos = 0
        private val len = src.length

        fun parseEntries(): List<SnippetEntry> {
            skipWs()
            if (pos >= len || src[pos] != '[') return emptyList()
            pos++ // '['
            skipWs()
            val out = ArrayList<SnippetEntry>()
            if (pos < len && src[pos] == ']') {
                pos++
                skipWs()
                return if (pos == len) out else emptyList()
            }
            while (pos < len) {
                skipWs()
                if (pos < len && src[pos] == '{') {
                    val entry = parseObjectEntry() ?: return emptyList()
                    if (entry.trigger.isNotEmpty()) {
                        out.add(entry)
                    }
                } else {
                    return emptyList()
                }
                skipWs()
                if (pos >= len) return emptyList()
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        skipWs()
                        return if (pos == len) out else emptyList()
                    }
                    else -> return emptyList()
                }
            }
            return emptyList()
        }

        private fun parseObjectEntry(): SnippetEntry? {
            if (pos >= len || src[pos] != '{') return null
            pos++ // '{'
            skipWs()
            var trigger: String? = null
            var expansion: String? = null
            if (pos < len && src[pos] == '}') {
                pos++
                return SnippetEntry("", "")
            }
            while (pos < len) {
                skipWs()
                val key = parseString() ?: return null
                skipWs()
                if (pos >= len || src[pos] != ':') return null
                pos++
                skipWs()
                val value = parseAnyValueAsString() ?: return null
                when (key) {
                    "t" -> trigger = value
                    "v" -> expansion = value
                }
                skipWs()
                if (pos >= len) return null
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        val t = trigger?.trim() ?: ""
                        val v = expansion ?: return SnippetEntry("", "")
                        return SnippetEntry(t, v)
                    }
                    else -> return null
                }
            }
            return null
        }

        private fun parseAnyValueAsString(): String? {
            if (pos >= len) return null
            return when (src[pos]) {
                '"' -> parseString()
                '{', '[' -> {
                    skipNested()
                    ""
                }
                else -> {
                    val start = pos
                    while (pos < len && src[pos] != ',' && src[pos] != '}' && src[pos] != ']' && !src[pos].isWhitespace()) {
                        pos++
                    }
                    if (pos == start) null else src.substring(start, pos)
                }
            }
        }

        private fun skipNested() {
            val open = src[pos]
            val close = if (open == '{') '}' else ']'
            var depth = 0
            while (pos < len) {
                when (src[pos]) {
                    '"' -> if (parseString() == null) return
                    open -> {
                        depth++
                        pos++
                    }
                    close -> {
                        depth--
                        pos++
                        if (depth <= 0) return
                    }
                    else -> pos++
                }
            }
        }

        private fun parseString(): String? {
            if (pos >= len || src[pos] != '"') return null
            pos++ // opening '"'
            val sb = StringBuilder()
            while (pos < len) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= len) return null
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > len) return null
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16) ?: return null
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> return null
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return null
        }

        private fun skipWs() {
            while (pos < len && src[pos].isWhitespace()) {
                pos++
            }
        }
    }
}
