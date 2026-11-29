package com.truelight.ime.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LanguagePackDownloaderTest {

    private fun resolveCatalogFile(): File {
        val direct = File("packs/catalog.json")
        if (direct.isFile) return direct
        val parent = File("../packs/catalog.json")
        if (parent.isFile) return parent
        throw IllegalStateException("Cannot locate packs/catalog.json from ${File(".").absolutePath}")
    }

    @Test
    fun testParseCatalogJsonAndRejectsInsecureUrls() {
        val sampleJson = """
            {
              "catalogVersion": 1,
              "updatedAt": "2026-11-29",
              "packs": [
                {
                  "id": "it_qwerty",
                  "packVersion": 1,
                  "minAppVersion": "1.5.0",
                  "displayName": "Italian",
                  "nativeName": "Italiano",
                  "shortCode": "IT",
                  "region": "Europe",
                  "engineType": "SIMPLE",
                  "hasDictionary": true,
                  "wordCount": 370,
                  "sizeBytes": 1888,
                  "downloadUrl": "https://raw.githubusercontent.com/Charonart/True-Light-Keyboard/main/packs/it_qwerty.tlpack",
                  "sha256": "${"a".repeat(64)}"
                },
                {
                  "id": "evil_http",
                  "downloadUrl": "http://example.com/evil.tlpack",
                  "sha256": "${"b".repeat(64)}"
                }
              ]
            }
        """.trimIndent()

        val packs = LanguagePackDownloader.parseCatalogJson(sampleJson)
        assertEquals(1, packs.size)
        val it = packs[0]
        assertEquals("it_qwerty", it.id)
        assertEquals("Italian", it.displayName)
        assertEquals("Italiano", it.nativeName)
        assertEquals("IT", it.shortCode)
        assertEquals("Europe", it.region)
        assertTrue(it.hasDictionary)
        assertEquals(370, it.wordCount)
        assertEquals(1888L, it.sizeBytes)
        assertEquals("a".repeat(64), it.sha256)
    }

    @Test
    fun testFallbackCatalogMatchesRepoCatalogJson() {
        assertTrue(LanguagePackDownloader.BUILTIN_FALLBACK_AVAILABLE)
        val catalogFile = resolveCatalogFile()
        val parsed = LanguagePackDownloader.parseCatalogJson(catalogFile.readText(Charsets.UTF_8))
        val fallback = LanguagePackDownloader.FALLBACK_CATALOG

        assertEquals(10, parsed.size)
        assertEquals(parsed.size, fallback.size)

        for (i in parsed.indices) {
            val expected = parsed[i]
            val actual = fallback[i]
            assertEquals("ID mismatch at index $i", expected.id, actual.id)
            assertEquals("Version mismatch for ${expected.id}", expected.packVersion, actual.packVersion)
            assertEquals("WordCount mismatch for ${expected.id}", expected.wordCount, actual.wordCount)
            assertEquals("Size mismatch for ${expected.id}", expected.sizeBytes, actual.sizeBytes)
            assertEquals("SHA-256 mismatch for ${expected.id}", expected.sha256, actual.sha256)
            assertEquals("URL mismatch for ${expected.id}", expected.downloadUrl, actual.downloadUrl)
        }
    }
}
