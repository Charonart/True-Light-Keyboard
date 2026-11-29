package com.truelight.ime.settings

import android.content.Context
import android.os.Build
import com.truelight.ime.lang.JsonLite
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads and verifies `.tlpack` language packs from GitHub.
 *
 * Runs STRICTLY inside the isolated `:settings` process (`com.truelight.ime.settings`).
 * Never loaded by the main `TrueLightIME` process (zero network code in IME process).
 */
object LanguagePackDownloader {

    const val CATALOG_URL =
        "https://raw.githubusercontent.com/Charonart/True-Light-Keyboard/main/packs/catalog.json"

    private const val PACKS_BASE_URL =
        "https://raw.githubusercontent.com/Charonart/True-Light-Keyboard/main/packs"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val MAX_PACK_DOWNLOAD_BYTES = 12L * 1024L * 1024L

    data class CatalogPack(
        val id: String,
        val packVersion: Int,
        val minAppVersion: String,
        val displayName: String,
        val nativeName: String,
        val shortCode: String,
        val region: String,
        val engineType: String,
        val hasDictionary: Boolean,
        val wordCount: Int,
        val sizeBytes: Long,
        val downloadUrl: String,
        val sha256: String
    )

    sealed class CatalogResult {
        data class Success(
            val packs: List<CatalogPack>,
            val fromFallback: Boolean = false
        ) : CatalogResult()

        data class Error(val message: String) : CatalogResult()
    }

    sealed class PackDownloadResult {
        data class Ready(val zipFile: File, val shaVerified: Boolean) : PackDownloadResult()
        data class Error(val message: String) : PackDownloadResult()
    }

