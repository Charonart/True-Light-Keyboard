package com.truelight.ime.settings

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.NestedScrollView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.truelight.ime.config.RemotePrefsClient
import com.truelight.ime.lang.LanguagePackManager
import com.truelight.ime.lang.LanguageRegistry
import com.truelight.ime.lang.LanguageSpec
import java.util.Locale

/**
 * Material Design 3 Language Store Bottom Sheet for built-in languages and downloadable `.tlpack` packs.
 * Runs strictly in the isolated `:settings` process (adds 0 bytes to `TrueLightIME`).
 */
object LanguageStoreSheet {

    private val FILTER_TABS = arrayOf("All", "Built-in", "Europe", "Asia", "Middle East")

    fun show(
        activity: AppCompatActivity,
        remotePrefs: RemotePrefsClient,
        onLanguagesChanged: () -> Unit,
        onRequestOfflineImport: () -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        StoreController(activity, remotePrefs, onLanguagesChanged, onRequestOfflineImport).show()
    }

    private class StoreController(
        private val activity: AppCompatActivity,
        private val remotePrefs: RemotePrefsClient,
        private val onLanguagesChanged: () -> Unit,
        private val onRequestOfflineImport: () -> Unit
    ) {
        private val density = activity.resources.displayMetrics.density
        private val mainHandler = Handler(Looper.getMainLooper())
        private val dialog = BottomSheetDialog(activity)

        private val isNight = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        private val colSurface = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorSurface,
            if (isNight) 0xFF111318.toInt() else 0xFFF8F9FC.toInt()
        )
        private val colSurfaceLow = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorSurfaceContainerLow,
            if (isNight) 0xFF191C22.toInt() else 0xFFFFFFFF.toInt()
        )
        private val colSurfaceContainer = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorSurfaceContainer,
            if (isNight) 0xFF1F2229.toInt() else 0xFFF0F3F8.toInt()
        )
        private val colOnSurface = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorOnSurface,
            if (isNight) 0xFFE4E7EE.toInt() else 0xFF191C20.toInt()
        )
        private val colOnSurfaceVariant = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorOnSurfaceVariant,
            if (isNight) 0xFFC2C7D0.toInt() else 0xFF44474F.toInt()
        )
        private val colPrimary = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorPrimary,
            if (isNight) 0xFFA8C7FA.toInt() else 0xFF1A66E8.toInt()
        )
        private val colOnPrimary = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorOnPrimary,
            if (isNight) 0xFF062E6F.toInt() else 0xFFFFFFFF.toInt()
        )
        private val colPrimaryContainer = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorPrimaryContainer,
            if (isNight) 0xFF0842A0.toInt() else 0xFFD8E6FF.toInt()
        )
        private val colOnPrimaryContainer = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorOnPrimaryContainer,
            if (isNight) 0xFFD3E3FD.toInt() else 0xFF041E49.toInt()
        )
        private val colSecondaryContainer = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorSecondaryContainer,
            if (isNight) 0xFF334055.toInt() else 0xFFE0E8F6.toInt()
        )
        private val colOnSecondaryContainer = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorOnSecondaryContainer,
            if (isNight) 0xFFD8E4F8.toInt() else 0xFF15253B.toInt()
        )
        private val colOutlineVariant = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorOutlineVariant,
            if (isNight) 0xFF3A3F4A.toInt() else 0xFFD3D8E0.toInt()
        )
        private val colError = MaterialColors.getColor(
            activity, com.google.android.material.R.attr.colorError,
            if (isNight) 0xFFF2B8B5.toInt() else 0xFFB3261E.toInt()
        )

        private val colOkBg = if (isNight) 0xFF1A3A2A.toInt() else 0xFFE3F5E9.toInt()
        private val colOkText = if (isNight) 0xFF81C784.toInt() else 0xFF137333.toInt()
        private val colWarnBg = if (isNight) 0xFF3E2C14.toInt() else 0xFFFEF2DF.toInt()
        private val colWarnText = if (isNight) 0xFFFFB74D.toInt() else 0xFFB06000.toInt()

        private var selectedFilter = "All"
        private var searchQuery = ""
        private var isCatalogLoading = true
        private var isOfflineFallback = false
        private var catalogPacks: List<LanguagePackDownloader.CatalogPack> = LanguagePackDownloader.FALLBACK_CATALOG

        private var downloadingPackId: String? = null
        private var downloadProgressPct: Int = 0
        private var downloadIndeterminate: Boolean = true
        private var activeProgressBar: LinearProgressIndicator? = null
        private var activeProgressLabel: TextView? = null

        private lateinit var countChip: TextView
        private lateinit var filterChips: Array<TextView>
        private lateinit var contentColumn: LinearLayout

        private fun dp(v: Int): Int = (v * density).toInt()

        private fun pillBg(bg: Int, radiusDp: Int = 100, stroke: Int = Color.TRANSPARENT): GradientDrawable {
            return GradientDrawable().apply {
                setColor(bg)
                cornerRadius = dp(radiusDp).toFloat()
                if (stroke != Color.TRANSPARENT) {
                    setStroke(dp(1), stroke)
                }
            }
        }

        fun show() {
            val maxSheetH = (activity.resources.displayMetrics.heightPixels * 0.88f).toInt()
            val sheetRoot = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    setColor(colSurface)
                    val r = dp(26).toFloat()
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                }
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    maxSheetH
                )
            }

            // Drag handle
            val handleWrap = LinearLayout(activity).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(6))
            }
            handleWrap.addView(View(activity).apply {
                background = pillBg(colOutlineVariant, 100)
                alpha = 0.85f
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(4))
            })
            sheetRoot.addView(handleWrap)

            // Header
            val header = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(20), dp(4), dp(16), dp(12))
            }
            header.addView(TextView(activity).apply {
                text = "Language Packs"
                textSize = 20f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                letterSpacing = -0.015f
                setTextColor(colOnSurface)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = dp(10)
                }
            })
            countChip = createBadgeChip(
                "${LanguageRegistry.BUILT_IN_LANGUAGES.size} built-in • ${catalogPacks.size} packs",
                colPrimaryContainer,
                colOnPrimaryContainer
            )
            header.addView(countChip)
            header.addView(View(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            })
            header.addView(TextView(activity).apply {
                text = "×"
                textSize = 19f
                gravity = Gravity.CENTER
                setTextColor(colOnSurfaceVariant)
                background = pillBg(colSurfaceContainer, 100)
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                setOnClickListener { dialog.dismiss() }
            })
            sheetRoot.addView(header)

            // Search bar
            sheetRoot.addView(buildSearchBar())

            // Horizontal filter chips
            sheetRoot.addView(buildFilterChipsBar())

            // Divider below pinned controls
            sheetRoot.addView(View(activity).apply {
                setBackgroundColor(colOutlineVariant)
                alpha = 0.45f
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
            })

            // Scrollable content body
            val scroll = NestedScrollView(activity).apply {
                isVerticalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }
            contentColumn = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(20))
            }
            scroll.addView(contentColumn)
            sheetRoot.addView(scroll)

            // Pinned bottom offline import bar
            sheetRoot.addView(View(activity).apply {
                setBackgroundColor(colOutlineVariant)
                alpha = 0.45f
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
            })
            val footer = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(colSurface)
                setPadding(dp(16), dp(10), dp(16), dp(14))
            }
            val btnOfflineImport = MaterialButton(
                activity,
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                text = "Import .tlpack File (Offline)"
                isAllCaps = false
                cornerRadius = dp(14)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    dialog.dismiss()
                    onRequestOfflineImport()
                }
            }
            footer.addView(btnOfflineImport)
            sheetRoot.addView(footer)

            updateFilterChipsUi()
            renderLists()

            dialog.setContentView(sheetRoot)
            dialog.setOnShowListener {
                val bottomSheet = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                if (bottomSheet != null) {
                    bottomSheet.setBackgroundColor(Color.TRANSPARENT)
                    val behavior = BottomSheetBehavior.from(bottomSheet)
                    behavior.peekHeight = maxSheetH
                    behavior.state = BottomSheetBehavior.STATE_EXPANDED
                    behavior.skipCollapsed = true
                }
            }
            dialog.show()

            fetchCatalogAsync()
        }

        private fun buildSearchBar(): View {
            val searchWrap = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(colSurfaceContainer, 100, colOutlineVariant)
                setPadding(dp(14), dp(4), dp(10), dp(4))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    leftMargin = dp(16)
                    rightMargin = dp(16)
                    bottomMargin = dp(10)
                }
            }

            searchWrap.addView(ImageView(activity).apply {
                setImageResource(android.R.drawable.ic_menu_search)
                setColorFilter(colOnSurfaceVariant)
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                    marginEnd = dp(8)
                }
            })

            val clearBtn = TextView(activity).apply {
                text = "×"
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(colOnSurfaceVariant)
                visibility = View.GONE
                setPadding(dp(8), dp(2), dp(8), dp(2))
            }

            val editSearch = EditText(activity).apply {
                hint = "Search English or native name..."
                setHintTextColor(colOnSurfaceVariant)
                setTextColor(colOnSurface)
                textSize = 14f
                background = null
                isSingleLine = true
                imeOptions = EditorInfo.IME_ACTION_SEARCH
                setPadding(0, dp(7), 0, dp(7))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        val next = s?.toString()?.trim().orEmpty()
                        clearBtn.visibility = if (next.isEmpty()) View.GONE else View.VISIBLE
                        if (next != searchQuery) {
                            searchQuery = next
                            renderLists()
                        }
                    }
                    override fun afterTextChanged(s: Editable?) {}
                })
            }

            clearBtn.setOnClickListener {
                editSearch.setText("")
            }

            searchWrap.addView(editSearch)
            searchWrap.addView(clearBtn)
            return searchWrap
        }

        private fun buildFilterChipsBar(): View {
            val scroll = HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(12)
                }
            }
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(16), 0, dp(16), 0)
            }
            filterChips = Array(FILTER_TABS.size) { idx ->
                val label = FILTER_TABS[idx]
                TextView(activity).apply {
                    text = label
                    textSize = 12.5f
                    setPadding(dp(14), dp(7), dp(14), dp(7))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        if (idx < FILTER_TABS.lastIndex) marginEnd = dp(8)
                    }
                    setOnClickListener {
                        if (selectedFilter != label) {
                            selectedFilter = label
                            updateFilterChipsUi()
                            renderLists()
                        }
                    }
                }.also { row.addView(it) }
            }
            scroll.addView(row)
            return scroll
        }

        private fun updateFilterChipsUi() {
            for (i in FILTER_TABS.indices) {
                val chip = filterChips[i]
                val active = (FILTER_TABS[i] == selectedFilter)
                if (active) {
                    chip.background = pillBg(colPrimaryContainer, 100, colPrimary)
                    chip.setTextColor(colOnPrimaryContainer)
                    chip.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                } else {
                    chip.background = pillBg(colSurfaceContainer, 100, colOutlineVariant)
                    chip.setTextColor(colOnSurfaceVariant)
                    chip.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                }
            }
        }

        private fun fetchCatalogAsync() {
            isCatalogLoading = true
            renderLists()
            Thread {
                val result = LanguagePackDownloader.fetchCatalog()
                mainHandler.post {
                    if (!dialog.isShowing || activity.isFinishing || activity.isDestroyed) return@post
                    isCatalogLoading = false
                    when (result) {
                        is LanguagePackDownloader.CatalogResult.Success -> {
                            catalogPacks = result.packs
                            isOfflineFallback = result.fromFallback
                        }
                        is LanguagePackDownloader.CatalogResult.Error -> {
                            catalogPacks = LanguagePackDownloader.FALLBACK_CATALOG
                            isOfflineFallback = true
                        }
                    }
                    countChip.text = "${LanguageRegistry.BUILT_IN_LANGUAGES.size} built-in • ${catalogPacks.size} packs"
                    renderLists()
                }
            }.start()
        }

        private fun renderLists() {
            activeProgressBar = null
            activeProgressLabel = null
            contentColumn.removeAllViews()

            val enabledSet = remotePrefs.enabledLanguages.toSet()
            val activeId = remotePrefs.activeLanguageId
            val queryLower = searchQuery.lowercase(Locale.US)

            val builtInMatches = if (selectedFilter == "Middle East") {
                emptyList()
            } else {
                LanguageRegistry.BUILT_IN_LANGUAGES.filter { spec ->
                    matchesBuiltInFilter(spec, selectedFilter) && matchesQuery(
                        queryLower,
                        spec.displayName,
                        spec.nativeName,
                        spec.shortCode,
                        spec.id
                    )
                }
            }

            val packMatches = if (selectedFilter == "Built-in") {
                emptyList()
            } else {
                catalogPacks.filter { pack ->
                    matchesPackFilter(pack, selectedFilter) && matchesQuery(
                        queryLower,
                        pack.displayName,
                        pack.nativeName,
                        pack.shortCode,
                        pack.id
                    )
                }
            }

            var renderedSections = 0

            // Section 1: Built-in Languages
            if (builtInMatches.isNotEmpty()) {
                renderedSections++
                contentColumn.addView(createSectionHeader("Built-in Languages"))
                for (i in builtInMatches.indices) {
                    val spec = builtInMatches[i]
                    contentColumn.addView(
                        buildBuiltInRow(
                            spec = spec,
                            isEnabled = spec.id in enabledSet,
                            isActive = spec.id == activeId,
                            bottomMarginDp = if (i < builtInMatches.lastIndex) 8 else 16
                        )
                    )
                }
            }

            // Section 2: Downloadable Packs (.tlpack)
            if (selectedFilter != "Built-in") {
                renderedSections++
                contentColumn.addView(createSectionHeader("Downloadable Packs (.tlpack)"))

                if (isCatalogLoading) {
                    contentColumn.addView(buildLoadingCatalogRow())
                } else if (isOfflineFallback) {
                    contentColumn.addView(buildOfflineBanner())
                }

                if (packMatches.isEmpty() && !isCatalogLoading) {
                    contentColumn.addView(buildEmptyMessage("No downloadable packs match \"$searchQuery\"."))
                } else {
                    for (i in packMatches.indices) {
                        val pack = packMatches[i]
                        contentColumn.addView(
                            buildPackRow(
                                pack = pack,
                                enabledSet = enabledSet,
                                activeId = activeId,
                                bottomMarginDp = if (i < packMatches.lastIndex) 8 else 0
                            )
                        )
                    }
                }
            }

            if (renderedSections == 0 || (builtInMatches.isEmpty() && packMatches.isEmpty() && !isCatalogLoading)) {
                if (renderedSections == 0) {
                    contentColumn.addView(buildEmptyMessage("No languages match \"$searchQuery\"."))
                }
            }
        }

        private fun matchesBuiltInFilter(spec: LanguageSpec, filter: String): Boolean {
            return when (filter) {
                "All", "Built-in" -> true
                "Europe" -> spec.id in setOf("en_us", "fr_azerty", "de_qwertz", "es_qwerty", "ru_cyrillic")
                "Asia" -> spec.id in setOf("vi_telex", "vi_vni", "ko_hangul")
                else -> false
            }
        }

        private fun matchesPackFilter(pack: LanguagePackDownloader.CatalogPack, filter: String): Boolean {
            return when (filter) {
                "All" -> true
                "Built-in" -> false
                else -> pack.region.equals(filter, ignoreCase = true)
            }
        }

        private fun matchesQuery(
            queryLower: String,
            displayName: String,
            nativeName: String,
            shortCode: String,
            id: String
        ): Boolean {
            if (queryLower.isEmpty()) return true
            return displayName.lowercase(Locale.US).contains(queryLower) ||
                nativeName.lowercase(Locale.US).contains(queryLower) ||
                shortCode.lowercase(Locale.US).contains(queryLower) ||
                id.lowercase(Locale.US).contains(queryLower)
        }

        private fun createSectionHeader(title: String): TextView {
            return TextView(activity).apply {
                text = title
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(colOnSurfaceVariant)
                setPadding(dp(2), 0, 0, dp(8))
            }
        }

        private fun buildLoadingCatalogRow(): View {
            val box = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = pillBg(colSurfaceContainer, 14)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(10)
                }
            }
            box.addView(TextView(activity).apply {
                text = "Checking online language pack catalog..."
                textSize = 12.5f
                setTextColor(colOnSurfaceVariant)
                setPadding(0, 0, 0, dp(6))
            })
            box.addView(LinearProgressIndicator(activity).apply {
                isIndeterminate = true
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            })
            return box
        }

        private fun buildOfflineBanner(): View {
            val banner = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(colWarnBg, 14)
                setPadding(dp(14), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(10)
                }
            }
            banner.addView(TextView(activity).apply {
                text = "Offline — showing built-in catalog. Connect to download packs or import .tlpack below."
                textSize = 12.5f
                setTextColor(colWarnText)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(8)
                }
            })
            banner.addView(createClickablePill("Retry", colSurfaceLow, colWarnText) {
                fetchCatalogAsync()
            })
            return banner
        }

        private fun buildEmptyMessage(msg: String): View {
            return TextView(activity).apply {
                text = msg
                textSize = 13.5f
                gravity = Gravity.CENTER
                setTextColor(colOnSurfaceVariant)
                setPadding(dp(16), dp(20), dp(16), dp(20))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
        }

        private fun buildBuiltInRow(
            spec: LanguageSpec,
            isEnabled: Boolean,
            isActive: Boolean,
            bottomMarginDp: Int
        ): View {
            val card = MaterialCardView(activity).apply {
                radius = dp(16).toFloat()
                cardElevation = 0f
                strokeWidth = dp(1)
                strokeColor = if (isActive) colPrimary else colOutlineVariant
                setCardBackgroundColor(colSurfaceLow)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(bottomMarginDp)
                }
            }

            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(11), dp(12), dp(11))
            }

            val infoCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(10)
                }
            }
            infoCol.addView(TextView(activity).apply {
                text = spec.displayName
                textSize = 14.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurface)
            })
            infoCol.addView(TextView(activity).apply {
                text = "${spec.nativeName} • Built-in"
                textSize = 12f
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(2), 0, 0)
            })
            row.addView(infoCol)

            when {
                isActive -> {
                    row.addView(createBadgeChip("Active", colPrimary, colOnPrimary))
                }
                isEnabled -> {
                    row.addView(createClickablePill("Added", colOkBg, colOkText) {
                        remotePrefs.activeLanguageId = spec.id
                        onLanguagesChanged()
                        renderLists()
                        Toast.makeText(activity, "Active: ${spec.displayName}", Toast.LENGTH_SHORT).show()
                    })
                }
                else -> {
                    row.addView(createClickablePill("Add", colSecondaryContainer, colOnSecondaryContainer) {
                        remotePrefs.addLanguage(spec.id)
                        remotePrefs.activeLanguageId = spec.id
                        onLanguagesChanged()
                        renderLists()
                        Toast.makeText(activity, "Added ${spec.displayName}", Toast.LENGTH_SHORT).show()
                    })
                }
            }

            card.addView(row)
            return card
        }

        private fun buildPackRow(
            pack: LanguagePackDownloader.CatalogPack,
            enabledSet: Set<String>,
            activeId: String,
            bottomMarginDp: Int
        ): View {
            val isInstalled = LanguagePackManager.isPackInstalled(activity, pack.id)
            val installedVer = if (isInstalled) LanguagePackManager.getInstalledPackVersion(activity, pack.id) else 0
            val hasUpdate = isInstalled && pack.packVersion > installedVer
            val isEnabled = pack.id in enabledSet
            val isActive = pack.id == activeId
            val isDownloadingThis = downloadingPackId == pack.id
            val anotherDownloadBusy = downloadingPackId != null && !isDownloadingThis

            val card = MaterialCardView(activity).apply {
                radius = dp(16).toFloat()
                cardElevation = 0f
                strokeWidth = dp(1)
                strokeColor = if (isActive) colPrimary else colOutlineVariant
                setCardBackgroundColor(colSurfaceLow)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(bottomMarginDp)
                }
            }

            val container = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(11), dp(12), dp(11))
            }

            val topRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val infoCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(10)
                }
            }
            infoCol.addView(TextView(activity).apply {
                text = pack.displayName
                textSize = 14.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(colOnSurface)
            })
            val sizeKb = ((pack.sizeBytes + 512L) / 1024L).coerceAtLeast(1L)
            val dictSuffix = if (pack.hasDictionary) " • Dict" else ""
            infoCol.addView(TextView(activity).apply {
                text = "${pack.nativeName} • ${pack.region} • $sizeKb KB$dictSuffix"
                textSize = 12f
                setTextColor(colOnSurfaceVariant)
                setPadding(0, dp(2), 0, 0)
            })
            topRow.addView(infoCol)

            // Right-side actions
            val actionsRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            when {
                isDownloadingThis -> {
                    val pctText = if (downloadIndeterminate) "..." else "$downloadProgressPct%"
                    val pctView = TextView(activity).apply {
                        text = pctText
                        textSize = 12f
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        setTextColor(colPrimary)
                        setPadding(dp(8), dp(4), dp(4), dp(4))
                    }
                    activeProgressLabel = pctView
                    actionsRow.addView(pctView)
                }
                !isInstalled -> {
                    val canDownload = !isOfflineFallback && !anotherDownloadBusy
                    val btnDownload = createActionPill(
                        label = "Download",
                        bg = if (isOfflineFallback) colSurfaceContainer else colPrimary,
                        fg = if (isOfflineFallback) colOnSurfaceVariant else colOnPrimary,
                        enabled = canDownload
                    ) {
                        startPackDownload(pack)
                    }
                    actionsRow.addView(btnDownload)
                }
                hasUpdate -> {
                    val canUpdate = !isOfflineFallback && !anotherDownloadBusy
                    actionsRow.addView(createActionPill(
                        label = "Update",
                        bg = colPrimary,
                        fg = colOnPrimary,
                        enabled = canUpdate
                    ) {
                        startPackDownload(pack)
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(6) }
                    })
                    actionsRow.addView(createRemovePill(pack))
                }
                isEnabled -> {
                    val statusChip = if (isActive) {
                        createBadgeChip("Active", colPrimary, colOnPrimary)
                    } else {
                        createClickablePill("Enabled", colOkBg, colOkText) {
                            remotePrefs.activeLanguageId = pack.id
                            onLanguagesChanged()
                            renderLists()
                            Toast.makeText(activity, "Active: ${pack.displayName}", Toast.LENGTH_SHORT).show()
                        }
                    }
                    actionsRow.addView(statusChip.apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(6) }
                    })
                    actionsRow.addView(createRemovePill(pack))
                }
                else -> {
                    actionsRow.addView(createClickablePill("Enable", colSecondaryContainer, colOnSecondaryContainer) {
                        remotePrefs.addLanguage(pack.id)
                        remotePrefs.activeLanguageId = pack.id
                        onLanguagesChanged()
                        renderLists()
                        Toast.makeText(activity, "Enabled ${pack.displayName}", Toast.LENGTH_SHORT).show()
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(6) }
                    })
                    actionsRow.addView(createRemovePill(pack))
                }
            }

            topRow.addView(actionsRow)
            container.addView(topRow)

            if (isDownloadingThis) {
                val bar = LinearProgressIndicator(activity).apply {
                    max = 100
                    isIndeterminate = downloadIndeterminate
                    if (!downloadIndeterminate) {
                        progress = downloadProgressPct
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(8)
                    }
                }
                activeProgressBar = bar
                container.addView(bar)
            }

            card.addView(container)
            return card
        }

        private fun createRemovePill(pack: LanguagePackDownloader.CatalogPack): TextView {
            return createClickablePill(
                label = "Remove",
                bg = colSurfaceContainer,
                fg = colError,
                stroke = colOutlineVariant
            ) {
                confirmUninstall(pack)
            }
        }

        private fun startPackDownload(pack: LanguagePackDownloader.CatalogPack) {
            if (downloadingPackId != null) return
            downloadingPackId = pack.id
            downloadProgressPct = 0
            downloadIndeterminate = true
            renderLists()

            Thread {
                val dlResult = LanguagePackDownloader.downloadAndVerify(
                    activity.applicationContext,
                    pack
                ) { downloadedBytes, totalBytes ->
                    mainHandler.post {
                        if (!dialog.isShowing || activity.isFinishing || activity.isDestroyed) return@post
                        if (downloadingPackId != pack.id) return@post
                        if (totalBytes > 0L) {
                            val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            downloadIndeterminate = false
                            downloadProgressPct = pct
                            activeProgressBar?.let { bar ->
                                if (bar.isIndeterminate) bar.isIndeterminate = false
                                bar.progress = pct
                            }
                            activeProgressLabel?.text = "$pct%"
                        }
                    }
                }

                when (dlResult) {
                    is LanguagePackDownloader.PackDownloadResult.Ready -> {
                        val installResult = try {
                            remotePrefs.installLanguagePack(dlResult.zipFile, autoEnable = true)
                        } finally {
                            runCatching { dlResult.zipFile.delete() }
                        }
                        mainHandler.post {
                            downloadingPackId = null
                            if (activity.isFinishing || activity.isDestroyed) return@post
                            LanguageRegistry.reloadInstalledPacks(activity)
                            onLanguagesChanged()
                            if (dialog.isShowing) {
                                renderLists()
                            }
                            val msg = if (installResult.success) {
                                val name = installResult.displayName ?: pack.displayName
                                if (dlResult.shaVerified) "Installed $name (SHA-256 verified)" else "Installed $name"
                            } else {
                                "Install failed: ${installResult.error ?: "Unknown error"}"
                            }
                            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                    is LanguagePackDownloader.PackDownloadResult.Error -> {
                        mainHandler.post {
                            downloadingPackId = null
                            if (activity.isFinishing || activity.isDestroyed) return@post
                            if (dialog.isShowing) {
                                renderLists()
                            }
                            Toast.makeText(
                                activity,
                                "Download failed: ${dlResult.message}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }.start()
        }

        private fun confirmUninstall(pack: LanguagePackDownloader.CatalogPack) {
            if (activity.isFinishing || activity.isDestroyed) return
            MaterialAlertDialogBuilder(activity)
                .setTitle("Remove ${pack.displayName}?")
                .setMessage("Uninstalls this downloaded language pack and its offline dictionary from your device.")
                .setPositiveButton("Remove") { _, _ ->
                    val removed = remotePrefs.uninstallLanguagePack(pack.id)
                    LanguageRegistry.reloadInstalledPacks(activity)
                    onLanguagesChanged()
                    if (dialog.isShowing) {
                        renderLists()
                    }
                    val msg = if (removed) "Removed ${pack.displayName}" else "Could not remove ${pack.displayName}"
                    Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        private fun createBadgeChip(label: String, bg: Int, fg: Int): TextView {
            return TextView(activity).apply {
                text = label
                textSize = 11.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(fg)
                background = pillBg(bg, 100)
                setPadding(dp(10), dp(4), dp(10), dp(4))
            }
        }

        private fun createClickablePill(
            label: String,
            bg: Int,
            fg: Int,
            stroke: Int = Color.TRANSPARENT,
            onClick: () -> Unit
        ): TextView {
            return TextView(activity).apply {
                text = label
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(fg)
                background = pillBg(bg, 100, stroke)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                setOnClickListener { onClick() }
            }
        }

        private fun createActionPill(
            label: String,
            bg: Int,
            fg: Int,
            enabled: Boolean,
            onClick: () -> Unit
        ): TextView {
            return createClickablePill(label, bg, fg) {
                if (enabled) onClick()
            }.apply {
                isEnabled = enabled
                alpha = if (enabled) 1f else 0.48f
            }
        }
    }
}
