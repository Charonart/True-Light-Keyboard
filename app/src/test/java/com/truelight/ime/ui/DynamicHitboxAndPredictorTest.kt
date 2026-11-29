package com.truelight.ime.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicHitboxAndPredictorTest {

    @Test
    fun testEmptyAndNonLatinReturnZeroMask() {
        assertEquals(0, NextKeyPredictor.computeNextLetterMask("", isVietnamese = false))
        assertEquals(0, NextKeyPredictor.computeNextLetterMask("", isVietnamese = true))
        assertEquals(0, NextKeyPredictor.computeNextLetterMask("привет", isVietnamese = false))
        assertEquals(0, NextKeyPredictor.computeNextLetterMask("한글", isVietnamese = false))
    }

    @Test
    fun testVietnameseOnsetAndVowelPredictionMasks() {
        // After 'q' in Vietnamese -> strictly 'u'
        val qMask = NextKeyPredictor.computeNextLetterMask("q", isVietnamese = true)
        assertEquals(1 shl ('u' - 'a'), qMask)
        assertTrue(NextKeyPredictor.isLetterBitSet(qMask, 'u'))
        assertTrue(NextKeyPredictor.isLetterBitSet(qMask, 'U'))
        assertFalse(NextKeyPredictor.isLetterBitSet(qMask, 'i'))
        assertFalse(NextKeyPredictor.isLetterBitSet(qMask, 'a'))

        // After consonant 't' (no vowel yet) -> 'h', 'r', vowels, and 'w'
        val tMask = NextKeyPredictor.computeNextLetterMask("t", isVietnamese = true)
        assertTrue(NextKeyPredictor.isLetterBitSet(tMask, 'h'))
        assertTrue(NextKeyPredictor.isLetterBitSet(tMask, 'r'))
        assertTrue(NextKeyPredictor.isLetterBitSet(tMask, 'o'))
        assertTrue(NextKeyPredictor.isLetterBitSet(tMask, 'w'))
        assertFalse(NextKeyPredictor.isLetterBitSet(tMask, 'z'))

        // After vowel ("ba") -> Telex tones (s,f,r,x,j), modifiers (w,a,e,o,d), glides (i,o,u,y), codas (c,m,n,g,h,p,t)
        val vowelMask = NextKeyPredictor.computeNextLetterMask("ba", isVietnamese = true)
        for (expected in "sfrxjwaeodiouycmnghpt") {
            assertTrue(
                "Expected '$expected' bit set after Vietnamese vowel",
                NextKeyPredictor.isLetterBitSet(vowelMask, expected)
            )
        }
        // Invalid post-vowel keys must remain unboosted
        for (unexpected in "bklqvz") {
            assertFalse(
                "Expected '$unexpected' bit NOT set after Vietnamese vowel",
                NextKeyPredictor.isLetterBitSet(vowelMask, unexpected)
            )
        }
    }

    @Test
    fun testEnglishBigramMasks() {
        // English 'q' -> 'u'
        val enQMask = NextKeyPredictor.computeNextLetterMask("q", isVietnamese = false)
        assertEquals(1 shl ('u' - 'a'), enQMask)

        // English "th" (ends in 'h') -> common followers 'e', 'a', 'i', 'o'
        val enThMask = NextKeyPredictor.computeNextLetterMask("th", isVietnamese = false)
        assertTrue(NextKeyPredictor.isLetterBitSet(enThMask, 'e'))
        assertTrue(NextKeyPredictor.isLetterBitSet(enThMask, 'a'))
        assertTrue(NextKeyPredictor.isLetterBitSet(enThMask, 'i'))
        assertTrue(NextKeyPredictor.isLetterBitSet(enThMask, 'o'))
        assertFalse(NextKeyPredictor.isLetterBitSet(enThMask, 'q'))
        assertFalse(NextKeyPredictor.isLetterBitSet(enThMask, 'z'))
    }

    @Test
    fun testCoreSafetyZoneAndWeightedRimResolution() {
        // Adjacent Row-0 keys: 'u' at [600, 10, 700, 120], 'i' at [706, 10, 806, 120]
        val uLeft = 600f
        val uRight = 700f
        val iLeft = 706f
        val iRight = 806f
        val top = 10f
        val bottom = 120f
        val midY = 65f

        // 1. Direct center/core tap on unpredicted 'i' (x = 730) MUST stay inside 'i' core
        assertTrue(NextKeyPredictor.isInsideCore(730f, midY, iLeft, top, iRight, bottom))
        assertFalse(NextKeyPredictor.isInsideCore(730f, midY, uLeft, top, uRight, bottom))

        // 2. Outer left rim tap on 'i' (x = 708, 2px inside 'i' visual edge) is outside both cores
        assertFalse(NextKeyPredictor.isInsideCore(708f, midY, iLeft, top, iRight, bottom))
        assertFalse(NextKeyPredictor.isInsideCore(708f, midY, uLeft, top, uRight, bottom))

        // When 'u' is predicted (e.g. after 'q'), weighted distance favors 'u' on the shared rim
        val uWeighted = NextKeyPredictor.computeWeightedNeighborhoodDistSq(
            708f, midY, uLeft, top, uRight, bottom, isPredicted = true
        )
        val iUnweighted = NextKeyPredictor.computeWeightedNeighborhoodDistSq(
            708f, midY, iLeft, top, iRight, bottom, isPredicted = false
        )
        assertTrue("Expected predicted 'u' to win rim tap over unpredicted 'i'", uWeighted < iUnweighted)

        // When neither is predicted, 'i' wins at x = 708 as expected
        val uUnweighted = NextKeyPredictor.computeWeightedNeighborhoodDistSq(
            708f, midY, uLeft, top, uRight, bottom, isPredicted = false
        )
        assertTrue(iUnweighted < uUnweighted)
    }
}
