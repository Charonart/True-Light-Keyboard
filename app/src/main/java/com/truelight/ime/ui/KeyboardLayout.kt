package com.truelight.ime.ui

import com.truelight.ime.config.CustomLayerSpec
import com.truelight.ime.config.KeyActionKind
import com.truelight.ime.config.KeyOverrideSpec
import com.truelight.ime.config.KeymapCodec
import com.truelight.ime.lang.LanguageRegistry
import com.truelight.ime.lang.LanguageSpec
import com.truelight.ime.ui.theme.KeyboardTheme

/**
 * Dynamic, zero-allocation-in-onDraw Key Layout Engine.
 * Supports all Group 1 languages, optional dedicated number row,
 * dedicated comma key, zero dead zones via nearest-key hit resolution,
 * Symbols, Symbols-Shift, and Numpad.
 */
class KeyboardLayout(private val theme: KeyboardTheme) {

    enum class Mode {
        ALPHA,
        SYMBOLS,
        SYMBOLS_SHIFT,
        NUMPAD,
        CUSTOM_LAYER
    }

    var currentMode = Mode.ALPHA
    var activeCustomLayerId: String? = null
    var isShifted = false
    var isCapsLock = false
    var showNumberRow = false
    var showSubLabels = true
    var showEmojiKey = false
    var showCommaKey = true
    var showPeriodKey = true

    var activeLanguage: LanguageSpec = LanguageRegistry.EN_US
        private set

    var hasMultipleLanguages = false
        private set

    var horizontalOffsetX: Float = 0f
        private set

    var contentWidth: Int = 0
        private set

    private var lastWidth = 0
    private var lastStartX = 0f
    private var lastActiveWidth = 0
    private var lastTopOffset = 0f
    private var lastKeyAreaHeight = 0f

    // Track dynamic row counts for active language alpha layout
    private var numberRowCount = 0
    private var r0Count = 0
    private var r1Count = 0
    private var r2LetterCount = 0

    // Preallocated key lists
    val alphaKeys = ArrayList<KeyModel>(64)
    val symbolKeys = ArrayList<KeyModel>(40)
    val symbolShiftKeys = ArrayList<KeyModel>(40)
    val numpadKeys = ArrayList<KeyModel>(16)
    val customLayerKeys = ArrayList<KeyModel>(64)

    private val customLayerRowSizes = ArrayList<Int>(8)
    private var keymapEnabled: Boolean = true
    private var lastOverridesJson: String? = null
    private var lastLayersJson: String? = null
    private var overridesByToken: Map<String, KeyOverrideSpec> = emptyMap()
    private var customLayers: List<CustomLayerSpec> = KeymapCodec.defaultLayers()

    init {
        buildAlphaKeys()
        buildSymbolKeys()
        buildSymbolShiftKeys()
        buildNumpadKeys()
    }

    fun setLanguage(spec: LanguageSpec, multipleLanguages: Boolean) {
        this.activeLanguage = spec
        this.hasMultipleLanguages = multipleLanguages
        this.isShifted = false
        this.isCapsLock = false
        buildAlphaKeys()
        buildSymbolKeys()
        buildSymbolShiftKeys()
        if (lastWidth > 0 && lastKeyAreaHeight > 0f) {
            measure(lastWidth, lastTopOffset, lastKeyAreaHeight, lastStartX, lastActiveWidth)
        }
    }

    fun setDisplayOptions(
        numberRow: Boolean,
        subLabels: Boolean,
        emojiKey: Boolean = false,
        commaKey: Boolean = true,
        periodKey: Boolean = true
    ) {
        val numberRowChanged = (this.showNumberRow != numberRow)
        val emojiKeyChanged = (this.showEmojiKey != emojiKey)
        val commaKeyChanged = (this.showCommaKey != commaKey)
        val periodKeyChanged = (this.showPeriodKey != periodKey)
        this.showNumberRow = numberRow
        this.showSubLabels = subLabels
        this.showEmojiKey = emojiKey
        this.showCommaKey = commaKey
        this.showPeriodKey = periodKey
        if (numberRowChanged || emojiKeyChanged || commaKeyChanged || periodKeyChanged) {
            buildAlphaKeys()
            if (emojiKeyChanged) {
                buildSymbolKeys()
                buildSymbolShiftKeys()
            }
            if (isShifted || isCapsLock) {
                updateShiftState(isShifted, isCapsLock)
            }
            if (lastWidth > 0 && lastKeyAreaHeight > 0f) {
                measure(lastWidth, lastTopOffset, lastKeyAreaHeight, lastStartX, lastActiveWidth)
            }
        }
    }

    private fun buildSpaceLabel(): String {
        return if (hasMultipleLanguages) {
            "${activeLanguage.spaceLabel} · ${activeLanguage.shortCode}"
        } else {
            activeLanguage.spaceLabel
        }
    }

    private fun defaultTokenForKey(key: KeyModel): String {
        return when (key.type) {
            KeyModel.TYPE_SHIFT -> "shift"
            KeyModel.TYPE_DELETE -> "del"
            KeyModel.TYPE_ENTER -> "enter"
            KeyModel.TYPE_SPACE -> "space"
            KeyModel.TYPE_SWITCH_SYMBOLS -> "sym"
            KeyModel.TYPE_SWITCH_ALPHA -> "abc"
            KeyModel.TYPE_EMOJI -> "emoji"
            KeyModel.TYPE_SWITCH_LANG -> "lang"
            KeyModel.TYPE_SWITCH_NUMPAD -> "numpad"
            else -> key.label.lowercase()
        }
    }

    private fun assignDefaultTokens(keys: List<KeyModel>) {
        for (i in 0 until keys.size) {
            val k = keys[i]
            k.token = defaultTokenForKey(k)
        }
    }

