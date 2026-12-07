package com.truelight.ime.config

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Android Framework asset store for user-selected theme images (RGB_565 WebP),
 * custom fonts (.ttf/.otf), and 4-channel custom keypress audio clips.
 *
 * All heavy decode/resize/blur work runs during compile-on-apply in `:settings`.
 * IME core only decodes tiny pre-scaled RGB_565 WebP files and recycles them on hide.
 */
object ThemeAssetStore {

    const val SLOT_BG = "bg"
    const val SLOT_KEY = "key"
    const val SLOT_SPECIAL = "special"
    const val SLOT_SPACE = "space"
    const val SLOT_ENTER = "enter"

    const val SOUND_NORMAL = "normal"
    const val SOUND_SPACE = "space"
    const val SOUND_BACKSPACE = "backspace"
    const val SOUND_ENTER = "enter"

    const val MAX_PER_KEY_IMAGES = 40
    const val MAX_SOUND_BYTES = 192 * 1024

    private const val THEME_ASSETS_DIR = "theme_assets"
    private const val SOUND_ASSETS_DIR = "sound_assets"
    private const val BG_RAW_FILE = "bg_raw.webp"
    private const val CUSTOM_FONT_FILE = "custom_font.ttf"
    private const val MAX_FONT_BYTES = 8 * 1024 * 1024
    private const val WEBP_QUALITY = 88

    private val VALID_SOUND_CHANNELS = setOf(
        SOUND_NORMAL,
        SOUND_SPACE,
        SOUND_BACKSPACE,
        SOUND_ENTER
    )

    private fun themeDir(context: Context): File =
        File(context.applicationContext.filesDir, THEME_ASSETS_DIR)

    private fun soundDir(context: Context): File =
        File(context.applicationContext.filesDir, SOUND_ASSETS_DIR)

