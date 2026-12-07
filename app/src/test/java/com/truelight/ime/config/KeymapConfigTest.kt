package com.truelight.ime.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeymapConfigTest {

    @Test
    fun defaultLayersContainCodingAndNumpad() {
        val layers = KeymapCodec.defaultLayers()
        assertEquals(2, layers.size)

        val coding = layers[0]
        assertEquals("coding", coding.id)
        assertEquals("Coding", coding.name)
        assertTrue(coding.enabled)
        assertEquals(4, coding.rows.size)
        assertEquals(10, coding.rows[0].size)
        assertEquals(10, coding.rows[1].size)
        assertEquals(10, coding.rows[2].size)
        assertEquals(7, coding.rows[3].size)
        assertEquals(KeyActionSpec(KeyActionKind.ACTION, "ESC"), coding.rows[0][0].tap)
        assertEquals(KeyActionSpec(KeyActionKind.ACTION, "TAB"), coding.rows[0][1].tap)
        assertEquals(KeyActionSpec(KeyActionKind.TEXT, "\\"), coding.rows[1][9].tap)
        assertEquals(KeyActionSpec(KeyActionKind.TEXT, "\""), coding.rows[2][5].tap)
        assertEquals(KeyActionSpec(KeyActionKind.SWITCH_LAYER, "alpha"), coding.rows[3][0].tap)

        val numpad = layers[1]
        assertEquals("numpad", numpad.id)
        assertEquals("Numpad", numpad.name)
        assertTrue(numpad.enabled)
        assertEquals(4, numpad.rows.size)
        assertEquals(6, numpad.rows[0].size)
        assertEquals(6, numpad.rows[1].size)
        assertEquals(6, numpad.rows[2].size)
        assertEquals(6, numpad.rows[3].size)
        assertEquals("7", numpad.rows[0][0].label)
        assertEquals("00", numpad.rows[3][2].label)
        assertEquals(KeyActionSpec(KeyActionKind.ACTION, "ENTER"), numpad.rows[3][5].tap)
    }

    @Test
    fun builtinActionsIncludeAllRequiredEntries() {
        val keys = KeymapCodec.BUILTIN_ACTIONS.map { it.first }.toSet()
        val expected = setOf(
            "TAB", "ESC", "UNDO", "REDO", "COPY", "PASTE", "CUT", "SELECT_ALL",
            "CURSOR_LEFT", "CURSOR_RIGHT", "CURSOR_UP", "CURSOR_DOWN", "HOME", "END",
            "SHIFT", "DELETE", "ENTER", "SPACE", "EMOJI", "CLIPBOARD", "HIDE_KB", "LANG_SWITCH"
        )
        assertTrue(keys.containsAll(expected))
    }

    @Test
    fun overridesRoundTripWithFlickDoubleTapWeightAndSpecialChars() {
        val original = listOf(
            KeyOverrideSpec(
                token = "a",
                label = "@\"",
                tap = KeyActionSpec(KeyActionKind.TEXT, "a\\b\"c\n\t"),
                longPress = KeyActionSpec(KeyActionKind.ACTION, "SELECT_ALL"),
                flickUp = KeyActionSpec(KeyActionKind.TEXT, "=>"),
                flickDown = KeyActionSpec(KeyActionKind.ACTION, "UNDO"),
                flickLeft = KeyActionSpec(KeyActionKind.ACTION, "CURSOR_LEFT"),
                flickRight = KeyActionSpec(KeyActionKind.SWITCH_LAYER, "coding"),
                doubleTap = KeyActionSpec(KeyActionKind.TEXT, "ā"),
                weight = 1.5f
            ),
            KeyOverrideSpec(
                token = "sym",
                longPress = KeyActionSpec(KeyActionKind.SWITCH_LAYER, "numpad")
            )
        )

        val json = KeymapCodec.serializeOverrides(original)
        val parsed = KeymapCodec.parseOverrides(json)
        assertEquals(original, parsed)
    }

    @Test
    fun layersRoundTripPreservesAllFieldsAndSpecialChars() {
        val defaultJson = KeymapCodec.defaultLayersJson()
        val reparsedDefaults = KeymapCodec.parseLayers(defaultJson)
        assertEquals(KeymapCodec.defaultLayers(), reparsedDefaults)

        val custom = listOf(
            CustomLayerSpec(
                id = "dev_1",
                name = "Dev \"Pro\" \\ 1",
                enabled = false,
                rows = listOf(
                    listOf(
                        CustomLayerKeySpec(
                            id = "r0_c0",
                            label = "Fn",
                            tap = KeyActionSpec(KeyActionKind.TEXT, "->"),
                            longPress = KeyActionSpec(KeyActionKind.ACTION, "COPY"),
                            flickUp = KeyActionSpec(KeyActionKind.TEXT, "\"quoted\""),
                            flickDown = KeyActionSpec(KeyActionKind.TEXT, "\\path\\"),
                            flickLeft = KeyActionSpec(KeyActionKind.ACTION, "HOME"),
                            flickRight = KeyActionSpec(KeyActionKind.ACTION, "END"),
                            doubleTap = KeyActionSpec(KeyActionKind.SWITCH_LAYER, "alpha"),
                            weight = 2.25f
                        )
                    )
                )
            )
        )

        val json = KeymapCodec.serializeLayers(custom)
        val parsed = KeymapCodec.parseLayers(json)
        assertEquals(custom, parsed)
        assertFalse(parsed[0].enabled)
    }

    @Test
    fun malformedJsonResilience() {
        assertTrue(KeymapCodec.parseOverrides("").isEmpty())
        assertTrue(KeymapCodec.parseOverrides("   ").isEmpty())
        assertTrue(KeymapCodec.parseOverrides("{not an array}").isEmpty())
        assertTrue(KeymapCodec.parseOverrides("[{\"token\":\"a\",\"w\":99.0}]").first().weight == KeymapCodec.MAX_KEY_WEIGHT)
        assertTrue(KeymapCodec.parseOverrides("[{\"token\":\"a\",\"w\":0.01}]").first().weight == KeymapCodec.MIN_KEY_WEIGHT)
        assertTrue(KeymapCodec.parseOverrides("[{\"token\":123},\"bad\",{\"token\":\"q\"}]").size == 1)
        assertNull(KeymapCodec.parseOverrides("[{\"token\":\"q\"}]").first().tap)
        assertTrue(KeymapCodec.parseOverrides("[{\"token\":\"a\",\"tap\":{\"k\":1,\"v\":\"unterminated").isEmpty())

        // parseLayers falls back to defaultLayers() on blank or broken JSON, and honors explicit "[]"
        assertEquals(KeymapCodec.defaultLayers(), KeymapCodec.parseLayers(""))
        assertEquals(KeymapCodec.defaultLayers(), KeymapCodec.parseLayers("   "))
        assertEquals(KeymapCodec.defaultLayers(), KeymapCodec.parseLayers("{broken json"))
        assertEquals(KeymapCodec.defaultLayers(), KeymapCodec.parseLayers("[{\"id\":\"x\",\"rows\":\"bad"))
        assertTrue(KeymapCodec.parseLayers("[]").isEmpty())
    }
}
