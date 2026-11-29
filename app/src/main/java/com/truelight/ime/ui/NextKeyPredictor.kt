package com.truelight.ime.ui

import com.truelight.ime.engine.VietnameseCharMap

/**
 * Zero-allocation next-letter predictor and dynamic hitbox math helper.
 *
 * Uses a static 104-byte bigram bitmask table (`IntArray(26)`) for Latin scripts plus
 * Vietnamese onset/vowel/Telex phonotactic masks to subtly expand predicted key rims
 * while keeping every key's inner core 100% protected.
 */
object NextKeyPredictor {

    const val CORE_INSET_X_RATIO = 0.14f
    const val CORE_INSET_Y_RATIO = 0.12f
    const val PREDICTED_DIST_SQ_WEIGHT = 0.68f

    private val BIT_D = bit('d')
    private val BIT_G = bit('g')
    private val BIT_H = bit('h')
    private val BIT_R = bit('r')
    private val BIT_U = bit('u')

    private val VN_VOWELS_AND_W_MASK = maskOf("aeiouyw")
    private val VN_AFTER_QU_MASK = maskOf("aeioy")
    private val VN_TELEX_MOD_AND_TONE_MASK = maskOf("sfrxjwaeod")
    private val VN_POST_VOWEL_MASK = maskOf("sfrxjwaeodiouycmnghpt")

    // Static 26-entry Latin bigram bitmask (26 * 4 = 104 bytes total)
    private val BIGRAM_MASKS: IntArray = intArrayOf(
        maskOf("ntrsldicmy"), // a
        maskOf("euloaiyrst"), // b
        maskOf("hoaeiklrtu"), // c
        maskOf("eioasruyl"),  // d
        maskOf("rsndltcaem"), // e
        maskOf("oieaurlty"),  // f
        maskOf("heoiarulsy"), // g
        maskOf("eaioytrul"),  // h
        maskOf("ntscolmedr"), // i
        maskOf("uoeai"),      // j
        maskOf("einasoylru"), // k
        maskOf("eiaoldysut"), // l
        maskOf("eaoipusymb"), // m
        maskOf("dtgescoiak"), // n
        maskOf("nrulfmstow"), // o
        maskOf("eoraliupst"), // p
        maskOf("u"),          // q
        maskOf("eioastydnu"), // r
        maskOf("theioaupc"),  // s
        maskOf("heioarusy"),  // t
        maskOf("rstnlpcmei"), // u
        maskOf("eiaoyr"),     // v
        maskOf("haieornsl"),  // w
        maskOf("ptieaocu"),   // x
        maskOf("oesaitlp"),   // y
        maskOf("eaiozyul")    // z
    )

    private fun bit(c: Char): Int = 1 shl (c - 'a')

    private fun maskOf(letters: String): Int {
        var mask = 0
        for (i in letters.indices) {
            val ch = letters[i]
            if (ch in 'a'..'z') {
                mask = mask or (1 shl (ch - 'a'))
            }
        }
        return mask
    }

    /**
     * Computes a 26-bit `'a'..'z'` mask of likely next letters for [composingWord] with zero heap allocations.
     * Returns `0` when [composingWord] is empty or ends on a non-Latin character.
     */
    fun computeNextLetterMask(composingWord: CharSequence, isVietnamese: Boolean): Int {
        val len = composingWord.length
        if (len <= 0) return 0

        val lastChar = composingWord[len - 1]
        val lastBase = toBaseAsciiLower(lastChar)
        if (lastBase !in 'a'..'z') return 0

        if (!isVietnamese) {
            return BIGRAM_MASKS[lastBase - 'a']
        }

        // Vietnamese onset / nucleus / coda + Telex modifier/tone prediction
        if (len == 2 &&
            (composingWord[0] == 'q' || composingWord[0] == 'Q') &&
            (lastChar == 'u' || lastChar == 'U')
        ) {
            return VN_AFTER_QU_MASK
        }

        var hasVowel = false
        for (i in 0 until len) {
            if (VietnameseCharMap.isVowel(composingWord[i])) {
                hasVowel = true
                break
            }
        }

        if (!hasVowel) {
            return when (lastBase) {
                'q' -> BIT_U
                'c', 'g', 'k', 'p' -> {
                    if (len == 1) VN_VOWELS_AND_W_MASK or BIT_H else VN_VOWELS_AND_W_MASK
                }
                't' -> {
                    if (len == 1) VN_VOWELS_AND_W_MASK or BIT_H or BIT_R else VN_VOWELS_AND_W_MASK
                }
                'n' -> {
                    if (len == 1) VN_VOWELS_AND_W_MASK or BIT_G or BIT_H else VN_VOWELS_AND_W_MASK
                }
                'd' -> {
                    if (len == 1 && lastChar != 'đ' && lastChar != 'Đ') {
                        VN_VOWELS_AND_W_MASK or BIT_D
                    } else {
                        VN_VOWELS_AND_W_MASK
                    }
                }
                else -> {
                    if (len == 2 &&
                        (composingWord[0] == 'n' || composingWord[0] == 'N') &&
                        lastBase == 'g'
                    ) {
                        VN_VOWELS_AND_W_MASK or BIT_H
                    } else {
                        VN_VOWELS_AND_W_MASK
                    }
                }
            }
        }

        // Word already contains a vowel
        if (VietnameseCharMap.isVowel(lastChar)) {
            return VN_POST_VOWEL_MASK
        }

        return when (lastBase) {
            'n' -> VN_TELEX_MOD_AND_TONE_MASK or BIT_G or BIT_H
            'c' -> VN_TELEX_MOD_AND_TONE_MASK or BIT_H
            else -> VN_TELEX_MOD_AND_TONE_MASK
        }
    }