    private fun applyOverrideSpec(key: KeyModel, spec: KeyOverrideSpec) {
        if (spec.label != null) {
            key.label = spec.label
        }
        if (spec.tap != null && spec.tap.kind != KeyActionKind.NONE) {
            key.customTapKind = spec.tap.kind
            key.customTapValue = spec.tap.value
        }
        if (spec.longPress != null && spec.longPress.kind != KeyActionKind.NONE) {
            key.customLongKind = spec.longPress.kind
            key.customLongValue = spec.longPress.value
        }
        if (spec.flickUp != null && spec.flickUp.kind != KeyActionKind.NONE) {
            key.flickUpKind = spec.flickUp.kind
            key.flickUpValue = spec.flickUp.value
        }
        if (spec.flickDown != null && spec.flickDown.kind != KeyActionKind.NONE) {
            key.flickDownKind = spec.flickDown.kind
            key.flickDownValue = spec.flickDown.value
        }
        if (spec.flickLeft != null && spec.flickLeft.kind != KeyActionKind.NONE) {
            key.flickLeftKind = spec.flickLeft.kind
            key.flickLeftValue = spec.flickLeft.value
        }
        if (spec.flickRight != null && spec.flickRight.kind != KeyActionKind.NONE) {
            key.flickRightKind = spec.flickRight.kind
            key.flickRightValue = spec.flickRight.value
        }
        if (spec.doubleTap != null && spec.doubleTap.kind != KeyActionKind.NONE) {
            key.doubleTapKind = spec.doubleTap.kind
            key.doubleTapValue = spec.doubleTap.value
        }
        if (spec.weight != null) {
            key.weight = spec.weight.coerceIn(KeymapCodec.MIN_KEY_WEIGHT, KeymapCodec.MAX_KEY_WEIGHT)
        }
    }

    private fun applyOverridesToAlphaKeys() {
        for (i in 0 until alphaKeys.size) {
            val key = alphaKeys[i]
            key.resetCustomOverrides()
            if (keymapEnabled && overridesByToken.isNotEmpty()) {
                val spec = overridesByToken[key.token]
                if (spec != null) {
                    applyOverrideSpec(key, spec)
                }
            }
        }
    }

    fun getEnabledCustomLayers(): List<CustomLayerSpec> {
        val out = ArrayList<CustomLayerSpec>(customLayers.size)
        for (i in 0 until customLayers.size) {
            val layer = customLayers[i]
            if (layer.enabled) out.add(layer)
        }
        return out
    }

    fun getActiveCustomLayerName(): String? {
        if (currentMode != Mode.CUSTOM_LAYER) return null
        val id = activeCustomLayerId ?: return null
        for (i in 0 until customLayers.size) {
            if (customLayers[i].id == id) return customLayers[i].name
        }
        return null
    }

    fun applyKeymapConfig(enabled: Boolean, overridesJson: String, layersJson: String) {
        val enabledChanged = (keymapEnabled != enabled)
        val overridesChanged = (lastOverridesJson != overridesJson)
        val layersChanged = (lastLayersJson != layersJson)
        if (!enabledChanged && !overridesChanged && !layersChanged) return

        keymapEnabled = enabled
        if (overridesChanged) {
            lastOverridesJson = overridesJson
            val parsed = KeymapCodec.parseOverrides(overridesJson)
            overridesByToken = if (parsed.isEmpty()) {
                emptyMap()
            } else {
                val map = HashMap<String, KeyOverrideSpec>(parsed.size * 2)
                for (i in 0 until parsed.size) {
                    val spec = parsed[i]
                    map[spec.token] = spec
                }
                map
            }
        }
        if (layersChanged) {
            lastLayersJson = layersJson
            customLayers = KeymapCodec.parseLayers(layersJson)
        }

        if (enabledChanged || overridesChanged) {
            buildAlphaKeys()
            if (isShifted || isCapsLock) {
                updateShiftState(isShifted, isCapsLock)
            }
        }

        if (currentMode == Mode.CUSTOM_LAYER) {
            val id = activeCustomLayerId
            val activeLayer = if (id != null) customLayers.firstOrNull { it.id == id && it.enabled } else null
            if (activeLayer != null) {
                buildCustomLayerKeys(activeLayer)
            } else {
                currentMode = Mode.ALPHA
                activeCustomLayerId = null
                customLayerKeys.clear()
                customLayerRowSizes.clear()
            }
        }

        if (lastWidth > 0 && lastKeyAreaHeight > 0f) {
            measure(lastWidth, lastTopOffset, lastKeyAreaHeight, lastStartX, lastActiveWidth)
        }
    }

