package com.truelight.ime.settings

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.NestedScrollView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.truelight.ime.R
import com.truelight.ime.config.KeyboardPrefs
import com.truelight.ime.config.KeymapCodec
import com.truelight.ime.config.PrefsProvider
import com.truelight.ime.config.RemotePrefsClient
import com.truelight.ime.config.SnippetManager
import com.truelight.ime.lang.LanguageRegistry
import com.truelight.ime.ui.KeypressSoundPlayer
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Material Design 3 Settings & Live IME Telemetry App running in isolated `android:process=":settings"`.
 *
 * Architecture guarantees:
 *  - Material 3 / AndroidX loads ONLY in `:settings` (adds 0 MB to the pure-Canvas `TrueLightIME` process).
 *  - All reads, writes, and live IME process RAM stats bridge atomically through [RemotePrefsClient]
 *    and [PrefsProvider] in the main IME process.
 *  - Zero INTERNET permission — 100% offline and private.
 */
class SettingsActivity : AppCompatActivity() {

    companion object {
        private const val REQ_IMPORT_DICT = 1001
        private const val REQ_IMPORT_PACK = 1002
        private const val REQ_PERM_SCREENSHOTS = 1003
        private const val RAM_REFRESH_INTERVAL_MS = 2500L
        private const val RAM_DEBOUNCE_MS = 250L
        private const val RAM_LIGHT_THRESHOLD_MB = 30f
        private const val RAM_NORMAL_THRESHOLD_MB = 60f
    }

