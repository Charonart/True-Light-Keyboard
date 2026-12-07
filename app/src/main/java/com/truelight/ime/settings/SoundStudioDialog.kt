package com.truelight.ime.settings

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.truelight.ime.R
import com.truelight.ime.config.KeyboardPrefs
import com.truelight.ime.config.RemotePrefsClient
import com.truelight.ime.config.ThemeAssetStore
import com.truelight.ime.ui.KeypressSoundPlayer
import kotlin.math.roundToInt

/**
 * Full-screen Material Design 3 Sound Studio running strictly in the isolated `:settings` process.
 * Supports:
 *  - Programmable 0 KB PCM Synthesizer (3 starter presets + 4 acoustic sliders + Space/Enter offset)
 *  - Interactive 4-Key Test Pad (Key, Space, Del, Enter)
 *  - 4-Channel Custom Audio Import (.wav / .ogg / .mp3, <= 192 KB) with per-channel Test & Clear
 * Zero emoji UI chrome; zero overhead in the main IME process.
 */
object SoundStudioDialog {

    fun show(
        activity: AppCompatActivity,
        remotePrefs: RemotePrefsClient,
        onPickAudio: ((Uri) -> Unit) -> Unit,
        onUpdated: () -> Unit
    ) {
        SoundStudioController(activity, remotePrefs, onPickAudio, onUpdated).show()
    }

    private class SoundStudioController(
        private val activity: AppCompatActivity,
        private val remotePrefs: RemotePrefsClient,
        private val onPickAudio: ((Uri) -> Unit) -> Unit,
        private val onUpdated: () -> Unit
    ) {
        private val density = activity.resources.displayMetrics.density
        private fun dp(v: Int): Int = (v * density).toInt()

        private val isNight = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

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

        private var isSyncing = false
        private val previewPlayer = KeypressSoundPlayer(activity.applicationContext)

        private lateinit var dialog: Dialog
        private lateinit var modeSegments: Array<TextView>
        private lateinit var synthTabContainer: View
        private lateinit var customTabContainer: View

        // Synth controls
        private lateinit var presetSegments: Array<TextView>
        private lateinit var pitchChip: TextView
        private lateinit var pitchSlider: Slider
        private lateinit var decayChip: TextView
        private lateinit var decaySlider: Slider
        private lateinit var clickNoiseChip: TextView
        private lateinit var clickNoiseSlider: Slider
        private lateinit var varianceChip: TextView
        private lateinit var varianceSlider: Slider
        private lateinit var switchModifierOffset: MaterialSwitch

        // Custom audio channel status views
        private val channelStatusViews = HashMap<String, TextView>(4)
        private val channelClearButtons = HashMap<String, TextView>(4)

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

            syncFromPrefs()
            dialog.setOnDismissListener {
                previewPlayer.release()
            }
            dialog.show()
        }

        private fun pillBg(bg: Int, radiusDp: Int = 100, stroke: Int = Color.TRANSPARENT, strokeDp: Int = 1): GradientDrawable {
            return GradientDrawable().apply {
                setColor(bg)
                cornerRadius = dp(radiusDp).toFloat()
                if (stroke != Color.TRANSPARENT) {
                    setStroke(dp(strokeDp), stroke)
                }
            }
        }

