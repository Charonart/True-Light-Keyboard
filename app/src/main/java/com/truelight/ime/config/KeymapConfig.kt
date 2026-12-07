package com.truelight.ime.config

/**
 * Action kinds for per-key overrides and custom layer keys.
 */
object KeyActionKind {
    const val NONE = 0
    const val TEXT = 1
    const val ACTION = 2
    const val SWITCH_LAYER = 3
}

data class KeyActionSpec(
    val kind: Int = KeyActionKind.NONE,
    val value: String = ""
)

data class KeyOverrideSpec(
    val token: String,
    val label: String? = null,
    val tap: KeyActionSpec? = null,
    val longPress: KeyActionSpec? = null,
    val flickUp: KeyActionSpec? = null,
    val flickDown: KeyActionSpec? = null,
    val flickLeft: KeyActionSpec? = null,
    val flickRight: KeyActionSpec? = null,
    val doubleTap: KeyActionSpec? = null,
    val weight: Float? = null
)

data class CustomLayerKeySpec(
    val id: String,
    val label: String,
    val tap: KeyActionSpec,
    val longPress: KeyActionSpec? = null,
    val flickUp: KeyActionSpec? = null,
    val flickDown: KeyActionSpec? = null,
    val flickLeft: KeyActionSpec? = null,
    val flickRight: KeyActionSpec? = null,
    val doubleTap: KeyActionSpec? = null,
    val weight: Float = 1.0f
)

data class CustomLayerSpec(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val rows: List<List<CustomLayerKeySpec>>
)

/**
 * Pure-Kotlin JSON codec and built-in layer registry for Keymap & Custom Layers Studio.
 * Zero Android framework dependencies so JVM unit tests run directly without stubs.
 */
object KeymapCodec {

    const val MIN_KEY_WEIGHT = 0.5f
    const val MAX_KEY_WEIGHT = 4.0f

    val BUILTIN_ACTIONS: List<Pair<String, String>> = listOf(
        "TAB" to "Tab",
        "ESC" to "Esc",
        "UNDO" to "Undo",
        "REDO" to "Redo",
        "COPY" to "Copy",
        "PASTE" to "Paste",
        "CUT" to "Cut",
        "SELECT_ALL" to "Select All",
        "CURSOR_LEFT" to "Cursor Left",
        "CURSOR_RIGHT" to "Cursor Right",
        "CURSOR_UP" to "Cursor Up",
        "CURSOR_DOWN" to "Cursor Down",
        "HOME" to "Home",
        "END" to "End",
        "SHIFT" to "Shift",
        "DELETE" to "Delete",
        "ENTER" to "Enter",
        "SPACE" to "Space",
        "EMOJI" to "Emoji",
        "CLIPBOARD" to "Clipboard",
        "HIDE_KB" to "Hide Keyboard",
        "LANG_SWITCH" to "Switch Language"
    )

    private fun textKey(
        id: String,
        label: String,
        text: String = label,
        weight: Float = 1.0f
    ): CustomLayerKeySpec = CustomLayerKeySpec(
        id = id,
        label = label,
        tap = KeyActionSpec(KeyActionKind.TEXT, text),
        weight = weight
    )

    private fun actionKey(
        id: String,
        label: String,
        action: String,
        weight: Float = 1.0f
    ): CustomLayerKeySpec = CustomLayerKeySpec(
        id = id,
        label = label,
        tap = KeyActionSpec(KeyActionKind.ACTION, action),
        weight = weight
    )

    private fun layerKey(
        id: String,
        label: String,
        layerId: String,
        weight: Float = 1.0f
    ): CustomLayerKeySpec = CustomLayerKeySpec(
        id = id,
        label = label,
        tap = KeyActionSpec(KeyActionKind.SWITCH_LAYER, layerId),
        weight = weight
    )

