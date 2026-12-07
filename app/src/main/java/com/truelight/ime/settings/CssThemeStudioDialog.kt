package com.truelight.ime.settings

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.truelight.ime.R
import com.truelight.ime.config.CssDiagnostic
import com.truelight.ime.config.CssGradient
import com.truelight.ime.config.CssThemeOverrides
import com.truelight.ime.config.CssThemeParser
import com.truelight.ime.config.KeyboardPrefs
import com.truelight.ime.config.RemotePrefsClient
import com.truelight.ime.config.ThemeAssetStore
import com.truelight.ime.lang.LanguageRegistry
import com.truelight.ime.ui.KeyModel
import com.truelight.ime.ui.KeyboardLayout
import com.truelight.ime.ui.theme.KeyboardTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-screen Material Design 3 Theme & CSS Studio running strictly in the isolated `:settings` process.
 *
 * Features:
 *  - Pinned interactive 4-row mini-keyboard + Suggestion Bar live preview (60fps tappable + highlight feedback)
 *  - 8 curated designer presets with 3-dot color swatches
 *  - 2-way synced Visual Builder (Solid/Linear Gradient, 14 color swatches + inline HSV/Alpha/Hex picker,
 *    shape & typography sliders) and CSS Code Editor (live diagnostics + quick-insert chips + copy/paste)
 *  - Zero emoji UI chrome; zero overhead in the main IME process.
 */
object CssThemeStudioDialog {

    private data class DesignerPreset(
        val name: String,
        val swatchBg: Int,
        val swatchKey: Int,
        val swatchAccent: Int,
        val css: String
    )

    private val DESIGNER_PRESETS: List<DesignerPreset> = listOf(
        DesignerPreset(
            name = "Precision Dark",
            swatchBg = 0xFF111318.toInt(),
            swatchKey = 0xFF1C1F26.toInt(),
            swatchAccent = 0xFF4F8CFF.toInt(),
            css = """keyboard {
  bg: #111318;
  strip-bg: #0D0F14;
  key-bg: #1C1F26;
  key-special-bg: #272B35;
  key-pressed-bg: #3A4152;
  space-bg: #1C1F26;
  popup-bg: #323846;
  popup-text-color: #FFFFFF;
  key-border: #2F3442;
  key-border-width: 1dp;
  key-radius: 6dp;
  key-gap-h: 3dp;
  key-gap-v: 4dp;
  key-shadow: 1.5dp;
  key-shadow-color: #55000000;
  key-opacity: 1.0;
  text-color: #F4F6FA;
  subtext-color: #8A91A0;
  accent: #4F8CFF;
  text-on-accent: #FFFFFF;
  font-size: 20sp;
  font-weight: normal;
  font-family: sans;
}"""
        ),
        DesignerPreset(
            name = "Paper Light",
            swatchBg = 0xFFE9EDF2.toInt(),
            swatchKey = 0xFFFFFFFF.toInt(),
            swatchAccent = 0xFF1A66E8.toInt(),
            css = """keyboard {
  bg: #E9EDF2;
  strip-bg: #F5F7FA;
  key-bg: #FFFFFF;
  key-special-bg: #D7DEE8;
  key-pressed-bg: #C5D1E3;
  space-bg: #FFFFFF;
  popup-bg: #FFFFFF;
  popup-text-color: #14171C;
  key-border: #CBD3DE;
  key-border-width: 1dp;
  key-radius: 6dp;
  key-gap-h: 3dp;
  key-gap-v: 4dp;
  key-shadow: 1.5dp;
  key-shadow-color: #2A000000;
  key-opacity: 1.0;
  text-color: #14171C;
  subtext-color: #5C6573;
  accent: #1A66E8;
  text-on-accent: #FFFFFF;
  font-size: 20sp;
  font-weight: normal;
  font-family: sans;
}"""
        ),
        DesignerPreset(
            name = "AMOLED Pure",
            swatchBg = 0xFF000000.toInt(),
            swatchKey = 0xFF121316.toInt(),
            swatchAccent = 0xFF4F8CFF.toInt(),
            css = """keyboard {
  bg: #000000;
  strip-bg: #000000;
  key-bg: #121316;
  key-special-bg: #1B1D22;
  key-pressed-bg: #2E323B;
  space-bg: #121316;
  popup-bg: #262932;
  popup-text-color: #FFFFFF;
  key-border: #262A33;
  key-border-width: 1dp;
  key-radius: 6dp;
  key-gap-h: 3dp;
  key-gap-v: 4dp;
  key-shadow: 0dp;
  key-shadow-color: #00000000;
  key-opacity: 1.0;
  text-color: #F5F6F8;
  subtext-color: #828794;
  accent: #4F8CFF;
  text-on-accent: #FFFFFF;
  font-size: 20sp;
  font-weight: normal;
  font-family: sans;
}"""
        ),
        DesignerPreset(
            name = "Nord Slate",
            swatchBg = 0xFF2E3440.toInt(),
            swatchKey = 0xFF3B4252.toInt(),
            swatchAccent = 0xFF88C0D0.toInt(),
            css = """keyboard {
  bg: #2E3440;
  strip-bg: #242933;
  key-bg: #3B4252;
  key-special-bg: #434C5E;
  key-pressed-bg: #4C566A;
  space-bg: #3B4252;
  popup-bg: #4C566A;
  popup-text-color: #ECEFF4;
  key-border: #4C566A;
  key-border-width: 1dp;
  key-radius: 6dp;
  key-gap-h: 3dp;
  key-gap-v: 4dp;
  key-shadow: 1.5dp;
  key-shadow-color: #44000000;
  key-opacity: 1.0;
  text-color: #ECEFF4;
  subtext-color: #D8DEE9;
  accent: #88C0D0;
  text-on-accent: #2E3440;
  font-size: 20sp;
  font-weight: normal;
  font-family: sans;
}"""
        ),
        DesignerPreset(
            name = "Tokyo Night",
            swatchBg = 0xFF1A1B26.toInt(),
            swatchKey = 0xFF292E42.toInt(),
            swatchAccent = 0xFF7AA2F7.toInt(),
            css = """keyboard {
  bg: linear-gradient(135deg, #1A1B26, #24283B);
  strip-bg: #16161E;
  key-bg: #292E42;
  key-special-bg: #1F2335;
  key-pressed-bg: #3B4261;
  space-bg: #292E42;
  popup-bg: #3B4261;
  popup-text-color: #C0CAF5;
  key-border: #3B4261;
  key-border-width: 1dp;
  key-radius: 7dp;
  key-gap-h: 3dp;
  key-gap-v: 4dp;
  key-shadow: 1.5dp;
  key-shadow-color: #55000000;
  key-opacity: 0.95;
  text-color: #C0CAF5;
  subtext-color: #7982A9;
  accent: #7AA2F7;
  text-on-accent: #15161E;
  font-size: 20sp;
  font-weight: medium;
  font-family: sans;
}"""
        ),
        DesignerPreset(
            name = "Catppuccin Mocha",
            swatchBg = 0xFF1E1E2E.toInt(),
            swatchKey = 0xFF313244.toInt(),
            swatchAccent = 0xFFCBA6F7.toInt(),
            css = """keyboard {
  bg: #1E1E2E;
  strip-bg: #181825;
  key-bg: #313244;
  key-special-bg: #45475A;
  key-pressed-bg: #585B70;
  space-bg: #313244;
  popup-bg: #45475A;
  popup-text-color: #CDD6F4;
  key-border: #45475A;
  key-border-width: 1dp;
  key-radius: 8dp;
  key-gap-h: 3dp;
  key-gap-v: 4dp;
  key-shadow: 1.5dp;
  key-shadow-color: #48000000;
  key-opacity: 1.0;
  text-color: #CDD6F4;
  subtext-color: #A6ADC8;
  accent: #CBA6F7;
  text-on-accent: #1E1E2E;
  font-size: 20sp;
  font-weight: normal;
  font-family: sans;
}"""
        ),
        DesignerPreset(
            name = "Sunset Glass",
            swatchBg = 0xFF2D1B3D.toInt(),
            swatchKey = 0xFF6B3E69.toInt(),
            swatchAccent = 0xFFFF7597.toInt(),
            css = """keyboard {
  bg: linear-gradient(135deg, #2D1B3D, #4A1942);
  strip-bg: #241432;
  key-bg: #FFFFFF;
  key-special-bg: #FFFFFF;
  key-pressed-bg: #FF7597;
  space-bg: #FFFFFF;
  popup-bg: #4A1942;
  popup-text-color: #FFF3F7;
  key-border: #38FFFFFF;
  key-border-width: 1dp;
  key-radius: 9dp;
  key-gap-h: 3.5dp;
  key-gap-v: 4.5dp;
  key-shadow: 0dp;
  key-shadow-color: #00000000;
  key-opacity: 0.22;
  text-color: #FFF5F8;
  subtext-color: #E2B8CE;
  accent: #FF7597;
  text-on-accent: #241022;
  font-size: 20sp;
  font-weight: medium;
  font-family: sans;
}"""
        ),
        DesignerPreset(
            name = "Matcha Cream",
            swatchBg = 0xFFEAEFE5.toInt(),
            swatchKey = 0xFFFFFFFF.toInt(),
            swatchAccent = 0xFF5C8D5A.toInt(),
            css = """keyboard {
  bg: #EAEFE5;
  strip-bg: #F3F6EF;
  key-bg: #FFFFFF;
  key-special-bg: #DCE5D5;
  key-pressed-bg: #C7D8BC;
  space-bg: #FFFFFF;
  popup-bg: #FFFFFF;
  popup-text-color: #243323;
  key-border: #CED9C6;
  key-border-width: 1dp;
  key-radius: 8dp;
  key-gap-h: 3dp;
  key-gap-v: 4dp;
  key-shadow: 1.5dp;
  key-shadow-color: #22000000;
  key-opacity: 1.0;
  text-color: #243323;
  subtext-color: #5C6E5B;
  accent: #5C8D5A;
  text-on-accent: #FFFFFF;
  font-size: 20sp;
  font-weight: normal;
  font-family: sans;
}"""
        )
    )

    private val QUICK_PICK_COLORS: IntArray = intArrayOf(
        0xFF111318.toInt(),
        0xFF1E1E2E.toInt(),
        0xFF2E3440.toInt(),
        0xFF000000.toInt(),
        0xFFFFFFFF.toInt(),
        0xFFE9EDF2.toInt(),
        0xFF4F8CFF.toInt(),
        0xFF7AA2F7.toInt(),
        0xFFCBA6F7.toInt(),
        0xFFFF7597.toInt(),
        0xFF5C8D5A.toInt(),
        0xFFF59E0B.toInt()
    )

    private val QUICK_INSERT_SNIPPETS: List<Pair<String, String>> = listOf(
        "linear-gradient" to "  bg: linear-gradient(135deg, #1A1B26, #24283B);\n",
        "+ enter-bg" to "  enter-bg: #4F8CFF;\n  enter-text-color: #FFFFFF;\n",
        "+ space-label" to "  space-label: \"True Light\";\n",
        "+ key[enter]" to "\nkey[enter] {\n  bg: #FF5555;\n  text-color: #FFFFFF;\n  radius: 18dp;\n}\n",
        "key-opacity" to "  key-opacity: 0.85;\n",
        "space-bg" to "  space-bg: #262A35;\n",
        "popup-bg" to "  popup-bg: #3B4252;\n",
        "key-shadow-color" to "  key-shadow-color: #55000000;\n",
        "font-family" to "  font-family: mono;\n",
        "font-weight" to "  font-weight: medium;\n",
        "rgba(...)" to "rgba(255, 255, 255, 0.22)"
    )

    fun show(
        activity: AppCompatActivity,
        remotePrefs: RemotePrefsClient,
        onPickFile: ((mimeType: String, onPicked: (Uri) -> Unit) -> Unit)? = null,
        onApplied: () -> Unit
    ) {
        val studio = StudioController(activity, remotePrefs, onPickFile, onApplied)
        studio.show()
    }

    // =========================================================================
    // STUDIO CONTROLLER (STATE, 2-WAY SYNC & M3 DIALOG SHELL)
    // =========================================================================

