package com.truelight.ime.lang

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class LanguagePackManagerTest {

    private fun resolvePacksDir(): File {
        val direct = File("packs")
        if (direct.isDirectory) return direct
        val parent = File("../packs")
        if (parent.isDirectory) return parent
        throw IllegalStateException("Cannot locate packs/ directory from ${File(".").absolutePath}")
    }

    private fun buildZipBytes(entries: List<Pair<String, ByteArray>>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, data) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun minimalValidPackJson(
        id: String = "test_pack",
        packVersion: Int = 1,
        extra: String = ""
    ): String {
        return """
            {
              "id": "$id",
              "packVersion": $packVersion,
              "dictKey": "tp",
              "shortCode": "TP",
              "displayName": "Test Pack",
              "nativeName": "Test Native",
              "spaceLabel": "Space",
              "engineType": "SIMPLE",
              "rows": [
                ["q","w","e","r"],
                ["a","s","d","f"],
                ["z","x","c","v"]
              ]
              $extra
            }
        """.trimIndent()
    }

    @Test
    fun testParsePackJsonValidAndWithOptionalFields() {
        val json = minimalValidPackJson(
            id = "ar_test",
            packVersion = 2,
            extra = """
                ,
                "rtl": true,
                "shiftedRows": [
                  ["Q","W","E","R"],
                  ["A","S","D","F"],
                  ["Z","X","C","V"]
                ],
                "subLabels": [
                  ["1","2","3","4"],
                  ["@","#"],
                  ["!","?"]
                ],
                "accentPopupMap": {
                  "a": ["á", "à"]
                }
            """.trimIndent()
        )
        val spec = LanguagePackManager.parsePackJson(json)
        assertEquals("ar_test", spec.id)
        assertEquals("tp", spec.dictKey)
        assertEquals("TP", spec.shortCode)
        assertEquals("Test Pack", spec.displayName)
        assertEquals("Test Native", spec.nativeName)
        assertEquals(EngineType.SIMPLE, spec.engineType)
        assertTrue(spec.isDownloadedPack)
        assertEquals(2, spec.packVersion)
        assertTrue(spec.isRtl)
        assertNotNull(spec.shiftedRows)
        assertEquals("Q", spec.shiftedRows!![0][0])
        assertEquals("á", spec.accentPopupMap['a']!![0])
    }

    @Test
    fun testParsePackJsonRejectsBuiltinIdInvalidIdAndMismatchedRows() {
        // Built-in ID conflict
        try {
            LanguagePackManager.parsePackJson(minimalValidPackJson(id = "en_us"))
            fail("Expected built-in id rejection")
        } catch (_: IllegalArgumentException) {
        }

        // Invalid characters in ID
        try {
            LanguagePackManager.parsePackJson(minimalValidPackJson(id = "../bad"))
            fail("Expected invalid id rejection")
        } catch (_: IllegalArgumentException) {
        }

        // Wrong row count (2 rows instead of 3)
        val badRows = """
            {
              "id": "bad_rows",
              "dictKey": "br",
              "shortCode": "BR",
              "displayName": "Bad Rows",
              "engineType": "SIMPLE",
              "rows": [["q","w","e","r"], ["a","s","d","f"]]
            }
        """.trimIndent()
        try {
            LanguagePackManager.parsePackJson(badRows)
            fail("Expected 2-row rejection")
        } catch (_: IllegalArgumentException) {
        }

        // ShiftedRows length mismatch
        val badShift = minimalValidPackJson(
            id = "bad_shift",
            extra = """
                ,
                "shiftedRows": [
                  ["Q","W","E"],
                  ["A","S","D","F"],
                  ["Z","X","C","V"]
                ]
            """.trimIndent()
        )
        try {
            LanguagePackManager.parsePackJson(badShift)
            fail("Expected shiftedRows length mismatch rejection")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun testInstallFromStreamValidPackAndDictAndAtomicReplace() {
        val tempRoot = Files.createTempDirectory("tl_pack_test_").toFile()
        try {
            val zipV1 = buildZipBytes(
                listOf(
                    "pack.json" to minimalValidPackJson(id = "sample_pack", packVersion = 1).toByteArray(Charsets.UTF_8),
                    "dict.txt" to "ciao\namico\n".toByteArray(Charsets.UTF_8)
                )
            )
            val specV1 = LanguagePackManager.installFromStream(tempRoot, ByteArrayInputStream(zipV1))
            assertEquals("sample_pack", specV1.id)
            assertEquals(1, specV1.packVersion)
            assertTrue(File(File(tempRoot, "sample_pack"), "pack.json").isFile)
            assertTrue(File(File(tempRoot, "sample_pack"), "dict.txt").isFile)

            // Replace atomically with v2
            val zipV2 = buildZipBytes(
                listOf(
                    "pack.json" to minimalValidPackJson(id = "sample_pack", packVersion = 2).toByteArray(Charsets.UTF_8)
                )
            )
            val specV2 = LanguagePackManager.installFromStream(tempRoot, ByteArrayInputStream(zipV2))
            assertEquals(2, specV2.packVersion)
            assertFalse(File(File(tempRoot, "sample_pack"), "dict.txt").exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun testSecurityRejectsZipSlipAndForbiddenEntries() {
        val tempRoot = Files.createTempDirectory("tl_pack_sec_").toFile()
        try {
            // 1. Zip-Slip ../evil.txt
            val zipSlip = buildZipBytes(
                listOf(
                    "pack.json" to minimalValidPackJson().toByteArray(Charsets.UTF_8),
                    "../evil.txt" to "pwned".toByteArray(Charsets.UTF_8)
                )
            )
            try {
                LanguagePackManager.installFromStream(tempRoot, ByteArrayInputStream(zipSlip))
                fail("Expected Zip-Slip rejection")
            } catch (_: IllegalArgumentException) {
            }
            assertFalse(File(tempRoot.parentFile, "evil.txt").exists())

            // 2. Forbidden native library .so
            val zipSo = buildZipBytes(
                listOf(
                    "pack.json" to minimalValidPackJson().toByteArray(Charsets.UTF_8),
                    "libevil.so" to byteArrayOf(0x7f, 0x45, 0x4c, 0x46)
                )
            )
            try {
                LanguagePackManager.installFromStream(tempRoot, ByteArrayInputStream(zipSo))
                fail("Expected .so rejection")
            } catch (_: IllegalArgumentException) {
            }

            // 3. Forbidden .dex
            val zipDex = buildZipBytes(
                listOf(
                    "pack.json" to minimalValidPackJson().toByteArray(Charsets.UTF_8),
                    "classes.dex" to byteArrayOf(1, 2, 3, 4)
                )
            )
            try {
                LanguagePackManager.installFromStream(tempRoot, ByteArrayInputStream(zipDex))
                fail("Expected .dex rejection")
            } catch (_: IllegalArgumentException) {
            }

            // 4. Missing pack.json
            val noJson = buildZipBytes(
                listOf("dict.txt" to "hello\n".toByteArray(Charsets.UTF_8))
            )
            try {
                LanguagePackManager.installFromStream(tempRoot, ByteArrayInputStream(noJson))
                fail("Expected missing pack.json rejection")
            } catch (_: IllegalArgumentException) {
            }
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun testAllTenStarterPacksInstallAndMatchCatalogSha256() {
        val packsDir = resolvePacksDir()
        val catalogFile = File(packsDir, "catalog.json")
        assertTrue("catalog.json must exist", catalogFile.isFile)

        val catalogPacks = LanguagePackManagerTestHelper.parseCatalog(catalogFile.readText(Charsets.UTF_8))
        assertEquals(10, catalogPacks.size)

        val tempRoot = Files.createTempDirectory("tl_all_packs_").toFile()
        try {
            for (entry in catalogPacks) {
                val tlpack = File(packsDir, "${entry.id}.tlpack")
                assertTrue("${tlpack.name} must exist", tlpack.isFile)
                assertEquals("Size mismatch for ${entry.id}", entry.sizeBytes, tlpack.length())

                val actualSha = sha256Hex(tlpack)
                assertEquals("SHA-256 mismatch for ${entry.id}", entry.sha256, actualSha)

                val spec = FileInputStream(tlpack).use { fis ->
                    LanguagePackManager.installFromStream(tempRoot, fis)
                }
                assertEquals(entry.id, spec.id)
                assertEquals(entry.displayName, spec.displayName)
                assertEquals(entry.shortCode, spec.shortCode)
                assertTrue(spec.isDownloadedPack)
                assertEquals(3, spec.rows.size)
                for (r in 0..2) {
                    assertTrue(spec.rows[r].size in 4..14)
                    spec.shiftedRows?.let { shifted ->
                        assertEquals(spec.rows[r].size, shifted[r].size)
                    }
                }
                if (entry.hasDictionary) {
                    val dictFile = File(File(tempRoot, entry.id), "dict.txt")
                    assertTrue("Expected dict.txt for ${entry.id}", dictFile.isFile && dictFile.length() > 0)
                }
            }
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    private fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(8192)
        FileInputStream(file).use { fis ->
            while (true) {
                val r = fis.read(buf)
                if (r <= 0) break
                md.update(buf, 0, r)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private object LanguagePackManagerTestHelper {
        data class Entry(
            val id: String,
            val displayName: String,
            val shortCode: String,
            val hasDictionary: Boolean,
            val sizeBytes: Long,
            val sha256: String
        )

        fun parseCatalog(jsonText: String): List<Entry> {
            val root = JsonLite.parseObject(jsonText)
            val list = root["packs"] as List<*>
            return list.map { raw ->
                @Suppress("UNCHECKED_CAST")
                val m = raw as Map<String, Any?>
                Entry(
                    id = m["id"] as String,
                    displayName = m["displayName"] as String,
                    shortCode = m["shortCode"] as String,
                    hasDictionary = m["hasDictionary"] as Boolean,
                    sizeBytes = (m["sizeBytes"] as Number).toLong(),
                    sha256 = m["sha256"] as String
                )
            }
        }
    }
}
