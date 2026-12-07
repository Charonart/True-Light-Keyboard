package com.truelight.ime

import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsetsController
import android.view.inputmethod.EditorInfo
import com.truelight.ime.bridge.InputConnectionBroker
import com.truelight.ime.clipboard.ClipboardHistoryManager
import com.truelight.ime.config.KeyActionKind
import com.truelight.ime.config.KeyboardConfig
import com.truelight.ime.config.KeyboardPrefs
import com.truelight.ime.config.PrefsProvider
import com.truelight.ime.config.SnippetManager
import com.truelight.ime.emoji.EmojiSearchIndex
import com.truelight.ime.engine.InputEngine
import com.truelight.ime.engine.SimpleWordEngine
import com.truelight.ime.lang.LanguageRegistry
import com.truelight.ime.lang.LanguageSpec
import com.truelight.ime.suggest.SuggestionManager
import com.truelight.ime.ui.KeyboardCanvasView
import com.truelight.ime.ui.NextKeyPredictor

/**
 * True Light Keyboard - Ultra-lightweight, zero-allocation, global Android IME.
 *
 * Defaults to English (US); additional Group 1 languages (Vietnamese Telex/VNI,
 * French, German, Spanish, Russian, Korean) and offline dictionaries are managed in Settings.
 */
class TrueLightIME : InputMethodService(),
    KeyboardCanvasView.OnKeyboardActionListener,
    SharedPreferences.OnSharedPreferenceChangeListener {

    companion object {
        @Volatile
        var isKeyboardVisible: Boolean = false

        private const val STANDBY_TRIM_DELAY_MS = 8_000L
    }

    private var keyboardView: KeyboardCanvasView? = null
    private lateinit var prefs: KeyboardPrefs
    private lateinit var suggestionManager: SuggestionManager
    private lateinit var clipboardManager: ClipboardHistoryManager
    private val broker = InputConnectionBroker()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeLanguage: LanguageSpec = LanguageRegistry.EN_US
    private var activeEngine: InputEngine = SimpleWordEngine()

    private var snippetsEnabledCached: Boolean = KeyboardPrefs.DEFAULT_SNIPPETS_ENABLED
    private var cachedSnippetsMap: Map<String, String> = emptyMap()
    private var incognitoActive: Boolean = false
    private var lastSwipeDeletedText: String? = null
    private var mediaAssetsLoaded: Boolean = false

    private val standbyTrimRunnable = Runnable {
        if (!isKeyboardVisible) {
            keyboardView?.releaseStandbyMemory()
            EmojiSearchIndex.release()
            if (::clipboardManager.isInitialized) {
                clipboardManager.pruneExpired()
            }
            if (::suggestionManager.isInitialized) {
                suggestionManager.clearSuggestions()
                suggestionManager.clearUndo()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPrefs(this)
        suggestionManager = SuggestionManager(this)
        clipboardManager = ClipboardHistoryManager(this)
        clipboardManager.setEnabled(prefs.clipboardEnabled)
        clipboardManager.setAutoClearMinutes(prefs.clipboardAutoClearMinutes)
        clipboardManager.setScreenshotDetectionEnabled(prefs.screenshotClipboardEnabled)
        prefs.prefs.registerOnSharedPreferenceChangeListener(this)
        LanguageRegistry.reloadInstalledPacks(this)
        reloadSnippetsCache()
        loadLanguageAndSuggestions()
    }

    private fun setKeyboardVisibility(visible: Boolean) {
        if (isKeyboardVisible != visible) {
            isKeyboardVisible = visible
            try {
                contentResolver.notifyChange(PrefsProvider.CONTENT_URI, null)
            } catch (_: Exception) {
                // Ignore if resolver is unavailable during teardown
            }
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(standbyTrimRunnable)
        keyboardView?.theme?.recycleMediaAssets()
        mediaAssetsLoaded = false
        EmojiSearchIndex.release()
        setKeyboardVisibility(false)
        prefs.prefs.unregisterOnSharedPreferenceChangeListener(this)
        clipboardManager.setEnabled(false)
        suggestionManager.configure(activeLanguage.dictKey, suggestionsOn = false, autoCorrectOn = false)
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val view = KeyboardCanvasView(this)
        view.actionListener = this
        view.suggestionManager = suggestionManager
        view.clipboardManager = clipboardManager
        keyboardView = view
        view.setIncognitoActive(incognitoActive)
        applySettingsToView()
        return view
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        mainHandler.removeCallbacks(standbyTrimRunnable)
        setKeyboardVisibility(true)

        lastSwipeDeletedText = null
        activeEngine.reset()
        broker.updateTarget(currentInputConnection, info)
        suggestionManager.updateEditorPrivacy(info)
        clipboardManager.setAutoClearMinutes(prefs.clipboardAutoClearMinutes)
        clipboardManager.setScreenshotDetectionEnabled(prefs.screenshotClipboardEnabled)
        if (prefs.clipboardEnabled && !incognitoActive && prefs.screenshotClipboardEnabled) {
            clipboardManager.scanRecentScreenshots()
        }
        loadLanguageAndSuggestions()

        val view = keyboardView ?: return
        view.currentImeAction = info.imeOptions and EditorInfo.IME_MASK_ACTION
        view.setIncognitoActive(incognitoActive)
        applySettingsToView()
        syncNextLetterMask()

        if (broker.shouldUseNumpad()) {
            view.switchToNumpad()
        } else {
            view.switchToAlpha()
        }
        updateAutoCaps()
    }

    override fun onWindowShown() {
        super.onWindowShown()
        mainHandler.removeCallbacks(standbyTrimRunnable)
        setKeyboardVisibility(true)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        setKeyboardVisibility(false)
        lastSwipeDeletedText = null
        broker.finishComposingText()
        activeEngine.reset()
        syncNextLetterMask()
        suggestionManager.clearSuggestions()
        suggestionManager.clearUndo()
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        setKeyboardVisibility(false)
        lastSwipeDeletedText = null
        broker.finishComposingText()
        activeEngine.reset()
        syncNextLetterMask()
        suggestionManager.clearSuggestions()
        suggestionManager.clearUndo()
        keyboardView?.theme?.recycleMediaAssets()
        mediaAssetsLoaded = false
        keyboardView?.releaseTransientUiMemory()
        keyboardView?.invalidate()
        if (::clipboardManager.isInitialized) {
            clipboardManager.pruneExpired()
        }
        mainHandler.removeCallbacks(standbyTrimRunnable)
        if (::prefs.isInitialized && prefs.aggressiveStandbyTrimEnabled) {
            mainHandler.postDelayed(standbyTrimRunnable, STANDBY_TRIM_DELAY_MS)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            keyboardView?.theme?.recycleMediaAssets()
            mediaAssetsLoaded = false
            keyboardView?.releaseTransientUiMemory()
            keyboardView?.releaseStandbyMemory()
            EmojiSearchIndex.release()
            if (::prefs.isInitialized && !prefs.suggestionsEnabled && ::suggestionManager.isInitialized) {
                suggestionManager.configure(
                    dictKey = activeLanguage.dictKey,
                    suggestionsOn = false,
                    autoCorrectOn = false
                )
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        keyboardView?.refreshTheme(this, prefs.themeMode, prefs.customCssEnabled, prefs.customCss)
        updateNavigationBarColor()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            KeyboardPrefs.KEY_KEYBOARD_HEIGHT_DP -> {
                keyboardView?.applyHeightOnly(prefs.keyboardHeightDp)
            }
            KeyboardPrefs.KEY_DICT_REVISION -> {
                suggestionManager.forceReload()
                keyboardView?.invalidate()
            }
            KeyboardPrefs.KEY_PACKS_REVISION -> {
                LanguageRegistry.reloadInstalledPacks(this)
                loadLanguageAndSuggestions()
                suggestionManager.forceReload()
                applySettingsToView()
            }
            KeyboardPrefs.KEY_HISTORY_REVISION -> {
                keyboardView?.clearEmojiHistoryCache()
                clipboardManager.clear(includePinned = true)
                keyboardView?.invalidate()
            }
            KeyboardPrefs.KEY_THEME_MODE,
            KeyboardPrefs.KEY_CUSTOM_CSS,
            KeyboardPrefs.KEY_CUSTOM_CSS_ENABLED -> {
                keyboardView?.refreshTheme(this, prefs.themeMode, prefs.customCssEnabled, prefs.customCss)
                updateNavigationBarColor()
            }
            KeyboardPrefs.KEY_CLIPBOARD_ENABLED -> {
                clipboardManager.setEnabled(prefs.clipboardEnabled && !incognitoActive)
                keyboardView?.invalidate()
            }
            KeyboardPrefs.KEY_CLIPBOARD_AUTO_CLEAR_MIN -> {
                clipboardManager.setAutoClearMinutes(prefs.clipboardAutoClearMinutes)
                keyboardView?.invalidate()
            }
            KeyboardPrefs.KEY_SCREENSHOT_CLIPBOARD -> {
                clipboardManager.setScreenshotDetectionEnabled(prefs.screenshotClipboardEnabled)
                if (prefs.screenshotClipboardEnabled && !incognitoActive) {
                    clipboardManager.scanRecentScreenshots()
                }
                keyboardView?.invalidate()
            }
            KeyboardPrefs.KEY_SNIPPETS_ENABLED,
            KeyboardPrefs.KEY_SNIPPETS_JSON -> {
                reloadSnippetsCache()
            }
            KeyboardPrefs.KEY_ONE_HANDED_MODE,
            KeyboardPrefs.KEY_ANIM_PRESET,
            KeyboardPrefs.KEY_ANIM_DURATION_MS,
            KeyboardPrefs.KEY_ANIM_SCALE_DEPTH,
            KeyboardPrefs.KEY_ANIM_BOUNCE,
            KeyboardPrefs.KEY_ANIM_RIPPLE,
            KeyboardPrefs.KEY_ANIM_POPUP_FADE,
            KeyboardPrefs.KEY_ANIM_PANEL_TRANSITION,
            KeyboardPrefs.KEY_TOOLBAR_ORDER,
            KeyboardPrefs.KEY_CURSOR_SENSITIVITY_DP,
            KeyboardPrefs.KEY_GESTURE_SPACE_SWIPE,
            KeyboardPrefs.KEY_GESTURE_SWIPE_UP,
            KeyboardPrefs.KEY_GESTURE_SWIPE_DOWN,
            KeyboardPrefs.KEY_SOUND_MODE,
            KeyboardPrefs.KEY_SOUND_PITCH_HZ,
            KeyboardPrefs.KEY_SOUND_DECAY_MS,
            KeyboardPrefs.KEY_SOUND_CLICK_NOISE,
            KeyboardPrefs.KEY_SOUND_PITCH_VARIANCE,
            KeyboardPrefs.KEY_SOUND_MODIFIER_OFFSET,
            KeyboardPrefs.KEY_SOUND_ASSETS_REVISION,
            KeyboardPrefs.KEY_HAPTIC_ON_RELEASE,
            KeyboardPrefs.KEY_HAPTIC_DURATION_MS,
            KeyboardPrefs.KEY_KEYMAP_ENABLED,
            KeyboardPrefs.KEY_KEYMAP_OVERRIDES_JSON,
            KeyboardPrefs.KEY_CUSTOM_LAYERS_JSON,
            KeyboardPrefs.KEY_FLICK_ENABLED,
            KeyboardPrefs.KEY_FLICK_THRESHOLD_DP,
            KeyboardPrefs.KEY_KEYMAP_REVISION -> {
                applySettingsToView()
            }
            KeyboardPrefs.KEY_BG_IMAGE_ENABLED,
            KeyboardPrefs.KEY_BG_IMAGE_BLUR_DP,
            KeyboardPrefs.KEY_BG_IMAGE_DIM,
            KeyboardPrefs.KEY_KEY_IMAGE_DIM,
            KeyboardPrefs.KEY_CUSTOM_FONT_NAME,
            KeyboardPrefs.KEY_THEME_ASSETS_REVISION -> {
                mediaAssetsLoaded = false
                applySettingsToView()
            }
            KeyboardPrefs.KEY_AGGRESSIVE_STANDBY_TRIM -> {
                if (!prefs.aggressiveStandbyTrimEnabled) {
                    mainHandler.removeCallbacks(standbyTrimRunnable)
                }
            }
            KeyboardPrefs.KEY_AUTO_CAPS -> {
                updateAutoCaps()
            }
            KeyboardPrefs.KEY_VI_MODERN_TONE,
            KeyboardPrefs.KEY_VI_AUTO_RESTORE -> {
                loadLanguageAndSuggestions()
            }
            KeyboardPrefs.KEY_DOUBLE_SPACE_PERIOD,
            KeyboardPrefs.KEY_SMART_PUNCTUATION,
            KeyboardPrefs.KEY_BACKSPACE_RECOMPOSE -> {
                // Read dynamically on key press; no layout rebuild needed
            }
            else -> {
                reloadSnippetsCache()
                loadLanguageAndSuggestions()
                applySettingsToView()
            }
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)

        if (activeEngine.length() > 0) {
            val composing = activeEngine.getComposingText()
            if (broker.shouldResetOnSelectionUpdate(
                    newSelStart = newSelStart,
                    newSelEnd = newSelEnd,
                    candidatesStart = candidatesStart,
                    candidatesEnd = candidatesEnd,
                    composingText = composing
                )
            ) {
                broker.finishComposingText()
                activeEngine.reset()
                syncNextLetterMask()
                suggestionManager.clearSuggestions()
                keyboardView?.invalidate()
            }
        }
        updateAutoCaps()
    }

    private fun loadLanguageAndSuggestions() {
        val langSpec = LanguageRegistry.getById(prefs.activeLanguageId, this)
        val modernTone = prefs.vietnameseModernTone
        val viAutoRestore = prefs.viAutoRestoreEnabled

        if (langSpec.id != activeLanguage.id) {
            activeLanguage = langSpec
            activeEngine = langSpec.createEngine(modernTone, viAutoRestore)
        } else {
            // Update Vietnamese tone placement & auto-restore dynamically if toggled in Settings
            when (val eng = activeEngine) {
                is com.truelight.ime.engine.TelexFsmEngine -> {
                    eng.modernTonePlacement = modernTone
                    eng.autoRestoreEnabled = viAutoRestore
                }
                is com.truelight.ime.engine.VniFsmEngine -> {
                    eng.modernTonePlacement = modernTone
                    eng.autoRestoreEnabled = viAutoRestore
                }
            }
        }

        suggestionManager.configure(
            dictKey = activeLanguage.dictKey,
            suggestionsOn = prefs.suggestionsEnabled,
            autoCorrectOn = prefs.autoCorrectEnabled
        )
    }

    private fun reloadSnippetsCache() {
        snippetsEnabledCached = prefs.snippetsEnabled
        cachedSnippetsMap = if (snippetsEnabledCached) {
            val parsed = SnippetManager.parse(prefs.snippetsJson)
            if (parsed.isEmpty()) {
                emptyMap()
            } else {
                val map = HashMap<String, String>(parsed.size * 2)
                for (i in 0 until parsed.size) {
                    val entry = parsed[i]
                    map[entry.trigger] = entry.expansion
                }
                map
            }
        } else {
            emptyMap()
        }
    }

    private fun buildConfig(): KeyboardConfig {
        return KeyboardConfig(
            themeMode = prefs.themeMode,
            customCssEnabled = prefs.customCssEnabled,
            customCss = prefs.customCss,
            heightDp = prefs.keyboardHeightDp,
            showNumberRow = prefs.showNumberRow,
            showSubLabels = prefs.showSubLabels,
            longPressSymbols = prefs.longPressSymbols,
            keyPopupEnabled = prefs.keyPopupEnabled,
            keypressAnimation = prefs.keypressAnimationEnabled,
            showTopUtilityBar = prefs.showTopUtilityBar,
            emojiButtonMode = prefs.emojiButtonMode,
            showSettingsKey = prefs.showSettingsKey,
            showCommaKey = prefs.showCommaKey,
            showPeriodKey = prefs.showPeriodKey,
            longPressEnterAction = prefs.longPressEnterAction,
            longPressDelayMs = prefs.longPressDelayMs,
            spaceCursorGlide = prefs.spaceCursorGlideEnabled,
            spaceLongPressLang = prefs.spaceLongPressLangEnabled,
            swipeDeleteWord = prefs.swipeDeleteWordEnabled,
            hapticEnabled = prefs.hapticEnabled,
            hapticStrength = prefs.hapticStrength,
            soundEnabled = prefs.soundEnabled,
            languageSpec = activeLanguage,
            multipleLanguages = prefs.enabledLanguages.size > 1,
            oneHandedMode = prefs.oneHandedMode,
            soundProfile = prefs.soundProfile,
            soundVolume = prefs.soundVolume,
            dynamicHitboxEnabled = prefs.dynamicHitboxEnabled,
            animPreset = prefs.animPreset,
            animDurationMs = prefs.animDurationMs,
            animScaleDepth = prefs.animScaleDepth,
            animBounce = prefs.animBounce,
            animRippleEnabled = prefs.animRippleEnabled,
            animPopupFadeEnabled = prefs.animPopupFadeEnabled,
            animPanelTransitionEnabled = prefs.animPanelTransitionEnabled,
            toolbarOrder = prefs.toolbarOrder,
            cursorSensitivityDp = prefs.cursorSensitivityDp,
            gestureSpaceSwipe = prefs.gestureSpaceSwipe,
            gestureSwipeUp = prefs.gestureSwipeUp,
            gestureSwipeDown = prefs.gestureSwipeDown,
            bgImageEnabled = prefs.bgImageEnabled,
            bgImageDim = prefs.bgImageDim,
            keyImageDim = prefs.keyImageDim,
            customFontName = prefs.customFontName,
            themeAssetsRevision = prefs.themeAssetsRevision,
            hapticOnRelease = prefs.hapticOnRelease,
            hapticDurationMs = prefs.hapticDurationMs,
            soundMode = prefs.soundMode,
            soundPitchHz = prefs.soundPitchHz,
            soundDecayMs = prefs.soundDecayMs,
            soundClickNoise = prefs.soundClickNoise,
            soundPitchVariance = prefs.soundPitchVariance,
            soundModifierOffset = prefs.soundModifierOffset,
            soundAssetsRevision = prefs.soundAssetsRevision,
            keymapEnabled = prefs.keymapEnabled,
            keymapOverridesJson = prefs.keymapOverridesJson,
            customLayersJson = prefs.customLayersJson,
            flickEnabled = prefs.flickEnabled,
            flickThresholdDp = prefs.flickThresholdDp,
            keymapRevision = prefs.keymapRevision
        )
    }

    private fun applySettingsToView() {
        val view = keyboardView ?: return
        view.applyConfig(this, buildConfig())
        if (!mediaAssetsLoaded) {
            view.theme.loadMediaAssets(
                context = this,
                bgEnabled = prefs.bgImageEnabled,
                bgDim = prefs.bgImageDim,
                keyDim = prefs.keyImageDim,
                customFontName = prefs.customFontName
            )
            mediaAssetsLoaded = true
            view.invalidate()
        }
        syncNextLetterMask()
        updateNavigationBarColor()
    }

    private fun syncNextLetterMask() {
        val view = keyboardView ?: return
        if (!prefs.dynamicHitboxEnabled ||
            activeEngine.isEmpty() ||
            suggestionManager.isPrivateField ||
            broker.isDirectDispatch()
        ) {
            view.currentNextLetterMask = 0
            return
        }
        view.currentNextLetterMask = NextKeyPredictor.computeNextLetterMask(
            activeEngine.getComposingCharSequence(),
            activeLanguage.isVietnamese()
        )
    }

    private fun updateAutoCaps() {
        val view = keyboardView ?: return
        if (!prefs.autoCapsEnabled) {
            view.setAutoShift(false)
            return
        }
        val info = currentInputEditorInfo
        val ic = currentInputConnection
        if (info == null || ic == null || info.inputType == InputType.TYPE_NULL) {
            view.setAutoShift(false)
            return
        }
        val capsMode = ic.getCursorCapsMode(info.inputType)
        view.setAutoShift(capsMode != 0)
    }

    @Suppress("DEPRECATION")
    private fun updateNavigationBarColor() {
        val view = keyboardView ?: return
        val win = window?.window ?: return
        val bgColor = view.theme.colorBgKeyboard
        win.navigationBarColor = bgColor

        val luminance = (0.2126 * Color.red(bgColor) +
            0.7152 * Color.green(bgColor) +
            0.0722 * Color.blue(bgColor)) / 255.0
        val isLight = luminance > 0.5

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val controller = win.insetsController
            if (controller != null) {
                val mask = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                controller.setSystemBarsAppearance(if (isLight) mask else 0, mask)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val decor = win.decorView
            val flags = decor.systemUiVisibility
            decor.systemUiVisibility = if (isLight) {
                flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            } else {
                flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
            }
        }
    }

    // --- OnKeyboardActionListener Implementation ---

    private fun tryExpandSnippet(): Boolean {
        if (!snippetsEnabledCached || cachedSnippetsMap.isEmpty() || broker.isDirectDispatch()) {
            return false
        }
        val ic = currentInputConnection ?: return false
        val clipLatest = if (prefs.clipboardEnabled && !incognitoActive) {
            clipboardManager.getClips().firstOrNull()
        } else {
            null
        }

        // 1. Check trailing non-whitespace token before cursor (covers ";date", ";time", "omw", etc.)
        val before = try {
            ic.getTextBeforeCursor(32, 0)
        } catch (_: Exception) {
            null
        }
        if (!before.isNullOrEmpty()) {
            var start = before.length
            while (start > 0) {
                val ch = before[start - 1]
                if (ch == ' ' || ch == '\n' || ch == '\t' || ch == '\r') break
                start--
            }
            if (start < before.length) {
                val token = before.subSequence(start, before.length).toString()
                val expanded = SnippetManager.expand(token, cachedSnippetsMap, clipLatest)
                if (expanded != null) {
                    ic.beginBatchEdit()
                    try {
                        if (activeEngine.length() > 0) {
                            ic.finishComposingText()
                            activeEngine.reset()
                        }
                        ic.deleteSurroundingText(token.length, 0)
                        ic.commitText(expanded.text, 1)
                    } finally {
                        ic.endBatchEdit()
                    }
                    moveCursorBack(expanded.cursorBackOffset)
                    suggestionManager.clearSuggestions()
                    suggestionManager.clearUndo()
                    return true
                }
            }
        }

        // 2. Fallback: check active composing word directly
        if (activeEngine.length() > 0) {
            val composing = activeEngine.getComposingText()
            val expanded = SnippetManager.expand(composing, cachedSnippetsMap, clipLatest)
            if (expanded != null) {
                ic.beginBatchEdit()
                try {
                    ic.setComposingText(expanded.text, 1)
                    ic.finishComposingText()
                    activeEngine.reset()
                } finally {
                    ic.endBatchEdit()
                }
                moveCursorBack(expanded.cursorBackOffset)
                suggestionManager.clearSuggestions()
                suggestionManager.clearUndo()
                return true
            }
        }

        return false
    }

    private fun moveCursorBack(chars: Int) {
        if (chars <= 0) return
        val steps = chars.coerceAtMost(256)
        for (i in 0 until steps) {
            broker.sendDirectKeyEvent(KeyEvent.KEYCODE_DPAD_LEFT)
        }
    }

    private fun captureWordToBeDeleted(): String? {
        if (activeEngine.length() > 0) {
            return activeEngine.getComposingText()
        }
        if (broker.isDirectDispatch()) return null
        val ic = currentInputConnection ?: return null
        val selected = try {
            ic.getSelectedText(0)
        } catch (_: Exception) {
            null
        }
        if (!selected.isNullOrEmpty()) {
            return selected.toString()
        }
        val before = try {
            ic.getTextBeforeCursor(48, 0)
        } catch (_: Exception) {
            null
        }
        if (before.isNullOrEmpty()) return null

        var idx = before.length
        while (idx > 0 && (before[idx - 1] == ' ' || before[idx - 1] == '\t')) {
            idx--
        }
        if (idx > 0) {
            val ch = before[idx - 1]
            if (ch == '\n' || ch == '\r') {
                if (idx == before.length) idx--
            } else if (ch.isLetterOrDigit() || ch == '_' || ch == '\'') {
                while (idx > 0 && (before[idx - 1].isLetterOrDigit() || before[idx - 1] == '_' || before[idx - 1] == '\'')) {
                    idx--
                }
            } else {
                idx = (idx - 1).coerceAtLeast(0)
            }
        }
        return if (idx < before.length) before.subSequence(idx, before.length).toString() else null
    }

    override fun onChar(c: Char) {
        lastSwipeDeletedText = null
        suggestionManager.clearUndo()
        val canProcess = !broker.isDirectDispatch() &&
            (c.isLetter() || (activeEngine.acceptsDigits && c.isDigit() && activeEngine.length() > 0) || c == '\'')

        if (canProcess) {
            val result = activeEngine.processChar(c)
            if (result.isWordTerminated) {
                if (result.text.isNotEmpty()) {
                    broker.finishComposingText()
                    if (!incognitoActive) {
                        suggestionManager.learnCommittedWord(result.text)
                    }
                }
                suggestionManager.clearSuggestions()

                // If word terminated due to MAX_WORD_LENGTH overflow on a valid word char,
                // start a fresh composing token with the incoming character.
                val retry = if (c.isLetter() || c == '\'') activeEngine.processChar(c) else null
                if (retry != null && !retry.isWordTerminated) {
                    val composingActive = broker.setComposingText(retry.text, 1)
                    if (!composingActive) {
                        activeEngine.reset()
                        suggestionManager.clearSuggestions()
                    } else {
                        suggestionManager.updateForWord(retry.text)
                    }
                } else {
                    broker.commitCharWithSmartPunctuation(c, prefs.smartPunctuationEnabled)
                }
            } else {
                val composingActive = broker.setComposingText(result.text, 1)
                if (!composingActive) {
                    activeEngine.reset()
                    suggestionManager.clearSuggestions()
                } else {
                    suggestionManager.updateForWord(result.text)
                }
            }
        } else {
            if (activeEngine.length() > 0) {
                val rawComposing = activeEngine.getComposingText()
                val typed = activeEngine.finalizeWord()
                if (typed != rawComposing && !broker.isDirectDispatch()) {
                    broker.setComposingText(typed, 1)
                }
                broker.finishComposingText()
                activeEngine.reset()
                if (!incognitoActive) {
                    suggestionManager.learnCommittedWord(typed)
                }
            }
            suggestionManager.clearSuggestions()
            broker.commitCharWithSmartPunctuation(c, prefs.smartPunctuationEnabled)
        }
        syncNextLetterMask()
        keyboardView?.invalidate()
    }

    override fun onSpace() {
        lastSwipeDeletedText = null
        if (!tryExpandSnippet()) {
            val sm = if (incognitoActive) null else suggestionManager
            broker.handleSpace(activeEngine, sm, prefs.doubleSpacePeriodEnabled)
            if (incognitoActive) {
                suggestionManager.clearSuggestions()
                suggestionManager.clearUndo()
            }
        }
        syncNextLetterMask()
        updateAutoCaps()
        keyboardView?.invalidate()
    }

    override fun onBackspace(isRepeat: Boolean) {
        val allowRecompose = prefs.backspaceRecomposeEnabled && keyboardView?.isEmojiMode != true
        broker.handleBackspace(
            engine = activeEngine,
            suggestionManager = if (incognitoActive) null else suggestionManager,
            recomposeEnabled = allowRecompose,
            isRepeat = isRepeat
        )
        if (incognitoActive && activeEngine.isEmpty()) {
            suggestionManager.clearSuggestions()
        }
        syncNextLetterMask()
        updateAutoCaps()
        keyboardView?.invalidate()
    }

    override fun onDeleteWord() {
        lastSwipeDeletedText = captureWordToBeDeleted()
        broker.handleDeleteWord(activeEngine, suggestionManager)
        syncNextLetterMask()
        updateAutoCaps()
        keyboardView?.invalidate()
    }

    override fun onMoveCursor(delta: Int) {
        broker.moveCursor(delta, activeEngine, suggestionManager)
        syncNextLetterMask()
        updateAutoCaps()
        keyboardView?.invalidate()
    }

    override fun onSelectCursor(delta: Int) {
        if (activeEngine.length() > 0) {
            broker.finishComposingText()
            activeEngine.reset()
            suggestionManager.clearSuggestions()
        }
        syncNextLetterMask()
        suggestionManager.clearUndo()
        broker.selectCursor(delta)
        keyboardView?.invalidate()
    }

    override fun onOneHandedModeChanged(mode: Int) {
        prefs.oneHandedMode = mode
        try {
            contentResolver.notifyChange(PrefsProvider.CONTENT_URI, null)
        } catch (_: Exception) {
            // Ignore if resolver is unavailable
        }
    }

    override fun onEnter() {
        lastSwipeDeletedText = null
        if (!tryExpandSnippet()) {
            val isShiftPressed = keyboardView?.layout?.isShifted == true
            val sm = if (incognitoActive) null else suggestionManager
            broker.handleEnter(isShiftPressed, activeEngine, sm)
            if (incognitoActive) {
                suggestionManager.clearSuggestions()
                suggestionManager.clearUndo()
            }
        }
        syncNextLetterMask()
        updateAutoCaps()
        keyboardView?.invalidate()
    }

    override fun onInsertNewline() {
        lastSwipeDeletedText = null
        val sm = if (incognitoActive) null else suggestionManager
        broker.handleInsertNewline(activeEngine, sm)
        if (incognitoActive) {
            suggestionManager.clearSuggestions()
            suggestionManager.clearUndo()
        }
        syncNextLetterMask()
        updateAutoCaps()
        keyboardView?.invalidate()
    }

    override fun onEmoji(emoji: String) {
        lastSwipeDeletedText = null
        if (activeEngine.length() > 0) {
            broker.finishComposingText()
            activeEngine.reset()
            suggestionManager.clearSuggestions()
        }
        syncNextLetterMask()
        suggestionManager.clearUndo()
        broker.commitText(emoji, 1)
        keyboardView?.invalidate()
    }

    override fun onLanguageToggle() {
        if (activeEngine.length() > 0) {
            broker.finishComposingText()
            activeEngine.reset()
            suggestionManager.clearSuggestions()
        }
        prefs.cycleNextLanguage()
        contentResolver.notifyChange(PrefsProvider.CONTENT_URI, null)
        loadLanguageAndSuggestions()
        applySettingsToView()
    }

    override fun onOpenSettings() {
        val intent = Intent().apply {
            setClassName(this@TrueLightIME, "com.truelight.ime.settings.SettingsActivity")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    override fun onSuggestionSelected(word: String) {
        lastSwipeDeletedText = null
        val sm = if (incognitoActive) null else suggestionManager
        broker.commitSuggestion(word, activeEngine, sm)
        if (incognitoActive) {
            suggestionManager.clearSuggestions()
            suggestionManager.clearUndo()
        }
        syncNextLetterMask()
        updateAutoCaps()
        keyboardView?.invalidate()
    }

    override fun onClipSelected(text: String) {
        lastSwipeDeletedText = null
        if (activeEngine.length() > 0) {
            broker.finishComposingText()
            activeEngine.reset()
            suggestionManager.clearSuggestions()
        }
        syncNextLetterMask()
        suggestionManager.clearUndo()
        broker.commitText(text, 1)
        updateAutoCaps()
        keyboardView?.invalidate()
    }

    override fun onImageClipSelected(uriString: String, mimeType: String) {
        lastSwipeDeletedText = null
        if (activeEngine.length() > 0) {
            broker.finishComposingText()
            activeEngine.reset()
            suggestionManager.clearSuggestions()
        }
        syncNextLetterMask()
        suggestionManager.clearUndo()
        broker.commitImageClip(uriString, mimeType)
        keyboardView?.invalidate()
    }

    override fun onUndoAction() {
        if (!lastSwipeDeletedText.isNullOrEmpty()) {
            onSwipeUndoDelete()
            return
        }
        val undo = suggestionManager.consumeUndo()
        if (undo != null && !broker.isDirectDispatch()) {
            val ic = currentInputConnection
            if (ic != null) {
                ic.beginBatchEdit()
                try {
                    val deleteLen = undo.replacedWord.length + undo.trailing.length
                    ic.deleteSurroundingText(deleteLen, 0)
                    ic.commitText(undo.originalWord, 1)
                } finally {
                    ic.endBatchEdit()
                }
                if (!incognitoActive) {
                    suggestionManager.learnCommittedWord(undo.originalWord)
                }
                suggestionManager.clearSuggestions()
                syncNextLetterMask()
                updateAutoCaps()
                keyboardView?.invalidate()
                return
            }
        }
        val ic = currentInputConnection ?: return
        if (activeEngine.length() > 0) {
            broker.finishComposingText()
            activeEngine.reset()
            suggestionManager.clearSuggestions()
        }
        val now = SystemClock.uptimeMillis()
        val metaState = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        ic.sendKeyEvent(
            KeyEvent(
                now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, metaState,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD
            )
        )
        ic.sendKeyEvent(
            KeyEvent(
                now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, metaState,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD
            )
        )
        syncNextLetterMask()
        updateAutoCaps()
        keyboardView?.invalidate()
    }

    override fun onToggleIncognito(): Boolean {
        incognitoActive = !incognitoActive
        clipboardManager.setEnabled(prefs.clipboardEnabled && !incognitoActive)
        keyboardView?.setIncognitoActive(incognitoActive)
        keyboardView?.invalidate()
        return incognitoActive
    }

    override fun onHideKeyboardAction() {
        requestHideSelf(0)
    }

    override fun onSwipeUndoDelete() {
        val deleted = lastSwipeDeletedText ?: return
        lastSwipeDeletedText = null
        if (deleted.isEmpty()) return
        if (activeEngine.length() > 0) {
            broker.finishComposingText()
            activeEngine.reset()
            suggestionManager.clearSuggestions()
        }
        broker.commitText(deleted, 1)
        syncNextLetterMask()
        updateAutoCaps()
        keyboardView?.invalidate()
    }

    private fun flushComposingForCustomAction() {
        if (activeEngine.length() > 0) {
            broker.finishComposingText()
            activeEngine.reset()
            suggestionManager.clearSuggestions()
        }
    }

    override fun onCustomKeyAction(kind: Int, value: String) {
        when (kind) {
            KeyActionKind.TEXT -> {
                lastSwipeDeletedText = null
                flushComposingForCustomAction()
                suggestionManager.clearUndo()
                if (value.isNotEmpty()) {
                    broker.commitText(value, 1)
                }
                syncNextLetterMask()
                updateAutoCaps()
                keyboardView?.invalidate()
            }

            KeyActionKind.SWITCH_LAYER -> {
                val target = value.trim()
                if (target.isEmpty() ||
                    target.equals("alpha", ignoreCase = true) ||
                    target.equals("qwerty", ignoreCase = true)
                ) {
                    keyboardView?.switchToAlpha()
                } else {
                    keyboardView?.switchCustomLayer(target)
                }
            }

            KeyActionKind.ACTION -> {
                when (value.trim().uppercase()) {
                    "TAB" -> {
                        lastSwipeDeletedText = null
                        flushComposingForCustomAction()
                        suggestionManager.clearUndo()
                        broker.commitText("\t", 1)
                        syncNextLetterMask()
                        keyboardView?.invalidate()
                    }
                    "ESC" -> {
                        flushComposingForCustomAction()
                        broker.sendDirectKeyEvent(KeyEvent.KEYCODE_ESCAPE)
                        syncNextLetterMask()
                        keyboardView?.invalidate()
                    }
                    "UNDO" -> onUndoAction()
                    "REDO" -> {
                        flushComposingForCustomAction()
                        val ic = currentInputConnection
                        if (ic != null) {
                            val handled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                                ic.performContextMenuAction(android.R.id.redo)
                            if (!handled) {
                                val now = SystemClock.uptimeMillis()
                                val metaState = KeyEvent.META_CTRL_ON or
                                    KeyEvent.META_CTRL_LEFT_ON or
                                    KeyEvent.META_SHIFT_ON or
                                    KeyEvent.META_SHIFT_LEFT_ON
                                ic.sendKeyEvent(
                                    KeyEvent(
                                        now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, metaState,
                                        KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD
                                    )
                                )
                                ic.sendKeyEvent(
                                    KeyEvent(
                                        now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, metaState,
                                        KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD
                                    )
                                )
                            }
                        }
                        syncNextLetterMask()
                        updateAutoCaps()
                        keyboardView?.invalidate()
                    }
                    "COPY" -> {
                        flushComposingForCustomAction()
                        currentInputConnection?.performContextMenuAction(android.R.id.copy)
                        syncNextLetterMask()
                        keyboardView?.invalidate()
                    }
                    "PASTE" -> {
                        lastSwipeDeletedText = null
                        flushComposingForCustomAction()
                        suggestionManager.clearUndo()
                        currentInputConnection?.performContextMenuAction(android.R.id.paste)
                        syncNextLetterMask()
                        updateAutoCaps()
                        keyboardView?.invalidate()
                    }
                    "CUT" -> {
                        lastSwipeDeletedText = null
                        flushComposingForCustomAction()
                        suggestionManager.clearUndo()
                        currentInputConnection?.performContextMenuAction(android.R.id.cut)
                        syncNextLetterMask()
                        updateAutoCaps()
                        keyboardView?.invalidate()
                    }
                    "SELECT_ALL" -> {
                        flushComposingForCustomAction()
                        currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
                        syncNextLetterMask()
                        keyboardView?.invalidate()
                    }
                    "CURSOR_LEFT" -> onMoveCursor(-1)
                    "CURSOR_RIGHT" -> onMoveCursor(1)
                    "CURSOR_UP" -> {
                        flushComposingForCustomAction()
                        broker.sendDirectKeyEvent(KeyEvent.KEYCODE_DPAD_UP)
                        syncNextLetterMask()
                        updateAutoCaps()
                        keyboardView?.invalidate()
                    }
                    "CURSOR_DOWN" -> {
                        flushComposingForCustomAction()
                        broker.sendDirectKeyEvent(KeyEvent.KEYCODE_DPAD_DOWN)
                        syncNextLetterMask()
                        updateAutoCaps()
                        keyboardView?.invalidate()
                    }
                    "HOME" -> {
                        flushComposingForCustomAction()
                        broker.sendDirectKeyEvent(KeyEvent.KEYCODE_MOVE_HOME)
                        syncNextLetterMask()
                        updateAutoCaps()
                        keyboardView?.invalidate()
                    }
                    "END" -> {
                        flushComposingForCustomAction()
                        broker.sendDirectKeyEvent(KeyEvent.KEYCODE_MOVE_END)
                        syncNextLetterMask()
                        updateAutoCaps()
                        keyboardView?.invalidate()
                    }
                    "SHIFT" -> {
                        keyboardView?.let { v ->
                            v.layout.updateShiftState(!v.layout.isShifted, false)
                            v.invalidate()
                        }
                    }
                    "DELETE" -> onBackspace(false)
                    "ENTER" -> onEnter()
                    "SPACE" -> onSpace()
                    "EMOJI" -> {
                        keyboardView?.let { v -> v.setEmojiMode(!v.isEmojiMode) }
                    }
                    "CLIPBOARD" -> {
                        flushComposingForCustomAction()
                        val latest = if (prefs.clipboardEnabled && !incognitoActive) {
                            clipboardManager.getClips().firstOrNull()
                        } else {
                            null
                        }
                        if (!latest.isNullOrEmpty()) {
                            broker.commitText(latest, 1)
                        } else {
                            currentInputConnection?.performContextMenuAction(android.R.id.paste)
                        }
                        syncNextLetterMask()
                        updateAutoCaps()
                        keyboardView?.invalidate()
                    }
                    "HIDE_KB" -> onHideKeyboardAction()
                    "LANG_SWITCH" -> onLanguageToggle()
                }
            }
        }
    }
}