    val FALLBACK_CATALOG: List<CatalogPack> = listOf(
        CatalogPack(
            id = "it_qwerty",
            packVersion = 1,
            minAppVersion = "1.5.0",
            displayName = "Italian",
            nativeName = "Italiano",
            shortCode = "IT",
            region = "Europe",
            engineType = "SIMPLE",
            hasDictionary = true,
            wordCount = 370,
            sizeBytes = 1888L,
            downloadUrl = "$PACKS_BASE_URL/it_qwerty.tlpack",
            sha256 = "14c102fdb6a631a8484b9f338ecce69d5a7be3b78d6ddd6abc62adc894da7e62"
        ),
        CatalogPack(
            id = "pt_qwerty",
            packVersion = 1,
            minAppVersion = "1.5.0",
            displayName = "Portuguese",
            nativeName = "Português",
            shortCode = "PT",
            region = "Europe",
            engineType = "SIMPLE",
            hasDictionary = true,
            wordCount = 400,
            sizeBytes = 1997L,
            downloadUrl = "$PACKS_BASE_URL/pt_qwerty.tlpack",
            sha256 = "547ea82354f96533bcc7cb5cc82af4b38be24ec6e4376f335e5c72faa06cc574"
        ),
        CatalogPack(
            id = "pl_qwerty",
            packVersion = 1,
            minAppVersion = "1.5.0",
            displayName = "Polish",
            nativeName = "Polski",
            shortCode = "PL",
            region = "Europe",
            engineType = "SIMPLE",
            hasDictionary = true,
            wordCount = 342,
            sizeBytes = 1979L,
            downloadUrl = "$PACKS_BASE_URL/pl_qwerty.tlpack",
            sha256 = "e6f259718bf7cb8a3e41db38fe006c7ffb0008b75187a95cefeb813a5f61e3ba"
        ),
        CatalogPack(
            id = "tr_qwerty",
            packVersion = 1,
            minAppVersion = "1.5.0",
            displayName = "Turkish",
            nativeName = "Türkçe",
            shortCode = "TR",
            region = "Europe",
            engineType = "SIMPLE",
            hasDictionary = true,
            wordCount = 353,
            sizeBytes = 1914L,
            downloadUrl = "$PACKS_BASE_URL/tr_qwerty.tlpack",
            sha256 = "114d1bd8adb63226f39ae10301c30e1990e7d04603d4a077387c91d6055521c3"
        ),
        CatalogPack(
            id = "nl_qwerty",
            packVersion = 1,
            minAppVersion = "1.5.0",
            displayName = "Dutch",
            nativeName = "Nederlands",
            shortCode = "NL",
            region = "Europe",
            engineType = "SIMPLE",
            hasDictionary = true,
            wordCount = 378,
            sizeBytes = 1857L,
            downloadUrl = "$PACKS_BASE_URL/nl_qwerty.tlpack",
            sha256 = "acb3bed4728fb6e23f5f65f59e4ad0ffc68916c1a58c1417dfd157513424a7aa"
        ),
        CatalogPack(
            id = "id_qwerty",
            packVersion = 1,
            minAppVersion = "1.5.0",
            displayName = "Indonesian",
            nativeName = "Bahasa Indonesia",
            shortCode = "ID",
            region = "Asia",
            engineType = "SIMPLE",
            hasDictionary = true,
            wordCount = 356,
            sizeBytes = 1754L,
            downloadUrl = "$PACKS_BASE_URL/id_qwerty.tlpack",
            sha256 = "193f0c44b7916ab3faa69618048b01c7914ecf661b5e90953f3e3b8fc9e379e7"
        ),
        CatalogPack(
            id = "uk_cyrillic",
            packVersion = 1,
            minAppVersion = "1.5.0",
            displayName = "Ukrainian",
            nativeName = "Українська",
            shortCode = "UK",
            region = "Europe",
            engineType = "SIMPLE",
            hasDictionary = true,
            wordCount = 345,
            sizeBytes = 2158L,
            downloadUrl = "$PACKS_BASE_URL/uk_cyrillic.tlpack",
            sha256 = "9f8e26d6ca0471a618a298b0da8f961f272f2c802c9e41e9d4e32f2a995d87d9"
        ),
        CatalogPack(
            id = "th_kedmanee",
            packVersion = 1,
            minAppVersion = "1.5.0",
            displayName = "Thai (Kedmanee)",
            nativeName = "ไทย (Kedmanee)",
            shortCode = "TH",
            region = "Asia",
            engineType = "SIMPLE",
            hasDictionary = false,
            wordCount = 0,
            sizeBytes = 645L,
            downloadUrl = "$PACKS_BASE_URL/th_kedmanee.tlpack",
            sha256 = "54c78dad601b05c90ff9c4df98fa9a47a91abc6354912b5764b9f3c9dc2c0c34"
        ),
        CatalogPack(
            id = "ar_standard",
            packVersion = 1,
            minAppVersion = "1.5.0",
            displayName = "Arabic",
            nativeName = "العربية",
            shortCode = "AR",
            region = "Middle East",
            engineType = "SIMPLE",
            hasDictionary = false,
            wordCount = 0,
            sizeBytes = 620L,
            downloadUrl = "$PACKS_BASE_URL/ar_standard.tlpack",
            sha256 = "28a671462c5ccefdb5850c7b1fb96721e1ebda8ffb2f1e0acb88355576ee55dc"
        ),
        CatalogPack(
            id = "ja_kana",
            packVersion = 1,
            minAppVersion = "1.5.0",
            displayName = "Japanese (Hiragana)",
            nativeName = "日本語 (かな)",
            shortCode = "JA",
            region = "Asia",
            engineType = "SIMPLE",
            hasDictionary = false,
            wordCount = 0,
            sizeBytes = 750L,
            downloadUrl = "$PACKS_BASE_URL/ja_kana.tlpack",
            sha256 = "338ec4cb3df42ae30828eb0a1949c1d79328ec696039eab52faf0526fd28c1b9"
        )
    )

    val BUILTIN_FALLBACK_AVAILABLE: Boolean
        get() = FALLBACK_CATALOG.isNotEmpty()

    /**
     * Fetches the remote language pack catalog synchronously (call on a background thread).
     * Falls back to [FALLBACK_CATALOG] if the remote endpoint returns HTTP 404.
     */
    fun fetchCatalog(): CatalogResult {
        return try {
            val conn = openConnection(CATALOG_URL, accept = "application/json")
            try {
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return CatalogResult.Success(FALLBACK_CATALOG, fromFallback = true)
                }
                if (code !in 200..299) {
                    return CatalogResult.Error("Catalog returned HTTP $code")
                }
                val jsonText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val packs = parseCatalogJson(jsonText)
                CatalogResult.Success(packs, fromFallback = false)
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            CatalogResult.Error(e.message ?: "Unable to fetch catalog")
        }
    }

