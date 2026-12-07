package com.truelight.ime.config

import android.content.Context
import android.content.SharedPreferences

/**
 * Central SharedPreferences configuration shared between SettingsActivity and TrueLightIME.
 * Zero external dependencies.
 */
class KeyboardPrefs(context: Context) {

    companion object {
        const val PREFS_NAME = "true_light_prefs"

        const val KEY_ENABLED_LANGUAGES = "enabled_languages"
        const val KEY_ACTIVE_LANGUAGE = "active_language"
        const val KEY_VI_MODERN_TONE = "vi_modern_tone"

        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_KEYBOARD_HEIGHT_DP = "keyboard_height_dp"
        const val KEY_SHOW_NUMBER_ROW = "show_number_row"
        const val KEY_SHOW_SUB_LABELS = "show_sub_labels"
        const val KEY_LONG_PRESS_SYMBOLS = "long_press_symbols"
        const val KEY_HAPTIC_ENABLED = "haptic_enabled"

        const val KEY_SUGGESTIONS_ENABLED = "suggestions_enabled"
        const val KEY_AUTO_CORRECT_ENABLED = "auto_correct_enabled"

        const val GITHUB_RELEASES_URL = "https://github.com/Charonart/True-Light-Keyboard/releases"

        const val KEY_AUTO_CAPS = "auto_caps"
        const val KEY_DOUBLE_SPACE_PERIOD = "double_space_period"
        const val KEY_CLIPBOARD_ENABLED = "clipboard_enabled"
        const val KEY_CUSTOM_CSS_ENABLED = "custom_css_enabled"
        const val KEY_CUSTOM_CSS = "custom_css"
        const val KEY_DICT_REVISION = "dict_revision"
        const val KEY_HISTORY_REVISION = "history_revision"
        const val KEY_PACKS_REVISION = "packs_revision"

        const val KEY_LONG_PRESS_ENTER_ACTION = "long_press_enter_action"
        const val ENTER_LONG_PRESS_NONE = 0
        const val ENTER_LONG_PRESS_EMOJI = 1
        const val ENTER_LONG_PRESS_NEWLINE = 2
        const val ENTER_LONG_PRESS_POPUP = 3

        const val KEY_SHOW_EMOJI_KEY = "show_emoji_key"
        const val KEY_KEYPRESS_ANIMATION = "keypress_animation"

        const val KEY_ANIM_PRESET = "anim_preset"
        const val ANIM_PRESET_CRISP = 0
        const val ANIM_PRESET_BOUNCY = 1
        const val ANIM_PRESET_RIPPLE = 2
        const val ANIM_PRESET_CUSTOM = 3
        const val KEY_ANIM_DURATION_MS = "anim_duration_ms"
        const val MIN_ANIM_DURATION_MS = 50
        const val MAX_ANIM_DURATION_MS = 220
        const val DEFAULT_ANIM_DURATION_MS = 130
        const val KEY_ANIM_SCALE_DEPTH = "anim_scale_depth"
        const val DEFAULT_ANIM_SCALE_DEPTH = 55
        const val KEY_ANIM_BOUNCE = "anim_bounce"
        const val DEFAULT_ANIM_BOUNCE = 55
        const val KEY_ANIM_RIPPLE = "anim_ripple"
        const val KEY_ANIM_POPUP_FADE = "anim_popup_fade"
        const val KEY_ANIM_PANEL_TRANSITION = "anim_panel_transition"

        const val KEY_VI_AUTO_RESTORE = "vi_auto_restore"
        const val KEY_SMART_PUNCTUATION = "smart_punctuation"
        const val KEY_SPACE_CURSOR_GLIDE = "space_cursor_glide"
        const val KEY_SPACE_LONG_PRESS_LANG = "space_long_press_lang"
        const val KEY_SWIPE_DELETE_WORD = "swipe_delete_word"
        const val KEY_LONG_PRESS_DELAY_MS = "long_press_delay_ms"
        const val KEY_KEY_POPUP_ENABLED = "key_popup_enabled"
        const val KEY_SHOW_TOP_UTILITY_BAR = "show_top_utility_bar"
        const val KEY_EMOJI_BUTTON_MODE = "emoji_button_mode"
        const val KEY_SHOW_SETTINGS_KEY = "show_settings_key"
        const val KEY_SHOW_COMMA_KEY = "show_comma_key"
        const val KEY_SHOW_PERIOD_KEY = "show_period_key"
        const val KEY_SOUND_ENABLED = "sound_enabled"
        const val KEY_SOUND_PROFILE = "sound_profile"
        const val SOUND_PROFILE_SOFT = 0
        const val SOUND_PROFILE_THOCK = 1
        const val SOUND_PROFILE_POP = 2
        const val KEY_SOUND_VOLUME = "sound_volume"
        const val DEFAULT_SOUND_VOLUME = 70
        const val MIN_SOUND_VOLUME = 10
        const val MAX_SOUND_VOLUME = 100
        const val KEY_DYNAMIC_HITBOX = "dynamic_hitbox"
        const val KEY_BACKSPACE_RECOMPOSE = "backspace_recompose"
        const val KEY_HAPTIC_STRENGTH = "haptic_strength"

        const val KEY_ONE_HANDED_MODE = "one_handed_mode"
        const val ONE_HANDED_OFF = 0
        const val ONE_HANDED_LEFT = 1
        const val ONE_HANDED_RIGHT = 2

        const val KEY_CLIPBOARD_AUTO_CLEAR_MIN = "clipboard_auto_clear_min"
        const val KEY_SCREENSHOT_CLIPBOARD = "screenshot_clipboard"
        const val CLIP_AUTO_CLEAR_OFF = 0
        const val CLIP_AUTO_CLEAR_15M = 15
        const val CLIP_AUTO_CLEAR_30M = 30
        const val CLIP_AUTO_CLEAR_60M = 60

        const val KEY_AGGRESSIVE_STANDBY_TRIM = "aggressive_standby_trim"

        const val EMOJI_BTN_TOP_BAR = 0
        const val EMOJI_BTN_BOTTOM_ROW = 1
        const val EMOJI_BTN_HIDDEN = 2

        const val HAPTIC_LIGHT = 0
        const val HAPTIC_MEDIUM = 1
        const val HAPTIC_STRONG = 2

        const val MIN_LONG_PRESS_MS = 200
        const val MAX_LONG_PRESS_MS = 600
        const val DEFAULT_LONG_PRESS_MS = 340

        const val THEME_SYSTEM = 0
        const val THEME_DARK = 1
        const val THEME_AMOLED = 2
        const val THEME_LIGHT = 3

        const val DEFAULT_LANGUAGE = "en_us"
        const val DEFAULT_HEIGHT_DP = 230
        const val MIN_HEIGHT_DP = 180
        const val MAX_HEIGHT_DP = 300

        const val SECTION_TYPING = "typing"
        const val SECTION_GESTURES = "gestures"
        const val SECTION_TOOLBAR = "toolbar"
        const val SECTION_SNIPPETS = "snippets"
        const val SECTION_STYLE = "style"
        const val SECTION_IMAGES = "images"
        const val SECTION_FONT = "font"
        const val SECTION_ANIMATION = "animation"
        const val SECTION_FEEDBACK = "feedback"
        const val SECTION_CLIPBOARD = "clipboard"
        const val SECTION_KEYMAP = "keymap"
        const val SECTION_ALL = "all"

        const val KEY_BG_IMAGE_ENABLED = "bg_image_enabled"
        const val DEFAULT_BG_IMAGE_ENABLED = false
        const val KEY_BG_IMAGE_BLUR_DP = "bg_image_blur_dp"
        const val DEFAULT_BG_IMAGE_BLUR_DP = 0
        const val KEY_BG_IMAGE_DIM = "bg_image_dim"
        const val DEFAULT_BG_IMAGE_DIM = 35
        const val KEY_KEY_IMAGE_DIM = "key_image_dim"
        const val DEFAULT_KEY_IMAGE_DIM = 25
        const val KEY_CUSTOM_FONT_NAME = "custom_font_name"
        const val DEFAULT_CUSTOM_FONT_NAME = ""
        const val KEY_THEME_ASSETS_REVISION = "theme_assets_revision"

        const val KEY_SOUND_MODE = "sound_mode"
        const val SOUND_MODE_SYNTH = 0
        const val SOUND_MODE_CUSTOM = 1
        const val DEFAULT_SOUND_MODE = SOUND_MODE_SYNTH
        const val KEY_SOUND_PITCH_HZ = "sound_pitch_hz"
        const val MIN_SOUND_PITCH_HZ = 80
        const val MAX_SOUND_PITCH_HZ = 2400
        const val DEFAULT_SOUND_PITCH_HZ = 420
        const val KEY_SOUND_DECAY_MS = "sound_decay_ms"
        const val MIN_SOUND_DECAY_MS = 8
        const val MAX_SOUND_DECAY_MS = 60
        const val DEFAULT_SOUND_DECAY_MS = 22
        const val KEY_SOUND_CLICK_NOISE = "sound_click_noise"
        const val DEFAULT_SOUND_CLICK_NOISE = 35
        const val KEY_SOUND_PITCH_VARIANCE = "sound_pitch_variance"
        const val DEFAULT_SOUND_PITCH_VARIANCE = 6
        const val KEY_SOUND_MODIFIER_OFFSET = "sound_modifier_offset"
        const val DEFAULT_SOUND_MODIFIER_OFFSET = true
        const val KEY_SOUND_ASSETS_REVISION = "sound_assets_revision"

        const val KEY_HAPTIC_ON_RELEASE = "haptic_on_release"
        const val DEFAULT_HAPTIC_ON_RELEASE = false
        const val KEY_HAPTIC_DURATION_MS = "haptic_duration_ms"
        const val MIN_HAPTIC_DURATION_MS = 1
        const val MAX_HAPTIC_DURATION_MS = 40
        const val DEFAULT_HAPTIC_DURATION_MS = 12

        const val KEY_SNIPPETS_ENABLED = "snippets_enabled"
        const val DEFAULT_SNIPPETS_ENABLED = true
        const val KEY_SNIPPETS_JSON = "snippets_json"
        const val DEFAULT_SNIPPETS_JSON = """[{"t":";date","v":"{{date:dd/MM/yyyy}}"},{"t":";time","v":"{{time:HH:mm}}"},{"t":";clip","v":"{{clip}}"}]"""

        const val KEY_TOOLBAR_ORDER = "toolbar_order"
        const val DEFAULT_TOOLBAR_ORDER = "emoji,search,clipboard,onehanded,cursor,settings"

        const val KEY_CURSOR_SENSITIVITY_DP = "cursor_sensitivity_dp"
        const val MIN_CURSOR_SENSITIVITY_DP = 6
        const val MAX_CURSOR_SENSITIVITY_DP = 24
        const val DEFAULT_CURSOR_SENSITIVITY_DP = 12

        const val KEY_GESTURE_SPACE_SWIPE = "gesture_space_swipe"
        const val KEY_GESTURE_SWIPE_UP = "gesture_swipe_up"
        const val KEY_GESTURE_SWIPE_DOWN = "gesture_swipe_down"
        const val GESTURE_ACTION_NONE = 0
        const val GESTURE_ACTION_CURSOR = 1
        const val GESTURE_ACTION_SWITCH_LANG = 2
        const val GESTURE_ACTION_SHIFT = 3
        const val GESTURE_ACTION_CLIPBOARD = 4
        const val GESTURE_ACTION_EMOJI = 5
        const val GESTURE_ACTION_HIDE_KB = 6
        const val DEFAULT_GESTURE_SPACE_SWIPE = GESTURE_ACTION_CURSOR
        const val DEFAULT_GESTURE_SWIPE_UP = GESTURE_ACTION_NONE
        const val DEFAULT_GESTURE_SWIPE_DOWN = GESTURE_ACTION_NONE

        const val KEY_KEYMAP_ENABLED = "keymap_enabled"
        const val DEFAULT_KEYMAP_ENABLED = true
        const val KEY_KEYMAP_OVERRIDES_JSON = "keymap_overrides_json"
        const val DEFAULT_KEYMAP_OVERRIDES_JSON = ""
        const val KEY_CUSTOM_LAYERS_JSON = "custom_layers_json"
        const val DEFAULT_CUSTOM_LAYERS_JSON = ""
        const val KEY_FLICK_ENABLED = "flick_enabled"
        const val DEFAULT_FLICK_ENABLED = true
        const val KEY_FLICK_THRESHOLD_DP = "flick_threshold_dp"
        const val MIN_FLICK_THRESHOLD_DP = 18
        const val MAX_FLICK_THRESHOLD_DP = 48
        const val DEFAULT_FLICK_THRESHOLD_DP = 26
        const val KEY_KEYMAP_REVISION = "keymap_revision"
    }

