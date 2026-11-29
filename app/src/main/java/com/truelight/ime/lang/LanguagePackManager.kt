package com.truelight.ime.lang

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Manages installation, validation, lookup, and removal of downloadable `.tlpack`
 * language packs stored under `filesDir/lang_packs/<id>/`.
 *
 * Pure Android Framework + Java stdlib (`java.util.zip`) with zero third-party deps.
 */
object LanguagePackManager {

    const val PACKS_DIR_NAME = "lang_packs"

    private const val FILE_PACK_JSON = "pack.json"
    private const val FILE_DICT_TXT = "dict.txt"
    private const val FILE_TABLE_TSV = "table.tsv"

    private const val MAX_PACK_JSON_BYTES = 131_072L
    private const val MAX_DICT_TXT_BYTES = 8_388_608L
    private const val MAX_TABLE_TSV_BYTES = 2_097_152L
    private const val MAX_TOTAL_UNPACKED_BYTES = 10_485_760L

    private val ALLOWED_ENTRIES = mapOf(
        FILE_PACK_JSON to MAX_PACK_JSON_BYTES,
        FILE_DICT_TXT to MAX_DICT_TXT_BYTES,
        FILE_TABLE_TSV to MAX_TABLE_TSV_BYTES
    )

    private val ID_REGEX = Regex("^[a-z0-9_]{2,32}$")
    private val DICT_KEY_REGEX = Regex("^[a-z0-9_]{1,16}$")

    private val BUILTIN_IDS = setOf(
        "en_us",
        "vi_telex",
        "vi_vni",
        "fr_azerty",
        "de_qwertz",
        "es_qwerty",
        "ru_cyrillic",
        "ko_hangul"
    )

    private fun packsRootDir(context: Context): File = File(context.filesDir, PACKS_DIR_NAME)

    private fun isValidPackId(packId: String): Boolean {
        return ID_REGEX.matches(packId) && packId !in BUILTIN_IDS
    }

    fun loadInstalledSpecs(context: Context): List<LanguageSpec> {
        val root = packsRootDir(context)
        if (!root.isDirectory) return emptyList()
        val dirs = root.listFiles() ?: return emptyList()
        val result = ArrayList<LanguageSpec>(dirs.size)
        for (dir in dirs) {
            if (!dir.isDirectory || dir.name.startsWith(".")) continue
            val packFile = File(dir, FILE_PACK_JSON)
            if (!packFile.isFile) continue
            try {
                val spec = parsePackJson(packFile.readText(Charsets.UTF_8))
                if (spec.id == dir.name) {
                    result.add(spec)
                }
            } catch (_: Exception) {
                // Skip corrupted pack directories so valid packs continue loading
            }
        }
        result.sortBy { it.displayName.lowercase() }
        return result
    }

    fun isPackInstalled(context: Context, packId: String): Boolean {
        if (!isValidPackId(packId)) return false
        return File(File(packsRootDir(context), packId), FILE_PACK_JSON).isFile
    }

    fun getInstalledPackVersion(context: Context, packId: String): Int {
        if (!isPackInstalled(context, packId)) return 0
        return try {
            val jsonFile = File(File(packsRootDir(context), packId), FILE_PACK_JSON)
            parsePackJson(jsonFile.readText(Charsets.UTF_8)).packVersion
        } catch (_: Exception) {
            0
        }
    }

    fun getInstalledPackSizeBytes(context: Context, packId: String): Long {
        if (!isPackInstalled(context, packId)) return 0L
        val dir = File(packsRootDir(context), packId)
        val files = dir.listFiles() ?: return 0L
        var total = 0L
        for (f in files) {
            if (f.isFile) total += f.length()
        }
        return total
    }

    fun hasPackDictionary(context: Context, dictKey: String): Boolean {
        return findPackDictFile(context, dictKey) != null
    }

    fun findPackDictFile(context: Context, dictKey: String): File? {
        if (!DICT_KEY_REGEX.matches(dictKey)) return null
        val root = packsRootDir(context)
        if (!root.isDirectory) return null
        val dirs = root.listFiles()?.sortedBy { it.name } ?: return null
        for (dir in dirs) {
            if (!dir.isDirectory || dir.name.startsWith(".")) continue
            val dictFile = File(dir, FILE_DICT_TXT)
            val packFile = File(dir, FILE_PACK_JSON)
            if (!dictFile.isFile || !dictFile.canRead() || dictFile.length() <= 0L || !packFile.isFile) {
                continue
            }
            try {
                val spec = parsePackJson(packFile.readText(Charsets.UTF_8))
                if (spec.dictKey == dictKey) {
                    return dictFile
                }
            } catch (_: Exception) {
                // Ignore broken pack
            }
        }
        return null
    }

