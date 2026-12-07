package com.truelight.ime.config

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.TransactionTooLargeException
import com.truelight.ime.suggest.SuggestionManager
import java.io.File

typealias ImeMemoryStats = RemotePrefsClient.ImeMemoryStats

/**
 * Cross-process IPC client used by SettingsActivity (`:settings` process) to read/write
 * settings and query live IME process memory telemetry from [PrefsProvider] in the main
 * IME process (`com.truelight.ime`).
 *
 * Uses single-turn main-thread snapshot caching so bulk UI syncs perform a single Binder IPC
 * while always staying fresh across turns and immediately invalidating on every write.
 */
class RemotePrefsClient(context: Context) {

    data class ImeMemoryStats(
        val totalPssKb: Int,
        val privateDirtyKb: Int,
        val dalvikPssKb: Int,
        val nativePssKb: Int,
        val imePid: Int,
        val isKeyboardActive: Boolean = false
    )

    data class PackInstallResult(
        val success: Boolean,
        val packId: String?,
        val displayName: String?,
        val error: String?
    )

    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val mainHandler = Handler(Looper.getMainLooper())

    private var cachedSnapshot: Bundle? = null
    private var clearScheduled = false
    private val clearCacheRunnable = Runnable {
        cachedSnapshot = null
        clearScheduled = false
    }

    fun invalidateCache() {
        cachedSnapshot = null
    }

    private fun getSnapshot(): Bundle? {
        val isMainThread = Looper.myLooper() == Looper.getMainLooper()
        if (isMainThread) {
            cachedSnapshot?.let { return it }
        }
        val snapshot = callProvider(PrefsProvider.METHOD_GET_SNAPSHOT, null, null)
        if (isMainThread && snapshot != null) {
            cachedSnapshot = snapshot
            if (!clearScheduled) {
                clearScheduled = true
                mainHandler.post(clearCacheRunnable)
            }
        }
        return snapshot
    }

    private fun callProvider(method: String, arg: String?, extras: Bundle?): Bundle? {
        return try {
            resolver.call(PrefsProvider.CONTENT_URI, method, arg, extras)
        } catch (_: Exception) {
            null
        }
    }

    private fun putBool(key: String, value: Boolean) {
        invalidateCache()
        val extras = Bundle(1).apply { putBoolean(PrefsProvider.EXTRA_VALUE, value) }
        callProvider(PrefsProvider.METHOD_PUT_BOOL, key, extras)
    }

    private fun putInt(key: String, value: Int) {
        invalidateCache()
        val extras = Bundle(1).apply { putInt(PrefsProvider.EXTRA_VALUE, value) }
        callProvider(PrefsProvider.METHOD_PUT_INT, key, extras)
    }

    private fun putString(key: String, value: String) {
        invalidateCache()
        val extras = Bundle(1).apply { putString(PrefsProvider.EXTRA_VALUE, value) }
        callProvider(PrefsProvider.METHOD_PUT_STRING, key, extras)
    }

    fun getImeMemoryStats(): ImeMemoryStats {
        val bundle = callProvider(PrefsProvider.METHOD_GET_MEMORY, null, null)
        return ImeMemoryStats(
            totalPssKb = bundle?.getInt(PrefsProvider.KEY_IME_PSS_KB, 0) ?: 0,
            privateDirtyKb = bundle?.getInt(PrefsProvider.KEY_IME_PRIVATE_DIRTY_KB, 0) ?: 0,
            dalvikPssKb = bundle?.getInt(PrefsProvider.KEY_IME_DALVIK_KB, 0) ?: 0,
            nativePssKb = bundle?.getInt(PrefsProvider.KEY_IME_NATIVE_KB, 0) ?: 0,
            imePid = bundle?.getInt(PrefsProvider.KEY_IME_PID, -1) ?: -1,
            isKeyboardActive = bundle?.getBoolean(PrefsProvider.KEY_IME_ACTIVE, false) ?: false
        )
    }

    val isKeyboardActive: Boolean
        get() = getSnapshot()?.getBoolean(PrefsProvider.KEY_IME_ACTIVE, false) ?: false

    var enabledLanguages: List<String>
        get() {
            val raw = getSnapshot()?.getString(
                KeyboardPrefs.KEY_ENABLED_LANGUAGES,
                KeyboardPrefs.DEFAULT_LANGUAGE
            ) ?: KeyboardPrefs.DEFAULT_LANGUAGE
            val list = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            return if (list.isEmpty()) listOf(KeyboardPrefs.DEFAULT_LANGUAGE) else list
        }
        set(value) {
            val clean = value.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val finalList = if (clean.isEmpty()) listOf(KeyboardPrefs.DEFAULT_LANGUAGE) else clean
            putString(KeyboardPrefs.KEY_ENABLED_LANGUAGES, finalList.joinToString(","))
        }