    fun perKeySlot(token: String): String {
        val trimmed = token.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) return "key_empty"
        val sb = StringBuilder(4 + trimmed.length)
        sb.append("key_")
        for (i in 0 until trimmed.length) {
            val ch = trimmed[i]
            if ((ch in 'a'..'z') || (ch in '0'..'9')) {
                sb.append(ch)
            } else {
                sb.append("_x")
                val hex = ch.code.toString(16).lowercase(Locale.ROOT)
                for (pad in hex.length until 4) {
                    sb.append('0')
                }
                sb.append(hex)
            }
        }
        return sb.toString()
    }

    private fun decodePerKeyToken(slotName: String): String? {
        if (!slotName.startsWith("key_")) return null
        val encoded = slotName.substring(4)
        if (encoded.isEmpty() || encoded == "empty") return null
        val sb = StringBuilder(encoded.length)
        var i = 0
        while (i < encoded.length) {
            if (i + 5 < encoded.length && encoded[i] == '_' && encoded[i + 1] == 'x') {
                val code = encoded.substring(i + 2, i + 6).toIntOrNull(16)
                if (code != null) {
                    sb.append(code.toChar())
                    i += 6
                    continue
                }
            }
            sb.append(encoded[i])
            i++
        }
        return sb.toString()
    }

    private fun sanitizeSlot(slot: String): String? {
        val clean = slot.trim().lowercase(Locale.ROOT)
        if (clean.isEmpty()) return null
        for (i in 0 until clean.length) {
            val ch = clean[i]
            val ok = (ch in 'a'..'z') || (ch in '0'..'9') || ch == '_'
            if (!ok) return null
        }
        return clean
    }

    private fun maxDimensionsForSlot(slot: String): Pair<Int, Int> = when {
        slot == SLOT_BG -> 1080 to 720
        slot == SLOT_SPACE -> 480 to 128
        slot == SLOT_KEY || slot == SLOT_SPECIAL || slot == SLOT_ENTER -> 128 to 144
        slot.startsWith("key_") -> 96 to 120
        else -> 128 to 144
    }

    private fun imageFileForSlot(context: Context, slot: String): File? {
        val safe = sanitizeSlot(slot) ?: return null
        return File(themeDir(context), "$safe.webp")
    }

    fun saveImageFromUri(context: Context, uri: Uri, slot: String, blurDp: Int = 0): Boolean {
        val safeSlot = sanitizeSlot(slot) ?: return false
        val dir = themeDir(context)
        if (!dir.exists() && !dir.mkdirs()) return false

        val destFile = File(dir, "$safeSlot.webp")
        if (safeSlot.startsWith("key_") && !destFile.exists()) {
            if (listPerKeyImageTokens(context).size >= MAX_PER_KEY_IMAGES) {
                return false
            }
        }

        val (maxW, maxH) = maxDimensionsForSlot(safeSlot)
        val decoded = decodeScaledRgb565FromUri(context, uri, maxW, maxH) ?: return false
        try {
            if (safeSlot == SLOT_BG) {
                val rawFile = File(dir, BG_RAW_FILE)
                if (!writeWebp(decoded, rawFile)) return false
                val clampedBlur = blurDp.coerceIn(0, 25)
                if (clampedBlur > 0) {
                    val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
                    val radiusPx = (clampedBlur * density * 0.85f).roundToInt().coerceIn(1, 48)
                    val blurred = applyBoxBlurRgb565(decoded, radiusPx)
                    return try {
                        writeWebp(blurred, destFile)
                    } finally {
                        if (blurred !== decoded && !blurred.isRecycled) {
                            blurred.recycle()
                        }
                    }
                }
                return writeWebp(decoded, destFile)
            }
            return writeWebp(decoded, destFile)
        } finally {
            if (!decoded.isRecycled) {
                decoded.recycle()
            }
        }
    }

    fun reblurBgImage(context: Context, blurDp: Int): Boolean {
        val dir = themeDir(context)
        val rawFile = File(dir, BG_RAW_FILE)
        val destFile = File(dir, "$SLOT_BG.webp")
        val sourceFile = when {
            rawFile.exists() && rawFile.length() > 0L -> rawFile
            destFile.exists() && destFile.length() > 0L -> destFile
            else -> return false
        }

        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val rawBitmap = try {
            BitmapFactory.decodeFile(sourceFile.absolutePath, opts)
        } catch (_: Throwable) {
            null
        } ?: return false

        try {
            val clampedBlur = blurDp.coerceIn(0, 25)
            if (clampedBlur == 0) {
                return writeWebp(rawBitmap, destFile)
            }
            val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
            val radiusPx = (clampedBlur * density * 0.85f).roundToInt().coerceIn(1, 48)
            val blurred = applyBoxBlurRgb565(rawBitmap, radiusPx)
            return try {
                writeWebp(blurred, destFile)
            } finally {
                if (blurred !== rawBitmap && !blurred.isRecycled) {
                    blurred.recycle()
                }
            }
        } finally {
            if (!rawBitmap.isRecycled) {
                rawBitmap.recycle()
            }
        }
    }

    fun hasImage(context: Context, slot: String): Boolean {
        val file = imageFileForSlot(context, slot) ?: return false
        return file.exists() && file.length() > 0L
    }

    fun listPerKeyImageTokens(context: Context): List<String> {
        val dir = themeDir(context)
        if (!dir.exists()) return emptyList()
        val files = dir.listFiles() ?: return emptyList()
        val tokens = ArrayList<String>()
        for (file in files) {
            val name = file.name
            if (name.startsWith("key_") && name.endsWith(".webp") && file.length() > 0L) {
                val slotName = name.substring(0, name.length - 5)
                val token = decodePerKeyToken(slotName)
                if (!token.isNullOrEmpty()) {
                    tokens.add(token)
                }
            }
        }
        tokens.sort()
        return tokens
    }

    fun deleteImage(context: Context, slot: String) {
        val safeSlot = sanitizeSlot(slot) ?: return
        val dir = themeDir(context)
        try {
            File(dir, "$safeSlot.webp").delete()
            if (safeSlot == SLOT_BG) {
                File(dir, BG_RAW_FILE).delete()
            }
        } catch (_: Throwable) {
        }
    }

    fun clearAllImages(context: Context) {
        val dir = themeDir(context)
        if (!dir.exists()) return
        try {
            dir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".webp") || file.name.endsWith(".webp.tmp")) {
                    file.delete()
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun loadBitmapRgb565(context: Context, slot: String): Bitmap? {
        val file = imageFileForSlot(context, slot) ?: return null
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
                inDither = false
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Throwable) {
            null
        }
    }

    fun saveCustomFontFromUri(context: Context, uri: Uri): Boolean {
        val dir = themeDir(context)
        if (!dir.exists() && !dir.mkdirs()) return false
        val tmp = File(dir, "$CUSTOM_FONT_FILE.tmp")
        val dest = File(dir, CUSTOM_FONT_FILE)
        return try {
            val copied = copyUriToFileWithLimit(context, uri, tmp, MAX_FONT_BYTES)
            if (!copied) {
                tmp.delete()
                return false
            }
            val parsed = try {
                Typeface.createFromFile(tmp)
            } catch (_: Throwable) {
                null
            }
            if (parsed == null) {
                tmp.delete()
                return false
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.delete()
                return false
            }
            true
        } catch (_: Throwable) {
            tmp.delete()
            false
        }
    }

    fun loadCustomFont(context: Context): Typeface? {
        val file = File(themeDir(context), CUSTOM_FONT_FILE)
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            Typeface.createFromFile(file)
        } catch (_: Throwable) {
            null
        }
    }

    fun clearCustomFont(context: Context) {
        try {
            File(themeDir(context), CUSTOM_FONT_FILE).delete()
        } catch (_: Throwable) {
        }
    }

    fun saveCustomSoundFromUri(context: Context, uri: Uri, channel: String): Boolean {
        val safeChannel = channel.trim().lowercase(Locale.ROOT)
        if (safeChannel !in VALID_SOUND_CHANNELS) return false
        val dir = soundDir(context)
        if (!dir.exists() && !dir.mkdirs()) return false

        val tmp = File(dir, "$safeChannel.audio.tmp")
        val dest = File(dir, "$safeChannel.audio")
        return try {
            val copied = copyUriToFileWithLimit(context, uri, tmp, MAX_SOUND_BYTES)
            if (!copied) {
                tmp.delete()
                return false
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.delete()
                return false
            }
            true
        } catch (_: Throwable) {
            tmp.delete()
            false
        }
    }

    fun hasCustomSound(context: Context, channel: String): Boolean {
        return getCustomSoundFile(context, channel) != null
    }

    fun getCustomSoundFile(context: Context, channel: String): File? {
        val safeChannel = channel.trim().lowercase(Locale.ROOT)
        if (safeChannel !in VALID_SOUND_CHANNELS) return null
        val file = File(soundDir(context), "$safeChannel.audio")
        return if (file.exists() && file.length() in 1L..MAX_SOUND_BYTES.toLong()) file else null
    }

    fun deleteCustomSound(context: Context, channel: String) {
        val safeChannel = channel.trim().lowercase(Locale.ROOT)
        if (safeChannel !in VALID_SOUND_CHANNELS) return
        try {
            File(soundDir(context), "$safeChannel.audio").delete()
        } catch (_: Throwable) {
        }
    }

    fun clearAllSounds(context: Context) {
        val dir = soundDir(context)
        if (!dir.exists()) return
        try {
            dir.listFiles()?.forEach { it.delete() }
        } catch (_: Throwable) {
        }
    }

    private fun decodeScaledRgb565FromUri(
        context: Context,
        uri: Uri,
        maxW: Int,
        maxH: Int
    ): Bitmap? {
        val resolver = context.applicationContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return null
        } catch (_: Throwable) {
            return null
        }

        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sampleSize = 1
        while ((srcW / (sampleSize * 2)) >= maxW && (srcH / (sampleSize * 2)) >= maxH) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val raw = try {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (_: Throwable) {
            null
        } ?: return null

        val rawW = raw.width
        val rawH = raw.height
        val scale = min(1f, min(maxW.toFloat() / rawW, maxH.toFloat() / rawH))
        val targetW = (rawW * scale).roundToInt().coerceIn(1, maxW)
        val targetH = (rawH * scale).roundToInt().coerceIn(1, maxH)

        if (raw.config == Bitmap.Config.RGB_565 && rawW == targetW && rawH == targetH) {
            return raw
        }

        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(raw, Rect(0, 0, rawW, rawH), Rect(0, 0, targetW, targetH), paint)
        if (!raw.isRecycled) {
            raw.recycle()
        }
        return out
    }

    /**
     * Fast, pure-Kotlin 2-pass separable box blur (O(W*H) sliding window, independent of radius).
     * Zero RenderScript or API-31+ dependencies; runs only during compile-on-apply.
     */
    internal fun applyBoxBlurRgb565(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val r = radius.coerceIn(0, 48)
        if (r <= 0 || w <= 1 || h <= 1) return src

        val pixels = IntArray(w * h)
        val temp = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        // Two passes of horizontal + vertical box blur closely approximate a Gaussian blur
        boxBlurHorizontal(pixels, temp, w, h, r)
        boxBlurVertical(temp, pixels, w, h, r)
        boxBlurHorizontal(pixels, temp, w, h, r)
        boxBlurVertical(temp, pixels, w, h, r)

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = r * 2 + 1
        val lastX = w - 1
        for (y in 0 until h) {
            val rowOffset = y * w
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (k in -r..r) {
                val px = src[rowOffset + k.coerceIn(0, lastX)]
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (x in 0 until w) {
                dst[rowOffset + x] = (0xFF shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)

                val removeX = (x - r).coerceIn(0, lastX)
                val addX = (x + r + 1).coerceIn(0, lastX)
                val outPx = src[rowOffset + removeX]
                val inPx = src[rowOffset + addX]
                rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                bSum += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = r * 2 + 1
        val lastY = h - 1
        for (x in 0 until w) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (k in -r..r) {
                val px = src[k.coerceIn(0, lastY) * w + x]
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)

                val removeY = (y - r).coerceIn(0, lastY)
                val addY = (y + r + 1).coerceIn(0, lastY)
                val outPx = src[removeY * w + x]
                val inPx = src[addY * w + x]
                rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                bSum += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }

    private fun writeWebp(bitmap: Bitmap, dest: File): Boolean {
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        return try {
            val ok = FileOutputStream(tmp).use { out ->
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                bitmap.compress(format, WEBP_QUALITY, out)
            }
            if (!ok) {
                tmp.delete()
                return false
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.delete()
                return false
            }
            true
        } catch (_: Throwable) {
            tmp.delete()
            false
        }
    }

    private fun copyUriToFileWithLimit(
        context: Context,
        uri: Uri,
        dest: File,
        maxBytes: Int
    ): Boolean {
        val input = context.applicationContext.contentResolver.openInputStream(uri) ?: return false
        var total = 0
        input.use { stream ->
            FileOutputStream(dest).use { out ->
                val buf = ByteArray(8192)
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        return false
                    }
                    out.write(buf, 0, read)
                }
            }
        }
        return total > 0
    }
}