    private fun buildCustomLayerKeys(layer: CustomLayerSpec) {
        customLayerKeys.clear()
        customLayerRowSizes.clear()
        for (rIdx in 0 until layer.rows.size) {
            val row = layer.rows[rIdx]
            if (row.isEmpty()) continue
            customLayerRowSizes.add(row.size)
            for (cIdx in 0 until row.size) {
                val spec = row[cIdx]
                val tap = spec.tap
                var keyType = KeyModel.TYPE_NORMAL
                var keyCode = 0
                when (tap.kind) {
                    KeyActionKind.ACTION -> when (tap.value.uppercase()) {
                        "DELETE" -> {
                            keyType = KeyModel.TYPE_DELETE
                            keyCode = KeyModel.CODE_DELETE
                        }
                        "ENTER" -> {
                            keyType = KeyModel.TYPE_ENTER
                            keyCode = KeyModel.CODE_ENTER
                        }
                        "SPACE" -> {
                            keyType = KeyModel.TYPE_SPACE
                            keyCode = KeyModel.CODE_SPACE
                        }
                        "SHIFT" -> {
                            keyType = KeyModel.TYPE_SHIFT
                            keyCode = KeyModel.CODE_SHIFT
                        }
                        "EMOJI" -> {
                            keyType = KeyModel.TYPE_EMOJI
                            keyCode = KeyModel.CODE_EMOJI
                        }
                        "LANG_SWITCH" -> {
                            keyType = KeyModel.TYPE_SWITCH_LANG
                            keyCode = KeyModel.CODE_SWITCH_LANG
                        }
                    }
                    KeyActionKind.SWITCH_LAYER -> {
                        keyType = KeyModel.TYPE_SWITCH_ALPHA
                        keyCode = KeyModel.CODE_SWITCH_ALPHA
                    }
                    KeyActionKind.TEXT -> {
                        keyCode = if (tap.value.length == 1) tap.value[0].code else 0
                    }
                }

                val km = KeyModel(
                    code = keyCode,
                    label = spec.label,
                    subLabel = null,
                    type = keyType
                )
                km.token = spec.id
                km.weight = spec.weight.coerceIn(KeymapCodec.MIN_KEY_WEIGHT, KeymapCodec.MAX_KEY_WEIGHT)
                km.customTapKind = tap.kind
                km.customTapValue = tap.value
                if (spec.longPress != null && spec.longPress.kind != KeyActionKind.NONE) {
                    km.customLongKind = spec.longPress.kind
                    km.customLongValue = spec.longPress.value
                }
                if (spec.flickUp != null && spec.flickUp.kind != KeyActionKind.NONE) {
                    km.flickUpKind = spec.flickUp.kind
                    km.flickUpValue = spec.flickUp.value
                }
                if (spec.flickDown != null && spec.flickDown.kind != KeyActionKind.NONE) {
                    km.flickDownKind = spec.flickDown.kind
                    km.flickDownValue = spec.flickDown.value
                }
                if (spec.flickLeft != null && spec.flickLeft.kind != KeyActionKind.NONE) {
                    km.flickLeftKind = spec.flickLeft.kind
                    km.flickLeftValue = spec.flickLeft.value
                }
                if (spec.flickRight != null && spec.flickRight.kind != KeyActionKind.NONE) {
                    km.flickRightKind = spec.flickRight.kind
                    km.flickRightValue = spec.flickRight.value
                }
                if (spec.doubleTap != null && spec.doubleTap.kind != KeyActionKind.NONE) {
                    km.doubleTapKind = spec.doubleTap.kind
                    km.doubleTapValue = spec.doubleTap.value
                }
                customLayerKeys.add(km)
            }
        }
    }

    fun switchToCustomLayer(layerId: String): Boolean {
        val target = layerId.trim()
        if (target.isEmpty() || target.equals("alpha", ignoreCase = true) || target.equals("qwerty", ignoreCase = true)) {
            currentMode = Mode.ALPHA
            activeCustomLayerId = null
            return true
        }
        val layer = customLayers.firstOrNull { it.id == target } ?: return false
        buildCustomLayerKeys(layer)
        currentMode = Mode.CUSTOM_LAYER
        activeCustomLayerId = layer.id
        if (lastWidth > 0 && lastKeyAreaHeight > 0f) {
            measureCustomLayer(
                lastStartX,
                lastActiveWidth,
                lastTopOffset,
                lastKeyAreaHeight,
                theme.keyMarginH,
                theme.keyMarginV
            )
        }
        return true
    }

    fun cycleCustomLayer(): String? {
        val enabled = getEnabledCustomLayers()
        if (enabled.isEmpty()) {
            currentMode = Mode.ALPHA
            activeCustomLayerId = null
            return null
        }
        if (currentMode != Mode.CUSTOM_LAYER) {
            val first = enabled[0]
            switchToCustomLayer(first.id)
            return first.name
        }
        val idx = enabled.indexOfFirst { it.id == activeCustomLayerId }
        return if (idx < 0 || idx + 1 >= enabled.size) {
            currentMode = Mode.ALPHA
            activeCustomLayerId = null
            null
        } else {
            val next = enabled[idx + 1]
            switchToCustomLayer(next.id)
            next.name
        }
    }

    private fun buildAlphaKeys() {
        alphaKeys.clear()

        // Optional dedicated number row (1..0)
        numberRowCount = if (showNumberRow) 10 else 0
        if (showNumberRow) {
            val digits = arrayOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
            for (d in digits) {
                alphaKeys.add(KeyModel(code = d[0].code, label = d, type = KeyModel.TYPE_NORMAL))
            }
        }

        val rows = activeLanguage.rows
        val subs = activeLanguage.subLabels

        r0Count = rows[0].size
        for (i in 0 until r0Count) {
            val sub = if (!showNumberRow && subs != null && i < subs[0].size) subs[0][i] else null
            alphaKeys.add(
                KeyModel(
                    code = rows[0][i][0].code,
                    label = rows[0][i],
                    subLabel = sub,
                    type = KeyModel.TYPE_NORMAL
                )
            )
        }

        r1Count = rows[1].size
        for (i in 0 until r1Count) {
            val sub = if (subs != null && i < subs[1].size) subs[1][i] else null
            alphaKeys.add(
                KeyModel(
                    code = rows[1][i][0].code,
                    label = rows[1][i],
                    subLabel = sub,
                    type = KeyModel.TYPE_NORMAL
                )
            )
        }

        // Row 2: Shift, letters, Backspace
        alphaKeys.add(KeyModel(code = KeyModel.CODE_SHIFT, label = "⇧", type = KeyModel.TYPE_SHIFT))
        r2LetterCount = rows[2].size
        for (i in 0 until r2LetterCount) {
            val sub = if (subs != null && i < subs[2].size) subs[2][i] else null
            alphaKeys.add(
                KeyModel(
                    code = rows[2][i][0].code,
                    label = rows[2][i],
                    subLabel = sub,
                    type = KeyModel.TYPE_NORMAL
                )
            )
        }
        alphaKeys.add(KeyModel(code = KeyModel.CODE_DELETE, label = "⌫", type = KeyModel.TYPE_DELETE))

        // Row 3 (100% configurable):
        // ?123, [optional Emoji], [optional Comma], Space, [optional Period], Enter
        alphaKeys.add(KeyModel(code = KeyModel.CODE_SWITCH_SYMBOLS, label = "?123", type = KeyModel.TYPE_SWITCH_SYMBOLS))
        if (showEmojiKey) {
            alphaKeys.add(KeyModel(code = KeyModel.CODE_EMOJI, label = "", type = KeyModel.TYPE_EMOJI))
        }
        if (showCommaKey) {
            alphaKeys.add(KeyModel(code = ','.code, label = ",", subLabel = "!", type = KeyModel.TYPE_NORMAL))
        }
        alphaKeys.add(KeyModel(code = KeyModel.CODE_SPACE, label = buildSpaceLabel(), type = KeyModel.TYPE_SPACE))
        if (showPeriodKey) {
            alphaKeys.add(KeyModel(code = '.'.code, label = ".", subLabel = "?", type = KeyModel.TYPE_NORMAL))
        }
        alphaKeys.add(KeyModel(code = KeyModel.CODE_ENTER, label = "↵", type = KeyModel.TYPE_ENTER))
        assignDefaultTokens(alphaKeys)
        applyOverridesToAlphaKeys()
    }

