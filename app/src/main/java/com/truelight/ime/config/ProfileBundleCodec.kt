package com.truelight.ime.config

import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline JSON profile bundle exporter/importer for all True Light Keyboard user preferences.
 * Zero external dependencies (uses Android platform org.json).
 */
object ProfileBundleCodec {

    const val FORMAT_VERSION = 1

    private const val KEY_FORMAT_VERSION = "formatVersion"
    private const val KEY_TYPING = "typing"
    private const val KEY_GESTURES = "gestures"
    private const val KEY_TOOLBAR = "toolbar"
    private const val KEY_SNIPPETS = "snippets"
    private const val KEY_STYLE = "style"
    private const val KEY_ANIMATION = "animation"
    private const val KEY_FEEDBACK = "feedback"
    private const val KEY_CLIPBOARD = "clipboard"
    private const val KEY_KEYMAP = "keymap"

    fun export(prefs: KeyboardPrefs): String {
        val root = JSONObject()
        root.put(KEY_FORMAT_VERSION, FORMAT_VERSION)

        val typing = JSONObject().apply {
            val langs = JSONArray()
            for (lang in prefs.enabledLanguages) {
                langs.put(lang)
            }
            put(KeyboardPrefs.KEY_ENABLED_LANGUAGES, langs)
            put(KeyboardPrefs.KEY_ACTIVE_LANGUAGE, prefs.activeLanguageId)
            put(KeyboardPrefs.KEY_SUGGESTIONS_ENABLED, prefs.suggestionsEnabled)
            put(KeyboardPrefs.KEY_AUTO_CORRECT_ENABLED, prefs.autoCorrectEnabled)
            put(KeyboardPrefs.KEY_AUTO_CAPS, prefs.autoCapsEnabled)
            put(KeyboardPrefs.KEY_DOUBLE_SPACE_PERIOD, prefs.doubleSpacePeriodEnabled)
            put(KeyboardPrefs.KEY_SMART_PUNCTUATION, prefs.smartPunctuationEnabled)
            put(KeyboardPrefs.KEY_VI_MODERN_TONE, prefs.vietnameseModernTone)
            put(KeyboardPrefs.KEY_VI_AUTO_RESTORE, prefs.viAutoRestoreEnabled)
            put(KeyboardPrefs.KEY_DYNAMIC_HITBOX, prefs.dynamicHitboxEnabled)
            put(KeyboardPrefs.KEY_BACKSPACE_RECOMPOSE, prefs.backspaceRecomposeEnabled)
        }
        root.put(KEY_TYPING, typing)

        val gestures = JSONObject().apply {
            put(KeyboardPrefs.KEY_SPACE_CURSOR_GLIDE, prefs.spaceCursorGlideEnabled)
            put(KeyboardPrefs.KEY_SPACE_LONG_PRESS_LANG, prefs.spaceLongPressLangEnabled)
            put(KeyboardPrefs.KEY_SWIPE_DELETE_WORD, prefs.swipeDeleteWordEnabled)
            put(KeyboardPrefs.KEY_LONG_PRESS_SYMBOLS, prefs.longPressSymbols)
            put(KeyboardPrefs.KEY_LONG_PRESS_ENTER_ACTION, prefs.longPressEnterAction)
            put(KeyboardPrefs.KEY_LONG_PRESS_DELAY_MS, prefs.longPressDelayMs)
            put(KeyboardPrefs.KEY_CURSOR_SENSITIVITY_DP, prefs.cursorSensitivityDp)
            put(KeyboardPrefs.KEY_GESTURE_SPACE_SWIPE, prefs.gestureSpaceSwipe)
            put(KeyboardPrefs.KEY_GESTURE_SWIPE_UP, prefs.gestureSwipeUp)
            put(KeyboardPrefs.KEY_GESTURE_SWIPE_DOWN, prefs.gestureSwipeDown)
        }
        root.put(KEY_GESTURES, gestures)

        val toolbar = JSONObject().apply {
            put(KeyboardPrefs.KEY_SHOW_TOP_UTILITY_BAR, prefs.showTopUtilityBar)
            put(KeyboardPrefs.KEY_TOOLBAR_ORDER, prefs.toolbarOrder)
            put(KeyboardPrefs.KEY_EMOJI_BUTTON_MODE, prefs.emojiButtonMode)
            put(KeyboardPrefs.KEY_SHOW_EMOJI_KEY, prefs.showEmojiKey)
            put(KeyboardPrefs.KEY_SHOW_SETTINGS_KEY, prefs.showSettingsKey)
            put(KeyboardPrefs.KEY_SHOW_COMMA_KEY, prefs.showCommaKey)
            put(KeyboardPrefs.KEY_SHOW_PERIOD_KEY, prefs.showPeriodKey)
            put(KeyboardPrefs.KEY_SHOW_NUMBER_ROW, prefs.showNumberRow)
            put(KeyboardPrefs.KEY_SHOW_SUB_LABELS, prefs.showSubLabels)
            put(KeyboardPrefs.KEY_ONE_HANDED_MODE, prefs.oneHandedMode)
        }
        root.put(KEY_TOOLBAR, toolbar)

        val snippets = JSONObject().apply {
            put(KeyboardPrefs.KEY_SNIPPETS_ENABLED, prefs.snippetsEnabled)
            put(KeyboardPrefs.KEY_SNIPPETS_JSON, prefs.snippetsJson)
        }
        root.put(KEY_SNIPPETS, snippets)

        val style = JSONObject().apply {
            put(KeyboardPrefs.KEY_THEME_MODE, prefs.themeMode)
            put(KeyboardPrefs.KEY_KEYBOARD_HEIGHT_DP, prefs.keyboardHeightDp)
            put(KeyboardPrefs.KEY_CUSTOM_CSS_ENABLED, prefs.customCssEnabled)
            put(KeyboardPrefs.KEY_CUSTOM_CSS, prefs.customCss)
            put(KeyboardPrefs.KEY_KEY_POPUP_ENABLED, prefs.keyPopupEnabled)
        }
        root.put(KEY_STYLE, style)

        val animation = JSONObject().apply {
            put(KeyboardPrefs.KEY_KEYPRESS_ANIMATION, prefs.keypressAnimationEnabled)
            put(KeyboardPrefs.KEY_ANIM_PRESET, prefs.animPreset)
            put(KeyboardPrefs.KEY_ANIM_DURATION_MS, prefs.animDurationMs)
            put(KeyboardPrefs.KEY_ANIM_SCALE_DEPTH, prefs.animScaleDepth)
            put(KeyboardPrefs.KEY_ANIM_BOUNCE, prefs.animBounce)
            put(KeyboardPrefs.KEY_ANIM_RIPPLE, prefs.animRippleEnabled)
            put(KeyboardPrefs.KEY_ANIM_POPUP_FADE, prefs.animPopupFadeEnabled)
            put(KeyboardPrefs.KEY_ANIM_PANEL_TRANSITION, prefs.animPanelTransitionEnabled)
        }
        root.put(KEY_ANIMATION, animation)

        val feedback = JSONObject().apply {
            put(KeyboardPrefs.KEY_HAPTIC_ENABLED, prefs.hapticEnabled)
            put(KeyboardPrefs.KEY_HAPTIC_STRENGTH, prefs.hapticStrength)
            put(KeyboardPrefs.KEY_SOUND_ENABLED, prefs.soundEnabled)
            put(KeyboardPrefs.KEY_SOUND_PROFILE, prefs.soundProfile)
            put(KeyboardPrefs.KEY_SOUND_VOLUME, prefs.soundVolume)
        }
        root.put(KEY_FEEDBACK, feedback)

        val clipboard = JSONObject().apply {
            put(KeyboardPrefs.KEY_CLIPBOARD_ENABLED, prefs.clipboardEnabled)
            put(KeyboardPrefs.KEY_CLIPBOARD_AUTO_CLEAR_MIN, prefs.clipboardAutoClearMinutes)
            put(KeyboardPrefs.KEY_SCREENSHOT_CLIPBOARD, prefs.screenshotClipboardEnabled)
            put(KeyboardPrefs.KEY_AGGRESSIVE_STANDBY_TRIM, prefs.aggressiveStandbyTrimEnabled)
        }
        root.put(KEY_CLIPBOARD, clipboard)

        val keymap = JSONObject().apply {
            put(KeyboardPrefs.KEY_KEYMAP_ENABLED, prefs.keymapEnabled)
            put(KeyboardPrefs.KEY_KEYMAP_OVERRIDES_JSON, prefs.keymapOverridesJson)
            put(KeyboardPrefs.KEY_CUSTOM_LAYERS_JSON, prefs.customLayersJson)
            put(KeyboardPrefs.KEY_FLICK_ENABLED, prefs.flickEnabled)
            put(KeyboardPrefs.KEY_FLICK_THRESHOLD_DP, prefs.flickThresholdDp)
        }
        root.put(KEY_KEYMAP, keymap)

        return root.toString(2)
    }