    private val appContext: Context = context.applicationContext

    val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var enabledLanguages: List<String>
        get() {
            val raw = prefs.getString(KEY_ENABLED_LANGUAGES, DEFAULT_LANGUAGE) ?: DEFAULT_LANGUAGE
            val list = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            return if (list.isEmpty()) listOf(DEFAULT_LANGUAGE) else list
        }
        set(value) {
            val clean = value.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val finalList = if (clean.isEmpty()) listOf(DEFAULT_LANGUAGE) else clean
            prefs.edit().putString(KEY_ENABLED_LANGUAGES, finalList.joinToString(",")).apply()
            if (activeLanguageId !in finalList) {
                activeLanguageId = finalList.first()
            }
        }

    var activeLanguageId: String
        get() {
            val active = prefs.getString(KEY_ACTIVE_LANGUAGE, DEFAULT_LANGUAGE) ?: DEFAULT_LANGUAGE
            val enabled = enabledLanguages
            return if (active in enabled) active else enabled.first()
        }
        set(value) {
            prefs.edit().putString(KEY_ACTIVE_LANGUAGE, value).apply()
        }

    fun addLanguage(langId: String) {
        val list = enabledLanguages.toMutableList()
        if (langId !in list) {
            list.add(langId)
            enabledLanguages = list
        }
    }