    fun isLetterBitSet(mask: Int, ch: Char): Boolean {
        val idx = when (ch) {
            in 'a'..'z' -> ch - 'a'
            in 'A'..'Z' -> ch - 'A'
            else -> -1
        }
        return idx in 0..25 && (mask and (1 shl idx)) != 0
    }

    fun isInsideCore(
        x: Float,
        y: Float,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): Boolean {
        val w = right - left
        val h = bottom - top
        if (w <= 0f || h <= 0f) return false
        val insetX = w * CORE_INSET_X_RATIO
        val insetY = h * CORE_INSET_Y_RATIO
        return x >= left + insetX && x <= right - insetX &&
            y >= top + insetY && y <= bottom - insetY
    }

    /**
     * Computes weighted squared distance from `(x, y)` to a key's horizontal capsule spine,
     * or returns `Float.MAX_VALUE` if outside the local key neighborhood.
     */
    fun computeWeightedNeighborhoodDistSq(
        x: Float,
        y: Float,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        isPredicted: Boolean
    ): Float {
        val w = right - left
        val h = bottom - top
        if (w <= 0f || h <= 0f) return Float.MAX_VALUE

        val halfSpine = (w - h).coerceAtLeast(0f) * 0.5f
        val cx = (left + right) * 0.5f
        val rx = x.coerceIn(cx - halfSpine, cx + halfSpine)
        val ry = (top + bottom) * 0.5f
        val dx = x - rx
        val dy = y - ry
        val distSq = dx * dx + dy * dy

        val refSpan = maxOf(minOf(w, h * 1.2f), h)
        val maxDist = refSpan * 0.85f
        if (distSq > maxDist * maxDist) {
            return Float.MAX_VALUE
        }
        return if (isPredicted) distSq * PREDICTED_DIST_SQ_WEIGHT else distSq
    }

    internal fun toBaseAsciiLower(c: Char): Char {
        if (c in 'a'..'z') return c
        if (c in 'A'..'Z') return (c.code + 32).toChar()
        if (c == 'đ' || c == 'Đ') return 'd'
        val vnRow = VietnameseCharMap.getVowelRow(c)
        if (vnRow >= 0) {
            return when (vnRow) {
                0, 1, 2 -> 'a'
                3, 4 -> 'e'
                5 -> 'i'
                6, 7, 8 -> 'o'
                9, 10 -> 'u'
                11 -> 'y'
                else -> '\u0000'
            }
        }
        return when (c.lowercaseChar()) {
            'à', 'á', 'â', 'ã', 'ä', 'å', 'æ' -> 'a'
            'ç' -> 'c'
            'è', 'é', 'ê', 'ë' -> 'e'
            'ì', 'í', 'î', 'ï' -> 'i'
            'ñ' -> 'n'
            'ò', 'ó', 'ô', 'õ', 'ö', 'ø', 'œ' -> 'o'
            'ß', 'ś', 'š' -> 's'
            'ù', 'ú', 'û', 'ü' -> 'u'
            'ý', 'ÿ' -> 'y'
            else -> '\u0000'
        }
    }
}