    private fun buildSymbolKeys() {
        symbolKeys.clear()
        val r0 = arrayOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        for (s in r0) symbolKeys.add(KeyModel(code = s[0].code, label = s, type = KeyModel.TYPE_NORMAL))

        val r1 = arrayOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/")
        for (s in r1) symbolKeys.add(KeyModel(code = s[0].code, label = s, type = KeyModel.TYPE_NORMAL))

        symbolKeys.add(KeyModel(code = KeyModel.CODE_SHIFT, label = "=\\<", type = KeyModel.TYPE_SHIFT))
        val r2 = arrayOf("*", "\"", "'", ":", ";", "!", "?")
        for (s in r2) symbolKeys.add(KeyModel(code = s[0].code, label = s, type = KeyModel.TYPE_NORMAL))
        symbolKeys.add(KeyModel(code = KeyModel.CODE_DELETE, label = "⌫", type = KeyModel.TYPE_DELETE))

        symbolKeys.add(KeyModel(code = KeyModel.CODE_SWITCH_ALPHA, label = "ABC", type = KeyModel.TYPE_SWITCH_ALPHA))
        if (showEmojiKey) {
            symbolKeys.add(KeyModel(code = KeyModel.CODE_EMOJI, label = "", type = KeyModel.TYPE_EMOJI))
        }
        symbolKeys.add(KeyModel(code = ','.code, label = ",", type = KeyModel.TYPE_NORMAL))
        symbolKeys.add(KeyModel(code = KeyModel.CODE_SPACE, label = buildSpaceLabel(), type = KeyModel.TYPE_SPACE))
        symbolKeys.add(KeyModel(code = '.'.code, label = ".", type = KeyModel.TYPE_NORMAL))
        symbolKeys.add(KeyModel(code = KeyModel.CODE_ENTER, label = "↵", type = KeyModel.TYPE_ENTER))
        assignDefaultTokens(symbolKeys)
    }

    private fun buildSymbolShiftKeys() {
        symbolShiftKeys.clear()
        val r0 = arrayOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆")
        for (s in r0) symbolShiftKeys.add(KeyModel(code = s[0].code, label = s, type = KeyModel.TYPE_NORMAL))

        val r1 = arrayOf("£", "¥", "€", "¢", "^", "°", "=", "{", "}", "\\")
        for (s in r1) symbolShiftKeys.add(KeyModel(code = s[0].code, label = s, type = KeyModel.TYPE_NORMAL))

        symbolShiftKeys.add(KeyModel(code = KeyModel.CODE_SHIFT, label = "?123", type = KeyModel.TYPE_SHIFT))
        val r2 = arrayOf("©", "®", "™", "%", "[", "]")
        for (s in r2) symbolShiftKeys.add(KeyModel(code = s[0].code, label = s, type = KeyModel.TYPE_NORMAL))
        symbolShiftKeys.add(KeyModel(code = KeyModel.CODE_DELETE, label = "⌫", type = KeyModel.TYPE_DELETE))

        symbolShiftKeys.add(KeyModel(code = KeyModel.CODE_SWITCH_ALPHA, label = "ABC", type = KeyModel.TYPE_SWITCH_ALPHA))
        if (showEmojiKey) {
            symbolShiftKeys.add(KeyModel(code = KeyModel.CODE_EMOJI, label = "", type = KeyModel.TYPE_EMOJI))
        }
        symbolShiftKeys.add(KeyModel(code = '<'.code, label = "<", type = KeyModel.TYPE_NORMAL))
        symbolShiftKeys.add(KeyModel(code = KeyModel.CODE_SPACE, label = buildSpaceLabel(), type = KeyModel.TYPE_SPACE))
        symbolShiftKeys.add(KeyModel(code = '>'.code, label = ">", type = KeyModel.TYPE_NORMAL))
        symbolShiftKeys.add(KeyModel(code = KeyModel.CODE_ENTER, label = "↵", type = KeyModel.TYPE_ENTER))
        assignDefaultTokens(symbolShiftKeys)
    }