    fun installFromZipFile(context: Context, zipFile: File): LanguageSpec {
        FileInputStream(zipFile).use { fis ->
            return installFromStream(packsRootDir(context), fis)
        }
    }

    fun installFromStream(targetRootDir: File, inputStream: InputStream): LanguageSpec {
        if (!targetRootDir.exists() && !targetRootDir.mkdirs()) {
            throw IllegalStateException("Unable to create packs root directory: ${targetRootDir.absolutePath}")
        }

        val unpackDir = File(targetRootDir, ".staging_unpack_${System.nanoTime()}")
        if (!unpackDir.mkdirs()) {
            throw IllegalStateException("Unable to create staging directory")
        }

        var stagingDir: File = unpackDir
        var backupDir: File? = null
        try {
            unpackValidatedZip(inputStream, unpackDir)

            val packFile = File(unpackDir, FILE_PACK_JSON)
            if (!packFile.isFile) {
                throw IllegalArgumentException("Language pack missing required $FILE_PACK_JSON")
            }

            val spec = parsePackJson(packFile.readText(Charsets.UTF_8))
            val namedStaging = File(targetRootDir, ".staging_${spec.id}_${System.nanoTime()}")
            if (unpackDir.renameTo(namedStaging)) {
                stagingDir = namedStaging
            }

            val finalDir = File(targetRootDir, spec.id)
            if (finalDir.exists()) {
                val backup = File(targetRootDir, ".backup_${spec.id}_${System.nanoTime()}")
                if (!finalDir.renameTo(backup)) {
                    throw IllegalStateException("Failed to prepare existing pack replacement for ${spec.id}")
                }
                backupDir = backup
            }

            if (!stagingDir.renameTo(finalDir)) {
                throw IllegalStateException("Failed to commit installed pack ${spec.id}")
            }

            backupDir?.deleteRecursively()
            backupDir = null
            return spec
        } catch (t: Throwable) {
            if (backupDir != null && backupDir.exists()) {
                val idFromBackup = backupDir.name.removePrefix(".backup_").substringBeforeLast('_')
                val finalDir = File(targetRootDir, idFromBackup)
                if (!finalDir.exists()) {
                    backupDir.renameTo(finalDir)
                }
            }
            throw t
        } finally {
            if (unpackDir.exists()) unpackDir.deleteRecursively()
            if (stagingDir.exists()) stagingDir.deleteRecursively()
        }
    }