    fun removeLanguage(langId: String): Boolean {
        val list = enabledLanguages.toMutableList()
        if (list.size <= 1) return false
        val removed = list.remove(langId)
        if (removed) {
            enabledLanguages = list
        }
        return removed
    }

    fun forceRemoveLanguage(langId: String): Boolean {
        val list = enabledLanguages.toMutableList()
        val removed = list.remove(langId)
        if (removed) {
            enabledLanguages = if (list.isEmpty()) listOf(DEFAULT_LANGUAGE) else list
        }
        return removed
    }

    fun cycleNextLanguage(): String {
        val list = enabledLanguages
        if (list.size <= 1) return list.first()
        val idx = list.indexOf(activeLanguageId)
        val next = list[(idx + 1) % list.size]
        activeLanguageId = next
        return next
    }

    /** false = old style (hòa, thúy), true = modern style (hoà, thuý) */
    var vietnameseModernTone: Boolean
        get() = prefs.getBoolean(KEY_VI_MODERN_TONE, false)
        set(value) = prefs.edit().putBoolean(KEY_VI_MODERN_TONE, value).apply()

    var themeMode: Int
        get() = prefs.getInt(KEY_THEME_MODE, THEME_SYSTEM)
        set(value) = prefs.edit().putInt(KEY_THEME_MODE, value).apply()