    private fun buildNumpadKeys() {
        numpadKeys.clear()
        numpadKeys.add(KeyModel(code = '1'.code, label = "1", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = '2'.code, label = "2", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = '3'.code, label = "3", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = KeyModel.CODE_DELETE, label = "⌫", type = KeyModel.TYPE_DELETE))

        numpadKeys.add(KeyModel(code = '4'.code, label = "4", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = '5'.code, label = "5", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = '6'.code, label = "6", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = '-'.code, label = "-", type = KeyModel.TYPE_NORMAL))

        numpadKeys.add(KeyModel(code = '7'.code, label = "7", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = '8'.code, label = "8", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = '9'.code, label = "9", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = '+'.code, label = "+", type = KeyModel.TYPE_NORMAL))

        numpadKeys.add(KeyModel(code = KeyModel.CODE_SWITCH_ALPHA, label = "ABC", type = KeyModel.TYPE_SWITCH_ALPHA))
        numpadKeys.add(KeyModel(code = '0'.code, label = "0", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = '.'.code, label = ".", type = KeyModel.TYPE_NORMAL))
        numpadKeys.add(KeyModel(code = KeyModel.CODE_ENTER, label = "↵", type = KeyModel.TYPE_ENTER))
        assignDefaultTokens(numpadKeys)
    }

    fun getActiveKeys(): List<KeyModel> {
        return when (currentMode) {
            Mode.ALPHA -> alphaKeys
            Mode.SYMBOLS -> symbolKeys
            Mode.SYMBOLS_SHIFT -> symbolShiftKeys
            Mode.NUMPAD -> numpadKeys
            Mode.CUSTOM_LAYER -> customLayerKeys
        }
    }

    fun measure(
        width: Int,
        topOffset: Float,
        keyAreaHeight: Float,
        startX: Float = 0f,
        activeWidth: Int = width
    ) {
        val safeActiveW = if (activeWidth > 0) activeWidth.coerceAtMost(width.coerceAtLeast(1)) else width
        lastWidth = width
        lastStartX = startX
        lastActiveWidth = safeActiveW
        lastTopOffset = topOffset
        lastKeyAreaHeight = keyAreaHeight
        horizontalOffsetX = startX
        contentWidth = safeActiveW

        val mh = theme.keyMarginH
        val mv = theme.keyMarginV

        measureAlpha(startX, safeActiveW, topOffset, keyAreaHeight, mh, mv)

        // Symbols, Symbols-Shift, and Numpad fill the exact same keyAreaHeight -> zero vertical jump
        val rowHeight4 = keyAreaHeight / 4f
        measureSymbols(startX, safeActiveW, topOffset, rowHeight4, mh, mv)
        measureSymbolShift(startX, safeActiveW, topOffset, rowHeight4, mh, mv)
        measureNumpad(startX, safeActiveW, topOffset, rowHeight4, mh, mv)
        if (customLayerKeys.isNotEmpty()) {
            measureCustomLayer(startX, safeActiveW, topOffset, keyAreaHeight, mh, mv)
        }
    }

    private fun hasCustomWeight(keys: List<KeyModel>, startIdx: Int, count: Int): Boolean {
        for (i in 0 until count) {
            if (keys[startIdx + i].weight != 1.0f) return true
        }
        return false
    }

    private fun measureWeightedRow(
        keys: List<KeyModel>,
        startIdx: Int,
        count: Int,
        rowStartX: Float,
        rowTotalWidth: Float,
        y: Float,
        keyHeight: Float,
        mh: Float
    ) {
        var weightSum = 0f
        for (i in 0 until count) {
            weightSum += keys[startIdx + i].weight.coerceIn(KeymapCodec.MIN_KEY_WEIGHT, KeymapCodec.MAX_KEY_WEIGHT)
        }
        val safeSum = if (weightSum > 0f) weightSum else count.toFloat()
        val availW = (rowTotalWidth - mh * (count * 2f)).coerceAtLeast(1f)
        var x = rowStartX + mh
        for (i in 0 until count) {
            val k = keys[startIdx + i]
            val w = k.weight.coerceIn(KeymapCodec.MIN_KEY_WEIGHT, KeymapCodec.MAX_KEY_WEIGHT)
            val kw = availW * (w / safeSum)
            k.bounds.set(x, y, x + kw, y + keyHeight)
            x += kw + mh * 2f
        }
    }

    private fun measureCustomLayer(
        startX: Float,
        width: Int,
        topOffset: Float,
        keyAreaHeight: Float,
        mh: Float,
        mv: Float
    ) {
        val rowCount = customLayerRowSizes.size
        if (rowCount <= 0 || customLayerKeys.isEmpty()) return
        val rowHeight = keyAreaHeight / rowCount.toFloat()
        val keyH = (rowHeight - mv * 2f).coerceAtLeast(1f)
        var idx = 0
        for (r in 0 until rowCount) {
            val count = customLayerRowSizes[r]
            if (idx + count > customLayerKeys.size) break
            val y = topOffset + r * rowHeight + mv
            measureWeightedRow(customLayerKeys, idx, count, startX, width.toFloat(), y, keyH, mh)
            idx += count
        }
    }