        private fun hairlineDivider(): View = View(activity).apply {
            setBackgroundColor(colOutlineVariant)
            alpha = 0.45f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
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

            root.addView(buildTopAppBar())
            root.addView(hairlineDivider())

            // Mode segmented toggle: Synthesizer (0 KB) | Custom Audio
            val modeWrap = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(8))
            }
            val (segView, segs) = createSegmentedControl(arrayOf("Synthesizer (0 KB)", "Custom Audio")) { idx ->
                val mode = if (idx == 1) KeyboardPrefs.SOUND_MODE_CUSTOM else KeyboardPrefs.SOUND_MODE_SYNTH
                remotePrefs.soundMode = mode
                selectModeTab(idx)
            }
            modeSegments = segs
            modeWrap.addView(segView)
            root.addView(modeWrap)

            val contentFrame = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            }
            synthTabContainer = buildSynthTab()
            customTabContainer = buildCustomAudioTab()
            contentFrame.addView(synthTabContainer)
            contentFrame.addView(customTabContainer)
            root.addView(contentFrame)

            return root
        }

        private fun buildTopAppBar(): View {
            val bar = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(colSurface)
                setPadding(dp(8), dp(8), dp(12), dp(8))
            }

            val btnClose = TextView(activity).apply {
                text = "×"
                textSize = 24f
                gravity = Gravity.CENTER
                setTextColor(colOnSurface)
                background = pillBg(Color.TRANSPARENT, 100)
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(4)
                }
                setOnClickListener {
                    onUpdated()
                    dialog.dismiss()
                }
            }
            bar.addView(btnClose)

            bar.addView(TextView(activity).apply {
                text = "Sound Studio"
                textSize = 18f
                maxLines = 1
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnSurface)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(6)
                }
            })

            val btnReset = TextView(activity).apply {
                text = "Reset"
                textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colPrimary)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    ThemeAssetStore.clearAllSounds(activity)
                    remotePrefs.soundMode = KeyboardPrefs.SOUND_MODE_SYNTH
                    remotePrefs.soundProfile = KeyboardPrefs.SOUND_PROFILE_SOFT
                    remotePrefs.soundPitchHz = KeyboardPrefs.DEFAULT_SOUND_PITCH_HZ
                    remotePrefs.soundDecayMs = KeyboardPrefs.DEFAULT_SOUND_DECAY_MS
                    remotePrefs.soundClickNoise = 35
                    remotePrefs.soundPitchVariance = 6
                    remotePrefs.soundModifierOffset = true
                    remotePrefs.bumpSoundAssetsRevision()
                    syncFromPrefs()
                    onUpdated()
                    Toast.makeText(activity, "Sound Studio reset to defaults", Toast.LENGTH_SHORT).show()
                }
            }
            bar.addView(btnReset)

            val btnDone = MaterialButton(activity).apply {
                text = "Done"
                isAllCaps = false
                textSize = 13.5f
                cornerRadius = dp(100)
                insetTop = 0
                insetBottom = 0
                minHeight = dp(36)
                minimumHeight = dp(36)
                minWidth = dp(72)
                minimumWidth = dp(72)
                setPadding(dp(16), dp(6), dp(16), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(4) }
                setOnClickListener {
                    onUpdated()
                    dialog.dismiss()
                }
            }
            bar.addView(btnDone)

            return bar
        }

        private fun selectModeTab(idx: Int) {
            val clamped = idx.coerceIn(0, 1)
            updateSegmentedControl(modeSegments, clamped)
            synthTabContainer.visibility = if (clamped == 0) View.VISIBLE else View.GONE
            customTabContainer.visibility = if (clamped == 1) View.VISIBLE else View.GONE
        }

        private fun buildSynthTab(): View {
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

            // Card 1: Starter Presets + Test Pad
            val (padCard, padBody) = createSectionCard(
                title = "Live 4-Key Test Pad",
                subtitle = "Tap any key below to hear your synthesizer settings in real time"
            )
            val padRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }
            val padKeys = listOf(
                "Key" to ThemeAssetStore.SOUND_NORMAL,
                "Space" to ThemeAssetStore.SOUND_SPACE,
                "Del" to ThemeAssetStore.SOUND_BACKSPACE,
                "Enter" to ThemeAssetStore.SOUND_ENTER
            )
            for (i in padKeys.indices) {
                val (label, channel) = padKeys[i]
                val btn = TextView(activity).apply {
                    text = label
                    textSize = 13.5f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(colOnPrimaryContainer)
                    background = pillBg(colPrimaryContainer, 14, colPrimary, 1)
                    setPadding(dp(8), dp(14), dp(8), dp(14))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (i < padKeys.lastIndex) marginEnd = dp(8)
                    }
                    setOnClickListener {
                        previewChannel(KeyboardPrefs.SOUND_MODE_SYNTH, channel)
                    }
                }
                padRow.addView(btn)
            }
            padBody.addView(padRow)
            col.addView(padCard)

            // Card 2: Starter Acoustic Presets
            val (presetCard, presetBody) = createSectionCard(
                title = "Starter Presets",
                subtitle = "Load a tuned acoustic baseline, then fine-tune below"
            )
            val (profSegView, profSegs) = createSegmentedControl(arrayOf("Soft", "Thock", "Pop")) { idx ->
                applyStarterPreset(idx)
            }
            presetSegments = profSegs
            profSegView.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            presetBody.addView(profSegView)
            col.addView(presetCard)

            // Card 3: Programmable PCM Synth Parameters
            val (synthCard, synthBody) = createSectionCard(
                title = "PCM Synthesizer Parameters",
                subtitle = "Zero audio files required • Generated in-memory on demand"
            )

            val (pitchView, pChip, pSlider) = createSliderBlock(
                label = "Fundamental pitch",
                from = KeyboardPrefs.MIN_SOUND_PITCH_HZ.toFloat(),
                to = KeyboardPrefs.MAX_SOUND_PITCH_HZ.toFloat(),
                step = 10f,
                formatter = { "${it.roundToInt()} Hz" }
            ) { v ->
                if (!isSyncing) {
                    remotePrefs.soundPitchHz = v.roundToInt()
                }
            }
            pitchChip = pChip
            pitchSlider = pSlider
            pSlider.addOnSliderTouchListener(onSliderReleasePreview(ThemeAssetStore.SOUND_NORMAL))
            synthBody.addView(pitchView)

            val (decayView, dChip, dSlider) = createSliderBlock(
                label = "Envelope decay",
                from = KeyboardPrefs.MIN_SOUND_DECAY_MS.toFloat(),
                to = KeyboardPrefs.MAX_SOUND_DECAY_MS.toFloat(),
                step = 1f,
                formatter = { "${it.roundToInt()} ms" }
            ) { v ->
                if (!isSyncing) {
                    remotePrefs.soundDecayMs = v.roundToInt()
                }
            }
            decayChip = dChip
            decaySlider = dSlider
            dSlider.addOnSliderTouchListener(onSliderReleasePreview(ThemeAssetStore.SOUND_NORMAL))
            synthBody.addView(decayView)

            val (clickView, cChip, cSlider) = createSliderBlock(
                label = "Mechanical click noise",
                from = 0f,
                to = 100f,
                step = 5f,
                formatter = { "${it.roundToInt()}%" }
            ) { v ->
                if (!isSyncing) {
                    remotePrefs.soundClickNoise = v.roundToInt()
                }
            }
            clickNoiseChip = cChip
            clickNoiseSlider = cSlider
            cSlider.addOnSliderTouchListener(onSliderReleasePreview(ThemeAssetStore.SOUND_NORMAL))
            synthBody.addView(clickView)

            val (varView, vChip, vSlider) = createSliderBlock(
                label = "Per-key pitch variance",
                from = 0f,
                to = 15f,
                step = 1f,
                formatter = { "${it.roundToInt()}%" }
            ) { v ->
                if (!isSyncing) {
                    remotePrefs.soundPitchVariance = v.roundToInt()
                }
            }
            varianceChip = vChip
            varianceSlider = vSlider
            vSlider.addOnSliderTouchListener(onSliderReleasePreview(ThemeAssetStore.SOUND_NORMAL))
            synthBody.addView(varView)

            // Distinct Space/Enter tone switch
            val modRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(2))
            }
            val modTextCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(10)
                }
            }
            modTextCol.addView(TextView(activity).apply {
                text = "Distinct Space & Enter tone"
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurface)
            })
            modTextCol.addView(TextView(activity).apply {
                text = "Deeper resonant Spacebar and crisper Enter/Backspace"
                textSize = 12f
                setTextColor(colOnSurfaceVariant)
            })
            switchModifierOffset = MaterialSwitch(activity).apply {
                setOnCheckedChangeListener { _, isChecked ->
                    if (!isSyncing) {
                        remotePrefs.soundModifierOffset = isChecked
                        previewChannel(KeyboardPrefs.SOUND_MODE_SYNTH, ThemeAssetStore.SOUND_SPACE)
                    }
                }
            }
            modRow.addView(modTextCol)
            modRow.addView(switchModifierOffset)
            synthBody.addView(modRow)

            col.addView(synthCard)
            scroll.addView(col)
            return scroll
        }

        private fun buildCustomAudioTab(): View {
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

            col.addView(TextView(activity).apply {
                text = "Import short .wav, .ogg, or .mp3 clips (max 192 KB per channel). Unassigned channels fall back smoothly to the synthesizer."
                textSize = 12.5f
                setTextColor(colOnSurfaceVariant)
                setPadding(dp(4), dp(2), dp(4), dp(10))
            })

            val channels = listOf(
                Triple("Normal Key", "Standard letters, numbers & punctuation", ThemeAssetStore.SOUND_NORMAL),
                Triple("Spacebar", "Wide stabilizer spacebar thock", ThemeAssetStore.SOUND_SPACE),
                Triple("Backspace", "Delete key feedback", ThemeAssetStore.SOUND_BACKSPACE),
                Triple("Enter", "Return / action key confirmation", ThemeAssetStore.SOUND_ENTER)
            )

            for ((title, subtitle, channel) in channels) {
                val (card, body) = createSectionCard(title, subtitle)

                val statusChip = TextView(activity).apply {
                    textSize = 11.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(8) }
                }
                channelStatusViews[channel] = statusChip
                body.addView(statusChip)

                val actionsRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10) }
                }

                val btnImport = TextView(activity).apply {
                    text = "Import (.wav/.ogg/.mp3)"
                    textSize = 12.5f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(colOnPrimaryContainer)
                    background = pillBg(colPrimaryContainer, 12)
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(8)
                    }
                    setOnClickListener {
                        onPickAudio { uri ->
                            val ok = ThemeAssetStore.saveCustomSoundFromUri(activity, uri, channel)
                            if (ok) {
                                remotePrefs.soundMode = KeyboardPrefs.SOUND_MODE_CUSTOM
                                remotePrefs.bumpSoundAssetsRevision()
                                refreshCustomChannelUi()
                                onUpdated()
                                Toast.makeText(activity, "Imported $title sound", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(activity, "Failed to import (max 192 KB audio file)", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                val btnTest = TextView(activity).apply {
                    text = "Test"
                    textSize = 12.5f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(colOnSecondaryContainer)
                    background = pillBg(colSecondaryContainer, 12)
                    setPadding(dp(14), dp(9), dp(14), dp(9))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(8) }
                    setOnClickListener {
                        previewChannel(KeyboardPrefs.SOUND_MODE_CUSTOM, channel)
                    }
                }

                val btnClear = TextView(activity).apply {
                    text = "Clear"
                    textSize = 12.5f
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(colOnSurfaceVariant)
                    background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    setOnClickListener {
                        ThemeAssetStore.deleteCustomSound(activity, channel)
                        remotePrefs.bumpSoundAssetsRevision()
                        refreshCustomChannelUi()
                        onUpdated()
                        Toast.makeText(activity, "Cleared $title custom sound", Toast.LENGTH_SHORT).show()
                    }
                }
                channelClearButtons[channel] = btnClear

                actionsRow.addView(btnImport)
                actionsRow.addView(btnTest)
                actionsRow.addView(btnClear)
                body.addView(actionsRow)
                col.addView(card)
            }

            scroll.addView(col)
            return scroll
        }

        private fun applyStarterPreset(idx: Int) {
            val profile = when (idx) {
                1 -> KeyboardPrefs.SOUND_PROFILE_THOCK
                2 -> KeyboardPrefs.SOUND_PROFILE_POP
                else -> KeyboardPrefs.SOUND_PROFILE_SOFT
            }
            remotePrefs.soundProfile = profile
            when (profile) {
                KeyboardPrefs.SOUND_PROFILE_THOCK -> {
                    remotePrefs.soundPitchHz = 210
                    remotePrefs.soundDecayMs = 30
                    remotePrefs.soundClickNoise = 55
                    remotePrefs.soundPitchVariance = 5
                }
                KeyboardPrefs.SOUND_PROFILE_POP -> {
                    remotePrefs.soundPitchHz = 620
                    remotePrefs.soundDecayMs = 16
                    remotePrefs.soundClickNoise = 15
                    remotePrefs.soundPitchVariance = 8
                }
                else -> {
                    remotePrefs.soundPitchHz = KeyboardPrefs.DEFAULT_SOUND_PITCH_HZ
                    remotePrefs.soundDecayMs = KeyboardPrefs.DEFAULT_SOUND_DECAY_MS
                    remotePrefs.soundClickNoise = 25
                    remotePrefs.soundPitchVariance = 6
                }
            }
            syncFromPrefs()
            previewChannel(KeyboardPrefs.SOUND_MODE_SYNTH, ThemeAssetStore.SOUND_NORMAL)
        }

        private fun previewChannel(mode: Int, channel: String) {
            previewPlayer.previewCustomSynth(
                context = activity,
                mode = mode,
                profile = remotePrefs.soundProfile,
                volume = remotePrefs.soundVolume,
                pitchHz = remotePrefs.soundPitchHz,
                decayMs = remotePrefs.soundDecayMs,
                clickNoise = remotePrefs.soundClickNoise,
                pitchVariance = remotePrefs.soundPitchVariance,
                modifierOffset = remotePrefs.soundModifierOffset,
                channel = channel
            )
        }

        @SuppressLint("RestrictedApi")
        private fun onSliderReleasePreview(channel: String): Slider.OnSliderTouchListener {
            return object : Slider.OnSliderTouchListener {
                override fun onStartTrackingTouch(slider: Slider) = Unit
                override fun onStopTrackingTouch(slider: Slider) {
                    if (!isSyncing) {
                        previewChannel(KeyboardPrefs.SOUND_MODE_SYNTH, channel)
                    }
                }
            }
        }

        private fun syncFromPrefs() {
            isSyncing = true
            try {
                val modeIdx = if (remotePrefs.soundMode == KeyboardPrefs.SOUND_MODE_CUSTOM) 1 else 0
                selectModeTab(modeIdx)

                val profIdx = when (remotePrefs.soundProfile) {
                    KeyboardPrefs.SOUND_PROFILE_THOCK -> 1
                    KeyboardPrefs.SOUND_PROFILE_POP -> 2
                    else -> 0
                }
                updateSegmentedControl(presetSegments, profIdx)

                val pitch = remotePrefs.soundPitchHz
                    .coerceIn(KeyboardPrefs.MIN_SOUND_PITCH_HZ, KeyboardPrefs.MAX_SOUND_PITCH_HZ)
                    .let { (it / 10) * 10 }
                pitchSlider.value = pitch.toFloat()
                pitchChip.text = "$pitch Hz"

                val decay = remotePrefs.soundDecayMs
                    .coerceIn(KeyboardPrefs.MIN_SOUND_DECAY_MS, KeyboardPrefs.MAX_SOUND_DECAY_MS)
                decaySlider.value = decay.toFloat()
                decayChip.text = "$decay ms"

                val click = remotePrefs.soundClickNoise.coerceIn(0, 100).let { (it / 5) * 5 }
                clickNoiseSlider.value = click.toFloat()
                clickNoiseChip.text = "${click}%"

                val variance = remotePrefs.soundPitchVariance.coerceIn(0, 15)
                varianceSlider.value = variance.toFloat()
                varianceChip.text = "${variance}%"

                switchModifierOffset.isChecked = remotePrefs.soundModifierOffset

                refreshCustomChannelUi()
            } finally {
                isSyncing = false
            }
        }

        private fun refreshCustomChannelUi() {
            for ((channel, statusView) in channelStatusViews) {
                val hasFile = ThemeAssetStore.hasCustomSound(activity, channel)
                if (hasFile) {
                    statusView.text = "Custom file loaded"
                    statusView.setTextColor(colOkText)
                    statusView.background = pillBg(colOkBg, 100)
                } else {
                    statusView.text = "Synth fallback"
                    statusView.setTextColor(colOnSurfaceVariant)
                    statusView.background = pillBg(colSurfaceContainer, 100, colOutlineVariant)
                }
                val clearBtn = channelClearButtons[channel]
                clearBtn?.isEnabled = hasFile
                clearBtn?.alpha = if (hasFile) 1f else 0.4f
            }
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
                    setPadding(0, dp(2), 0, 0)
                })
            }
            card.addView(body)
            return card to body
        }

        private fun createSegmentedControl(
            labels: Array<String>,
            onSelected: (Int) -> Unit
        ): Pair<LinearLayout, Array<TextView>> {
            val container = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                background = pillBg(colSurfaceContainer, 100, colOutlineVariant)
                setPadding(dp(3), dp(3), dp(3), dp(3))
            }
            val views = Array(labels.size) { idx ->
                TextView(activity).apply {
                    text = labels[idx]
                    textSize = 13f
                    maxLines = 1
                    gravity = Gravity.CENTER
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { onSelected(idx) }
                }
            }
            for (v in views) container.addView(v)
            return container to views
        }

        private fun updateSegmentedControl(segments: Array<TextView>, selectedIdx: Int) {
            for (i in segments.indices) {
                val tv = segments[i]
                if (i == selectedIdx) {
                    tv.background = pillBg(colSecondaryContainer, 100)
                    tv.setTextColor(colOnSecondaryContainer)
                } else {
                    tv.background = null
                    tv.setTextColor(colOnSurfaceVariant)
                }
            }
        }

        private fun createSliderBlock(
            label: String,
            from: Float,
            to: Float,
            step: Float,
            formatter: (Float) -> String,
            onChanged: (Float) -> Unit
        ): Triple<LinearLayout, TextView, Slider> {
            val wrap = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(10), 0, 0)
            }
            val header = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            header.addView(TextView(activity).apply {
                text = label
                textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurface)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            val chip = TextView(activity).apply {
                text = formatter(from)
                textSize = 12f
                typeface = Typeface.MONOSPACE
                setTextColor(colOnPrimaryContainer)
                background = pillBg(colPrimaryContainer, 100)
                setPadding(dp(10), dp(3), dp(10), dp(3))
            }
            header.addView(chip)
            wrap.addView(header)

            val slider = Slider(activity).apply {
                valueFrom = from
                valueTo = to
                stepSize = step
                value = from
                addOnChangeListener { _, newValue, fromUser ->
                    chip.text = formatter(newValue)
                    if (fromUser) {
                        onChanged(newValue)
                    }
                }
            }
            wrap.addView(slider)
            return Triple(wrap, chip, slider)
        }
    }
}
