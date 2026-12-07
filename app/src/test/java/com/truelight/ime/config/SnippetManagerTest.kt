package com.truelight.ime.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SnippetManagerTest {

    private fun localTimestamp(year: Int, month1Based: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month1Based - 1)
        cal.set(Calendar.DAY_OF_MONTH, day)
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, second)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    @Test
    fun parseAndSerializeRoundTrip() {
        val original = listOf(
            SnippetEntry(";date", "{{date:dd/MM/yyyy}}"),
            SnippetEntry(";sig", "Best regards,\n\"True Light\" \\ Team"),
            SnippetEntry(";vi", "Xin chào {{cursor}}!")
        )
        val json = SnippetManager.serialize(original)
        val parsed = SnippetManager.parse(json)
        assertEquals(original, parsed)
    }

    @Test
    fun parseDefaultSnippetsJson() {
        val parsed = SnippetManager.parse(KeyboardPrefs.DEFAULT_SNIPPETS_JSON)
        assertEquals(3, parsed.size)
        assertEquals(";date", parsed[0].trigger)
        assertEquals("{{date:dd/MM/yyyy}}", parsed[0].expansion)
        assertEquals(";time", parsed[1].trigger)
        assertEquals("{{time:HH:mm}}", parsed[1].expansion)
        assertEquals(";clip", parsed[2].trigger)
        assertEquals("{{clip}}", parsed[2].expansion)
    }

    @Test
    fun expandDateDefaultAndCustomPattern() {
        val ts = localTimestamp(2026, 12, 7, 9, 5)
        val map = mapOf(
            ";iso" to "{{date}}",
            ";vn" to "{{date:dd/MM/yyyy}}"
        )
        val iso = SnippetManager.expand(";iso", map, nowMs = ts)
        assertNotNull(iso)
        assertEquals("2026-12-07", iso!!.text)
        assertEquals(0, iso.cursorBackOffset)

        val vn = SnippetManager.expand(";vn", map, nowMs = ts)
        assertNotNull(vn)
        assertEquals("07/12/2026", vn!!.text)
        assertEquals(0, vn.cursorBackOffset)
    }

    @Test
    fun expandTimeDefaultAndCustomPattern() {
        val ts = localTimestamp(2026, 12, 7, 14, 35, 9)
        val map = mapOf(
            ";t" to "{{time}}",
            ";ts" to "{{time:HH:mm:ss}}"
        )
        val t = SnippetManager.expand(";t", map, nowMs = ts)
        assertEquals("14:35", t?.text)
        assertEquals(0, t?.cursorBackOffset)

        val full = SnippetManager.expand(";ts", map, nowMs = ts)
        assertEquals("14:35:09", full?.text)
    }

    @Test
    fun expandClipPlaceholder() {
        val map = mapOf(";clip" to "Link: {{clip}}")
        val withClip = SnippetManager.expand(";clip", map, clipboardLatest = "https://example.com")
        assertEquals("Link: https://example.com", withClip?.text)
        assertEquals(0, withClip?.cursorBackOffset)

        val emptyClip = SnippetManager.expand(";clip", map, clipboardLatest = null)
        assertEquals("Link: ", emptyClip?.text)
    }

    @Test
    fun expandCursorOffsetCalculation() {
        val ts = localTimestamp(2026, 12, 7, 8, 0)
        val map = mapOf(
            ";tag" to "<div>{{cursor}}</div>",
            ";combo" to "Hi {{cursor}} ({{date}})"
        )
        val tag = SnippetManager.expand(";tag", map, nowMs = ts)
        assertNotNull(tag)
        assertEquals("<div></div>", tag!!.text)
        assertEquals(6, tag.cursorBackOffset) // "</div>".length == 6

        val combo = SnippetManager.expand(";combo", map, nowMs = ts)
        assertNotNull(combo)
        assertEquals("Hi  (2026-12-07)", combo!!.text)
        assertEquals(13, combo.cursorBackOffset) // " (2026-12-07)".length == 13
    }

    @Test
    fun invalidDateFormatPatternDoesNotThrow() {
        val ts = localTimestamp(2026, 12, 7, 10, 20)
        val map = mapOf(";bad" to "{{date:INVALID_PATTERN_XYZ}}")
        val expanded = SnippetManager.expand(";bad", map, nowMs = ts)
        assertNotNull(expanded)
        assertEquals("2026-12-07", expanded!!.text)
    }

    @Test
    fun malformedJsonResilience() {
        assertTrue(SnippetManager.parse("").isEmpty())
        assertTrue(SnippetManager.parse("   ").isEmpty())
        assertTrue(SnippetManager.parse("not json").isEmpty())
        assertTrue(SnippetManager.parse("{}").isEmpty())
        assertTrue(SnippetManager.parse("""[{"t":";a","v":"ok"""").isEmpty())
        assertTrue(SnippetManager.parse("""[{"t":"","v":"empty trigger"}]""").isEmpty())
    }

    @Test
    fun unknownTriggerReturnsNull() {
        val map = mapOf(";date" to "{{date}}")
        assertNull(SnippetManager.expand("hello", map))
    }
}