    private fun measureAlpha(
        startX: Float,
        width: Int,
        topOffset: Float,
        keyAreaHeight: Float,
        mh: Float,
        mv: Float
    ) {
        val totalRows = if (showNumberRow) 5 else 4
        val rowHeight = keyAreaHeight / totalRows.toFloat()
        var idx = 0
        var curRow = 0

        val keyH = rowHeight - mv * 2

        // Optional number row (10 keys)
        if (showNumberRow) {
            val y = topOffset + curRow * rowHeight + mv
            if (hasCustomWeight(alphaKeys, idx, 10)) {
                measureWeightedRow(alphaKeys, idx, 10, startX, width.toFloat(), y, keyH, mh)
                idx += 10
            } else {
                val kwNum = (width - mh * 20) / 10f
                var x = startX + mh
                for (i in 0 until 10) {
                    alphaKeys[idx++].bounds.set(x, y, x + kwNum, y + keyH)
                    x += kwNum + mh * 2
                }
            }
            curRow++
        }

        // Row 0: r0Count keys (10 or 11 for Russian)
        val kw0 = (width - mh * (r0Count * 2)) / r0Count.toFloat()
        var x = startX + mh
        var y = topOffset + curRow * rowHeight + mv
        if (hasCustomWeight(alphaKeys, idx, r0Count)) {
            measureWeightedRow(alphaKeys, idx, r0Count, startX, width.toFloat(), y, keyH, mh)
            idx += r0Count
        } else {
            for (i in 0 until r0Count) {
                alphaKeys[idx++].bounds.set(x, y, x + kw0, y + keyH)
                x += kw0 + mh * 2
            }
        }
        curRow++

        // Row 1: r1Count keys (centered if fewer than r0Count)
        val kw1 = if (r1Count <= r0Count) kw0 else (width - mh * (r1Count * 2)) / r1Count.toFloat()
        val row1TotalW = kw1 * r1Count + mh * (r1Count * 2)
        val offsetR1 = ((width - row1TotalW) / 2f).coerceAtLeast(0f)
        y = topOffset + curRow * rowHeight + mv
        if (hasCustomWeight(alphaKeys, idx, r1Count)) {
            measureWeightedRow(alphaKeys, idx, r1Count, startX + offsetR1, row1TotalW, y, keyH, mh)
            idx += r1Count
        } else {
            x = startX + offsetR1 + mh
            for (i in 0 until r1Count) {
                alphaKeys[idx++].bounds.set(x, y, x + kw1, y + keyH)
                x += kw1 + mh * 2
            }
        }
        curRow++

        // Row 2: Shift, r2LetterCount keys, Backspace
        val kw10 = (width - mh * 20) / 10f
        val specialW = if (r2LetterCount >= 9) kw10 * 1.1f else kw10 * 1.4f
        val totalColsR2 = r2LetterCount + 2
        val middleW = (width - specialW * 2 - mh * (totalColsR2 * 2)) / r2LetterCount.toFloat()
        y = topOffset + curRow * rowHeight + mv
        if (hasCustomWeight(alphaKeys, idx, totalColsR2)) {
            val availR2 = (width - mh * (totalColsR2 * 2f)).coerceAtLeast(1f)
            var sumR2 = 0f
            for (i in 0 until totalColsR2) {
                val baseW = if (i == 0 || i == totalColsR2 - 1) specialW else middleW
                val w = alphaKeys[idx + i].weight.coerceIn(KeymapCodec.MIN_KEY_WEIGHT, KeymapCodec.MAX_KEY_WEIGHT)
                sumR2 += baseW * w
            }
            val safeSumR2 = if (sumR2 > 0f) sumR2 else 1f
            x = startX + mh
            for (i in 0 until totalColsR2) {
                val baseW = if (i == 0 || i == totalColsR2 - 1) specialW else middleW
                val k = alphaKeys[idx++]
                val w = k.weight.coerceIn(KeymapCodec.MIN_KEY_WEIGHT, KeymapCodec.MAX_KEY_WEIGHT)
                val kw = availR2 * ((baseW * w) / safeSumR2)
                k.bounds.set(x, y, x + kw, y + keyH)
                x += kw + mh * 2f
            }
        } else {
            x = startX + mh
            alphaKeys[idx++].bounds.set(x, y, x + specialW, y + keyH) // Shift
            x += specialW + mh * 2
            for (i in 0 until r2LetterCount) {
                alphaKeys[idx++].bounds.set(x, y, x + middleW, y + keyH)
                x += middleW + mh * 2
            }
            alphaKeys[idx++].bounds.set(x, y, x + specialW, y + keyH) // Del
        }
        curRow++

        // Row 3 (100% dynamic): ?123, [optional Emoji], [optional ,], Space (fills remaining width), [optional .], Enter
        y = topOffset + curRow * rowHeight + mv
        val sideKeyW = kw10 * 1.35f
        val emojiKeyW = kw10 * 0.9f
        val punctW = kw10 * 0.9f
        val enterW = kw10 * 1.45f

        var fixedW = sideKeyW + enterW
        var row3KeyCount = 3 // ?123, Space, Enter
        if (showEmojiKey) {
            fixedW += emojiKeyW
            row3KeyCount++
        }
        if (showCommaKey) {
            fixedW += punctW
            row3KeyCount++
        }
        if (showPeriodKey) {
            fixedW += punctW
            row3KeyCount++
        }
        val spaceW = (
            width - (fixedW + mh * (row3KeyCount * 2f))
        ).coerceAtLeast(kw10 * 2f)

        if (hasCustomWeight(alphaKeys, idx, row3KeyCount)) {
            val availR3 = (width - mh * (row3KeyCount * 2f)).coerceAtLeast(1f)
            var sumR3 = 0f
            for (i in 0 until row3KeyCount) {
                val k = alphaKeys[idx + i]
                val baseW = when (k.type) {
                    KeyModel.TYPE_SWITCH_SYMBOLS -> sideKeyW
                    KeyModel.TYPE_EMOJI -> emojiKeyW
                    KeyModel.TYPE_SPACE -> spaceW
                    KeyModel.TYPE_ENTER -> enterW
                    else -> punctW
                }
                val w = k.weight.coerceIn(KeymapCodec.MIN_KEY_WEIGHT, KeymapCodec.MAX_KEY_WEIGHT)
                sumR3 += baseW * w
            }
            val safeSumR3 = if (sumR3 > 0f) sumR3 else 1f
            x = startX + mh
            for (i in 0 until row3KeyCount) {
                val k = alphaKeys[idx++]
                val baseW = when (k.type) {
                    KeyModel.TYPE_SWITCH_SYMBOLS -> sideKeyW
                    KeyModel.TYPE_EMOJI -> emojiKeyW
                    KeyModel.TYPE_SPACE -> spaceW
                    KeyModel.TYPE_ENTER -> enterW
                    else -> punctW
                }
                val w = k.weight.coerceIn(KeymapCodec.MIN_KEY_WEIGHT, KeymapCodec.MAX_KEY_WEIGHT)
                val kw = availR3 * ((baseW * w) / safeSumR3)
                k.bounds.set(x, y, x + kw, y + keyH)
                x += kw + mh * 2f
            }
        } else {
            x = startX + mh
            alphaKeys[idx++].bounds.set(x, y, x + sideKeyW, y + keyH) // ?123
            x += sideKeyW + mh * 2
            if (showEmojiKey) {
                alphaKeys[idx++].bounds.set(x, y, x + emojiKeyW, y + keyH) // Emoji
                x += emojiKeyW + mh * 2
            }
            if (showCommaKey) {
                alphaKeys[idx++].bounds.set(x, y, x + punctW, y + keyH) // ,
                x += punctW + mh * 2
            }
            alphaKeys[idx++].bounds.set(x, y, x + spaceW, y + keyH) // Space
            x += spaceW + mh * 2
            if (showPeriodKey) {
                alphaKeys[idx++].bounds.set(x, y, x + punctW, y + keyH) // .
                x += punctW + mh * 2
            }
            alphaKeys[idx].bounds.set(x, y, x + enterW, y + keyH) // Enter
        }
    }

