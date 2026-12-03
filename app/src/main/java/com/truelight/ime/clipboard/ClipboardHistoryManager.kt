package com.truelight.ime.clipboard

import android.Manifest
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.util.Locale

typealias ClipItem = ClipboardHistoryManager.ClipItem

/**
 * Privacy-first, RAM-only clipboard history manager (max 10 recent clips, up to 5 image URIs).
 * Supports pinning items to top, single-item delete, and optional time-based auto-clear for
 * unpinned clips. Never persists clips to disk, never decodes Bitmaps, and automatically skips
 * sensitive clips (API 33+ EXTRA_IS_SENSITIVE).
 */
class ClipboardHistoryManager private constructor(
    private val appContext: Context?,
    private val systemClipboard: ClipboardManager?
) {

    constructor(context: Context) : this(
        context.applicationContext,
        context.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    )

    internal constructor() : this(null, null)

    data class ClipItem(
        val text: String? = null,
        val imageUri: String? = null,
        val mimeType: String? = null,
        val isPinned: Boolean = false,
        val timestampMs: Long = System.currentTimeMillis(),
        val isScreenshot: Boolean = false
    ) {
        val isImage: Boolean get() = imageUri != null
    }

    companion object {
        private const val MAX_CLIPS = 10
        private const val MAX_IMAGE_CLIPS = 5
        private const val MAX_CLIP_LENGTH = 4096
        private const val EXTRA_IS_SENSITIVE_COMPAT = "android.content.extra.IS_SENSITIVE"
        private const val SCREENSHOT_LOOKBACK_SEC = 180L
        private const val SUGGESTION_MAX_AGE_MS = 120_000L
        private const val MAX_SCREENSHOT_SCAN_ROWS = 3
    }

    private val items = ArrayList<ClipItem>(MAX_CLIPS)
    private var autoClearMinutes: Int = 0
    private var isEnabled = false
    private var isRegistered = false
    private var screenshotDetectionEnabled = false
    private var dismissedSuggestionKey: String? = null
    private var dismissedSuggestionTs: Long = 0L
    private var lastScannedMediaId: Long = -1L

    private val listener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentClip()
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        if (enabled == isEnabled) return
        isEnabled = enabled
        val cm = systemClipboard ?: return

        if (enabled) {
            if (!isRegistered) {
                try {
                    cm.addPrimaryClipChangedListener(listener)
                    isRegistered = true
                } catch (_: Exception) {
                }
            }
            captureCurrentClip()
        } else {
            if (isRegistered) {
                try {
                    cm.removePrimaryClipChangedListener(listener)
                } catch (_: Exception) {
                }
                isRegistered = false
            }
            items.clear()
            dismissedSuggestionKey = null
            dismissedSuggestionTs = 0L
            lastScannedMediaId = -1L
        }
    }

    @Synchronized
    fun setScreenshotDetectionEnabled(enabled: Boolean) {
        screenshotDetectionEnabled = enabled
        if (!enabled) {
            lastScannedMediaId = -1L
        }
    }

    @Synchronized
    @Suppress("DEPRECATION")
    fun scanRecentScreenshots() {
        if (!isEnabled || !screenshotDetectionEnabled) return
        val ctx = appContext ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val permission = if (Build.VERSION.SDK_INT >= 33) {
                Manifest.permission.READ_MEDIA_IMAGES
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            if (ctx.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        try {
            val cutoffSec = (System.currentTimeMillis() / 1000L) - SCREENSHOT_LOOKBACK_SEC
            val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.MIME_TYPE,
                    MediaStore.Images.Media.DATE_ADDED,
                    MediaStore.Images.Media.RELATIVE_PATH
                )
            } else {
                arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.MIME_TYPE,
                    MediaStore.Images.Media.DATE_ADDED,
                    MediaStore.Images.Media.DATA
                )
            }
            val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "${MediaStore.Images.Media.DATE_ADDED} >= ? AND LOWER(${MediaStore.Images.Media.RELATIVE_PATH}) LIKE ?"
            } else {
                "${MediaStore.Images.Media.DATE_ADDED} >= ? AND LOWER(${MediaStore.Images.Media.DATA}) LIKE ?"
            }
            val selectionArgs = arrayOf(cutoffSec.toString(), "%screenshot%")
            val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

            val pendingUris = ArrayList<String>(MAX_SCREENSHOT_SCAN_ROWS)
            val pendingMimes = ArrayList<String>(MAX_SCREENSHOT_SCAN_ROWS)
            val pendingTimestamps = LongArray(MAX_SCREENSHOT_SCAN_ROWS)
            var pendingCount = 0
            var newestMediaId = lastScannedMediaId

            ctx.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Images.Media._ID)
                val mimeCol = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                if (idCol < 0 || dateCol < 0) return

                var rowsRead = 0
                while (cursor.moveToNext() && rowsRead < MAX_SCREENSHOT_SCAN_ROWS) {
                    rowsRead++
                    val id = cursor.getLong(idCol)
                    if (id > newestMediaId) {
                        newestMediaId = id
                    }
                    if (id <= lastScannedMediaId) continue

                    val uriStr = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()

                    var exists = false
                    for (i in 0 until items.size) {
                        if (items[i].imageUri == uriStr) {
                            exists = true
                            break
                        }
                    }
                    if (exists) continue

                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                    val dateAddedSec = cursor.getLong(dateCol)
                    val tsMs = if (dateAddedSec > 0L) dateAddedSec * 1000L else System.currentTimeMillis()
                    pendingUris.add(uriStr)
                    pendingMimes.add(mime ?: "image/png")
                    pendingTimestamps[pendingCount] = tsMs
                    pendingCount++
                }
            }

            if (newestMediaId > lastScannedMediaId) {
                lastScannedMediaId = newestMediaId
            }
            for (i in pendingCount - 1 downTo 0) {
                addImageClip(
                    uriString = pendingUris[i],
                    mimeType = pendingMimes[i],
                    timestampMs = pendingTimestamps[i],
                    isScreenshot = true
                )
            }
        } catch (_: Exception) {
            // Silently ignore MediaStore query errors or revoked permissions
        }
    }

    @Synchronized
    fun getLatestSuggestibleClip(nowMs: Long = System.currentTimeMillis()): ClipItem? {
        pruneExpired(nowMs)
        if (!isEnabled || items.isEmpty()) return null
        var newest: ClipItem? = null
        for (i in 0 until items.size) {
            val candidate = items[i]
            if (newest == null || candidate.timestampMs > newest.timestampMs) {
                newest = candidate
            }
        }
        val best = newest ?: return null
        if (nowMs - best.timestampMs > SUGGESTION_MAX_AGE_MS) return null
        val key = best.imageUri ?: best.text ?: return null
        if (key == dismissedSuggestionKey && best.timestampMs == dismissedSuggestionTs) {
            return null
        }
        return best
    }

    @Synchronized
    fun dismissSuggestedClip(item: ClipItem) {
        dismissedSuggestionKey = item.imageUri ?: item.text
        dismissedSuggestionTs = item.timestampMs
    }

    @Synchronized
    fun setAutoClearMinutes(minutes: Int) {
        autoClearMinutes = minutes.coerceAtLeast(0)
        pruneExpired()
    }

    @Synchronized
    fun pruneExpired(nowMs: Long = System.currentTimeMillis()) {
        val mins = autoClearMinutes
        if (mins <= 0 || items.isEmpty()) return
        val cutoffMs = mins * 60_000L
        for (i in items.size - 1 downTo 0) {
            val item = items[i]
            if (!item.isPinned && nowMs - item.timestampMs >= cutoffMs) {
                items.removeAt(i)
            }
        }
    }

    @Synchronized
    fun togglePin(index: Int): Boolean {
        if (index !in 0 until items.size) return false
        val current = items.removeAt(index)
        val nowPinned = !current.isPinned
        val updated = current.copy(isPinned = nowPinned)
        val pinnedCount = countPinned()
        if (nowPinned) {
            items.add(pinnedCount, updated)
        } else {
            var insertIdx = pinnedCount
            while (insertIdx < items.size && items[insertIdx].timestampMs > updated.timestampMs) {
                insertIdx++
            }
            items.add(insertIdx, updated)
        }
        return nowPinned
    }

    @Synchronized
    fun removeAt(index: Int): Boolean {
        if (index !in 0 until items.size) return false
        items.removeAt(index)
        return true
    }

    @Synchronized
    fun getClips(): List<String> {
        pruneExpired()
        if (items.isEmpty()) return emptyList()
        val result = ArrayList<String>(items.size)
        for (i in 0 until items.size) {
            val text = items[i].text
            if (text != null) {
                result.add(text)
            }
        }
        return result
    }

    @Synchronized
    fun getClipItems(): List<ClipItem> {
        pruneExpired()
        if (items.isEmpty()) return emptyList()
        return ArrayList(items)
    }

    @Synchronized
    fun clear(includePinned: Boolean = false) {
        if (includePinned) {
            items.clear()
        } else {
            for (i in items.size - 1 downTo 0) {
                if (!items[i].isPinned) {
                    items.removeAt(i)
                }
            }
        }
    }

    @Synchronized
    internal fun addImageClip(
        uriString: String,
        mimeType: String,
        timestampMs: Long = System.currentTimeMillis(),
        isScreenshot: Boolean = false
    ) {
        if (uriString.isBlank() || !mimeType.startsWith("image/", ignoreCase = true)) return
        pruneExpired(timestampMs)
        val normalizedMime = mimeType.lowercase(Locale.ROOT)
        for (i in items.size - 1 downTo 0) {
            val existing = items[i]
            if (existing.imageUri == uriString) {
                if (existing.isPinned) {
                    items[i] = existing.copy(
                        mimeType = normalizedMime,
                        timestampMs = timestampMs,
                        isScreenshot = existing.isScreenshot || isScreenshot
                    )
                    return
                }
                items.removeAt(i)
            }
        }

        val insertIdx = countPinned()
        items.add(
            insertIdx,
            ClipItem(
                imageUri = uriString,
                mimeType = normalizedMime,
                isPinned = false,
                timestampMs = timestampMs,
                isScreenshot = isScreenshot
            )
        )

        var imageCount = 0
        for (i in 0 until items.size) {
            if (items[i].isImage) imageCount++
        }
        while (imageCount > MAX_IMAGE_CLIPS) {
            var evicted = false
            for (i in items.size - 1 downTo 0) {
                if (!items[i].isPinned && items[i].isImage) {
                    items.removeAt(i)
                    imageCount--
                    evicted = true
                    break
                }
            }
            if (!evicted) break
        }

        trimToMaxClips()
    }

    @Synchronized
    internal fun addTextClip(text: String, timestampMs: Long = System.currentTimeMillis()) {
        if (text.isBlank() || text.length > MAX_CLIP_LENGTH) return
        pruneExpired(timestampMs)
        for (i in items.size - 1 downTo 0) {
            val existing = items[i]
            if (!existing.isImage && existing.text == text) {
                if (existing.isPinned) {
                    items[i] = existing.copy(timestampMs = timestampMs)
                    return
                }
                items.removeAt(i)
            }
        }

        val insertIdx = countPinned()
        items.add(
            insertIdx,
            ClipItem(text = text, isPinned = false, timestampMs = timestampMs)
        )
        trimToMaxClips()
    }

    private fun countPinned(): Int {
        var count = 0
        for (i in 0 until items.size) {
            if (items[i].isPinned) {
                count++
            } else {
                break
            }
        }
        return count
    }

    private fun trimToMaxClips() {
        while (items.size > MAX_CLIPS) {
            var evicted = false
            for (i in items.size - 1 downTo 0) {
                if (!items[i].isPinned) {
                    items.removeAt(i)
                    evicted = true
                    break
                }
            }
            if (!evicted) {
                items.removeAt(items.size - 1)
            }
        }
    }

    private fun resolveImageMimeType(uri: Uri, description: ClipDescription?): String? {
        val contentMime = try {
            appContext?.contentResolver?.getType(uri)
        } catch (_: Exception) {
            null
        }
        if (!contentMime.isNullOrBlank() && contentMime.startsWith("image/", ignoreCase = true)) {
            return contentMime.lowercase(Locale.ROOT)
        }
        if (description != null) {
            var wildcardFallback: String? = null
            for (i in 0 until description.mimeTypeCount) {
                val mime = description.getMimeType(i) ?: continue
                if (mime.startsWith("image/", ignoreCase = true)) {
                    val lower = mime.lowercase(Locale.ROOT)
                    if (lower != "image/*") return lower
                    wildcardFallback = lower
                }
            }
            if (wildcardFallback != null) return wildcardFallback
        }
        return null
    }

    @Synchronized
    private fun captureCurrentClip() {
        if (!isEnabled) return
        val cm = systemClipboard ?: return
        try {
            val clip = cm.primaryClip ?: return
            if (clip.itemCount <= 0) return

            val extras = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                clip.description?.extras
            } else {
                null
            }
            if (extras != null) {
                if (Build.VERSION.SDK_INT >= 33 &&
                    extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false)
                ) {
                    return
                }
                if (extras.getBoolean(EXTRA_IS_SENSITIVE_COMPAT, false)) {
                    return
                }
            }

            val item = clip.getItemAt(0) ?: return
            val uri = item.uri
            if (uri != null && uri.scheme.equals("content", ignoreCase = true)) {
                val resolvedMime = resolveImageMimeType(uri, clip.description)
                if (resolvedMime != null) {
                    addImageClip(uri.toString(), resolvedMime)
                    return
                }
            }

            val ctx = appContext ?: return
            val raw = item.text?.toString() ?: item.coerceToText(ctx)?.toString() ?: return
            addTextClip(raw)
        } catch (_: Exception) {
            // Silently ignore platform clipboard access restrictions
        }
    }
}