    fun defaultLayers(): List<CustomLayerSpec> {
        val coding = CustomLayerSpec(
            id = "coding",
            name = "Coding",
            enabled = true,
            rows = listOf(
                listOf(
                    actionKey("r0_c0", "Esc", "ESC"),
                    actionKey("r0_c1", "Tab", "TAB"),
                    textKey("r0_c2", "{"),
                    textKey("r0_c3", "}"),
                    textKey("r0_c4", "["),
                    textKey("r0_c5", "]"),
                    textKey("r0_c6", "("),
                    textKey("r0_c7", ")"),
                    textKey("r0_c8", "<"),
                    textKey("r0_c9", ">")
                ),
                listOf(
                    textKey("r1_c0", "="),
                    textKey("r1_c1", "!="),
                    textKey("r1_c2", "=="),
                    textKey("r1_c3", "=>"),
                    textKey("r1_c4", "&&"),
                    textKey("r1_c5", "||"),
                    textKey("r1_c6", "!"),
                    textKey("r1_c7", ":"),
                    textKey("r1_c8", ";"),
                    textKey("r1_c9", "\\")
                ),
                listOf(
                    textKey("r2_c0", "_"),
                    textKey("r2_c1", "-"),
                    textKey("r2_c2", "+"),
                    textKey("r2_c3", "*"),
                    textKey("r2_c4", "/"),
                    textKey("r2_c5", "\""),
                    textKey("r2_c6", "'"),
                    textKey("r2_c7", "`"),
                    textKey("r2_c8", "~"),
                    actionKey("r2_c9", "⌫", "DELETE")
                ),
                listOf(
                    layerKey("r3_c0", "ABC", "alpha", weight = 1.4f),
                    actionKey("r3_c1", "←", "CURSOR_LEFT"),
                    actionKey("r3_c2", "↓", "CURSOR_DOWN"),
                    actionKey("r3_c3", "↑", "CURSOR_UP"),
                    actionKey("r3_c4", "→", "CURSOR_RIGHT"),
                    actionKey("r3_c5", "Space", "SPACE", weight = 2.6f),
                    actionKey("r3_c6", "↵", "ENTER", weight = 1.5f)
                )
            )
        )

        val numpad = CustomLayerSpec(
            id = "numpad",
            name = "Numpad",
            enabled = true,
            rows = listOf(
                listOf(
                    textKey("r0_c0", "7"),
                    textKey("r0_c1", "8"),
                    textKey("r0_c2", "9"),
                    textKey("r0_c3", "/"),
                    textKey("r0_c4", "("),
                    textKey("r0_c5", ")")
                ),
                listOf(
                    textKey("r1_c0", "4"),
                    textKey("r1_c1", "5"),
                    textKey("r1_c2", "6"),
                    textKey("r1_c3", "*"),
                    textKey("r1_c4", "-"),
                    textKey("r1_c5", "+")
                ),
                listOf(
                    textKey("r2_c0", "1"),
                    textKey("r2_c1", "2"),
                    textKey("r2_c2", "3"),
                    textKey("r2_c3", "="),
                    textKey("r2_c4", "%"),
                    actionKey("r2_c5", "⌫", "DELETE")
                ),
                listOf(
                    layerKey("r3_c0", "ABC", "alpha", weight = 1.2f),
                    textKey("r3_c1", "0"),
                    textKey("r3_c2", "00"),
                    textKey("r3_c3", "."),
                    textKey("r3_c4", ","),
                    actionKey("r3_c5", "↵", "ENTER", weight = 1.2f)
                )
            )
        )

        return listOf(coding, numpad)
    }

    fun defaultLayersJson(): String = serializeLayers(defaultLayers())

