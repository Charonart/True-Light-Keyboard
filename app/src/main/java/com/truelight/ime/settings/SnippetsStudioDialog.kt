package com.truelight.ime.settings

import android.app.Dialog
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.EditText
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
import com.truelight.ime.R
import com.truelight.ime.config.KeyboardPrefs
import com.truelight.ime.config.RemotePrefsClient
import com.truelight.ime.config.SnippetEntry
import com.truelight.ime.config.SnippetManager

/**
 * Full-screen Material Design 3 Text Shortcuts (Snippets) Studio running in `:settings`.
 *
 * Features:
 *  - Live interactive test box: type any trigger + Space to preview instant expansion
 *  - List of SnippetEntry cards with trigger pill, expansion preview, Edit & Delete actions
 *  - "+ Add Shortcut" editor dialog with 1-tap placeholder chips ({{date}}, {{time}}, {{clip}}, {{cursor}})
 *  - Header Reset button calling remotePrefs.resetSection(KeyboardPrefs.SECTION_SNIPPETS)
 */
object SnippetsStudioDialog {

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
        val colSecondaryContainer = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorSecondaryContainer,
            if (isNightMode) 0xFF334055.toInt() else 0xFFE0E8F6.toInt()
        )
        val colOnSecondaryContainer = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOnSecondaryContainer,
            if (isNightMode) 0xFFD8E4F8.toInt() else 0xFF15253B.toInt()
        )
        val colOutlineVariant = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorOutlineVariant,
            if (isNightMode) 0xFF3A3F4A.toInt() else 0xFFD3D8E0.toInt()
        )
        val colError = MaterialColors.getColor(
            activity,
            com.google.android.material.R.attr.colorError,
            if (isNightMode) 0xFFF2B8B5.toInt() else 0xFFB3261E.toInt()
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

        val entries = SnippetManager.parse(remotePrefs.snippetsJson).toMutableList()

        fun persistEntries() {
            remotePrefs.snippetsJson = SnippetManager.serialize(entries)
            onUpdated()
        }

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
            text = "Text Shortcuts"
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(colOnSurface)
        })
        val countSubtitle = TextView(activity).apply {
            textSize = 12.5f
            setTextColor(colOnSurfaceVariant)
            setPadding(0, dp(2), 0, 0)
        }
        titleCol.addView(countSubtitle)
        header.addView(titleCol)

        lateinit var refreshList: () -> Unit

        val resetBtn = MaterialButton(activity, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            text = "Reset"
            isAllCaps = false
            setTextColor(colOnSurfaceVariant)
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener {
                remotePrefs.resetSection(KeyboardPrefs.SECTION_SNIPPETS)
                entries.clear()
                entries.addAll(SnippetManager.parse(remotePrefs.snippetsJson))
                refreshList()
                onUpdated()
                Toast.makeText(activity, "Text shortcuts reset to defaults", Toast.LENGTH_SHORT).show()
            }
        }
        header.addView(resetBtn)

        val doneBtn = MaterialButton(activity).apply {
            text = "Done"
            isAllCaps = false
            cornerRadius = dp(14)
            backgroundTintList = ColorStateList.valueOf(colPrimaryContainer)
            setTextColor(colOnPrimaryContainer)
            elevation = 0f
            stateListAnimator = null
            setPadding(dp(16), dp(6), dp(16), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(4)
            }
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(doneBtn)
        root.addView(header)

        // Subtle divider under header
        root.addView(View(activity).apply {
            setBackgroundColor(colOutlineVariant)
            alpha = 0.55f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        })

        // Scrollable content area
        val scroll = NestedScrollView(activity).apply {
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(24))
        }

        // Interactive Live Test Card
        val testCard = MaterialCardView(activity).apply {
            radius = dp(18).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            strokeColor = colOutlineVariant
            setCardBackgroundColor(colSurfaceLow)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        }
        val testBody = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val testHeaderRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        testHeaderRow.addView(TextView(activity).apply {
            text = "Live Test Box"
            textSize = 14.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(colOnSurface)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val testStatusChip = TextView(activity).apply {
            text = "Type trigger + Space"
            textSize = 11.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnPrimaryContainer)
            background = pillBg(colPrimaryContainer, 100)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        testHeaderRow.addView(testStatusChip)
        testBody.addView(testHeaderRow)

        var isExpandingTest = false
        val testInput = EditText(activity).apply {
            hint = "Try typing a trigger like ;date or brb then Space..."
            setHintTextColor(colOnSurfaceVariant)
            setTextColor(colOnSurface)
            textSize = 14.5f
            background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        testInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isExpandingTest || s == null) return
                val cursor = testInput.selectionStart
                if (cursor <= 1 || cursor > s.length) return
                if (s[cursor - 1] != ' ') return

                // Extract token immediately before the typed space
                var wordStart = cursor - 2
                while (wordStart >= 0 && !s[wordStart].isWhitespace()) {
                    wordStart--
                }
                wordStart++
                if (wordStart >= cursor - 1) return

                val word = s.substring(wordStart, cursor - 1)
                val map = HashMap<String, String>(entries.size)
                for (entry in entries) {
                    map[entry.trigger] = entry.expansion
                }
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clipLatest = cm?.primaryClip?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.coerceToText(activity)?.toString()
                    ?: "sample-clipboard"

                val expanded = SnippetManager.expand(word, map, clipboardLatest = clipLatest) ?: return

                isExpandingTest = true
                try {
                    val replacement = if (expanded.cursorBackOffset > 0) expanded.text else "${expanded.text} "
                    s.replace(wordStart, cursor, replacement)
                    val targetCursor = if (expanded.cursorBackOffset > 0) {
                        (wordStart + expanded.text.length - expanded.cursorBackOffset)
                            .coerceIn(0, s.length)
                    } else {
                        (wordStart + replacement.length).coerceIn(0, s.length)
                    }
                    testInput.setSelection(targetCursor)
                    testStatusChip.text = "Expanded: $word"
                } finally {
                    isExpandingTest = false
                }
            }
        })
        testBody.addView(testInput)
        testCard.addView(testBody)
        content.addView(testCard)

        // "+ Add Shortcut" filled tonal button
        fun openSnippetEditor(editIndex: Int?) {
            val existing = editIndex?.let { entries.getOrNull(it) }
            val editorLayout = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(14), dp(20), dp(4))
            }

            editorLayout.addView(TextView(activity).apply {
                text = "Trigger word"
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurfaceVariant)
                setPadding(0, 0, 0, dp(6))
            })
            val triggerField = EditText(activity).apply {
                hint = "e.g. ;email or omw"
                setText(existing?.trigger ?: "")
                setTextColor(colOnSurface)
                setHintTextColor(colOnSurfaceVariant)
                textSize = 15f
                isSingleLine = true
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            editorLayout.addView(triggerField)

            editorLayout.addView(TextView(activity).apply {
                text = "Expansion text"
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(12), 0, dp(6))
            })
            val expansionField = EditText(activity).apply {
                hint = "Text inserted when you type trigger + Space"
                setText(existing?.expansion ?: "")
                setTextColor(colOnSurface)
                setHintTextColor(colOnSurfaceVariant)
                textSize = 14.5f
                minLines = 3
                maxLines = 6
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            editorLayout.addView(expansionField)

            // 1-tap placeholder chips row
            editorLayout.addView(TextView(activity).apply {
                text = "Insert placeholder"
                textSize = 12f
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(10), 0, dp(6))
            })
            val chipScroll = HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
            }
            val chipRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            val placeholders = arrayOf("{{date}}", "{{time}}", "{{clip}}", "{{cursor}}")
            for (token in placeholders) {
                val chip = TextView(activity).apply {
                    text = "+ $token"
                    textSize = 12.5f
                    typeface = Typeface.MONOSPACE
                    setTextColor(colOnSecondaryContainer)
                    background = pillBg(colSecondaryContainer, 100)
                    setPadding(dp(11), dp(6), dp(11), dp(6))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = dp(6)
                    }
                    setOnClickListener {
                        val selStart = expansionField.selectionStart.coerceAtLeast(0)
                        val selEnd = expansionField.selectionEnd.coerceAtLeast(selStart)
                        expansionField.text.replace(selStart, selEnd, token)
                        expansionField.setSelection((selStart + token.length).coerceAtMost(expansionField.text.length))
                    }
                }
                chipRow.addView(chip)
            }
            chipScroll.addView(chipRow)
            editorLayout.addView(chipScroll)

            MaterialAlertDialogBuilder(activity)
                .setTitle(if (existing == null) "Add Shortcut" else "Edit Shortcut")
                .setView(editorLayout)
                .setPositiveButton("Save") { _, _ ->
                    val trig = triggerField.text.toString().trim()
                    val exp = expansionField.text.toString()
                    if (trig.isEmpty()) {
                        Toast.makeText(activity, "Trigger cannot be empty", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }
                    if (trig.any { it.isWhitespace() }) {
                        Toast.makeText(activity, "Trigger cannot contain spaces", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }
                    val newEntry = SnippetEntry(trig, exp)
                    if (editIndex != null && editIndex in entries.indices) {
                        entries[editIndex] = newEntry
                    } else {
                        val dupIdx = entries.indexOfFirst { it.trigger == trig }
                        if (dupIdx >= 0) {
                            entries[dupIdx] = newEntry
                        } else {
                            entries.add(0, newEntry)
                        }
                    }
                    persistEntries()
                    refreshList()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        val addBtn = MaterialButton(activity).apply {
            text = "+ Add Shortcut"
            isAllCaps = false
            cornerRadius = dp(14)
            backgroundTintList = ColorStateList.valueOf(colSecondaryContainer)
            setTextColor(colOnSecondaryContainer)
            elevation = 0f
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
            setOnClickListener { openSnippetEditor(null) }
        }
        content.addView(addBtn)

        val listContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        content.addView(listContainer)

        refreshList = {
            listContainer.removeAllViews()
            countSubtitle.text = "${entries.size} shortcut${if (entries.size == 1) "" else "s"} configured"
            if (entries.isEmpty()) {
                listContainer.addView(TextView(activity).apply {
                    text = "No shortcuts yet. Tap \"+ Add Shortcut\" to create one."
                    textSize = 13.5f
                    setTextColor(colOnSurfaceVariant)
                    gravity = Gravity.CENTER
                    setPadding(dp(16), dp(24), dp(16), dp(24))
                })
            } else {
                entries.forEachIndexed { idx, entry ->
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
                    val row = LinearLayout(activity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(14), dp(12), dp(10), dp(12))
                    }
                    val leftCol = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = dp(8)
                        }
                    }
                    val triggerPill = TextView(activity).apply {
                        text = entry.trigger
                        textSize = 13f
                        typeface = Typeface.MONOSPACE
                        setTextColor(colOnPrimaryContainer)
                        background = pillBg(colPrimaryContainer, 8)
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }
                    leftCol.addView(triggerPill)
                    leftCol.addView(TextView(activity).apply {
                        text = entry.expansion
                        textSize = 13.5f
                        setTextColor(colOnSurface)
                        maxLines = 2
                        setPadding(dp(2), dp(6), 0, 0)
                    })
                    row.addView(leftCol)

                    val editBtn = MaterialButton(activity, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
                        text = "Edit"
                        isAllCaps = false
                        setTextColor(colPrimary)
                        minWidth = 0
                        minimumWidth = 0
                        setPadding(dp(8), dp(4), dp(8), dp(4))
                        setOnClickListener { openSnippetEditor(idx) }
                    }
                    val deleteBtn = MaterialButton(activity, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
                        text = "Delete"
                        isAllCaps = false
                        setTextColor(colError)
                        minWidth = 0
                        minimumWidth = 0
                        setPadding(dp(8), dp(4), dp(8), dp(4))
                        setOnClickListener {
                            if (idx in entries.indices) {
                                entries.removeAt(idx)
                                persistEntries()
                                refreshList()
                            }
                        }
                    }
                    row.addView(editBtn)
                    row.addView(deleteBtn)
                    card.addView(row)
                    listContainer.addView(card)
                }
            }
        }

        refreshList()
        scroll.addView(content)
        root.addView(scroll)

        dialog.setContentView(root)
        dialog.show()
    }
}
