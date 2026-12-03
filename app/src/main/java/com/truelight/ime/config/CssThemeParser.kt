package com.truelight.ime.config

import java.util.Locale
import kotlin.math.roundToInt

data class CssGradient(
    val angleDeg: Float,
    val startColor: Int,
    val endColor: Int
)

data class CssDiagnostic(
    val line: Int,
    val property: String,
    val message: String
)

data class CssThemeOverrides(
    val bg: Int? = null,
    val bgGradient: CssGradient? = null,
    val stripBg: Int? = null,
    val stripDivider: Int? = null,
    val keyBg: Int? = null,
    val keySpecialBg: Int? = null,
    val keyPressedBg: Int? = null,
    val spaceBg: Int? = null,
    val popupBg: Int? = null,
    val popupTextColor: Int? = null,
    val keyBorder: Int? = null,
    val keyBorderWidthDp: Float? = null,
    val keyRadiusDp: Float? = null,
    val keyGapHDp: Float? = null,
    val keyGapVDp: Float? = null,
    val keyShadowDp: Float? = null,
    val keyShadowColor: Int? = null,
    val keyOpacity: Float? = null,
    val textColor: Int? = null,
    val subtextColor: Int? = null,
    val accent: Int? = null,
    val textOnAccent: Int? = null,
    val fontSizeSp: Float? = null,
    val fontWeight: String? = null,
    val fontFamily: String? = null
)

data class CssParseResult(
    val overrides: CssThemeOverrides,
    val appliedCount: Int,
    val warnings: List<CssDiagnostic>
)

/**
 * Pure Kotlin lightweight CSS-like theme parser.
 * Zero external libraries; never throws on malformed user input.
 */
object CssThemeParser {

    const val DEFAULT_CSS_TEMPLATE: String = """keyboard {
  bg: #111318;
  strip-bg: #0D0F14;
  key-bg: #1C1F26;
  key-special-bg: #272B35;
  key-pressed-bg: #3A4152;
  key-border: #2F3442;
  key-border-width: 1dp;
  key-radius: 5dp;
  key-gap-h: 3dp;
  key-gap-v: 4dp;
  key-shadow: 1.5dp;
  text-color: #F4F6FA;
  subtext-color: #8A91A0;
  accent: #4F8CFF;
  text-on-accent: #FFFFFF;
  font-size: 20sp;
}"""

    fun parse(css: String): CssThemeOverrides = parseWithDiagnostics(css).overrides