    fun parseOverrides(json: String): List<KeyOverrideSpec> {
        if (json.isBlank()) return emptyList()
        return try {
            val root = TinyJsonReader(json).readValue() as? List<*> ?: return emptyList()
            val out = ArrayList<KeyOverrideSpec>(root.size)
            for (item in root) {
                val obj = item as? Map<*, *> ?: continue
                val token = (obj["token"] as? String)?.trim()?.lowercase().orEmpty()
                if (token.isEmpty()) continue
                val label = obj["label"] as? String
                val tap = parseActionSpec(obj["tap"])
                val longPress = parseActionSpec(obj["lp"])
                val flickUp = parseActionSpec(obj["fu"])
                val flickDown = parseActionSpec(obj["fd"])
                val flickLeft = parseActionSpec(obj["fl"])
                val flickRight = parseActionSpec(obj["fr"])
                val doubleTap = parseActionSpec(obj["dt"])
                val weight = (obj["w"] as? Number)?.toFloat()?.coerceIn(MIN_KEY_WEIGHT, MAX_KEY_WEIGHT)
                out.add(
                    KeyOverrideSpec(
                        token = token,
                        label = label,
                        tap = tap,
                        longPress = longPress,
                        flickUp = flickUp,
                        flickDown = flickDown,
                        flickLeft = flickLeft,
                        flickRight = flickRight,
                        doubleTap = doubleTap,
                        weight = weight
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeOverrides(list: List<KeyOverrideSpec>): String {
        val sb = StringBuilder(list.size * 64 + 2)
        sb.append('[')
        var first = true
        for (i in 0 until list.size) {
            val spec = list[i]
            val token = spec.token.trim().lowercase()
            if (token.isEmpty()) continue
            if (!first) sb.append(',')
            first = false
            sb.append("{\"token\":")
            appendJsonString(sb, token)
            if (spec.label != null) {
                sb.append(",\"label\":")
                appendJsonString(sb, spec.label)
            }
            appendOptionalAction(sb, "tap", spec.tap)
            appendOptionalAction(sb, "lp", spec.longPress)
            appendOptionalAction(sb, "fu", spec.flickUp)
            appendOptionalAction(sb, "fd", spec.flickDown)
            appendOptionalAction(sb, "fl", spec.flickLeft)
            appendOptionalAction(sb, "fr", spec.flickRight)
            appendOptionalAction(sb, "dt", spec.doubleTap)
            if (spec.weight != null) {
                val w = spec.weight.coerceIn(MIN_KEY_WEIGHT, MAX_KEY_WEIGHT)
                sb.append(",\"w\":")
                appendFloat(sb, w)
            }
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun parseLayers(json: String): List<CustomLayerSpec> {
        if (json.isBlank()) return defaultLayers()
        return try {
            val root = TinyJsonReader(json).readValue() as? List<*> ?: return defaultLayers()
            val out = ArrayList<CustomLayerSpec>(root.size)
            for (item in root) {
                val obj = item as? Map<*, *> ?: continue
                val id = (obj["id"] as? String)?.trim().orEmpty()
                if (id.isEmpty()) continue
                val name = (obj["name"] as? String)?.trim().orEmpty().ifEmpty { id }
                val enabled = (obj["enabled"] as? Boolean) ?: true
                val rawRows = obj["rows"] as? List<*> ?: continue
                val rows = ArrayList<List<CustomLayerKeySpec>>(rawRows.size)
                for (rIdx in 0 until rawRows.size) {
                    val rawRow = rawRows[rIdx] as? List<*> ?: continue
                    val rowKeys = ArrayList<CustomLayerKeySpec>(rawRow.size)
                    for (cIdx in 0 until rawRow.size) {
                        val kObj = rawRow[cIdx] as? Map<*, *> ?: continue
                        val keyId = (kObj["id"] as? String)?.trim().orEmpty().ifEmpty { "r${rIdx}_c$cIdx" }
                        val label = (kObj["label"] as? String) ?: ""
                        val tap = parseActionSpec(kObj["tap"]) ?: KeyActionSpec(KeyActionKind.TEXT, label)
                        val longPress = parseActionSpec(kObj["lp"])
                        val flickUp = parseActionSpec(kObj["fu"])
                        val flickDown = parseActionSpec(kObj["fd"])
                        val flickLeft = parseActionSpec(kObj["fl"])
                        val flickRight = parseActionSpec(kObj["fr"])
                        val doubleTap = parseActionSpec(kObj["dt"])
                        val weight = ((kObj["w"] as? Number)?.toFloat() ?: 1.0f)
                            .coerceIn(MIN_KEY_WEIGHT, MAX_KEY_WEIGHT)
                        rowKeys.add(
                            CustomLayerKeySpec(
                                id = keyId,
                                label = label,
                                tap = tap,
                                longPress = longPress,
                                flickUp = flickUp,
                                flickDown = flickDown,
                                flickLeft = flickLeft,
                                flickRight = flickRight,
                                doubleTap = doubleTap,
                                weight = weight
                            )
                        )
                    }
                    if (rowKeys.isNotEmpty()) {
                        rows.add(rowKeys)
                    }
                }
                if (rows.isNotEmpty()) {
                    out.add(CustomLayerSpec(id = id, name = name, enabled = enabled, rows = rows))
                }
            }
            out
        } catch (_: Exception) {
            defaultLayers()
        }
    }

    fun serializeLayers(list: List<CustomLayerSpec>): String {
        val sb = StringBuilder(list.size * 512 + 2)
        sb.append('[')
        var firstLayer = true
        for (i in 0 until list.size) {
            val layer = list[i]
            val id = layer.id.trim()
            if (id.isEmpty()) continue
            if (!firstLayer) sb.append(',')
            firstLayer = false
            sb.append("{\"id\":")
            appendJsonString(sb, id)
            sb.append(",\"name\":")
            appendJsonString(sb, layer.name.ifBlank { id })
            sb.append(",\"enabled\":")
            sb.append(if (layer.enabled) "true" else "false")
            sb.append(",\"rows\":[")
            var firstRow = true
            for (rIdx in 0 until layer.rows.size) {
                val row = layer.rows[rIdx]
                if (!firstRow) sb.append(',')
                firstRow = false
                sb.append('[')
                var firstKey = true
                for (cIdx in 0 until row.size) {
                    val key = row[cIdx]
                    if (!firstKey) sb.append(',')
                    firstKey = false
                    sb.append("{\"id\":")
                    appendJsonString(sb, key.id.ifBlank { "r${rIdx}_c$cIdx" })
                    sb.append(",\"label\":")
                    appendJsonString(sb, key.label)
                    sb.append(",\"tap\":")
                    appendAction(sb, key.tap)
                    appendOptionalAction(sb, "lp", key.longPress)
                    appendOptionalAction(sb, "fu", key.flickUp)
                    appendOptionalAction(sb, "fd", key.flickDown)
                    appendOptionalAction(sb, "fl", key.flickLeft)
                    appendOptionalAction(sb, "fr", key.flickRight)
                    appendOptionalAction(sb, "dt", key.doubleTap)
                    val w = key.weight.coerceIn(MIN_KEY_WEIGHT, MAX_KEY_WEIGHT)
                    if (w != 1.0f) {
                        sb.append(",\"w\":")
                        appendFloat(sb, w)
                    }
                    sb.append('}')
                }
                sb.append(']')
            }
            sb.append("]}")
        }
        sb.append(']')
        return sb.toString()
    }

    private fun parseActionSpec(raw: Any?): KeyActionSpec? {
        val map = raw as? Map<*, *> ?: return null
        val kind = (map["k"] as? Number)?.toInt() ?: KeyActionKind.NONE
        if (kind < KeyActionKind.NONE || kind > KeyActionKind.SWITCH_LAYER) return null
        val value = (map["v"] as? String) ?: ""
        return KeyActionSpec(kind = kind, value = value)
    }

    private fun appendOptionalAction(sb: StringBuilder, key: String, action: KeyActionSpec?) {
        if (action == null || action.kind == KeyActionKind.NONE) return
        sb.append(",\"").append(key).append("\":")
        appendAction(sb, action)
    }

    private fun appendAction(sb: StringBuilder, action: KeyActionSpec) {
        sb.append("{\"k\":").append(action.kind).append(",\"v\":")
        appendJsonString(sb, action.value)
        sb.append('}')
    }

    private fun appendFloat(sb: StringBuilder, value: Float) {
        val rounded = kotlin.math.round(value * 100f) / 100f
        sb.append(rounded)
    }

    private fun appendJsonString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (i in 0 until value.length) {
            when (val ch = value[i]) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        val hex = ch.code.toString(16).padStart(4, '0')
                        sb.append("\\u").append(hex)
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    /**
     * Minimal, zero-dependency recursive-descent JSON reader for JVM & Android.
     */
    private class TinyJsonReader(private val src: String) {
        private var pos = 0
        private val len = src.length

        fun readValue(): Any? {
            skipWhitespace()
            if (pos >= len) throw IllegalArgumentException("Unexpected EOF")
            return when (val ch = src[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> readLiteral("true", true)
                'f' -> readLiteral("false", false)
                'n' -> readLiteral("null", null)
                '-', in '0'..'9' -> readNumber()
                else -> throw IllegalArgumentException("Unexpected char '$ch' at $pos")
            }
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // '{'
            skipWhitespace()
            val map = LinkedHashMap<String, Any?>()
            if (pos < len && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < len) {
                skipWhitespace()
                if (pos >= len || src[pos] != '"') {
                    throw IllegalArgumentException("Expected string key at $pos")
                }
                val key = readString()
                skipWhitespace()
                if (pos >= len || src[pos] != ':') {
                    throw IllegalArgumentException("Expected ':' at $pos")
                }
                pos++
                val value = readValue()
                map[key] = value
                skipWhitespace()
                if (pos >= len) throw IllegalArgumentException("Unterminated object")
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
            throw IllegalArgumentException("Unterminated object")
        }

        private fun readArray(): List<Any?> {
            pos++ // '['
            skipWhitespace()
            val list = ArrayList<Any?>()
            if (pos < len && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < len) {
                list.add(readValue())
                skipWhitespace()
                if (pos >= len) throw IllegalArgumentException("Unterminated array")
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
            throw IllegalArgumentException("Unterminated array")
        }

        private fun readString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < len) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= len) throw IllegalArgumentException("Unterminated escape")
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
                                if (pos + 4 > len) throw IllegalArgumentException("Incomplete unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun readNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < len && src[pos] in '0'..'9') pos++
            var isFloat = false
            if (pos < len && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < len && src[pos] in '0'..'9') pos++
            }
            if (pos < len && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < len && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < len && src[pos] in '0'..'9') pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) {
                token.toDouble()
            } else {
                token.toLong()
            }
        }

        private fun readLiteral(expected: String, result: Any?): Any? {
            if (src.regionMatches(pos, expected, 0, expected.length)) {
                pos += expected.length
                return result
            }
            throw IllegalArgumentException("Invalid literal at $pos")
        }

        private fun skipWhitespace() {
            while (pos < len) {
                when (src[pos]) {
                    ' ', '\t', '\n', '\r' -> pos++
                    else -> return
                }
            }
        }
    }
}
