package com.truelight.ime.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CssThemeParserTest {

    @Test
    fun testDefaultCssTemplateParsesAllProperties() {
        val overrides = CssThemeParser.parse(CssThemeParser.DEFAULT_CSS_TEMPLATE)

        assertEquals(0xFF111318.toInt(), overrides.bg)
        assertEquals(0xFF0D0F14.toInt(), overrides.stripBg)
        assertEquals(0xFF1C1F26.toInt(), overrides.keyBg)
        assertEquals(0xFF272B35.toInt(), overrides.keySpecialBg)
        assertEquals(0xFF3A4152.toInt(), overrides.keyPressedBg)
        assertEquals(0xFF2F3442.toInt(), overrides.keyBorder)
        assertEquals(1f, overrides.keyBorderWidthDp!!, 0.001f)
        assertEquals(5f, overrides.keyRadiusDp!!, 0.001f)
        assertEquals(3f, overrides.keyGapHDp!!, 0.001f)
        assertEquals(4f, overrides.keyGapVDp!!, 0.001f)
        assertEquals(1.5f, overrides.keyShadowDp!!, 0.001f)
        assertEquals(0xFFF4F6FA.toInt(), overrides.textColor)
        assertEquals(0xFF8A91A0.toInt(), overrides.subtextColor)
        assertEquals(0xFF4F8CFF.toInt(), overrides.accent)
        assertEquals(0xFFFFFFFF.toInt(), overrides.textOnAccent)
        assertEquals(20f, overrides.fontSizeSp!!, 0.001f)
    }

    @Test
    fun testHexColorFormatsAndTransparent() {
        val css = """
            keyboard {
              bg: #f0a;
              strip-bg: #8f0a;
              key-bg: #123456;
              key-special-bg: #80ABCDEF;
              key-border: transparent;
            }
        """.trimIndent()

        val overrides = CssThemeParser.parse(css)
        assertEquals(0xFFFF00AA.toInt(), overrides.bg)
        assertEquals(0x88FF00AA.toInt(), overrides.stripBg)
        assertEquals(0xFF123456.toInt(), overrides.keyBg)
        assertEquals(0x80ABCDEF.toInt(), overrides.keySpecialBg)
        assertEquals(0x00000000, overrides.keyBorder)
    }

    @Test
    fun testUnitsDpSpPxAndAliases() {
        val css = """
            :root {
              --background: #010203;
              --key-border-width: 0.5dp;
              key-radius: 8px;
              key-gap-h: 2.5dip;
              key-gap-v: 0;
              key-shadow: 2.25dp;
              font-size: 18.5sp;
            }
        """.trimIndent()

        val overrides = CssThemeParser.parse(css)
        assertEquals(0xFF010203.toInt(), overrides.bg)
        assertEquals(0.5f, overrides.keyBorderWidthDp!!, 0.001f)
        assertEquals(8f, overrides.keyRadiusDp!!, 0.001f)
        assertEquals(2.5f, overrides.keyGapHDp!!, 0.001f)
        assertEquals(0f, overrides.keyGapVDp!!, 0.001f)
        assertEquals(2.25f, overrides.keyShadowDp!!, 0.001f)
        assertEquals(18.5f, overrides.fontSizeSp!!, 0.001f)
    }

    @Test
    fun testBlockAndLineComments() {
        val css = """
            /* Top header comment
               bg: #FF0000; */
            keyboard {
              // Line comment should be ignored: accent: #00FF00;
              bg: #102030; // trailing comment
              /* inline comment */ accent: #ABCDEF;
              key-radius: /* mid */ 6dp;
            }
            /* unterminated block comment at EOF
               text-color: #111111;
        """.trimIndent()

        val overrides = CssThemeParser.parse(css)
        assertEquals(0xFF102030.toInt(), overrides.bg)
        assertEquals(0xFFABCDEF.toInt(), overrides.accent)
        assertEquals(6f, overrides.keyRadiusDp!!, 0.001f)
        assertNull(overrides.textColor)
    }

    @Test
    fun testMalformedAndEmptyCssSafety() {
        assertEquals(CssThemeOverrides(), CssThemeParser.parse(""))
        assertEquals(CssThemeOverrides(), CssThemeParser.parse("   \n\t  "))

        val malformed = """
            keyboard {{{
              bg: not-a-color;
              strip-bg: #12345;
              key-bg: #ZZZZZZ;
              key-radius: -4dp;
              font-size: 0sp;
              key-shadow: NaN;
              unknown-prop: 999dp;
              ::::;;;
              accent: #00ff88
            }
        """.trimIndent()

        val overrides = CssThemeParser.parse(malformed)
        assertNull(overrides.bg)
        assertNull(overrides.stripBg)
        assertNull(overrides.keyBg)
        assertNull(overrides.keyRadiusDp)
        assertNull(overrides.fontSizeSp)
        assertNull(overrides.keyShadowDp)
        // Valid declaration without trailing semicolon still parses cleanly
        assertEquals(0xFF00FF88.toInt(), overrides.accent)
    }

    @Test
    fun testRgbAndRgbaColors() {
        val css = """
            keyboard {
              bg: rgb(26, 27, 38);
              key-bg: rgba(255, 128, 0, 0.5);
              key-special-bg: RGBA(16, 32, 64, 50%);
              key-border: rgba(255, 255, 255, 0);
              accent: rgba(0, 200, 100, 100%);
              strip-bg: rgb(300, 0, 0);
              popup-bg: rgba(10, 20, 30, 1.5);
            }
        """.trimIndent()

        val result = CssThemeParser.parseWithDiagnostics(css)
        val overrides = result.overrides
        assertEquals(0xFF1A1B26.toInt(), overrides.bg)
        assertEquals(0x80FF8000.toInt(), overrides.keyBg)
        assertEquals(0x80102040.toInt(), overrides.keySpecialBg)
        assertEquals(0x00FFFFFF, overrides.keyBorder)
        assertEquals(0xFF00C864.toInt(), overrides.accent)
        assertNull(overrides.stripBg)
        assertNull(overrides.popupBg)
        assertEquals(5, result.appliedCount)
        assertEquals(2, result.warnings.size)
    }

    @Test
    fun testLinearGradientParsing() {
        val cssWithAngle = """
            keyboard {
              bg: linear-gradient(135deg, #1A1B26, #24283B);
            }
        """.trimIndent()
        val grad1 = CssThemeParser.parse(cssWithAngle).bgGradient
        assertNotNull(grad1)
        assertEquals(135f, grad1!!.angleDeg, 0.001f)
        assertEquals(0xFF1A1B26.toInt(), grad1.startColor)
        assertEquals(0xFF24283B.toInt(), grad1.endColor)

        val cssDefaultAngle = """
            keyboard {
              bg-gradient: linear-gradient(rgb(10, 20, 30), rgba(40, 50, 60, 50%));
            }
        """.trimIndent()
        val grad2 = CssThemeParser.parse(cssDefaultAngle).bgGradient
        assertNotNull(grad2)
        assertEquals(180f, grad2!!.angleDeg, 0.001f)
        assertEquals(0xFF0A141E.toInt(), grad2.startColor)
        assertEquals(0x8028323C.toInt(), grad2.endColor)
    }

    @Test
    fun testExtendedPropertiesOpacityAndTypography() {
        val css = """
            keyboard {
              strip-divider: #303446;
              space-bg: #232634;
              popup-bg: #414559;
              popup-text-color: #C6D0F5;
              key-shadow-color: rgba(0, 0, 0, 0.4);
              key-opacity: 85%;
              font-weight: medium;
              font-family: mono;
            }
        """.trimIndent()

        val result = CssThemeParser.parseWithDiagnostics(css)
        assertEquals(8, result.appliedCount)
        assertTrue(result.warnings.isEmpty())

        val o = result.overrides
        assertEquals(0xFF303446.toInt(), o.stripDivider)
        assertEquals(0xFF232634.toInt(), o.spaceBg)
        assertEquals(0xFF414559.toInt(), o.popupBg)
        assertEquals(0xFFC6D0F5.toInt(), o.popupTextColor)
        assertEquals(0x66000000, o.keyShadowColor)
        assertEquals(0.85f, o.keyOpacity!!, 0.001f)
        assertEquals("medium", o.fontWeight)
        assertEquals("mono", o.fontFamily)

        // Float opacity & bounds checks
        val opacityFloat = CssThemeParser.parse("keyboard { key-opacity: 0.25; font-weight: BOLD; font-family: Serif; }")
        assertEquals(0.25f, opacityFloat.keyOpacity!!, 0.001f)
        assertEquals("bold", opacityFloat.fontWeight)
        assertEquals("serif", opacityFloat.fontFamily)

        val invalidOpacity = CssThemeParser.parseWithDiagnostics("keyboard { key-opacity: 0.1; font-weight: heavy; font-family: comic; }")
        assertNull(invalidOpacity.overrides.keyOpacity)
        assertNull(invalidOpacity.overrides.fontWeight)
        assertNull(invalidOpacity.overrides.fontFamily)
        assertEquals(3, invalidOpacity.warnings.size)
    }

    @Test
    fun testParseWithDiagnosticsLineNumbers() {
        val css = """
            /* Line 1 comment
               Line 2 comment */
            keyboard {
              bg: #112233;
              // Line 5 comment
              bad-prop: #FFFFFF;
              key-opacity: 10%;
              accent: nope;
            }
        """.trimIndent()

        val result = CssThemeParser.parseWithDiagnostics(css)
        assertEquals(1, result.appliedCount)
        assertEquals(3, result.warnings.size)

        assertEquals(6, result.warnings[0].line)
        assertEquals("bad-prop", result.warnings[0].property)

        assertEquals(7, result.warnings[1].line)
        assertEquals("key-opacity", result.warnings[1].property)

        assertEquals(8, result.warnings[2].line)
        assertEquals("accent", result.warnings[2].property)
    }

    @Test
    fun testSerializeAndParseRoundTrip() {
        assertEquals("#1A2B3C", CssThemeParser.formatHexColor(0xFF1A2B3C.toInt()))
        assertEquals("#FF1A2B3C", CssThemeParser.formatHexColor(0xFF1A2B3C.toInt(), includeAlphaIfOpaque = true))
        assertEquals("#801A2B3C", CssThemeParser.formatHexColor(0x801A2B3C.toInt()))

        val original = CssThemeOverrides(
            bg = 0xFF1A1B26.toInt(),
            bgGradient = CssGradient(135f, 0xFF1A1B26.toInt(), 0xFF24283B.toInt()),
            stripBg = 0xFF16161E.toInt(),
            stripDivider = 0xFF292E42.toInt(),
            keyBg = 0xFF24283B.toInt(),
            keySpecialBg = 0xFF2F3549.toInt(),
            keyPressedBg = 0xFF3B4261.toInt(),
            spaceBg = 0xFF1F2335.toInt(),
            popupBg = 0xFF414868.toInt(),
            popupTextColor = 0xFFC0CAF5.toInt(),
            keyBorder = 0x40FFFFFF,
            keyBorderWidthDp = 1.5f,
            keyRadiusDp = 8f,
            keyGapHDp = 3f,
            keyGapVDp = 4.5f,
            keyShadowDp = 2f,
            keyShadowColor = 0x55000000,
            keyOpacity = 0.9f,
            textColor = 0xFFC0CAF5.toInt(),
            subtextColor = 0xFF565F89.toInt(),
            accent = 0xFF7AA2F7.toInt(),
            textOnAccent = 0xFF1A1B26.toInt(),
            fontSizeSp = 19.5f,
            fontWeight = "bold",
            fontFamily = "mono"
        )

        val css = CssThemeParser.serialize(original)
        val result = CssThemeParser.parseWithDiagnostics(css)

        assertTrue(result.warnings.isEmpty())
        assertEquals(25, result.appliedCount)
        assertEquals(original, result.overrides)
    }
}
