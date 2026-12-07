package com.truelight.ime.settings

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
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
import com.truelight.ime.config.CustomLayerKeySpec
import com.truelight.ime.config.CustomLayerSpec
import com.truelight.ime.config.KeyActionKind
import com.truelight.ime.config.KeyActionSpec
import com.truelight.ime.config.KeyOverrideSpec
import com.truelight.ime.config.KeyboardPrefs
import com.truelight.ime.config.KeymapCodec
import com.truelight.ime.config.RemotePrefsClient
import com.truelight.ime.ui.theme.KeyboardTheme
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Full-screen Material Design 3 Tap-to-Edit Keymap & Custom Layers Studio in `:settings`.
 *
 * Features:
 *  - Layer Selector Strip: QWERTY (per-key overrides) + Built-in/Custom layers + "+ New Layer"
 *  - Pinned 60fps zero-allocation Canvas Interactive Keyboard Preview rendered with the user's theme
 *  - Bottom Key Inspector: Label & Width Weight slider, Tap/Long-Press/Double-Tap Action Pickers,
 *    4-Way Flick Compass, and Custom Layer row editing (+ Add Key, Move, Remove Key)
 *  - Header Reset (SECTION_KEYMAP) & filled Apply button (saves JSON + bumps keymapRevision)
 */
object KeymapStudioDialog {

    private const val LAYER_QWERTY_ID = "__qwerty__"

    private data class PreviewKeySlot(
        val token: String,
        val defaultLabel: String,
        val displayLabel: String,
        val weight: Float,
        val isSpecial: Boolean,
        val isAccent: Boolean,
        val hasOverride: Boolean,
        val flickUpHint: String?,
        val rowIndex: Int,
        val colIndex: Int,
        val bounds: RectF = RectF()
    )

    private val QWERTY_DEFAULT_ROWS: List<List<Triple<String, String, Float>>> = listOf(
        listOf(
            Triple("q", "q", 1f), Triple("w", "w", 1f), Triple("e", "e", 1f),
            Triple("r", "r", 1f), Triple("t", "t", 1f), Triple("y", "y", 1f),
            Triple("u", "u", 1f), Triple("i", "i", 1f), Triple("o", "o", 1f),
            Triple("p", "p", 1f)
        ),
        listOf(
            Triple("a", "a", 1f), Triple("s", "s", 1f), Triple("d", "d", 1f),
            Triple("f", "f", 1f), Triple("g", "g", 1f), Triple("h", "h", 1f),
            Triple("j", "j", 1f), Triple("k", "k", 1f), Triple("l", "l", 1f)
        ),
        listOf(
            Triple("shift", "Shift", 1.5f),
            Triple("z", "z", 1f), Triple("x", "x", 1f), Triple("c", "c", 1f),
            Triple("v", "v", 1f), Triple("b", "b", 1f), Triple("n", "n", 1f),
            Triple("m", "m", 1f),
            Triple("del", "Del", 1.5f)
        ),
        listOf(
            Triple("sym", "?123", 1.5f),
            Triple(",", ",", 1f),
            Triple("space", "Space", 4.5f),
            Triple(".", ".", 1f),
            Triple("enter", "Enter", 1.5f)
        )
    )

    private val SPECIAL_TOKENS = setOf("shift", "del", "sym", "abc", "num", "emoji", "lang", "enter")