    var activeLanguageId: String
        get() {
            val snapshot = getSnapshot()
            val active = snapshot?.getString(
                KeyboardPrefs.KEY_ACTIVE_LANGUAGE,
                KeyboardPrefs.DEFAULT_LANGUAGE
            ) ?: KeyboardPrefs.DEFAULT_LANGUAGE
            val enabled = enabledLanguages
            return if (active in enabled) active else enabled.first()
        }
        set(value) = putString(KeyboardPrefs.KEY_ACTIVE_LANGUAGE, value)

    var vietnameseModernTone: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_VI_MODERN_TONE, false) ?: false
        set(value) = putBool(KeyboardPrefs.KEY_VI_MODERN_TONE, value)

    var themeMode: Int
        get() = getSnapshot()?.getInt(KeyboardPrefs.KEY_THEME_MODE, KeyboardPrefs.THEME_SYSTEM)
            ?: KeyboardPrefs.THEME_SYSTEM
        set(value) = putInt(KeyboardPrefs.KEY_THEME_MODE, value)

    var keyboardHeightDp: Int
        get() = (getSnapshot()?.getInt(KeyboardPrefs.KEY_KEYBOARD_HEIGHT_DP, KeyboardPrefs.DEFAULT_HEIGHT_DP)
            ?: KeyboardPrefs.DEFAULT_HEIGHT_DP)
            .coerceIn(KeyboardPrefs.MIN_HEIGHT_DP, KeyboardPrefs.MAX_HEIGHT_DP)
        set(value) = putInt(
            KeyboardPrefs.KEY_KEYBOARD_HEIGHT_DP,
            value.coerceIn(KeyboardPrefs.MIN_HEIGHT_DP, KeyboardPrefs.MAX_HEIGHT_DP)
        )

    var showNumberRow: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SHOW_NUMBER_ROW, false) ?: false
        set(value) = putBool(KeyboardPrefs.KEY_SHOW_NUMBER_ROW, value)

    var showSubLabels: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SHOW_SUB_LABELS, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_SHOW_SUB_LABELS, value)

    var longPressSymbols: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_LONG_PRESS_SYMBOLS, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_LONG_PRESS_SYMBOLS, value)

    var hapticEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_HAPTIC_ENABLED, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_HAPTIC_ENABLED, value)

    var suggestionsEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SUGGESTIONS_ENABLED, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_SUGGESTIONS_ENABLED, value)

    var autoCorrectEnabled: Boolean
        get() {
            val snapshot = getSnapshot()
            val suggestionsOn = snapshot?.getBoolean(KeyboardPrefs.KEY_SUGGESTIONS_ENABLED, true) ?: true
            return suggestionsOn && (snapshot?.getBoolean(KeyboardPrefs.KEY_AUTO_CORRECT_ENABLED, false) ?: false)
        }
        set(value) = putBool(KeyboardPrefs.KEY_AUTO_CORRECT_ENABLED, value)

    var autoCapsEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_AUTO_CAPS, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_AUTO_CAPS, value)

    var doubleSpacePeriodEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_DOUBLE_SPACE_PERIOD, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_DOUBLE_SPACE_PERIOD, value)

    var clipboardEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_CLIPBOARD_ENABLED, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_CLIPBOARD_ENABLED, value)

    var customCssEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_CUSTOM_CSS_ENABLED, false) ?: false
        set(value) = putBool(KeyboardPrefs.KEY_CUSTOM_CSS_ENABLED, value)

    var customCss: String
        get() = getSnapshot()?.getString(KeyboardPrefs.KEY_CUSTOM_CSS, "") ?: ""
        set(value) = putString(KeyboardPrefs.KEY_CUSTOM_CSS, value)

    var longPressEnterAction: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_LONG_PRESS_ENTER_ACTION,
            KeyboardPrefs.ENTER_LONG_PRESS_POPUP
        ) ?: KeyboardPrefs.ENTER_LONG_PRESS_POPUP)
            .coerceIn(KeyboardPrefs.ENTER_LONG_PRESS_NONE, KeyboardPrefs.ENTER_LONG_PRESS_POPUP)
        set(value) = putInt(
            KeyboardPrefs.KEY_LONG_PRESS_ENTER_ACTION,
            value.coerceIn(KeyboardPrefs.ENTER_LONG_PRESS_NONE, KeyboardPrefs.ENTER_LONG_PRESS_POPUP)
        )

    var showEmojiKey: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SHOW_EMOJI_KEY, false) ?: false
        set(value) = putBool(KeyboardPrefs.KEY_SHOW_EMOJI_KEY, value)

    var keypressAnimationEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_KEYPRESS_ANIMATION, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_KEYPRESS_ANIMATION, value)

    var animPreset: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_ANIM_PRESET,
            KeyboardPrefs.ANIM_PRESET_BOUNCY
        ) ?: KeyboardPrefs.ANIM_PRESET_BOUNCY)
            .coerceIn(KeyboardPrefs.ANIM_PRESET_CRISP, KeyboardPrefs.ANIM_PRESET_CUSTOM)
        set(value) = putInt(
            KeyboardPrefs.KEY_ANIM_PRESET,
            value.coerceIn(KeyboardPrefs.ANIM_PRESET_CRISP, KeyboardPrefs.ANIM_PRESET_CUSTOM)
        )

    var animDurationMs: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_ANIM_DURATION_MS,
            KeyboardPrefs.DEFAULT_ANIM_DURATION_MS
        ) ?: KeyboardPrefs.DEFAULT_ANIM_DURATION_MS)
            .coerceIn(KeyboardPrefs.MIN_ANIM_DURATION_MS, KeyboardPrefs.MAX_ANIM_DURATION_MS)
        set(value) = putInt(
            KeyboardPrefs.KEY_ANIM_DURATION_MS,
            value.coerceIn(KeyboardPrefs.MIN_ANIM_DURATION_MS, KeyboardPrefs.MAX_ANIM_DURATION_MS)
        )

    var animScaleDepth: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_ANIM_SCALE_DEPTH,
            KeyboardPrefs.DEFAULT_ANIM_SCALE_DEPTH
        ) ?: KeyboardPrefs.DEFAULT_ANIM_SCALE_DEPTH)
            .coerceIn(0, 100)
        set(value) = putInt(
            KeyboardPrefs.KEY_ANIM_SCALE_DEPTH,
            value.coerceIn(0, 100)
        )

    var animBounce: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_ANIM_BOUNCE,
            KeyboardPrefs.DEFAULT_ANIM_BOUNCE
        ) ?: KeyboardPrefs.DEFAULT_ANIM_BOUNCE)
            .coerceIn(0, 100)
        set(value) = putInt(
            KeyboardPrefs.KEY_ANIM_BOUNCE,
            value.coerceIn(0, 100)
        )

    var animRippleEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_ANIM_RIPPLE, false) ?: false
        set(value) = putBool(KeyboardPrefs.KEY_ANIM_RIPPLE, value)

    var animPopupFadeEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_ANIM_POPUP_FADE, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_ANIM_POPUP_FADE, value)

    var animPanelTransitionEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_ANIM_PANEL_TRANSITION, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_ANIM_PANEL_TRANSITION, value)

    var viAutoRestoreEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_VI_AUTO_RESTORE, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_VI_AUTO_RESTORE, value)

    var smartPunctuationEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SMART_PUNCTUATION, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_SMART_PUNCTUATION, value)

    var spaceCursorGlideEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SPACE_CURSOR_GLIDE, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_SPACE_CURSOR_GLIDE, value)

    var spaceLongPressLangEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SPACE_LONG_PRESS_LANG, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_SPACE_LONG_PRESS_LANG, value)

    var swipeDeleteWordEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SWIPE_DELETE_WORD, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_SWIPE_DELETE_WORD, value)

    var longPressDelayMs: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_LONG_PRESS_DELAY_MS,
            KeyboardPrefs.DEFAULT_LONG_PRESS_MS
        ) ?: KeyboardPrefs.DEFAULT_LONG_PRESS_MS)
            .coerceIn(KeyboardPrefs.MIN_LONG_PRESS_MS, KeyboardPrefs.MAX_LONG_PRESS_MS)
        set(value) = putInt(
            KeyboardPrefs.KEY_LONG_PRESS_DELAY_MS,
            value.coerceIn(KeyboardPrefs.MIN_LONG_PRESS_MS, KeyboardPrefs.MAX_LONG_PRESS_MS)
        )

    var keyPopupEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_KEY_POPUP_ENABLED, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_KEY_POPUP_ENABLED, value)

    var showTopUtilityBar: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SHOW_TOP_UTILITY_BAR, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_SHOW_TOP_UTILITY_BAR, value)

    var emojiButtonMode: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_EMOJI_BUTTON_MODE,
            KeyboardPrefs.EMOJI_BTN_TOP_BAR
        ) ?: KeyboardPrefs.EMOJI_BTN_TOP_BAR)
            .coerceIn(KeyboardPrefs.EMOJI_BTN_TOP_BAR, KeyboardPrefs.EMOJI_BTN_HIDDEN)
        set(value) = putInt(
            KeyboardPrefs.KEY_EMOJI_BUTTON_MODE,
            value.coerceIn(KeyboardPrefs.EMOJI_BTN_TOP_BAR, KeyboardPrefs.EMOJI_BTN_HIDDEN)
        )

    var showSettingsKey: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SHOW_SETTINGS_KEY, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_SHOW_SETTINGS_KEY, value)

    var showCommaKey: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SHOW_COMMA_KEY, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_SHOW_COMMA_KEY, value)

    var showPeriodKey: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SHOW_PERIOD_KEY, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_SHOW_PERIOD_KEY, value)

    var soundEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SOUND_ENABLED, false) ?: false
        set(value) = putBool(KeyboardPrefs.KEY_SOUND_ENABLED, value)

    var soundProfile: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_SOUND_PROFILE,
            KeyboardPrefs.SOUND_PROFILE_SOFT
        ) ?: KeyboardPrefs.SOUND_PROFILE_SOFT)
            .coerceIn(KeyboardPrefs.SOUND_PROFILE_SOFT, KeyboardPrefs.SOUND_PROFILE_POP)
        set(value) = putInt(
            KeyboardPrefs.KEY_SOUND_PROFILE,
            value.coerceIn(KeyboardPrefs.SOUND_PROFILE_SOFT, KeyboardPrefs.SOUND_PROFILE_POP)
        )

    var soundVolume: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_SOUND_VOLUME,
            KeyboardPrefs.DEFAULT_SOUND_VOLUME
        ) ?: KeyboardPrefs.DEFAULT_SOUND_VOLUME)
            .coerceIn(KeyboardPrefs.MIN_SOUND_VOLUME, KeyboardPrefs.MAX_SOUND_VOLUME)
        set(value) = putInt(
            KeyboardPrefs.KEY_SOUND_VOLUME,
            value.coerceIn(KeyboardPrefs.MIN_SOUND_VOLUME, KeyboardPrefs.MAX_SOUND_VOLUME)
        )

    var dynamicHitboxEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_DYNAMIC_HITBOX, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_DYNAMIC_HITBOX, value)

    var backspaceRecomposeEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_BACKSPACE_RECOMPOSE, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_BACKSPACE_RECOMPOSE, value)

    var hapticStrength: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_HAPTIC_STRENGTH,
            KeyboardPrefs.HAPTIC_MEDIUM
        ) ?: KeyboardPrefs.HAPTIC_MEDIUM)
            .coerceIn(KeyboardPrefs.HAPTIC_LIGHT, KeyboardPrefs.HAPTIC_STRONG)
        set(value) = putInt(
            KeyboardPrefs.KEY_HAPTIC_STRENGTH,
            value.coerceIn(KeyboardPrefs.HAPTIC_LIGHT, KeyboardPrefs.HAPTIC_STRONG)
        )

    var oneHandedMode: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_ONE_HANDED_MODE,
            KeyboardPrefs.ONE_HANDED_OFF
        ) ?: KeyboardPrefs.ONE_HANDED_OFF)
            .coerceIn(KeyboardPrefs.ONE_HANDED_OFF, KeyboardPrefs.ONE_HANDED_RIGHT)
        set(value) = putInt(
            KeyboardPrefs.KEY_ONE_HANDED_MODE,
            value.coerceIn(KeyboardPrefs.ONE_HANDED_OFF, KeyboardPrefs.ONE_HANDED_RIGHT)
        )

    var clipboardAutoClearMinutes: Int
        get() {
            val raw = getSnapshot()?.getInt(
                KeyboardPrefs.KEY_CLIPBOARD_AUTO_CLEAR_MIN,
                KeyboardPrefs.CLIP_AUTO_CLEAR_OFF
            ) ?: KeyboardPrefs.CLIP_AUTO_CLEAR_OFF
            return sanitizeClipboardAutoClearMinutes(raw)
        }
        set(value) = putInt(
            KeyboardPrefs.KEY_CLIPBOARD_AUTO_CLEAR_MIN,
            sanitizeClipboardAutoClearMinutes(value)
        )

    var aggressiveStandbyTrimEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_AGGRESSIVE_STANDBY_TRIM, true) ?: true
        set(value) = putBool(KeyboardPrefs.KEY_AGGRESSIVE_STANDBY_TRIM, value)

    var screenshotClipboardEnabled: Boolean
        get() = getSnapshot()?.getBoolean(KeyboardPrefs.KEY_SCREENSHOT_CLIPBOARD, false) ?: false
        set(value) = putBool(KeyboardPrefs.KEY_SCREENSHOT_CLIPBOARD, value)

    var snippetsEnabled: Boolean
        get() = getSnapshot()?.getBoolean(
            KeyboardPrefs.KEY_SNIPPETS_ENABLED,
            KeyboardPrefs.DEFAULT_SNIPPETS_ENABLED
        ) ?: KeyboardPrefs.DEFAULT_SNIPPETS_ENABLED
        set(value) = putBool(KeyboardPrefs.KEY_SNIPPETS_ENABLED, value)

    var snippetsJson: String
        get() = getSnapshot()?.getString(
            KeyboardPrefs.KEY_SNIPPETS_JSON,
            KeyboardPrefs.DEFAULT_SNIPPETS_JSON
        ) ?: KeyboardPrefs.DEFAULT_SNIPPETS_JSON
        set(value) = putString(KeyboardPrefs.KEY_SNIPPETS_JSON, value)

    var toolbarOrder: String
        get() = getSnapshot()?.getString(
            KeyboardPrefs.KEY_TOOLBAR_ORDER,
            KeyboardPrefs.DEFAULT_TOOLBAR_ORDER
        ) ?: KeyboardPrefs.DEFAULT_TOOLBAR_ORDER
        set(value) = putString(KeyboardPrefs.KEY_TOOLBAR_ORDER, value)

    var cursorSensitivityDp: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_CURSOR_SENSITIVITY_DP,
            KeyboardPrefs.DEFAULT_CURSOR_SENSITIVITY_DP
        ) ?: KeyboardPrefs.DEFAULT_CURSOR_SENSITIVITY_DP)
            .coerceIn(KeyboardPrefs.MIN_CURSOR_SENSITIVITY_DP, KeyboardPrefs.MAX_CURSOR_SENSITIVITY_DP)
        set(value) = putInt(
            KeyboardPrefs.KEY_CURSOR_SENSITIVITY_DP,
            value.coerceIn(KeyboardPrefs.MIN_CURSOR_SENSITIVITY_DP, KeyboardPrefs.MAX_CURSOR_SENSITIVITY_DP)
        )

    var gestureSpaceSwipe: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_GESTURE_SPACE_SWIPE,
            KeyboardPrefs.DEFAULT_GESTURE_SPACE_SWIPE
        ) ?: KeyboardPrefs.DEFAULT_GESTURE_SPACE_SWIPE)
            .coerceIn(KeyboardPrefs.GESTURE_ACTION_NONE, KeyboardPrefs.GESTURE_ACTION_HIDE_KB)
        set(value) = putInt(
            KeyboardPrefs.KEY_GESTURE_SPACE_SWIPE,
            value.coerceIn(KeyboardPrefs.GESTURE_ACTION_NONE, KeyboardPrefs.GESTURE_ACTION_HIDE_KB)
        )

    var gestureSwipeUp: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_GESTURE_SWIPE_UP,
            KeyboardPrefs.DEFAULT_GESTURE_SWIPE_UP
        ) ?: KeyboardPrefs.DEFAULT_GESTURE_SWIPE_UP)
            .coerceIn(KeyboardPrefs.GESTURE_ACTION_NONE, KeyboardPrefs.GESTURE_ACTION_HIDE_KB)
        set(value) = putInt(
            KeyboardPrefs.KEY_GESTURE_SWIPE_UP,
            value.coerceIn(KeyboardPrefs.GESTURE_ACTION_NONE, KeyboardPrefs.GESTURE_ACTION_HIDE_KB)
        )

    var gestureSwipeDown: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_GESTURE_SWIPE_DOWN,
            KeyboardPrefs.DEFAULT_GESTURE_SWIPE_DOWN
        ) ?: KeyboardPrefs.DEFAULT_GESTURE_SWIPE_DOWN)
            .coerceIn(KeyboardPrefs.GESTURE_ACTION_NONE, KeyboardPrefs.GESTURE_ACTION_HIDE_KB)
        set(value) = putInt(
            KeyboardPrefs.KEY_GESTURE_SWIPE_DOWN,
            value.coerceIn(KeyboardPrefs.GESTURE_ACTION_NONE, KeyboardPrefs.GESTURE_ACTION_HIDE_KB)
        )

    var bgImageEnabled: Boolean
        get() = getSnapshot()?.getBoolean(
            KeyboardPrefs.KEY_BG_IMAGE_ENABLED,
            KeyboardPrefs.DEFAULT_BG_IMAGE_ENABLED
        ) ?: KeyboardPrefs.DEFAULT_BG_IMAGE_ENABLED
        set(value) = putBool(KeyboardPrefs.KEY_BG_IMAGE_ENABLED, value)

    var bgImageBlurDp: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_BG_IMAGE_BLUR_DP,
            KeyboardPrefs.DEFAULT_BG_IMAGE_BLUR_DP
        ) ?: KeyboardPrefs.DEFAULT_BG_IMAGE_BLUR_DP)
            .coerceIn(0, 25)
        set(value) = putInt(KeyboardPrefs.KEY_BG_IMAGE_BLUR_DP, value.coerceIn(0, 25))

    var bgImageDim: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_BG_IMAGE_DIM,
            KeyboardPrefs.DEFAULT_BG_IMAGE_DIM
        ) ?: KeyboardPrefs.DEFAULT_BG_IMAGE_DIM)
            .coerceIn(0, 90)
        set(value) = putInt(KeyboardPrefs.KEY_BG_IMAGE_DIM, value.coerceIn(0, 90))

    var keyImageDim: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_KEY_IMAGE_DIM,
            KeyboardPrefs.DEFAULT_KEY_IMAGE_DIM
        ) ?: KeyboardPrefs.DEFAULT_KEY_IMAGE_DIM)
            .coerceIn(0, 90)
        set(value) = putInt(KeyboardPrefs.KEY_KEY_IMAGE_DIM, value.coerceIn(0, 90))

    var customFontName: String
        get() = getSnapshot()?.getString(
            KeyboardPrefs.KEY_CUSTOM_FONT_NAME,
            KeyboardPrefs.DEFAULT_CUSTOM_FONT_NAME
        ) ?: KeyboardPrefs.DEFAULT_CUSTOM_FONT_NAME
        set(value) = putString(KeyboardPrefs.KEY_CUSTOM_FONT_NAME, value)

    var themeAssetsRevision: Int
        get() = getSnapshot()?.getInt(KeyboardPrefs.KEY_THEME_ASSETS_REVISION, 0) ?: 0
        set(value) = putInt(KeyboardPrefs.KEY_THEME_ASSETS_REVISION, value)

    fun bumpThemeAssetsRevision() {
        invalidateCache()
        callProvider(PrefsProvider.METHOD_BUMP_THEME_ASSETS_REVISION, null, null)
    }

    var soundMode: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_SOUND_MODE,
            KeyboardPrefs.DEFAULT_SOUND_MODE
        ) ?: KeyboardPrefs.DEFAULT_SOUND_MODE)
            .coerceIn(KeyboardPrefs.SOUND_MODE_SYNTH, KeyboardPrefs.SOUND_MODE_CUSTOM)
        set(value) = putInt(
            KeyboardPrefs.KEY_SOUND_MODE,
            value.coerceIn(KeyboardPrefs.SOUND_MODE_SYNTH, KeyboardPrefs.SOUND_MODE_CUSTOM)
        )

    var soundPitchHz: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_SOUND_PITCH_HZ,
            KeyboardPrefs.DEFAULT_SOUND_PITCH_HZ
        ) ?: KeyboardPrefs.DEFAULT_SOUND_PITCH_HZ)
            .coerceIn(KeyboardPrefs.MIN_SOUND_PITCH_HZ, KeyboardPrefs.MAX_SOUND_PITCH_HZ)
        set(value) = putInt(
            KeyboardPrefs.KEY_SOUND_PITCH_HZ,
            value.coerceIn(KeyboardPrefs.MIN_SOUND_PITCH_HZ, KeyboardPrefs.MAX_SOUND_PITCH_HZ)
        )

    var soundDecayMs: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_SOUND_DECAY_MS,
            KeyboardPrefs.DEFAULT_SOUND_DECAY_MS
        ) ?: KeyboardPrefs.DEFAULT_SOUND_DECAY_MS)
            .coerceIn(KeyboardPrefs.MIN_SOUND_DECAY_MS, KeyboardPrefs.MAX_SOUND_DECAY_MS)
        set(value) = putInt(
            KeyboardPrefs.KEY_SOUND_DECAY_MS,
            value.coerceIn(KeyboardPrefs.MIN_SOUND_DECAY_MS, KeyboardPrefs.MAX_SOUND_DECAY_MS)
        )

    var soundClickNoise: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_SOUND_CLICK_NOISE,
            KeyboardPrefs.DEFAULT_SOUND_CLICK_NOISE
        ) ?: KeyboardPrefs.DEFAULT_SOUND_CLICK_NOISE)
            .coerceIn(0, 100)
        set(value) = putInt(KeyboardPrefs.KEY_SOUND_CLICK_NOISE, value.coerceIn(0, 100))

    var soundPitchVariance: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_SOUND_PITCH_VARIANCE,
            KeyboardPrefs.DEFAULT_SOUND_PITCH_VARIANCE
        ) ?: KeyboardPrefs.DEFAULT_SOUND_PITCH_VARIANCE)
            .coerceIn(0, 15)
        set(value) = putInt(KeyboardPrefs.KEY_SOUND_PITCH_VARIANCE, value.coerceIn(0, 15))

    var soundModifierOffset: Boolean
        get() = getSnapshot()?.getBoolean(
            KeyboardPrefs.KEY_SOUND_MODIFIER_OFFSET,
            KeyboardPrefs.DEFAULT_SOUND_MODIFIER_OFFSET
        ) ?: KeyboardPrefs.DEFAULT_SOUND_MODIFIER_OFFSET
        set(value) = putBool(KeyboardPrefs.KEY_SOUND_MODIFIER_OFFSET, value)

    var soundAssetsRevision: Int
        get() = getSnapshot()?.getInt(KeyboardPrefs.KEY_SOUND_ASSETS_REVISION, 0) ?: 0
        set(value) = putInt(KeyboardPrefs.KEY_SOUND_ASSETS_REVISION, value)

    fun bumpSoundAssetsRevision() {
        invalidateCache()
        callProvider(PrefsProvider.METHOD_BUMP_SOUND_ASSETS_REVISION, null, null)
    }

    var hapticOnRelease: Boolean
        get() = getSnapshot()?.getBoolean(
            KeyboardPrefs.KEY_HAPTIC_ON_RELEASE,
            KeyboardPrefs.DEFAULT_HAPTIC_ON_RELEASE
        ) ?: KeyboardPrefs.DEFAULT_HAPTIC_ON_RELEASE
        set(value) = putBool(KeyboardPrefs.KEY_HAPTIC_ON_RELEASE, value)

    var hapticDurationMs: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_HAPTIC_DURATION_MS,
            KeyboardPrefs.DEFAULT_HAPTIC_DURATION_MS
        ) ?: KeyboardPrefs.DEFAULT_HAPTIC_DURATION_MS)
            .coerceIn(KeyboardPrefs.MIN_HAPTIC_DURATION_MS, KeyboardPrefs.MAX_HAPTIC_DURATION_MS)
        set(value) = putInt(
            KeyboardPrefs.KEY_HAPTIC_DURATION_MS,
            value.coerceIn(KeyboardPrefs.MIN_HAPTIC_DURATION_MS, KeyboardPrefs.MAX_HAPTIC_DURATION_MS)
        )

    var keymapEnabled: Boolean
        get() = getSnapshot()?.getBoolean(
            KeyboardPrefs.KEY_KEYMAP_ENABLED,
            KeyboardPrefs.DEFAULT_KEYMAP_ENABLED
        ) ?: KeyboardPrefs.DEFAULT_KEYMAP_ENABLED
        set(value) = putBool(KeyboardPrefs.KEY_KEYMAP_ENABLED, value)

    var keymapOverridesJson: String
        get() = getSnapshot()?.getString(
            KeyboardPrefs.KEY_KEYMAP_OVERRIDES_JSON,
            KeyboardPrefs.DEFAULT_KEYMAP_OVERRIDES_JSON
        ) ?: KeyboardPrefs.DEFAULT_KEYMAP_OVERRIDES_JSON
        set(value) = putString(KeyboardPrefs.KEY_KEYMAP_OVERRIDES_JSON, value)

    var customLayersJson: String
        get() = getSnapshot()?.getString(
            KeyboardPrefs.KEY_CUSTOM_LAYERS_JSON,
            KeyboardPrefs.DEFAULT_CUSTOM_LAYERS_JSON
        ) ?: KeyboardPrefs.DEFAULT_CUSTOM_LAYERS_JSON
        set(value) = putString(KeyboardPrefs.KEY_CUSTOM_LAYERS_JSON, value)

    var flickEnabled: Boolean
        get() = getSnapshot()?.getBoolean(
            KeyboardPrefs.KEY_FLICK_ENABLED,
            KeyboardPrefs.DEFAULT_FLICK_ENABLED
        ) ?: KeyboardPrefs.DEFAULT_FLICK_ENABLED
        set(value) = putBool(KeyboardPrefs.KEY_FLICK_ENABLED, value)

    var flickThresholdDp: Int
        get() = (getSnapshot()?.getInt(
            KeyboardPrefs.KEY_FLICK_THRESHOLD_DP,
            KeyboardPrefs.DEFAULT_FLICK_THRESHOLD_DP
        ) ?: KeyboardPrefs.DEFAULT_FLICK_THRESHOLD_DP)
            .coerceIn(KeyboardPrefs.MIN_FLICK_THRESHOLD_DP, KeyboardPrefs.MAX_FLICK_THRESHOLD_DP)
        set(value) = putInt(
            KeyboardPrefs.KEY_FLICK_THRESHOLD_DP,
            value.coerceIn(KeyboardPrefs.MIN_FLICK_THRESHOLD_DP, KeyboardPrefs.MAX_FLICK_THRESHOLD_DP)
        )

    var keymapRevision: Int
        get() = getSnapshot()?.getInt(KeyboardPrefs.KEY_KEYMAP_REVISION, 0) ?: 0
        set(value) = putInt(KeyboardPrefs.KEY_KEYMAP_REVISION, value)

    fun bumpKeymapRevision() {
        invalidateCache()
        callProvider(PrefsProvider.METHOD_BUMP_KEYMAP_REVISION, null, null)
    }

    fun resetSection(section: String) {
        invalidateCache()
        callProvider(PrefsProvider.METHOD_RESET_SECTION, section, null)
    }

    fun exportProfileJson(): String {
        val res = callProvider(PrefsProvider.METHOD_EXPORT_PROFILE, null, null)
        return res?.getString(PrefsProvider.EXTRA_VALUE) ?: ""
    }

    fun importProfileJson(json: String): Boolean {
        invalidateCache()
        val extras = Bundle(1).apply { putString(PrefsProvider.EXTRA_VALUE, json) }
        val res = callProvider(PrefsProvider.METHOD_IMPORT_PROFILE, null, extras)
        return res?.getBoolean(PrefsProvider.EXTRA_VALUE, false) ?: false
    }

    private fun sanitizeClipboardAutoClearMinutes(minutes: Int): Int = when (minutes) {
        KeyboardPrefs.CLIP_AUTO_CLEAR_15M,
        KeyboardPrefs.CLIP_AUTO_CLEAR_30M,
        KeyboardPrefs.CLIP_AUTO_CLEAR_60M -> minutes
        else -> KeyboardPrefs.CLIP_AUTO_CLEAR_OFF
    }

    fun addLanguage(langId: String) {
        invalidateCache()
        callProvider(PrefsProvider.METHOD_ADD_LANGUAGE, langId, null)
    }

    fun removeLanguage(langId: String): Boolean {
        invalidateCache()
        val res = callProvider(PrefsProvider.METHOD_REMOVE_LANGUAGE, langId, null)
        return res?.getBoolean(PrefsProvider.EXTRA_REMOVED, false) ?: false
    }

    fun importDictionary(dictKey: String, content: String): Int {
        invalidateCache()
        return try {
            val extras = Bundle(1).apply { putString(PrefsProvider.EXTRA_CONTENT, content) }
            val res = resolver.call(
                PrefsProvider.CONTENT_URI,
                PrefsProvider.METHOD_IMPORT_DICT,
                dictKey,
                extras
            )
            res?.getInt(PrefsProvider.EXTRA_COUNT, 0) ?: 0
        } catch (_: TransactionTooLargeException) {
            // Large offline wordlist fallback: write directly to shared app filesDir, then notify IME to reload
            val count = SuggestionManager.importCustomDictionary(appContext, dictKey, content)
            val extras = Bundle(2).apply {
                putBoolean(PrefsProvider.EXTRA_FILE_WRITTEN, true)
                putInt(PrefsProvider.EXTRA_COUNT, count)
            }
            callProvider(PrefsProvider.METHOD_IMPORT_DICT, dictKey, extras)
            count
        } catch (_: Exception) {
            0
        }
    }

    fun clearAllUserData() {
        invalidateCache()
        callProvider(PrefsProvider.METHOD_CLEAR_USER_DATA, null, null)
    }

    val packsRevision: Int
        get() = getSnapshot()?.getInt(KeyboardPrefs.KEY_PACKS_REVISION, 0) ?: 0

    fun hasCustomDictionary(dictKey: String): Boolean {
        val res = callProvider(PrefsProvider.METHOD_HAS_CUSTOM_DICT, dictKey, null)
        return res?.getBoolean(PrefsProvider.EXTRA_EXISTS, false) ?: false
    }

    fun installLanguagePack(zipFile: File, autoEnable: Boolean = true): PackInstallResult {
        invalidateCache()
        val extras = Bundle(1).apply {
            putBoolean(PrefsProvider.EXTRA_AUTO_ENABLE, autoEnable)
        }
        val res = callProvider(PrefsProvider.METHOD_INSTALL_PACK, zipFile.absolutePath, extras)
            ?: return PackInstallResult(
                success = false,
                packId = null,
                displayName = null,
                error = "Unable to reach IME provider"
            )
        return PackInstallResult(
            success = res.getBoolean(PrefsProvider.EXTRA_SUCCESS, false),
            packId = res.getString(PrefsProvider.EXTRA_PACK_ID),
            displayName = res.getString(PrefsProvider.EXTRA_DISPLAY_NAME),
            error = res.getString(PrefsProvider.EXTRA_ERROR)
        )
    }

    fun uninstallLanguagePack(packId: String): Boolean {
        invalidateCache()
        val res = callProvider(PrefsProvider.METHOD_UNINSTALL_PACK, packId, null)
        return res?.getBoolean(PrefsProvider.EXTRA_REMOVED, false) ?: false
    }

    fun hasPackDictionary(dictKey: String): Boolean {
        val res = callProvider(PrefsProvider.METHOD_HAS_PACK_DICT, dictKey, null)
        return res?.getBoolean(PrefsProvider.EXTRA_EXISTS, false) ?: false
    }
}