    var keyboardHeightDp: Int
        get() = prefs.getInt(KEY_KEYBOARD_HEIGHT_DP, DEFAULT_HEIGHT_DP).coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)
        set(value) = prefs.edit().putInt(KEY_KEYBOARD_HEIGHT_DP, value.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)).apply()

    var showNumberRow: Boolean
        get() = prefs.getBoolean(KEY_SHOW_NUMBER_ROW, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_NUMBER_ROW, value).apply()

    var showSubLabels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SUB_LABELS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_SUB_LABELS, value).apply()

    var longPressSymbols: Boolean
        get() = prefs.getBoolean(KEY_LONG_PRESS_SYMBOLS, true)
        set(value) = prefs.edit().putBoolean(KEY_LONG_PRESS_SYMBOLS, value).apply()

    var hapticEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, value).apply()

    /** Toggle 1: Show suggestion strip & load dictionary (turn OFF for zero dictionary RAM) */
    var suggestionsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SUGGESTIONS_ENABLED, true)
        set(value) {
            val editor = prefs.edit().putBoolean(KEY_SUGGESTIONS_ENABLED, value)
            if (!value) {
                editor.putBoolean(KEY_AUTO_CORRECT_ENABLED, false)
            }
            editor.apply()
        }

    /** Toggle 2: Automatically replace typos on Space (requires suggestionsEnabled == true) */
    var autoCorrectEnabled: Boolean
        get() = suggestionsEnabled && prefs.getBoolean(KEY_AUTO_CORRECT_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_CORRECT_ENABLED, value && suggestionsEnabled).apply()

    var autoCapsEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CAPS, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_CAPS, value).apply()

    var doubleSpacePeriodEnabled: Boolean
        get() = prefs.getBoolean(KEY_DOUBLE_SPACE_PERIOD, true)
        set(value) = prefs.edit().putBoolean(KEY_DOUBLE_SPACE_PERIOD, value).apply()

    var clipboardEnabled: Boolean
        get() = prefs.getBoolean(KEY_CLIPBOARD_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_CLIPBOARD_ENABLED, value).apply()

    var customCssEnabled: Boolean
        get() = prefs.getBoolean(KEY_CUSTOM_CSS_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_CUSTOM_CSS_ENABLED, value).apply()

    var customCss: String
        get() = prefs.getString(KEY_CUSTOM_CSS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_CSS, value).apply()

    var dictRevision: Int
        get() = prefs.getInt(KEY_DICT_REVISION, 0)
        set(value) = prefs.edit().putInt(KEY_DICT_REVISION, value).apply()

    fun bumpDictRevision() {
        dictRevision = dictRevision + 1
    }

    var historyRevision: Int
        get() = prefs.getInt(KEY_HISTORY_REVISION, 0)
        set(value) = prefs.edit().putInt(KEY_HISTORY_REVISION, value).apply()

    fun bumpHistoryRevision() {
        historyRevision = historyRevision + 1
    }

    var packsRevision: Int
        get() = prefs.getInt(KEY_PACKS_REVISION, 0)
        set(value) = prefs.edit().putInt(KEY_PACKS_REVISION, value).apply()

    fun bumpPacksRevision() {
        packsRevision = packsRevision + 1
    }

    var longPressEnterAction: Int
        get() = prefs.getInt(KEY_LONG_PRESS_ENTER_ACTION, ENTER_LONG_PRESS_POPUP)
            .coerceIn(ENTER_LONG_PRESS_NONE, ENTER_LONG_PRESS_POPUP)
        set(value) = prefs.edit()
            .putInt(KEY_LONG_PRESS_ENTER_ACTION, value.coerceIn(ENTER_LONG_PRESS_NONE, ENTER_LONG_PRESS_POPUP))
            .apply()

    var showEmojiKey: Boolean
        get() = prefs.getBoolean(KEY_SHOW_EMOJI_KEY, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_EMOJI_KEY, value).apply()

    var keypressAnimationEnabled: Boolean
        get() = prefs.getBoolean(KEY_KEYPRESS_ANIMATION, true)
        set(value) = prefs.edit().putBoolean(KEY_KEYPRESS_ANIMATION, value).apply()

    var animPreset: Int
        get() = prefs.getInt(KEY_ANIM_PRESET, ANIM_PRESET_BOUNCY)
            .coerceIn(ANIM_PRESET_CRISP, ANIM_PRESET_CUSTOM)
        set(value) = prefs.edit()
            .putInt(KEY_ANIM_PRESET, value.coerceIn(ANIM_PRESET_CRISP, ANIM_PRESET_CUSTOM))
            .apply()

    var animDurationMs: Int
        get() = prefs.getInt(KEY_ANIM_DURATION_MS, DEFAULT_ANIM_DURATION_MS)
            .coerceIn(MIN_ANIM_DURATION_MS, MAX_ANIM_DURATION_MS)
        set(value) = prefs.edit()
            .putInt(KEY_ANIM_DURATION_MS, value.coerceIn(MIN_ANIM_DURATION_MS, MAX_ANIM_DURATION_MS))
            .apply()

    var animScaleDepth: Int
        get() = prefs.getInt(KEY_ANIM_SCALE_DEPTH, DEFAULT_ANIM_SCALE_DEPTH)
            .coerceIn(0, 100)
        set(value) = prefs.edit()
            .putInt(KEY_ANIM_SCALE_DEPTH, value.coerceIn(0, 100))
            .apply()

    var animBounce: Int
        get() = prefs.getInt(KEY_ANIM_BOUNCE, DEFAULT_ANIM_BOUNCE)
            .coerceIn(0, 100)
        set(value) = prefs.edit()
            .putInt(KEY_ANIM_BOUNCE, value.coerceIn(0, 100))
            .apply()

    var animRippleEnabled: Boolean
        get() = prefs.getBoolean(KEY_ANIM_RIPPLE, false)
        set(value) = prefs.edit().putBoolean(KEY_ANIM_RIPPLE, value).apply()

    var animPopupFadeEnabled: Boolean
        get() = prefs.getBoolean(KEY_ANIM_POPUP_FADE, true)
        set(value) = prefs.edit().putBoolean(KEY_ANIM_POPUP_FADE, value).apply()

    var animPanelTransitionEnabled: Boolean
        get() = prefs.getBoolean(KEY_ANIM_PANEL_TRANSITION, true)
        set(value) = prefs.edit().putBoolean(KEY_ANIM_PANEL_TRANSITION, value).apply()

    var viAutoRestoreEnabled: Boolean
        get() = prefs.getBoolean(KEY_VI_AUTO_RESTORE, true)
        set(value) = prefs.edit().putBoolean(KEY_VI_AUTO_RESTORE, value).apply()

    var smartPunctuationEnabled: Boolean
        get() = prefs.getBoolean(KEY_SMART_PUNCTUATION, true)
        set(value) = prefs.edit().putBoolean(KEY_SMART_PUNCTUATION, value).apply()

    var spaceCursorGlideEnabled: Boolean
        get() = prefs.getBoolean(KEY_SPACE_CURSOR_GLIDE, true)
        set(value) = prefs.edit().putBoolean(KEY_SPACE_CURSOR_GLIDE, value).apply()

    var spaceLongPressLangEnabled: Boolean
        get() = prefs.getBoolean(KEY_SPACE_LONG_PRESS_LANG, true)
        set(value) = prefs.edit().putBoolean(KEY_SPACE_LONG_PRESS_LANG, value).apply()

    var swipeDeleteWordEnabled: Boolean
        get() = prefs.getBoolean(KEY_SWIPE_DELETE_WORD, true)
        set(value) = prefs.edit().putBoolean(KEY_SWIPE_DELETE_WORD, value).apply()

    var longPressDelayMs: Int
        get() = prefs.getInt(KEY_LONG_PRESS_DELAY_MS, DEFAULT_LONG_PRESS_MS)
            .coerceIn(MIN_LONG_PRESS_MS, MAX_LONG_PRESS_MS)
        set(value) = prefs.edit()
            .putInt(KEY_LONG_PRESS_DELAY_MS, value.coerceIn(MIN_LONG_PRESS_MS, MAX_LONG_PRESS_MS))
            .apply()

    var keyPopupEnabled: Boolean
        get() = prefs.getBoolean(KEY_KEY_POPUP_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_KEY_POPUP_ENABLED, value).apply()

    var showTopUtilityBar: Boolean
        get() = prefs.getBoolean(KEY_SHOW_TOP_UTILITY_BAR, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_TOP_UTILITY_BAR, value).apply()

    var emojiButtonMode: Int
        get() {
            if (!prefs.contains(KEY_EMOJI_BUTTON_MODE) && prefs.getBoolean(KEY_SHOW_EMOJI_KEY, false)) {
                return EMOJI_BTN_BOTTOM_ROW
            }
            return prefs.getInt(KEY_EMOJI_BUTTON_MODE, EMOJI_BTN_TOP_BAR)
                .coerceIn(EMOJI_BTN_TOP_BAR, EMOJI_BTN_HIDDEN)
        }
        set(value) = prefs.edit()
            .putInt(KEY_EMOJI_BUTTON_MODE, value.coerceIn(EMOJI_BTN_TOP_BAR, EMOJI_BTN_HIDDEN))
            .apply()

    var showSettingsKey: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SETTINGS_KEY, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_SETTINGS_KEY, value).apply()

    var showCommaKey: Boolean
        get() = prefs.getBoolean(KEY_SHOW_COMMA_KEY, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_COMMA_KEY, value).apply()

    var showPeriodKey: Boolean
        get() = prefs.getBoolean(KEY_SHOW_PERIOD_KEY, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_PERIOD_KEY, value).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    var soundProfile: Int
        get() = prefs.getInt(KEY_SOUND_PROFILE, SOUND_PROFILE_SOFT)
            .coerceIn(SOUND_PROFILE_SOFT, SOUND_PROFILE_POP)
        set(value) = prefs.edit()
            .putInt(KEY_SOUND_PROFILE, value.coerceIn(SOUND_PROFILE_SOFT, SOUND_PROFILE_POP))
            .apply()

    var soundVolume: Int
        get() = prefs.getInt(KEY_SOUND_VOLUME, DEFAULT_SOUND_VOLUME)
            .coerceIn(MIN_SOUND_VOLUME, MAX_SOUND_VOLUME)
        set(value) = prefs.edit()
            .putInt(KEY_SOUND_VOLUME, value.coerceIn(MIN_SOUND_VOLUME, MAX_SOUND_VOLUME))
            .apply()

    var dynamicHitboxEnabled: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC_HITBOX, true)
        set(value) = prefs.edit().putBoolean(KEY_DYNAMIC_HITBOX, value).apply()

    var backspaceRecomposeEnabled: Boolean
        get() = prefs.getBoolean(KEY_BACKSPACE_RECOMPOSE, true)
        set(value) = prefs.edit().putBoolean(KEY_BACKSPACE_RECOMPOSE, value).apply()

    var hapticStrength: Int
        get() = prefs.getInt(KEY_HAPTIC_STRENGTH, HAPTIC_MEDIUM)
            .coerceIn(HAPTIC_LIGHT, HAPTIC_STRONG)
        set(value) = prefs.edit()
            .putInt(KEY_HAPTIC_STRENGTH, value.coerceIn(HAPTIC_LIGHT, HAPTIC_STRONG))
            .apply()

    var oneHandedMode: Int
        get() = prefs.getInt(KEY_ONE_HANDED_MODE, ONE_HANDED_OFF)
            .coerceIn(ONE_HANDED_OFF, ONE_HANDED_RIGHT)
        set(value) = prefs.edit()
            .putInt(KEY_ONE_HANDED_MODE, value.coerceIn(ONE_HANDED_OFF, ONE_HANDED_RIGHT))
            .apply()

    var clipboardAutoClearMinutes: Int
        get() = sanitizeClipboardAutoClearMinutes(
            prefs.getInt(KEY_CLIPBOARD_AUTO_CLEAR_MIN, CLIP_AUTO_CLEAR_OFF)
        )
        set(value) = prefs.edit()
            .putInt(KEY_CLIPBOARD_AUTO_CLEAR_MIN, sanitizeClipboardAutoClearMinutes(value))
            .apply()

    var aggressiveStandbyTrimEnabled: Boolean
        get() = prefs.getBoolean(KEY_AGGRESSIVE_STANDBY_TRIM, true)
        set(value) = prefs.edit().putBoolean(KEY_AGGRESSIVE_STANDBY_TRIM, value).apply()

    var screenshotClipboardEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCREENSHOT_CLIPBOARD, false)
        set(value) = prefs.edit().putBoolean(KEY_SCREENSHOT_CLIPBOARD, value).apply()

    var snippetsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SNIPPETS_ENABLED, DEFAULT_SNIPPETS_ENABLED)
        set(value) = prefs.edit().putBoolean(KEY_SNIPPETS_ENABLED, value).apply()

    var snippetsJson: String
        get() = prefs.getString(KEY_SNIPPETS_JSON, DEFAULT_SNIPPETS_JSON) ?: DEFAULT_SNIPPETS_JSON
        set(value) = prefs.edit().putString(KEY_SNIPPETS_JSON, value).apply()

    var toolbarOrder: String
        get() = prefs.getString(KEY_TOOLBAR_ORDER, DEFAULT_TOOLBAR_ORDER) ?: DEFAULT_TOOLBAR_ORDER
        set(value) = prefs.edit().putString(KEY_TOOLBAR_ORDER, value).apply()

    var cursorSensitivityDp: Int
        get() = prefs.getInt(KEY_CURSOR_SENSITIVITY_DP, DEFAULT_CURSOR_SENSITIVITY_DP)
            .coerceIn(MIN_CURSOR_SENSITIVITY_DP, MAX_CURSOR_SENSITIVITY_DP)
        set(value) = prefs.edit()
            .putInt(KEY_CURSOR_SENSITIVITY_DP, value.coerceIn(MIN_CURSOR_SENSITIVITY_DP, MAX_CURSOR_SENSITIVITY_DP))
            .apply()

    var gestureSpaceSwipe: Int
        get() = prefs.getInt(KEY_GESTURE_SPACE_SWIPE, DEFAULT_GESTURE_SPACE_SWIPE)
            .coerceIn(GESTURE_ACTION_NONE, GESTURE_ACTION_HIDE_KB)
        set(value) = prefs.edit()
            .putInt(KEY_GESTURE_SPACE_SWIPE, value.coerceIn(GESTURE_ACTION_NONE, GESTURE_ACTION_HIDE_KB))
            .apply()

    var gestureSwipeUp: Int
        get() = prefs.getInt(KEY_GESTURE_SWIPE_UP, DEFAULT_GESTURE_SWIPE_UP)
            .coerceIn(GESTURE_ACTION_NONE, GESTURE_ACTION_HIDE_KB)
        set(value) = prefs.edit()
            .putInt(KEY_GESTURE_SWIPE_UP, value.coerceIn(GESTURE_ACTION_NONE, GESTURE_ACTION_HIDE_KB))
            .apply()

    var gestureSwipeDown: Int
        get() = prefs.getInt(KEY_GESTURE_SWIPE_DOWN, DEFAULT_GESTURE_SWIPE_DOWN)
            .coerceIn(GESTURE_ACTION_NONE, GESTURE_ACTION_HIDE_KB)
        set(value) = prefs.edit()
            .putInt(KEY_GESTURE_SWIPE_DOWN, value.coerceIn(GESTURE_ACTION_NONE, GESTURE_ACTION_HIDE_KB))
            .apply()

    var bgImageEnabled: Boolean
        get() = prefs.getBoolean(KEY_BG_IMAGE_ENABLED, DEFAULT_BG_IMAGE_ENABLED)
        set(value) = prefs.edit().putBoolean(KEY_BG_IMAGE_ENABLED, value).apply()

    var bgImageBlurDp: Int
        get() = prefs.getInt(KEY_BG_IMAGE_BLUR_DP, DEFAULT_BG_IMAGE_BLUR_DP).coerceIn(0, 25)
        set(value) = prefs.edit().putInt(KEY_BG_IMAGE_BLUR_DP, value.coerceIn(0, 25)).apply()

    var bgImageDim: Int
        get() = prefs.getInt(KEY_BG_IMAGE_DIM, DEFAULT_BG_IMAGE_DIM).coerceIn(0, 90)
        set(value) = prefs.edit().putInt(KEY_BG_IMAGE_DIM, value.coerceIn(0, 90)).apply()

    var keyImageDim: Int
        get() = prefs.getInt(KEY_KEY_IMAGE_DIM, DEFAULT_KEY_IMAGE_DIM).coerceIn(0, 90)
        set(value) = prefs.edit().putInt(KEY_KEY_IMAGE_DIM, value.coerceIn(0, 90)).apply()

    var customFontName: String
        get() = prefs.getString(KEY_CUSTOM_FONT_NAME, DEFAULT_CUSTOM_FONT_NAME) ?: DEFAULT_CUSTOM_FONT_NAME
        set(value) = prefs.edit().putString(KEY_CUSTOM_FONT_NAME, value).apply()

    var themeAssetsRevision: Int
        get() = prefs.getInt(KEY_THEME_ASSETS_REVISION, 0)
        set(value) = prefs.edit().putInt(KEY_THEME_ASSETS_REVISION, value).apply()

    fun bumpThemeAssetsRevision() {
        themeAssetsRevision = themeAssetsRevision + 1
    }

    var soundMode: Int
        get() = prefs.getInt(KEY_SOUND_MODE, DEFAULT_SOUND_MODE)
            .coerceIn(SOUND_MODE_SYNTH, SOUND_MODE_CUSTOM)
        set(value) = prefs.edit()
            .putInt(KEY_SOUND_MODE, value.coerceIn(SOUND_MODE_SYNTH, SOUND_MODE_CUSTOM))
            .apply()

    var soundPitchHz: Int
        get() = prefs.getInt(KEY_SOUND_PITCH_HZ, DEFAULT_SOUND_PITCH_HZ)
            .coerceIn(MIN_SOUND_PITCH_HZ, MAX_SOUND_PITCH_HZ)
        set(value) = prefs.edit()
            .putInt(KEY_SOUND_PITCH_HZ, value.coerceIn(MIN_SOUND_PITCH_HZ, MAX_SOUND_PITCH_HZ))
            .apply()

    var soundDecayMs: Int
        get() = prefs.getInt(KEY_SOUND_DECAY_MS, DEFAULT_SOUND_DECAY_MS)
            .coerceIn(MIN_SOUND_DECAY_MS, MAX_SOUND_DECAY_MS)
        set(value) = prefs.edit()
            .putInt(KEY_SOUND_DECAY_MS, value.coerceIn(MIN_SOUND_DECAY_MS, MAX_SOUND_DECAY_MS))
            .apply()

    var soundClickNoise: Int
        get() = prefs.getInt(KEY_SOUND_CLICK_NOISE, DEFAULT_SOUND_CLICK_NOISE).coerceIn(0, 100)
        set(value) = prefs.edit().putInt(KEY_SOUND_CLICK_NOISE, value.coerceIn(0, 100)).apply()

    var soundPitchVariance: Int
        get() = prefs.getInt(KEY_SOUND_PITCH_VARIANCE, DEFAULT_SOUND_PITCH_VARIANCE).coerceIn(0, 15)
        set(value) = prefs.edit().putInt(KEY_SOUND_PITCH_VARIANCE, value.coerceIn(0, 15)).apply()

    var soundModifierOffset: Boolean
        get() = prefs.getBoolean(KEY_SOUND_MODIFIER_OFFSET, DEFAULT_SOUND_MODIFIER_OFFSET)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_MODIFIER_OFFSET, value).apply()

    var soundAssetsRevision: Int
        get() = prefs.getInt(KEY_SOUND_ASSETS_REVISION, 0)
        set(value) = prefs.edit().putInt(KEY_SOUND_ASSETS_REVISION, value).apply()

    fun bumpSoundAssetsRevision() {
        soundAssetsRevision = soundAssetsRevision + 1
    }

    var hapticOnRelease: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC_ON_RELEASE, DEFAULT_HAPTIC_ON_RELEASE)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC_ON_RELEASE, value).apply()

    var hapticDurationMs: Int
        get() = prefs.getInt(KEY_HAPTIC_DURATION_MS, DEFAULT_HAPTIC_DURATION_MS)
            .coerceIn(MIN_HAPTIC_DURATION_MS, MAX_HAPTIC_DURATION_MS)
        set(value) = prefs.edit()
            .putInt(KEY_HAPTIC_DURATION_MS, value.coerceIn(MIN_HAPTIC_DURATION_MS, MAX_HAPTIC_DURATION_MS))
            .apply()

    var keymapEnabled: Boolean
        get() = prefs.getBoolean(KEY_KEYMAP_ENABLED, DEFAULT_KEYMAP_ENABLED)
        set(value) = prefs.edit().putBoolean(KEY_KEYMAP_ENABLED, value).apply()

    var keymapOverridesJson: String
        get() = prefs.getString(KEY_KEYMAP_OVERRIDES_JSON, DEFAULT_KEYMAP_OVERRIDES_JSON) ?: DEFAULT_KEYMAP_OVERRIDES_JSON
        set(value) = prefs.edit().putString(KEY_KEYMAP_OVERRIDES_JSON, value).apply()

    var customLayersJson: String
        get() = prefs.getString(KEY_CUSTOM_LAYERS_JSON, DEFAULT_CUSTOM_LAYERS_JSON) ?: DEFAULT_CUSTOM_LAYERS_JSON
        set(value) = prefs.edit().putString(KEY_CUSTOM_LAYERS_JSON, value).apply()

    var flickEnabled: Boolean
        get() = prefs.getBoolean(KEY_FLICK_ENABLED, DEFAULT_FLICK_ENABLED)
        set(value) = prefs.edit().putBoolean(KEY_FLICK_ENABLED, value).apply()

    var flickThresholdDp: Int
        get() = prefs.getInt(KEY_FLICK_THRESHOLD_DP, DEFAULT_FLICK_THRESHOLD_DP)
            .coerceIn(MIN_FLICK_THRESHOLD_DP, MAX_FLICK_THRESHOLD_DP)
        set(value) = prefs.edit()
            .putInt(KEY_FLICK_THRESHOLD_DP, value.coerceIn(MIN_FLICK_THRESHOLD_DP, MAX_FLICK_THRESHOLD_DP))
            .apply()

    var keymapRevision: Int
        get() = prefs.getInt(KEY_KEYMAP_REVISION, 0)
        set(value) = prefs.edit().putInt(KEY_KEYMAP_REVISION, value).apply()

    fun bumpKeymapRevision() {
        keymapRevision = keymapRevision + 1
    }

    fun resetSection(section: String) {
        when (section) {
            SECTION_TYPING -> prefs.edit()
                .putBoolean(KEY_SUGGESTIONS_ENABLED, true)
                .putBoolean(KEY_AUTO_CORRECT_ENABLED, false)
                .putBoolean(KEY_AUTO_CAPS, true)
                .putBoolean(KEY_DOUBLE_SPACE_PERIOD, true)
                .putBoolean(KEY_SMART_PUNCTUATION, true)
                .putBoolean(KEY_VI_MODERN_TONE, false)
                .putBoolean(KEY_VI_AUTO_RESTORE, true)
                .putBoolean(KEY_DYNAMIC_HITBOX, true)
                .putBoolean(KEY_BACKSPACE_RECOMPOSE, true)
                .apply()

            SECTION_GESTURES -> prefs.edit()
                .putBoolean(KEY_SPACE_CURSOR_GLIDE, true)
                .putBoolean(KEY_SPACE_LONG_PRESS_LANG, true)
                .putBoolean(KEY_SWIPE_DELETE_WORD, true)
                .putBoolean(KEY_LONG_PRESS_SYMBOLS, true)
                .putInt(KEY_LONG_PRESS_ENTER_ACTION, ENTER_LONG_PRESS_POPUP)
                .putInt(KEY_LONG_PRESS_DELAY_MS, DEFAULT_LONG_PRESS_MS)
                .putInt(KEY_CURSOR_SENSITIVITY_DP, DEFAULT_CURSOR_SENSITIVITY_DP)
                .putInt(KEY_GESTURE_SPACE_SWIPE, DEFAULT_GESTURE_SPACE_SWIPE)
                .putInt(KEY_GESTURE_SWIPE_UP, DEFAULT_GESTURE_SWIPE_UP)
                .putInt(KEY_GESTURE_SWIPE_DOWN, DEFAULT_GESTURE_SWIPE_DOWN)
                .apply()

            SECTION_TOOLBAR -> prefs.edit()
                .putBoolean(KEY_SHOW_TOP_UTILITY_BAR, true)
                .putString(KEY_TOOLBAR_ORDER, DEFAULT_TOOLBAR_ORDER)
                .putInt(KEY_EMOJI_BUTTON_MODE, EMOJI_BTN_TOP_BAR)
                .putBoolean(KEY_SHOW_EMOJI_KEY, false)
                .putBoolean(KEY_SHOW_SETTINGS_KEY, true)
                .putBoolean(KEY_SHOW_COMMA_KEY, true)
                .putBoolean(KEY_SHOW_PERIOD_KEY, true)
                .putBoolean(KEY_SHOW_NUMBER_ROW, false)
                .putBoolean(KEY_SHOW_SUB_LABELS, true)
                .putInt(KEY_ONE_HANDED_MODE, ONE_HANDED_OFF)
                .apply()

            SECTION_SNIPPETS -> prefs.edit()
                .putBoolean(KEY_SNIPPETS_ENABLED, DEFAULT_SNIPPETS_ENABLED)
                .putString(KEY_SNIPPETS_JSON, DEFAULT_SNIPPETS_JSON)
                .apply()

            SECTION_STYLE -> prefs.edit()
                .putInt(KEY_THEME_MODE, THEME_SYSTEM)
                .putInt(KEY_KEYBOARD_HEIGHT_DP, DEFAULT_HEIGHT_DP)
                .putBoolean(KEY_CUSTOM_CSS_ENABLED, false)
                .putString(KEY_CUSTOM_CSS, "")
                .putBoolean(KEY_KEY_POPUP_ENABLED, true)
                .apply()

            SECTION_IMAGES -> {
                ThemeAssetStore.clearAllImages(appContext)
                prefs.edit()
                    .putBoolean(KEY_BG_IMAGE_ENABLED, DEFAULT_BG_IMAGE_ENABLED)
                    .putInt(KEY_BG_IMAGE_BLUR_DP, DEFAULT_BG_IMAGE_BLUR_DP)
                    .putInt(KEY_BG_IMAGE_DIM, DEFAULT_BG_IMAGE_DIM)
                    .putInt(KEY_KEY_IMAGE_DIM, DEFAULT_KEY_IMAGE_DIM)
                    .apply()
                bumpThemeAssetsRevision()
            }

            SECTION_FONT -> {
                ThemeAssetStore.clearCustomFont(appContext)
                prefs.edit()
                    .putString(KEY_CUSTOM_FONT_NAME, DEFAULT_CUSTOM_FONT_NAME)
                    .apply()
                bumpThemeAssetsRevision()
            }

            SECTION_ANIMATION -> prefs.edit()
                .putBoolean(KEY_KEYPRESS_ANIMATION, true)
                .putInt(KEY_ANIM_PRESET, ANIM_PRESET_BOUNCY)
                .putInt(KEY_ANIM_DURATION_MS, DEFAULT_ANIM_DURATION_MS)
                .putInt(KEY_ANIM_SCALE_DEPTH, DEFAULT_ANIM_SCALE_DEPTH)
                .putInt(KEY_ANIM_BOUNCE, DEFAULT_ANIM_BOUNCE)
                .putBoolean(KEY_ANIM_RIPPLE, false)
                .putBoolean(KEY_ANIM_POPUP_FADE, true)
                .putBoolean(KEY_ANIM_PANEL_TRANSITION, true)
                .apply()

            SECTION_FEEDBACK -> {
                ThemeAssetStore.clearAllSounds(appContext)
                prefs.edit()
                    .putBoolean(KEY_HAPTIC_ENABLED, true)
                    .putInt(KEY_HAPTIC_STRENGTH, HAPTIC_MEDIUM)
                    .putBoolean(KEY_HAPTIC_ON_RELEASE, DEFAULT_HAPTIC_ON_RELEASE)
                    .putInt(KEY_HAPTIC_DURATION_MS, DEFAULT_HAPTIC_DURATION_MS)
                    .putBoolean(KEY_SOUND_ENABLED, false)
                    .putInt(KEY_SOUND_PROFILE, SOUND_PROFILE_SOFT)
                    .putInt(KEY_SOUND_VOLUME, DEFAULT_SOUND_VOLUME)
                    .putInt(KEY_SOUND_MODE, DEFAULT_SOUND_MODE)
                    .putInt(KEY_SOUND_PITCH_HZ, DEFAULT_SOUND_PITCH_HZ)
                    .putInt(KEY_SOUND_DECAY_MS, DEFAULT_SOUND_DECAY_MS)
                    .putInt(KEY_SOUND_CLICK_NOISE, DEFAULT_SOUND_CLICK_NOISE)
                    .putInt(KEY_SOUND_PITCH_VARIANCE, DEFAULT_SOUND_PITCH_VARIANCE)
                    .putBoolean(KEY_SOUND_MODIFIER_OFFSET, DEFAULT_SOUND_MODIFIER_OFFSET)
                    .apply()
                bumpSoundAssetsRevision()
            }

            SECTION_CLIPBOARD -> prefs.edit()
                .putBoolean(KEY_CLIPBOARD_ENABLED, true)
                .putInt(KEY_CLIPBOARD_AUTO_CLEAR_MIN, CLIP_AUTO_CLEAR_OFF)
                .putBoolean(KEY_SCREENSHOT_CLIPBOARD, false)
                .putBoolean(KEY_AGGRESSIVE_STANDBY_TRIM, true)
                .apply()

            SECTION_KEYMAP -> {
                prefs.edit()
                    .putBoolean(KEY_KEYMAP_ENABLED, DEFAULT_KEYMAP_ENABLED)
                    .putString(KEY_KEYMAP_OVERRIDES_JSON, DEFAULT_KEYMAP_OVERRIDES_JSON)
                    .putString(KEY_CUSTOM_LAYERS_JSON, DEFAULT_CUSTOM_LAYERS_JSON)
                    .putBoolean(KEY_FLICK_ENABLED, DEFAULT_FLICK_ENABLED)
                    .putInt(KEY_FLICK_THRESHOLD_DP, DEFAULT_FLICK_THRESHOLD_DP)
                    .apply()
                bumpKeymapRevision()
            }

            SECTION_ALL -> {
                resetSection(SECTION_TYPING)
                resetSection(SECTION_GESTURES)
                resetSection(SECTION_TOOLBAR)
                resetSection(SECTION_SNIPPETS)
                resetSection(SECTION_STYLE)
                resetSection(SECTION_IMAGES)
                resetSection(SECTION_FONT)
                resetSection(SECTION_ANIMATION)
                resetSection(SECTION_FEEDBACK)
                resetSection(SECTION_CLIPBOARD)
                resetSection(SECTION_KEYMAP)
            }
        }
    }

    private fun sanitizeClipboardAutoClearMinutes(minutes: Int): Int = when (minutes) {
        CLIP_AUTO_CLEAR_15M, CLIP_AUTO_CLEAR_30M, CLIP_AUTO_CLEAR_60M -> minutes
        else -> CLIP_AUTO_CLEAR_OFF
    }
}
