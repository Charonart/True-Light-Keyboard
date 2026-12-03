package com.truelight.ime.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import com.truelight.ime.config.CssGradient
import com.truelight.ime.config.CssThemeParser
import com.truelight.ime.config.KeyboardPrefs
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Preallocated Paint and geometry objects for 100% zero-allocation onDraw.
 * Supports:
 *  - Android 12+ Material You Dynamic Color (zero external libraries!)
 *  - Automatic System Dark / Light adaptation on all Android versions
 *  - Explicit Dark, AMOLED Black, and Light themes
 *  - Optional CSS-like custom style sheet overrides via CssThemeParser
 */
class KeyboardTheme(val density: Float) {

    var colorBgKeyboard = 0xFF1E1F22.toInt()
    var bgGradient: CssGradient? = null
    var colorBgKey = 0xFF2B2D30.toInt()
    var colorBgKeyPressed = 0xFF4E5157.toInt()
    var colorBgKeySpecial = 0xFF393B40.toInt()
    var colorBgSpace = colorBgKey
    var colorKeyBorder = 0x22FFFFFF
    var colorKeyShadow = 0x55000000
    var colorTextPrimary = 0xFFFFFFFF.toInt()
    var colorTextSecondary = 0xFF9DA0A8.toInt()
    var colorAccent = 0xFF3574F0.toInt()
    var colorTextOnAccent = 0xFFFFFFFF.toInt()
    var colorStripBg = 0xFF17181B.toInt()
    var colorStripDivider = 0xFF32353B.toInt()
    var colorPopupBg = 0xFF45484F.toInt()
    var colorPopupText = colorTextPrimary

    // Customizable precision keycap geometry & typography (mutated only on theme/CSS change)
    var keyCornerRadius = 6f * density
    var keyMarginH = 2.8f * density
    var keyMarginV = 4f * density
    var keyBorderWidth = maxOf(1f, 0.75f * density)
    var keyShadowHeight = 1.5f * density
    var baseFontSizePx = 20f * density
    var keyOpacity = 1f
    var fontWeight = "normal"
    var fontFamily = "sans"

    // Cached background gradient shader bounds (0 allocations in onDraw)
    private var shaderW = 0f
    private var shaderH = 0f
    private var shaderDirty = true

    // Preallocated Paint objects (mutated in-place on theme change -> 0 allocation in onDraw)
    val bgPaint = Paint().apply {
        style = Paint.Style.FILL
    }