    private fun measureSymbols(
        startX: Float,
        width: Int,
        topOffset: Float,
        rowHeight: Float,
        mh: Float,
        mv: Float
    ) {
        val kw10 = (width - mh * 20) / 10f
        var x = startX + mh
        var y = topOffset + mv
        for (i in 0 until 10) {
            symbolKeys[i].bounds.set(x, y, x + kw10, y + rowHeight - mv * 2)
            x += kw10 + mh * 2
        }
        x = startX + mh
        y = topOffset + rowHeight + mv
        for (i in 10 until 20) {
            symbolKeys[i].bounds.set(x, y, x + kw10, y + rowHeight - mv * 2)
            x += kw10 + mh * 2
        }

        val specialW = kw10 * 1.4f
        val middleW = (width - specialW * 2 - mh * 18) / 7f
        y = topOffset + rowHeight * 2 + mv
        x = startX + mh
        symbolKeys[20].bounds.set(x, y, x + specialW, y + rowHeight - mv * 2)
        x += specialW + mh * 2
        for (i in 21 until 28) {
            symbolKeys[i].bounds.set(x, y, x + middleW, y + rowHeight - mv * 2)
            x += middleW + mh * 2
        }
        symbolKeys[28].bounds.set(x, y, x + specialW, y + rowHeight - mv * 2)

        y = topOffset + rowHeight * 3 + mv
        val sideKeyW = kw10 * 1.35f
        val emojiKeyW = kw10 * 0.9f
        val enterW = kw10 * 1.45f
        val commaW = kw10 * 0.9f
        val dotW = kw10 * 0.9f
        val row3KeyCount = if (showEmojiKey) 6 else 5
        val emojiSlotW = if (showEmojiKey) emojiKeyW else 0f
        val spaceW = (
            width - (sideKeyW + emojiSlotW + commaW + dotW + enterW + mh * (row3KeyCount * 2f))
        ).coerceAtLeast(kw10 * 2f)

        var idx = 29
        x = startX + mh
        symbolKeys[idx++].bounds.set(x, y, x + sideKeyW, y + rowHeight - mv * 2)
        x += sideKeyW + mh * 2
        if (showEmojiKey) {
            symbolKeys[idx++].bounds.set(x, y, x + emojiKeyW, y + rowHeight - mv * 2)
            x += emojiKeyW + mh * 2
        }
        symbolKeys[idx++].bounds.set(x, y, x + commaW, y + rowHeight - mv * 2)
        x += commaW + mh * 2
        symbolKeys[idx++].bounds.set(x, y, x + spaceW, y + rowHeight - mv * 2)
        x += spaceW + mh * 2
        symbolKeys[idx++].bounds.set(x, y, x + dotW, y + rowHeight - mv * 2)
        x += dotW + mh * 2
        symbolKeys[idx].bounds.set(x, y, x + enterW, y + rowHeight - mv * 2)
    }

    private fun measureSymbolShift(
        startX: Float,
        width: Int,
        topOffset: Float,
        rowHeight: Float,
        mh: Float,
        mv: Float
    ) {
        val kw10 = (width - mh * 20) / 10f
        var x = startX + mh
        var y = topOffset + mv
        for (i in 0 until 10) {
            symbolShiftKeys[i].bounds.set(x, y, x + kw10, y + rowHeight - mv * 2)
            x += kw10 + mh * 2
        }
        x = startX + mh
        y = topOffset + rowHeight + mv
        for (i in 10 until 20) {
            symbolShiftKeys[i].bounds.set(x, y, x + kw10, y + rowHeight - mv * 2)
            x += kw10 + mh * 2
        }

        val specialW = kw10 * 1.5f
        val middleW = (width - specialW * 2 - mh * 16) / 6f
        y = topOffset + rowHeight * 2 + mv
        x = startX + mh
        symbolShiftKeys[20].bounds.set(x, y, x + specialW, y + rowHeight - mv * 2)
        x += specialW + mh * 2
        for (i in 21 until 27) {
            symbolShiftKeys[i].bounds.set(x, y, x + middleW, y + rowHeight - mv * 2)
            x += middleW + mh * 2
        }
        symbolShiftKeys[27].bounds.set(x, y, x + specialW, y + rowHeight - mv * 2)

        y = topOffset + rowHeight * 3 + mv
        val sideKeyW = kw10 * 1.35f
        val emojiKeyW = kw10 * 0.9f
        val enterW = kw10 * 1.45f
        val angleLW = kw10 * 0.9f
        val angleRW = kw10 * 0.9f
        val row3KeyCount = if (showEmojiKey) 6 else 5
        val emojiSlotW = if (showEmojiKey) emojiKeyW else 0f
        val spaceW = (
            width - (sideKeyW + emojiSlotW + angleLW + angleRW + enterW + mh * (row3KeyCount * 2f))
        ).coerceAtLeast(kw10 * 2f)

        var idx = 28
        x = startX + mh
        symbolShiftKeys[idx++].bounds.set(x, y, x + sideKeyW, y + rowHeight - mv * 2)
        x += sideKeyW + mh * 2
        if (showEmojiKey) {
            symbolShiftKeys[idx++].bounds.set(x, y, x + emojiKeyW, y + rowHeight - mv * 2)
            x += emojiKeyW + mh * 2
        }
        symbolShiftKeys[idx++].bounds.set(x, y, x + angleLW, y + rowHeight - mv * 2)
        x += angleLW + mh * 2
        symbolShiftKeys[idx++].bounds.set(x, y, x + spaceW, y + rowHeight - mv * 2)
        x += spaceW + mh * 2
        symbolShiftKeys[idx++].bounds.set(x, y, x + angleRW, y + rowHeight - mv * 2)
        x += angleRW + mh * 2
        symbolShiftKeys[idx].bounds.set(x, y, x + enterW, y + rowHeight - mv * 2)
    }