    fun parseWithDiagnostics(css: String): CssParseResult {
        if (css.isBlank()) {
            return CssParseResult(CssThemeOverrides(), 0, emptyList())
        }

        val cleaned = stripCommentsPreservingLines(css)
        val warnings = ArrayList<CssDiagnostic>()
        var appliedCount = 0

        var bg: Int? = null
        var bgGradient: CssGradient? = null
        var stripBg: Int? = null
        var stripDivider: Int? = null
        var keyBg: Int? = null
        var keySpecialBg: Int? = null
        var keyPressedBg: Int? = null
        var spaceBg: Int? = null
        var popupBg: Int? = null
        var popupTextColor: Int? = null
        var keyBorder: Int? = null
        var keyBorderWidthDp: Float? = null
        var keyRadiusDp: Float? = null
        var keyGapHDp: Float? = null
        var keyGapVDp: Float? = null
        var keyShadowDp: Float? = null
        var keyShadowColor: Int? = null
        var keyOpacity: Float? = null
        var textColor: Int? = null
        var subtextColor: Int? = null
        var accent: Int? = null
        var textOnAccent: Int? = null
        var fontSizeSp: Float? = null
        var fontWeight: String? = null
        var fontFamily: String? = null

        val len = cleaned.length
        var start = 0
        var lineAtStart = 1

        while (start < len) {
            var end = start
            while (end < len && cleaned[end] != ';' && cleaned[end] != '{' && cleaned[end] != '}') {
                end++
            }
            val delimiter = if (end < len) cleaned[end] else '\u0000'

            if (end > start && delimiter != '{') {
                // Advance to first non-whitespace char to determine exact line of declaration
                var firstNonWs = start
                var declLine = lineAtStart
                while (firstNonWs < end && cleaned[firstNonWs].isWhitespace()) {
                    if (cleaned[firstNonWs] == '\n') declLine++
                    firstNonWs++
                }

                if (firstNonWs < end) {
                    val colon = cleaned.indexOf(':', firstNonWs)
                    if (colon in (firstNonWs + 1) until end) {
                        val key = cleaned.substring(firstNonWs, colon)
                            .trim()
                            .removePrefix("--")
                            .lowercase(Locale.ROOT)
                        val value = cleaned.substring(colon + 1, end).trim()

                        if (key.isNotEmpty()) {
                            if (value.isEmpty()) {
                                warnings.add(CssDiagnostic(declLine, key, "Empty value for '$key'"))
                            } else {
                                when (key) {
                                    "bg", "background" -> {
                                        val grad = parseGradient(value)
                                        if (grad != null) {
                                            bgGradient = grad
                                            bg = null
                                            appliedCount++
                                        } else {
                                            val color = parseColor(value)
                                            if (color != null) {
                                                bg = color
                                                bgGradient = null
                                                appliedCount++
                                            } else {
                                                warnings.add(CssDiagnostic(declLine, key, "Invalid color or gradient: '$value'"))
                                            }
                                        }
                                    }
                                    "bg-gradient" -> {
                                        val grad = parseGradient(value)
                                        if (grad != null) {
                                            bgGradient = grad
                                            appliedCount++
                                        } else {
                                            warnings.add(CssDiagnostic(declLine, key, "Invalid gradient: '$value'"))
                                        }
                                    }
                                    "strip-bg" -> parseColor(value)?.let { stripBg = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "strip-divider" -> parseColor(value)?.let { stripDivider = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "key-bg" -> parseColor(value)?.let { keyBg = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "key-special-bg" -> parseColor(value)?.let { keySpecialBg = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "key-pressed-bg" -> parseColor(value)?.let { keyPressedBg = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "space-bg" -> parseColor(value)?.let { spaceBg = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "popup-bg" -> parseColor(value)?.let { popupBg = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "popup-text-color" -> parseColor(value)?.let { popupTextColor = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "key-border" -> parseColor(value)?.let { keyBorder = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "key-border-width" -> parseNonNegFloat(value)?.let { keyBorderWidthDp = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid dimension: '$value'"))
                                    "key-radius" -> parseNonNegFloat(value)?.let { keyRadiusDp = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid dimension: '$value'"))
                                    "key-gap-h" -> parseNonNegFloat(value)?.let { keyGapHDp = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid dimension: '$value'"))
                                    "key-gap-v" -> parseNonNegFloat(value)?.let { keyGapVDp = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid dimension: '$value'"))
                                    "key-shadow" -> parseNonNegFloat(value)?.let { keyShadowDp = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid dimension: '$value'"))
                                    "key-shadow-color" -> parseColor(value)?.let { keyShadowColor = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "key-opacity" -> parseOpacity(value)?.let { keyOpacity = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid opacity (expected 0.2..1.0 or 20%..100%): '$value'"))
                                    "text-color" -> parseColor(value)?.let { textColor = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "subtext-color" -> parseColor(value)?.let { subtextColor = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "accent" -> parseColor(value)?.let { accent = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "text-on-accent" -> parseColor(value)?.let { textOnAccent = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid color: '$value'"))
                                    "font-size" -> parsePositiveFloat(value)?.let { fontSizeSp = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid font size: '$value'"))
                                    "font-weight" -> parseFontWeight(value)?.let { fontWeight = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid font weight (expected normal, medium, or bold): '$value'"))
                                    "font-family" -> parseFontFamily(value)?.let { fontFamily = it; appliedCount++ }
                                        ?: warnings.add(CssDiagnostic(declLine, key, "Invalid font family (expected sans, mono, or serif): '$value'"))
                                    else -> warnings.add(CssDiagnostic(declLine, key, "Unknown property '$key'"))
                                }
                            }
                        }
                    }
                }
            }

            // Count newlines through end (inclusive of delimiter if not EOF)
            val nextStart = if (end < len) end + 1 else len
            for (i in start until nextStart) {
                if (cleaned[i] == '\n') lineAtStart++
            }
            start = nextStart
        }

        val overrides = CssThemeOverrides(
            bg = bg,
            bgGradient = bgGradient,
            stripBg = stripBg,
            stripDivider = stripDivider,
            keyBg = keyBg,
            keySpecialBg = keySpecialBg,
            keyPressedBg = keyPressedBg,
            spaceBg = spaceBg,
            popupBg = popupBg,
            popupTextColor = popupTextColor,
            keyBorder = keyBorder,
            keyBorderWidthDp = keyBorderWidthDp,
            keyRadiusDp = keyRadiusDp,
            keyGapHDp = keyGapHDp,
            keyGapVDp = keyGapVDp,
            keyShadowDp = keyShadowDp,
            keyShadowColor = keyShadowColor,
            keyOpacity = keyOpacity,
            textColor = textColor,
            subtextColor = subtextColor,
            accent = accent,
            textOnAccent = textOnAccent,
            fontSizeSp = fontSizeSp,
            fontWeight = fontWeight,
            fontFamily = fontFamily
        )
        return CssParseResult(overrides, appliedCount, warnings)
    }

    fun formatHexColor(color: Int, includeAlphaIfOpaque: Boolean = false): String {
        val alpha = (color ushr 24) and 0xFF
        return if (alpha == 0xFF && !includeAlphaIfOpaque) {
            String.format(Locale.ROOT, "#%06X", color and 0x00FFFFFF)
        } else {
            String.format(Locale.ROOT, "#%08X", color)
        }
    }

    fun serialize(overrides: CssThemeOverrides): String {
        val sb = StringBuilder(256)
        sb.append("keyboard {\n")
        overrides.bg?.let { sb.append("  bg: ").append(formatHexColor(it)).append(";\n") }
        overrides.bgGradient?.let { g ->
            sb.append("  bg-gradient: linear-gradient(")
                .append(formatFloat(g.angleDeg)).append("deg, ")
                .append(formatHexColor(g.startColor)).append(", ")
                .append(formatHexColor(g.endColor)).append(");\n")
        }
        overrides.stripBg?.let { sb.append("  strip-bg: ").append(formatHexColor(it)).append(";\n") }
        overrides.stripDivider?.let { sb.append("  strip-divider: ").append(formatHexColor(it)).append(";\n") }
        overrides.keyBg?.let { sb.append("  key-bg: ").append(formatHexColor(it)).append(";\n") }
        overrides.keySpecialBg?.let { sb.append("  key-special-bg: ").append(formatHexColor(it)).append(";\n") }
        overrides.keyPressedBg?.let { sb.append("  key-pressed-bg: ").append(formatHexColor(it)).append(";\n") }
        overrides.spaceBg?.let { sb.append("  space-bg: ").append(formatHexColor(it)).append(";\n") }
        overrides.popupBg?.let { sb.append("  popup-bg: ").append(formatHexColor(it)).append(";\n") }
        overrides.popupTextColor?.let { sb.append("  popup-text-color: ").append(formatHexColor(it)).append(";\n") }
        overrides.keyBorder?.let { sb.append("  key-border: ").append(formatHexColor(it)).append(";\n") }
        overrides.keyBorderWidthDp?.let { sb.append("  key-border-width: ").append(formatFloat(it)).append("dp;\n") }
        overrides.keyRadiusDp?.let { sb.append("  key-radius: ").append(formatFloat(it)).append("dp;\n") }
        overrides.keyGapHDp?.let { sb.append("  key-gap-h: ").append(formatFloat(it)).append("dp;\n") }
        overrides.keyGapVDp?.let { sb.append("  key-gap-v: ").append(formatFloat(it)).append("dp;\n") }
        overrides.keyShadowDp?.let { sb.append("  key-shadow: ").append(formatFloat(it)).append("dp;\n") }
        overrides.keyShadowColor?.let { sb.append("  key-shadow-color: ").append(formatHexColor(it)).append(";\n") }
        overrides.keyOpacity?.let { sb.append("  key-opacity: ").append(formatFloat(it)).append(";\n") }
        overrides.textColor?.let { sb.append("  text-color: ").append(formatHexColor(it)).append(";\n") }
        overrides.subtextColor?.let { sb.append("  subtext-color: ").append(formatHexColor(it)).append(";\n") }
        overrides.accent?.let { sb.append("  accent: ").append(formatHexColor(it)).append(";\n") }
        overrides.textOnAccent?.let { sb.append("  text-on-accent: ").append(formatHexColor(it)).append(";\n") }
        overrides.fontSizeSp?.let { sb.append("  font-size: ").append(formatFloat(it)).append("sp;\n") }
        overrides.fontWeight?.let { sb.append("  font-weight: ").append(it).append(";\n") }
        overrides.fontFamily?.let { sb.append("  font-family: ").append(it).append(";\n") }
        sb.append('}')
        return sb.toString()
    }

    private fun formatFloat(v: Float): String {
        val intVal = v.toInt()
        if (v == intVal.toFloat()) return intVal.toString()
        return String.format(Locale.ROOT, "%.2f", v).trimEnd('0').trimEnd('.')
    }

    private fun stripCommentsPreservingLines(input: String): String {
        val len = input.length
        val sb = StringBuilder(len)
        var i = 0
        while (i < len) {
            if (i + 1 < len && input[i] == '/' && input[i + 1] == '*') {
                i += 2
                while (i + 1 < len && !(input[i] == '*' && input[i + 1] == '/')) {
                    if (input[i] == '\n') sb.append('\n')
                    i++
                }
                if (i + 1 < len) {
                    i += 2
                } else {
                    if (i < len && input[i] == '\n') sb.append('\n')
                    i = len
                }
            } else if (i + 1 < len && input[i] == '/' && input[i + 1] == '/') {
                i += 2
                while (i < len && input[i] != '\n') {
                    i++
                }
            } else {
                sb.append(input[i])
                i++
            }
        }
        return sb.toString()
    }

    fun parseColor(raw: String): Int? {
        val v = raw.trim()
        if (v.equals("transparent", ignoreCase = true)) return 0x00000000

        if (v.startsWith("#")) {
            val hex = v.substring(1)
            return when (hex.length) {
                3 -> {
                    val r = hexDigit(hex[0])
                    val g = hexDigit(hex[1])
                    val b = hexDigit(hex[2])
                    if (r < 0 || g < 0 || b < 0) null
                    else (0xFF shl 24) or ((r * 17) shl 16) or ((g * 17) shl 8) or (b * 17)
                }
                4 -> {
                    val a = hexDigit(hex[0])
                    val r = hexDigit(hex[1])
                    val g = hexDigit(hex[2])
                    val b = hexDigit(hex[3])
                    if (a < 0 || r < 0 || g < 0 || b < 0) null
                    else ((a * 17) shl 24) or ((r * 17) shl 16) or ((g * 17) shl 8) or (b * 17)
                }
                6 -> {
                    val rgb = parseHexLong(hex) ?: return null
                    (0xFF000000L or rgb).toInt()
                }
                8 -> {
                    val argb = parseHexLong(hex) ?: return null
                    argb.toInt()
                }
                else -> null
            }
        }

        val lower = v.lowercase(Locale.ROOT)
        if (lower.startsWith("rgb(") && lower.endsWith(")")) {
            val inner = v.substring(4, v.length - 1)
            val parts = splitTopLevelArgs(inner)
            if (parts.size != 3) return null
            val r = parseRgbChannel(parts[0]) ?: return null
            val g = parseRgbChannel(parts[1]) ?: return null
            val b = parseRgbChannel(parts[2]) ?: return null
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        if (lower.startsWith("rgba(") && lower.endsWith(")")) {
            val inner = v.substring(5, v.length - 1)
            val parts = splitTopLevelArgs(inner)
            if (parts.size != 4) return null
            val r = parseRgbChannel(parts[0]) ?: return null
            val g = parseRgbChannel(parts[1]) ?: return null
            val b = parseRgbChannel(parts[2]) ?: return null
            val alphaFloat = parseAlphaUnit(parts[3]) ?: return null
            val a = (alphaFloat * 255f).roundToInt().coerceIn(0, 255)
            return (a shl 24) or (r shl 16) or (g shl 8) or b
        }

        return null
    }

    private fun parseRgbChannel(raw: String): Int? {
        val value = raw.trim().toIntOrNull() ?: return null
        return if (value in 0..255) value else null
    }

    private fun parseAlphaUnit(raw: String): Float? {
        val trimmed = raw.trim()
        val f = if (trimmed.endsWith("%")) {
            val pct = trimmed.dropLast(1).trim().toFloatOrNull() ?: return null
            if (!pct.isFinite()) return null
            pct / 100f
        } else {
            val num = trimmed.toFloatOrNull() ?: return null
            if (!num.isFinite()) return null
            num
        }
        return if (f in 0f..1f) f else null
    }

    private fun parseGradient(raw: String): CssGradient? {
        val v = raw.trim()
        val lower = v.lowercase(Locale.ROOT)
        if (!lower.startsWith("linear-gradient(") || !lower.endsWith(")")) return null
        val inner = v.substring("linear-gradient(".length, v.length - 1)
        val parts = splitTopLevelArgs(inner)
        return when (parts.size) {
            2 -> {
                val startColor = parseColor(parts[0]) ?: return null
                val endColor = parseColor(parts[1]) ?: return null
                CssGradient(180f, startColor, endColor)
            }
            3 -> {
                val angle = parseAngleDeg(parts[0]) ?: return null
                val startColor = parseColor(parts[1]) ?: return null
                val endColor = parseColor(parts[2]) ?: return null
                CssGradient(angle, startColor, endColor)
            }
            else -> null
        }
    }

    private fun parseAngleDeg(raw: String): Float? {
        val lower = raw.trim().lowercase(Locale.ROOT)
        val numStr = if (lower.endsWith("deg")) lower.dropLast(3).trim() else lower
        val value = numStr.toFloatOrNull() ?: return null
        return if (value.isFinite()) value else null
    }

    private fun splitTopLevelArgs(input: String): List<String> {
        val result = ArrayList<String>(4)
        var depth = 0
        var start = 0
        for (i in input.indices) {
            when (input[i]) {
                '(' -> depth++
                ')' -> if (depth > 0) depth--
                ',' -> if (depth == 0) {
                    result.add(input.substring(start, i).trim())
                    start = i + 1
                }
            }
        }
        if (start <= input.length) {
            val tail = input.substring(start).trim()
            if (tail.isNotEmpty() || result.isNotEmpty()) {
                result.add(tail)
            }
        }
        return result
    }

    private fun parseOpacity(raw: String): Float? {
        val f = parseAlphaUnit(raw) ?: return null
        return if (f in 0.2f..1.0f) f else null
    }

    private fun parseFontWeight(raw: String): String? = when (raw.trim().lowercase(Locale.ROOT)) {
        "normal" -> "normal"
        "medium" -> "medium"
        "bold" -> "bold"
        else -> null
    }

    private fun parseFontFamily(raw: String): String? = when (raw.trim().lowercase(Locale.ROOT)) {
        "sans" -> "sans"
        "mono" -> "mono"
        "serif" -> "serif"
        else -> null
    }

    private fun hexDigit(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }

    private fun parseHexLong(hex: String): Long? {
        var result = 0L
        for (i in hex.indices) {
            val d = hexDigit(hex[i])
            if (d < 0) return null
            result = (result shl 4) or d.toLong()
        }
        return result
    }

    private fun parseNonNegFloat(raw: String): Float? {
        val value = parseFloatValue(raw) ?: return null
        return if (value.isFinite() && value >= 0f) value else null
    }

    private fun parsePositiveFloat(raw: String): Float? {
        val value = parseFloatValue(raw) ?: return null
        return if (value.isFinite() && value > 0f) value else null
    }

    private fun parseFloatValue(raw: String): Float? {
        val lower = raw.trim().lowercase(Locale.ROOT)
        val numStr = when {
            lower.endsWith("dip") -> lower.dropLast(3)
            lower.endsWith("dp") -> lower.dropLast(2)
            lower.endsWith("sp") -> lower.dropLast(2)
            lower.endsWith("px") -> lower.dropLast(2)
            else -> lower
        }.trim()
        return numStr.toFloatOrNull()
    }
}