    val keyBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    val keyPressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    val keySpecialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    val spaceBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    val keyBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = keyBorderWidth
    }

    val keyShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    val textPrimaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 20f * density
        typeface = Typeface.DEFAULT
    }

    val textOnAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 20f * density
        typeface = Typeface.DEFAULT
    }

    val textSpecialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 14.5f * density
        typeface = Typeface.DEFAULT
    }

    val textSpacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 13.5f * density
        typeface = Typeface.DEFAULT
    }

    val textSecondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 10.5f * density
        typeface = Typeface.DEFAULT
    }

    val stripBgPaint = Paint().apply {
        style = Paint.Style.FILL
    }

    val stripDividerPaint = Paint().apply {
        style = Paint.Style.FILL
    }

    val suggestionTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 15.5f * density
        typeface = Typeface.DEFAULT
    }

    val suggestionBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 15.5f * density
        typeface = Typeface.DEFAULT_BOLD
    }

    val clipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        textSize = 13.5f * density
        typeface = Typeface.DEFAULT
    }

    val popupBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    val popupTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 26f * density
        typeface = Typeface.DEFAULT_BOLD
    }

    val popupSubTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 12f * density
        typeface = Typeface.DEFAULT_BOLD
    }

    val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.0f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val iconSecondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.75f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val iconOnAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.1f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    val iconOnAccentFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    // Reusable geometry instances (0 allocations in onDraw)
    val reusableRectF = RectF()
    val reusablePath = Path()

    init {
        syncPaints()
    }

    fun applyTheme(
        context: Context,
        themeMode: Int,
        customCssEnabled: Boolean = false,
        customCss: String = ""
    ) {
        // Reset precision geometry, gradient, opacity & typography defaults
        keyCornerRadius = 6f * density
        keyMarginH = 2.8f * density
        keyMarginV = 4f * density
        keyBorderWidth = maxOf(1f, 0.75f * density)
        keyShadowHeight = 1.5f * density
        baseFontSizePx = 20f * density
        bgGradient = null
        keyOpacity = 1f
        fontWeight = "normal"
        fontFamily = "sans"
        shaderDirty = true

        val isSystemNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        when (themeMode) {
            KeyboardPrefs.THEME_AMOLED -> applyAmoledPalette()
            KeyboardPrefs.THEME_DARK -> applyDarkPalette()
            KeyboardPrefs.THEME_LIGHT -> applyLightPalette()
            else -> {
                // THEME_SYSTEM: Use Android 12+ Material You Dynamic Color if available
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    applyDynamicSystemPalette(context, isSystemNight)
                } else if (isSystemNight) {
                    applyDarkPalette()
                } else {
                    applyLightPalette()
                }
            }
        }

        colorBgSpace = colorBgKey
        colorPopupText = colorTextPrimary

        if (customCssEnabled && customCss.isNotBlank()) {
            val css = CssThemeParser.parse(customCss)
            css.bg?.let { colorBgKeyboard = it }
            css.bgGradient?.let {
                bgGradient = it
                shaderDirty = true
            }
            css.stripBg?.let { colorStripBg = it }
            css.stripDivider?.let { colorStripDivider = it }
            css.keyBg?.let {
                colorBgKey = it
                colorBgSpace = it
            }
            css.keySpecialBg?.let { colorBgKeySpecial = it }
            css.keyPressedBg?.let {
                colorBgKeyPressed = it
                colorPopupBg = it
            }
            css.spaceBg?.let { colorBgSpace = it }
            css.popupBg?.let { colorPopupBg = it }
            css.keyBorder?.let { colorKeyBorder = it }
            css.keyBorderWidthDp?.let { keyBorderWidth = (it * density).coerceIn(0f, 6f * density) }
            css.keyRadiusDp?.let { keyCornerRadius = (it * density).coerceIn(0f, 24f * density) }
            css.keyGapHDp?.let { keyMarginH = ((it * 0.5f) * density).coerceIn(0f, 10f * density) }
            css.keyGapVDp?.let { keyMarginV = ((it * 0.5f) * density).coerceIn(0f, 12f * density) }
            css.keyShadowDp?.let { keyShadowHeight = (it * density).coerceIn(0f, 6f * density) }
            css.keyShadowColor?.let { colorKeyShadow = it }
            css.keyOpacity?.let { keyOpacity = it.coerceIn(0.2f, 1f) }
            css.textColor?.let {
                colorTextPrimary = it
                colorPopupText = it
            }
            css.popupTextColor?.let { colorPopupText = it }
            css.subtextColor?.let { colorTextSecondary = it }
            css.accent?.let { colorAccent = it }
            css.textOnAccent?.let { colorTextOnAccent = it }
            css.fontSizeSp?.let { baseFontSizePx = (it * density).coerceIn(12f * density, 32f * density) }
            css.fontWeight?.let { fontWeight = it }
            css.fontFamily?.let { fontFamily = it }
        }

        syncPaints()
    }

    fun updateBackgroundShader(widthPx: Float, heightPx: Float) {
        val grad = bgGradient
        if (grad == null || widthPx <= 0f || heightPx <= 0f) {
            bgPaint.shader = null
            return
        }
        if (!shaderDirty && shaderW == widthPx && shaderH == heightPx) {
            return
        }

        val rad = Math.toRadians(grad.angleDeg.toDouble())
        val dx = sin(rad).toFloat()
        val dy = -cos(rad).toFloat()
        val cx = widthPx * 0.5f
        val cy = heightPx * 0.5f
        val halfLen = (abs(dx) * widthPx + abs(dy) * heightPx) * 0.5f

        bgPaint.shader = LinearGradient(
            cx - dx * halfLen,
            cy - dy * halfLen,
            cx + dx * halfLen,
            cy + dy * halfLen,
            grad.startColor,
            grad.endColor,
            Shader.TileMode.CLAMP
        )
        shaderW = widthPx
        shaderH = heightPx
        shaderDirty = false
    }

    private fun applyDynamicSystemPalette(context: Context, isNight: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (isNight) {
            colorBgKeyboard = context.getColor(android.R.color.system_neutral1_900)
            colorStripBg = context.getColor(android.R.color.system_neutral1_1000)
            colorBgKey = context.getColor(android.R.color.system_neutral1_800)
            colorBgKeySpecial = context.getColor(android.R.color.system_neutral2_700)
            colorBgKeyPressed = context.getColor(android.R.color.system_accent1_700)
            colorPopupBg = context.getColor(android.R.color.system_accent2_700)
            colorKeyBorder = 0x20FFFFFF
            colorKeyShadow = 0x48000000
            colorAccent = context.getColor(android.R.color.system_accent1_200)
            colorTextOnAccent = context.getColor(android.R.color.system_accent1_900)
            colorTextPrimary = context.getColor(android.R.color.system_neutral1_50)
            colorTextSecondary = context.getColor(android.R.color.system_neutral2_300)
            colorStripDivider = context.getColor(android.R.color.system_neutral2_700)
        } else {
            colorBgKeyboard = context.getColor(android.R.color.system_neutral1_100)
            colorStripBg = context.getColor(android.R.color.system_neutral1_50)
            colorBgKey = context.getColor(android.R.color.system_neutral1_0)
            colorBgKeySpecial = context.getColor(android.R.color.system_neutral2_200)
            colorBgKeyPressed = context.getColor(android.R.color.system_accent1_200)
            colorPopupBg = context.getColor(android.R.color.system_accent1_100)
            colorKeyBorder = 0x1A000000
            colorKeyShadow = 0x26000000
            colorAccent = context.getColor(android.R.color.system_accent1_600)
            colorTextOnAccent = context.getColor(android.R.color.system_neutral1_0)
            colorTextPrimary = context.getColor(android.R.color.system_neutral1_900)
            colorTextSecondary = context.getColor(android.R.color.system_neutral2_600)
            colorStripDivider = context.getColor(android.R.color.system_neutral2_200)
        }
    }

    private fun applyDarkPalette() {
        colorBgKeyboard = 0xFF1E1F22.toInt()
        colorStripBg = 0xFF17181B.toInt()
        colorBgKey = 0xFF2B2D30.toInt()
        colorBgKeyPressed = 0xFF4E5157.toInt()
        colorBgKeySpecial = 0xFF393B40.toInt()
        colorPopupBg = 0xFF45484F.toInt()
        colorKeyBorder = 0x1FFFFFFF
        colorKeyShadow = 0x55000000
        colorTextPrimary = 0xFFFFFFFF.toInt()
        colorTextSecondary = 0xFF9DA0A8.toInt()
        colorAccent = 0xFF3574F0.toInt()
        colorTextOnAccent = 0xFFFFFFFF.toInt()
        colorStripDivider = 0xFF32353B.toInt()
    }

    private fun applyAmoledPalette() {
        colorBgKeyboard = 0xFF000000.toInt()
        colorStripBg = 0xFF000000.toInt()
        colorBgKey = 0xFF141518.toInt()
        colorBgKeyPressed = 0xFF32353B.toInt()
        colorBgKeySpecial = 0xFF1E2025.toInt()
        colorPopupBg = 0xFF2B2E35.toInt()
        colorKeyBorder = 0x2AFFFFFF
        colorKeyShadow = 0x00000000
        colorTextPrimary = 0xFFF5F6F8.toInt()
        colorTextSecondary = 0xFF8A8E96.toInt()
        colorAccent = 0xFF3574F0.toInt()
        colorTextOnAccent = 0xFFFFFFFF.toInt()
        colorStripDivider = 0xFF222429.toInt()
    }

    private fun applyLightPalette() {
        colorBgKeyboard = 0xFFE8ECF1.toInt()
        colorStripBg = 0xFFF4F6F9.toInt()
        colorBgKey = 0xFFFFFFFF.toInt()
        colorBgKeyPressed = 0xFFCFD8E6.toInt()
        colorBgKeySpecial = 0xFFD5DCE4.toInt()
        colorPopupBg = 0xFFFFFFFF.toInt()
        colorKeyBorder = 0x1C000000
        colorKeyShadow = 0x2A000000
        colorTextPrimary = 0xFF1A1C1E.toInt()
        colorTextSecondary = 0xFF5F6368.toInt()
        colorAccent = 0xFF1A73E8.toInt()
        colorTextOnAccent = 0xFFFFFFFF.toInt()
        colorStripDivider = 0xFFCFD6DF.toInt()
    }

    private fun applyOpacity(color: Int, opacity: Float): Int {
        val baseAlpha = (color ushr 24) and 0xFF
        val scaledAlpha = (baseAlpha * opacity).toInt().coerceIn(0, 255)
        return (scaledAlpha shl 24) or (color and 0x00FFFFFF)
    }

    private fun syncPaints() {
        bgPaint.color = colorBgKeyboard
        if (bgGradient == null) {
            bgPaint.shader = null
        }

        keyBgPaint.color = applyOpacity(colorBgKey, keyOpacity)
        keyPressedPaint.color = colorBgKeyPressed
        keySpecialPaint.color = applyOpacity(colorBgKeySpecial, keyOpacity)
        spaceBgPaint.color = applyOpacity(colorBgSpace, keyOpacity)
        accentPaint.color = colorAccent

        keyBorderPaint.color = colorKeyBorder
        keyBorderPaint.strokeWidth = keyBorderWidth
        keyShadowPaint.color = colorKeyShadow

        val baseFamily = when (fontFamily) {
            "mono" -> Typeface.MONOSPACE
            "serif" -> Typeface.SERIF
            else -> Typeface.SANS_SERIF
        }
        val typefaceStyle = when (fontWeight) {
            "bold" -> Typeface.BOLD
            else -> Typeface.NORMAL
        }
        val resolvedTypeface = Typeface.create(baseFamily, typefaceStyle)
        val fakeBold = fontWeight == "medium"

        textPrimaryPaint.color = colorTextPrimary
        textPrimaryPaint.textSize = baseFontSizePx
        textPrimaryPaint.typeface = resolvedTypeface
        textPrimaryPaint.isFakeBoldText = fakeBold

        textOnAccentPaint.color = colorTextOnAccent
        textOnAccentPaint.textSize = baseFontSizePx
        textOnAccentPaint.typeface = resolvedTypeface
        textOnAccentPaint.isFakeBoldText = fakeBold

        textSpecialPaint.color = colorTextPrimary
        textSpecialPaint.textSize = (baseFontSizePx * 0.725f).coerceIn(11f * density, 18f * density)
        textSpecialPaint.typeface = resolvedTypeface
        textSpecialPaint.isFakeBoldText = fakeBold

        textSpacePaint.color = colorTextSecondary
        textSpacePaint.textSize = 13.5f * density
        textSpacePaint.typeface = resolvedTypeface
        textSpacePaint.isFakeBoldText = fakeBold

        textSecondaryPaint.color = colorTextSecondary

        stripBgPaint.color = colorStripBg
        stripDividerPaint.color = colorStripDivider
        suggestionTextPaint.color = colorTextPrimary
        suggestionBoldPaint.color = colorAccent
        clipTextPaint.color = colorTextPrimary

        popupBgPaint.color = colorPopupBg
        popupTextPaint.color = colorPopupText
        popupTextPaint.textSize = (baseFontSizePx * 1.3f).coerceAtLeast(22f * density)
        popupTextPaint.typeface = resolvedTypeface
        popupTextPaint.isFakeBoldText = fakeBold
        popupSubTextPaint.color = colorAccent

        iconPaint.color = colorTextPrimary
        iconSecondaryPaint.color = colorTextSecondary
        iconOnAccentPaint.color = colorTextOnAccent
        iconFillPaint.color = colorTextPrimary
        iconOnAccentFillPaint.color = colorTextOnAccent
    }
}