    private fun unpackValidatedZip(inputStream: InputStream, destDir: File) {
        val seen = HashSet<String>(4)
        val buffer = ByteArray(8 * 1024)
        var totalUnpacked = 0L

        ZipInputStream(inputStream).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name
                if (entry.isDirectory) {
                    throw IllegalArgumentException("Directory entries are not allowed: $name")
                }
                if (name.contains("..") || name.contains('/') || name.contains('\\')) {
                    throw IllegalArgumentException("Unsafe path in ZIP entry: $name")
                }
                val maxBytes = ALLOWED_ENTRIES[name]
                    ?: throw IllegalArgumentException("Forbidden ZIP entry: $name")
                if (!seen.add(name)) {
                    throw IllegalArgumentException("Duplicate ZIP entry: $name")
                }

                val outFile = File(destDir, name)
                var entryBytes = 0L
                FileOutputStream(outFile).use { fos ->
                    while (true) {
                        val read = zis.read(buffer)
                        if (read <= 0) break
                        entryBytes += read
                        totalUnpacked += read
                        if (entryBytes > maxBytes) {
                            throw IllegalArgumentException("Entry $name exceeds max size ($maxBytes bytes)")
                        }
                        if (totalUnpacked > MAX_TOTAL_UNPACKED_BYTES) {
                            throw IllegalArgumentException("Pack total size exceeds $MAX_TOTAL_UNPACKED_BYTES bytes")
                        }
                        fos.write(buffer, 0, read)
                    }
                }
                zis.closeEntry()
            }
        }
    }

    fun parsePackJson(jsonText: String): LanguageSpec {
        val root = JsonLite.parseObject(jsonText)

        val id = root.requireNonBlankString("id")
        if (!ID_REGEX.matches(id)) {
            throw IllegalArgumentException("Invalid pack id '$id': must match ^[a-z0-9_]{2,32}$")
        }
        if (id in BUILTIN_IDS) {
            throw IllegalArgumentException("Pack id '$id' conflicts with built-in language")
        }

        val dictKey = root.requireNonBlankString("dictKey")
        if (!DICT_KEY_REGEX.matches(dictKey)) {
            throw IllegalArgumentException("Invalid dictKey '$dictKey'")
        }

        val shortCode = root.requireNonBlankString("shortCode")
        val displayName = root.requireNonBlankString("displayName")
        val nativeName = root.optString("nativeName")?.takeIf { it.isNotBlank() } ?: displayName
        val spaceLabel = root.optString("spaceLabel")?.takeIf { it.isNotBlank() } ?: "Space"

        val engineStr = root.requireNonBlankString("engineType")
        val engineType = try {
            EngineType.valueOf(engineStr)
        } catch (_: Exception) {
            throw IllegalArgumentException("Unsupported engineType '$engineStr'")
        }

        val rows = parseRows(root["rows"], "rows", enforceKeyRange = true)
            ?: throw IllegalArgumentException("Missing required 'rows'")

        val shiftedRows = root["shiftedRows"]?.let { rawShifted ->
            val parsed = parseRows(rawShifted, "shiftedRows", enforceKeyRange = false)
                ?: throw IllegalArgumentException("Invalid 'shiftedRows'")
            for (r in 0..2) {
                if (parsed[r].size != rows[r].size) {
                    throw IllegalArgumentException(
                        "shiftedRows[$r] length (${parsed[r].size}) must match rows[$r] length (${rows[r].size})"
                    )
                }
            }
            parsed
        }

        val subLabels = root["subLabels"]?.let { rawSubs ->
            parseRows(rawSubs, "subLabels", enforceKeyRange = false)
        }

        val accentPopupMap = parseAccentPopupMap(root["accentPopupMap"])
        val packVersion = root.optInt("packVersion", 1).coerceAtLeast(1)
        val isRtl = root.optBoolean("rtl", false)

        return LanguageSpec(
            id = id,
            dictKey = dictKey,
            shortCode = shortCode,
            displayName = displayName,
            nativeName = nativeName,
            spaceLabel = spaceLabel,
            engineType = engineType,
            rows = rows,
            shiftedRows = shiftedRows,
            subLabels = subLabels,
            accentPopupMap = accentPopupMap,
            isDownloadedPack = true,
            packVersion = packVersion,
            isRtl = isRtl
        )
    }

    fun uninstallPack(context: Context, packId: String): Boolean {
        if (!isValidPackId(packId)) return false
        val dir = File(packsRootDir(context), packId)
        if (!dir.exists()) return false
        return dir.deleteRecursively()
    }

    private fun parseRows(raw: Any?, fieldName: String, enforceKeyRange: Boolean): Array<Array<String>>? {
        if (raw == null) return null
        val outer = raw as? List<*> ?: throw IllegalArgumentException("'$fieldName' must be an array")
        if (outer.size != 3) {
            throw IllegalArgumentException("'$fieldName' must have exact length 3, got ${outer.size}")
        }
        return Array(3) { r ->
            val row = outer[r] as? List<*>
                ?: throw IllegalArgumentException("'$fieldName[$r]' must be an array")
            if (enforceKeyRange && row.size !in 4..14) {
                throw IllegalArgumentException("'$fieldName[$r]' length (${row.size}) must be in 4..14")
            }
            Array(row.size) { c ->
                val item = row[c] as? String
                    ?: throw IllegalArgumentException("'$fieldName[$r][$c]' must be a string")
                if (item.isEmpty()) {
                    throw IllegalArgumentException("'$fieldName[$r][$c]' must be non-empty")
                }
                item
            }
        }
    }

    private fun parseAccentPopupMap(raw: Any?): Map<Char, Array<String>> {
        if (raw == null) return emptyMap()
        val obj = raw as? Map<*, *>
            ?: throw IllegalArgumentException("'accentPopupMap' must be a JSON object")
        val result = HashMap<Char, Array<String>>(obj.size)
        for ((k, v) in obj) {
            val keyStr = k as? String ?: continue
            if (keyStr.length != 1) {
                throw IllegalArgumentException("accentPopupMap key '$keyStr' must be a single character")
            }
            val arr = v as? List<*>
                ?: throw IllegalArgumentException("accentPopupMap['$keyStr'] must be an array")
            val variants = Array(arr.size) { idx ->
                val item = arr[idx] as? String
                    ?: throw IllegalArgumentException("accentPopupMap['$keyStr'][$idx] must be a string")
                if (item.isEmpty()) {
                    throw IllegalArgumentException("accentPopupMap['$keyStr'][$idx] must be non-empty")
                }
                item
            }
            result[keyStr[0]] = variants
        }
        return result
    }

    private fun Map<String, Any?>.requireNonBlankString(key: String): String {
        val v = this[key] as? String
            ?: throw IllegalArgumentException("Missing or non-string field '$key'")
        if (v.isBlank()) {
            throw IllegalArgumentException("Field '$key' must not be blank")
        }
        return v
    }

    private fun Map<String, Any?>.optString(key: String): String? = this[key] as? String

    private fun Map<String, Any?>.optInt(key: String, default: Int): Int {
        return (this[key] as? Number)?.toInt() ?: default
    }

    private fun Map<String, Any?>.optBoolean(key: String, default: Boolean): Boolean {
        return (this[key] as? Boolean) ?: default
    }
}

