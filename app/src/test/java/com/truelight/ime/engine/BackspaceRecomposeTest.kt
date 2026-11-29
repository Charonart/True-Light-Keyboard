package com.truelight.ime.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackspaceRecomposeTest {

    private fun typeChars(engine: InputEngine, chars: String): String {
        var latest = engine.getComposingText()
        for (c in chars) {
            latest = engine.processChar(c).text
        }
        return latest
    }

    @Test
    fun testTelexRecomposeAndApplyModifiersAndTones() {
        val telex = TelexFsmEngine()

        // "duong" + "wfd" -> "đường"
        assertTrue(telex.loadCommittedWord("duong"))
        assertEquals("duong", telex.getComposingText())
        assertEquals("đường", typeChars(telex, "wfd"))

        // "đương" + "f" -> "đường"
        assertTrue(telex.loadCommittedWord("đương"))
        assertEquals("đương", telex.getComposingText())
        assertEquals("đường", typeChars(telex, "f"))

        // "toi" + "o" -> "tôi"
        assertTrue(telex.loadCommittedWord("toi"))
        assertEquals("tôi", typeChars(telex, "o"))

        // Pre-composed circumflex syllable (from typing "vieet" -> "viêt") + "j" -> "việt"
        val precomposedViet = typeChars(telex.apply { reset() }, "vieet")
        assertEquals("viêt", precomposedViet)
        assertTrue(telex.loadCommittedWord(precomposedViet))
        assertEquals("việt", typeChars(telex, "j"))

        // Plain "viet" + "ej" -> "việt"
        assertTrue(telex.loadCommittedWord("viet"))
        assertEquals("việt", typeChars(telex, "ej"))
    }

    @Test
    fun testTelexRecomposeToneChangeStripAndBackspaceEdit() {
        val telex = TelexFsmEngine()

        // Replace existing tone: "việt" + "s" -> "viết"
        assertTrue(telex.loadCommittedWord("việt"))
        assertEquals("viết", typeChars(telex, "s"))

        // Strip existing tone with 'z': "việt" + "z" -> "viêt"
        assertTrue(telex.loadCommittedWord("việt"))
        assertEquals("viêt", typeChars(telex, "z"))

        // Backspace last coda consonant and type new coda: "việt" -> BS -> "việ" + "c" -> "việc"
        assertTrue(telex.loadCommittedWord("việt"))
        assertTrue(telex.handleBackspace())
        assertEquals("việ", telex.getComposingText())
        assertEquals("việc", typeChars(telex, "c"))
    }

    @Test
    fun testTelexRecomposePreservesEnglishLoanwords() {
        val telex = TelexFsmEngine()
        telex.autoRestoreEnabled = true

        assertTrue(telex.loadCommittedWord("keep"))
        assertEquals("keep", telex.getComposingText())

        assertTrue(telex.loadCommittedWord("window"))
        assertEquals("windows", typeChars(telex, "s"))

        assertTrue(telex.loadCommittedWord("book"))
        assertEquals("books", typeChars(telex, "s"))
    }

    @Test
    fun testVniRecomposeAndEdit() {
        val vni = VniFsmEngine()

        // "duong" + "972" -> "đường"
        assertTrue(vni.loadCommittedWord("duong"))
        assertEquals("đường", typeChars(vni, "972"))

        // "đương" + "2" -> "đường"
        assertTrue(vni.loadCommittedWord("đương"))
        assertEquals("đường", typeChars(vni, "2"))

        // "toi" + "6" -> "tôi"
        assertTrue(vni.loadCommittedWord("toi"))
        assertEquals("tôi", typeChars(vni, "6"))

        // "viêt" + "5" -> "việt", and "việt" + "0" -> "viêt"
        assertTrue(vni.loadCommittedWord("viêt"))
        assertEquals("việt", typeChars(vni, "5"))
        assertTrue(vni.loadCommittedWord("việt"))
        assertEquals("viêt", typeChars(vni, "0"))
    }

    @Test
    fun testSimpleWordEngineRecomposeAndValidation() {
        val simple = SimpleWordEngine()

        assertTrue(simple.loadCommittedWord("hell"))
        assertEquals("hello", typeChars(simple, "o"))

        assertTrue(simple.loadCommittedWord("don't"))
        assertEquals("don't", simple.getComposingText())
        assertTrue(simple.handleBackspace())
        assertEquals("don'", simple.getComposingText())

        // Validation guards across engines
        val telex = TelexFsmEngine()
        val vni = VniFsmEngine()
        val hangul = HangulEngine()

        assertFalse(simple.loadCommittedWord(""))
        assertFalse(simple.loadCommittedWord("abc123"))
        assertFalse(simple.loadCommittedWord("hello!"))
        assertFalse(simple.loadCommittedWord("a".repeat(33)))

        assertFalse(telex.loadCommittedWord(""))
        assertFalse(telex.loadCommittedWord("don't"))
        assertFalse(telex.loadCommittedWord("v1"))
        assertFalse(telex.loadCommittedWord("a".repeat(33)))

        assertFalse(vni.loadCommittedWord(""))
        assertFalse(vni.loadCommittedWord("mp3"))
        assertFalse(vni.loadCommittedWord("a".repeat(33)))

        assertFalse(hangul.loadCommittedWord("한글"))
    }
}
