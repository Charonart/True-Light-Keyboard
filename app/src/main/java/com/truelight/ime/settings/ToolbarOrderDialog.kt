package com.truelight.ime.settings

import android.app.Dialog
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.materialswitch.MaterialSwitch
import com.truelight.ime.R
import com.truelight.ime.config.KeyboardPrefs
import com.truelight.ime.config.RemotePrefsClient

/**
 * Clean Material Design 3 dialog to customize Top Utility Bar tools & order in `:settings`.
 *
 * Features:
 *  - Live visual preview bar at the top showing active buttons in exact order
 *  - All 9 tools with show/hide Switch (min 2 enabled) and Up/Down reorder buttons
 *  - Reset button calling remotePrefs.resetSection(KeyboardPrefs.SECTION_TOOLBAR) + Save button
 */
object ToolbarOrderDialog {

    private data class ToolSpec(
        val id: String,
        val title: String,
        val shortLabel: String,
        val subtitle: String
    )

    private data class ToolRowState(
        val spec: ToolSpec,
        var enabled: Boolean
    )

    private val ALL_TOOLS: List<ToolSpec> = listOf(
        ToolSpec("emoji", "Emoji", "Emoji", "Open emoji panel"),
        ToolSpec("search", "Emoji Search", "Search", "Inline emoji keyword search"),
        ToolSpec("clipboard", "Clipboard", "Clip", "Open clipboard history overlay"),
        ToolSpec("onehanded", "One-Handed", "1-Hand", "Toggle one-handed layout"),
        ToolSpec("cursor", "Cursor Pad", "Cursor", "Inline cursor & selection controls"),
        ToolSpec("undo", "Undo", "Undo", "Undo last edit or auto-correct"),
        ToolSpec("incognito", "Incognito", "Private", "Pause learning & clipboard capture"),
        ToolSpec("layers", "Layers", "Layers", "Cycle Coding, Numpad & custom layers"),
        ToolSpec("settings", "Settings", "Prefs", "Open True Light settings")
    )

    private const val MIN_ENABLED_TOOLS = 2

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