    /**
     * Downloads the `.tlpack` archive into `cacheDir/pack_downloads/` and verifies its SHA-256.
     * Call on a background thread.
     */
    fun downloadAndVerify(
        context: Context,
        pack: CatalogPack,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): PackDownloadResult {
        if (!pack.downloadUrl.startsWith("https://")) {
            return PackDownloadResult.Error("Insecure download URL rejected")
        }
        val dir = File(context.cacheDir, "pack_downloads").apply { mkdirs() }
        val outFile = File(dir, "${pack.id}.tlpack")
        if (outFile.exists()) outFile.delete()

        return try {
            val conn = openConnection(pack.downloadUrl, accept = "application/octet-stream")
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return PackDownloadResult.Error("Download failed (HTTP $code)")
                }
                val contentLen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    conn.contentLengthLong
                } else {
                    conn.contentLength.toLong()
                }
                val total = if (contentLen > 0L) contentLen else pack.sizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                val buf = ByteArray(16 * 1024)

                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(outFile).use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            downloaded += read
                            if (downloaded > MAX_PACK_DOWNLOAD_BYTES) {
                                outFile.delete()
                                return PackDownloadResult.Error("Pack download exceeds maximum allowed size")
                            }
                            output.write(buf, 0, read)
                            digest.update(buf, 0, read)
                            onProgress(downloaded, total)
                        }
                    }
                }

                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (pack.sha256.length == 64) {
                    if (!pack.sha256.equals(actualSha, ignoreCase = true)) {
                        outFile.delete()
                        return PackDownloadResult.Error(
                            "SHA-256 verification failed for ${pack.id}"
                        )
                    }
                    PackDownloadResult.Ready(outFile, shaVerified = true)
                } else {
                    PackDownloadResult.Ready(outFile, shaVerified = false)
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            outFile.delete()
            PackDownloadResult.Error(e.message ?: "Download failed")
        }
    }

    internal fun parseCatalogJson(jsonText: String): List<CatalogPack> {
        val root = JsonLite.parseObject(jsonText)
        val rawPacks = root["packs"] as? List<*>
            ?: throw IllegalArgumentException("Missing 'packs' array in catalog")

        val result = ArrayList<CatalogPack>(rawPacks.size)
        for (item in rawPacks) {
            @Suppress("UNCHECKED_CAST")
            val obj = item as? Map<String, Any?> ?: continue
            val id = (obj["id"] as? String)?.trim() ?: continue
            val downloadUrl = (obj["downloadUrl"] as? String)?.trim() ?: continue
            if (id.isEmpty() || !downloadUrl.startsWith("https://")) continue

            val displayName = (obj["displayName"] as? String)?.takeIf { it.isNotBlank() } ?: id
            val nativeName = (obj["nativeName"] as? String)?.takeIf { it.isNotBlank() } ?: displayName
            val shortCode = (obj["shortCode"] as? String)?.takeIf { it.isNotBlank() }
                ?: id.take(2).uppercase()
            val region = (obj["region"] as? String)?.takeIf { it.isNotBlank() } ?: "Global"
            val engineType = (obj["engineType"] as? String)?.takeIf { it.isNotBlank() } ?: "SIMPLE"
            val minAppVersion = (obj["minAppVersion"] as? String)?.takeIf { it.isNotBlank() } ?: "1.5.0"
            val packVersion = ((obj["packVersion"] as? Number)?.toInt() ?: 1).coerceAtLeast(1)
            val hasDictionary = (obj["hasDictionary"] as? Boolean) ?: false
            val wordCount = ((obj["wordCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0)
            val sizeBytes = ((obj["sizeBytes"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
            val sha256 = (obj["sha256"] as? String)?.trim()?.lowercase() ?: ""

            result.add(
                CatalogPack(
                    id = id,
                    packVersion = packVersion,
                    minAppVersion = minAppVersion,
                    displayName = displayName,
                    nativeName = nativeName,
                    shortCode = shortCode,
                    region = region,
                    engineType = engineType,
                    hasDictionary = hasDictionary,
                    wordCount = wordCount,
                    sizeBytes = sizeBytes,
                    downloadUrl = downloadUrl,
                    sha256 = sha256
                )
            )
        }
        return result
    }

    private fun openConnection(urlStr: String, accept: String): HttpURLConnection {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = READ_TIMEOUT_MS
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("Accept", accept)
        conn.setRequestProperty("User-Agent", "TrueLightKeyboard-Android")
        return conn
    }
}