/**
 * Minimal pure-Kotlin RFC-8259 JSON parser shared within the app module.
 * Works identically on Android runtime and pure-JVM unit tests without external libraries.
 */
internal object JsonLite {

    fun parseObject(text: String): Map<String, Any?> {
        val parser = Parser(text)
        val value = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.isAtEnd()) {
            throw IllegalArgumentException("Unexpected trailing JSON content at index ${parser.pos}")
        }
        @Suppress("UNCHECKED_CAST")
        return value as? Map<String, Any?>
            ?: throw IllegalArgumentException("Expected top-level JSON object")
    }

    private class Parser(private val s: String) {
        var pos: Int = 0
        private val len = s.length

        fun isAtEnd(): Boolean = pos >= len

        fun skipWhitespace() {
            while (pos < len) {
                when (s[pos]) {
                    ' ', '\t', '\n', '\r' -> pos++
                    else -> return
                }
            }
        }

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= len) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val c = s[pos]) {
                '{' -> parseObj()
                '[' -> parseArr()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected char '$c' at index $pos")
            }
        }

        private fun parseObj(): Map<String, Any?> {
            pos++ // '{'
            skipWhitespace()
            val map = LinkedHashMap<String, Any?>()
            if (pos < len && s[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                if (pos >= len || s[pos] != '"') {
                    throw IllegalArgumentException("Expected string key at index $pos")
                }
                val key = parseString()
                skipWhitespace()
                if (pos >= len || s[pos] != ':') {
                    throw IllegalArgumentException("Expected ':' after key at index $pos")
                }
                pos++
                map[key] = parseValue()
                skipWhitespace()
                if (pos >= len) throw IllegalArgumentException("Unterminated JSON object")
                when (s[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at index $pos")
                }
            }
        }

        private fun parseArr(): List<Any?> {
            pos++ // '['
            skipWhitespace()
            val list = ArrayList<Any?>()
            if (pos < len && s[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (pos >= len) throw IllegalArgumentException("Unterminated JSON array")
                when (s[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at index $pos")
                }
            }
        }

        private fun parseString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < len) {
                val c = s[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= len) throw IllegalArgumentException("Unterminated string escape")
                        when (val esc = s[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > len) throw IllegalArgumentException("Incomplete unicode escape")
                                val hex = s.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw IllegalArgumentException("Invalid unicode escape: \\u$hex")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun parseLiteral(expected: String, value: Any?): Any? {
            if (!s.startsWith(expected, pos)) {
                throw IllegalArgumentException("Invalid literal at index $pos")
            }
            pos += expected.length
            return value
        }

        private fun parseNumber(): Number {
            val start = pos
            if (s[pos] == '-') pos++
            if (pos >= len || s[pos] !in '0'..'9') {
                throw IllegalArgumentException("Invalid number at index $start")
            }
            while (pos < len && s[pos] in '0'..'9') pos++
            var isFloat = false
            if (pos < len && s[pos] == '.') {
                isFloat = true
                pos++
                if (pos >= len || s[pos] !in '0'..'9') {
                    throw IllegalArgumentException("Invalid fraction at index $start")
                }
                while (pos < len && s[pos] in '0'..'9') pos++
            }
            if (pos < len && (s[pos] == 'e' || s[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < len && (s[pos] == '+' || s[pos] == '-')) pos++
                if (pos >= len || s[pos] !in '0'..'9') {
                    throw IllegalArgumentException("Invalid exponent at index $start")
                }
                while (pos < len && s[pos] in '0'..'9') pos++
            }
            val raw = s.substring(start, pos)
            return if (isFloat) {
                raw.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '$raw'")
            } else {
                raw.toLongOrNull() ?: throw IllegalArgumentException("Invalid integer '$raw'")
            }
        }
    }
}
