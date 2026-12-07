package com.truelight.ime.config

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Debug
import android.os.Process
import com.truelight.ime.emoji.EmojiHistoryManager
import com.truelight.ime.lang.LanguagePackManager
import com.truelight.ime.lang.LanguageRegistry
import com.truelight.ime.suggest.SuggestionManager
import java.io.File

/**
 * Lightweight, non-exported ContentProvider running in the main IME process (`com.truelight.ime`).
 *
 * Bridges `:settings` (Material 3 SettingsActivity) and the pure-Framework IME process so:
 *  - Settings reads/writes hit the single authoritative SharedPreferences in the IME process.
 *  - Live IME process RAM telemetry is measured directly via Debug.getMemoryInfo() in-process.
 *  - Zero AndroidX / Material classes ever load into IME RAM.
 */
class PrefsProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.truelight.ime.prefs"
        val CONTENT_URI: Uri = Uri.parse("content://$AUTHORITY")

        const val METHOD_GET_SNAPSHOT = "get_snapshot"
        const val METHOD_GET_MEMORY = "get_memory"
        const val METHOD_PUT_BOOL = "put_bool"
        const val METHOD_PUT_INT = "put_int"
        const val METHOD_PUT_STRING = "put_string"
        const val METHOD_ADD_LANGUAGE = "add_language"
        const val METHOD_REMOVE_LANGUAGE = "remove_language"
        const val METHOD_IMPORT_DICT = "import_dict"
        const val METHOD_CLEAR_USER_DATA = "clear_user_data"
        const val METHOD_HAS_CUSTOM_DICT = "has_custom_dict"
        const val METHOD_INSTALL_PACK = "install_pack"
        const val METHOD_UNINSTALL_PACK = "uninstall_pack"
        const val METHOD_HAS_PACK_DICT = "has_pack_dict"
        const val METHOD_RESET_SECTION = "reset_section"
        const val METHOD_EXPORT_PROFILE = "export_profile"
        const val METHOD_IMPORT_PROFILE = "import_profile"
        const val METHOD_BUMP_THEME_ASSETS_REVISION = "bump_theme_assets_revision"
        const val METHOD_BUMP_SOUND_ASSETS_REVISION = "bump_sound_assets_revision"
        const val METHOD_BUMP_KEYMAP_REVISION = "bump_keymap_revision"

        const val KEY_IME_PSS_KB = "ime_pss_kb"
        const val KEY_IME_PRIVATE_DIRTY_KB = "ime_private_dirty_kb"
        const val KEY_IME_DALVIK_KB = "ime_dalvik_kb"
        const val KEY_IME_NATIVE_KB = "ime_native_kb"
        const val KEY_IME_PID = "ime_pid"
        const val KEY_IME_ACTIVE = "ime_active"

        const val EXTRA_VALUE = "value"
        const val EXTRA_CONTENT = "content"
        const val EXTRA_COUNT = "count"
        const val EXTRA_EXISTS = "exists"
        const val EXTRA_REMOVED = "removed"
        const val EXTRA_FILE_WRITTEN = "file_written"
        const val EXTRA_AUTO_ENABLE = "auto_enable"
        const val EXTRA_SUCCESS = "success"
        const val EXTRA_PACK_ID = "pack_id"
        const val EXTRA_DISPLAY_NAME = "display_name"
        const val EXTRA_ERROR = "error"
    }

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null

        return when (method) {
            METHOD_GET_SNAPSHOT -> {
                val prefs = KeyboardPrefs(ctx)
                Bundle().apply {
                    putString(KeyboardPrefs.KEY_ENABLED_LANGUAGES, prefs.enabledLanguages.joinToString(","))
                    putString(KeyboardPrefs.KEY_ACTIVE_LANGUAGE, prefs.activeLanguageId)
                    putBoolean(KeyboardPrefs.KEY_VI_MODERN_TONE, prefs.vietnameseModernTone)
                    putInt(KeyboardPrefs.KEY_THEME_MODE, prefs.themeMode)
                    putInt(KeyboardPrefs.KEY_KEYBOARD_HEIGHT_DP, prefs.keyboardHeightDp)
                    putBoolean(KeyboardPrefs.KEY_SHOW_NUMBER_ROW, prefs.showNumberRow)
                    putBoolean(KeyboardPrefs.KEY_SHOW_SUB_LABELS, prefs.showSubLabels)
                    putBoolean(KeyboardPrefs.KEY_LONG_PRESS_SYMBOLS, prefs.longPressSymbols)
                    putBoolean(KeyboardPrefs.KEY_HAPTIC_ENABLED, prefs.hapticEnabled)
                    putBoolean(KeyboardPrefs.KEY_SUGGESTIONS_ENABLED, prefs.suggestionsEnabled)
                    putBoolean(KeyboardPrefs.KEY_AUTO_CORRECT_ENABLED, prefs.autoCorrectEnabled)
                    putBoolean(KeyboardPrefs.KEY_AUTO_CAPS, prefs.autoCapsEnabled)
                    putBoolean(KeyboardPrefs.KEY_DOUBLE_SPACE_PERIOD, prefs.doubleSpacePeriodEnabled)
                    putBoolean(KeyboardPrefs.KEY_CLIPBOARD_ENABLED, prefs.clipboardEnabled)
                    putBoolean(KeyboardPrefs.KEY_CUSTOM_CSS_ENABLED, prefs.customCssEnabled)
                    putString(KeyboardPrefs.KEY_CUSTOM_CSS, prefs.customCss)
                    putInt(KeyboardPrefs.KEY_LONG_PRESS_ENTER_ACTION, prefs.longPressEnterAction)
                    putBoolean(KeyboardPrefs.KEY_SHOW_EMOJI_KEY, prefs.showEmojiKey)
                    putBoolean(KeyboardPrefs.KEY_KEYPRESS_ANIMATION, prefs.keypressAnimationEnabled)
                    putInt(KeyboardPrefs.KEY_ANIM_PRESET, prefs.animPreset)
                    putInt(KeyboardPrefs.KEY_ANIM_DURATION_MS, prefs.animDurationMs)
                    putInt(KeyboardPrefs.KEY_ANIM_SCALE_DEPTH, prefs.animScaleDepth)
                    putInt(KeyboardPrefs.KEY_ANIM_BOUNCE, prefs.animBounce)
                    putBoolean(KeyboardPrefs.KEY_ANIM_RIPPLE, prefs.animRippleEnabled)
                    putBoolean(KeyboardPrefs.KEY_ANIM_POPUP_FADE, prefs.animPopupFadeEnabled)
                    putBoolean(KeyboardPrefs.KEY_ANIM_PANEL_TRANSITION, prefs.animPanelTransitionEnabled)
                    putBoolean(KeyboardPrefs.KEY_VI_AUTO_RESTORE, prefs.viAutoRestoreEnabled)
                    putBoolean(KeyboardPrefs.KEY_SMART_PUNCTUATION, prefs.smartPunctuationEnabled)
                    putBoolean(KeyboardPrefs.KEY_SPACE_CURSOR_GLIDE, prefs.spaceCursorGlideEnabled)
                    putBoolean(KeyboardPrefs.KEY_SPACE_LONG_PRESS_LANG, prefs.spaceLongPressLangEnabled)
                    putBoolean(KeyboardPrefs.KEY_SWIPE_DELETE_WORD, prefs.swipeDeleteWordEnabled)
                    putInt(KeyboardPrefs.KEY_LONG_PRESS_DELAY_MS, prefs.longPressDelayMs)
                    putBoolean(KeyboardPrefs.KEY_KEY_POPUP_ENABLED, prefs.keyPopupEnabled)
                    putBoolean(KeyboardPrefs.KEY_SHOW_TOP_UTILITY_BAR, prefs.showTopUtilityBar)
                    putInt(KeyboardPrefs.KEY_EMOJI_BUTTON_MODE, prefs.emojiButtonMode)
                    putBoolean(KeyboardPrefs.KEY_SHOW_SETTINGS_KEY, prefs.showSettingsKey)
                    putBoolean(KeyboardPrefs.KEY_SHOW_COMMA_KEY, prefs.showCommaKey)
                    putBoolean(KeyboardPrefs.KEY_SHOW_PERIOD_KEY, prefs.showPeriodKey)
                    putBoolean(KeyboardPrefs.KEY_SOUND_ENABLED, prefs.soundEnabled)
                    putInt(KeyboardPrefs.KEY_SOUND_PROFILE, prefs.soundProfile)
                    putInt(KeyboardPrefs.KEY_SOUND_VOLUME, prefs.soundVolume)
                    putBoolean(KeyboardPrefs.KEY_DYNAMIC_HITBOX, prefs.dynamicHitboxEnabled)
                    putBoolean(KeyboardPrefs.KEY_BACKSPACE_RECOMPOSE, prefs.backspaceRecomposeEnabled)
                    putInt(KeyboardPrefs.KEY_HAPTIC_STRENGTH, prefs.hapticStrength)
                    putInt(KeyboardPrefs.KEY_ONE_HANDED_MODE, prefs.oneHandedMode)
                    putInt(KeyboardPrefs.KEY_CLIPBOARD_AUTO_CLEAR_MIN, prefs.clipboardAutoClearMinutes)
                    putBoolean(KeyboardPrefs.KEY_SCREENSHOT_CLIPBOARD, prefs.screenshotClipboardEnabled)
                    putBoolean(KeyboardPrefs.KEY_AGGRESSIVE_STANDBY_TRIM, prefs.aggressiveStandbyTrimEnabled)
                    putBoolean(KeyboardPrefs.KEY_SNIPPETS_ENABLED, prefs.snippetsEnabled)
                    putString(KeyboardPrefs.KEY_SNIPPETS_JSON, prefs.snippetsJson)
                    putString(KeyboardPrefs.KEY_TOOLBAR_ORDER, prefs.toolbarOrder)
                    putInt(KeyboardPrefs.KEY_CURSOR_SENSITIVITY_DP, prefs.cursorSensitivityDp)
                    putInt(KeyboardPrefs.KEY_GESTURE_SPACE_SWIPE, prefs.gestureSpaceSwipe)
                    putInt(KeyboardPrefs.KEY_GESTURE_SWIPE_UP, prefs.gestureSwipeUp)
                    putInt(KeyboardPrefs.KEY_GESTURE_SWIPE_DOWN, prefs.gestureSwipeDown)
                    putBoolean(KeyboardPrefs.KEY_BG_IMAGE_ENABLED, prefs.bgImageEnabled)
                    putInt(KeyboardPrefs.KEY_BG_IMAGE_BLUR_DP, prefs.bgImageBlurDp)
                    putInt(KeyboardPrefs.KEY_BG_IMAGE_DIM, prefs.bgImageDim)
                    putInt(KeyboardPrefs.KEY_KEY_IMAGE_DIM, prefs.keyImageDim)
                    putString(KeyboardPrefs.KEY_CUSTOM_FONT_NAME, prefs.customFontName)
                    putInt(KeyboardPrefs.KEY_THEME_ASSETS_REVISION, prefs.themeAssetsRevision)
                    putInt(KeyboardPrefs.KEY_SOUND_MODE, prefs.soundMode)
                    putInt(KeyboardPrefs.KEY_SOUND_PITCH_HZ, prefs.soundPitchHz)
                    putInt(KeyboardPrefs.KEY_SOUND_DECAY_MS, prefs.soundDecayMs)
                    putInt(KeyboardPrefs.KEY_SOUND_CLICK_NOISE, prefs.soundClickNoise)
                    putInt(KeyboardPrefs.KEY_SOUND_PITCH_VARIANCE, prefs.soundPitchVariance)
                    putBoolean(KeyboardPrefs.KEY_SOUND_MODIFIER_OFFSET, prefs.soundModifierOffset)
                    putInt(KeyboardPrefs.KEY_SOUND_ASSETS_REVISION, prefs.soundAssetsRevision)
                    putBoolean(KeyboardPrefs.KEY_HAPTIC_ON_RELEASE, prefs.hapticOnRelease)
                    putInt(KeyboardPrefs.KEY_HAPTIC_DURATION_MS, prefs.hapticDurationMs)
                    putBoolean(KeyboardPrefs.KEY_KEYMAP_ENABLED, prefs.keymapEnabled)
                    putString(KeyboardPrefs.KEY_KEYMAP_OVERRIDES_JSON, prefs.keymapOverridesJson)
                    putString(KeyboardPrefs.KEY_CUSTOM_LAYERS_JSON, prefs.customLayersJson)
                    putBoolean(KeyboardPrefs.KEY_FLICK_ENABLED, prefs.flickEnabled)
                    putInt(KeyboardPrefs.KEY_FLICK_THRESHOLD_DP, prefs.flickThresholdDp)
                    putInt(KeyboardPrefs.KEY_KEYMAP_REVISION, prefs.keymapRevision)
                    putInt(KeyboardPrefs.KEY_DICT_REVISION, prefs.dictRevision)
                    putInt(KeyboardPrefs.KEY_HISTORY_REVISION, prefs.historyRevision)
                    putInt(KeyboardPrefs.KEY_PACKS_REVISION, prefs.packsRevision)
                    putMemoryStats(this)
                }
            }

            METHOD_GET_MEMORY -> {
                Bundle().apply { putMemoryStats(this) }
            }

            METHOD_PUT_BOOL -> {
                val key = arg ?: return Bundle.EMPTY
                val value = when {
                    extras == null -> false
                    extras.containsKey(EXTRA_VALUE) -> extras.getBoolean(EXTRA_VALUE)
                    extras.containsKey(key) -> extras.getBoolean(key)
                    else -> false
                }
                val prefs = KeyboardPrefs(ctx)
                when (key) {
                    KeyboardPrefs.KEY_VI_MODERN_TONE -> prefs.vietnameseModernTone = value
                    KeyboardPrefs.KEY_SHOW_NUMBER_ROW -> prefs.showNumberRow = value
                    KeyboardPrefs.KEY_SHOW_SUB_LABELS -> prefs.showSubLabels = value
                    KeyboardPrefs.KEY_LONG_PRESS_SYMBOLS -> prefs.longPressSymbols = value
                    KeyboardPrefs.KEY_HAPTIC_ENABLED -> prefs.hapticEnabled = value
                    KeyboardPrefs.KEY_SUGGESTIONS_ENABLED -> prefs.suggestionsEnabled = value
                    KeyboardPrefs.KEY_AUTO_CORRECT_ENABLED -> prefs.autoCorrectEnabled = value
                    KeyboardPrefs.KEY_AUTO_CAPS -> prefs.autoCapsEnabled = value
                    KeyboardPrefs.KEY_DOUBLE_SPACE_PERIOD -> prefs.doubleSpacePeriodEnabled = value
                    KeyboardPrefs.KEY_CLIPBOARD_ENABLED -> prefs.clipboardEnabled = value
                    KeyboardPrefs.KEY_CUSTOM_CSS_ENABLED -> prefs.customCssEnabled = value
                    KeyboardPrefs.KEY_SHOW_EMOJI_KEY -> prefs.showEmojiKey = value
                    KeyboardPrefs.KEY_KEYPRESS_ANIMATION -> prefs.keypressAnimationEnabled = value
                    KeyboardPrefs.KEY_ANIM_RIPPLE -> prefs.animRippleEnabled = value
                    KeyboardPrefs.KEY_ANIM_POPUP_FADE -> prefs.animPopupFadeEnabled = value
                    KeyboardPrefs.KEY_ANIM_PANEL_TRANSITION -> prefs.animPanelTransitionEnabled = value
                    KeyboardPrefs.KEY_VI_AUTO_RESTORE -> prefs.viAutoRestoreEnabled = value
                    KeyboardPrefs.KEY_SMART_PUNCTUATION -> prefs.smartPunctuationEnabled = value
                    KeyboardPrefs.KEY_SPACE_CURSOR_GLIDE -> prefs.spaceCursorGlideEnabled = value
                    KeyboardPrefs.KEY_SPACE_LONG_PRESS_LANG -> prefs.spaceLongPressLangEnabled = value
                    KeyboardPrefs.KEY_SWIPE_DELETE_WORD -> prefs.swipeDeleteWordEnabled = value
                    KeyboardPrefs.KEY_KEY_POPUP_ENABLED -> prefs.keyPopupEnabled = value
                    KeyboardPrefs.KEY_SHOW_TOP_UTILITY_BAR -> prefs.showTopUtilityBar = value
                    KeyboardPrefs.KEY_SHOW_SETTINGS_KEY -> prefs.showSettingsKey = value
                    KeyboardPrefs.KEY_SHOW_COMMA_KEY -> prefs.showCommaKey = value
                    KeyboardPrefs.KEY_SHOW_PERIOD_KEY -> prefs.showPeriodKey = value
                    KeyboardPrefs.KEY_SOUND_ENABLED -> prefs.soundEnabled = value
                    KeyboardPrefs.KEY_DYNAMIC_HITBOX -> prefs.dynamicHitboxEnabled = value
                    KeyboardPrefs.KEY_BACKSPACE_RECOMPOSE -> prefs.backspaceRecomposeEnabled = value
                    KeyboardPrefs.KEY_AGGRESSIVE_STANDBY_TRIM -> prefs.aggressiveStandbyTrimEnabled = value
                    KeyboardPrefs.KEY_SCREENSHOT_CLIPBOARD -> prefs.screenshotClipboardEnabled = value
                    KeyboardPrefs.KEY_SNIPPETS_ENABLED -> prefs.snippetsEnabled = value
                    KeyboardPrefs.KEY_BG_IMAGE_ENABLED -> prefs.bgImageEnabled = value
                    KeyboardPrefs.KEY_SOUND_MODIFIER_OFFSET -> prefs.soundModifierOffset = value
                    KeyboardPrefs.KEY_HAPTIC_ON_RELEASE -> prefs.hapticOnRelease = value
                    KeyboardPrefs.KEY_KEYMAP_ENABLED -> prefs.keymapEnabled = value
                    KeyboardPrefs.KEY_FLICK_ENABLED -> prefs.flickEnabled = value
                    else -> prefs.prefs.edit().putBoolean(key, value).apply()
                }
                ctx.contentResolver.notifyChange(CONTENT_URI, null)
                Bundle.EMPTY
            }

            METHOD_PUT_INT -> {
                val key = arg ?: return Bundle.EMPTY
                val value = when {
                    extras == null -> 0
                    extras.containsKey(EXTRA_VALUE) -> extras.getInt(EXTRA_VALUE)
                    extras.containsKey(key) -> extras.getInt(key)
                    else -> 0
                }
                val prefs = KeyboardPrefs(ctx)
                when (key) {
                    KeyboardPrefs.KEY_THEME_MODE -> prefs.themeMode = value
                    KeyboardPrefs.KEY_KEYBOARD_HEIGHT_DP -> prefs.keyboardHeightDp = value
                    KeyboardPrefs.KEY_LONG_PRESS_ENTER_ACTION -> prefs.longPressEnterAction = value
                    KeyboardPrefs.KEY_LONG_PRESS_DELAY_MS -> prefs.longPressDelayMs = value
                    KeyboardPrefs.KEY_EMOJI_BUTTON_MODE -> prefs.emojiButtonMode = value
                    KeyboardPrefs.KEY_SOUND_PROFILE -> prefs.soundProfile = value
                    KeyboardPrefs.KEY_SOUND_VOLUME -> prefs.soundVolume = value
                    KeyboardPrefs.KEY_HAPTIC_STRENGTH -> prefs.hapticStrength = value
                    KeyboardPrefs.KEY_ONE_HANDED_MODE -> prefs.oneHandedMode = value
                    KeyboardPrefs.KEY_ANIM_PRESET -> prefs.animPreset = value
                    KeyboardPrefs.KEY_ANIM_DURATION_MS -> prefs.animDurationMs = value
                    KeyboardPrefs.KEY_ANIM_SCALE_DEPTH -> prefs.animScaleDepth = value
                    KeyboardPrefs.KEY_ANIM_BOUNCE -> prefs.animBounce = value
                    KeyboardPrefs.KEY_CLIPBOARD_AUTO_CLEAR_MIN -> prefs.clipboardAutoClearMinutes = value
                    KeyboardPrefs.KEY_CURSOR_SENSITIVITY_DP -> prefs.cursorSensitivityDp = value
                    KeyboardPrefs.KEY_GESTURE_SPACE_SWIPE -> prefs.gestureSpaceSwipe = value
                    KeyboardPrefs.KEY_GESTURE_SWIPE_UP -> prefs.gestureSwipeUp = value
                    KeyboardPrefs.KEY_GESTURE_SWIPE_DOWN -> prefs.gestureSwipeDown = value
                    KeyboardPrefs.KEY_BG_IMAGE_BLUR_DP -> prefs.bgImageBlurDp = value
                    KeyboardPrefs.KEY_BG_IMAGE_DIM -> prefs.bgImageDim = value
                    KeyboardPrefs.KEY_KEY_IMAGE_DIM -> prefs.keyImageDim = value
                    KeyboardPrefs.KEY_THEME_ASSETS_REVISION -> prefs.themeAssetsRevision = value
                    KeyboardPrefs.KEY_SOUND_MODE -> prefs.soundMode = value
                    KeyboardPrefs.KEY_SOUND_PITCH_HZ -> prefs.soundPitchHz = value
                    KeyboardPrefs.KEY_SOUND_DECAY_MS -> prefs.soundDecayMs = value
                    KeyboardPrefs.KEY_SOUND_CLICK_NOISE -> prefs.soundClickNoise = value
                    KeyboardPrefs.KEY_SOUND_PITCH_VARIANCE -> prefs.soundPitchVariance = value
                    KeyboardPrefs.KEY_SOUND_ASSETS_REVISION -> prefs.soundAssetsRevision = value
                    KeyboardPrefs.KEY_HAPTIC_DURATION_MS -> prefs.hapticDurationMs = value
                    KeyboardPrefs.KEY_FLICK_THRESHOLD_DP -> prefs.flickThresholdDp = value
                    KeyboardPrefs.KEY_KEYMAP_REVISION -> prefs.keymapRevision = value
                    KeyboardPrefs.KEY_DICT_REVISION -> prefs.dictRevision = value
                    KeyboardPrefs.KEY_HISTORY_REVISION -> prefs.historyRevision = value
                    KeyboardPrefs.KEY_PACKS_REVISION -> prefs.packsRevision = value
                    else -> prefs.prefs.edit().putInt(key, value).apply()
                }
                ctx.contentResolver.notifyChange(CONTENT_URI, null)
                Bundle.EMPTY
            }

            METHOD_PUT_STRING -> {
                val key = arg ?: return Bundle.EMPTY
                val value = when {
                    extras == null -> ""
                    extras.containsKey(EXTRA_VALUE) -> extras.getString(EXTRA_VALUE) ?: ""
                    extras.containsKey(key) -> extras.getString(key) ?: ""
                    else -> ""
                }
                val prefs = KeyboardPrefs(ctx)
                when (key) {
                    KeyboardPrefs.KEY_ACTIVE_LANGUAGE -> prefs.activeLanguageId = value
                    KeyboardPrefs.KEY_ENABLED_LANGUAGES -> prefs.enabledLanguages = value.split(",")
                    KeyboardPrefs.KEY_CUSTOM_CSS -> prefs.customCss = value
                    KeyboardPrefs.KEY_SNIPPETS_JSON -> prefs.snippetsJson = value
                    KeyboardPrefs.KEY_TOOLBAR_ORDER -> prefs.toolbarOrder = value
                    KeyboardPrefs.KEY_CUSTOM_FONT_NAME -> prefs.customFontName = value
                    KeyboardPrefs.KEY_KEYMAP_OVERRIDES_JSON -> prefs.keymapOverridesJson = value
                    KeyboardPrefs.KEY_CUSTOM_LAYERS_JSON -> prefs.customLayersJson = value
                    else -> prefs.prefs.edit().putString(key, value).apply()
                }
                ctx.contentResolver.notifyChange(CONTENT_URI, null)
                Bundle.EMPTY
            }

            METHOD_ADD_LANGUAGE -> {
                val langId = arg?.trim()
                if (!langId.isNullOrEmpty()) {
                    val prefs = KeyboardPrefs(ctx)
                    prefs.addLanguage(langId)
                    prefs.activeLanguageId = langId
                    ctx.contentResolver.notifyChange(CONTENT_URI, null)
                }
                Bundle.EMPTY
            }

            METHOD_REMOVE_LANGUAGE -> {
                val langId = arg?.trim()
                val removed = if (!langId.isNullOrEmpty()) {
                    val prefs = KeyboardPrefs(ctx)
                    val ok = prefs.removeLanguage(langId)
                    if (ok) {
                        ctx.contentResolver.notifyChange(CONTENT_URI, null)
                    }
                    ok
                } else {
                    false
                }
                Bundle().apply { putBoolean(EXTRA_REMOVED, removed) }
            }

            METHOD_IMPORT_DICT -> {
                val dictKey = arg?.trim()
                if (dictKey.isNullOrEmpty()) {
                    return Bundle().apply { putInt(EXTRA_COUNT, 0) }
                }
                val count = if (extras?.getBoolean(EXTRA_FILE_WRITTEN, false) == true) {
                    extras.getInt(EXTRA_COUNT, 0)
                } else {
                    val content = extras?.getString(EXTRA_CONTENT) ?: ""
                    SuggestionManager.importCustomDictionary(ctx, dictKey, content)
                }
                val prefs = KeyboardPrefs(ctx)
                prefs.bumpDictRevision()
                ctx.contentResolver.notifyChange(CONTENT_URI, null)
                Bundle().apply { putInt(EXTRA_COUNT, count) }
            }

            METHOD_CLEAR_USER_DATA -> {
                SuggestionManager(ctx).clearAllUserDictionaries()
                EmojiHistoryManager(ctx).clearHistory()
                val prefs = KeyboardPrefs(ctx)
                prefs.bumpDictRevision()
                prefs.bumpHistoryRevision()
                ctx.contentResolver.notifyChange(CONTENT_URI, null)
                Bundle.EMPTY
            }

            METHOD_HAS_CUSTOM_DICT -> {
                val dictKey = arg?.trim()
                val exists = !dictKey.isNullOrEmpty() && SuggestionManager.hasCustomDictionary(ctx, dictKey)
                Bundle().apply { putBoolean(EXTRA_EXISTS, exists) }
            }

            METHOD_INSTALL_PACK -> {
                val zipPath = arg?.trim()
                val autoEnable = extras?.getBoolean(EXTRA_AUTO_ENABLE, true) ?: true
                if (zipPath.isNullOrEmpty()) {
                    return Bundle().apply {
                        putBoolean(EXTRA_SUCCESS, false)
                        putString(EXTRA_ERROR, "Missing pack file path")
                    }
                }
                val zipFile = File(zipPath)
                try {
                    val spec = LanguagePackManager.installFromZipFile(ctx, zipFile)
                    LanguageRegistry.reloadInstalledPacks(ctx)
                    val prefs = KeyboardPrefs(ctx)
                    if (autoEnable) {
                        prefs.addLanguage(spec.id)
                        prefs.activeLanguageId = spec.id
                    }
                    prefs.bumpPacksRevision()
                    prefs.bumpDictRevision()
                    ctx.contentResolver.notifyChange(CONTENT_URI, null)
                    try {
                        val cacheRoot = ctx.cacheDir.canonicalFile
                        val target = zipFile.canonicalFile
                        if (target.path.startsWith(cacheRoot.path + File.separator)) {
                            target.delete()
                        }
                    } catch (_: Exception) {
                    }
                    Bundle().apply {
                        putBoolean(EXTRA_SUCCESS, true)
                        putString(EXTRA_PACK_ID, spec.id)
                        putString(EXTRA_DISPLAY_NAME, spec.displayName)
                    }
                } catch (e: Exception) {
                    Bundle().apply {
                        putBoolean(EXTRA_SUCCESS, false)
                        putString(EXTRA_ERROR, e.message ?: "Failed to install language pack")
                    }
                }
            }

            METHOD_UNINSTALL_PACK -> {
                val packId = arg?.trim()
                if (packId.isNullOrEmpty()) {
                    return Bundle().apply { putBoolean(EXTRA_REMOVED, false) }
                }
                val prefs = KeyboardPrefs(ctx)
                prefs.forceRemoveLanguage(packId)
                val removed = LanguagePackManager.uninstallPack(ctx, packId)
                LanguageRegistry.reloadInstalledPacks(ctx)
                prefs.bumpPacksRevision()
                prefs.bumpDictRevision()
                ctx.contentResolver.notifyChange(CONTENT_URI, null)
                Bundle().apply { putBoolean(EXTRA_REMOVED, removed) }
            }

            METHOD_HAS_PACK_DICT -> {
                val dictKey = arg?.trim()
                val exists = !dictKey.isNullOrEmpty() && LanguagePackManager.hasPackDictionary(ctx, dictKey)
                Bundle().apply { putBoolean(EXTRA_EXISTS, exists) }
            }

            METHOD_RESET_SECTION -> {
                val section = arg?.trim()
                if (!section.isNullOrEmpty()) {
                    val prefs = KeyboardPrefs(ctx)
                    prefs.resetSection(section)
                    ctx.contentResolver.notifyChange(CONTENT_URI, null)
                }
                Bundle.EMPTY
            }

            METHOD_EXPORT_PROFILE -> {
                val prefs = KeyboardPrefs(ctx)
                val json = ProfileBundleCodec.export(prefs)
                Bundle().apply { putString(EXTRA_VALUE, json) }
            }

            METHOD_IMPORT_PROFILE -> {
                val json = extras?.getString(EXTRA_VALUE) ?: ""
                val prefs = KeyboardPrefs(ctx)
                val success = ProfileBundleCodec.import(prefs, json)
                if (success) {
                    ctx.contentResolver.notifyChange(CONTENT_URI, null)
                }
                Bundle().apply { putBoolean(EXTRA_VALUE, success) }
            }

            METHOD_BUMP_THEME_ASSETS_REVISION -> {
                val prefs = KeyboardPrefs(ctx)
                prefs.bumpThemeAssetsRevision()
                ctx.contentResolver.notifyChange(CONTENT_URI, null)
                Bundle().apply { putInt(EXTRA_VALUE, prefs.themeAssetsRevision) }
            }

            METHOD_BUMP_SOUND_ASSETS_REVISION -> {
                val prefs = KeyboardPrefs(ctx)
                prefs.bumpSoundAssetsRevision()
                ctx.contentResolver.notifyChange(CONTENT_URI, null)
                Bundle().apply { putInt(EXTRA_VALUE, prefs.soundAssetsRevision) }
            }

            METHOD_BUMP_KEYMAP_REVISION -> {
                val prefs = KeyboardPrefs(ctx)
                prefs.bumpKeymapRevision()
                ctx.contentResolver.notifyChange(CONTENT_URI, null)
                Bundle().apply { putInt(EXTRA_VALUE, prefs.keymapRevision) }
            }

            else -> null
        }
    }

    private fun putMemoryStats(bundle: Bundle) {
        val memInfo = Debug.MemoryInfo()
        Debug.getMemoryInfo(memInfo)
        bundle.putInt(KEY_IME_PSS_KB, memInfo.totalPss)
        bundle.putInt(KEY_IME_PRIVATE_DIRTY_KB, memInfo.totalPrivateDirty)
        bundle.putInt(KEY_IME_DALVIK_KB, memInfo.dalvikPss)
        bundle.putInt(KEY_IME_NATIVE_KB, memInfo.nativePss)
        bundle.putInt(KEY_IME_PID, Process.myPid())
        bundle.putBoolean(KEY_IME_ACTIVE, com.truelight.ime.TrueLightIME.isKeyboardVisible)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}