    private class StudioController(
        private val activity: AppCompatActivity,
        private val remotePrefs: RemotePrefsClient,
        private val onPickFile: ((mimeType: String, onPicked: (Uri) -> Unit) -> Unit)?,
        private val onApplied: () -> Unit
    ) {
        private val density = activity.resources.displayMetrics.density
        private fun dp(v: Int): Int = (v * density).toInt()
        private fun dpF(v: Float): Float = v * density

        private val isNight = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        // Material 3 colors
        private val colSurface = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorSurface,
            if (isNight) 0xFF111318.toInt() else 0xFFF8F9FC.toInt()
        )
        private val colSurfaceLow = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorSurfaceContainerLow,
            if (isNight) 0xFF191C22.toInt() else 0xFFFFFFFF.toInt()
        )
        private val colSurfaceContainer = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorSurfaceContainer,
            if (isNight) 0xFF1F2229.toInt() else 0xFFF0F3F8.toInt()
        )
        private val colOnSurface = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOnSurface,
            if (isNight) 0xFFE4E7EE.toInt() else 0xFF191C20.toInt()
        )
        private val colOnSurfaceVariant = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOnSurfaceVariant,
            if (isNight) 0xFFC2C7D0.toInt() else 0xFF44474F.toInt()
        )
        private val colPrimary = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorPrimary,
            if (isNight) 0xFFA8C7FA.toInt() else 0xFF1A66E8.toInt()
        )
        private val colOnPrimary = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOnPrimary,
            if (isNight) 0xFF062E6F.toInt() else 0xFFFFFFFF.toInt()
        )
        private val colPrimaryContainer = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorPrimaryContainer,
            if (isNight) 0xFF0842A0.toInt() else 0xFFD8E6FF.toInt()
        )
        private val colOnPrimaryContainer = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOnPrimaryContainer,
            if (isNight) 0xFFD3E3FD.toInt() else 0xFF041E49.toInt()
        )
        private val colSecondaryContainer = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorSecondaryContainer,
            if (isNight) 0xFF334055.toInt() else 0xFFE0E8F6.toInt()
        )
        private val colOnSecondaryContainer = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOnSecondaryContainer,
            if (isNight) 0xFFD8E4F8.toInt() else 0xFF15253B.toInt()
        )
        private val colOutlineVariant = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOutlineVariant,
            if (isNight) 0xFF3A3F4A.toInt() else 0xFFD3D8E0.toInt()
        )
        private val colOkBg = if (isNight) 0xFF1A3A2A.toInt() else 0xFFE3F5E9.toInt()
        private val colOkText = if (isNight) 0xFF81C784.toInt() else 0xFF137333.toInt()
        private val colWarnBg = if (isNight) 0xFF3E2C14.toInt() else 0xFFFEF2DF.toInt()
        private val colWarnText = if (isNight) 0xFFFFB74D.toInt() else 0xFFB06000.toInt()

        private val baseThemeMode: Int = remotePrefs.themeMode
        private val baseThemeSample = KeyboardTheme(density).apply {
            applyTheme(activity, baseThemeMode, false, "")
        }

        private var currentCss: String = remotePrefs.customCss.ifBlank { CssThemeParser.DEFAULT_CSS_TEMPLATE }
        private var currentOverrides: CssThemeOverrides = CssThemeParser.parse(currentCss)
        private var latestWarnings: List<CssDiagnostic> = emptyList()
        private var latestAppliedCount: Int = 0
        private var isSyncing: Boolean = false
        private var selectedPresetIndex: Int = -1
        private var activeTabIndex: Int = 0 // 0 = Visual, 1 = Images & Font, 2 = CSS Code

        private lateinit var dialog: Dialog
        private lateinit var previewView: LiveKeyboardPreviewView
        private lateinit var presetCards: Array<MaterialCardView>
        private lateinit var tabSegments: Array<TextView>
        private lateinit var visualTabContainer: View
        private lateinit var mediaTabContainer: View
        private lateinit var codeTabContainer: View

        // Images & Font tab controls
        private lateinit var switchBgImageEnabled: MaterialSwitch
        private lateinit var bgImageStatusChip: TextView
        private lateinit var bgBlurChip: TextView
        private lateinit var bgBlurSlider: Slider
        private lateinit var bgDimChip: TextView
        private lateinit var bgDimSlider: Slider
        private lateinit var keyImageDimChip: TextView
        private lateinit var keyImageDimSlider: Slider
        private val groupImageStatusViews = HashMap<String, TextView>(4)
        private val groupImageClearBtns = HashMap<String, TextView>(4)
        private lateinit var perKeyTokenInput: EditText
        private lateinit var perKeyActiveTokensView: TextView
        private lateinit var customFontNameView: TextView
        private lateinit var btnResetFont: TextView

        // Background mode controls
        private lateinit var bgModeSegments: Array<TextView>
        private lateinit var gradientControlsContainer: LinearLayout
        private lateinit var gradStartDot: View
        private lateinit var gradStartHex: TextView
        private lateinit var gradEndDot: View
        private lateinit var gradEndHex: TextView
        private lateinit var gradAngleChip: TextView
        private lateinit var gradAngleSlider: Slider

        // Swatch binding registry
        private class SwatchSlot(
            val token: String,
            val label: String,
            val getter: () -> Int,
            val setter: (Int) -> Unit,
            var dotView: View? = null,
            var hexView: TextView? = null
        )

        private val swatchSlots: List<SwatchSlot> = listOf(
            SwatchSlot("bg", "Background", { effectiveColor(currentOverrides.bg, baseThemeSample.colorBgKeyboard) }, { c -> mutateVisual("bg") { it.copy(bg = c, bgGradient = null) } }),
            SwatchSlot("strip-bg", "Top Bar", { effectiveColor(currentOverrides.stripBg, baseThemeSample.colorStripBg) }, { c -> mutateVisual("strip-bg") { it.copy(stripBg = c) } }),
            SwatchSlot("key-bg", "Keycap", { effectiveColor(currentOverrides.keyBg, baseThemeSample.colorBgKey) }, { c -> mutateVisual("key-bg") { it.copy(keyBg = c) } }),
            SwatchSlot("key-special-bg", "Special Keys", { effectiveColor(currentOverrides.keySpecialBg, baseThemeSample.colorBgKeySpecial) }, { c -> mutateVisual("key-special-bg") { it.copy(keySpecialBg = c) } }),
            SwatchSlot("key-pressed-bg", "Pressed Key", { effectiveColor(currentOverrides.keyPressedBg, baseThemeSample.colorBgKeyPressed) }, { c -> mutateVisual("key-pressed-bg") { it.copy(keyPressedBg = c) } }),
            SwatchSlot("space-bg", "Spacebar", { effectiveColor(currentOverrides.spaceBg ?: currentOverrides.keyBg, baseThemeSample.colorBgSpace) }, { c -> mutateVisual("space-bg") { it.copy(spaceBg = c) } }),
            SwatchSlot("popup-bg", "Popup Bg", { effectiveColor(currentOverrides.popupBg ?: currentOverrides.keyPressedBg, baseThemeSample.colorPopupBg) }, { c -> mutateVisual("popup-bg") { it.copy(popupBg = c) } }),
            SwatchSlot("popup-text-color", "Popup Text", { effectiveColor(currentOverrides.popupTextColor ?: currentOverrides.textColor, baseThemeSample.colorPopupText) }, { c -> mutateVisual("popup-text-color") { it.copy(popupTextColor = c) } }),
            SwatchSlot("key-border", "Border", { effectiveColor(currentOverrides.keyBorder, baseThemeSample.colorKeyBorder) }, { c -> mutateVisual("key-border") { it.copy(keyBorder = c) } }),
            SwatchSlot("key-shadow-color", "Shadow", { effectiveColor(currentOverrides.keyShadowColor, baseThemeSample.colorKeyShadow) }, { c -> mutateVisual("key-shadow-color") { it.copy(keyShadowColor = c) } }),
            SwatchSlot("text-color", "Text", { effectiveColor(currentOverrides.textColor, baseThemeSample.colorTextPrimary) }, { c -> mutateVisual("text-color") { it.copy(textColor = c) } }),
            SwatchSlot("subtext-color", "Sub-label", { effectiveColor(currentOverrides.subtextColor, baseThemeSample.colorTextSecondary) }, { c -> mutateVisual("subtext-color") { it.copy(subtextColor = c) } }),
            SwatchSlot("accent", "Accent", { effectiveColor(currentOverrides.accent, baseThemeSample.colorAccent) }, { c -> mutateVisual("accent") { it.copy(accent = c) } }),
            SwatchSlot("text-on-accent", "On Accent", { effectiveColor(currentOverrides.textOnAccent, baseThemeSample.colorTextOnAccent) }, { c -> mutateVisual("text-on-accent") { it.copy(textOnAccent = c) } })
        )

        // Shape & Typography controls
        private lateinit var radiusChip: TextView
        private lateinit var radiusSlider: Slider
        private lateinit var borderWidthChip: TextView
        private lateinit var borderWidthSlider: Slider
        private lateinit var shadowChip: TextView
        private lateinit var shadowSlider: Slider
        private lateinit var gapHChip: TextView
        private lateinit var gapHSlider: Slider
        private lateinit var gapVChip: TextView
        private lateinit var gapVSlider: Slider
        private lateinit var opacityChip: TextView
        private lateinit var opacitySlider: Slider
        private lateinit var fontSizeChip: TextView
        private lateinit var fontSizeSlider: Slider
        private lateinit var fontWeightSegments: Array<TextView>
        private lateinit var fontFamilySegments: Array<TextView>

        // CSS Code controls
        private lateinit var diagnosticPill: TextView
        private lateinit var codeEditText: EditText

        fun show() {
            dialog = Dialog(activity, R.style.Theme_TrueLight_Settings)
            dialog.setContentView(buildRootView())
            dialog.window?.let { win ->
                win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                win.statusBarColor = colSurface
                win.navigationBarColor = colSurface
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                    win.insetsController?.setSystemBarsAppearance(if (isNight) 0 else mask, mask)
                } else {
                    @Suppress("DEPRECATION")
                    var flags = 0
                    if (!isNight && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        @Suppress("DEPRECATION")
                        flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    }
                    if (!isNight && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        @Suppress("DEPRECATION")
                        flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    }
                    @Suppress("DEPRECATION")
                    win.decorView.systemUiVisibility = flags
                }
            }

            syncAllFromCss(currentCss, updateCodeText = true, highlightToken = null)
            refreshMediaTabUi()
            refreshPreviewMediaAssets()
            dialog.show()
        }

        private fun effectiveColor(overrideColor: Int?, fallback: Int): Int = overrideColor ?: fallback

        private fun pillBg(bg: Int, radiusDp: Int = 100, stroke: Int = Color.TRANSPARENT, strokeDp: Int = 1): GradientDrawable {
            return GradientDrawable().apply {
                setColor(bg)
                cornerRadius = dp(radiusDp).toFloat()
                if (stroke != Color.TRANSPARENT) {
                    setStroke(dp(strokeDp), stroke)
                }
            }
        }

        private fun swatchCircleBg(color: Int): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke(dp(1), colOutlineVariant)
            }
        }

        private fun buildRootView(): View {
            val root = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(colSurface)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            // 1. Top App Bar
            root.addView(buildTopAppBar())
            root.addView(hairlineDivider())

            // 2. Pinned Live Keyboard Preview Card
            root.addView(buildPinnedPreviewSection())

            // 3. Curated 8 Designer Presets Strip
            root.addView(buildPresetsStrip())

            // 4. 3-Tab Segmented Selector (Visual | Images & Font | CSS Code)
            root.addView(buildEditorTabBar())

            // 5. Tab Content Frame
            val contentFrame = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            visualTabContainer = buildVisualTab()
            mediaTabContainer = buildImagesAndFontTab()
            codeTabContainer = buildCodeTab()
            contentFrame.addView(visualTabContainer)
            contentFrame.addView(mediaTabContainer)
            contentFrame.addView(codeTabContainer)
            root.addView(contentFrame)

            selectEditorTab(0)
            return root
        }

        private fun hairlineDivider(): View = View(activity).apply {
            setBackgroundColor(colOutlineVariant)
            alpha = 0.45f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        }

        private fun buildTopAppBar(): View {
            val bar = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(colSurface)
                setPadding(dp(8), dp(8), dp(12), dp(8))
            }

            // Close button (×)
            val btnClose = TextView(activity).apply {
                text = "×"
                textSize = 24f
                gravity = Gravity.CENTER
                setTextColor(colOnSurface)
                background = pillBg(Color.TRANSPARENT, 100)
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(4)
                }
                setOnClickListener { dialog.dismiss() }
            }
            bar.addView(btnClose)

            // Title
            bar.addView(TextView(activity).apply {
                text = "Theme & CSS Studio"
                textSize = 18f
                maxLines = 1
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnSurface)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(6)
                }
            })

            // Reset text button
            val btnReset = TextView(activity).apply {
                text = "Reset"
                textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colPrimary)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    selectedPresetIndex = 0
                    updatePresetSelectionUi()
                    syncAllFromCss(DESIGNER_PRESETS[0].css, updateCodeText = true, highlightToken = "bg")
                    Toast.makeText(activity, "Reset to Precision Dark", Toast.LENGTH_SHORT).show()
                }
            }
            bar.addView(btnReset)

            // Apply filled MaterialButton
            val btnApply = MaterialButton(activity).apply {
                text = "Apply"
                isAllCaps = false
                textSize = 13.5f
                cornerRadius = dp(100)
                insetTop = 0
                insetBottom = 0
                minHeight = dp(36)
                minimumHeight = dp(36)
                minWidth = dp(76)
                minimumWidth = dp(76)
                setPadding(dp(16), dp(6), dp(16), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dp(4)
                }
                setOnClickListener {
                    remotePrefs.customCss = currentCss
                    remotePrefs.customCssEnabled = true
                    onApplied()
                    Toast.makeText(activity, "Custom theme applied", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
            }
            bar.addView(btnApply)

            return bar
        }

        private fun buildPinnedPreviewSection(): View {
            val wrap = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(8), dp(12), dp(6))
                setBackgroundColor(colSurface)
            }

            val previewCard = FrameLayout(activity).apply {
                background = pillBg(colSurfaceContainer, 16, colOutlineVariant)
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dpF(16f))
                    }
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(202)
                )
            }

            previewView = LiveKeyboardPreviewView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            previewCard.addView(previewView)
            wrap.addView(previewCard)

            wrap.addView(TextView(activity).apply {
                text = "Interactive preview • Tap any key to test press, popup & ripple"
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(4), 0, 0)
            })

            return wrap
        }

        private fun buildPresetsStrip(): View {
            val scroll = HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                setPadding(dp(12), dp(2), dp(12), dp(6))
                clipToPadding = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            val cards = ArrayList<MaterialCardView>(DESIGNER_PRESETS.size)
            for (i in DESIGNER_PRESETS.indices) {
                val preset = DESIGNER_PRESETS[i]
                val card = MaterialCardView(activity).apply {
                    radius = dp(14).toFloat()
                    cardElevation = 0f
                    strokeWidth = dp(1)
                    strokeColor = colOutlineVariant
                    setCardBackgroundColor(colSurfaceLow)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        if (i < DESIGNER_PRESETS.lastIndex) marginEnd = dp(8)
                    }
                    setOnClickListener {
                        selectedPresetIndex = i
                        updatePresetSelectionUi()
                        syncAllFromCss(preset.css, updateCodeText = true, highlightToken = "bg")
                    }
                }
                val inner = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(7), dp(12), dp(7))
                }
                // 3 mini color-dot swatches: bg, key-bg, accent
                val dotsWrap = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(7) }
                }
                val dotColors = intArrayOf(preset.swatchBg, preset.swatchKey, preset.swatchAccent)
                for (dIdx in dotColors.indices) {
                    dotsWrap.addView(View(activity).apply {
                        background = swatchCircleBg(dotColors[dIdx])
                        layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                            if (dIdx > 0) marginStart = dp(2)
                        }
                    })
                }
                inner.addView(dotsWrap)
                inner.addView(TextView(activity).apply {
                    text = preset.name
                    textSize = 12f
                    maxLines = 1
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(colOnSurface)
                })
                card.addView(inner)
                cards.add(card)
                row.addView(card)
            }
            presetCards = cards.toTypedArray()
            scroll.addView(row)
            return scroll
        }

        private fun updatePresetSelectionUi() {
            for (i in presetCards.indices) {
                val card = presetCards[i]
                if (i == selectedPresetIndex) {
                    card.setCardBackgroundColor(colPrimaryContainer)
                    card.strokeColor = colPrimary
                    card.strokeWidth = dp(2)
                } else {
                    card.setCardBackgroundColor(colSurfaceLow)
                    card.strokeColor = colOutlineVariant
                    card.strokeWidth = dp(1)
                }
            }
        }

        private fun buildEditorTabBar(): View {
            val wrap = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(2), dp(12), dp(6))
            }
            val (segView, segs) = createSegmentedControl(arrayOf("Visual", "Images & Font", "CSS Code")) { idx ->
                selectEditorTab(idx)
            }
            tabSegments = segs
            wrap.addView(segView)
            return wrap
        }

        private fun selectEditorTab(idx: Int) {
            activeTabIndex = idx.coerceIn(0, 2)
            updateSegmentedControl(tabSegments, activeTabIndex)
            visualTabContainer.visibility = if (activeTabIndex == 0) View.VISIBLE else View.GONE
            mediaTabContainer.visibility = if (activeTabIndex == 1) View.VISIBLE else View.GONE
            codeTabContainer.visibility = if (activeTabIndex == 2) View.VISIBLE else View.GONE
        }

        // =====================================================================
        // TAB 2 — IMAGES & FONT (RGB_565 BACKDROP, PER-GROUP, PER-KEY, .TTF/.OTF)
        // =====================================================================

        private fun buildImagesAndFontTab(): View {
            val scroll = NestedScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            val col = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(4), dp(12), dp(24))
            }

            // Card 1: Keyboard Backdrop Image
            val (bgCard, bgBody) = createSectionCard(
                title = "Keyboard Backdrop Image",
                subtitle = "Compiled to RGB_565 WebP (0 KB standby RAM)"
            )

            val bgToggleRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, dp(4))
            }
            bgToggleRow.addView(TextView(activity).apply {
                text = "Enable backdrop image"
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurface)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            switchBgImageEnabled = MaterialSwitch(activity).apply {
                setOnCheckedChangeListener { _, isChecked ->
                    if (!isSyncing) {
                        remotePrefs.bgImageEnabled = isChecked
                        remotePrefs.bumpThemeAssetsRevision()
                        refreshPreviewMediaAssets()
                        onApplied()
                    }
                }
            }
            bgToggleRow.addView(switchBgImageEnabled)
            bgBody.addView(bgToggleRow)

            val bgBtnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(8))
            }
            bgImageStatusChip = TextView(activity).apply {
                textSize = 11.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setPadding(dp(10), dp(5), dp(10), dp(5))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
            }
            val btnPickBg = TextView(activity).apply {
                text = "Pick Photo"
                textSize = 12.5f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnPrimaryContainer)
                background = pillBg(colPrimaryContainer, 12)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(8)
                }
                setOnClickListener {
                    pickFileWithCheck("image/*") { uri ->
                        val ok = ThemeAssetStore.saveImageFromUri(
                            activity,
                            uri,
                            ThemeAssetStore.SLOT_BG,
                            remotePrefs.bgImageBlurDp
                        )
                        if (ok) {
                            remotePrefs.bgImageEnabled = true
                            remotePrefs.bumpThemeAssetsRevision()
                            refreshMediaTabUi()
                            refreshPreviewMediaAssets()
                            onApplied()
                            Toast.makeText(activity, "Backdrop image saved", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(activity, "Could not decode image", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            val btnResetBg = TextView(activity).apply {
                text = "Reset"
                textSize = 12.5f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnSurfaceVariant)
                background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    ThemeAssetStore.deleteImage(activity, ThemeAssetStore.SLOT_BG)
                    remotePrefs.bgImageEnabled = false
                    remotePrefs.bgImageBlurDp = 0
                    remotePrefs.bgImageDim = 35
                    remotePrefs.bumpThemeAssetsRevision()
                    refreshMediaTabUi()
                    refreshPreviewMediaAssets()
                    onApplied()
                    Toast.makeText(activity, "Backdrop image reset", Toast.LENGTH_SHORT).show()
                }
            }
            bgBtnRow.addView(bgImageStatusChip)
            bgBtnRow.addView(btnPickBg)
            bgBtnRow.addView(btnResetBg)
            bgBody.addView(bgBtnRow)

            // Blur slider (0..25dp)
            val blurHeader = createMediaSliderHeader("Backdrop blur", "0 dp")
            bgBlurChip = blurHeader.second
            bgBody.addView(blurHeader.first)
            bgBlurSlider = Slider(activity).apply {
                valueFrom = 0f
                valueTo = 25f
                stepSize = 1f
                value = remotePrefs.bgImageBlurDp.coerceIn(0, 25).toFloat()
                addOnChangeListener { _, v, _ ->
                    bgBlurChip.text = "${v.roundToInt()} dp"
                }
                addOnSliderTouchListener(@SuppressLint("RestrictedApi") object : Slider.OnSliderTouchListener {
                    override fun onStartTrackingTouch(slider: Slider) = Unit
                    override fun onStopTrackingTouch(slider: Slider) {
                        if (!isSyncing) {
                            val blur = slider.value.roundToInt()
                            remotePrefs.bgImageBlurDp = blur
                            if (ThemeAssetStore.hasImage(activity, ThemeAssetStore.SLOT_BG)) {
                                ThemeAssetStore.reblurBgImage(activity, blur)
                            }
                            remotePrefs.bumpThemeAssetsRevision()
                            refreshPreviewMediaAssets()
                            onApplied()
                        }
                    }
                })
            }
            bgBody.addView(bgBlurSlider)

            // Dim slider (0..90%)
            val dimHeader = createMediaSliderHeader("Backdrop dim", "35%")
            bgDimChip = dimHeader.second
            bgBody.addView(dimHeader.first)
            bgDimSlider = Slider(activity).apply {
                valueFrom = 0f
                valueTo = 90f
                stepSize = 5f
                value = (remotePrefs.bgImageDim.coerceIn(0, 90) / 5 * 5).toFloat()
                addOnChangeListener { _, v, fromUser ->
                    val pct = v.roundToInt()
                    bgDimChip.text = "${pct}%"
                    if (fromUser && !isSyncing) {
                        remotePrefs.bgImageDim = pct
                        refreshPreviewMediaAssets()
                    }
                }
                addOnSliderTouchListener(@SuppressLint("RestrictedApi") object : Slider.OnSliderTouchListener {
                    override fun onStartTrackingTouch(slider: Slider) = Unit
                    override fun onStopTrackingTouch(slider: Slider) {
                        if (!isSyncing) {
                            remotePrefs.bumpThemeAssetsRevision()
                            onApplied()
                        }
                    }
                })
            }
            bgBody.addView(bgDimSlider)
            col.addView(bgCard)

            // Card 2: Per-Group Key Images
            val (groupCard, groupBody) = createSectionCard(
                title = "Per-Group Key Images",
                subtitle = "Assign custom textures to Keycap, Special, Spacebar, or Enter groups"
            )
            val groupSlots = listOf(
                "Keycap" to ThemeAssetStore.SLOT_KEY,
                "Special Keys" to ThemeAssetStore.SLOT_SPECIAL,
                "Spacebar" to ThemeAssetStore.SLOT_SPACE,
                "Enter" to ThemeAssetStore.SLOT_ENTER
            )
            for ((label, slot) in groupSlots) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(7), 0, dp(7))
                }
                val nameCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                nameCol.addView(TextView(activity).apply {
                    text = label
                    textSize = 13.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(colOnSurface)
                })
                val statusView = TextView(activity).apply {
                    textSize = 11.5f
                    setTextColor(colOnSurfaceVariant)
                }
                groupImageStatusViews[slot] = statusView
                nameCol.addView(statusView)

                val btnPick = TextView(activity).apply {
                    text = "Pick"
                    textSize = 12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(colOnPrimaryContainer)
                    background = pillBg(colPrimaryContainer, 10)
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                    setOnClickListener {
                        pickFileWithCheck("image/*") { uri ->
                            val ok = ThemeAssetStore.saveImageFromUri(activity, uri, slot, 0)
                            if (ok) {
                                remotePrefs.bumpThemeAssetsRevision()
                                refreshMediaTabUi()
                                refreshPreviewMediaAssets()
                                onApplied()
                                Toast.makeText(activity, "Saved $label image", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(activity, "Could not decode image", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                val btnClear = TextView(activity).apply {
                    text = "Clear"
                    textSize = 12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(colOnSurfaceVariant)
                    background = pillBg(colSurfaceContainer, 10, colOutlineVariant)
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                    setOnClickListener {
                        ThemeAssetStore.deleteImage(activity, slot)
                        remotePrefs.bumpThemeAssetsRevision()
                        refreshMediaTabUi()
                        refreshPreviewMediaAssets()
                        onApplied()
                    }
                }
                groupImageClearBtns[slot] = btnClear

                row.addView(nameCol)
                row.addView(btnPick)
                row.addView(btnClear)
                groupBody.addView(row)
            }

            val keyDimHeader = createMediaSliderHeader("Key image dim", "25%")
            keyImageDimChip = keyDimHeader.second
            groupBody.addView(keyDimHeader.first)
            keyImageDimSlider = Slider(activity).apply {
                valueFrom = 0f
                valueTo = 90f
                stepSize = 5f
                value = (remotePrefs.keyImageDim.coerceIn(0, 90) / 5 * 5).toFloat()
                addOnChangeListener { _, v, fromUser ->
                    val pct = v.roundToInt()
                    keyImageDimChip.text = "${pct}%"
                    if (fromUser && !isSyncing) {
                        remotePrefs.keyImageDim = pct
                        refreshPreviewMediaAssets()
                    }
                }
                addOnSliderTouchListener(@SuppressLint("RestrictedApi") object : Slider.OnSliderTouchListener {
                    override fun onStartTrackingTouch(slider: Slider) = Unit
                    override fun onStopTrackingTouch(slider: Slider) {
                        if (!isSyncing) {
                            remotePrefs.bumpThemeAssetsRevision()
                            onApplied()
                        }
                    }
                })
            }
            groupBody.addView(keyImageDimSlider)
            col.addView(groupCard)

            // Card 3: Per-Key Image Override
            val (perKeyCard, perKeyBody) = createSectionCard(
                title = "Per-Key Image Override",
                subtitle = "Override any individual key (up to 40 keys)"
            )
            val chipsScroll = HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                setPadding(0, dp(8), 0, dp(6))
            }
            val chipsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            val quickTokens = arrayOf("a", "q", "space", "enter", "shift", "del")
            for (tk in quickTokens) {
                chipsRow.addView(TextView(activity).apply {
                    text = tk
                    textSize = 12f
                    typeface = Typeface.MONOSPACE
                    setTextColor(colOnSecondaryContainer)
                    background = pillBg(colSecondaryContainer, 100)
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                    setOnClickListener {
                        perKeyTokenInput.setText(tk)
                    }
                })
            }
            chipsScroll.addView(chipsRow)
            perKeyBody.addView(chipsScroll)

            val inputRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(6))
            }
            perKeyTokenInput = EditText(activity).apply {
                hint = "Key token (e.g. a, space, enter)"
                setText("enter")
                textSize = 13f
                maxLines = 1
                typeface = Typeface.MONOSPACE
                setTextColor(colOnSurface)
                setHintTextColor(colOnSurfaceVariant)
                background = pillBg(colSurfaceContainer, 10, colOutlineVariant)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(6)
                }
            }
            val btnPickPerKey = TextView(activity).apply {
                text = "Pick"
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnPrimaryContainer)
                background = pillBg(colPrimaryContainer, 10)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    val token = perKeyTokenInput.text?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
                    if (token.isEmpty()) {
                        Toast.makeText(activity, "Enter a key token first", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    pickFileWithCheck("image/*") { uri ->
                        val slot = ThemeAssetStore.perKeySlot(token)
                        val ok = ThemeAssetStore.saveImageFromUri(activity, uri, slot, 0)
                        if (ok) {
                            remotePrefs.bumpThemeAssetsRevision()
                            refreshMediaTabUi()
                            refreshPreviewMediaAssets()
                            onApplied()
                            Toast.makeText(activity, "Saved image for key '$token'", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(activity, "Could not save key image (max 40 keys)", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            val btnClearPerKey = TextView(activity).apply {
                text = "Clear"
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnSurfaceVariant)
                background = pillBg(colSurfaceContainer, 10, colOutlineVariant)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                setOnClickListener {
                    val token = perKeyTokenInput.text?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
                    if (token.isNotEmpty()) {
                        ThemeAssetStore.deleteImage(activity, ThemeAssetStore.perKeySlot(token))
                        remotePrefs.bumpThemeAssetsRevision()
                        refreshMediaTabUi()
                        refreshPreviewMediaAssets()
                        onApplied()
                    }
                }
            }
            inputRow.addView(perKeyTokenInput)
            inputRow.addView(btnPickPerKey)
            inputRow.addView(btnClearPerKey)
            perKeyBody.addView(inputRow)

            perKeyActiveTokensView = TextView(activity).apply {
                textSize = 11.5f
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(2), 0, dp(8))
            }
            perKeyBody.addView(perKeyActiveTokensView)

            val btnResetAllImages = TextView(activity).apply {
                text = "Reset All Images"
                textSize = 12.5f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colPrimary)
                background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                setPadding(dp(12), dp(9), dp(12), dp(9))
                setOnClickListener {
                    ThemeAssetStore.clearAllImages(activity)
                    remotePrefs.resetSection(KeyboardPrefs.SECTION_IMAGES)
                    remotePrefs.bumpThemeAssetsRevision()
                    refreshMediaTabUi()
                    refreshPreviewMediaAssets()
                    onApplied()
                    Toast.makeText(activity, "All theme images cleared", Toast.LENGTH_SHORT).show()
                }
            }
            perKeyBody.addView(btnResetAllImages)
            col.addView(perKeyCard)

            // Card 4: Custom Font (.ttf / .otf)
            val (fontCard, fontBody) = createSectionCard(
                title = "Custom Font (.ttf / .otf)",
                subtitle = "Applies your own typeface to all keyboard labels"
            )
            customFontNameView = TextView(activity).apply {
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurface)
                setPadding(0, dp(8), 0, dp(8))
            }
            fontBody.addView(customFontNameView)

            val fontBtnRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val btnImportFont = TextView(activity).apply {
                text = "Import Font"
                textSize = 12.5f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnPrimaryContainer)
                background = pillBg(colPrimaryContainer, 12)
                setPadding(dp(14), dp(9), dp(14), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(8)
                }
                setOnClickListener {
                    pickFileWithCheck("*/*") { uri ->
                        val ok = ThemeAssetStore.saveCustomFontFromUri(activity, uri)
                        if (ok) {
                            val displayName = resolveDisplayName(uri) ?: "custom_font.ttf"
                            remotePrefs.customFontName = displayName
                            remotePrefs.bumpThemeAssetsRevision()
                            refreshMediaTabUi()
                            refreshPreviewMediaAssets()
                            onApplied()
                            Toast.makeText(activity, "Imported font: $displayName", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(activity, "Invalid font file (.ttf/.otf, max 8 MB)", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            btnResetFont = TextView(activity).apply {
                text = "Reset Font"
                textSize = 12.5f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnSurfaceVariant)
                background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                setPadding(dp(12), dp(9), dp(12), dp(9))
                setOnClickListener {
                    ThemeAssetStore.clearCustomFont(activity)
                    remotePrefs.resetSection(KeyboardPrefs.SECTION_FONT)
                    remotePrefs.bumpThemeAssetsRevision()
                    refreshMediaTabUi()
                    refreshPreviewMediaAssets()
                    onApplied()
                    Toast.makeText(activity, "Font reset to System Default", Toast.LENGTH_SHORT).show()
                }
            }
            fontBtnRow.addView(btnImportFont)
            fontBtnRow.addView(btnResetFont)
            fontBody.addView(fontBtnRow)
            col.addView(fontCard)

            scroll.addView(col)
            return scroll
        }

        private fun createMediaSliderHeader(label: String, initialValue: String): Pair<LinearLayout, TextView> {
            val header = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, 0)
            }
            header.addView(TextView(activity).apply {
                text = label
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurface)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            val chip = TextView(activity).apply {
                text = initialValue
                textSize = 11.5f
                typeface = Typeface.MONOSPACE
                setTextColor(colOnPrimaryContainer)
                background = pillBg(colPrimaryContainer, 100)
                setPadding(dp(9), dp(2), dp(9), dp(2))
            }
            header.addView(chip)
            return header to chip
        }

        private fun pickFileWithCheck(mimeType: String, onPicked: (Uri) -> Unit) {
            val picker = onPickFile
            if (picker == null) {
                Toast.makeText(activity, "File picker unavailable", Toast.LENGTH_SHORT).show()
                return
            }
            picker(mimeType, onPicked)
        }

        private fun resolveDisplayName(uri: Uri): String? {
            try {
                activity.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val name = c.getString(0)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            } catch (_: Throwable) {
            }
            return uri.lastPathSegment?.substringAfterLast('/')
        }

        private fun refreshMediaTabUi() {
            isSyncing = true
            try {
                val hasBg = ThemeAssetStore.hasImage(activity, ThemeAssetStore.SLOT_BG)
                switchBgImageEnabled.isChecked = remotePrefs.bgImageEnabled
                if (hasBg) {
                    bgImageStatusChip.text = "Photo set"
                    bgImageStatusChip.setTextColor(colOkText)
                    bgImageStatusChip.background = pillBg(colOkBg, 100)
                } else {
                    bgImageStatusChip.text = "None"
                    bgImageStatusChip.setTextColor(colOnSurfaceVariant)
                    bgImageStatusChip.background = pillBg(colSurfaceContainer, 100, colOutlineVariant)
                }

                val blur = remotePrefs.bgImageBlurDp.coerceIn(0, 25)
                bgBlurSlider.value = blur.toFloat()
                bgBlurChip.text = "$blur dp"

                val bgDim = (remotePrefs.bgImageDim.coerceIn(0, 90) / 5) * 5
                bgDimSlider.value = bgDim.toFloat()
                bgDimChip.text = "${bgDim}%"

                val keyDim = (remotePrefs.keyImageDim.coerceIn(0, 90) / 5) * 5
                keyImageDimSlider.value = keyDim.toFloat()
                keyImageDimChip.text = "${keyDim}%"

                for ((slot, statusView) in groupImageStatusViews) {
                    val hasImg = ThemeAssetStore.hasImage(activity, slot)
                    statusView.text = if (hasImg) "Custom" else "None"
                    statusView.setTextColor(if (hasImg) colOkText else colOnSurfaceVariant)
                    val clearBtn = groupImageClearBtns[slot]
                    clearBtn?.isEnabled = hasImg
                    clearBtn?.alpha = if (hasImg) 1f else 0.4f
                }

                val perKeyTokens = ThemeAssetStore.listPerKeyImageTokens(activity)
                perKeyActiveTokensView.text = if (perKeyTokens.isEmpty()) {
                    "Active per-key images: None"
                } else {
                    "Active per-key images (${perKeyTokens.size}/40): ${perKeyTokens.joinToString(", ")}"
                }

                val fontName = remotePrefs.customFontName
                val hasFont = fontName.isNotBlank()
                customFontNameView.text = if (hasFont) "Active: $fontName" else "Active: System Default"
                btnResetFont.isEnabled = hasFont
                btnResetFont.alpha = if (hasFont) 1f else 0.4f
            } finally {
                isSyncing = false
            }
        }

        private fun refreshPreviewMediaAssets() {
            previewView.refreshMediaAssets(
                bgEnabled = remotePrefs.bgImageEnabled,
                bgDim = remotePrefs.bgImageDim,
                keyDim = remotePrefs.keyImageDim,
                customFontName = remotePrefs.customFontName
            )
        }

        // =====================================================================
        // TAB 1 — VISUAL BUILDER
        // =====================================================================

        private fun buildVisualTab(): View {
            val scroll = NestedScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            val col = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(4), dp(12), dp(24))
            }

            // Section 1: Background Style (Solid vs Linear Gradient)
            col.addView(buildBackgroundModeCard())

            // Section 2: 2-Column Color Swatches Grid (14 tokens)
            col.addView(buildColorSwatchesCard())

            // Section 3: Shape & Typography Sliders
            col.addView(buildShapeAndTypographyCard())

            scroll.addView(col)
            return scroll
        }

        private fun createSectionCard(title: String, subtitle: String? = null): Pair<MaterialCardView, LinearLayout> {
            val card = MaterialCardView(activity).apply {
                radius = dp(18).toFloat()
                cardElevation = 0f
                strokeWidth = dp(1)
                strokeColor = colOutlineVariant
                setCardBackgroundColor(colSurfaceLow)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
            }
            val body = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(14))
            }
            body.addView(TextView(activity).apply {
                text = title
                textSize = 15f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnSurface)
            })
            if (subtitle != null) {
                body.addView(TextView(activity).apply {
                    text = subtitle
                    textSize = 12f
                    setTextColor(colOnSurfaceVariant)
                    setPadding(0, dp(2), 0, dp(10))
                })
            } else {
                body.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(1, dp(8))
                })
            }
            card.addView(body)
            return card to body
        }

        private fun buildBackgroundModeCard(): View {
            val (card, body) = createSectionCard("Background Fill", "Solid color or linear gradient backdrop")

            val (segView, segs) = createSegmentedControl(arrayOf("Solid", "Linear Gradient")) { idx ->
                if (idx == 0) {
                    val solid = currentOverrides.bg ?: currentOverrides.bgGradient?.startColor ?: baseThemeSample.colorBgKeyboard
                    mutateVisual("bg") { it.copy(bg = solid, bgGradient = null) }
                } else {
                    val existing = currentOverrides.bgGradient
                    val startC = existing?.startColor ?: currentOverrides.bg ?: baseThemeSample.colorBgKeyboard
                    val endC = existing?.endColor ?: shiftColorForGradient(startC)
                    val angle = existing?.angleDeg ?: 135f
                    mutateVisual("bg-gradient") { it.copy(bgGradient = CssGradient(angle, startC, endC)) }
                }
            }
            bgModeSegments = segs
            body.addView(segView)

            gradientControlsContainer = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = pillBg(colSurfaceContainer, 14)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                visibility = View.GONE
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }

            // Start & End color picker row
            val colorRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            val (startTile, sDot, sHex) = createCompactSwatchTile("Start Color") {
                val g = currentOverrides.bgGradient ?: CssGradient(135f, baseThemeSample.colorBgKeyboard, shiftColorForGradient(baseThemeSample.colorBgKeyboard))
                showColorPickerDialog("Gradient Start", g.startColor) { chosen ->
                    mutateVisual("bg-gradient") { ov ->
                        val cur = ov.bgGradient ?: g
                        ov.copy(bgGradient = CssGradient(cur.angleDeg, chosen, cur.endColor))
                    }
                }
            }
            gradStartDot = sDot
            gradStartHex = sHex
            (startTile.layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)

            val (endTile, eDot, eHex) = createCompactSwatchTile("End Color") {
                val g = currentOverrides.bgGradient ?: CssGradient(135f, baseThemeSample.colorBgKeyboard, shiftColorForGradient(baseThemeSample.colorBgKeyboard))
                showColorPickerDialog("Gradient End", g.endColor) { chosen ->
                    mutateVisual("bg-gradient") { ov ->
                        val cur = ov.bgGradient ?: g
                        ov.copy(bgGradient = CssGradient(cur.angleDeg, cur.startColor, chosen))
                    }
                }
            }
            gradEndDot = eDot
            gradEndHex = eHex
            colorRow.addView(startTile)
            colorRow.addView(endTile)
            gradientControlsContainer.addView(colorRow)

            // Angle slider (0..360 step 15)
            val angleHeader = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }
            angleHeader.addView(TextView(activity).apply {
                text = "Gradient angle"
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurfaceVariant)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            gradAngleChip = createMonoChip("135°")
            angleHeader.addView(gradAngleChip)
            gradientControlsContainer.addView(angleHeader)

            gradAngleSlider = Slider(activity).apply {
                valueFrom = 0f
                valueTo = 360f
                stepSize = 15f
                value = 135f
                addOnChangeListener { _, newValue, fromUser ->
                    val deg = newValue.roundToInt()
                    gradAngleChip.text = "${deg}°"
                    if (fromUser && !isSyncing) {
                        mutateVisual("bg-gradient") { ov ->
                            val cur = ov.bgGradient ?: CssGradient(135f, baseThemeSample.colorBgKeyboard, shiftColorForGradient(baseThemeSample.colorBgKeyboard))
                            ov.copy(bgGradient = CssGradient(deg.toFloat(), cur.startColor, cur.endColor))
                        }
                    }
                }
            }
            gradientControlsContainer.addView(gradAngleSlider)
            body.addView(gradientControlsContainer)

            return card
        }

        private fun createCompactSwatchTile(
            label: String,
            onClick: () -> Unit
        ): Triple<LinearLayout, View, TextView> {
            val tile = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(colSurfaceLow, 12, colOutlineVariant)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { onClick() }
            }
            val dot = View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                    marginEnd = dp(9)
                }
            }
            val textCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(activity).apply {
                text = label
                textSize = 12.5f
                maxLines = 1
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurface)
            })
            val hexTv = TextView(activity).apply {
                text = "#000000"
                textSize = 11f
                maxLines = 1
                typeface = Typeface.MONOSPACE
                setTextColor(colOnSurfaceVariant)
            }
            textCol.addView(hexTv)
            tile.addView(dot)
            tile.addView(textCol)
            return Triple(tile, dot, hexTv)
        }

        private fun buildColorSwatchesCard(): View {
            val (card, body) = createSectionCard("Colors", "Tap any swatch to open the HSV + Alpha + Hex picker")

            var idx = 0
            while (idx < swatchSlots.size) {
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        if (idx + 2 < swatchSlots.size) bottomMargin = dp(8)
                    }
                }
                for (colIdx in 0 until 2) {
                    val slotIdx = idx + colIdx
                    if (slotIdx < swatchSlots.size) {
                        val slot = swatchSlots[slotIdx]
                        val (tile, dot, hexTv) = createCompactSwatchTile(slot.label) {
                            showColorPickerDialog(slot.label, slot.getter()) { chosen ->
                                slot.setter(chosen)
                            }
                        }
                        if (colIdx == 0) {
                            (tile.layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
                        }
                        slot.dotView = dot
                        slot.hexView = hexTv
                        row.addView(tile)
                    } else {
                        row.addView(View(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                        })
                    }
                }
                body.addView(row)
                idx += 2
            }

            return card
        }

        private fun buildShapeAndTypographyCard(): View {
            val (card, body) = createSectionCard("Shape & Typography", "Updates live preview on every drag frame")

            // 1. Key radius (0..20 dp, step 1)
            val (rChip, rSlider) = addSliderRow(body, "Key radius", 0f, 20f, 1f, "6 dp") { v ->
                radiusChip.text = "${v.roundToInt()} dp"
                mutateVisual("key-radius") { it.copy(keyRadiusDp = v) }
            }
            radiusChip = rChip
            radiusSlider = rSlider

            // 2. Border width (0..3 dp, step 0.5)
            val (bwChip, bwSlider) = addSliderRow(body, "Border width", 0f, 3f, 0.5f, "1.0 dp") { v ->
                borderWidthChip.text = String.format(Locale.US, "%.1f dp", v)
                mutateVisual("key-border") { it.copy(keyBorderWidthDp = v) }
            }
            borderWidthChip = bwChip
            borderWidthSlider = bwSlider

            // 3. Key shadow (0..4 dp, step 0.5)
            val (shChip, shSlider) = addSliderRow(body, "Key shadow", 0f, 4f, 0.5f, "1.5 dp") { v ->
                shadowChip.text = String.format(Locale.US, "%.1f dp", v)
                mutateVisual("key-shadow") { it.copy(keyShadowDp = v) }
            }
            shadowChip = shChip
            shadowSlider = shSlider

            // 4. Horizontal gap (0..8 dp, step 0.5)
            val (ghChip, ghSlider) = addSliderRow(body, "Horizontal gap", 0f, 8f, 0.5f, "3.0 dp") { v ->
                gapHChip.text = String.format(Locale.US, "%.1f dp", v)
                mutateVisual("key-gap-h") { it.copy(keyGapHDp = v) }
            }
            gapHChip = ghChip
            gapHSlider = ghSlider

            // 5. Vertical gap (0..8 dp, step 0.5)
            val (gvChip, gvSlider) = addSliderRow(body, "Vertical gap", 0f, 8f, 0.5f, "4.0 dp") { v ->
                gapVChip.text = String.format(Locale.US, "%.1f dp", v)
                mutateVisual("key-gap-v") { it.copy(keyGapVDp = v) }
            }
            gapVChip = gvChip
            gapVSlider = gvSlider

            // 6. Key opacity (20..100%, step 5%)
            val (opChip, opSlider) = addSliderRow(body, "Key opacity", 20f, 100f, 5f, "100%") { v ->
                opacityChip.text = "${v.roundToInt()}%"
                mutateVisual("key-opacity") { it.copy(keyOpacity = (v / 100f).coerceIn(0.1f, 1f)) }
            }
            opacityChip = opChip
            opacitySlider = opSlider

            // 7. Font size (14..26 sp, step 1)
            val (fsChip, fsSlider) = addSliderRow(body, "Font size", 14f, 26f, 1f, "20 sp") { v ->
                fontSizeChip.text = "${v.roundToInt()} sp"
                mutateVisual("font-size") { it.copy(fontSizeSp = v) }
            }
            fontSizeChip = fsChip
            fontSizeSlider = fsSlider

            // 8. Font weight 3-pill selector (Normal | Medium | Bold)
            body.addView(TextView(activity).apply {
                text = "Font weight"
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(8), 0, dp(6))
            })
            val weightValues = arrayOf("normal", "medium", "bold")
            val (fwView, fwSegs) = createSegmentedControl(arrayOf("Normal", "Medium", "Bold")) { idx ->
                mutateVisual("font-weight") { it.copy(fontWeight = weightValues[idx]) }
            }
            fontWeightSegments = fwSegs
            body.addView(fwView)

            // 9. Font family 3-pill selector (Sans | Mono | Serif)
            body.addView(TextView(activity).apply {
                text = "Font family"
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(10), 0, dp(6))
            })
            val familyValues = arrayOf("sans", "mono", "serif")
            val (ffView, ffSegs) = createSegmentedControl(arrayOf("Sans", "Mono", "Serif")) { idx ->
                mutateVisual("font-family") { it.copy(fontFamily = familyValues[idx]) }
            }
            fontFamilySegments = ffSegs
            body.addView(ffView)

            return card
        }

        private fun addSliderRow(
            parent: LinearLayout,
            label: String,
            min: Float,
            max: Float,
            step: Float,
            initialText: String,
            onUserChange: (Float) -> Unit
        ): Pair<TextView, Slider> {
            val header = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) }
            }
            header.addView(TextView(activity).apply {
                text = label
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurfaceVariant)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            val chip = createMonoChip(initialText)
            header.addView(chip)
            parent.addView(header)

            val slider = Slider(activity).apply {
                valueFrom = min
                valueTo = max
                stepSize = step
                value = min
                addOnChangeListener { _, newValue, fromUser ->
                    if (fromUser && !isSyncing) {
                        onUserChange(newValue)
                    }
                }
            }
            parent.addView(slider)
            return chip to slider
        }

        private fun createMonoChip(text: String): TextView = TextView(activity).apply {
            this.text = text
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(colOnPrimaryContainer)
            background = pillBg(colPrimaryContainer, 100)
            setPadding(dp(9), dp(3), dp(9), dp(3))
        }

        // =====================================================================
        // TAB 2 — CSS CODE EDITOR
        // =====================================================================

        private fun buildCodeTab(): View {
            val container = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(4), dp(12), dp(14))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            // Diagnostics + Copy/Paste action row
            val topRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }

            diagnosticPill = TextView(activity).apply {
                text = "Valid • 0 properties"
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOkText)
                background = pillBg(colOkBg, 100)
                setPadding(dp(11), dp(5), dp(11), dp(5))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    if (latestWarnings.isNotEmpty()) {
                        showDiagnosticsDialog()
                    }
                }
            }
            topRow.addView(diagnosticPill)

            topRow.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            })

            val btnCopy = TextView(activity).apply {
                text = "Copy"
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnSecondaryContainer)
                background = pillBg(colSecondaryContainer, 100)
                setPadding(dp(12), dp(5), dp(12), dp(5))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener {
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("True Light CSS", codeEditText.text.toString()))
                    Toast.makeText(activity, "CSS copied", Toast.LENGTH_SHORT).show()
                }
            }
            topRow.addView(btnCopy)

            val btnPaste = TextView(activity).apply {
                text = "Paste"
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnSecondaryContainer)
                background = pillBg(colSecondaryContainer, 100)
                setPadding(dp(12), dp(5), dp(12), dp(5))
                setOnClickListener {
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(activity)?.toString()
                    if (!clipText.isNullOrBlank()) {
                        codeEditText.setText(clipText)
                        codeEditText.setSelection(clipText.length)
                        Toast.makeText(activity, "CSS pasted", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(activity, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            topRow.addView(btnPaste)
            container.addView(topRow)

            // Quick-Insert Chips horizontal strip
            val chipScroll = HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            val chipRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for ((label, snippet) in QUICK_INSERT_SNIPPETS) {
                chipRow.addView(TextView(activity).apply {
                    text = "+ $label"
                    textSize = 11.5f
                    typeface = Typeface.MONOSPACE
                    setTextColor(colOnSurface)
                    background = pillBg(colSurfaceContainer, 100, colOutlineVariant)
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                    setOnClickListener { insertSnippetAtCursor(snippet) }
                })
            }
            chipScroll.addView(chipRow)
            container.addView(chipScroll)

            // Monospace CSS EditText
            codeEditText = EditText(activity).apply {
                typeface = Typeface.MONOSPACE
                textSize = 12.5f
                setTextColor(colOnSurface)
                setHintTextColor(colOnSurfaceVariant)
                hint = "keyboard {\n  bg: #111318;\n}"
                background = pillBg(colSurfaceContainer, 14, colOutlineVariant)
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        if (isSyncing) return
                        selectedPresetIndex = -1
                        updatePresetSelectionUi()
                        syncAllFromCss(s?.toString() ?: "", updateCodeText = false, highlightToken = null)
                    }
                })
            }
            container.addView(codeEditText)

            return container
        }

        private fun insertSnippetAtCursor(snippet: String) {
            val editable = codeEditText.text ?: return
            val selStart = codeEditText.selectionStart.coerceIn(0, editable.length)
            val selEnd = codeEditText.selectionEnd.coerceIn(0, editable.length)
            val start = minOf(selStart, selEnd)
            val end = maxOf(selStart, selEnd)
            editable.replace(start, end, snippet)
            codeEditText.setSelection((start + snippet.length).coerceIn(0, editable.length))
            codeEditText.requestFocus()
        }

        private fun showDiagnosticsDialog() {
            val msg = buildString {
                for (w in latestWarnings) {
                    append("Line ").append(w.line)
                    if (w.property.isNotBlank()) {
                        append(" (").append(w.property).append(")")
                    }
                    append(": ").append(w.message).append('\n')
                }
            }.trimEnd()
            MaterialAlertDialogBuilder(activity)
                .setTitle("CSS Warnings (${latestWarnings.size})")
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show()
        }

        // =====================================================================
        // INLINE MATERIAL 3 HSV + ALPHA + HEX COLOR PICKER DIALOG
        // =====================================================================

        private fun showColorPickerDialog(
            title: String,
            initialColor: Int,
            onColorSelected: (Int) -> Unit
        ) {
            val hsv = FloatArray(3)
            Color.colorToHSV(initialColor, hsv)
            var hue = hsv[0].coerceIn(0f, 360f)
            var sat = (hsv[1] * 100f).coerceIn(0f, 100f)
            var value = (hsv[2] * 100f).coerceIn(0f, 100f)
            var alphaPct = ((Color.alpha(initialColor) / 255f) * 100f).coerceIn(0f, 100f)
            var pickerSyncing = false

            fun computeColor(): Int {
                val a = ((alphaPct / 100f) * 255f).roundToInt().coerceIn(0, 255)
                return Color.HSVToColor(a, floatArrayOf(hue, sat / 100f, value / 100f))
            }

            val root = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(12), dp(18), dp(6))
            }

            // Live color preview banner
            val previewBanner = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(54)
                ).apply { bottomMargin = dp(12) }
            }
            val bannerText = TextView(activity).apply {
                textSize = 14f
                typeface = Typeface.MONOSPACE
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            previewBanner.addView(bannerText)
            root.addView(previewBanner)

            // Editable Hex EditText
            val hexInput = EditText(activity).apply {
                typeface = Typeface.MONOSPACE
                textSize = 14f
                maxLines = 1
                setTextColor(colOnSurface)
                setHintTextColor(colOnSurfaceVariant)
                hint = "#RRGGBB or #AARRGGBB"
                background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                setPadding(dp(12), dp(9), dp(12), dp(9))
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }
            root.addView(hexInput)

            lateinit var hueChip: TextView
            lateinit var hueSlider: Slider
            lateinit var satChip: TextView
            lateinit var satSlider: Slider
            lateinit var valChip: TextView
            lateinit var valSlider: Slider
            lateinit var alpChip: TextView
            lateinit var alpSlider: Slider

            fun refreshPickerUi(updateHexField: Boolean) {
                val c = computeColor()
                val hex = CssThemeParser.formatHexColor(c, includeAlphaIfOpaque = false)
                previewBanner.background = pillBg(c, 14, colOutlineVariant)
                val lum = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c))
                val isTransparentish = Color.alpha(c) < 110
                bannerText.setTextColor(
                    when {
                        isTransparentish -> colOnSurface
                        lum > 148.0 -> 0xFF14171C.toInt()
                        else -> 0xFFFFFFFF.toInt()
                    }
                )
                bannerText.text = hex
                hueChip.text = "${hue.roundToInt()}°"
                satChip.text = "${sat.roundToInt()}%"
                valChip.text = "${value.roundToInt()}%"
                alpChip.text = "${alphaPct.roundToInt()}%"
                if (updateHexField) {
                    pickerSyncing = true
                    hexInput.setText(hex)
                    hexInput.setSelection(hex.length)
                    pickerSyncing = false
                }
            }

            fun makePickerSlider(label: String, max: Float, initial: Float, onVal: (Float) -> Unit): Pair<TextView, Slider> {
                val hdr = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                hdr.addView(TextView(activity).apply {
                    text = label
                    textSize = 12.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(colOnSurfaceVariant)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                val ch = createMonoChip("")
                hdr.addView(ch)
                root.addView(hdr)
                val sl = Slider(activity).apply {
                    valueFrom = 0f
                    valueTo = max
                    stepSize = 1f
                    this.value = initial.roundToInt().toFloat().coerceIn(0f, max)
                    addOnChangeListener { _, v, fromUser ->
                        if (fromUser && !pickerSyncing) {
                            onVal(v)
                            refreshPickerUi(updateHexField = true)
                        }
                    }
                }
                root.addView(sl)
                return ch to sl
            }

            val (hc, hs) = makePickerSlider("Hue", 360f, hue) { hue = it }
            hueChip = hc
            hueSlider = hs

            val (sc, ss) = makePickerSlider("Saturation", 100f, sat) { sat = it }
            satChip = sc
            satSlider = ss

            val (vc, vs) = makePickerSlider("Brightness", 100f, value) { value = it }
            valChip = vc
            valSlider = vs

            val (ac, as_) = makePickerSlider("Opacity", 100f, alphaPct) { alphaPct = it }
            alpChip = ac
            alpSlider = as_

            hexInput.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    if (pickerSyncing) return
                    val parsed = parseHexInput(s?.toString() ?: "") ?: return
                    pickerSyncing = true
                    val tmp = FloatArray(3)
                    Color.colorToHSV(parsed, tmp)
                    hue = tmp[0].coerceIn(0f, 360f)
                    sat = (tmp[1] * 100f).coerceIn(0f, 100f)
                    value = (tmp[2] * 100f).coerceIn(0f, 100f)
                    alphaPct = ((Color.alpha(parsed) / 255f) * 100f).coerceIn(0f, 100f)
                    hueSlider.value = hue.roundToInt().toFloat().coerceIn(0f, 360f)
                    satSlider.value = sat.roundToInt().toFloat().coerceIn(0f, 100f)
                    valSlider.value = value.roundToInt().toFloat().coerceIn(0f, 100f)
                    alpSlider.value = alphaPct.roundToInt().toFloat().coerceIn(0f, 100f)
                    pickerSyncing = false
                    refreshPickerUi(updateHexField = false)
                }
            })

            // 12 curated quick-pick palette dots (2 rows of 6)
            root.addView(TextView(activity).apply {
                text = "Quick palette"
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(4), 0, dp(6))
            })
            for (r in 0 until 2) {
                val dotRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { if (r == 0) bottomMargin = dp(8) }
                }
                for (cIdx in 0 until 6) {
                    val quickColor = QUICK_PICK_COLORS[r * 6 + cIdx]
                    val slotWrap = FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f)
                    }
                    val dot = View(activity).apply {
                        background = swatchCircleBg(quickColor)
                        layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER)
                        setOnClickListener {
                            pickerSyncing = true
                            val tmp = FloatArray(3)
                            Color.colorToHSV(quickColor, tmp)
                            hue = tmp[0].coerceIn(0f, 360f)
                            sat = (tmp[1] * 100f).coerceIn(0f, 100f)
                            value = (tmp[2] * 100f).coerceIn(0f, 100f)
                            alphaPct = ((Color.alpha(quickColor) / 255f) * 100f).coerceIn(0f, 100f)
                            hueSlider.value = hue.roundToInt().toFloat().coerceIn(0f, 360f)
                            satSlider.value = sat.roundToInt().toFloat().coerceIn(0f, 100f)
                            valSlider.value = value.roundToInt().toFloat().coerceIn(0f, 100f)
                            alpSlider.value = alphaPct.roundToInt().toFloat().coerceIn(0f, 100f)
                            pickerSyncing = false
                            refreshPickerUi(updateHexField = true)
                        }
                    }
                    slotWrap.addView(dot)
                    dotRow.addView(slotWrap)
                }
                root.addView(dotRow)
            }

            refreshPickerUi(updateHexField = true)

            val scrollWrap = NestedScrollView(activity).apply {
                addView(root)
            }

            MaterialAlertDialogBuilder(activity)
                .setTitle(title)
                .setView(scrollWrap)
                .setPositiveButton("Apply") { _, _ ->
                    onColorSelected(computeColor())
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        private fun parseHexInput(raw: String): Int? {
            val cleaned = raw.trim().removePrefix("#")
            if (cleaned.length != 6 && cleaned.length != 8) return null
            val parsed = cleaned.toLongOrNull(16) ?: return null
            return if (cleaned.length == 6) {
                (0xFF000000L or parsed).toInt()
            } else {
                parsed.toInt()
            }
        }

        // =====================================================================
        // 2-WAY SYNC ENGINE (VISUAL <-> CSS CODE <-> LIVE PREVIEW)
        // =====================================================================

        private fun mutateVisual(highlightToken: String, transform: (CssThemeOverrides) -> CssThemeOverrides) {
            selectedPresetIndex = -1
            updatePresetSelectionUi()
            currentOverrides = transform(currentOverrides)
            currentCss = CssThemeParser.serialize(currentOverrides)
            syncAllFromCss(currentCss, updateCodeText = true, highlightToken = highlightToken)
        }

        private fun syncAllFromCss(css: String, updateCodeText: Boolean, highlightToken: String?) {
            isSyncing = true
            try {
                currentCss = css
                val result = CssThemeParser.parseWithDiagnostics(css)
                currentOverrides = result.overrides
                latestAppliedCount = result.appliedCount
                latestWarnings = result.warnings

                if (updateCodeText && codeEditText.text.toString() != css) {
                    codeEditText.setText(css)
                    codeEditText.setSelection(css.length)
                }

                updateDiagnosticsPill()
                syncVisualControlsFromOverrides()
                previewView.updateTheme(baseThemeMode, currentCss, highlightToken)
            } finally {
                isSyncing = false
            }
        }

        private fun updateDiagnosticsPill() {
            if (latestWarnings.isEmpty()) {
                diagnosticPill.text = "Valid • $latestAppliedCount properties"
                diagnosticPill.background = pillBg(colOkBg, 100)
                diagnosticPill.setTextColor(colOkText)
            } else {
                val wLabel = if (latestWarnings.size == 1) "1 warning" else "${latestWarnings.size} warnings"
                diagnosticPill.text = "$wLabel • Tap to view"
                diagnosticPill.background = pillBg(colWarnBg, 100)
                diagnosticPill.setTextColor(colWarnText)
            }
        }

        private fun syncVisualControlsFromOverrides() {
            val ov = currentOverrides

            // Background mode (Solid vs Linear Gradient)
            val grad = ov.bgGradient
            updateSegmentedControl(bgModeSegments, if (grad != null) 1 else 0)
            gradientControlsContainer.visibility = if (grad != null) View.VISIBLE else View.GONE
            if (grad != null) {
                gradStartDot.background = swatchCircleBg(grad.startColor)
                gradStartHex.text = CssThemeParser.formatHexColor(grad.startColor)
                gradEndDot.background = swatchCircleBg(grad.endColor)
                gradEndHex.text = CssThemeParser.formatHexColor(grad.endColor)
                val snappedDeg = ((grad.angleDeg / 15f).roundToInt() * 15).coerceIn(0, 360)
                gradAngleChip.text = "${snappedDeg}°"
                if (gradAngleSlider.value.roundToInt() != snappedDeg) {
                    gradAngleSlider.value = snappedDeg.toFloat()
                }
            }

            // All 14 color swatches
            for (slot in swatchSlots) {
                val color = slot.getter()
                slot.dotView?.background = swatchCircleBg(color)
                slot.hexView?.text = CssThemeParser.formatHexColor(color)
            }

            // Sliders
            val radiusDp = (ov.keyRadiusDp ?: 6f).roundToInt().coerceIn(0, 20)
            radiusChip.text = "$radiusDp dp"
            if (radiusSlider.value.roundToInt() != radiusDp) radiusSlider.value = radiusDp.toFloat()

            val bwDp = snapHalf(ov.keyBorderWidthDp ?: 1f, 0f, 3f)
            borderWidthChip.text = String.format(Locale.US, "%.1f dp", bwDp)
            if (abs(borderWidthSlider.value - bwDp) > 0.01f) borderWidthSlider.value = bwDp

            val shDp = snapHalf(ov.keyShadowDp ?: 1.5f, 0f, 4f)
            shadowChip.text = String.format(Locale.US, "%.1f dp", shDp)
            if (abs(shadowSlider.value - shDp) > 0.01f) shadowSlider.value = shDp

            val ghDp = snapHalf(ov.keyGapHDp ?: 3f, 0f, 8f)
            gapHChip.text = String.format(Locale.US, "%.1f dp", ghDp)
            if (abs(gapHSlider.value - ghDp) > 0.01f) gapHSlider.value = ghDp

            val gvDp = snapHalf(ov.keyGapVDp ?: 4f, 0f, 8f)
            gapVChip.text = String.format(Locale.US, "%.1f dp", gvDp)
            if (abs(gapVSlider.value - gvDp) > 0.01f) gapVSlider.value = gvDp

            val opPct = (((ov.keyOpacity ?: 1f) * 100f / 5f).roundToInt() * 5).coerceIn(20, 100)
            opacityChip.text = "${opPct}%"
            if (opacitySlider.value.roundToInt() != opPct) opacitySlider.value = opPct.toFloat()

            val fsSp = (ov.fontSizeSp ?: 20f).roundToInt().coerceIn(14, 26)
            fontSizeChip.text = "$fsSp sp"
            if (fontSizeSlider.value.roundToInt() != fsSp) fontSizeSlider.value = fsSp.toFloat()

            val weightIdx = when (ov.fontWeight?.lowercase(Locale.ROOT)) {
                "medium" -> 1
                "bold" -> 2
                else -> 0
            }
            updateSegmentedControl(fontWeightSegments, weightIdx)

            val familyIdx = when (ov.fontFamily?.lowercase(Locale.ROOT)) {
                "mono", "monospace" -> 1
                "serif" -> 2
                else -> 0
            }
            updateSegmentedControl(fontFamilySegments, familyIdx)
        }

        private fun snapHalf(v: Float, min: Float, max: Float): Float {
            return ((v * 2f).roundToInt() / 2f).coerceIn(min, max)
        }

        private fun shiftColorForGradient(base: Int): Int {
            val hsv = FloatArray(3)
            Color.colorToHSV(base, hsv)
            hsv[0] = (hsv[0] + 24f) % 360f
            hsv[2] = if (hsv[2] > 0.5f) (hsv[2] - 0.12f).coerceAtLeast(0.1f) else (hsv[2] + 0.14f).coerceAtMost(0.95f)
            return Color.HSVToColor(Color.alpha(base), hsv)
        }

        // =====================================================================
        // M3 SEGMENTED CONTROL HELPERS
        // =====================================================================

        private fun createSegmentedControl(
            labels: Array<String>,
            onSelected: (Int) -> Unit
        ): Pair<LinearLayout, Array<TextView>> {
            val segContainer = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                setPadding(dp(3), dp(3), dp(3), dp(3))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            val segments = Array(labels.size) { idx ->
                TextView(activity).apply {
                    text = labels[idx]
                    textSize = 12.5f
                    maxLines = 1
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener {
                        if (!isSyncing) onSelected(idx)
                    }
                }.also { segContainer.addView(it) }
            }
            return segContainer to segments
        }

        private fun updateSegmentedControl(segments: Array<TextView>, selectedIdx: Int) {
            for (i in segments.indices) {
                val tv = segments[i]
                if (i == selectedIdx) {
                    tv.background = pillBg(colPrimaryContainer, 9)
                    tv.setTextColor(colOnPrimaryContainer)
                    tv.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                } else {
                    tv.background = null
                    tv.setTextColor(colOnSurfaceVariant)
                    tv.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                }
            }
        }
    }

    // =========================================================================
    // INTERACTIVE 60FPS LIVE KEYBOARD PREVIEW VIEW (REAL KeyboardTheme + Layout)
    // =========================================================================

    private class LiveKeyboardPreviewView(context: Context) : View(context) {

        private val density = context.resources.displayMetrics.density
        private val theme = KeyboardTheme(density)
        private val layout = KeyboardLayout(theme).apply {
            setDisplayOptions(
                numberRow = false,
                subLabels = true,
                emojiKey = false,
                commaKey = true,
                periodKey = true
            )
            setLanguage(LanguageRegistry.EN_US, multipleLanguages = false)
        }

        private val stripHeightPx = 30f * density
        private val handler = Handler(Looper.getMainLooper())

        // Interactive touch + spring-back + ripple animation state
        private var touchedKey: KeyModel? = null
        private var releasingKey: KeyModel? = null
        private var releaseStartMs: Long = 0L
        private val releaseDurationMs = 145L

        // Token highlight feedback state
        private var simulatedPopupKey: KeyModel? = null
        private var simulatedPopupEndMs: Long = 0L
        private var accentPulseStartMs: Long = 0L
        private var spacePulseStartMs: Long = 0L
        private val pulseDurationMs = 650L

        private val clearSimPopupRunnable = Runnable {
            simulatedPopupKey?.isPressed = false
            simulatedPopupKey = null
            simulatedPopupEndMs = 0L
            invalidate()
        }

        private val accentTintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val accentBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, 1.15f * density)
        }
        private val rippleClipPath = Path()
        private val pulseRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * density
        }
        private val tmpBitmapSrcRect = Rect()
        private val tmpBitmapDstRect = RectF()
        private val tmpBitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val tmpDimPaint = Paint().apply {
            style = Paint.Style.FILL
            color = 0xFF000000.toInt()
        }
        private val tmpPerKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tmpClipPath = Path()

        private val sampleSuggestions = arrayOf("light", "True", "theme")

        init {
            isClickable = true
            syncAuxPaints()
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            handler.removeCallbacks(clearSimPopupRunnable)
            theme.recycleMediaAssets()
        }

        fun refreshMediaAssets(bgEnabled: Boolean, bgDim: Int, keyDim: Int, customFontName: String) {
            theme.loadMediaAssets(context, bgEnabled, bgDim, keyDim, customFontName)
            invalidate()
        }

        private fun drawCenterCroppedBitmap(
            canvas: Canvas,
            bmp: Bitmap,
            dstLeft: Float,
            dstTop: Float,
            dstRight: Float,
            dstBottom: Float
        ) {
            val bw = bmp.width
            val bh = bmp.height
            val dstW = dstRight - dstLeft
            val dstH = dstBottom - dstTop
            if (bw <= 0 || bh <= 0 || dstW <= 0f || dstH <= 0f) return
            val srcAspect = bw.toFloat() / bh.toFloat()
            val dstAspect = dstW / dstH
            if (srcAspect > dstAspect) {
                val cropW = (bh * dstAspect).toInt().coerceIn(1, bw)
                val xOff = (bw - cropW) / 2
                tmpBitmapSrcRect.set(xOff, 0, xOff + cropW, bh)
            } else {
                val cropH = (bw / dstAspect).toInt().coerceIn(1, bh)
                val yOff = (bh - cropH) / 2
                tmpBitmapSrcRect.set(0, yOff, bw, yOff + cropH)
            }
            tmpBitmapDstRect.set(dstLeft, dstTop, dstRight, dstBottom)
            canvas.drawBitmap(bmp, tmpBitmapSrcRect, tmpBitmapDstRect, tmpBitmapPaint)
        }

        private fun resolvePreviewKeyToken(key: KeyModel): String {
            return when (key.type) {
                KeyModel.TYPE_SPACE -> "space"
                KeyModel.TYPE_ENTER -> "enter"
                KeyModel.TYPE_SHIFT -> "shift"
                KeyModel.TYPE_DELETE -> "del"
                KeyModel.TYPE_SWITCH_SYMBOLS -> "sym"
                KeyModel.TYPE_SWITCH_ALPHA -> "abc"
                else -> key.label.lowercase(Locale.ROOT)
            }
        }

        private fun syncAuxPaints() {
            accentTintPaint.color = theme.colorAccent
            accentTintPaint.alpha = 48
            accentBorderPaint.color = theme.colorAccent
            accentBorderPaint.alpha = 135
            pulseRingPaint.color = theme.colorAccent
        }

        fun updateTheme(baseThemeMode: Int, customCss: String, highlightToken: String?) {
            theme.applyTheme(context, baseThemeMode, customCssEnabled = true, customCss = customCss)
            syncAuxPaints()
            if (width > 0 && height > 0) {
                remeasure(width, height)
            }
            if (highlightToken != null) {
                highlightToken(highlightToken)
            } else {
                invalidate()
            }
        }

        fun highlightToken(token: String) {
            val now = SystemClock.uptimeMillis()
            when (token) {
                "key-pressed-bg", "popup-bg", "popup-text-color" -> {
                    handler.removeCallbacks(clearSimPopupRunnable)
                    simulatedPopupKey?.isPressed = false
                    val keyT = layout.alphaKeys.firstOrNull {
                        it.type == KeyModel.TYPE_NORMAL && it.label.equals("t", ignoreCase = true)
                    }
                    if (keyT != null) {
                        keyT.isPressed = true
                        simulatedPopupKey = keyT
                        simulatedPopupEndMs = now + 900L
                        handler.postDelayed(clearSimPopupRunnable, 900L)
                    }
                }
                "accent", "text-on-accent" -> {
                    accentPulseStartMs = now
                }
                "space-bg" -> {
                    spacePulseStartMs = now
                }
            }
            postInvalidateOnAnimation()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0 && h > 0) {
                remeasure(w, h)
            }
        }

        private fun remeasure(w: Int, h: Int) {
            theme.updateBackgroundShader(w.toFloat(), h.toFloat())
            val keyAreaH = (h - stripHeightPx).coerceAtLeast(1f)
            layout.measure(w, stripHeightPx, keyAreaH, startX = 0f, activeWidth = w)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val x = event.x
            val y = event.y
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    if (y >= stripHeightPx) {
                        handler.removeCallbacks(clearSimPopupRunnable)
                        simulatedPopupKey?.isPressed = false
                        simulatedPopupKey = null
                        val key = findKeyAt(x, y)
                        if (key != null) {
                            touchedKey = key
                            key.isPressed = true
                            invalidate()
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val cur = touchedKey
                    if (cur != null) {
                        val next = if (y >= stripHeightPx) findKeyAt(x, y) else null
                        if (next !== cur) {
                            cur.isPressed = false
                            touchedKey = next
                            next?.isPressed = true
                            invalidate()
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val cur = touchedKey
                    touchedKey = null
                    if (cur != null) {
                        cur.isPressed = false
                        if (event.actionMasked == MotionEvent.ACTION_UP && cur.type == KeyModel.TYPE_SHIFT) {
                            layout.updateShiftState(shifted = !layout.isShifted, caps = false)
                        }
                        releasingKey = cur
                        releaseStartMs = SystemClock.uptimeMillis()
                        postInvalidateOnAnimation()
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        private fun findKeyAt(x: Float, y: Float): KeyModel? {
            val keys = layout.getActiveKeys()
            for (i in keys.indices) {
                val k = keys[i]
                if (k.bounds.contains(x, y)) return k
            }
            var best: KeyModel? = null
            var bestDist = Float.MAX_VALUE
            for (i in keys.indices) {
                val k = keys[i]
                val dx = x - k.bounds.centerX()
                val dy = y - k.bounds.centerY()
                val d = dx * dx + dy * dy
                if (d < bestDist) {
                    bestDist = d
                    best = k
                }
            }
            return best
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val now = SystemClock.uptimeMillis()
            var needsNextFrame = false

            theme.updateBackgroundShader(w, h)

            // 1. Keyboard background (+ optional RGB_565 backdrop image)
            canvas.drawRect(0f, 0f, w, h, theme.bgPaint)
            val bgBmp = theme.bgImageBitmap
            if (bgBmp != null && !bgBmp.isRecycled) {
                drawCenterCroppedBitmap(canvas, bgBmp, 0f, 0f, w, h)
                val bgDim = theme.bgImageDimAlpha
                if (bgDim > 0) {
                    tmpDimPaint.alpha = bgDim
                    canvas.drawRect(0f, 0f, w, h, tmpDimPaint)
                }
            }

            // Compute accent / space pulse progress
            val accentPulse = computePulse(now, accentPulseStartMs)
            if (accentPulse > 0f) needsNextFrame = true else accentPulseStartMs = 0L

            val spacePulse = computePulse(now, spacePulseStartMs)
            if (spacePulse > 0f) needsNextFrame = true else spacePulseStartMs = 0L

            // 2. Top Suggestion Bar (3 sample pills, center highlighted in accent)
            drawMiniSuggestionStrip(canvas, w, accentPulse)

            // 3. Draw 4-row mini-keyboard
            val keys = layout.getActiveKeys()
            val radius = theme.keyCornerRadius
            val hasShadow = theme.keyShadowHeight > 0f && (theme.colorKeyShadow ushr 24) > 0
            val hasBorder = theme.keyBorderWidth > 0f && (theme.colorKeyBorder ushr 24) > 0

            // Slightly scale key text proportionally for compact preview height
            val origPrimarySize = theme.textPrimaryPaint.textSize
            val origOnAccentSize = theme.textOnAccentPaint.textSize
            val origSpecialSize = theme.textSpecialPaint.textSize
            val origSpaceSize = theme.textSpacePaint.textSize
            val origSubSize = theme.textSecondaryPaint.textSize
            val textScale = 0.78f
            theme.textPrimaryPaint.textSize = origPrimarySize * textScale
            theme.textOnAccentPaint.textSize = origOnAccentSize * textScale
            theme.textSpecialPaint.textSize = origSpecialSize * textScale
            theme.textSpacePaint.textSize = origSpaceSize * 0.85f
            theme.textSecondaryPaint.textSize = origSubSize * 0.82f

            for (i in keys.indices) {
                val key = keys[i]
                val b = key.bounds
                val isShiftActive = key.type == KeyModel.TYPE_SHIFT && (layout.isShifted || layout.isCapsLock)
                val isAccentKey = key.type == KeyModel.TYPE_ENTER || isShiftActive
                val token = resolvePreviewKeyToken(key)
                val perKeyOverride = theme.perKeyOverrides[token]
                val keyRadius = perKeyOverride?.radiusDp?.let { (it * density).coerceIn(0f, 32f * density) } ?: radius

                val baseBgPaint = when {
                    key.isPressed -> theme.keyPressedPaint
                    key.type == KeyModel.TYPE_ENTER -> theme.enterBgPaint
                    isShiftActive -> theme.shiftActivePaint
                    key.type == KeyModel.TYPE_DELETE -> theme.backspaceBgPaint
                    key.type == KeyModel.TYPE_SPACE -> theme.spaceBgPaint
                    key.type != KeyModel.TYPE_NORMAL -> theme.keySpecialPaint
                    else -> theme.keyBgPaint
                }
                val bgPaint = if (!key.isPressed && perKeyOverride?.bg != null) {
                    tmpPerKeyPaint.style = Paint.Style.FILL
                    tmpPerKeyPaint.color = perKeyOverride.bg
                    tmpPerKeyPaint
                } else {
                    baseBgPaint
                }

                var releaseProgress = -1f
                if (!key.isPressed && releasingKey === key) {
                    val elapsed = now - releaseStartMs
                    if (elapsed in 0L until releaseDurationMs) {
                        val t = elapsed.toFloat() / releaseDurationMs.toFloat()
                        val inv = 1f - t
                        releaseProgress = 1f - inv * inv * inv
                        needsNextFrame = true
                    } else {
                        releasingKey = null
                    }
                }

                var scale = when {
                    key.isPressed -> 0.93f
                    releaseProgress >= 0f -> 0.93f + 0.07f * releaseProgress + 0.025f * sin(releaseProgress * PI).toFloat()
                    else -> 1f
                }
                val depthY = when {
                    key.isPressed -> 1.8f * density
                    releaseProgress >= 0f -> 1.8f * density * (1f - releaseProgress)
                    else -> 0f
                }
                if (key.type == KeyModel.TYPE_ENTER && accentPulse > 0f) {
                    scale += 0.07f * accentPulse
                } else if (key.type == KeyModel.TYPE_SPACE && spacePulse > 0f) {
                    scale += 0.05f * spacePulse
                }

                val applyXform = abs(scale - 1f) > 0.001f || depthY > 0.05f
                if (applyXform) {
                    canvas.save()
                    if (depthY > 0.05f) canvas.translate(0f, depthY)
                    if (abs(scale - 1f) > 0.001f) canvas.scale(scale, scale, b.centerX(), b.centerY())
                }

                if (hasShadow && !key.isPressed) {
                    theme.reusableRectF.set(b.left, b.top + theme.keyShadowHeight, b.right, b.bottom + theme.keyShadowHeight)
                    canvas.drawRoundRect(theme.reusableRectF, keyRadius, keyRadius, theme.keyShadowPaint)
                }

                canvas.drawRoundRect(b, keyRadius, keyRadius, bgPaint)

                // Optional per-key or per-group keycap bitmap
                val keyBmp = theme.perKeyBitmaps[token] ?: when (key.type) {
                    KeyModel.TYPE_ENTER -> theme.enterImageBitmap
                    KeyModel.TYPE_SPACE -> theme.spaceImageBitmap
                    KeyModel.TYPE_NORMAL -> theme.keyImageBitmap
                    else -> theme.specialImageBitmap
                }
                if (keyBmp != null && !keyBmp.isRecycled) {
                    tmpClipPath.rewind()
                    tmpClipPath.addRoundRect(b, keyRadius, keyRadius, Path.Direction.CW)
                    canvas.save()
                    canvas.clipPath(tmpClipPath)
                    drawCenterCroppedBitmap(canvas, keyBmp, b.left, b.top, b.right, b.bottom)
                    val kDim = theme.keyImageDimAlpha
                    if (kDim > 0) {
                        tmpDimPaint.alpha = kDim
                        canvas.drawRect(b, tmpDimPaint)
                    }
                    canvas.restore()
                }

                // Release ripple glow
                if (releaseProgress >= 0f) {
                    rippleClipPath.rewind()
                    rippleClipPath.addRoundRect(b, keyRadius, keyRadius, Path.Direction.CW)
                    canvas.save()
                    canvas.clipPath(rippleClipPath)
                    val rippleR = b.height() * 0.25f + (b.width() * 0.85f) * releaseProgress
                    val prevAlpha = accentTintPaint.alpha
                    accentTintPaint.alpha = ((1f - releaseProgress) * 90f).toInt().coerceIn(0, 255)
                    canvas.drawCircle(b.centerX(), b.centerY(), rippleR, accentTintPaint)
                    accentTintPaint.alpha = prevAlpha
                    canvas.restore()
                }

                val overrideBorder = perKeyOverride?.border
                if (overrideBorder != null && (overrideBorder ushr 24) > 0) {
                    tmpPerKeyPaint.style = Paint.Style.STROKE
                    tmpPerKeyPaint.strokeWidth = maxOf(theme.keyBorderWidth, density)
                    tmpPerKeyPaint.color = overrideBorder
                    canvas.drawRoundRect(b, keyRadius, keyRadius, tmpPerKeyPaint)
                } else if (hasBorder) {
                    canvas.drawRoundRect(b, keyRadius, keyRadius, theme.keyBorderPaint)
                }

                // Highlight ring for Spacebar pulse
                if (key.type == KeyModel.TYPE_SPACE && spacePulse > 0f) {
                    pulseRingPaint.alpha = (spacePulse * 220f).toInt().coerceIn(0, 255)
                    canvas.drawRoundRect(b, keyRadius, keyRadius, pulseRingPaint)
                }

                drawPreviewKeyContent(canvas, key, isAccentKey, perKeyOverride?.textColor)

                val sub = key.subLabel
                if (sub != null && key.type == KeyModel.TYPE_NORMAL) {
                    canvas.drawText(
                        sub,
                        b.right - b.width() * 0.21f,
                        b.top + b.height() * 0.28f,
                        theme.textSecondaryPaint
                    )
                }

                if (applyXform) {
                    canvas.restore()
                }
            }

            // Restore paint sizes
            theme.textPrimaryPaint.textSize = origPrimarySize
            theme.textOnAccentPaint.textSize = origOnAccentSize
            theme.textSpecialPaint.textSize = origSpecialSize
            theme.textSpacePaint.textSize = origSpaceSize
            theme.textSecondaryPaint.textSize = origSubSize

            // 4. Floating Key Preview Popup (real touch OR simulated highlight on 't')
            val popupKey = when {
                touchedKey != null && touchedKey?.type == KeyModel.TYPE_NORMAL -> touchedKey
                simulatedPopupKey != null && now < simulatedPopupEndMs -> simulatedPopupKey
                else -> null
            }
            if (popupKey != null) {
                drawPreviewPopup(canvas, popupKey, radius)
                if (simulatedPopupKey != null) needsNextFrame = true
            }

            if (needsNextFrame) {
                postInvalidateOnAnimation()
            }
        }

        private fun computePulse(now: Long, startMs: Long): Float {
            if (startMs <= 0L) return 0f
            val elapsed = now - startMs
            if (elapsed !in 0L until pulseDurationMs) return 0f
            val t = elapsed.toFloat() / pulseDurationMs.toFloat()
            return sin(t * PI).toFloat().coerceIn(0f, 1f)
        }

        private fun drawMiniSuggestionStrip(canvas: Canvas, w: Float, accentPulse: Float) {
            val h = stripHeightPx
            canvas.drawRect(0f, 0f, w, h, theme.stripBgPaint)
            canvas.drawRect(0f, h - density, w, h, theme.stripDividerPaint)

            val cy = (h - density) * 0.5f

            // Subtle '>' chevron circle on left
            val toggleCx = 16f * density
            val toggleR = 9.5f * density
            val prevSpAlpha = theme.keySpecialPaint.alpha
            theme.keySpecialPaint.alpha = (prevSpAlpha * 0.6f).toInt().coerceIn(0, 255)
            canvas.drawCircle(toggleCx, cy, toggleR, theme.keySpecialPaint)
            theme.keySpecialPaint.alpha = prevSpAlpha
            val chS = 3.2f * density
            canvas.drawLine(toggleCx - chS * 0.4f, cy - chS * 0.85f, toggleCx + chS * 0.45f, cy, theme.iconSecondaryPaint)
            canvas.drawLine(toggleCx + chS * 0.45f, cy, toggleCx - chS * 0.4f, cy + chS * 0.85f, theme.iconSecondaryPaint)

            // 3 sample suggestion pills (center highlighted in accent)
            val sugLeft = 32f * density
            val sugRight = w - 6f * density
            val sugW = (sugRight - sugLeft).coerceAtLeast(1f)
            val sideW = sugW * 0.30f
            val centerW = sugW * 0.40f
            val pillPadV = 4f * density
            val pillH = (h - density - pillPadV * 2f).coerceAtLeast(14f * density)
            val pillR = pillH * 0.5f

            val origSugSize = theme.suggestionTextPaint.textSize
            val origSugBoldSize = theme.suggestionBoldPaint.textSize
            theme.suggestionTextPaint.textSize = 12f * density
            theme.suggestionBoldPaint.textSize = 12f * density

            val slotLefts = floatArrayOf(sugLeft, sugLeft + sideW, sugLeft + sideW + centerW)
            val slotRights = floatArrayOf(sugLeft + sideW, sugLeft + sideW + centerW, sugRight)

            for (i in 0 until 3) {
                val isCenter = (i == 1)
                val sl = slotLefts[i]
                val sr = slotRights[i]
                if (isCenter) {
                    canvas.save()
                    if (accentPulse > 0f) {
                        val s = 1f + 0.06f * accentPulse
                        canvas.scale(s, s, (sl + sr) * 0.5f, cy)
                    }
                    theme.reusableRectF.set(sl + 2f * density, pillPadV, sr - 2f * density, h - density - pillPadV)
                    canvas.drawRoundRect(theme.reusableRectF, pillR, pillR, accentTintPaint)
                    canvas.drawRoundRect(theme.reusableRectF, pillR, pillR, accentBorderPaint)
                    val p = theme.suggestionBoldPaint
                    val base = cy - (p.descent() + p.ascent()) * 0.5f
                    canvas.drawText(sampleSuggestions[i], (sl + sr) * 0.5f, base, p)
                    canvas.restore()
                } else {
                    val p = theme.suggestionTextPaint
                    val base = cy - (p.descent() + p.ascent()) * 0.5f
                    canvas.drawText(sampleSuggestions[i], (sl + sr) * 0.5f, base, p)
                }
            }

            theme.suggestionTextPaint.textSize = origSugSize
            theme.suggestionBoldPaint.textSize = origSugBoldSize
        }

        private fun drawPreviewKeyContent(canvas: Canvas, key: KeyModel, isAccentKey: Boolean, perKeyTextColor: Int? = null) {
            val b = key.bounds
            val cx = b.centerX()
            val cy = b.centerY()
            val s = minOf(b.width(), b.height()) * 0.27f

            when (key.type) {
                KeyModel.TYPE_SHIFT -> {
                    val path = theme.reusablePath
                    path.reset()
                    path.moveTo(cx, cy - s * 0.90f)
                    path.lineTo(cx + s * 0.85f, cy + s * 0.05f)
                    path.lineTo(cx + s * 0.36f, cy + s * 0.05f)
                    path.lineTo(cx + s * 0.36f, cy + s * 0.72f)
                    path.lineTo(cx - s * 0.36f, cy + s * 0.72f)
                    path.lineTo(cx - s * 0.36f, cy + s * 0.05f)
                    path.lineTo(cx - s * 0.85f, cy + s * 0.05f)
                    path.close()
                    val paint = if (isAccentKey && !key.isPressed) theme.iconOnAccentFillPaint else theme.iconPaint
                    canvas.drawPath(path, paint)
                }
                KeyModel.TYPE_DELETE -> {
                    val path = theme.reusablePath
                    path.reset()
                    path.moveTo(cx - s * 1.0f, cy)
                    path.lineTo(cx - s * 0.40f, cy - s * 0.60f)
                    path.lineTo(cx + s * 0.92f, cy - s * 0.60f)
                    path.lineTo(cx + s * 0.92f, cy + s * 0.60f)
                    path.lineTo(cx - s * 0.40f, cy + s * 0.60f)
                    path.close()
                    canvas.drawPath(path, theme.iconPaint)
                    val xCx = cx + s * 0.22f
                    val arm = s * 0.26f
                    canvas.drawLine(xCx - arm, cy - arm, xCx + arm, cy + arm, theme.iconPaint)
                    canvas.drawLine(xCx + arm, cy - arm, xCx - arm, cy + arm, theme.iconPaint)
                }
                KeyModel.TYPE_ENTER -> {
                    val paint = if (key.isPressed) theme.iconPaint else theme.iconOnAccentPaint
                    val path = theme.reusablePath
                    path.reset()
                    path.moveTo(cx + s * 0.74f, cy - s * 0.50f)
                    path.lineTo(cx + s * 0.74f, cy + s * 0.18f)
                    path.lineTo(cx - s * 0.72f, cy + s * 0.18f)
                    canvas.drawPath(path, paint)
                    path.reset()
                    path.moveTo(cx - s * 0.28f, cy - s * 0.24f)
                    path.lineTo(cx - s * 0.76f, cy + s * 0.18f)
                    path.lineTo(cx - s * 0.28f, cy + s * 0.60f)
                    canvas.drawPath(path, paint)
                }
                KeyModel.TYPE_SPACE -> {
                    val p = theme.textSpacePaint
                    val prevColor = p.color
                    if (perKeyTextColor != null && !key.isPressed) p.color = perKeyTextColor
                    val label = theme.spaceLabelOverride ?: key.label
                    val base = cy - (p.descent() + p.ascent()) * 0.5f
                    if (label.isNotEmpty()) canvas.drawText(label, cx, base, p)
                    p.color = prevColor
                }
                KeyModel.TYPE_SWITCH_SYMBOLS, KeyModel.TYPE_SWITCH_ALPHA -> {
                    val p = theme.textSpecialPaint
                    val base = cy - (p.descent() + p.ascent()) * 0.5f
                    canvas.drawText(key.label, cx, base, p)
                }
                else -> {
                    val p = if (isAccentKey && !key.isPressed) theme.textOnAccentPaint else theme.textPrimaryPaint
                    val prevColor = p.color
                    if (perKeyTextColor != null && !key.isPressed) p.color = perKeyTextColor
                    val displayLabel = when (theme.keyLabelCase) {
                        "lower" -> key.label.lowercase(Locale.ROOT)
                        "upper" -> key.label.uppercase(Locale.ROOT)
                        else -> key.label
                    }
                    val base = cy - (p.descent() + p.ascent()) * 0.5f
                    canvas.drawText(displayLabel, cx, base, p)
                    p.color = prevColor
                }
            }
        }

        private fun drawPreviewPopup(canvas: Canvas, key: KeyModel, radius: Float) {
            val kb = key.bounds
            val popW = kb.width() * 1.32f
            val popH = kb.height() * 1.18f
            val left = (kb.centerX() - popW * 0.5f).coerceIn(2f, width - popW - 2f)
            val top = (kb.top - popH - 4f * density).coerceAtLeast(2f)
            theme.reusableRectF.set(left, top, left + popW, top + popH)

            canvas.drawRoundRect(theme.reusableRectF, radius * 1.3f, radius * 1.3f, theme.popupBgPaint)
            if (theme.keyBorderWidth > 0f && (theme.colorKeyBorder ushr 24) > 0) {
                canvas.drawRoundRect(theme.reusableRectF, radius * 1.3f, radius * 1.3f, theme.keyBorderPaint)
            }

            val origSize = theme.popupTextPaint.textSize
            theme.popupTextPaint.textSize = origSize * 0.80f
            val base = theme.reusableRectF.centerY() - (theme.popupTextPaint.descent() + theme.popupTextPaint.ascent()) * 0.5f
            canvas.drawText(key.label, theme.reusableRectF.centerX(), base, theme.popupTextPaint)
            theme.popupTextPaint.textSize = origSize
        }
    }
}