    fun import(prefs: KeyboardPrefs, json: String): Boolean {
        if (json.isBlank()) return false
        return try {
            val root = JSONObject(json)
            val version = root.optInt(KEY_FORMAT_VERSION, -1)
            if (version < 1 || version > FORMAT_VERSION) return false

            root.optJSONObject(KEY_TYPING)?.let { obj ->
                if (obj.has(KeyboardPrefs.KEY_ENABLED_LANGUAGES)) {
                    val langsArr = obj.optJSONArray(KeyboardPrefs.KEY_ENABLED_LANGUAGES)
                    if (langsArr != null && langsArr.length() > 0) {
                        val list = ArrayList<String>(langsArr.length())
                        for (i in 0 until langsArr.length()) {
                            val lang = langsArr.optString(i, "").trim()
                            if (lang.isNotEmpty()) list.add(lang)
                        }
                        if (list.isNotEmpty()) {
                            prefs.enabledLanguages = list
                        }
                    } else {
                        val raw = obj.optString(KeyboardPrefs.KEY_ENABLED_LANGUAGES, "")
                        if (raw.isNotBlank()) {
                            prefs.enabledLanguages = raw.split(",")
                        }
                    }
                }
                if (obj.has(KeyboardPrefs.KEY_ACTIVE_LANGUAGE)) {
                    val active = obj.optString(KeyboardPrefs.KEY_ACTIVE_LANGUAGE, "").trim()
                    if (active.isNotEmpty()) prefs.activeLanguageId = active
                }
                if (obj.has(KeyboardPrefs.KEY_SUGGESTIONS_ENABLED)) {
                    prefs.suggestionsEnabled = obj.optBoolean(KeyboardPrefs.KEY_SUGGESTIONS_ENABLED, true)
                }
                if (obj.has(KeyboardPrefs.KEY_AUTO_CORRECT_ENABLED)) {
                    prefs.autoCorrectEnabled = obj.optBoolean(KeyboardPrefs.KEY_AUTO_CORRECT_ENABLED, false)
                }
                if (obj.has(KeyboardPrefs.KEY_AUTO_CAPS)) {
                    prefs.autoCapsEnabled = obj.optBoolean(KeyboardPrefs.KEY_AUTO_CAPS, true)
                }
                if (obj.has(KeyboardPrefs.KEY_DOUBLE_SPACE_PERIOD)) {
                    prefs.doubleSpacePeriodEnabled = obj.optBoolean(KeyboardPrefs.KEY_DOUBLE_SPACE_PERIOD, true)
                }
                if (obj.has(KeyboardPrefs.KEY_SMART_PUNCTUATION)) {
                    prefs.smartPunctuationEnabled = obj.optBoolean(KeyboardPrefs.KEY_SMART_PUNCTUATION, true)
                }
                if (obj.has(KeyboardPrefs.KEY_VI_MODERN_TONE)) {
                    prefs.vietnameseModernTone = obj.optBoolean(KeyboardPrefs.KEY_VI_MODERN_TONE, false)
                }
                if (obj.has(KeyboardPrefs.KEY_VI_AUTO_RESTORE)) {
                    prefs.viAutoRestoreEnabled = obj.optBoolean(KeyboardPrefs.KEY_VI_AUTO_RESTORE, true)
                }
                if (obj.has(KeyboardPrefs.KEY_DYNAMIC_HITBOX)) {
                    prefs.dynamicHitboxEnabled = obj.optBoolean(KeyboardPrefs.KEY_DYNAMIC_HITBOX, true)
                }
                if (obj.has(KeyboardPrefs.KEY_BACKSPACE_RECOMPOSE)) {
                    prefs.backspaceRecomposeEnabled = obj.optBoolean(KeyboardPrefs.KEY_BACKSPACE_RECOMPOSE, true)
                }
            }

            root.optJSONObject(KEY_GESTURES)?.let { obj ->
                if (obj.has(KeyboardPrefs.KEY_SPACE_CURSOR_GLIDE)) {
                    prefs.spaceCursorGlideEnabled = obj.optBoolean(KeyboardPrefs.KEY_SPACE_CURSOR_GLIDE, true)
                }
                if (obj.has(KeyboardPrefs.KEY_SPACE_LONG_PRESS_LANG)) {
                    prefs.spaceLongPressLangEnabled = obj.optBoolean(KeyboardPrefs.KEY_SPACE_LONG_PRESS_LANG, true)
                }
                if (obj.has(KeyboardPrefs.KEY_SWIPE_DELETE_WORD)) {
                    prefs.swipeDeleteWordEnabled = obj.optBoolean(KeyboardPrefs.KEY_SWIPE_DELETE_WORD, true)
                }
                if (obj.has(KeyboardPrefs.KEY_LONG_PRESS_SYMBOLS)) {
                    prefs.longPressSymbols = obj.optBoolean(KeyboardPrefs.KEY_LONG_PRESS_SYMBOLS, true)
                }
                if (obj.has(KeyboardPrefs.KEY_LONG_PRESS_ENTER_ACTION)) {
                    prefs.longPressEnterAction = obj.optInt(
                        KeyboardPrefs.KEY_LONG_PRESS_ENTER_ACTION,
                        KeyboardPrefs.ENTER_LONG_PRESS_POPUP
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_LONG_PRESS_DELAY_MS)) {
                    prefs.longPressDelayMs = obj.optInt(
                        KeyboardPrefs.KEY_LONG_PRESS_DELAY_MS,
                        KeyboardPrefs.DEFAULT_LONG_PRESS_MS
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_CURSOR_SENSITIVITY_DP)) {
                    prefs.cursorSensitivityDp = obj.optInt(
                        KeyboardPrefs.KEY_CURSOR_SENSITIVITY_DP,
                        KeyboardPrefs.DEFAULT_CURSOR_SENSITIVITY_DP
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_GESTURE_SPACE_SWIPE)) {
                    prefs.gestureSpaceSwipe = obj.optInt(
                        KeyboardPrefs.KEY_GESTURE_SPACE_SWIPE,
                        KeyboardPrefs.DEFAULT_GESTURE_SPACE_SWIPE
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_GESTURE_SWIPE_UP)) {
                    prefs.gestureSwipeUp = obj.optInt(
                        KeyboardPrefs.KEY_GESTURE_SWIPE_UP,
                        KeyboardPrefs.DEFAULT_GESTURE_SWIPE_UP
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_GESTURE_SWIPE_DOWN)) {
                    prefs.gestureSwipeDown = obj.optInt(
                        KeyboardPrefs.KEY_GESTURE_SWIPE_DOWN,
                        KeyboardPrefs.DEFAULT_GESTURE_SWIPE_DOWN
                    )
                }
            }

            root.optJSONObject(KEY_TOOLBAR)?.let { obj ->
                if (obj.has(KeyboardPrefs.KEY_SHOW_TOP_UTILITY_BAR)) {
                    prefs.showTopUtilityBar = obj.optBoolean(KeyboardPrefs.KEY_SHOW_TOP_UTILITY_BAR, true)
                }
                if (obj.has(KeyboardPrefs.KEY_TOOLBAR_ORDER)) {
                    prefs.toolbarOrder = obj.optString(
                        KeyboardPrefs.KEY_TOOLBAR_ORDER,
                        KeyboardPrefs.DEFAULT_TOOLBAR_ORDER
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_EMOJI_BUTTON_MODE)) {
                    prefs.emojiButtonMode = obj.optInt(
                        KeyboardPrefs.KEY_EMOJI_BUTTON_MODE,
                        KeyboardPrefs.EMOJI_BTN_TOP_BAR
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_SHOW_EMOJI_KEY)) {
                    prefs.showEmojiKey = obj.optBoolean(KeyboardPrefs.KEY_SHOW_EMOJI_KEY, false)
                }
                if (obj.has(KeyboardPrefs.KEY_SHOW_SETTINGS_KEY)) {
                    prefs.showSettingsKey = obj.optBoolean(KeyboardPrefs.KEY_SHOW_SETTINGS_KEY, true)
                }
                if (obj.has(KeyboardPrefs.KEY_SHOW_COMMA_KEY)) {
                    prefs.showCommaKey = obj.optBoolean(KeyboardPrefs.KEY_SHOW_COMMA_KEY, true)
                }
                if (obj.has(KeyboardPrefs.KEY_SHOW_PERIOD_KEY)) {
                    prefs.showPeriodKey = obj.optBoolean(KeyboardPrefs.KEY_SHOW_PERIOD_KEY, true)
                }
                if (obj.has(KeyboardPrefs.KEY_SHOW_NUMBER_ROW)) {
                    prefs.showNumberRow = obj.optBoolean(KeyboardPrefs.KEY_SHOW_NUMBER_ROW, false)
                }
                if (obj.has(KeyboardPrefs.KEY_SHOW_SUB_LABELS)) {
                    prefs.showSubLabels = obj.optBoolean(KeyboardPrefs.KEY_SHOW_SUB_LABELS, true)
                }
                if (obj.has(KeyboardPrefs.KEY_ONE_HANDED_MODE)) {
                    prefs.oneHandedMode = obj.optInt(
                        KeyboardPrefs.KEY_ONE_HANDED_MODE,
                        KeyboardPrefs.ONE_HANDED_OFF
                    )
                }
            }

            root.optJSONObject(KEY_SNIPPETS)?.let { obj ->
                if (obj.has(KeyboardPrefs.KEY_SNIPPETS_ENABLED)) {
                    prefs.snippetsEnabled = obj.optBoolean(
                        KeyboardPrefs.KEY_SNIPPETS_ENABLED,
                        KeyboardPrefs.DEFAULT_SNIPPETS_ENABLED
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_SNIPPETS_JSON)) {
                    val rawSnippets = obj.optString(
                        KeyboardPrefs.KEY_SNIPPETS_JSON,
                        KeyboardPrefs.DEFAULT_SNIPPETS_JSON
                    )
                    // Normalize via SnippetManager to guarantee valid JSON array
                    val parsed = SnippetManager.parse(rawSnippets)
                    prefs.snippetsJson = SnippetManager.serialize(parsed)
                }
            }

            root.optJSONObject(KEY_STYLE)?.let { obj ->
                if (obj.has(KeyboardPrefs.KEY_THEME_MODE)) {
                    prefs.themeMode = obj.optInt(KeyboardPrefs.KEY_THEME_MODE, KeyboardPrefs.THEME_SYSTEM)
                }
                if (obj.has(KeyboardPrefs.KEY_KEYBOARD_HEIGHT_DP)) {
                    prefs.keyboardHeightDp = obj.optInt(
                        KeyboardPrefs.KEY_KEYBOARD_HEIGHT_DP,
                        KeyboardPrefs.DEFAULT_HEIGHT_DP
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_CUSTOM_CSS_ENABLED)) {
                    prefs.customCssEnabled = obj.optBoolean(KeyboardPrefs.KEY_CUSTOM_CSS_ENABLED, false)
                }
                if (obj.has(KeyboardPrefs.KEY_CUSTOM_CSS)) {
                    prefs.customCss = obj.optString(KeyboardPrefs.KEY_CUSTOM_CSS, "")
                }
                if (obj.has(KeyboardPrefs.KEY_KEY_POPUP_ENABLED)) {
                    prefs.keyPopupEnabled = obj.optBoolean(KeyboardPrefs.KEY_KEY_POPUP_ENABLED, true)
                }
            }

            if (root.has(KeyboardPrefs.KEY_CUSTOM_CSS)) {
                prefs.customCss = root.optString(KeyboardPrefs.KEY_CUSTOM_CSS, prefs.customCss)
            }

            root.optJSONObject(KEY_ANIMATION)?.let { obj ->
                if (obj.has(KeyboardPrefs.KEY_KEYPRESS_ANIMATION)) {
                    prefs.keypressAnimationEnabled = obj.optBoolean(KeyboardPrefs.KEY_KEYPRESS_ANIMATION, true)
                }
                if (obj.has(KeyboardPrefs.KEY_ANIM_PRESET)) {
                    prefs.animPreset = obj.optInt(KeyboardPrefs.KEY_ANIM_PRESET, KeyboardPrefs.ANIM_PRESET_BOUNCY)
                }
                if (obj.has(KeyboardPrefs.KEY_ANIM_DURATION_MS)) {
                    prefs.animDurationMs = obj.optInt(
                        KeyboardPrefs.KEY_ANIM_DURATION_MS,
                        KeyboardPrefs.DEFAULT_ANIM_DURATION_MS
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_ANIM_SCALE_DEPTH)) {
                    prefs.animScaleDepth = obj.optInt(
                        KeyboardPrefs.KEY_ANIM_SCALE_DEPTH,
                        KeyboardPrefs.DEFAULT_ANIM_SCALE_DEPTH
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_ANIM_BOUNCE)) {
                    prefs.animBounce = obj.optInt(
                        KeyboardPrefs.KEY_ANIM_BOUNCE,
                        KeyboardPrefs.DEFAULT_ANIM_BOUNCE
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_ANIM_RIPPLE)) {
                    prefs.animRippleEnabled = obj.optBoolean(KeyboardPrefs.KEY_ANIM_RIPPLE, false)
                }
                if (obj.has(KeyboardPrefs.KEY_ANIM_POPUP_FADE)) {
                    prefs.animPopupFadeEnabled = obj.optBoolean(KeyboardPrefs.KEY_ANIM_POPUP_FADE, true)
                }
                if (obj.has(KeyboardPrefs.KEY_ANIM_PANEL_TRANSITION)) {
                    prefs.animPanelTransitionEnabled = obj.optBoolean(KeyboardPrefs.KEY_ANIM_PANEL_TRANSITION, true)
                }
            }

            root.optJSONObject(KEY_FEEDBACK)?.let { obj ->
                if (obj.has(KeyboardPrefs.KEY_HAPTIC_ENABLED)) {
                    prefs.hapticEnabled = obj.optBoolean(KeyboardPrefs.KEY_HAPTIC_ENABLED, true)
                }
                if (obj.has(KeyboardPrefs.KEY_HAPTIC_STRENGTH)) {
                    prefs.hapticStrength = obj.optInt(KeyboardPrefs.KEY_HAPTIC_STRENGTH, KeyboardPrefs.HAPTIC_MEDIUM)
                }
                if (obj.has(KeyboardPrefs.KEY_SOUND_ENABLED)) {
                    prefs.soundEnabled = obj.optBoolean(KeyboardPrefs.KEY_SOUND_ENABLED, false)
                }
                if (obj.has(KeyboardPrefs.KEY_SOUND_PROFILE)) {
                    prefs.soundProfile = obj.optInt(KeyboardPrefs.KEY_SOUND_PROFILE, KeyboardPrefs.SOUND_PROFILE_SOFT)
                }
                if (obj.has(KeyboardPrefs.KEY_SOUND_VOLUME)) {
                    prefs.soundVolume = obj.optInt(KeyboardPrefs.KEY_SOUND_VOLUME, KeyboardPrefs.DEFAULT_SOUND_VOLUME)
                }
            }

            root.optJSONObject(KEY_CLIPBOARD)?.let { obj ->
                if (obj.has(KeyboardPrefs.KEY_CLIPBOARD_ENABLED)) {
                    prefs.clipboardEnabled = obj.optBoolean(KeyboardPrefs.KEY_CLIPBOARD_ENABLED, true)
                }
                if (obj.has(KeyboardPrefs.KEY_CLIPBOARD_AUTO_CLEAR_MIN)) {
                    prefs.clipboardAutoClearMinutes = obj.optInt(
                        KeyboardPrefs.KEY_CLIPBOARD_AUTO_CLEAR_MIN,
                        KeyboardPrefs.CLIP_AUTO_CLEAR_OFF
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_SCREENSHOT_CLIPBOARD)) {
                    prefs.screenshotClipboardEnabled = obj.optBoolean(KeyboardPrefs.KEY_SCREENSHOT_CLIPBOARD, false)
                }
                if (obj.has(KeyboardPrefs.KEY_AGGRESSIVE_STANDBY_TRIM)) {
                    prefs.aggressiveStandbyTrimEnabled = obj.optBoolean(KeyboardPrefs.KEY_AGGRESSIVE_STANDBY_TRIM, true)
                }
            }

            root.optJSONObject(KEY_KEYMAP)?.let { obj ->
                if (obj.has(KeyboardPrefs.KEY_KEYMAP_ENABLED)) {
                    prefs.keymapEnabled = obj.optBoolean(
                        KeyboardPrefs.KEY_KEYMAP_ENABLED,
                        KeyboardPrefs.DEFAULT_KEYMAP_ENABLED
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_KEYMAP_OVERRIDES_JSON)) {
                    val rawOverrides = obj.optString(
                        KeyboardPrefs.KEY_KEYMAP_OVERRIDES_JSON,
                        KeyboardPrefs.DEFAULT_KEYMAP_OVERRIDES_JSON
                    )
                    prefs.keymapOverridesJson = if (rawOverrides.isBlank()) {
                        ""
                    } else {
                        KeymapCodec.serializeOverrides(KeymapCodec.parseOverrides(rawOverrides))
                    }
                }
                if (obj.has(KeyboardPrefs.KEY_CUSTOM_LAYERS_JSON)) {
                    val rawLayers = obj.optString(
                        KeyboardPrefs.KEY_CUSTOM_LAYERS_JSON,
                        KeyboardPrefs.DEFAULT_CUSTOM_LAYERS_JSON
                    )
                    prefs.customLayersJson = if (rawLayers.isBlank()) {
                        ""
                    } else {
                        KeymapCodec.serializeLayers(KeymapCodec.parseLayers(rawLayers))
                    }
                }
                if (obj.has(KeyboardPrefs.KEY_FLICK_ENABLED)) {
                    prefs.flickEnabled = obj.optBoolean(
                        KeyboardPrefs.KEY_FLICK_ENABLED,
                        KeyboardPrefs.DEFAULT_FLICK_ENABLED
                    )
                }
                if (obj.has(KeyboardPrefs.KEY_FLICK_THRESHOLD_DP)) {
                    prefs.flickThresholdDp = obj.optInt(
                        KeyboardPrefs.KEY_FLICK_THRESHOLD_DP,
                        KeyboardPrefs.DEFAULT_FLICK_THRESHOLD_DP
                    )
                }
                prefs.bumpKeymapRevision()
            }

            true
        } catch (_: Exception) {
            false
        }
    }
}