    fun show(
        activity: AppCompatActivity,
        remotePrefs: RemotePrefsClient,
        onUpdated: () -> Unit
    ) {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val isNightMode = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val colSurface = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorSurface,
            if (isNightMode) 0xFF111318.toInt() else 0xFFF8F9FC.toInt()
        )
        val colSurfaceLow = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorSurfaceContainerLow,
            if (isNightMode) 0xFF191C22.toInt() else 0xFFFFFFFF.toInt()
        )
        val colSurfaceContainer = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorSurfaceContainer,
            if (isNightMode) 0xFF1F2229.toInt() else 0xFFF0F3F8.toInt()
        )
        val colOnSurface = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOnSurface,
            if (isNightMode) 0xFFE4E7EE.toInt() else 0xFF191C20.toInt()
        )
        val colOnSurfaceVariant = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOnSurfaceVariant,
            if (isNightMode) 0xFFC2C7D0.toInt() else 0xFF44474F.toInt()
        )
        val colPrimary = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorPrimary,
            if (isNightMode) 0xFFA8C7FA.toInt() else 0xFF1A66E8.toInt()
        )
        val colOnPrimary = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOnPrimary,
            if (isNightMode) 0xFF062E6F.toInt() else 0xFFFFFFFF.toInt()
        )
        val colPrimaryContainer = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorPrimaryContainer,
            if (isNightMode) 0xFF0842A0.toInt() else 0xFFD8E6FF.toInt()
        )
        val colOnPrimaryContainer = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOnPrimaryContainer,
            if (isNightMode) 0xFFD3E3FD.toInt() else 0xFF041E49.toInt()
        )
        val colOutlineVariant = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOutlineVariant,
            if (isNightMode) 0xFF3A3F4A.toInt() else 0xFFD3D8E0.toInt()
        )
        val colError = MaterialColors.getColor(
            activity,
            androidx.appcompat.R.attr.colorError,
            if (isNightMode) 0xFFF2B8B5.toInt() else 0xFFB3261E.toInt()
        )

        fun pillBg(fill: Int, radiusDp: Int, stroke: Int? = null, strokeWidthDp: Int = 1): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(radiusDp).toFloat()
                setColor(fill)
                if (stroke != null) {
                    setStroke(dp(strokeWidthDp), stroke)
                }
            }
        }

        // Load preview theme matching user's live IME theme
        val previewTheme = KeyboardTheme(density).apply {
            applyTheme(
                activity,
                remotePrefs.themeMode,
                remotePrefs.customCssEnabled,
                remotePrefs.customCss
            )
        }

        // Mutable working state
        val overrides = LinkedHashMap<String, KeyOverrideSpec>()
        val layers = ArrayList<CustomLayerSpec>()

        fun reloadFromPrefs() {
            overrides.clear()
            for (ov in KeymapCodec.parseOverrides(remotePrefs.keymapOverridesJson)) {
                overrides[ov.token] = ov
            }
            layers.clear()
            layers.addAll(KeymapCodec.parseLayers(remotePrefs.customLayersJson))
        }
        reloadFromPrefs()

        var activeLayerId = LAYER_QWERTY_ID
        var selectedQwertyToken = "a"
        var selectedCustomRow = 0
        var selectedCustomCol = 0

        val dialog = Dialog(activity, R.style.Theme_TrueLight_Settings)
        dialog.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            statusBarColor = colSurface
            navigationBarColor = colSurface
        }
        dialog.setOnShowListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                dialog.window?.insetsController?.setSystemBarsAppearance(if (isNightMode) 0 else mask, mask)
            }
        }

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colSurface)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        lateinit var refreshAll: () -> Unit

        // --- 1. Top App Bar ---
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(10), dp(12), dp(10))
        }
        val closeBtn = TextView(activity).apply {
            text = "×"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(colOnSurface)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(closeBtn)

        val titleView = TextView(activity).apply {
            text = "Keymap & Layers"
            textSize = 19f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(colOnSurface)
            setPadding(dp(4), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(titleView)

        val resetBtn = MaterialButton(activity, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            text = "Reset"
            isAllCaps = false
            setTextColor(colOnSurfaceVariant)
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener {
                MaterialAlertDialogBuilder(activity)
                    .setTitle("Reset all keymaps?")
                    .setMessage("This will clear all QWERTY key overrides and restore built-in Coding & Numpad layers.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Reset") { _, _ ->
                        remotePrefs.resetSection(KeyboardPrefs.SECTION_KEYMAP)
                        reloadFromPrefs()
                        activeLayerId = LAYER_QWERTY_ID
                        selectedQwertyToken = "a"
                        refreshAll()
                        onUpdated()
                        Toast.makeText(activity, "Keymaps reset to defaults", Toast.LENGTH_SHORT).show()
                    }
                    .show()
            }
        }
        header.addView(resetBtn)

        val applyBtn = MaterialButton(activity).apply {
            text = "Apply"
            isAllCaps = false
            cornerRadius = dp(14)
            backgroundTintList = ColorStateList.valueOf(colPrimary)
            setTextColor(colOnPrimary)
            elevation = 0f
            stateListAnimator = null
            setPadding(dp(16), dp(6), dp(16), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(4)
            }
            setOnClickListener {
                val cleanedOverrides = overrides.values.filter { !isOverrideEmpty(it) }
                remotePrefs.keymapOverridesJson = KeymapCodec.serializeOverrides(cleanedOverrides)
                remotePrefs.customLayersJson = KeymapCodec.serializeLayers(layers)
                remotePrefs.bumpKeymapRevision()
                onUpdated()
                Toast.makeText(activity, "Keymap applied", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
        }
        header.addView(applyBtn)
        root.addView(header)

        root.addView(View(activity).apply {
            setBackgroundColor(colOutlineVariant)
            alpha = 0.55f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        })

        // --- 2. Layer Selector Strip ---
        val layerStripScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val layerStripRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(8))
        }
        layerStripScroll.addView(layerStripRow)
        root.addView(layerStripScroll)

        // Inline custom-layer controls bar (hidden on QWERTY)
        val layerMetaBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(2), dp(14), dp(8))
            visibility = View.GONE
        }
        root.addView(layerMetaBar)

        // --- 3. Pinned 60fps Interactive Tap-to-Edit Preview ---
        val previewCard = MaterialCardView(activity).apply {
            radius = dp(16).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            strokeColor = colOutlineVariant
            setCardBackgroundColor(previewTheme.colorBgKeyboard)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(178)
            ).apply {
                setMargins(dp(14), dp(2), dp(14), dp(10))
            }
        }
        val previewCanvas = KeymapPreviewCanvasView(activity, previewTheme, colPrimary) { slot ->
            if (activeLayerId == LAYER_QWERTY_ID) {
                selectedQwertyToken = slot.token
            } else {
                selectedCustomRow = slot.rowIndex
                selectedCustomCol = slot.colIndex
            }
            refreshAll()
        }
        previewCard.addView(
            previewCanvas,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        root.addView(previewCard)

        // --- 4. Bottom Key Inspector (Scrollable Material 3 Cards) ---
        val inspectorScroll = NestedScrollView(activity).apply {
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val inspectorCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(2), dp(14), dp(28))
        }
        inspectorScroll.addView(inspectorCol)
        root.addView(inspectorScroll)

        // --- Helper functions for working state ---
        fun activeCustomLayerIndex(): Int {
            if (activeLayerId == LAYER_QWERTY_ID) return -1
            return layers.indexOfFirst { it.id == activeLayerId }
        }

        fun getActiveCustomLayer(): CustomLayerSpec? {
            val idx = activeCustomLayerIndex()
            return if (idx in layers.indices) layers[idx] else null
        }

        fun updateActiveCustomLayer(transform: (CustomLayerSpec) -> CustomLayerSpec) {
            val idx = activeCustomLayerIndex()
            if (idx in layers.indices) {
                layers[idx] = transform(layers[idx])
            }
        }

        fun getActiveCustomKey(): CustomLayerKeySpec? {
            val layer = getActiveCustomLayer() ?: return null
            val row = layer.rows.getOrNull(selectedCustomRow) ?: return null
            return row.getOrNull(selectedCustomCol)
        }

        fun updateActiveCustomKey(transform: (CustomLayerKeySpec) -> CustomLayerKeySpec) {
            updateActiveCustomLayer { layer ->
                val newRows = layer.rows.mapIndexed { rIdx, row ->
                    if (rIdx != selectedCustomRow) {
                        row
                    } else {
                        row.mapIndexed { cIdx, key ->
                            if (cIdx == selectedCustomCol) transform(key) else key
                        }
                    }
                }
                layer.copy(rows = newRows)
            }
        }

        fun getQwertyDefault(token: String): Triple<String, String, Float> {
            for (row in QWERTY_DEFAULT_ROWS) {
                for (entry in row) {
                    if (entry.first == token) return entry
                }
            }
            return Triple(token, token, 1f)
        }

        fun updateQwertyOverride(token: String, transform: (KeyOverrideSpec) -> KeyOverrideSpec) {
            val current = overrides[token] ?: KeyOverrideSpec(token = token)
            val updated = transform(current)
            if (isOverrideEmpty(updated)) {
                overrides.remove(token)
            } else {
                overrides[token] = updated
            }
        }

        fun formatActionSummary(action: KeyActionSpec?, defaultText: String = "Default"): String {
            if (action == null || action.kind == KeyActionKind.NONE) return defaultText
            return when (action.kind) {
                KeyActionKind.TEXT -> "Text: \"${action.value}\""
                KeyActionKind.ACTION -> {
                    val label = KeymapCodec.BUILTIN_ACTIONS.firstOrNull { it.first == action.value }?.second
                        ?: action.value
                    "Action: $label"
                }
                KeyActionKind.SWITCH_LAYER -> {
                    val layerName = if (action.value == "abc") {
                        "ABC"
                    } else {
                        layers.firstOrNull { it.id == action.value }?.name ?: action.value
                    }
                    "Layer: $layerName"
                }
                else -> defaultText
            }
        }

        fun formatActionShort(action: KeyActionSpec?): String {
            if (action == null || action.kind == KeyActionKind.NONE) return "None"
            return when (action.kind) {
                KeyActionKind.TEXT -> if (action.value.length > 6) "${action.value.take(5)}…" else action.value
                KeyActionKind.ACTION -> KeymapCodec.BUILTIN_ACTIONS.firstOrNull { it.first == action.value }?.second
                    ?: action.value
                KeyActionKind.SWITCH_LAYER -> if (action.value == "abc") {
                    "ABC"
                } else {
                    layers.firstOrNull { it.id == action.value }?.name ?: action.value
                }
                else -> "None"
            }
        }

        // --- Action Picker Dialog (Text / Built-in Action / Switch Layer / Clear) ---
        fun showActionPicker(
            title: String,
            current: KeyActionSpec?,
            allowClear: Boolean,
            onPicked: (KeyActionSpec?) -> Unit
        ) {
            var mode = when (current?.kind) {
                KeyActionKind.ACTION -> 1
                KeyActionKind.SWITCH_LAYER -> 2
                else -> 0
            }
            var chosenText = if (current?.kind == KeyActionKind.TEXT) current.value else ""
            var chosenAction = if (current?.kind == KeyActionKind.ACTION) {
                current.value
            } else {
                KeymapCodec.BUILTIN_ACTIONS.first().first
            }
            var chosenLayer = if (current?.kind == KeyActionKind.SWITCH_LAYER) {
                current.value
            } else {
                layers.firstOrNull()?.id ?: "abc"
            }

            val content = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(14), dp(20), dp(8))
            }

            // Segmented 3-mode selector: Text | Action | Layer
            val segRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                background = pillBg(colSurfaceContainer, 12)
                setPadding(dp(3), dp(3), dp(3), dp(3))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(12)
                }
            }
            val segLabels = arrayOf("Text", "Action", "Layer")
            val segViews = ArrayList<TextView>(3)
            val bodyHost = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }

            lateinit var renderPickerBody: () -> Unit

            for (i in segLabels.indices) {
                val tv = TextView(activity).apply {
                    text = segLabels[i]
                    textSize = 13f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener {
                        mode = i
                        renderPickerBody()
                    }
                }
                segViews.add(tv)
                segRow.addView(tv)
            }
            content.addView(segRow)
            content.addView(bodyHost)

            var textEditRef: EditText? = null

            renderPickerBody = {
                for (i in segViews.indices) {
                    val active = (i == mode)
                    segViews[i].background = if (active) pillBg(colPrimary, 9) else null
                    segViews[i].setTextColor(if (active) colOnPrimary else colOnSurfaceVariant)
                }
                bodyHost.removeAllViews()
                textEditRef = null
                when (mode) {
                    0 -> {
                        bodyHost.addView(TextView(activity).apply {
                            text = "Insert custom text or symbol when triggered"
                            textSize = 12.5f
                            setTextColor(colOnSurfaceVariant)
                            setPadding(0, 0, 0, dp(8))
                        })
                        val edit = EditText(activity).apply {
                            setText(chosenText)
                            hint = "e.g. =>, !=, (), @gmail.com"
                            textSize = 15f
                            setTextColor(colOnSurface)
                            setHintTextColor(colOnSurfaceVariant)
                            background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                            setPadding(dp(12), dp(10), dp(12), dp(10))
                            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                            addTextChangedListener(object : TextWatcher {
                                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                                override fun afterTextChanged(s: Editable?) {
                                    chosenText = s?.toString() ?: ""
                                }
                            })
                        }
                        textEditRef = edit
                        bodyHost.addView(edit)
                    }
                    1 -> {
                        val scroll = ScrollView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                dp(240)
                            )
                        }
                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                        }
                        for ((actId, actLabel) in KeymapCodec.BUILTIN_ACTIONS) {
                            val selected = (chosenAction == actId)
                            val item = LinearLayout(activity).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER_VERTICAL
                                background = pillBg(
                                    if (selected) colPrimaryContainer else colSurfaceContainer,
                                    10
                                )
                                setPadding(dp(12), dp(10), dp(12), dp(10))
                                layoutParams = LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                ).apply {
                                    bottomMargin = dp(6)
                                }
                                setOnClickListener {
                                    chosenAction = actId
                                    renderPickerBody()
                                }
                            }
                            item.addView(TextView(activity).apply {
                                text = actLabel
                                textSize = 14f
                                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                                setTextColor(if (selected) colOnPrimaryContainer else colOnSurface)
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            })
                            item.addView(TextView(activity).apply {
                                text = actId
                                textSize = 11f
                                setTextColor(if (selected) colOnPrimaryContainer else colOnSurfaceVariant)
                            })
                            col.addView(item)
                        }
                        scroll.addView(col)
                        bodyHost.addView(scroll)
                    }
                    else -> {
                        val options = ArrayList<Pair<String, String>>()
                        options.add("abc" to "ABC (Standard QWERTY)")
                        for (l in layers) {
                            options.add(l.id to l.name)
                        }
                        val scroll = ScrollView(activity).apply {
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                dp(200)
                            )
                        }
                        val col = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                        }
                        for ((lid, lname) in options) {
                            val selected = (chosenLayer == lid)
                            val item = TextView(activity).apply {
                                text = lname
                                textSize = 14f
                                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                                setTextColor(if (selected) colOnPrimaryContainer else colOnSurface)
                                background = pillBg(
                                    if (selected) colPrimaryContainer else colSurfaceContainer,
                                    10
                                )
                                setPadding(dp(12), dp(10), dp(12), dp(10))
                                layoutParams = LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                ).apply {
                                    bottomMargin = dp(6)
                                }
                                setOnClickListener {
                                    chosenLayer = lid
                                    renderPickerBody()
                                }
                            }
                            col.addView(item)
                        }
                        scroll.addView(col)
                        bodyHost.addView(scroll)
                    }
                }
            }
            renderPickerBody()

            val builder = MaterialAlertDialogBuilder(activity)
                .setTitle(title)
                .setView(content)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Set") { _, _ ->
                    val spec = when (mode) {
                        0 -> {
                            val t = textEditRef?.text?.toString() ?: chosenText
                            if (t.isEmpty()) null else KeyActionSpec(KeyActionKind.TEXT, t)
                        }
                        1 -> KeyActionSpec(KeyActionKind.ACTION, chosenAction)
                        else -> KeyActionSpec(KeyActionKind.SWITCH_LAYER, chosenLayer)
                    }
                    onPicked(spec)
                }
            if (allowClear) {
                builder.setNeutralButton("Clear / Default") { _, _ ->
                    onPicked(null)
                }
            }
            builder.show()
        }

        // --- New Layer Dialog ---
        fun showNewLayerDialog() {
            val content = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(14), dp(20), dp(6))
            }
            val nameInput = EditText(activity).apply {
                hint = "Layer name (e.g. Math, Dev)"
                textSize = 15f
                setTextColor(colOnSurface)
                setHintTextColor(colOnSurfaceVariant)
                background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(12)
                }
            }
            content.addView(nameInput)

            var templateIdx = 0
            val templateNames = arrayOf("Clone Coding layer", "Clone Numpad layer", "Blank 4-row layer")
            val templateViews = ArrayList<TextView>(3)
            fun syncTemplatePills() {
                for (i in templateViews.indices) {
                    val sel = (i == templateIdx)
                    templateViews[i].background = pillBg(
                        if (sel) colPrimaryContainer else colSurfaceContainer,
                        10
                    )
                    templateViews[i].setTextColor(if (sel) colOnPrimaryContainer else colOnSurface)
                }
            }
            for (i in templateNames.indices) {
                val tv = TextView(activity).apply {
                    text = templateNames[i]
                    textSize = 13.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(6)
                    }
                    setOnClickListener {
                        templateIdx = i
                        syncTemplatePills()
                    }
                }
                templateViews.add(tv)
                content.addView(tv)
            }
            syncTemplatePills()

            MaterialAlertDialogBuilder(activity)
                .setTitle("New Custom Layer")
                .setView(content)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create") { _, _ ->
                    val rawName = nameInput.text?.toString()?.trim().orEmpty()
                    val name = if (rawName.isNotEmpty()) rawName else "Layer ${layers.size + 1}"
                    val baseId = "custom_${System.currentTimeMillis() % 100000}"
                    val defaults = KeymapCodec.defaultLayers()
                    val rows: List<List<CustomLayerKeySpec>> = when (templateIdx) {
                        0 -> defaults.firstOrNull { it.id == "coding" }?.rows ?: buildBlankRows()
                        1 -> defaults.firstOrNull { it.id == "numpad" }?.rows ?: buildBlankRows()
                        else -> buildBlankRows()
                    }
                    val newLayer = CustomLayerSpec(
                        id = baseId,
                        name = name,
                        enabled = true,
                        rows = rows
                    )
                    layers.add(newLayer)
                    activeLayerId = newLayer.id
                    selectedCustomRow = 0
                    selectedCustomCol = 0
                    refreshAll()
                }
                .show()
        }

        // --- Card helper ---
        fun createInspectorCard(title: String): Pair<MaterialCardView, LinearLayout> {
            val card = MaterialCardView(activity).apply {
                radius = dp(16).toFloat()
                cardElevation = 0f
                strokeWidth = dp(1)
                strokeColor = colOutlineVariant
                setCardBackgroundColor(colSurfaceLow)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(10)
                }
            }
            val body = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }
            body.addView(TextView(activity).apply {
                text = title
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnSurfaceVariant)
                setPadding(0, 0, 0, dp(8))
            })
            card.addView(body)
            return Pair(card, body)
        }

        fun buildActionRow(
            label: String,
            valueText: String,
            isConfigured: Boolean,
            onClick: () -> Unit
        ): View {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(colSurfaceContainer, 11)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(6)
                }
                setOnClickListener { onClick() }
            }
            row.addView(TextView(activity).apply {
                text = label
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurface)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(activity).apply {
                text = valueText
                textSize = 12.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (isConfigured) colOnPrimaryContainer else colOnSurfaceVariant)
                background = if (isConfigured) pillBg(colPrimaryContainer, 8) else null
                setPadding(dp(8), dp(3), dp(8), dp(3))
            })
            return row
        }

        fun buildFlickPill(
            arrow: String,
            dirName: String,
            action: KeyActionSpec?,
            onClick: () -> Unit
        ): View {
            val active = (action != null && action.kind != KeyActionKind.NONE)
            val pill = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = pillBg(
                    if (active) colPrimaryContainer else colSurfaceContainer,
                    12,
                    if (active) colPrimary else colOutlineVariant
                )
                setPadding(dp(10), dp(8), dp(10), dp(8))
                setOnClickListener { onClick() }
            }
            pill.addView(TextView(activity).apply {
                text = "$arrow $dirName"
                textSize = 11.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(if (active) colOnPrimaryContainer else colOnSurfaceVariant)
                gravity = Gravity.CENTER
            })
            pill.addView(TextView(activity).apply {
                text = formatActionShort(action)
                textSize = 12.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (active) colOnPrimaryContainer else colOnSurface)
                gravity = Gravity.CENTER
                maxLines = 1
            })
            return pill
        }

        // --- Build Preview Slots for active layer ---
        fun buildPreviewSlots(): List<List<PreviewKeySlot>> {
            if (activeLayerId == LAYER_QWERTY_ID) {
                return QWERTY_DEFAULT_ROWS.mapIndexed { rIdx, row ->
                    row.mapIndexed { cIdx, (tok, defLabel, defWeight) ->
                        val ov = overrides[tok]
                        val dispLabel = ov?.label?.takeIf { it.isNotEmpty() } ?: defLabel
                        val w = (ov?.weight ?: defWeight).coerceIn(0.6f, 4.0f)
                        val flickHint = if (ov?.flickUp?.kind == KeyActionKind.TEXT &&
                            ov.flickUp.value.isNotEmpty() && ov.flickUp.value.length <= 2
                        ) {
                            ov.flickUp.value
                        } else {
                            null
                        }
                        PreviewKeySlot(
                            token = tok,
                            defaultLabel = defLabel,
                            displayLabel = dispLabel,
                            weight = w,
                            isSpecial = tok in SPECIAL_TOKENS,
                            isAccent = (tok == "enter"),
                            hasOverride = (ov != null && !isOverrideEmpty(ov)),
                            flickUpHint = flickHint,
                            rowIndex = rIdx,
                            colIndex = cIdx
                        )
                    }
                }
            }
            val layer = getActiveCustomLayer() ?: return emptyList()
            return layer.rows.mapIndexed { rIdx, row ->
                row.mapIndexed { cIdx, k ->
                    val isSpec = k.tap.kind == KeyActionKind.ACTION || k.tap.kind == KeyActionKind.SWITCH_LAYER
                    val isAcc = k.tap.kind == KeyActionKind.ACTION && k.tap.value == "ENTER"
                    val flickHint = if (k.flickUp?.kind == KeyActionKind.TEXT &&
                        k.flickUp.value.isNotEmpty() && k.flickUp.value.length <= 2
                    ) {
                        k.flickUp.value
                    } else {
                        null
                    }
                    val hasExtras = k.longPress != null || k.doubleTap != null ||
                        k.flickUp != null || k.flickDown != null ||
                        k.flickLeft != null || k.flickRight != null
                    PreviewKeySlot(
                        token = k.id,
                        defaultLabel = k.label,
                        displayLabel = k.label,
                        weight = k.weight.coerceIn(0.6f, 4.0f),
                        isSpecial = isSpec,
                        isAccent = isAcc,
                        hasOverride = hasExtras,
                        flickUpHint = flickHint,
                        rowIndex = rIdx,
                        colIndex = cIdx
                    )
                }
            }
        }

        // --- Master UI Refresh ---
        refreshAll = {
            // 1. Rebuild Layer Selector Strip
            layerStripRow.removeAllViews()

            fun addLayerPill(id: String, label: String, dimmed: Boolean = false, onClick: () -> Unit) {
                val active = (activeLayerId == id)
                val pill = TextView(activity).apply {
                    text = label
                    textSize = 13f
                    typeface = Typeface.create("sans-serif-medium", if (active) Typeface.BOLD else Typeface.NORMAL)
                    setTextColor(
                        when {
                            active -> colOnPrimary
                            dimmed -> colOnSurfaceVariant
                            else -> colOnSurface
                        }
                    )
                    alpha = if (dimmed && !active) 0.65f else 1f
                    background = pillBg(
                        if (active) colPrimary else colSurfaceContainer,
                        100,
                        if (active) null else colOutlineVariant
                    )
                    setPadding(dp(14), dp(7), dp(14), dp(7))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = dp(8)
                    }
                    setOnClickListener { onClick() }
                }
                layerStripRow.addView(pill)
            }

            addLayerPill(LAYER_QWERTY_ID, "QWERTY") {
                activeLayerId = LAYER_QWERTY_ID
                refreshAll()
            }
            for (layer in layers) {
                val suffix = if (layer.enabled) "" else " (Off)"
                addLayerPill(layer.id, "${layer.name}$suffix", dimmed = !layer.enabled) {
                    activeLayerId = layer.id
                    selectedCustomRow = 0
                    selectedCustomCol = 0
                    refreshAll()
                }
            }
            // "+ New Layer" pill
            layerStripRow.addView(TextView(activity).apply {
                text = "+ New Layer"
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colPrimary)
                background = pillBg(colSurfaceLow, 100, colPrimary)
                setPadding(dp(14), dp(7), dp(14), dp(7))
                setOnClickListener { showNewLayerDialog() }
            })

            // 2. Inline Layer Meta Bar (only for Custom Layers)
            layerMetaBar.removeAllViews()
            val curLayer = getActiveCustomLayer()
            if (curLayer != null) {
                layerMetaBar.visibility = View.VISIBLE
                layerMetaBar.addView(TextView(activity).apply {
                    text = "Enabled"
                    textSize = 13f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(colOnSurface)
                    setPadding(0, 0, dp(8), 0)
                })
                layerMetaBar.addView(MaterialSwitch(activity).apply {
                    isChecked = curLayer.enabled
                    setOnCheckedChangeListener { _, checked ->
                        updateActiveCustomLayer { it.copy(enabled = checked) }
                        refreshAll()
                    }
                })
                layerMetaBar.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })
                layerMetaBar.addView(MaterialButton(
                    activity,
                    null,
                    com.google.android.material.R.attr.borderlessButtonStyle
                ).apply {
                    text = "Rename"
                    isAllCaps = false
                    setTextColor(colPrimary)
                    minWidth = 0
                    minimumWidth = 0
                    setPadding(dp(8), dp(4), dp(8), dp(4))
                    setOnClickListener {
                        val edit = EditText(activity).apply {
                            setText(curLayer.name)
                            textSize = 15f
                            setTextColor(colOnSurface)
                            background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                            setPadding(dp(12), dp(10), dp(12), dp(10))
                        }
                        val wrap = LinearLayout(activity).apply {
                            setPadding(dp(20), dp(12), dp(20), dp(4))
                            addView(edit, LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ))
                        }
                        MaterialAlertDialogBuilder(activity)
                            .setTitle("Rename Layer")
                            .setView(wrap)
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Save") { _, _ ->
                                val next = edit.text?.toString()?.trim().orEmpty()
                                if (next.isNotEmpty()) {
                                    updateActiveCustomLayer { it.copy(name = next) }
                                    refreshAll()
                                }
                            }
                            .show()
                    }
                })

                val isBuiltIn = (curLayer.id == "coding" || curLayer.id == "numpad")
                layerMetaBar.addView(MaterialButton(
                    activity,
                    null,
                    com.google.android.material.R.attr.borderlessButtonStyle
                ).apply {
                    text = if (isBuiltIn) "Reset Layer" else "Delete Layer"
                    isAllCaps = false
                    setTextColor(if (isBuiltIn) colOnSurfaceVariant else colError)
                    minWidth = 0
                    minimumWidth = 0
                    setPadding(dp(8), dp(4), dp(8), dp(4))
                    setOnClickListener {
                        if (isBuiltIn) {
                            val defaultLayer = KeymapCodec.defaultLayers().firstOrNull { it.id == curLayer.id }
                            if (defaultLayer != null) {
                                updateActiveCustomLayer { defaultLayer }
                                selectedCustomRow = 0
                                selectedCustomCol = 0
                                refreshAll()
                                Toast.makeText(activity, "${curLayer.name} layer reset", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            val idx = activeCustomLayerIndex()
                            if (idx in layers.indices) {
                                layers.removeAt(idx)
                                activeLayerId = LAYER_QWERTY_ID
                                refreshAll()
                            }
                        }
                    }
                })
            } else {
                layerMetaBar.visibility = View.GONE
            }

            // 3. Update Pinned 60fps Preview Canvas
            val previewSlots = buildPreviewSlots()
            val selToken = if (activeLayerId == LAYER_QWERTY_ID) {
                selectedQwertyToken
            } else {
                getActiveCustomKey()?.id ?: ""
            }
            previewCanvas.updateData(previewSlots, selToken)

            // 4. Rebuild Bottom Key Inspector
            inspectorCol.removeAllViews()

            if (activeLayerId == LAYER_QWERTY_ID) {
                val def = getQwertyDefault(selectedQwertyToken)
                val ov = overrides[selectedQwertyToken]

                // Header Row
                val headRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(2), dp(2), dp(8))
                }
                headRow.addView(TextView(activity).apply {
                    text = "Key: ${ov?.label?.takeIf { it.isNotEmpty() } ?: def.second}  (${def.first})"
                    textSize = 15f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(colOnPrimaryContainer)
                    background = pillBg(colPrimaryContainer, 100)
                    setPadding(dp(12), dp(5), dp(12), dp(5))
                })
                headRow.addView(View(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })
                headRow.addView(MaterialButton(
                    activity,
                    null,
                    com.google.android.material.R.attr.borderlessButtonStyle
                ).apply {
                    text = "Reset Key"
                    isAllCaps = false
                    setTextColor(colPrimary)
                    isEnabled = (ov != null)
                    setOnClickListener {
                        overrides.remove(selectedQwertyToken)
                        refreshAll()
                    }
                })
                inspectorCol.addView(headRow)

                // Card A: Label & Width
                val (lwCard, lwBody) = createInspectorCard("Label & Width")
                val labelEdit = EditText(activity).apply {
                    setText(ov?.label ?: "")
                    hint = "Default (${def.second})"
                    textSize = 14.5f
                    setTextColor(colOnSurface)
                    setHintTextColor(colOnSurfaceVariant)
                    background = pillBg(colSurfaceContainer, 10, colOutlineVariant)
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                        override fun afterTextChanged(s: Editable?) {
                            val v = s?.toString()?.takeIf { it.isNotEmpty() }
                            updateQwertyOverride(selectedQwertyToken) { it.copy(label = v) }
                            previewCanvas.updateData(buildPreviewSlots(), selectedQwertyToken)
                        }
                    })
                }
                lwBody.addView(labelEdit)

                val currentWeight = (ov?.weight ?: def.third).coerceIn(0.6f, 3.0f)
                val snappedW = ((currentWeight * 10f).roundToInt() / 10f).coerceIn(0.6f, 3.0f)
                val weightHeader = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(10), 0, 0)
                }
                weightHeader.addView(TextView(activity).apply {
                    text = "Width weight"
                    textSize = 13.5f
                    setTextColor(colOnSurface)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                val weightChip = TextView(activity).apply {
                    text = String.format(Locale.US, "%.1fx", snappedW)
                    textSize = 12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(colOnPrimaryContainer)
                    background = pillBg(colPrimaryContainer, 100)
                    setPadding(dp(9), dp(3), dp(9), dp(3))
                }
                weightHeader.addView(weightChip)
                lwBody.addView(weightHeader)

                lwBody.addView(Slider(activity).apply {
                    valueFrom = 0.6f
                    valueTo = 3.0f
                    stepSize = 0.1f
                    value = snappedW
                    addOnChangeListener { _, v, fromUser ->
                        if (fromUser) {
                            val rounded = (v * 10f).roundToInt() / 10f
                            weightChip.text = String.format(Locale.US, "%.1fx", rounded)
                            val storeWeight = if (kotlin.math.abs(rounded - def.third) < 0.05f) null else rounded
                            updateQwertyOverride(selectedQwertyToken) { it.copy(weight = storeWeight) }
                            previewCanvas.updateData(buildPreviewSlots(), selectedQwertyToken)
                        }
                    }
                })
                inspectorCol.addView(lwCard)

                // Card B: Tap / Long-Press / Double-Tap
                val (actCard, actBody) = createInspectorCard("Tap, Long-Press & Double-Tap")
                actBody.addView(buildActionRow(
                    "Tap",
                    formatActionSummary(ov?.tap),
                    ov?.tap != null && ov.tap.kind != KeyActionKind.NONE
                ) {
                    showActionPicker("Tap Action (${def.second})", ov?.tap, allowClear = true) { picked ->
                        updateQwertyOverride(selectedQwertyToken) { it.copy(tap = picked) }
                        refreshAll()
                    }
                })
                actBody.addView(buildActionRow(
                    "Long-Press",
                    formatActionSummary(ov?.longPress),
                    ov?.longPress != null && ov.longPress.kind != KeyActionKind.NONE
                ) {
                    showActionPicker("Long-Press Action (${def.second})", ov?.longPress, allowClear = true) { picked ->
                        updateQwertyOverride(selectedQwertyToken) { it.copy(longPress = picked) }
                        refreshAll()
                    }
                })
                actBody.addView(buildActionRow(
                    "Double-Tap",
                    formatActionSummary(ov?.doubleTap),
                    ov?.doubleTap != null && ov.doubleTap.kind != KeyActionKind.NONE
                ) {
                    showActionPicker("Double-Tap Action (${def.second})", ov?.doubleTap, allowClear = true) { picked ->
                        updateQwertyOverride(selectedQwertyToken) { it.copy(doubleTap = picked) }
                        refreshAll()
                    }
                })
                inspectorCol.addView(actCard)

                // Card C: 4-Way Flick Compass
                val (flickCard, flickBody) = createInspectorCard("4-Way Flick Compass")
                val topRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    setPadding(0, 0, 0, dp(8))
                }
                topRow.addView(buildFlickPill("↑", "Up", ov?.flickUp) {
                    showActionPicker("Flick Up (${def.second})", ov?.flickUp, allowClear = true) { picked ->
                        updateQwertyOverride(selectedQwertyToken) { it.copy(flickUp = picked) }
                        refreshAll()
                    }
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(dp(120), ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                flickBody.addView(topRow)

                val midRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 0, 0, dp(8))
                }
                midRow.addView(buildFlickPill("←", "Left", ov?.flickLeft) {
                    showActionPicker("Flick Left (${def.second})", ov?.flickLeft, allowClear = true) { picked ->
                        updateQwertyOverride(selectedQwertyToken) { it.copy(flickLeft = picked) }
                        refreshAll()
                    }
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                midRow.addView(TextView(activity).apply {
                    text = ov?.label?.takeIf { it.isNotEmpty() } ?: def.second
                    textSize = 15f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(colOnSurface)
                    gravity = Gravity.CENTER
                    background = pillBg(colSurfaceContainer, 12, colPrimary, 2)
                    setPadding(dp(8), dp(12), dp(8), dp(12))
                    layoutParams = LinearLayout.LayoutParams(dp(74), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        setMargins(dp(8), 0, dp(8), 0)
                    }
                })
                midRow.addView(buildFlickPill("→", "Right", ov?.flickRight) {
                    showActionPicker("Flick Right (${def.second})", ov?.flickRight, allowClear = true) { picked ->
                        updateQwertyOverride(selectedQwertyToken) { it.copy(flickRight = picked) }
                        refreshAll()
                    }
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                flickBody.addView(midRow)

                val botRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }
                botRow.addView(buildFlickPill("↓", "Down", ov?.flickDown) {
                    showActionPicker("Flick Down (${def.second})", ov?.flickDown, allowClear = true) { picked ->
                        updateQwertyOverride(selectedQwertyToken) { it.copy(flickDown = picked) }
                        refreshAll()
                    }
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(dp(120), ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                flickBody.addView(botRow)
                inspectorCol.addView(flickCard)
            } else {
                // Custom Layer Key Inspector
                val cKey = getActiveCustomKey()
                if (cKey == null) {
                    inspectorCol.addView(TextView(activity).apply {
                        text = "Tap any key in the preview above to edit it."
                        textSize = 14f
                        setTextColor(colOnSurfaceVariant)
                        setPadding(dp(6), dp(14), dp(6), dp(14))
                    })
                } else {
                    val headRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(2), dp(2), dp(2), dp(8))
                    }
                    headRow.addView(TextView(activity).apply {
                        text = "Key: ${cKey.label.ifEmpty { cKey.id }}  (Row ${selectedCustomRow + 1})"
                        textSize = 15f
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        setTextColor(colOnPrimaryContainer)
                        background = pillBg(colPrimaryContainer, 100)
                        setPadding(dp(12), dp(5), dp(12), dp(5))
                    })
                    headRow.addView(View(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                    })
                    headRow.addView(MaterialButton(
                        activity,
                        null,
                        com.google.android.material.R.attr.borderlessButtonStyle
                    ).apply {
                        text = "Reset Key"
                        isAllCaps = false
                        setTextColor(colPrimary)
                        setOnClickListener {
                            updateActiveCustomKey {
                                it.copy(
                                    longPress = null,
                                    flickUp = null,
                                    flickDown = null,
                                    flickLeft = null,
                                    flickRight = null,
                                    doubleTap = null,
                                    weight = 1.0f
                                )
                            }
                            refreshAll()
                        }
                    })
                    inspectorCol.addView(headRow)

                    // Card A: Label & Width
                    val (lwCard, lwBody) = createInspectorCard("Label & Width")
                    val labelEdit = EditText(activity).apply {
                        setText(cKey.label)
                        hint = "Keycap label"
                        textSize = 14.5f
                        setTextColor(colOnSurface)
                        setHintTextColor(colOnSurfaceVariant)
                        background = pillBg(colSurfaceContainer, 10, colOutlineVariant)
                        setPadding(dp(12), dp(9), dp(12), dp(9))
                        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                        addTextChangedListener(object : TextWatcher {
                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                            override fun afterTextChanged(s: Editable?) {
                                val next = s?.toString() ?: ""
                                updateActiveCustomKey { it.copy(label = next) }
                                previewCanvas.updateData(buildPreviewSlots(), cKey.id)
                            }
                        })
                    }
                    lwBody.addView(labelEdit)

                    val snappedW = ((cKey.weight.coerceIn(0.6f, 3.0f) * 10f).roundToInt() / 10f).coerceIn(0.6f, 3.0f)
                    val weightHeader = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(10), 0, 0)
                    }
                    weightHeader.addView(TextView(activity).apply {
                        text = "Width weight"
                        textSize = 13.5f
                        setTextColor(colOnSurface)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    val weightChip = TextView(activity).apply {
                        text = String.format(Locale.US, "%.1fx", snappedW)
                        textSize = 12f
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        setTextColor(colOnPrimaryContainer)
                        background = pillBg(colPrimaryContainer, 100)
                        setPadding(dp(9), dp(3), dp(9), dp(3))
                    }
                    weightHeader.addView(weightChip)
                    lwBody.addView(weightHeader)

                    lwBody.addView(Slider(activity).apply {
                        valueFrom = 0.6f
                        valueTo = 3.0f
                        stepSize = 0.1f
                        value = snappedW
                        addOnChangeListener { _, v, fromUser ->
                            if (fromUser) {
                                val rounded = (v * 10f).roundToInt() / 10f
                                weightChip.text = String.format(Locale.US, "%.1fx", rounded)
                                updateActiveCustomKey { it.copy(weight = rounded) }
                                previewCanvas.updateData(buildPreviewSlots(), cKey.id)
                            }
                        }
                    })
                    inspectorCol.addView(lwCard)

                    // Card B: Tap / Long-Press / Double-Tap
                    val (actCard, actBody) = createInspectorCard("Tap, Long-Press & Double-Tap")
                    actBody.addView(buildActionRow(
                        "Tap",
                        formatActionSummary(cKey.tap, "None"),
                        cKey.tap.kind != KeyActionKind.NONE
                    ) {
                        showActionPicker("Tap Action (${cKey.label})", cKey.tap, allowClear = false) { picked ->
                            if (picked != null) {
                                updateActiveCustomKey { it.copy(tap = picked) }
                                refreshAll()
                            }
                        }
                    })
                    actBody.addView(buildActionRow(
                        "Long-Press",
                        formatActionSummary(cKey.longPress, "None"),
                        cKey.longPress != null && cKey.longPress.kind != KeyActionKind.NONE
                    ) {
                        showActionPicker("Long-Press Action (${cKey.label})", cKey.longPress, allowClear = true) { picked ->
                            updateActiveCustomKey { it.copy(longPress = picked) }
                            refreshAll()
                        }
                    })
                    actBody.addView(buildActionRow(
                        "Double-Tap",
                        formatActionSummary(cKey.doubleTap, "None"),
                        cKey.doubleTap != null && cKey.doubleTap.kind != KeyActionKind.NONE
                    ) {
                        showActionPicker("Double-Tap Action (${cKey.label})", cKey.doubleTap, allowClear = true) { picked ->
                            updateActiveCustomKey { it.copy(doubleTap = picked) }
                            refreshAll()
                        }
                    })
                    inspectorCol.addView(actCard)

                    // Card C: 4-Way Flick Compass
                    val (flickCard, flickBody) = createInspectorCard("4-Way Flick Compass")
                    val topRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        setPadding(0, 0, 0, dp(8))
                    }
                    topRow.addView(buildFlickPill("↑", "Up", cKey.flickUp) {
                        showActionPicker("Flick Up (${cKey.label})", cKey.flickUp, allowClear = true) { picked ->
                            updateActiveCustomKey { it.copy(flickUp = picked) }
                            refreshAll()
                        }
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(dp(120), ViewGroup.LayoutParams.WRAP_CONTENT)
                    })
                    flickBody.addView(topRow)

                    val midRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, 0, 0, dp(8))
                    }
                    midRow.addView(buildFlickPill("←", "Left", cKey.flickLeft) {
                        showActionPicker("Flick Left (${cKey.label})", cKey.flickLeft, allowClear = true) { picked ->
                            updateActiveCustomKey { it.copy(flickLeft = picked) }
                            refreshAll()
                        }
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    midRow.addView(TextView(activity).apply {
                        text = cKey.label.ifEmpty { "Key" }
                        textSize = 15f
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        setTextColor(colOnSurface)
                        gravity = Gravity.CENTER
                        background = pillBg(colSurfaceContainer, 12, colPrimary, 2)
                        setPadding(dp(8), dp(12), dp(8), dp(12))
                        layoutParams = LinearLayout.LayoutParams(dp(74), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            setMargins(dp(8), 0, dp(8), 0)
                        }
                    })
                    midRow.addView(buildFlickPill("→", "Right", cKey.flickRight) {
                        showActionPicker("Flick Right (${cKey.label})", cKey.flickRight, allowClear = true) { picked ->
                            updateActiveCustomKey { it.copy(flickRight = picked) }
                            refreshAll()
                        }
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    flickBody.addView(midRow)

                    val botRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                    }
                    botRow.addView(buildFlickPill("↓", "Down", cKey.flickDown) {
                        showActionPicker("Flick Down (${cKey.label})", cKey.flickDown, allowClear = true) { picked ->
                            updateActiveCustomKey { it.copy(flickDown = picked) }
                            refreshAll()
                        }
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(dp(120), ViewGroup.LayoutParams.WRAP_CONTENT)
                    })
                    flickBody.addView(botRow)
                    inspectorCol.addView(flickCard)

                    // Card D: Custom Layer Row Controls
                    val (rowCard, rowBody) = createInspectorCard("Row Keys (Row ${selectedCustomRow + 1})")
                    val btnRow = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    val curRowSize = curLayer?.rows?.getOrNull(selectedCustomRow)?.size ?: 0
                    btnRow.addView(MaterialButton(activity).apply {
                        text = "+ Add Key"
                        isAllCaps = false
                        cornerRadius = dp(12)
                        backgroundTintList = ColorStateList.valueOf(colPrimaryContainer)
                        setTextColor(colOnPrimaryContainer)
                        elevation = 0f
                        stateListAnimator = null
                        isEnabled = curRowSize < 12
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = dp(6)
                        }
                        setOnClickListener {
                            val newId = "r${selectedCustomRow}_k${System.currentTimeMillis() % 10000}"
                            val newKey = CustomLayerKeySpec(
                                id = newId,
                                label = "*",
                                tap = KeyActionSpec(KeyActionKind.TEXT, "*")
                            )
                            updateActiveCustomLayer { layer ->
                                val nextRows = layer.rows.mapIndexed { rIdx, r ->
                                    if (rIdx != selectedCustomRow) {
                                        r
                                    } else {
                                        val m = r.toMutableList()
                                        val insertAt = (selectedCustomCol + 1).coerceIn(0, m.size)
                                        m.add(insertAt, newKey)
                                        m
                                    }
                                }
                                layer.copy(rows = nextRows)
                            }
                            selectedCustomCol = (selectedCustomCol + 1).coerceAtMost(curRowSize)
                            refreshAll()
                        }
                    })
                    btnRow.addView(MaterialButton(activity).apply {
                        text = "Remove Key"
                        isAllCaps = false
                        cornerRadius = dp(12)
                        backgroundTintList = ColorStateList.valueOf(colSurfaceContainer)
                        setTextColor(if (curRowSize > 1) colError else colOnSurfaceVariant)
                        elevation = 0f
                        stateListAnimator = null
                        isEnabled = curRowSize > 1
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        setOnClickListener {
                            if (curRowSize <= 1) return@setOnClickListener
                            updateActiveCustomLayer { layer ->
                                val nextRows = layer.rows.mapIndexed { rIdx, r ->
                                    if (rIdx != selectedCustomRow) {
                                        r
                                    } else {
                                        val m = r.toMutableList()
                                        if (selectedCustomCol in m.indices) {
                                            m.removeAt(selectedCustomCol)
                                        }
                                        m
                                    }
                                }
                                layer.copy(rows = nextRows)
                            }
                            selectedCustomCol = (selectedCustomCol - 1).coerceAtLeast(0)
                            refreshAll()
                        }
                    })
                    rowBody.addView(btnRow)
                    inspectorCol.addView(rowCard)
                }
            }
        }

        refreshAll()
        dialog.setContentView(root)
        dialog.show()
    }

    private fun isOverrideEmpty(ov: KeyOverrideSpec): Boolean {
        return ov.label.isNullOrEmpty() &&
            (ov.tap == null || ov.tap.kind == KeyActionKind.NONE) &&
            (ov.longPress == null || ov.longPress.kind == KeyActionKind.NONE) &&
            (ov.flickUp == null || ov.flickUp.kind == KeyActionKind.NONE) &&
            (ov.flickDown == null || ov.flickDown.kind == KeyActionKind.NONE) &&
            (ov.flickLeft == null || ov.flickLeft.kind == KeyActionKind.NONE) &&
            (ov.flickRight == null || ov.flickRight.kind == KeyActionKind.NONE) &&
            (ov.doubleTap == null || ov.doubleTap.kind == KeyActionKind.NONE) &&
            ov.weight == null
    }

    private fun buildBlankRows(): List<List<CustomLayerKeySpec>> {
        val rows = ArrayList<List<CustomLayerKeySpec>>(4)
        for (r in 0 until 3) {
            val row = ArrayList<CustomLayerKeySpec>(6)
            for (c in 0 until 6) {
                val ch = ('1' + ((r * 6 + c) % 9)).toString()
                row.add(
                    CustomLayerKeySpec(
                        id = "r${r}_c$c",
                        label = ch,
                        tap = KeyActionSpec(KeyActionKind.TEXT, ch)
                    )
                )
            }
            rows.add(row)
        }
        rows.add(
            listOf(
                CustomLayerKeySpec("r3_c0", "ABC", KeyActionSpec(KeyActionKind.SWITCH_LAYER, "abc"), weight = 1.5f),
                CustomLayerKeySpec("r3_c1", "Space", KeyActionSpec(KeyActionKind.ACTION, "SPACE"), weight = 3.0f),
                CustomLayerKeySpec("r3_c2", "Del", KeyActionSpec(KeyActionKind.ACTION, "DELETE"), weight = 1.2f),
                CustomLayerKeySpec("r3_c3", "Enter", KeyActionSpec(KeyActionKind.ACTION, "ENTER"), weight = 1.3f)
            )
        )
        return rows
    }

    /**
     * Zero-allocation-in-onDraw interactive keyboard preview Canvas for Tap-to-Edit Keymap Studio.
     */
    private class KeymapPreviewCanvasView(
        context: Context,
        private val theme: KeyboardTheme,
        private val selectionColor: Int,
        private val onKeySelected: (PreviewKeySlot) -> Unit
    ) : View(context) {

        private val density = context.resources.displayMetrics.density
        private var rows: List<List<PreviewKeySlot>> = emptyList()
        private var selectedToken: String = ""

        private val keyFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val keyBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, density)
        }
        private val selectedStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * density
            color = selectionColor
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.RIGHT
            textSize = 8.5f * density
            color = theme.colorTextSecondary
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = selectionColor
        }

        fun updateData(newRows: List<List<PreviewKeySlot>>, selToken: String) {
            rows = newRows
            selectedToken = selToken
            layoutSlots(width, height)
            invalidate()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            layoutSlots(w, h)
        }

        private fun layoutSlots(w: Int, h: Int) {
            if (w <= 0 || h <= 0 || rows.isEmpty()) return
            val padX = 6f * density
            val padY = 6f * density
            val gapX = 3.5f * density
            val gapY = 5f * density
            val rowCount = rows.size
            val availH = (h - padY * 2f - gapY * (rowCount - 1)).coerceAtLeast(1f)
            val rowH = availH / rowCount.toFloat()

            for (r in 0 until rowCount) {
                val row = rows[r]
                if (row.isEmpty()) continue
                var totalW = 0f
                for (k in row) totalW += k.weight
                if (totalW <= 0f) totalW = row.size.toFloat()

                val availW = (w - padX * 2f - gapX * (row.size - 1)).coerceAtLeast(1f)
                var curX = padX
                val top = padY + r * (rowH + gapY)
                val bottom = top + rowH
                for (k in row) {
                    val kw = availW * (k.weight / totalW)
                    k.bounds.set(curX, top, curX + kw, bottom)
                    curX += kw + gapX
                }
            }
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(theme.colorBgKeyboard)
            val radius = 6.5f * density
            val dotR = 2.4f * density
            val hasBorder = (theme.colorKeyBorder ushr 24) > 0

            for (r in rows.indices) {
                val row = rows[r]
                for (c in row.indices) {
                    val slot = row[c]
                    val b = slot.bounds
                    val isSel = (slot.token == selectedToken)

                    keyFillPaint.color = when {
                        slot.isAccent -> theme.colorAccent
                        slot.isSpecial -> theme.colorBgKeySpecial
                        else -> theme.colorBgKey
                    }
                    canvas.drawRoundRect(b, radius, radius, keyFillPaint)

                    if (isSel) {
                        canvas.drawRoundRect(b, radius, radius, selectedStrokePaint)
                    } else if (hasBorder) {
                        keyBorderPaint.color = theme.colorKeyBorder
                        canvas.drawRoundRect(b, radius, radius, keyBorderPaint)
                    }

                    // Key label
                    val txt = slot.displayLabel
                    labelPaint.color = if (slot.isAccent) theme.colorTextOnAccent else theme.colorTextPrimary
                    labelPaint.textSize = when {
                        txt.length >= 4 -> 10.5f * density
                        txt.length >= 2 -> 12f * density
                        else -> 13.5f * density
                    }
                    val baseline = b.centerY() - (labelPaint.descent() + labelPaint.ascent()) * 0.5f
                    canvas.drawText(txt, b.centerX(), baseline, labelPaint)

                    // Top-right flick hint or override indicator dot (0 alloc)
                    val fh = slot.flickUpHint
                    if (fh != null) {
                        canvas.drawText(fh, b.right - 3.5f * density, b.top + 10f * density, hintPaint)
                    } else if (slot.hasOverride) {
                        canvas.drawCircle(b.right - 4.5f * density, b.top + 4.5f * density, dotR, dotPaint)
                    }
                }
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_UP) {
                val x = event.x
                val y = event.y
                for (row in rows) {
                    for (slot in row) {
                        if (slot.bounds.contains(x, y)) {
                            onKeySelected(slot)
                            return true
                        }
                    }
                }
            }
            return true
        }
    }
}