    private lateinit var remotePrefs: RemotePrefsClient
    private var pendingImportDictKey: String = "en"
    private var isSyncingUi = false
    private var activeTabIndex = 0
    private var pendingUriCallback: ((Uri) -> Unit)? = null
    private val openDocumentLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val cb = pendingUriCallback
        pendingUriCallback = null
        if (uri != null && cb != null) {
            cb(uri)
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ramRefreshRunnable = object : Runnable {
        override fun run() {
            refreshRamMonitor()
            mainHandler.postDelayed(this, RAM_REFRESH_INTERVAL_MS)
        }
    }
    private val debouncedRamRefreshRunnable = Runnable {
        refreshRamMonitor()
    }

    private val prefsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            remotePrefs.invalidateCache()
            syncUiFromPrefs()
            refreshRamMonitor()
            mainHandler.removeCallbacks(debouncedRamRefreshRunnable)
            mainHandler.postDelayed(debouncedRamRefreshRunnable, RAM_DEBOUNCE_MS)
        }
    }

    // Tab views & top bar
    private lateinit var tabPages: Array<View>
    private lateinit var bottomNav: BottomNavigationView
    private lateinit var topRamPill: TextView

    // Home Tab live memory & setup views
    private lateinit var ramHeadlineView: TextView
    private lateinit var ramStatusChip: TextView
    private lateinit var ramHealthChip: TextView
    private lateinit var ramFeatureSummaryView: TextView
    private lateinit var ramDetailsToggleView: TextView
    private lateinit var ramDetailsTextView: TextView
    private var isRamDetailsExpanded = false

    private lateinit var statusEnabledChip: TextView
    private lateinit var statusDefaultChip: TextView

    // Typing Tab views
    private lateinit var languagesContainer: LinearLayout
    private lateinit var viOptionsPanel: LinearLayout
    private lateinit var viToneValueView: TextView
    private lateinit var switchViAutoRestore: MaterialSwitch
    private lateinit var switchSuggestions: MaterialSwitch
    private lateinit var switchAutoCorrect: MaterialSwitch
    private lateinit var switchAutoCaps: MaterialSwitch
    private lateinit var switchDoubleSpace: MaterialSwitch
    private lateinit var switchSmartPunct: MaterialSwitch
    private lateinit var switchBackspaceRecompose: MaterialSwitch
    private lateinit var switchDynamicHitbox: MaterialSwitch
    private lateinit var switchClipboard: MaterialSwitch
    private lateinit var clipAutoClearContainer: LinearLayout
    private lateinit var clipAutoClearSegments: Array<TextView>
    private lateinit var switchScreenshotClipboard: MaterialSwitch
    private lateinit var enterLongPressSegments: Array<TextView>
    private lateinit var longPressDelayChip: TextView
    private lateinit var longPressDelaySlider: Slider
    private lateinit var switchLongPress: MaterialSwitch
    private lateinit var switchSpaceGlide: MaterialSwitch
    private lateinit var switchSpaceLongPressLang: MaterialSwitch
    private lateinit var switchSwipeDeleteWord: MaterialSwitch
    private lateinit var switchSnippetsEnabled: MaterialSwitch
    private lateinit var snippetsCountChip: TextView
    private lateinit var switchKeymapEnabled: MaterialSwitch
    private lateinit var keymapSummaryChip: TextView
    private lateinit var switchFlickEnabled: MaterialSwitch
    private lateinit var flickThresholdChip: TextView
    private lateinit var flickThresholdSlider: Slider
    private lateinit var spaceSwipeSegments: Array<TextView>
    private lateinit var swipeUpSegments: Array<TextView>
    private lateinit var swipeDownSegments: Array<TextView>
    private lateinit var cursorSensitivityChip: TextView
    private lateinit var cursorSensitivitySlider: Slider

    // Style Tab views
    private lateinit var themePresetCards: Array<MaterialCardView>
    private lateinit var themePresetTitles: Array<TextView>
    private lateinit var themePresetSubtitles: Array<TextView>
    private lateinit var switchCustomCss: MaterialSwitch
    private lateinit var cssStatusChip: TextView
    private lateinit var emojiModeSegments: Array<TextView>
    private lateinit var oneHandedSegments: Array<TextView>
    private lateinit var switchKeyPopup: MaterialSwitch
    private lateinit var switchKeypressAnim: MaterialSwitch
    private lateinit var animOptionsContainer: LinearLayout
    private lateinit var animPresetSegments: Array<TextView>
    private lateinit var animCustomChip: TextView
    private lateinit var animCustomizeToggleView: TextView
    private lateinit var animCustomContainer: LinearLayout
    private var isAnimCustomExpanded = false
    private lateinit var animDurationChip: TextView
    private lateinit var animDurationSlider: Slider
    private lateinit var animDepthChip: TextView
    private lateinit var animDepthSlider: Slider
    private lateinit var animBounceChip: TextView
    private lateinit var animBounceSlider: Slider
    private lateinit var switchAnimRipple: MaterialSwitch
    private lateinit var switchAnimPopupFade: MaterialSwitch
    private lateinit var switchAnimPanelTransition: MaterialSwitch
    private lateinit var switchTopUtilityBar: MaterialSwitch
    private lateinit var switchNumberRow: MaterialSwitch
    private lateinit var individualKeysSummaryChip: TextView
    private lateinit var individualKeysContainer: LinearLayout
    private var isIndividualKeysExpanded = false
    private lateinit var switchSettingsKey: MaterialSwitch
    private lateinit var switchSubLabels: MaterialSwitch
    private lateinit var switchCommaKey: MaterialSwitch
    private lateinit var switchPeriodKey: MaterialSwitch
    private lateinit var heightValueChip: TextView
    private lateinit var heightSlider: Slider
    private lateinit var switchHaptic: MaterialSwitch
    private lateinit var hapticStrengthContainer: LinearLayout
    private lateinit var hapticStrengthSegments: Array<TextView>
    private lateinit var switchHapticOnRelease: MaterialSwitch
    private lateinit var hapticDurationChip: TextView
    private lateinit var hapticDurationSlider: Slider
    private lateinit var switchSound: MaterialSwitch
    private lateinit var soundOptionsContainer: LinearLayout
    private lateinit var soundProfileSegments: Array<TextView>
    private lateinit var soundVolumeChip: TextView
    private lateinit var soundVolumeSlider: Slider
    private var previewSoundPlayer: KeypressSoundPlayer? = null

    // About Tab views
    private lateinit var switchAggressiveStandbyTrim: MaterialSwitch

    // Resolved Material 3 dynamic color tokens
    private var isNightMode = false
    private var colSurface = 0
    private var colSurfaceLow = 0
    private var colSurfaceContainer = 0
    private var colSurfaceHigh = 0
    private var colOnSurface = 0
    private var colOnSurfaceVariant = 0
    private var colPrimary = 0
    private var colOnPrimary = 0
    private var colPrimaryContainer = 0
    private var colOnPrimaryContainer = 0
    private var colSecondaryContainer = 0
    private var colOnSecondaryContainer = 0
    private var colOutlineVariant = 0
    private var colError = 0
    private var colOkBg = 0
    private var colOkText = 0
    private var colWarnBg = 0
    private var colWarnText = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DynamicColors.applyToActivityIfAvailable(this)

        remotePrefs = RemotePrefsClient(this)
        resolveMaterialColors()
        setContentView(buildRootLayout())
        applySystemBarsAppearance()
        selectTab(0)
    }

    override fun onResume() {
        super.onResume()
        try {
            contentResolver.registerContentObserver(PrefsProvider.CONTENT_URI, true, prefsObserver)
        } catch (_: Exception) {
            // Safe fallback if observer registration fails
        }
        remotePrefs.invalidateCache()
        refreshSetupStatus()
        syncUiFromPrefs()
        refreshRamMonitor()
        mainHandler.removeCallbacks(ramRefreshRunnable)
        mainHandler.postDelayed(ramRefreshRunnable, RAM_REFRESH_INTERVAL_MS)
    }

    override fun onPause() {
        super.onPause()
        try {
            contentResolver.unregisterContentObserver(prefsObserver)
        } catch (_: Exception) {
            // Ignore
        }
        mainHandler.removeCallbacks(ramRefreshRunnable)
        mainHandler.removeCallbacks(debouncedRamRefreshRunnable)
    }

    override fun onDestroy() {
        previewSoundPlayer?.release()
        previewSoundPlayer = null
        super.onDestroy()
    }

    private fun getOrCreatePreviewSoundPlayer(): KeypressSoundPlayer {
        return previewSoundPlayer ?: KeypressSoundPlayer(this).also {
            previewSoundPlayer = it
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        when (requestCode) {
            REQ_IMPORT_DICT -> importDictionaryFromUri(uri, pendingImportDictKey)
            REQ_IMPORT_PACK -> importLanguagePackFromUri(uri)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERM_SCREENSHOTS) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            remotePrefs.screenshotClipboardEnabled = granted
            isSyncingUi = true
            try {
                switchScreenshotClipboard.isChecked = granted
            } finally {
                isSyncingUi = false
            }
            val msg = if (granted) {
                "Screenshot clipboard enabled"
            } else {
                "Permission required to detect screenshots"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun requiredScreenshotPermission(): String? {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> Manifest.permission.READ_MEDIA_IMAGES
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> Manifest.permission.READ_EXTERNAL_STORAGE
            else -> null
        }
    }

    private fun hasScreenshotPermission(): Boolean {
        val perm = requiredScreenshotPermission() ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun getAppVersionName(): String {
        return try {
            @Suppress("DEPRECATION")
            val info = packageManager.getPackageInfo(packageName, 0)
            info.versionName ?: "1.7.0"
        } catch (_: Exception) {
            "1.7.0"
        }
    }

    private fun resolveMaterialColors() {
        isNightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val fallbackSurface = if (isNightMode) 0xFF111318.toInt() else 0xFFF8F9FC.toInt()
        val fallbackLow = if (isNightMode) 0xFF191C22.toInt() else 0xFFFFFFFF.toInt()
        val fallbackContainer = if (isNightMode) 0xFF1F2229.toInt() else 0xFFF0F3F8.toInt()
        val fallbackHigh = if (isNightMode) 0xFF2A2E37.toInt() else 0xFFE5EAF2.toInt()
        val fallbackOnSurface = if (isNightMode) 0xFFE4E7EE.toInt() else 0xFF191C20.toInt()
        val fallbackOnVariant = if (isNightMode) 0xFFC2C7D0.toInt() else 0xFF44474F.toInt()
        val fallbackPrimary = if (isNightMode) 0xFFA8C7FA.toInt() else 0xFF1A66E8.toInt()
        val fallbackOnPrimary = if (isNightMode) 0xFF062E6F.toInt() else 0xFFFFFFFF.toInt()
        val fallbackPrimaryCont = if (isNightMode) 0xFF0842A0.toInt() else 0xFFD8E6FF.toInt()
        val fallbackOnPrimaryCont = if (isNightMode) 0xFFD3E3FD.toInt() else 0xFF041E49.toInt()
        val fallbackSecCont = if (isNightMode) 0xFF334055.toInt() else 0xFFE0E8F6.toInt()
        val fallbackOnSecCont = if (isNightMode) 0xFFD8E4F8.toInt() else 0xFF15253B.toInt()
        val fallbackOutline = if (isNightMode) 0xFF3A3F4A.toInt() else 0xFFD3D8E0.toInt()
        val fallbackError = if (isNightMode) 0xFFF2B8B5.toInt() else 0xFFB3261E.toInt()

        colSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, fallbackSurface)
        colSurfaceLow = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerLow, fallbackLow)
        colSurfaceContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainer, fallbackContainer)
        colSurfaceHigh = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHigh, fallbackHigh)
        colOnSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, fallbackOnSurface)
        colOnSurfaceVariant = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant, fallbackOnVariant)
        colPrimary = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary, fallbackPrimary)
        colOnPrimary = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimary, fallbackOnPrimary)
        colPrimaryContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryContainer, fallbackPrimaryCont)
        colOnPrimaryContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimaryContainer, fallbackOnPrimaryCont)
        colSecondaryContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSecondaryContainer, fallbackSecCont)
        colOnSecondaryContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSecondaryContainer, fallbackOnSecCont)
        colOutlineVariant = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant, fallbackOutline)
        colError = MaterialColors.getColor(this, com.google.android.material.R.attr.colorError, fallbackError)

        if (isNightMode) {
            colOkBg = 0xFF1A3A2A.toInt()
            colOkText = 0xFF81C784.toInt()
            colWarnBg = 0xFF3E2C14.toInt()
            colWarnText = 0xFFFFB74D.toInt()
        } else {
            colOkBg = 0xFFE3F5E9.toInt()
            colOkText = 0xFF137333.toInt()
            colWarnBg = 0xFFFEF2DF.toInt()
            colWarnText = 0xFFB06000.toInt()
        }
    }

    private fun applySystemBarsAppearance() {
        window.statusBarColor = colSurface
        window.navigationBarColor = colSurfaceContainer
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (isNightMode) 0 else mask, mask)
        } else {
            @Suppress("DEPRECATION")
            var flags = 0
            if (!isNightMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                @Suppress("DEPRECATION")
                flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            }
            if (!isNightMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                @Suppress("DEPRECATION")
                flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = flags
        }
    }

    private fun pillBg(bgColor: Int, radiusDp: Int = 100, strokeColor: Int = Color.TRANSPARENT): GradientDrawable {
        return GradientDrawable().apply {
            setColor(bgColor)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeColor != Color.TRANSPARENT) {
                setStroke(dp(1), strokeColor)
            }
        }
    }

    // --- ROOT SHELL: M3 TOP BAR + 4 TAB PAGES + M3 BOTTOM NAVIGATION ---

    private fun buildRootLayout(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colSurface)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        root.addView(buildTopHeader())

        // Hairline separator below header
        root.addView(View(this).apply {
            setBackgroundColor(colOutlineVariant)
            alpha = 0.45f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        })

        val contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val homePage = wrapInScroll(buildHomeTab())
        val typingPage = wrapInScroll(buildTypingTab())
        val stylePage = wrapInScroll(buildStyleTab())
        val aboutPage = wrapInScroll(buildAboutTab())
        tabPages = arrayOf(homePage, typingPage, stylePage, aboutPage)
        for (page in tabPages) {
            contentFrame.addView(page)
        }
        root.addView(contentFrame)

        bottomNav = BottomNavigationView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            inflateMenu(R.menu.settings_bottom_nav)
            labelVisibilityMode = NavigationBarView.LABEL_VISIBILITY_LABELED
            setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_home -> selectTab(0)
                    R.id.nav_typing -> selectTab(1)
                    R.id.nav_style -> selectTab(2)
                    R.id.nav_about -> selectTab(3)
                    else -> false
                }
            }
        }
        root.addView(bottomNav)

        return root
    }

    private fun selectTab(index: Int): Boolean {
        activeTabIndex = index.coerceIn(0, tabPages.lastIndex)
        for (i in tabPages.indices) {
            tabPages[i].visibility = if (i == activeTabIndex) View.VISIBLE else View.GONE
        }
        if (activeTabIndex == 0) {
            refreshSetupStatus()
            refreshRamMonitor()
        }
        return true
    }

    private fun buildTopHeader(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(colSurface)
            setPadding(dp(16), dp(12), dp(14), dp(12))
        }

        bar.addView(TextView(this).apply {
            text = "True Light"
            textSize = 20f
            maxLines = 1
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = -0.015f
            setTextColor(colOnSurface)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        })

        topRamPill = createChip("○ -- MB • Standby", colSurfaceContainer, colOnSurfaceVariant, colOutlineVariant).apply {
            maxLines = 1
            setPadding(dp(9), dp(4), dp(9), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(6)
            }
        }
        bar.addView(topRamPill)

        bar.addView(createChip("v${getAppVersionName()}", colPrimaryContainer, colOnPrimaryContainer).apply {
            maxLines = 1
            setPadding(dp(9), dp(4), dp(9), dp(4))
            setOnClickListener {
                ChangelogSheet.show(this@SettingsActivity, getAppVersionName())
            }
        })

        return bar
    }

    private fun wrapInScroll(content: View): NestedScrollView {
        return NestedScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            addView(content)
        }
    }

    private fun createTabColumn(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(28))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    // --- MATERIAL 3 UI HELPERS ---

    private fun createChip(
        label: String,
        bgColor: Int,
        textColor: Int,
        strokeColor: Int = Color.TRANSPARENT
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(textColor)
            background = pillBg(bgColor, 100, strokeColor)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
    }

    private fun createResetTextButton(section: String, label: String): MaterialButton {
        return MaterialButton(this, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            text = "Reset"
            isAllCaps = false
            textSize = 12.5f
            setTextColor(colPrimary)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener {
                remotePrefs.resetSection(section)
                syncUiFromPrefs()
                refreshRamMonitor()
                Toast.makeText(this@SettingsActivity, "$label reset to defaults", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun createCard(
        title: String,
        subtitle: String? = null,
        resetSection: String? = null,
        resetLabel: String = title
    ): Pair<MaterialCardView, LinearLayout> {
        val card = MaterialCardView(this).apply {
            radius = dp(20).toFloat()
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
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(18))
        }
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(TextView(this).apply {
            text = title
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(colOnSurface)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (resetSection != null) {
            headerRow.addView(createResetTextButton(resetSection, resetLabel))
        }
        body.addView(headerRow)
        if (subtitle != null) {
            body.addView(TextView(this).apply {
                text = subtitle
                textSize = 12.5f
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(3), 0, dp(12))
            })
        } else {
            body.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(1, dp(10))
            })
        }
        card.addView(body)
        return card to body
    }

    private fun createFilledButton(label: String, onClick: () -> Unit): MaterialButton {
        return MaterialButton(this).apply {
            text = label
            isAllCaps = false
            cornerRadius = dp(14)
            setOnClickListener { onClick() }
        }
    }

    private fun createTonalButton(label: String, onClick: () -> Unit): MaterialButton {
        return MaterialButton(this).apply {
            text = label
            isAllCaps = false
            cornerRadius = dp(14)
            backgroundTintList = ColorStateList.valueOf(colSecondaryContainer)
            setTextColor(colOnSecondaryContainer)
            elevation = 0f
            stateListAnimator = null
            setOnClickListener { onClick() }
        }
    }

    private fun createOutlinedButton(label: String, onClick: () -> Unit): MaterialButton {
        return MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = label
            isAllCaps = false
            cornerRadius = dp(14)
            setOnClickListener { onClick() }
        }
    }

    private fun createDivider(): View {
        return View(this).apply {
            setBackgroundColor(colOutlineVariant)
            alpha = 0.55f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply {
                topMargin = dp(10)
                bottomMargin = dp(10)
            }
        }
    }

    private fun createSwitchRow(
        title: String,
        subtitle: String? = null,
        checked: Boolean,
        onToggle: (Boolean) -> Unit
    ): Pair<LinearLayout, MaterialSwitch> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(2), 0, dp(2))
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(12)
            }
        }
        textCol.addView(TextView(this).apply {
            text = title
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
        })
        if (!subtitle.isNullOrEmpty()) {
            textCol.addView(TextView(this).apply {
                text = subtitle
                textSize = 12.5f
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(2), 0, 0)
            })
        }
        val sw = MaterialSwitch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, isChecked ->
                if (!isSyncingUi) {
                    onToggle(isChecked)
                }
            }
        }
        row.setOnClickListener {
            if (sw.isEnabled) sw.toggle()
        }
        row.addView(textCol)
        row.addView(sw)
        return row to sw
    }

    private fun createSegmentedControl(
        labels: Array<String>,
        onSelected: (Int) -> Unit
    ): Pair<LinearLayout, Array<TextView>> {
        val segContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = pillBg(colSurfaceContainer, 14, colOutlineVariant)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val segments = Array(labels.size) { idx ->
            TextView(this).apply {
                text = labels[idx]
                textSize = 12.5f
                maxLines = 1
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(9), dp(4), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (isEnabled && !isSyncingUi) {
                        onSelected(idx)
                    }
                }
            }.also { segContainer.addView(it) }
        }
        return segContainer to segments
    }

    private fun updateSegmentedControl(
        segments: Array<TextView>,
        selectedIndex: Int,
        enabled: Boolean = true
    ) {
        for (i in segments.indices) {
            val tv = segments[i]
            tv.isEnabled = enabled
            val selected = (selectedIndex in segments.indices && i == selectedIndex)
            if (selected) {
                tv.background = pillBg(colPrimaryContainer, 10)
                tv.setTextColor(colOnPrimaryContainer)
                tv.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            } else {
                tv.background = null
                tv.setTextColor(colOnSurfaceVariant)
                tv.typeface = Typeface.DEFAULT
            }
        }
    }

    private fun createThemeSwatches(bgColor: Int, keyColor: Int, accentColor: Int): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val colors = intArrayOf(bgColor, keyColor, accentColor)
        for (i in colors.indices) {
            row.addView(View(this).apply {
                background = pillBg(colors[i], 100, colOutlineVariant)
                layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                    if (i < colors.lastIndex) marginEnd = dp(4)
                }
            })
        }
        return row
    }

    // =========================================================================
    // TAB 1 — HOME (KEYBOARD MEMORY + SETUP & TEST)
    // =========================================================================

    private fun buildHomeTab(): View {
        val col = createTabColumn()
        col.addView(buildRamTelemetryCard())
        col.addView(buildSetupAndSandboxCard())
        return col
    }

    private fun buildRamTelemetryCard(): View {
        val (card, body) = createCard(title = "Keyboard Memory")

        // Headline RAM + Active/Standby chip + Light/Normal health badge
        val headlineRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }
        ramHeadlineView = TextView(this).apply {
            text = "--.- MB"
            textSize = 32f
            typeface = Typeface.MONOSPACE
            setTextColor(colPrimary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(10)
            }
        }
        ramStatusChip = createChip("Standby", colSurfaceContainer, colOnSurfaceVariant, colOutlineVariant).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(6)
            }
        }
        ramHealthChip = createChip("Light", colOkBg, colOkText).apply {
            visibility = View.GONE
        }
        headlineRow.addView(ramHeadlineView)
        headlineRow.addView(ramStatusChip)
        headlineRow.addView(ramHealthChip)
        body.addView(headlineRow)

        // Subtle hairline divider between reading and feature summary
        body.addView(View(this).apply {
            setBackgroundColor(colOutlineVariant)
            alpha = 0.35f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
                bottomMargin = dp(10)
            }
        })

        // Compact 1-line feature summary + collapsed-by-default "Details ▾" toggle
        val footerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2)
            }
        }
        ramFeatureSummaryView = TextView(this).apply {
            text = "Suggestions: On  •  Clipboard: On"
            textSize = 12.5f
            setTextColor(colOnSurfaceVariant)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        ramDetailsToggleView = TextView(this).apply {
            text = "Details ▾"
            textSize = 12.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colPrimary)
            setPadding(dp(6), dp(4), dp(2), dp(4))
            setOnClickListener {
                isRamDetailsExpanded = !isRamDetailsExpanded
                ramDetailsTextView.visibility = if (isRamDetailsExpanded) View.VISIBLE else View.GONE
                text = if (isRamDetailsExpanded) "Details ▴" else "Details ▾"
            }
        }
        footerRow.addView(ramFeatureSummaryView)
        footerRow.addView(ramDetailsToggleView)
        body.addView(footerRow)

        // Collapsible single monospace technical line (collapsed by default)
        ramDetailsTextView = TextView(this).apply {
            text = "PSS -- MB • Heap -- MB • Native -- MB • PID --"
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(colOnSurfaceVariant)
            visibility = View.GONE
            setPadding(0, dp(6), 0, 0)
        }
        body.addView(ramDetailsTextView)

        // Debug-only 1-line amber badge
        val isDebugBuild = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebugBuild) {
            body.addView(TextView(this).apply {
                text = "Debug build — signed Release APK uses less RAM."
                textSize = 11.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colWarnText)
                background = pillBg(colWarnBg, 10)
                setPadding(dp(10), dp(7), dp(10), dp(7))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(10)
                }
            })
        }

        return card
    }

    private fun buildSetupAndSandboxCard(): View {
        val (card, body) = createCard(title = "Setup & Test")

        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        }
        statusEnabledChip = createChip("1. Checking...", colSurfaceContainer, colOnSurfaceVariant).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        statusDefaultChip = createChip("2. Checking...", colSurfaceContainer, colOnSurfaceVariant).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusRow.addView(statusEnabledChip)
        statusRow.addView(statusDefaultChip)
        body.addView(statusRow)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        }
        val btnEnable = createFilledButton("Enable") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        val btnDefault = createTonalButton("Select Default") {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        btnRow.addView(btnEnable)
        btnRow.addView(btnDefault)
        body.addView(btnRow)

        // Material 3 OutlinedBox TextInputLayout + TextInputEditText
        val inputLayout = TextInputLayout(this).apply {
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            val corner = dp(14).toFloat()
            setBoxCornerRadii(corner, corner, corner, corner)
            hint = "Tap to open keyboard & watch RAM ↑"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val editText = TextInputEditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
        }
        inputLayout.addView(editText)
        body.addView(inputLayout)

        return card
    }

    // =========================================================================
    // TAB 2 — TYPING (LANGUAGES, SUGGESTIONS, GESTURES & SHORTCUTS)
    // =========================================================================

    private fun buildTypingTab(): View {
        val col = createTabColumn()
        col.addView(buildLanguagesCard())
        col.addView(buildSuggestionsCard())
        col.addView(buildSnippetsCard())
        col.addView(buildKeymapCard())
        col.addView(buildGesturesCard())
        return col
    }

    private fun buildLanguagesCard(): View {
        val (card, body) = createCard(title = "Languages")

        languagesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        body.addView(languagesContainer)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        }
        val btnAdd = createFilledButton("Language Packs") {
            LanguageStoreSheet.show(
                activity = this,
                remotePrefs = remotePrefs,
                onLanguagesChanged = {
                    LanguageRegistry.reloadInstalledPacks(this)
                    syncUiFromPrefs()
                    refreshRamMonitor()
                },
                onRequestOfflineImport = {
                    launchPackImportPicker()
                }
            )
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        val btnImport = createOutlinedButton("Import") {
            showImportOptionsDialog()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        btnRow.addView(btnAdd)
        btnRow.addView(btnImport)
        body.addView(btnRow)

        // Vietnamese options sub-panel (shown only when Vietnamese is added)
        viOptionsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillBg(colSurfaceContainer, 14)
            setPadding(dp(14), dp(12), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        }

        val viToneRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { showVietnameseToneDialog() }
        }
        val viCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        viCol.addView(TextView(this).apply {
            text = "Vietnamese tone"
            textSize = 14.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
        })
        viToneValueView = TextView(this).apply {
            textSize = 12.5f
            setTextColor(colOnSurfaceVariant)
        }
        viCol.addView(viToneValueView)
        viToneRow.addView(viCol)
        viToneRow.addView(createChip("Change", colPrimaryContainer, colOnPrimaryContainer))
        viOptionsPanel.addView(viToneRow)

        viOptionsPanel.addView(createDivider())

        val viRestoreRow = createSwitchRow(
            title = "Auto-restore English",
            subtitle = "Keep words like 'window' intact",
            checked = remotePrefs.viAutoRestoreEnabled
        ) { remotePrefs.viAutoRestoreEnabled = it }
        switchViAutoRestore = viRestoreRow.second
        viOptionsPanel.addView(viRestoreRow.first)

        body.addView(viOptionsPanel)

        return card
    }

    private fun buildSuggestionsCard(): View {
        val (card, body) = createCard(
            title = "Smart Typing & Suggestions",
            resetSection = KeyboardPrefs.SECTION_TYPING,
            resetLabel = "Typing & Smart"
        )

        val sugRow = createSwitchRow(
            title = "Text suggestions",
            subtitle = "Off = unload dictionary (0 MB)",
            checked = remotePrefs.suggestionsEnabled
        ) { isChecked ->
            remotePrefs.suggestionsEnabled = isChecked
            switchAutoCorrect.isEnabled = isChecked
            if (!isChecked) {
                isSyncingUi = true
                switchAutoCorrect.isChecked = false
                isSyncingUi = false
            }
            refreshRamMonitor()
        }
        switchSuggestions = sugRow.second
        body.addView(sugRow.first)

        body.addView(createDivider())

        val acRow = createSwitchRow(
            title = "Auto-correct",
            subtitle = "Fix typos on Space, Backspace undoes",
            checked = remotePrefs.autoCorrectEnabled
        ) { isChecked ->
            remotePrefs.autoCorrectEnabled = isChecked
            refreshRamMonitor()
        }
        switchAutoCorrect = acRow.second
        switchAutoCorrect.isEnabled = remotePrefs.suggestionsEnabled
        body.addView(acRow.first)

        body.addView(createDivider())

        val capsRow = createSwitchRow(
            title = "Auto-capitalization",
            subtitle = "Capitalize first word",
            checked = remotePrefs.autoCapsEnabled
        ) { remotePrefs.autoCapsEnabled = it }
        switchAutoCaps = capsRow.second
        body.addView(capsRow.first)

        body.addView(createDivider())

        val dspRow = createSwitchRow(
            title = "Double-space period",
            subtitle = "Tap space twice for . ",
            checked = remotePrefs.doubleSpacePeriodEnabled
        ) { remotePrefs.doubleSpacePeriodEnabled = it }
        switchDoubleSpace = dspRow.second
        body.addView(dspRow.first)

        body.addView(createDivider())

        val smartPunctRow = createSwitchRow(
            title = "Smart punctuation",
            subtitle = "Auto-space after , . ? !",
            checked = remotePrefs.smartPunctuationEnabled
        ) { remotePrefs.smartPunctuationEnabled = it }
        switchSmartPunct = smartPunctRow.second
        body.addView(smartPunctRow.first)

        body.addView(createDivider())

        val recomposeRow = createSwitchRow(
            title = "Backspace re-compose",
            subtitle = "Edit accents & letters of previous word after Space",
            checked = remotePrefs.backspaceRecomposeEnabled
        ) { remotePrefs.backspaceRecomposeEnabled = it }
        switchBackspaceRecompose = recomposeRow.second
        body.addView(recomposeRow.first)

        body.addView(createDivider())

        val hitboxRow = createSwitchRow(
            title = "Dynamic key hitboxes",
            subtitle = "Subtly favor likely next keys on rim touches",
            checked = remotePrefs.dynamicHitboxEnabled
        ) { remotePrefs.dynamicHitboxEnabled = it }
        switchDynamicHitbox = hitboxRow.second
        body.addView(hitboxRow.first)

        body.addView(createDivider())

        val clipRow = createSwitchRow(
            title = "Clipboard history",
            subtitle = "Last 10 text & image clips (RAM only)",
            checked = remotePrefs.clipboardEnabled
        ) { isChecked ->
            remotePrefs.clipboardEnabled = isChecked
            clipAutoClearContainer.visibility = if (isChecked) View.VISIBLE else View.GONE
            refreshRamMonitor()
        }
        switchClipboard = clipRow.second
        body.addView(clipRow.first)

        // Sleek indented sub-panel for Auto-clear unpinned clips (visible only when Clipboard history is ON)
        clipAutoClearContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillBg(colSurfaceContainer, 14)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            visibility = if (remotePrefs.clipboardEnabled) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        val clipClearHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, 0, dp(7))
        }
        clipClearHeader.addView(TextView(this).apply {
            text = "Clipboard & Privacy · Auto-clear"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurfaceVariant)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        clipClearHeader.addView(createResetTextButton(KeyboardPrefs.SECTION_CLIPBOARD, "Clipboard & Privacy"))
        clipAutoClearContainer.addView(clipClearHeader)
        val clipClearMinutes = intArrayOf(
            KeyboardPrefs.CLIP_AUTO_CLEAR_OFF,
            KeyboardPrefs.CLIP_AUTO_CLEAR_15M,
            KeyboardPrefs.CLIP_AUTO_CLEAR_30M,
            KeyboardPrefs.CLIP_AUTO_CLEAR_60M
        )
        val (clipClearSegView, clipClearSegs) = createSegmentedControl(
            arrayOf("Off", "15m", "30m", "60m")
        ) { idx ->
            val mins = clipClearMinutes[idx]
            remotePrefs.clipboardAutoClearMinutes = mins
            updateClipAutoClearSegments(mins)
        }
        clipAutoClearSegments = clipClearSegs
        clipAutoClearContainer.addView(clipClearSegView)

        clipAutoClearContainer.addView(createDivider())

        val screenshotClipRow = createSwitchRow(
            title = "Save recent screenshots",
            subtitle = "Auto-add recent screenshots to clipboard",
            checked = remotePrefs.screenshotClipboardEnabled
        ) { isChecked ->
            if (isChecked) {
                if (hasScreenshotPermission()) {
                    remotePrefs.screenshotClipboardEnabled = true
                } else {
                    isSyncingUi = true
                    try {
                        switchScreenshotClipboard.isChecked = false
                    } finally {
                        isSyncingUi = false
                    }
                    val perm = requiredScreenshotPermission()
                    if (perm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        requestPermissions(arrayOf(perm), REQ_PERM_SCREENSHOTS)
                    }
                }
            } else {
                remotePrefs.screenshotClipboardEnabled = false
            }
        }
        switchScreenshotClipboard = screenshotClipRow.second
        clipAutoClearContainer.addView(screenshotClipRow.first)

        body.addView(clipAutoClearContainer)

        return card
    }

    private fun buildSnippetsCard(): View {
        val (card, body) = createCard(
            title = "Text Shortcuts (Snippets)",
            subtitle = "Expand short triggers like ;date when you press Space",
            resetSection = KeyboardPrefs.SECTION_SNIPPETS,
            resetLabel = "Text Shortcuts"
        )

        val snipRow = createSwitchRow(
            title = "Enable text shortcuts",
            subtitle = "Supports {{date}}, {{time}}, {{clip}} & {{cursor}}",
            checked = remotePrefs.snippetsEnabled
        ) { remotePrefs.snippetsEnabled = it }
        switchSnippetsEnabled = snipRow.second
        body.addView(snipRow.first)

        val manageRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        }
        snippetsCountChip = createChip(
            "${SnippetManager.parse(remotePrefs.snippetsJson).size} shortcuts",
            colPrimaryContainer,
            colOnPrimaryContainer
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(10)
            }
        }
        manageRow.addView(snippetsCountChip)
        manageRow.addView(createTonalButton("Manage Shortcuts") {
            SnippetsStudioDialog.show(this, remotePrefs) {
                syncUiFromPrefs()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        body.addView(manageRow)

        return card
    }

    private fun buildKeymapCard(): View {
        val (card, body) = createCard(
            title = "Keymap & Custom Layers",
            subtitle = "Remap keys, 4-way flicks, Coding & Numpad layers",
            resetSection = KeyboardPrefs.SECTION_KEYMAP,
            resetLabel = "Keymap & Layers"
        )

        val enableRow = createSwitchRow(
            title = "Enable custom keymap & layers",
            subtitle = "Apply per-key overrides and custom keyboard layers",
            checked = remotePrefs.keymapEnabled
        ) {
            remotePrefs.keymapEnabled = it
            remotePrefs.bumpKeymapRevision()
        }
        switchKeymapEnabled = enableRow.second
        body.addView(enableRow.first)

        val studioRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        keymapSummaryChip = createChip(
            buildKeymapSummaryText(),
            colPrimaryContainer,
            colOnPrimaryContainer
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(10)
            }
        }
        studioRow.addView(keymapSummaryChip)
        studioRow.addView(createTonalButton("Open Keymap Studio") {
            KeymapStudioDialog.show(this, remotePrefs) {
                syncUiFromPrefs()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        body.addView(studioRow)

        body.addView(createDivider())

        val flickRow = createSwitchRow(
            title = "4-Way Key Flick",
            subtitle = "Flick keys up, down, left, or right for extra actions",
            checked = remotePrefs.flickEnabled
        ) { remotePrefs.flickEnabled = it }
        switchFlickEnabled = flickRow.second
        body.addView(flickRow.first)

        val flickSliderHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        flickSliderHeader.addView(TextView(this).apply {
            text = "Flick distance"
            textSize = 14.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val initThresh = remotePrefs.flickThresholdDp
            .coerceIn(KeyboardPrefs.MIN_FLICK_THRESHOLD_DP, KeyboardPrefs.MAX_FLICK_THRESHOLD_DP)
        flickThresholdChip = createChip(
            "$initThresh dp",
            colPrimaryContainer,
            colOnPrimaryContainer
        )
        flickSliderHeader.addView(flickThresholdChip)
        body.addView(flickSliderHeader)

        flickThresholdSlider = Slider(this).apply {
            valueFrom = KeyboardPrefs.MIN_FLICK_THRESHOLD_DP.toFloat()
            valueTo = KeyboardPrefs.MAX_FLICK_THRESHOLD_DP.toFloat()
            stepSize = 1f
            value = initThresh.toFloat()
            addOnChangeListener { _, v, fromUser ->
                val dpVal = v.roundToInt().coerceIn(
                    KeyboardPrefs.MIN_FLICK_THRESHOLD_DP,
                    KeyboardPrefs.MAX_FLICK_THRESHOLD_DP
                )
                flickThresholdChip.text = "$dpVal dp"
                if (fromUser && !isSyncingUi) {
                    remotePrefs.flickThresholdDp = dpVal
                }
            }
        }
        body.addView(flickThresholdSlider)

        return card
    }

    private fun buildKeymapSummaryText(): String {
        val ovCount = KeymapCodec.parseOverrides(remotePrefs.keymapOverridesJson).size
        val enabledLayers = KeymapCodec.parseLayers(remotePrefs.customLayersJson).count { it.enabled }
        return "$ovCount keys · $enabledLayers layers"
    }

    private fun buildGesturesCard(): View {
        val (card, body) = createCard(
            title = "Gestures & Touch",
            resetSection = KeyboardPrefs.SECTION_GESTURES,
            resetLabel = "Gestures & Touch"
        )

        // Long-press Enter 4-pill segmented selector
        body.addView(TextView(this).apply {
            text = "Long-press Enter"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
            setPadding(0, 0, 0, dp(8))
        })

        val enterActions = intArrayOf(
            KeyboardPrefs.ENTER_LONG_PRESS_POPUP,
            KeyboardPrefs.ENTER_LONG_PRESS_EMOJI,
            KeyboardPrefs.ENTER_LONG_PRESS_NEWLINE,
            KeyboardPrefs.ENTER_LONG_PRESS_NONE
        )
        val (enterSegView, enterSegs) = createSegmentedControl(
            arrayOf("Popup", "Emoji", "Newline", "Off")
        ) { idx ->
            val actionVal = enterActions[idx]
            remotePrefs.longPressEnterAction = actionVal
            updateEnterLongPressSegments(actionVal)
        }
        enterLongPressSegments = enterSegs
        body.addView(enterSegView)

        body.addView(createDivider())

        // Long-press delay slider (200..600 ms, step 20 ms)
        val delayHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        delayHeader.addView(TextView(this).apply {
            text = "Long-press delay"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        longPressDelayChip = createChip(
            "${snapLongPressDelay(remotePrefs.longPressDelayMs)} ms",
            colPrimaryContainer,
            colOnPrimaryContainer
        )
        delayHeader.addView(longPressDelayChip)
        body.addView(delayHeader)

        longPressDelaySlider = Slider(this).apply {
            valueFrom = KeyboardPrefs.MIN_LONG_PRESS_MS.toFloat()
            valueTo = KeyboardPrefs.MAX_LONG_PRESS_MS.toFloat()
            stepSize = 20f
            value = snapLongPressDelay(remotePrefs.longPressDelayMs).toFloat()
            addOnChangeListener { _, newValue, fromUser ->
                val ms = newValue.roundToInt()
                longPressDelayChip.text = "$ms ms"
                if (fromUser && !isSyncingUi) {
                    remotePrefs.longPressDelayMs = ms
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
            }
        }
        body.addView(longPressDelaySlider)

        body.addView(createDivider())

        val lpRow = createSwitchRow(
            title = "Long-press symbols & accents",
            subtitle = "Hold letter for symbol or accent",
            checked = remotePrefs.longPressSymbols
        ) { remotePrefs.longPressSymbols = it }
        switchLongPress = lpRow.second
        body.addView(lpRow.first)

        body.addView(createDivider())

        val glideRow = createSwitchRow(
            title = "Spacebar cursor glide",
            subtitle = "Slide Space left or right to move cursor",
            checked = remotePrefs.spaceCursorGlideEnabled
        ) { remotePrefs.spaceCursorGlideEnabled = it }
        switchSpaceGlide = glideRow.second
        body.addView(glideRow.first)

        body.addView(createDivider())

        val spaceLangRow = createSwitchRow(
            title = "Spacebar hold for language",
            subtitle = "Long-press Space to cycle language",
            checked = remotePrefs.spaceLongPressLangEnabled
        ) { remotePrefs.spaceLongPressLangEnabled = it }
        switchSpaceLongPressLang = spaceLangRow.second
        body.addView(spaceLangRow.first)

        body.addView(createDivider())

        val swipeDelRow = createSwitchRow(
            title = "Swipe Backspace to delete word",
            subtitle = "Swipe left to delete, swipe right to undo before lifting",
            checked = remotePrefs.swipeDeleteWordEnabled
        ) { remotePrefs.swipeDeleteWordEnabled = it }
        switchSwipeDeleteWord = swipeDelRow.second
        body.addView(swipeDelRow.first)

        body.addView(createDivider())

        // Spacebar swipe action (Off / Cursor / Language)
        body.addView(TextView(this).apply {
            text = "Spacebar swipe"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
            setPadding(0, 0, 0, dp(8))
        })
        val spaceSwipeActions = intArrayOf(
            KeyboardPrefs.GESTURE_ACTION_NONE,
            KeyboardPrefs.GESTURE_ACTION_CURSOR,
            KeyboardPrefs.GESTURE_ACTION_SWITCH_LANG
        )
        val (spaceSwipeSegView, spaceSwipeSegs) = createSegmentedControl(
            arrayOf("Off", "Cursor", "Language")
        ) { idx ->
            val act = spaceSwipeActions[idx]
            remotePrefs.gestureSpaceSwipe = act
            updateSpaceSwipeSegments(act)
        }
        spaceSwipeSegments = spaceSwipeSegs
        body.addView(spaceSwipeSegView)

        body.addView(createDivider())

        // Cursor glide sensitivity slider (6..24 dp)
        val sensHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        sensHeader.addView(TextView(this).apply {
            text = "Cursor glide sensitivity"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        cursorSensitivityChip = createChip(
            "${remotePrefs.cursorSensitivityDp.coerceIn(KeyboardPrefs.MIN_CURSOR_SENSITIVITY_DP, KeyboardPrefs.MAX_CURSOR_SENSITIVITY_DP)} dp",
            colPrimaryContainer,
            colOnPrimaryContainer
        )
        sensHeader.addView(cursorSensitivityChip)
        body.addView(sensHeader)

        cursorSensitivitySlider = Slider(this).apply {
            valueFrom = KeyboardPrefs.MIN_CURSOR_SENSITIVITY_DP.toFloat()
            valueTo = KeyboardPrefs.MAX_CURSOR_SENSITIVITY_DP.toFloat()
            stepSize = 1f
            value = remotePrefs.cursorSensitivityDp
                .coerceIn(KeyboardPrefs.MIN_CURSOR_SENSITIVITY_DP, KeyboardPrefs.MAX_CURSOR_SENSITIVITY_DP)
                .toFloat()
            addOnChangeListener { _, newValue, fromUser ->
                val v = newValue.roundToInt()
                cursorSensitivityChip.text = "$v dp"
                if (fromUser && !isSyncingUi) {
                    remotePrefs.cursorSensitivityDp = v
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
            }
        }
        body.addView(cursorSensitivitySlider)

        body.addView(createDivider())

        // Swipe up action
        body.addView(TextView(this).apply {
            text = "Swipe up on keyboard"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
            setPadding(0, 0, 0, dp(8))
        })
        val verticalGestureActions = intArrayOf(
            KeyboardPrefs.GESTURE_ACTION_NONE,
            KeyboardPrefs.GESTURE_ACTION_SHIFT,
            KeyboardPrefs.GESTURE_ACTION_CLIPBOARD,
            KeyboardPrefs.GESTURE_ACTION_EMOJI,
            KeyboardPrefs.GESTURE_ACTION_HIDE_KB
        )
        val verticalGestureLabels = arrayOf("Off", "Shift", "Clip", "Emoji", "Hide")
        val (swipeUpSegView, swipeUpSegs) = createSegmentedControl(verticalGestureLabels) { idx ->
            val act = verticalGestureActions[idx]
            remotePrefs.gestureSwipeUp = act
            updateSwipeUpSegments(act)
        }
        swipeUpSegments = swipeUpSegs
        body.addView(swipeUpSegView)

        body.addView(createDivider())

        // Swipe down action
        body.addView(TextView(this).apply {
            text = "Swipe down on keyboard"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
            setPadding(0, 0, 0, dp(8))
        })
        val (swipeDownSegView, swipeDownSegs) = createSegmentedControl(verticalGestureLabels) { idx ->
            val act = verticalGestureActions[idx]
            remotePrefs.gestureSwipeDown = act
            updateSwipeDownSegments(act)
        }
        swipeDownSegments = swipeDownSegs
        body.addView(swipeDownSegView)

        return card
    }

    // =========================================================================
    // TAB 3 — STYLE (THEME, CUSTOM CSS, KEYBOARD ELEMENTS, SIZE & FEEDBACK)
    // =========================================================================

    private fun buildStyleTab(): View {
        val col = createTabColumn()
        col.addView(buildThemePresetsCard())
        col.addView(buildCustomCssCard())
        col.addView(buildKeyboardElementsCard())
        col.addView(buildSizeAndFeedbackCard())
        return col
    }

    private fun buildThemePresetsCard(): View {
        val (card, body) = createCard(
            title = "Theme",
            resetSection = KeyboardPrefs.SECTION_STYLE,
            resetLabel = "Appearance & Layout"
        )

        val presets = arrayOf(
            "Dynamic" to "Material You",
            "Dark" to "Slate",
            "AMOLED" to "Pure black",
            "Light" to "Paper white"
        )
        val swatches = arrayOf(
            intArrayOf(colSurfaceHigh, colPrimaryContainer, colPrimary),
            intArrayOf(0xFF1E1F22.toInt(), 0xFF2B2D30.toInt(), 0xFF3574F0.toInt()),
            intArrayOf(0xFF000000.toInt(), 0xFF141518.toInt(), 0xFF3574F0.toInt()),
            intArrayOf(0xFFE8ECF1.toInt(), 0xFFFFFFFF.toInt(), 0xFF1A73E8.toInt())
        )
        val cardsList = ArrayList<MaterialCardView>(4)
        val titlesList = ArrayList<TextView>(4)
        val subsList = ArrayList<TextView>(4)

        for (rowIdx in 0 until 2) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (rowIdx == 0) bottomMargin = dp(8)
                }
            }
            for (colIdx in 0 until 2) {
                val modeIdx = rowIdx * 2 + colIdx
                val (title, sub) = presets[modeIdx]
                val swColors = swatches[modeIdx]
                val itemCard = MaterialCardView(this).apply {
                    radius = dp(14).toFloat()
                    cardElevation = 0f
                    strokeWidth = dp(1)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (colIdx == 0) marginEnd = dp(8)
                    }
                    setOnClickListener {
                        remotePrefs.themeMode = modeIdx
                        updateThemePresetSelection(modeIdx)
                    }
                }
                val inner = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                }
                val topRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val tvTitle = TextView(this).apply {
                    text = title
                    textSize = 14f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                topRow.addView(tvTitle)
                topRow.addView(createThemeSwatches(swColors[0], swColors[1], swColors[2]))

                val tvSub = TextView(this).apply {
                    text = sub
                    textSize = 11.5f
                    setPadding(0, dp(3), 0, 0)
                }
                inner.addView(topRow)
                inner.addView(tvSub)
                itemCard.addView(inner)

                cardsList.add(itemCard)
                titlesList.add(tvTitle)
                subsList.add(tvSub)
                row.addView(itemCard)
            }
            body.addView(row)
        }
        themePresetCards = cardsList.toTypedArray()
        themePresetTitles = titlesList.toTypedArray()
        themePresetSubtitles = subsList.toTypedArray()

        return card
    }

    private fun buildCustomCssCard(): View {
        val (card, body) = createCard(
            title = "Theme & CSS Studio",
            subtitle = "Live preview, visual builder & 24 CSS properties"
        )

        val cssToggleRow = createSwitchRow(
            title = "Enable custom CSS",
            subtitle = "Override theme colors, gradients & key style",
            checked = remotePrefs.customCssEnabled
        ) { isChecked ->
            remotePrefs.customCssEnabled = isChecked
            updateCssStatusChip()
        }
        switchCustomCss = cssToggleRow.second
        body.addView(cssToggleRow.first)

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        }
        val btnEdit = createTonalButton("Open Theme & CSS Studio") {
            CssThemeStudioDialog.show(
                activity = this,
                remotePrefs = remotePrefs,
                onPickFile = { mimeType, onPicked ->
                    launchDocumentPicker(arrayOf(mimeType), onPicked)
                }
            ) {
                syncUiFromPrefs()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10)
            }
        }
        cssStatusChip = createChip("Off", colSurfaceContainer, colOnSurfaceVariant, colOutlineVariant)
        actionRow.addView(btnEdit)
        actionRow.addView(cssStatusChip)
        body.addView(actionRow)

        return card
    }

    private fun buildKeyboardElementsCard(): View {
        val (card, body) = createCard(
            title = "Keyboard Elements",
            subtitle = "Choose exactly what appears on your keyboard",
            resetSection = KeyboardPrefs.SECTION_STYLE,
            resetLabel = "Appearance & Layout"
        )

        // Emoji button 3-pill segmented selector (Top Bar / Bottom / Hidden)
        body.addView(TextView(this).apply {
            text = "Emoji button"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
            setPadding(0, 0, 0, dp(8))
        })

        val emojiModes = intArrayOf(
            KeyboardPrefs.EMOJI_BTN_TOP_BAR,
            KeyboardPrefs.EMOJI_BTN_BOTTOM_ROW,
            KeyboardPrefs.EMOJI_BTN_HIDDEN
        )
        val (emojiSegView, emojiSegs) = createSegmentedControl(
            arrayOf("Top Bar", "Bottom", "Hidden")
        ) { idx ->
            val mode = emojiModes[idx]
            remotePrefs.emojiButtonMode = mode
            updateSegmentedControl(emojiModeSegments, idx, enabled = true)
        }
        emojiModeSegments = emojiSegs
        body.addView(emojiSegView)

        body.addView(createDivider())

        // One-Handed Mode 3-pill segmented selector (Off / Left / Right)
        body.addView(TextView(this).apply {
            text = "One-handed mode"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
            setPadding(0, 0, 0, dp(8))
        })

        val oneHandedModes = intArrayOf(
            KeyboardPrefs.ONE_HANDED_OFF,
            KeyboardPrefs.ONE_HANDED_LEFT,
            KeyboardPrefs.ONE_HANDED_RIGHT
        )
        val (ohSegView, ohSegs) = createSegmentedControl(
            arrayOf("Off", "Left", "Right")
        ) { idx ->
            val mode = oneHandedModes[idx]
            remotePrefs.oneHandedMode = mode
            updateSegmentedControl(oneHandedSegments, idx, enabled = true)
        }
        oneHandedSegments = ohSegs
        body.addView(ohSegView)

        body.addView(createDivider())

        val popupRow = createSwitchRow(
            title = "Key preview popup",
            subtitle = "Floating letter bubble on tap",
            checked = remotePrefs.keyPopupEnabled
        ) { remotePrefs.keyPopupEnabled = it }
        switchKeyPopup = popupRow.second
        body.addView(popupRow.first)

        body.addView(createDivider())

        val animRow = createSwitchRow(
            title = "Keypress & UI animation",
            subtitle = "Key motion, ripple & panel transitions",
            checked = remotePrefs.keypressAnimationEnabled
        ) { isChecked ->
            remotePrefs.keypressAnimationEnabled = isChecked
            animOptionsContainer.visibility = if (isChecked) View.VISIBLE else View.GONE
        }
        switchKeypressAnim = animRow.second
        body.addView(animRow.first)

        // Sleek indented M3 sub-panel for Animation Engine presets & fine-tuning (visible only when ON)
        animOptionsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillBg(colSurfaceContainer, 14)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            visibility = if (remotePrefs.keypressAnimationEnabled) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }

        val animPresetHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, 0, dp(7))
        }
        animPresetHeader.addView(TextView(this).apply {
            text = "Animation preset"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurfaceVariant)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        animCustomChip = createChip("Custom", colSecondaryContainer, colOnSecondaryContainer).apply {
            visibility = if (remotePrefs.animPreset == KeyboardPrefs.ANIM_PRESET_CUSTOM) View.VISIBLE else View.GONE
        }
        animPresetHeader.addView(animCustomChip)
        animPresetHeader.addView(createResetTextButton(KeyboardPrefs.SECTION_ANIMATION, "Animation"))
        animOptionsContainer.addView(animPresetHeader)

        val animPresets = intArrayOf(
            KeyboardPrefs.ANIM_PRESET_CRISP,
            KeyboardPrefs.ANIM_PRESET_BOUNCY,
            KeyboardPrefs.ANIM_PRESET_RIPPLE
        )
        val (animSegView, animSegs) = createSegmentedControl(
            arrayOf("Crisp", "Bouncy", "Ripple")
        ) { idx ->
            applyAnimPresetFromUi(animPresets[idx])
        }
        animPresetSegments = animSegs
        updateAnimPresetUi(remotePrefs.animPreset)
        animOptionsContainer.addView(animSegView)

        // Collapsible "Customize ▾ / ▴" toggle row (collapsed by default)
        animCustomizeToggleView = TextView(this).apply {
            text = "Customize ▾"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colPrimary)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(10), dp(4), dp(4))
            setOnClickListener {
                isAnimCustomExpanded = !isAnimCustomExpanded
                animCustomContainer.visibility = if (isAnimCustomExpanded) View.VISIBLE else View.GONE
                text = if (isAnimCustomExpanded) "Customize ▴" else "Customize ▾"
            }
        }
        animOptionsContainer.addView(animCustomizeToggleView)

        animCustomContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(2), dp(6), dp(2), 0)
        }

        // 1. Duration slider (50..220ms)
        val durHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        durHeader.addView(TextView(this).apply {
            text = "Duration"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurfaceVariant)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        animDurationChip = createChip(
            "${snapAnimDuration(remotePrefs.animDurationMs)} ms",
            colPrimaryContainer,
            colOnPrimaryContainer
        ).apply {
            typeface = Typeface.MONOSPACE
        }
        durHeader.addView(animDurationChip)
        animCustomContainer.addView(durHeader)

        animDurationSlider = Slider(this).apply {
            valueFrom = KeyboardPrefs.MIN_ANIM_DURATION_MS.toFloat()
            valueTo = KeyboardPrefs.MAX_ANIM_DURATION_MS.toFloat()
            stepSize = 5f
            value = snapAnimDuration(remotePrefs.animDurationMs).toFloat()
            addOnChangeListener { _, newValue, fromUser ->
                val v = newValue.roundToInt()
                animDurationChip.text = "$v ms"
                if (fromUser && !isSyncingUi) {
                    remotePrefs.animDurationMs = v
                    markAnimCustom()
                }
            }
        }
        animCustomContainer.addView(animDurationSlider)

        // 2. Press depth slider (0..100%)
        val depthHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }
        depthHeader.addView(TextView(this).apply {
            text = "Press depth"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurfaceVariant)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        animDepthChip = createChip(
            "${snapAnimPercent(remotePrefs.animScaleDepth)}%",
            colPrimaryContainer,
            colOnPrimaryContainer
        ).apply {
            typeface = Typeface.MONOSPACE
        }
        depthHeader.addView(animDepthChip)
        animCustomContainer.addView(depthHeader)

        animDepthSlider = Slider(this).apply {
            valueFrom = 0f
            valueTo = 100f
            stepSize = 5f
            value = snapAnimPercent(remotePrefs.animScaleDepth).toFloat()
            addOnChangeListener { _, newValue, fromUser ->
                val v = newValue.roundToInt()
                animDepthChip.text = "${v}%"
                if (fromUser && !isSyncingUi) {
                    remotePrefs.animScaleDepth = v
                    markAnimCustom()
                }
            }
        }
        animCustomContainer.addView(animDepthSlider)

        // 3. Spring bounce slider (0..100%)
        val bounceHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }
        bounceHeader.addView(TextView(this).apply {
            text = "Spring bounce"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurfaceVariant)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        animBounceChip = createChip(
            "${snapAnimPercent(remotePrefs.animBounce)}%",
            colPrimaryContainer,
            colOnPrimaryContainer
        ).apply {
            typeface = Typeface.MONOSPACE
        }
        bounceHeader.addView(animBounceChip)
        animCustomContainer.addView(bounceHeader)

        animBounceSlider = Slider(this).apply {
            valueFrom = 0f
            valueTo = 100f
            stepSize = 5f
            value = snapAnimPercent(remotePrefs.animBounce).toFloat()
            addOnChangeListener { _, newValue, fromUser ->
                val v = newValue.roundToInt()
                animBounceChip.text = "${v}%"
                if (fromUser && !isSyncingUi) {
                    remotePrefs.animBounce = v
                    markAnimCustom()
                }
            }
        }
        animCustomContainer.addView(animBounceSlider)

        animCustomContainer.addView(createDivider())

        // 4. Keycap ripple glow switch
        val rippleRow = createSwitchRow(
            title = "Keycap ripple glow",
            subtitle = "Accent ripple expanding inside pressed keys",
            checked = remotePrefs.animRippleEnabled
        ) { isChecked ->
            remotePrefs.animRippleEnabled = isChecked
            markAnimCustom()
        }
        switchAnimRipple = rippleRow.second
        animCustomContainer.addView(rippleRow.first)

        animCustomContainer.addView(createDivider())

        // 5. Popup lift & fade switch
        val popFadeRow = createSwitchRow(
            title = "Popup lift & fade",
            subtitle = "Smooth 55 ms key preview fade-out",
            checked = remotePrefs.animPopupFadeEnabled
        ) { isChecked ->
            remotePrefs.animPopupFadeEnabled = isChecked
            markAnimCustom()
        }
        switchAnimPopupFade = popFadeRow.second
        animCustomContainer.addView(popFadeRow.first)

        animCustomContainer.addView(createDivider())

        // 6. Bar & panel transitions switch
        val panelTransRow = createSwitchRow(
            title = "Bar & panel transitions",
            subtitle = "Smooth slide when switching bars or panels",
            checked = remotePrefs.animPanelTransitionEnabled
        ) { isChecked ->
            remotePrefs.animPanelTransitionEnabled = isChecked
            markAnimCustom()
        }
        switchAnimPanelTransition = panelTransRow.second
        animCustomContainer.addView(panelTransRow.first)

        animOptionsContainer.addView(animCustomContainer)
        body.addView(animOptionsContainer)

        body.addView(createDivider())

        val topBarRow = createSwitchRow(
            title = "Top utility bar",
            subtitle = "Clipboard, language & quick tools",
            checked = remotePrefs.showTopUtilityBar
        ) { isChecked ->
            remotePrefs.showTopUtilityBar = isChecked
            switchSettingsKey.isEnabled = isChecked
            updateIndividualKeysSummary()
        }
        switchTopUtilityBar = topBarRow.second
        body.addView(topBarRow.first)

        val toolbarActionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        }
        toolbarActionRow.addView(createTonalButton("Customize Top Bar") {
            ToolbarOrderDialog.show(this, remotePrefs) {
                syncUiFromPrefs()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        })
        toolbarActionRow.addView(createResetTextButton(KeyboardPrefs.SECTION_TOOLBAR, "Toolbar & Shortcuts"))
        body.addView(toolbarActionRow)

        body.addView(createDivider())

        val numRow = createSwitchRow(
            title = "Dedicated number row",
            subtitle = "Fixed 1–0 row above letters",
            checked = remotePrefs.showNumberRow
        ) { remotePrefs.showNumberRow = it }
        switchNumberRow = numRow.second
        body.addView(numRow.first)

        // Sleek collapsible tonal drawer for individual key toggles (keeps Style tab clean & airy!)
        val customizeHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg(colSurfaceContainer, 14)
            setPadding(dp(14), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
            setOnClickListener {
                isIndividualKeysExpanded = !isIndividualKeysExpanded
                individualKeysContainer.visibility = if (isIndividualKeysExpanded) View.VISIBLE else View.GONE
                updateIndividualKeysSummary()
            }
        }
        val custTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        custTextCol.addView(TextView(this).apply {
            text = "Customize individual keys"
            textSize = 14.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
        })
        custTextCol.addView(TextView(this).apply {
            text = "Settings gear, sub-labels, comma & period"
            textSize = 12f
            setTextColor(colOnSurfaceVariant)
            setPadding(0, dp(2), 0, 0)
        })
        individualKeysSummaryChip = createChip("4/4 ▾", colPrimaryContainer, colOnPrimaryContainer)
        customizeHeader.addView(custTextCol)
        customizeHeader.addView(individualKeysSummaryChip)
        body.addView(customizeHeader)

        individualKeysContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillBg(colSurfaceContainer, 14)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        }

        val settingsKeyRow = createSwitchRow(
            title = "Settings gear on bar",
            subtitle = "Quick shortcut on top bar",
            checked = remotePrefs.showSettingsKey
        ) {
            remotePrefs.showSettingsKey = it
            updateIndividualKeysSummary()
        }
        switchSettingsKey = settingsKeyRow.second
        switchSettingsKey.isEnabled = remotePrefs.showTopUtilityBar
        individualKeysContainer.addView(settingsKeyRow.first)

        individualKeysContainer.addView(createDivider())

        val subRow = createSwitchRow(
            title = "Key sub-labels",
            subtitle = "Secondary symbols on letters",
            checked = remotePrefs.showSubLabels
        ) {
            remotePrefs.showSubLabels = it
            updateIndividualKeysSummary()
        }
        switchSubLabels = subRow.second
        individualKeysContainer.addView(subRow.first)

        individualKeysContainer.addView(createDivider())

        val commaRow = createSwitchRow(
            title = "Comma , key",
            subtitle = "Left of spacebar",
            checked = remotePrefs.showCommaKey
        ) {
            remotePrefs.showCommaKey = it
            updateIndividualKeysSummary()
        }
        switchCommaKey = commaRow.second
        individualKeysContainer.addView(commaRow.first)

        individualKeysContainer.addView(createDivider())

        val periodRow = createSwitchRow(
            title = "Period . key",
            subtitle = "Right of spacebar",
            checked = remotePrefs.showPeriodKey
        ) {
            remotePrefs.showPeriodKey = it
            updateIndividualKeysSummary()
        }
        switchPeriodKey = periodRow.second
        individualKeysContainer.addView(periodRow.first)

        body.addView(individualKeysContainer)

        return card
    }

    private fun buildSizeAndFeedbackCard(): View {
        val (card, body) = createCard(
            title = "Size & Tactile Feedback",
            resetSection = KeyboardPrefs.SECTION_FEEDBACK,
            resetLabel = "Sound & Haptics"
        )

        // Height header + Material 3 Slider (180..300 step 5)
        val heightHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        heightHeader.addView(TextView(this).apply {
            text = "Keyboard height"
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurface)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        heightValueChip = createChip("${snapHeightToStep(remotePrefs.keyboardHeightDp)} dp", colPrimaryContainer, colOnPrimaryContainer)
        heightHeader.addView(heightValueChip)
        body.addView(heightHeader)

        heightSlider = Slider(this).apply {
            valueFrom = KeyboardPrefs.MIN_HEIGHT_DP.toFloat()
            valueTo = KeyboardPrefs.MAX_HEIGHT_DP.toFloat()
            stepSize = 5f
            value = snapHeightToStep(remotePrefs.keyboardHeightDp).toFloat()
            addOnChangeListener { _, newValue, fromUser ->
                val h = newValue.roundToInt()
                heightValueChip.text = "$h dp"
                if (fromUser && !isSyncingUi) {
                    remotePrefs.keyboardHeightDp = h
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
            }
        }
        body.addView(heightSlider)

        body.addView(createDivider())

        val hapRow = createSwitchRow(
            title = "Haptic vibration",
            checked = remotePrefs.hapticEnabled
        ) { isChecked ->
            remotePrefs.hapticEnabled = isChecked
            updateHapticStrengthSegments(remotePrefs.hapticStrength, isChecked)
        }
        switchHaptic = hapRow.second
        body.addView(hapRow.first)

        // Haptic strength 3-pill segmented selector (Light / Medium / Strong)
        body.addView(TextView(this).apply {
            text = "Vibration strength"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurfaceVariant)
            setPadding(0, dp(8), 0, dp(6))
        })
        val hapticLevels = intArrayOf(
            KeyboardPrefs.HAPTIC_LIGHT,
            KeyboardPrefs.HAPTIC_MEDIUM,
            KeyboardPrefs.HAPTIC_STRONG
        )
        val (hapSegView, hapSegs) = createSegmentedControl(
            arrayOf("Light", "Medium", "Strong")
        ) { idx ->
            val level = hapticLevels[idx]
            remotePrefs.hapticStrength = level
            updateHapticStrengthSegments(level, remotePrefs.hapticEnabled)
        }
        hapticStrengthContainer = hapSegView
        hapticStrengthSegments = hapSegs
        body.addView(hapSegView)

        val hapReleaseRow = createSwitchRow(
            title = "Haptic on release",
            subtitle = "Tactile tick when lifting finger",
            checked = remotePrefs.hapticOnRelease
        ) { isChecked ->
            remotePrefs.hapticOnRelease = isChecked
        }
        switchHapticOnRelease = hapReleaseRow.second
        body.addView(hapReleaseRow.first)

        val hapDurHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        hapDurHeader.addView(TextView(this).apply {
            text = "Vibration duration"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurfaceVariant)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val initDur = remotePrefs.hapticDurationMs.coerceIn(
            KeyboardPrefs.MIN_HAPTIC_DURATION_MS,
            KeyboardPrefs.MAX_HAPTIC_DURATION_MS
        )
        hapticDurationChip = createChip("$initDur ms", colPrimaryContainer, colOnPrimaryContainer).apply {
            typeface = Typeface.MONOSPACE
        }
        hapDurHeader.addView(hapticDurationChip)
        body.addView(hapDurHeader)

        hapticDurationSlider = Slider(this).apply {
            valueFrom = KeyboardPrefs.MIN_HAPTIC_DURATION_MS.toFloat()
            valueTo = KeyboardPrefs.MAX_HAPTIC_DURATION_MS.toFloat()
            stepSize = 1f
            value = initDur.toFloat()
            addOnChangeListener { _, newValue, fromUser ->
                val v = newValue.roundToInt()
                hapticDurationChip.text = "$v ms"
                if (fromUser && !isSyncingUi) {
                    remotePrefs.hapticDurationMs = v
                }
            }
        }
        body.addView(hapticDurationSlider)

        body.addView(createDivider())

        val soundRow = createSwitchRow(
            title = "Keypress sound",
            subtitle = "Synthesized low-latency tap audio",
            checked = remotePrefs.soundEnabled
        ) { isChecked ->
            remotePrefs.soundEnabled = isChecked
            soundOptionsContainer.visibility = if (isChecked) View.VISIBLE else View.GONE
        }
        switchSound = soundRow.second
        body.addView(soundRow.first)

        // Sleek indented sub-panel for Sound profile & volume (visible only when Keypress sound is ON)
        soundOptionsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillBg(colSurfaceContainer, 14)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            visibility = if (remotePrefs.soundEnabled) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }

        soundOptionsContainer.addView(TextView(this).apply {
            text = "Sound profile"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurfaceVariant)
            setPadding(dp(2), 0, 0, dp(7))
        })
        val soundProfiles = intArrayOf(
            KeyboardPrefs.SOUND_PROFILE_SOFT,
            KeyboardPrefs.SOUND_PROFILE_THOCK,
            KeyboardPrefs.SOUND_PROFILE_POP
        )
        val (soundProfSegView, soundProfSegs) = createSegmentedControl(
            arrayOf("Soft", "Thock", "Pop")
        ) { idx ->
            val profile = soundProfiles[idx]
            remotePrefs.soundProfile = profile
            updateSoundProfileSegments(profile)
            getOrCreatePreviewSoundPlayer().playPreview(
                this@SettingsActivity,
                profile,
                remotePrefs.soundVolume,
                getSystemService(AUDIO_SERVICE) as? AudioManager
            )
        }
        soundProfileSegments = soundProfSegs
        updateSoundProfileSegments(remotePrefs.soundProfile)
        soundOptionsContainer.addView(soundProfSegView)

        val soundVolHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        }
        soundVolHeader.addView(TextView(this).apply {
            text = "Sound volume"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(colOnSurfaceVariant)
            setPadding(dp(2), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        soundVolumeChip = createChip(
            "${snapSoundVolume(remotePrefs.soundVolume)}%",
            colPrimaryContainer,
            colOnPrimaryContainer
        ).apply {
            typeface = Typeface.MONOSPACE
        }
        soundVolHeader.addView(soundVolumeChip)
        soundOptionsContainer.addView(soundVolHeader)

        soundVolumeSlider = Slider(this).apply {
            valueFrom = KeyboardPrefs.MIN_SOUND_VOLUME.toFloat()
            valueTo = KeyboardPrefs.MAX_SOUND_VOLUME.toFloat()
            stepSize = 5f
            value = snapSoundVolume(remotePrefs.soundVolume).toFloat()
            addOnChangeListener { _, newValue, fromUser ->
                val v = newValue.roundToInt()
                soundVolumeChip.text = "${v}%"
                if (fromUser && !isSyncingUi) {
                    remotePrefs.soundVolume = v
                }
            }
            addOnSliderTouchListener(@SuppressLint("RestrictedApi") object : Slider.OnSliderTouchListener {
                override fun onStartTrackingTouch(slider: Slider) = Unit

                override fun onStopTrackingTouch(slider: Slider) {
                    if (!isSyncingUi) {
                        val v = slider.value.roundToInt()
                        remotePrefs.soundVolume = v
                        getOrCreatePreviewSoundPlayer().playPreview(
                            this@SettingsActivity,
                            remotePrefs.soundProfile,
                            v,
                            getSystemService(AUDIO_SERVICE) as? AudioManager
                        )
                    }
                }
            })
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2)
            }
        }
        soundOptionsContainer.addView(soundVolumeSlider)

        val btnSoundStudio = createTonalButton("Open Sound Studio") {
            SoundStudioDialog.show(
                activity = this,
                remotePrefs = remotePrefs,
                onPickAudio = { onPicked ->
                    launchDocumentPicker(arrayOf("audio/*", "application/ogg"), onPicked)
                }
            ) {
                syncUiFromPrefs()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        soundOptionsContainer.addView(btnSoundStudio)

        body.addView(soundOptionsContainer)

        return card
    }

    // =========================================================================
    // TAB 4 — ABOUT (PRIVACY, UPDATES, CLEAR USER DATA)
    // =========================================================================

    private fun buildAboutTab(): View {
        val col = createTabColumn()

        // Privacy & Updates Card
        val (privacyCard, privacyBody) = createCard(title = "Privacy & Updates")

        // Compact 2-line max offline privacy banner
        val verifiedBanner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillBg(colOkBg, 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        }
        verifiedBanner.addView(TextView(this).apply {
            text = "Keyboard 100% Offline"
            textSize = 14.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(colOkText)
        })
        verifiedBanner.addView(TextView(this).apply {
            text = "Zero network code in the keyboard. Only manual update checks use internet."
            textSize = 12.5f
            maxLines = 2
            setTextColor(colOkText)
            alpha = 0.9f
            setPadding(0, dp(3), 0, 0)
        })
        privacyBody.addView(verifiedBanner)

        // Clean 1-tap "What's New · Changelog" tonal row
        val changelogRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg(colSurfaceContainer, 14)
            setPadding(dp(14), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
            setOnClickListener {
                ChangelogSheet.show(this@SettingsActivity, getAppVersionName())
            }
        }
        val clCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        clCol.addView(TextView(this).apply {
            text = "What's New"
            textSize = 14.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(colOnSurface)
        })
        clCol.addView(TextView(this).apply {
            text = "View release notes & changelog"
            textSize = 12f
            setTextColor(colOnSurfaceVariant)
            setPadding(0, dp(2), 0, 0)
        })
        changelogRow.addView(clCol)
        changelogRow.addView(createChip("v${getAppVersionName()} ▸", colPrimaryContainer, colOnPrimaryContainer))
        privacyBody.addView(changelogRow)

        lateinit var btnCheckUpdate: MaterialButton
        btnCheckUpdate = createFilledButton("Check for Updates") {
            checkAndInstallUpdate(btnCheckUpdate)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }
        privacyBody.addView(btnCheckUpdate)

        privacyBody.addView(createOutlinedButton("GitHub Releases") {
            openGitHubReleases()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })
        col.addView(privacyCard)

        // Performance & Local Data Management Card
        val (dataCard, dataBody) = createCard(title = "Performance & Local Data")

        val trimRow = createSwitchRow(
            title = "Aggressive standby trim",
            subtitle = "Free emoji & search caches shortly after hiding keyboard",
            checked = remotePrefs.aggressiveStandbyTrimEnabled
        ) { isChecked ->
            remotePrefs.aggressiveStandbyTrimEnabled = isChecked
            refreshRamMonitor()
        }
        switchAggressiveStandbyTrim = trimRow.second
        dataBody.addView(trimRow.first)

        dataBody.addView(createDivider())

        dataBody.addView(createOutlinedButton("Clear history & learned words") {
            MaterialAlertDialogBuilder(this)
                .setTitle("Clear local history?")
                .setMessage("Erases learned words, imported dictionaries, clipboard, and recent emojis.")
                .setPositiveButton("Clear") { _, _ ->
                    remotePrefs.clearAllUserData()
                    LanguageRegistry.reloadInstalledPacks(this)
                    refreshLanguagesList()
                    refreshRamMonitor()
                    Toast.makeText(this, "Cleared local history", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })
        col.addView(dataCard)

        // Profile Backup & Portability (.tlprofile) Card
        val (profileCard, profileBody) = createCard(
            title = "Profile Backup & Portability",
            subtitle = "Export, import, or reset all keyboard preferences (.tlprofile)"
        )

        profileBody.addView(createTonalButton("Export Profile") {
            val json = remotePrefs.exportProfileJson()
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("True Light Profile", json))
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "True Light Profile (.tlprofile)")
                putExtra(Intent.EXTRA_TEXT, json)
            }
            try {
                startActivity(Intent.createChooser(shareIntent, "Export True Light Profile"))
            } catch (_: Exception) {
                Toast.makeText(this, "Profile JSON copied to clipboard", Toast.LENGTH_SHORT).show()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        })

        profileBody.addView(createOutlinedButton("Import Profile") {
            val input = EditText(this).apply {
                hint = "Paste .tlprofile JSON here"
                setTextColor(colOnSurface)
                setHintTextColor(colOnSurfaceVariant)
                textSize = 13f
                typeface = Typeface.MONOSPACE
                minLines = 5
                maxLines = 10
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                background = pillBg(colSurfaceContainer, 12, colOutlineVariant)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            val wrapper = FrameLayout(this).apply {
                setPadding(dp(20), dp(12), dp(20), dp(4))
                addView(input)
            }
            MaterialAlertDialogBuilder(this)
                .setTitle("Import Profile (.tlprofile)")
                .setView(wrapper)
                .setPositiveButton("Import") { _, _ ->
                    val raw = input.text.toString().trim()
                    if (raw.isEmpty()) {
                        Toast.makeText(this, "Paste a valid profile JSON first", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }
                    val ok = remotePrefs.importProfileJson(raw)
                    if (ok) {
                        syncUiFromPrefs()
                        refreshRamMonitor()
                        Toast.makeText(this, "Profile imported successfully", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Invalid profile JSON", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        })

        profileBody.addView(createOutlinedButton("Reset All Settings") {
            MaterialAlertDialogBuilder(this)
                .setTitle("Reset all settings?")
                .setMessage("Restores every keyboard preference to factory defaults. Your learned words and clipboard stay untouched.")
                .setPositiveButton("Reset All") { _, _ ->
                    remotePrefs.resetSection(KeyboardPrefs.SECTION_ALL)
                    syncUiFromPrefs()
                    refreshRamMonitor()
                    Toast.makeText(this, "All settings reset to defaults", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }.apply {
            setTextColor(colError)
            strokeColor = ColorStateList.valueOf(colError)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })

        col.addView(profileCard)

        return col
    }

    // =========================================================================
    // LIVE SYNC & TELEMETRY REFRESH
    // =========================================================================

    private fun snapHeightToStep(heightDp: Int): Int {
        val clamped = heightDp.coerceIn(KeyboardPrefs.MIN_HEIGHT_DP, KeyboardPrefs.MAX_HEIGHT_DP)
        val offset = clamped - KeyboardPrefs.MIN_HEIGHT_DP
        val snapped = ((offset + 2) / 5) * 5 + KeyboardPrefs.MIN_HEIGHT_DP
        return snapped.coerceIn(KeyboardPrefs.MIN_HEIGHT_DP, KeyboardPrefs.MAX_HEIGHT_DP)
    }

    private fun snapLongPressDelay(delayMs: Int): Int {
        val clamped = delayMs.coerceIn(KeyboardPrefs.MIN_LONG_PRESS_MS, KeyboardPrefs.MAX_LONG_PRESS_MS)
        val offset = clamped - KeyboardPrefs.MIN_LONG_PRESS_MS
        val snapped = ((offset + 10) / 20) * 20 + KeyboardPrefs.MIN_LONG_PRESS_MS
        return snapped.coerceIn(KeyboardPrefs.MIN_LONG_PRESS_MS, KeyboardPrefs.MAX_LONG_PRESS_MS)
    }

    private fun snapSoundVolume(volume: Int): Int {
        val clamped = volume.coerceIn(KeyboardPrefs.MIN_SOUND_VOLUME, KeyboardPrefs.MAX_SOUND_VOLUME)
        val offset = clamped - KeyboardPrefs.MIN_SOUND_VOLUME
        val snapped = ((offset + 2) / 5) * 5 + KeyboardPrefs.MIN_SOUND_VOLUME
        return snapped.coerceIn(KeyboardPrefs.MIN_SOUND_VOLUME, KeyboardPrefs.MAX_SOUND_VOLUME)
    }

    private fun refreshRamMonitor() {
        val stats = remotePrefs.getImeMemoryStats()
        val hasReading = stats.totalPssKb > 0
        val totalMb = stats.totalPssKb / 1024f
        val dalvikMb = stats.dalvikPssKb / 1024f
        val nativeMb = stats.nativePssKb / 1024f

        val totalStr = if (hasReading) String.format(Locale.US, "%.1f MB", totalMb) else "--.- MB"
        val pillMbStr = if (hasReading) "${totalMb.roundToInt()} MB" else "-- MB"

        // Top App Bar live RAM pill (always visible even when keyboard is open)
        if (stats.isKeyboardActive) {
            topRamPill.text = "● $pillMbStr • Active"
            topRamPill.background = pillBg(colOkBg, 100)
            topRamPill.setTextColor(colOkText)
        } else {
            topRamPill.text = "○ $pillMbStr • Standby"
            topRamPill.background = pillBg(colSurfaceContainer, 100, colOutlineVariant)
            topRamPill.setTextColor(colOnSurfaceVariant)
        }

        // Home card headline + inline status chip
        ramHeadlineView.text = totalStr
        if (stats.isKeyboardActive) {
            ramStatusChip.text = "Active"
            ramStatusChip.background = pillBg(colOkBg, 100)
            ramStatusChip.setTextColor(colOkText)
        } else {
            ramStatusChip.text = "Standby"
            ramStatusChip.background = pillBg(colSurfaceContainer, 100, colOutlineVariant)
            ramStatusChip.setTextColor(colOnSurfaceVariant)
        }

        if (hasReading) {
            ramHealthChip.visibility = View.VISIBLE
            when {
                totalMb < RAM_LIGHT_THRESHOLD_MB -> {
                    ramHealthChip.text = "Light"
                    ramHealthChip.background = pillBg(colOkBg, 100)
                    ramHealthChip.setTextColor(colOkText)
                }
                totalMb < RAM_NORMAL_THRESHOLD_MB -> {
                    ramHealthChip.text = "Normal"
                    ramHealthChip.background = pillBg(colSurfaceContainer, 100, colOutlineVariant)
                    ramHealthChip.setTextColor(colOnSurfaceVariant)
                }
                else -> {
                    ramHealthChip.text = "High"
                    ramHealthChip.background = pillBg(colWarnBg, 100)
                    ramHealthChip.setTextColor(colWarnText)
                }
            }
        } else {
            ramHealthChip.visibility = View.GONE
        }

        val sugStatus = if (remotePrefs.suggestionsEnabled) "On" else "Off"
        val clipStatus = if (remotePrefs.clipboardEnabled) "On" else "Off"
        ramFeatureSummaryView.text = "Suggestions: $sugStatus  •  Clipboard: $clipStatus"

        val pidText = if (stats.imePid > 0) stats.imePid.toString() else "--"
        ramDetailsTextView.text = if (hasReading) {
            String.format(
                Locale.US,
                "PSS %.1f MB • Heap %.1f MB • Native %.1f MB • PID %s",
                totalMb,
                dalvikMb,
                nativeMb,
                pidText
            )
        } else {
            "PSS -- MB • Heap -- MB • Native -- MB • PID $pidText"
        }
    }

    private fun refreshSetupStatus() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        val isEnabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        val isDefault = defaultIme.startsWith("$packageName/")

        if (isEnabled) {
            statusEnabledChip.text = "1. Enabled ✓"
            statusEnabledChip.background = pillBg(colOkBg, 100)
            statusEnabledChip.setTextColor(colOkText)
        } else {
            statusEnabledChip.text = "1. Not Enabled"
            statusEnabledChip.background = pillBg(colWarnBg, 100)
            statusEnabledChip.setTextColor(colWarnText)
        }

        if (isDefault) {
            statusDefaultChip.text = "2. Default IME ✓"
            statusDefaultChip.background = pillBg(colOkBg, 100)
            statusDefaultChip.setTextColor(colOkText)
        } else {
            statusDefaultChip.text = "2. Not Default"
            statusDefaultChip.background = pillBg(colWarnBg, 100)
            statusDefaultChip.setTextColor(colWarnText)
        }
    }

    private fun syncUiFromPrefs() {
        isSyncingUi = true
        try {
            refreshLanguagesList()
            updateThemePresetSelection(remotePrefs.themeMode)
            updateCssStatusChip()
            updateEnterLongPressSegments(remotePrefs.longPressEnterAction)
            updateEmojiModeSegments(remotePrefs.emojiButtonMode)
            updateOneHandedSegments(remotePrefs.oneHandedMode)
            updateClipAutoClearSegments(remotePrefs.clipboardAutoClearMinutes)
            updateHapticStrengthSegments(remotePrefs.hapticStrength, remotePrefs.hapticEnabled)
            updateSoundProfileSegments(remotePrefs.soundProfile)

            val snappedH = snapHeightToStep(remotePrefs.keyboardHeightDp)
            heightValueChip.text = "$snappedH dp"
            if (heightSlider.value.roundToInt() != snappedH) {
                heightSlider.value = snappedH.toFloat()
            }

            val snappedDelay = snapLongPressDelay(remotePrefs.longPressDelayMs)
            longPressDelayChip.text = "$snappedDelay ms"
            if (longPressDelaySlider.value.roundToInt() != snappedDelay) {
                longPressDelaySlider.value = snappedDelay.toFloat()
            }

            val snappedVol = snapSoundVolume(remotePrefs.soundVolume)
            soundVolumeChip.text = "${snappedVol}%"
            if (soundVolumeSlider.value.roundToInt() != snappedVol) {
                soundVolumeSlider.value = snappedVol.toFloat()
            }

            viToneValueView.text = if (remotePrefs.vietnameseModernTone) {
                "New style (hoà, hoè, thuý)"
            } else {
                "Old style (hòa, hòe, thúy)"
            }
            switchViAutoRestore.isChecked = remotePrefs.viAutoRestoreEnabled

            switchSuggestions.isChecked = remotePrefs.suggestionsEnabled
            switchAutoCorrect.isEnabled = remotePrefs.suggestionsEnabled
            switchAutoCorrect.isChecked = remotePrefs.autoCorrectEnabled
            switchAutoCaps.isChecked = remotePrefs.autoCapsEnabled
            switchDoubleSpace.isChecked = remotePrefs.doubleSpacePeriodEnabled
            switchSmartPunct.isChecked = remotePrefs.smartPunctuationEnabled
            switchBackspaceRecompose.isChecked = remotePrefs.backspaceRecomposeEnabled
            switchDynamicHitbox.isChecked = remotePrefs.dynamicHitboxEnabled
            switchClipboard.isChecked = remotePrefs.clipboardEnabled
            clipAutoClearContainer.visibility = if (remotePrefs.clipboardEnabled) View.VISIBLE else View.GONE
            switchScreenshotClipboard.isChecked = remotePrefs.screenshotClipboardEnabled

            switchLongPress.isChecked = remotePrefs.longPressSymbols
            switchSpaceGlide.isChecked = remotePrefs.spaceCursorGlideEnabled
            switchSpaceLongPressLang.isChecked = remotePrefs.spaceLongPressLangEnabled
            switchSwipeDeleteWord.isChecked = remotePrefs.swipeDeleteWordEnabled
            switchSnippetsEnabled.isChecked = remotePrefs.snippetsEnabled
            snippetsCountChip.text = "${SnippetManager.parse(remotePrefs.snippetsJson).size} shortcuts"
            switchKeymapEnabled.isChecked = remotePrefs.keymapEnabled
            keymapSummaryChip.text = buildKeymapSummaryText()
            switchFlickEnabled.isChecked = remotePrefs.flickEnabled
            val clampedFlick = remotePrefs.flickThresholdDp
                .coerceIn(KeyboardPrefs.MIN_FLICK_THRESHOLD_DP, KeyboardPrefs.MAX_FLICK_THRESHOLD_DP)
            flickThresholdChip.text = "$clampedFlick dp"
            if (flickThresholdSlider.value.roundToInt() != clampedFlick) {
                flickThresholdSlider.value = clampedFlick.toFloat()
            }
            updateSpaceSwipeSegments(remotePrefs.gestureSpaceSwipe)
            updateSwipeUpSegments(remotePrefs.gestureSwipeUp)
            updateSwipeDownSegments(remotePrefs.gestureSwipeDown)
            val clampedSens = remotePrefs.cursorSensitivityDp
                .coerceIn(KeyboardPrefs.MIN_CURSOR_SENSITIVITY_DP, KeyboardPrefs.MAX_CURSOR_SENSITIVITY_DP)
            cursorSensitivityChip.text = "$clampedSens dp"
            if (cursorSensitivitySlider.value.roundToInt() != clampedSens) {
                cursorSensitivitySlider.value = clampedSens.toFloat()
            }

            switchCustomCss.isChecked = remotePrefs.customCssEnabled
            switchKeyPopup.isChecked = remotePrefs.keyPopupEnabled
            switchKeypressAnim.isChecked = remotePrefs.keypressAnimationEnabled
            animOptionsContainer.visibility = if (remotePrefs.keypressAnimationEnabled) View.VISIBLE else View.GONE
            updateAnimPresetUi(remotePrefs.animPreset)
            val snappedAnimDur = snapAnimDuration(remotePrefs.animDurationMs)
            animDurationChip.text = "$snappedAnimDur ms"
            if (animDurationSlider.value.roundToInt() != snappedAnimDur) {
                animDurationSlider.value = snappedAnimDur.toFloat()
            }
            val snappedAnimDepth = snapAnimPercent(remotePrefs.animScaleDepth)
            animDepthChip.text = "${snappedAnimDepth}%"
            if (animDepthSlider.value.roundToInt() != snappedAnimDepth) {
                animDepthSlider.value = snappedAnimDepth.toFloat()
            }
            val snappedAnimBounce = snapAnimPercent(remotePrefs.animBounce)
            animBounceChip.text = "${snappedAnimBounce}%"
            if (animBounceSlider.value.roundToInt() != snappedAnimBounce) {
                animBounceSlider.value = snappedAnimBounce.toFloat()
            }
            switchAnimRipple.isChecked = remotePrefs.animRippleEnabled
            switchAnimPopupFade.isChecked = remotePrefs.animPopupFadeEnabled
            switchAnimPanelTransition.isChecked = remotePrefs.animPanelTransitionEnabled
            switchTopUtilityBar.isChecked = remotePrefs.showTopUtilityBar
            switchNumberRow.isChecked = remotePrefs.showNumberRow
            switchSettingsKey.isEnabled = remotePrefs.showTopUtilityBar
            switchSettingsKey.isChecked = remotePrefs.showSettingsKey
            switchSubLabels.isChecked = remotePrefs.showSubLabels
            switchCommaKey.isChecked = remotePrefs.showCommaKey
            switchPeriodKey.isChecked = remotePrefs.showPeriodKey
            updateIndividualKeysSummary()

            switchHaptic.isChecked = remotePrefs.hapticEnabled
            switchHapticOnRelease.isChecked = remotePrefs.hapticOnRelease
            switchHapticOnRelease.isEnabled = remotePrefs.hapticEnabled
            val clampedHapticDur = remotePrefs.hapticDurationMs.coerceIn(
                KeyboardPrefs.MIN_HAPTIC_DURATION_MS,
                KeyboardPrefs.MAX_HAPTIC_DURATION_MS
            )
            hapticDurationChip.text = "$clampedHapticDur ms"
            if (hapticDurationSlider.value.roundToInt() != clampedHapticDur) {
                hapticDurationSlider.value = clampedHapticDur.toFloat()
            }
            hapticDurationSlider.isEnabled = remotePrefs.hapticEnabled
            switchSound.isChecked = remotePrefs.soundEnabled
            soundOptionsContainer.visibility = if (remotePrefs.soundEnabled) View.VISIBLE else View.GONE
            switchAggressiveStandbyTrim.isChecked = remotePrefs.aggressiveStandbyTrimEnabled
        } finally {
            isSyncingUi = false
        }
    }

    private fun updateEnterLongPressSegments(action: Int) {
        val actions = intArrayOf(
            KeyboardPrefs.ENTER_LONG_PRESS_POPUP,
            KeyboardPrefs.ENTER_LONG_PRESS_EMOJI,
            KeyboardPrefs.ENTER_LONG_PRESS_NEWLINE,
            KeyboardPrefs.ENTER_LONG_PRESS_NONE
        )
        val idx = actions.indexOf(action).let { if (it >= 0) it else 0 }
        updateSegmentedControl(enterLongPressSegments, idx, enabled = true)
    }

    private fun updateSpaceSwipeSegments(action: Int) {
        val actions = intArrayOf(
            KeyboardPrefs.GESTURE_ACTION_NONE,
            KeyboardPrefs.GESTURE_ACTION_CURSOR,
            KeyboardPrefs.GESTURE_ACTION_SWITCH_LANG
        )
        val idx = actions.indexOf(action).let { if (it >= 0) it else 1 }
        updateSegmentedControl(spaceSwipeSegments, idx, enabled = true)
    }

    private fun updateSwipeUpSegments(action: Int) {
        val actions = intArrayOf(
            KeyboardPrefs.GESTURE_ACTION_NONE,
            KeyboardPrefs.GESTURE_ACTION_SHIFT,
            KeyboardPrefs.GESTURE_ACTION_CLIPBOARD,
            KeyboardPrefs.GESTURE_ACTION_EMOJI,
            KeyboardPrefs.GESTURE_ACTION_HIDE_KB
        )
        val idx = actions.indexOf(action).let { if (it >= 0) it else 0 }
        updateSegmentedControl(swipeUpSegments, idx, enabled = true)
    }

    private fun updateSwipeDownSegments(action: Int) {
        val actions = intArrayOf(
            KeyboardPrefs.GESTURE_ACTION_NONE,
            KeyboardPrefs.GESTURE_ACTION_SHIFT,
            KeyboardPrefs.GESTURE_ACTION_CLIPBOARD,
            KeyboardPrefs.GESTURE_ACTION_EMOJI,
            KeyboardPrefs.GESTURE_ACTION_HIDE_KB
        )
        val idx = actions.indexOf(action).let { if (it >= 0) it else 0 }
        updateSegmentedControl(swipeDownSegments, idx, enabled = true)
    }

    private fun updateEmojiModeSegments(mode: Int) {
        val modes = intArrayOf(
            KeyboardPrefs.EMOJI_BTN_TOP_BAR,
            KeyboardPrefs.EMOJI_BTN_BOTTOM_ROW,
            KeyboardPrefs.EMOJI_BTN_HIDDEN
        )
        val idx = modes.indexOf(mode).let { if (it >= 0) it else 0 }
        updateSegmentedControl(emojiModeSegments, idx, enabled = true)
    }

    private fun updateOneHandedSegments(mode: Int) {
        val modes = intArrayOf(
            KeyboardPrefs.ONE_HANDED_OFF,
            KeyboardPrefs.ONE_HANDED_LEFT,
            KeyboardPrefs.ONE_HANDED_RIGHT
        )
        val idx = modes.indexOf(mode).let { if (it >= 0) it else 0 }
        updateSegmentedControl(oneHandedSegments, idx, enabled = true)
    }

    private fun updateAnimPresetUi(preset: Int) {
        val idx = when (preset) {
            KeyboardPrefs.ANIM_PRESET_CRISP -> 0
            KeyboardPrefs.ANIM_PRESET_BOUNCY -> 1
            KeyboardPrefs.ANIM_PRESET_RIPPLE -> 2
            else -> -1
        }
        updateSegmentedControl(animPresetSegments, idx, enabled = true)
        animCustomChip.visibility = if (preset == KeyboardPrefs.ANIM_PRESET_CUSTOM) View.VISIBLE else View.GONE
    }

    private fun markAnimCustom() {
        if (isSyncingUi) return
        if (remotePrefs.animPreset != KeyboardPrefs.ANIM_PRESET_CUSTOM) {
            remotePrefs.animPreset = KeyboardPrefs.ANIM_PRESET_CUSTOM
        }
        updateAnimPresetUi(KeyboardPrefs.ANIM_PRESET_CUSTOM)
    }

    private fun applyAnimPresetFromUi(preset: Int) {
        val dur: Int
        val depth: Int
        val bounce: Int
        val ripple: Boolean
        val popupFade = true
        val panelTransition = true
        when (preset) {
            KeyboardPrefs.ANIM_PRESET_CRISP -> {
                dur = 85
                depth = 30
                bounce = 0
                ripple = false
            }
            KeyboardPrefs.ANIM_PRESET_RIPPLE -> {
                dur = 155
                depth = 35
                bounce = 15
                ripple = true
            }
            else -> {
                dur = 130
                depth = 55
                bounce = 55
                ripple = false
            }
        }
        remotePrefs.animPreset = preset
        remotePrefs.animDurationMs = dur
        remotePrefs.animScaleDepth = depth
        remotePrefs.animBounce = bounce
        remotePrefs.animRippleEnabled = ripple
        remotePrefs.animPopupFadeEnabled = popupFade
        remotePrefs.animPanelTransitionEnabled = panelTransition

        isSyncingUi = true
        try {
            updateAnimPresetUi(preset)
            animDurationChip.text = "$dur ms"
            animDurationSlider.value = dur.toFloat()
            animDepthChip.text = "${depth}%"
            animDepthSlider.value = depth.toFloat()
            animBounceChip.text = "${bounce}%"
            animBounceSlider.value = bounce.toFloat()
            switchAnimRipple.isChecked = ripple
            switchAnimPopupFade.isChecked = popupFade
            switchAnimPanelTransition.isChecked = panelTransition
        } finally {
            isSyncingUi = false
        }
    }

    private fun snapAnimDuration(ms: Int): Int {
        val clamped = ms.coerceIn(KeyboardPrefs.MIN_ANIM_DURATION_MS, KeyboardPrefs.MAX_ANIM_DURATION_MS)
        val steps = ((clamped - KeyboardPrefs.MIN_ANIM_DURATION_MS) / 5.0).roundToInt()
        return (KeyboardPrefs.MIN_ANIM_DURATION_MS + steps * 5)
            .coerceIn(KeyboardPrefs.MIN_ANIM_DURATION_MS, KeyboardPrefs.MAX_ANIM_DURATION_MS)
    }

    private fun snapAnimPercent(pct: Int): Int {
        val clamped = pct.coerceIn(0, 100)
        return ((clamped / 5.0).roundToInt() * 5).coerceIn(0, 100)
    }

    private fun updateClipAutoClearSegments(minutes: Int) {
        val options = intArrayOf(
            KeyboardPrefs.CLIP_AUTO_CLEAR_OFF,
            KeyboardPrefs.CLIP_AUTO_CLEAR_15M,
            KeyboardPrefs.CLIP_AUTO_CLEAR_30M,
            KeyboardPrefs.CLIP_AUTO_CLEAR_60M
        )
        val idx = options.indexOf(minutes).let { if (it >= 0) it else 0 }
        updateSegmentedControl(clipAutoClearSegments, idx, enabled = true)
    }

    private fun updateHapticStrengthSegments(strength: Int, hapticOn: Boolean) {
        val levels = intArrayOf(
            KeyboardPrefs.HAPTIC_LIGHT,
            KeyboardPrefs.HAPTIC_MEDIUM,
            KeyboardPrefs.HAPTIC_STRONG
        )
        val idx = levels.indexOf(strength).let { if (it >= 0) it else 1 }
        hapticStrengthContainer.alpha = if (hapticOn) 1f else 0.42f
        updateSegmentedControl(hapticStrengthSegments, idx, enabled = hapticOn)
        if (::switchHapticOnRelease.isInitialized) {
            switchHapticOnRelease.isEnabled = hapticOn
        }
        if (::hapticDurationSlider.isInitialized) {
            hapticDurationSlider.isEnabled = hapticOn
        }
    }

    private fun launchDocumentPicker(mimeTypes: Array<String>, onPicked: (Uri) -> Unit) {
        pendingUriCallback = onPicked
        try {
            openDocumentLauncher.launch(mimeTypes)
        } catch (_: Throwable) {
            pendingUriCallback = null
            Toast.makeText(this, "No document picker available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateSoundProfileSegments(profile: Int) {
        val profiles = intArrayOf(
            KeyboardPrefs.SOUND_PROFILE_SOFT,
            KeyboardPrefs.SOUND_PROFILE_THOCK,
            KeyboardPrefs.SOUND_PROFILE_POP
        )
        val idx = profiles.indexOf(profile).let { if (it >= 0) it else 0 }
        updateSegmentedControl(soundProfileSegments, idx, enabled = true)
    }

    private fun updateIndividualKeysSummary() {
        var enabledCount = 0
        if (switchTopUtilityBar.isChecked && switchSettingsKey.isChecked) enabledCount++
        if (switchSubLabels.isChecked) enabledCount++
        if (switchCommaKey.isChecked) enabledCount++
        if (switchPeriodKey.isChecked) enabledCount++
        val arrow = if (isIndividualKeysExpanded) "▴" else "▾"
        individualKeysSummaryChip.text = "$enabledCount/4 $arrow"
    }

    private fun updateThemePresetSelection(selectedMode: Int) {
        val active = selectedMode.coerceIn(0, themePresetCards.lastIndex)
        for (i in themePresetCards.indices) {
            val isSelected = (i == active)
            val card = themePresetCards[i]
            if (isSelected) {
                card.setCardBackgroundColor(colPrimaryContainer)
                card.strokeColor = colPrimary
                card.strokeWidth = dp(2)
                themePresetTitles[i].setTextColor(colOnPrimaryContainer)
                themePresetSubtitles[i].setTextColor(colOnPrimaryContainer)
            } else {
                card.setCardBackgroundColor(colSurfaceContainer)
                card.strokeColor = colOutlineVariant
                card.strokeWidth = dp(1)
                themePresetTitles[i].setTextColor(colOnSurface)
                themePresetSubtitles[i].setTextColor(colOnSurfaceVariant)
            }
        }
    }

    private fun updateCssStatusChip() {
        if (remotePrefs.customCssEnabled) {
            cssStatusChip.text = "Active"
            cssStatusChip.background = pillBg(colOkBg, 100)
            cssStatusChip.setTextColor(colOkText)
        } else {
            cssStatusChip.text = "Off"
            cssStatusChip.background = pillBg(colSurfaceContainer, 100, colOutlineVariant)
            cssStatusChip.setTextColor(colOnSurfaceVariant)
        }
    }

    private fun refreshLanguagesList() {
        LanguageRegistry.reloadInstalledPacks(this)
        languagesContainer.removeAllViews()
        val enabledIds = remotePrefs.enabledLanguages
        val activeId = remotePrefs.activeLanguageId
        var hasVietnamese = false

        for (id in enabledIds) {
            val spec = LanguageRegistry.getById(id, this)
            if (spec.isVietnamese()) hasVietnamese = true
            val isActive = (spec.id == activeId)
            val hasCustomDict = remotePrefs.hasCustomDictionary(spec.dictKey)
            val hasPackDict = spec.isDownloadedPack && remotePrefs.hasPackDictionary(spec.dictKey)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(
                    if (isActive) colPrimaryContainer else colSurfaceContainer,
                    14,
                    if (isActive) colPrimary else Color.TRANSPARENT
                )
                setPadding(dp(14), dp(11), dp(10), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(8)
                }
                setOnClickListener {
                    remotePrefs.activeLanguageId = spec.id
                    refreshLanguagesList()
                    Toast.makeText(this@SettingsActivity, "Active: ${spec.displayName}", Toast.LENGTH_SHORT).show()
                }
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            infoCol.addView(TextView(this).apply {
                text = spec.displayName
                textSize = 14.5f
                typeface = Typeface.create("sans-serif-medium", if (isActive) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (isActive) colOnPrimaryContainer else colOnSurface)
            })
            val subtitleText = buildString {
                append(spec.nativeName)
                if (spec.isDownloadedPack) append(" • Pack")
                if (hasPackDict) append(" • Pack dict")
                if (hasCustomDict) append(" • Custom dict")
            }
            infoCol.addView(TextView(this).apply {
                text = subtitleText
                textSize = 12f
                setTextColor(if (isActive) colOnPrimaryContainer else colOnSurfaceVariant)
            })
            row.addView(infoCol)

            val badgeLabel = when {
                spec.isDownloadedPack -> "Pack"
                hasCustomDict -> "Custom dict"
                else -> null
            }
            if (badgeLabel != null) {
                row.addView(
                    createChip(
                        badgeLabel,
                        if (isActive) colSurfaceLow else colSecondaryContainer,
                        if (isActive) colOnSurface else colOnSecondaryContainer
                    ).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            marginEnd = if (isActive || enabledIds.size > 1) dp(6) else 0
                        }
                    }
                )
            }

            if (isActive) {
                row.addView(createChip("Active", colPrimary, colOnPrimary).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = if (enabledIds.size > 1) dp(6) else 0
                    }
                })
            }

            if (enabledIds.size > 1) {
                row.addView(TextView(this).apply {
                    text = "✕"
                    textSize = 16f
                    setTextColor(if (isActive) colOnPrimaryContainer else colOnSurfaceVariant)
                    setPadding(dp(10), dp(4), dp(8), dp(4))
                    setOnClickListener {
                        remotePrefs.removeLanguage(spec.id)
                        refreshLanguagesList()
                        refreshRamMonitor()
                    }
                })
            }

            languagesContainer.addView(row)
        }

        viOptionsPanel.visibility = if (hasVietnamese) View.VISIBLE else View.GONE
    }

    // =========================================================================
    // MATERIAL 3 DIALOGS & ACTIONS
    // =========================================================================

    private fun showImportOptionsDialog() {
        val options = arrayOf(
            "Language Pack (.tlpack)",
            "Wordlist Dictionary (.txt)"
        )
        MaterialAlertDialogBuilder(this)
            .setTitle("Import Offline File")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> launchPackImportPicker()
                    1 -> showImportDictionaryLanguagePicker()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun launchPackImportPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, REQ_IMPORT_PACK)
    }

    private fun importLanguagePackFromUri(uri: Uri) {
        val dlDir = File(cacheDir, "pack_dl").apply { mkdirs() }
        val tmpFile = File(dlDir, "import_${System.currentTimeMillis()}.tlpack")
        Thread {
            val result = try {
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@Thread runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this, "Import failed: Unable to open file", Toast.LENGTH_LONG).show()
                    }
                }
                remotePrefs.installLanguagePack(tmpFile, autoEnable = true)
            } catch (e: Exception) {
                RemotePrefsClient.PackInstallResult(
                    success = false,
                    packId = null,
                    displayName = null,
                    error = e.message ?: "Import failed"
                )
            } finally {
                runCatching { tmpFile.delete() }
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                LanguageRegistry.reloadInstalledPacks(this)
                refreshLanguagesList()
                refreshRamMonitor()
                if (result.success) {
                    val name = result.displayName ?: result.packId ?: "Language pack"
                    Toast.makeText(this, "Installed $name", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(
                        this,
                        "Import failed: ${result.error ?: "Invalid .tlpack archive"}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }.start()
    }

    private fun showVietnameseToneDialog() {
        val options = arrayOf(
            "Old style (hòa, hòe, thúy)",
            "New style (hoà, hoè, thuý)"
        )
        val current = if (remotePrefs.vietnameseModernTone) 1 else 0
        MaterialAlertDialogBuilder(this)
            .setTitle("Vietnamese Tone Placement")
            .setSingleChoiceItems(options, current) { dialog, which ->
                remotePrefs.vietnameseModernTone = (which == 1)
                syncUiFromPrefs()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showImportDictionaryLanguagePicker() {
        val enabledSpecs = remotePrefs.enabledLanguages.map { LanguageRegistry.getById(it, this) }
        val labels = enabledSpecs.map { "${it.displayName} [${it.dictKey}]" }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("Import Offline Wordlist (.txt) for:")
            .setItems(labels) { _, which ->
                pendingImportDictKey = enabledSpecs[which].dictKey
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "text/plain"
                }
                startActivityForResult(intent, REQ_IMPORT_DICT)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun importDictionaryFromUri(uri: Uri, dictKey: String) {
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                val count = remotePrefs.importDictionary(dictKey, text)
                refreshLanguagesList()
                refreshRamMonitor()
                Toast.makeText(this, "Imported $count words for [$dictKey]", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Import failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun checkAndInstallUpdate(triggerButton: MaterialButton) {
        val currentVer = getAppVersionName()
        triggerButton.isEnabled = false
        triggerButton.text = "Checking..."

        Thread {
            val result = GitHubUpdater.checkLatestRelease(currentVer)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                triggerButton.isEnabled = true
                triggerButton.text = "Check for Updates"

                when (result) {
                    is GitHubUpdater.CheckResult.UpdateAvailable -> {
                        val rel = result.release
                        val asset = rel.apkAsset
                        val sizeText = if (asset != null && asset.sizeBytes > 0) {
                            String.format(Locale.US, "%.2f MB", asset.sizeBytes / (1024f * 1024f))
                        } else {
                            "Unknown size"
                        }
                        val notesPreview = rel.notes.ifBlank { "Bug fixes and improvements." }.take(600)
                        val msg = "New version ${rel.tagName} available (current: v$currentVer)\n" +
                            "Package: ${asset?.name ?: "No APK"} ($sizeText)\n\n$notesPreview"

                        val builder = MaterialAlertDialogBuilder(this)
                            .setTitle("Update Available: ${rel.title}")
                            .setMessage(msg)
                            .setNegativeButton("Later", null)
                            .setNeutralButton("Browser") { _, _ -> openGitHubReleases() }

                        if (asset != null) {
                            builder.setPositiveButton("Download & Install") { _, _ ->
                                startApkDownloadAndInstall(rel)
                            }
                        }
                        builder.show()
                    }
                    is GitHubUpdater.CheckResult.UpToDate -> {
                        MaterialAlertDialogBuilder(this)
                            .setTitle("You're up to date")
                            .setMessage("True Light v${result.currentVersion} is the latest release (GitHub latest: ${result.latestTag}).")
                            .setPositiveButton("OK", null)
                            .setNeutralButton("View Releases") { _, _ -> openGitHubReleases() }
                            .show()
                    }
                    is GitHubUpdater.CheckResult.Error -> {
                        MaterialAlertDialogBuilder(this)
                            .setTitle("Update Check Failed")
                            .setMessage("${result.message}\n\nYou can still check GitHub Releases manually in your browser.")
                            .setPositiveButton("Open Browser") { _, _ -> openGitHubReleases() }
                            .setNegativeButton("Close", null)
                            .show()
                    }
                }
            }
        }.start()
    }

    private fun startApkDownloadAndInstall(release: GitHubUpdater.ReleaseInfo) {
        val progressBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(16), dp(22), dp(12))
        }
        val statusText = TextView(this).apply {
            text = "Downloading ${release.apkAsset?.name ?: "update"}..."
            textSize = 13.5f
            setTextColor(colOnSurface)
            setPadding(0, 0, 0, dp(10))
        }
        val progressBar = LinearProgressIndicator(this).apply {
            max = 100
            progress = 0
            isIndeterminate = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        progressBox.addView(statusText)
        progressBox.addView(progressBar)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Downloading ${release.tagName}")
            .setView(progressBox)
            .setCancelable(false)
            .show()

        Thread {
            val dl = GitHubUpdater.downloadAndVerify(this, release) { read, total ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (total > 0) {
                        val pct = ((read * 100) / total).toInt().coerceIn(0, 100)
                        if (progressBar.isIndeterminate) progressBar.isIndeterminate = false
                        progressBar.progress = pct
                        statusText.text = String.format(
                            Locale.US,
                            "Downloading... %d%% (%.2f / %.2f MB)",
                            pct,
                            read / (1024f * 1024f),
                            total / (1024f * 1024f)
                        )
                    } else {
                        statusText.text = String.format(Locale.US, "Downloading... %.2f MB", read / (1024f * 1024f))
                    }
                }
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dialog.dismiss()
                when (dl) {
                    is GitHubUpdater.DownloadResult.Ready -> {
                        val shaNote = if (dl.shaVerified) " (SHA-256 verified ✓)" else ""
                        val launched = GitHubUpdater.launchApkInstaller(this, dl.apkFile)
                        if (launched) {
                            Toast.makeText(this, "Installing ${release.tagName}$shaNote", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(
                                this,
                                "Allow 'Install unknown apps' for True Light, then tap Check for Updates again",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    is GitHubUpdater.DownloadResult.Error -> {
                        MaterialAlertDialogBuilder(this)
                            .setTitle("Download Failed")
                            .setMessage(dl.message)
                            .setPositiveButton("Open Browser") { _, _ -> openGitHubReleases() }
                            .setNegativeButton("Close", null)
                            .show()
                    }
                }
            }
        }.start()
    }

    private fun openGitHubReleases() {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(KeyboardPrefs.GITHUB_RELEASES_URL))
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "No browser found to open GitHub Releases", Toast.LENGTH_SHORT).show()
        }
    }
}
