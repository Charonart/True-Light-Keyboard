package com.truelight.ime.engine

/**
 * Pluggable InputEngine interface for True Light.
 * Supports Group 1 rule-based engines (Simple, Telex, VNI, Hangul)
 * and leaves a clean extension point for future Group 2 engines (Pinyin, Kana-Kanji).
 */
interface InputEngine {

    /**
     * Reusable step result carrier to avoid per-keystroke allocations.
     */
    class StepResult {
        var consumed: Boolean = false
        var text: String = ""
        var isWordTerminated: Boolean = false
    }

    /** Whether this engine handles digit keys (e.g. Vietnamese VNI uses 0-9 for tones/diacritics). */
    val acceptsDigits: Boolean get() = false

    fun processChar(c: Char): StepResult
    fun handleBackspace(): Boolean
    fun getComposingText(): String
    fun getComposingCharSequence(): CharSequence = getComposingText()
    /**
     * Loads an already-committed word back into the composing buffer for Backspace Re-compose
     * (e.g. pressing Backspace right after `"duong "` reloads `"duong"` so typing `'w','f','d'`
     * seamlessly produces `"đường"`). Returns `true` if accepted by this engine.
     */
    fun loadCommittedWord(word: String): Boolean = false
    /**
     * Called right before committing the active word (Space, Enter, punctuation).
     * Allows engines like Vietnamese Telex/VNI to run final syllable checks
     * without prematurely disrupting mid-word typing.
     */
    fun finalizeWord(): String = getComposingText()
    fun length(): Int
    fun isEmpty(): Boolean
    fun reset()
}