        fun pillBg(fill: Int, radiusDp: Int, stroke: Int? = null): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(radiusDp).toFloat()
                setColor(fill)
                if (stroke != null) {
                    setStroke(dp(1), stroke)
                }
            }
        }

        fun loadStatesFromOrder(orderCsv: String): MutableList<ToolRowState> {
            val activeIds = orderCsv.split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val byId = ALL_TOOLS.associateBy { it.id }
            val rows = ArrayList<ToolRowState>(ALL_TOOLS.size)
            val seen = HashSet<String>(ALL_TOOLS.size)
            for (id in activeIds) {
                val spec = byId[id] ?: continue
                if (seen.add(id)) {
                    rows.add(ToolRowState(spec, enabled = true))
                }
            }
            for (spec in ALL_TOOLS) {
                if (seen.add(spec.id)) {
                    rows.add(ToolRowState(spec, enabled = false))
                }
            }
            return rows
        }

        val rows = loadStatesFromOrder(remotePrefs.toolbarOrder)

        val dialog = Dialog(activity, R.style.Theme_TrueLight_Settings)
        dialog.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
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

        // Top App Bar
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(14), dp(14), dp(12))
        }
        val titleCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(activity).apply {
            text = "Customize Top Bar"
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(colOnSurface)
        })
        titleCol.addView(TextView(activity).apply {
            text = "Reorder or toggle idle utility bar buttons"
            textSize = 12.5f
            setTextColor(colOnSurfaceVariant)
            setPadding(0, dp(2), 0, 0)
        })
        header.addView(titleCol)

        lateinit var refreshUi: () -> Unit

        val resetBtn = MaterialButton(activity, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            text = "Reset"
            isAllCaps = false
            setTextColor(colOnSurfaceVariant)
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener {
                remotePrefs.resetSection(KeyboardPrefs.SECTION_TOOLBAR)
                rows.clear()
                rows.addAll(loadStatesFromOrder(remotePrefs.toolbarOrder))
                refreshUi()
                onUpdated()
                Toast.makeText(activity, "Top bar reset to defaults", Toast.LENGTH_SHORT).show()
            }
        }
        header.addView(resetBtn)

        val saveBtn = MaterialButton(activity).apply {
            text = "Save"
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
                val enabledIds = rows.filter { it.enabled }.map { it.spec.id }
                if (enabledIds.size < MIN_ENABLED_TOOLS) {
                    Toast.makeText(activity, "Keep at least $MIN_ENABLED_TOOLS tools enabled", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                remotePrefs.toolbarOrder = enabledIds.joinToString(",")
                onUpdated()
                dialog.dismiss()
            }
        }
        header.addView(saveBtn)
        root.addView(header)

        root.addView(View(activity).apply {
            setBackgroundColor(colOutlineVariant)
            alpha = 0.55f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        })

        // Pinned live visual preview bar
        val previewCard = MaterialCardView(activity).apply {
            radius = dp(16).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            strokeColor = colOutlineVariant
            setCardBackgroundColor(colSurfaceLow)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(dp(16), dp(14), dp(16), dp(10))
            }
        }
        val previewWrapper = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
        }
        val previewLabelRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(8))
        }
        previewLabelRow.addView(TextView(activity).apply {
            text = "Live Preview"
            textSize = 12.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(colOnSurfaceVariant)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val activeCountChip = TextView(activity).apply {
            textSize = 11.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnPrimaryContainer)
            background = pillBg(colPrimaryContainer, 100)
            setPadding(dp(9), dp(3), dp(9), dp(3))
        }
        previewLabelRow.addView(activeCountChip)
        previewWrapper.addView(previewLabelRow)

        val previewBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
            setPadding(dp(6), dp(8), dp(6), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        previewWrapper.addView(previewBar)
        previewCard.addView(previewWrapper)
        root.addView(previewCard)

        // Scrollable list of all 9 tools
        val scroll = NestedScrollView(activity).apply {
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val listContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(24))
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        refreshUi = {
            // 1. Rebuild preview bar
            previewBar.removeAllViews()
            val activeTools = rows.filter { it.enabled }
            activeCountChip.text = "${activeTools.size} active"
            for (item in activeTools) {
                val btnPill = TextView(activity).apply {
                    text = item.spec.shortLabel
                    textSize = if (activeTools.size >= 7) 10.5f else 11.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(colOnSurface)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    background = pillBg(colSurfaceLow, 8)
                    setPadding(dp(4), dp(6), dp(4), dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                    ).apply {
                        setMargins(dp(2), 0, dp(2), 0)
                    }
                }
                previewBar.addView(btnPill)
            }

            // 2. Rebuild tool rows
            listContainer.removeAllViews()
            rows.forEachIndexed { idx, rowState ->
                val card = MaterialCardView(activity).apply {
                    radius = dp(14).toFloat()
                    cardElevation = 0f
                    strokeWidth = dp(1)
                    strokeColor = colOutlineVariant
                    setCardBackgroundColor(colSurfaceLow)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(8)
                    }
                }
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(10), dp(10), dp(10))
                }

                // Reorder Up / Down compact controls
                val moveCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = dp(10)
                    }
                }
                val upBtn = TextView(activity).apply {
                    text = "▲"
                    textSize = 12f
                    gravity = Gravity.CENTER
                    val canUp = idx > 0
                    setTextColor(if (canUp) colOnSurface else colOutlineVariant)
                    background = pillBg(colSurfaceContainer, 8)
                    isEnabled = canUp
                    layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply {
                        marginEnd = dp(4)
                    }
                    setOnClickListener {
                        if (idx > 0) {
                            val item = rows.removeAt(idx)
                            rows.add(idx - 1, item)
                            refreshUi()
                        }
                    }
                }
                val downBtn = TextView(activity).apply {
                    text = "▼"
                    textSize = 12f
                    gravity = Gravity.CENTER
                    val canDown = idx < rows.lastIndex
                    setTextColor(if (canDown) colOnSurface else colOutlineVariant)
                    background = pillBg(colSurfaceContainer, 8)
                    isEnabled = canDown
                    layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
                    setOnClickListener {
                        if (idx < rows.lastIndex) {
                            val item = rows.removeAt(idx)
                            rows.add(idx + 1, item)
                            refreshUi()
                        }
                    }
                }
                moveCol.addView(upBtn)
                moveCol.addView(downBtn)
                row.addView(moveCol)

                val textCol = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(8)
                    }
                }
                textCol.addView(TextView(activity).apply {
                    text = rowState.spec.title
                    textSize = 14.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(if (rowState.enabled) colOnSurface else colOnSurfaceVariant)
                })
                textCol.addView(TextView(activity).apply {
                    text = rowState.spec.subtitle
                    textSize = 12f
                    setTextColor(colOnSurfaceVariant)
                    setPadding(0, dp(2), 0, 0)
                })
                row.addView(textCol)

                val toggle = MaterialSwitch(activity).apply {
                    isChecked = rowState.enabled
                    setOnCheckedChangeListener { _, checked ->
                        if (!checked && rows.count { it.enabled } <= MIN_ENABLED_TOOLS) {
                            isChecked = true
                            Toast.makeText(
                                activity,
                                "Keep at least $MIN_ENABLED_TOOLS tools enabled",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@setOnCheckedChangeListener
                        }
                        rowState.enabled = checked
                        refreshUi()
                    }
                }
                row.addView(toggle)
                card.addView(row)
                listContainer.addView(card)
            }
        }

        refreshUi()
        dialog.setContentView(root)
        dialog.show()
    }
}