    private fun measureNumpad(
        startX: Float,
        width: Int,
        topOffset: Float,
        rowHeight: Float,
        mh: Float,
        mv: Float
    ) {
        val kw4 = (width - mh * 8) / 4f
        for (row in 0 until 4) {
            var x = startX + mh
            val y = topOffset + row * rowHeight + mv
            for (col in 0 until 4) {
                val idx = row * 4 + col
                if (idx < numpadKeys.size) {
                    numpadKeys[idx].bounds.set(x, y, x + kw4, y + rowHeight - mv * 2)
                    x += kw4 + mh * 2
                }
            }
        }
    }

    /**
     * Zero-dead-zone hit resolution (100% zero-allocation) with optional dynamic next-letter
     * rim/gap weighting when [nextLetterMask] != 0 in [Mode.ALPHA].
     */
    fun findKeyAt(x: Float, y: Float, nextLetterMask: Int = 0): KeyModel? {
        val keys = getActiveKeys()
        if (keys.isEmpty()) return null
        if (y < lastTopOffset) return null
        val leftEdge = horizontalOffsetX
        val rightEdge = horizontalOffsetX + contentWidth.toFloat()
        if (contentWidth > 0 && (x < leftEdge || x > rightEdge || y > lastTopOffset + lastKeyAreaHeight)) {
            return null
        }

        if (currentMode == Mode.ALPHA && nextLetterMask != 0) {
            // 1. Core safety zone: direct center taps NEVER get overridden
            for (i in keys.indices) {
                val k = keys[i]
                val b = k.bounds
                if (NextKeyPredictor.isInsideCore(x, y, b.left, b.top, b.right, b.bottom)) {
                    return k
                }
            }

            // 2. Rim & gap zone: weighted squared distance within local neighborhood
            var bestCandidate: KeyModel? = null
            var bestWeightedSq = Float.MAX_VALUE
            for (i in keys.indices) {
                val k = keys[i]
                val b = k.bounds
                val isPredicted = k.type == KeyModel.TYPE_NORMAL &&
                    k.label.length == 1 &&
                    NextKeyPredictor.isLetterBitSet(nextLetterMask, k.label[0])
                val weightedSq = NextKeyPredictor.computeWeightedNeighborhoodDistSq(
                    x, y, b.left, b.top, b.right, b.bottom, isPredicted
                )
                if (weightedSq < bestWeightedSq) {
                    bestWeightedSq = weightedSq
                    bestCandidate = k
                }
            }
            if (bestCandidate != null) {
                return bestCandidate
            }
        }

        // 1. Exact visual hit check
        for (i in keys.indices) {
            if (keys[i].contains(x, y)) {
                return keys[i]
            }
        }

        // 2. Nearest keycap edge fallback (eliminates gap & row-margin dead zones)
        var bestKey: KeyModel? = null
        var bestDistSq = Float.MAX_VALUE
        for (i in keys.indices) {
            val b = keys[i].bounds
            val cx = x.coerceIn(b.left, b.right)
            val cy = y.coerceIn(b.top, b.bottom)
            val dx = x - cx
            val dy = y - cy
            val distSq = dx * dx + dy * dy
            if (distSq < bestDistSq) {
                bestDistSq = distSq
                bestKey = keys[i]
            }
        }
        return bestKey
    }

    fun updateShiftState(shifted: Boolean, caps: Boolean) {
        this.isShifted = shifted
        this.isCapsLock = caps
        val uppercase = shifted || caps

        val rows = activeLanguage.rows
        val shiftedRows = activeLanguage.shiftedRows

        var idx = numberRowCount
        for (i in 0 until r0Count) {
            val k = alphaKeys[idx++]
            if (keymapEnabled && overridesByToken[k.token]?.label != null) continue
            k.label = if (uppercase) {
                shiftedRows?.get(0)?.get(i) ?: rows[0][i].uppercase()
            } else {
                rows[0][i]
            }
        }
        for (i in 0 until r1Count) {
            val k = alphaKeys[idx++]
            if (keymapEnabled && overridesByToken[k.token]?.label != null) continue
            k.label = if (uppercase) {
                shiftedRows?.get(1)?.get(i) ?: rows[1][i].uppercase()
            } else {
                rows[1][i]
            }
        }
        idx++ // skip Shift key
        for (i in 0 until r2LetterCount) {
            val k = alphaKeys[idx++]
            if (keymapEnabled && overridesByToken[k.token]?.label != null) continue
            k.label = if (uppercase) {
                shiftedRows?.get(2)?.get(i) ?: rows[2][i].uppercase()
            } else {
                rows[2][i]
            }
        }
    }
}
