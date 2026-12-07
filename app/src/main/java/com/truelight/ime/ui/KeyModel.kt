package com.truelight.ime.ui

import android.graphics.RectF

/**
 * Key representation with preallocated bounds for zero-allocation rendering.
 */
class KeyModel(
    var code: Int = 0,
    var label: String = "",
    var subLabel: String? = null,
    var type: Int = TYPE_NORMAL
) {
    companion object {
        const val TYPE_NORMAL = 0
        const val TYPE_SHIFT = 1
        const val TYPE_DELETE = 2
        const val TYPE_ENTER = 3
        const val TYPE_SPACE = 4
        const val TYPE_SWITCH_SYMBOLS = 5
        const val TYPE_SWITCH_ALPHA = 6
        const val TYPE_SWITCH_NUMPAD = 7
        const val TYPE_EMOJI = 8
        const val TYPE_SWITCH_LANG = 9

        const val CODE_SHIFT = -1
        const val CODE_SWITCH_SYMBOLS = -2
        const val CODE_SWITCH_ALPHA = -3
        const val CODE_ENTER = -4
        const val CODE_DELETE = -5
        const val CODE_SWITCH_NUMPAD = -6
        const val CODE_EMOJI = -7
        const val CODE_SWITCH_LANG = -8
        const val CODE_SPACE = 32
    }

    val bounds = RectF()
    var isPressed = false

    var token: String = ""
    var weight: Float = 1.0f
    var customTapKind: Int = 0
    var customTapValue: String? = null
    var customLongKind: Int = 0
    var customLongValue: String? = null
    var flickUpKind: Int = 0
    var flickUpValue: String? = null
    var flickDownKind: Int = 0
    var flickDownValue: String? = null
    var flickLeftKind: Int = 0
    var flickLeftValue: String? = null
    var flickRightKind: Int = 0
    var flickRightValue: String? = null
    var doubleTapKind: Int = 0
    var doubleTapValue: String? = null

    fun hasAnyFlick(): Boolean = flickUpKind != 0 || flickDownKind != 0 || flickLeftKind != 0 || flickRightKind != 0

    fun hasDoubleTap(): Boolean = doubleTapKind != 0

    fun resetCustomOverrides() {
        weight = 1.0f
        customTapKind = 0
        customTapValue = null
        customLongKind = 0
        customLongValue = null
        flickUpKind = 0
        flickUpValue = null
        flickDownKind = 0
        flickDownValue = null
        flickLeftKind = 0
        flickLeftValue = null
        flickRightKind = 0
        flickRightValue = null
        doubleTapKind = 0
        doubleTapValue = null
    }

    fun contains(x: Float, y: Float): Boolean {
        return bounds.contains(x, y)
    }
}
