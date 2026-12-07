package com.truelight.ime.settings

/**
 * Structured in-app release notes living strictly in the isolated `:settings` process
 * (adds 0 bytes to the pure-Canvas `TrueLightIME` keyboard process).
 *
 * Keep newest version at index 0 and update on every release.
 */
object ChangelogData {

    enum class ChangeType(val badgeLabel: String) {
        NEW("NEW"),
        IMPROVED("IMPROVED"),
        FIXED("FIXED"),
        PERFORMANCE("SPEED")
    }

    data class ChangeItem(
        val type: ChangeType,
        val text: String
    )

    data class ReleaseNote(
        val version: String,
        val tag: String? = null,
        val date: String,
        val headline: String,
        val changes: List<ChangeItem>
    )

    val RELEASES: List<ReleaseNote> = listOf(
        ReleaseNote(
            version = "1.8.2",
            tag = "Latest",
            date = "Dec 2026",
            headline = "Visual Keymap Studio, 4-Way Key Flick & Coding / Numpad Layers",
            changes = listOf(
                ChangeItem(
                    ChangeType.NEW,
                    "Visual Tap-to-Edit Keymap Studio — Tap any key on a live 60fps preview to customize its label, Tap, Long-Press, Double-Tap, 4-Way Flick (Up/Down/Left/Right), and width weight (0.6x–3.0x) with 22 built-in system actions (Tab, Esc, Copy/Paste/Cut/Select All, Undo/Redo, Cursor arrows, Switch Layer, and more)."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Built-in Coding & Numpad Layers + Custom Layers — Switch instantly into a 4-row Coding Layer ({}[]()<> => != && || Tab Esc arrows) or Numpad Layer, or create/clone your own custom layers — all compiled into zero-allocation KeyModel arrays."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Top Bar Layers Switcher & 4-Way Key Flick — Added a 9th pure-vector Layers button to Customize Top Bar to cycle QWERTY, Coding, Numpad, and custom layers in 1 tap, plus configurable flick distance (18–48dp) and subtle flick-up hints."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Per-Key / Per-Layer / All Reset & .tlprofile Sync — Reset individual keys, single layers, or all keymaps (SECTION_KEYMAP) back to defaults, and export/import full keymaps and custom layers inside .tlprofile bundles."
                )
            )
        ),
        ReleaseNote(
            version = "1.8.0",
            date = "Dec 2026",
            headline = "100% Freedom Update: Images & Fonts, 45+ CSS, Sound Studio, Snippets & Custom Toolbar",
            changes = listOf(
                ChangeItem(
                    ChangeType.NEW,
                    "Images & Custom Fonts in Theme Studio — Set RGB_565 photos for the keyboard backdrop (with live pre-blur 0–25dp and dim 0–90%), per-group keys (Keycap, Special, Space, Enter), or individual keys, plus import any .ttf/.otf font — all recycled on hide for 0 KB standby GPU memory."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Sound Studio & Release Haptics — Program your own zero-asset PCM mechanical switch sound (Pitch, Decay, Click noise, Per-key variance, distinct Space/Enter tone) or import custom .wav/.ogg/.mp3 files for 4 channels with a live 4-key Test Pad, plus Haptic on Release and custom vibration duration (1–40ms)."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Text Shortcuts (Snippets) & Custom Top Bar — Expand shortcuts like ;date, ;time, ;clip, and {{cursor}} on Space/Enter, reorder or toggle all 8 Top Bar tools (adding Undo and session Incognito mode), and remap Space/Vertical gestures with adjustable cursor glide sensitivity."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Extended CSS (45+ Properties) & Per-Key Selectors — Customize enter-bg, shift-active-bg, backspace-bg, number-row-bg, suggest-pill styling, ripple-color, space-label, key-label-case, text-shadow, and per-key blocks like key[enter] { ... }."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Per-Section Reset & Portable .tlprofile Backup — Every settings section now has a dedicated Reset-to-Defaults button, plus 1-tap .tlprofile JSON Export/Import and Reset All in About."
                )
            )
        ),
        ReleaseNote(
            version = "1.7.0",
            date = "Dec 2026",
            headline = "Theme & CSS Studio, Quick-Paste Micro-Thumbnails & Custom Animation Engine",
            changes = listOf(
                ChangeItem(
                    ChangeType.NEW,
                    "Theme & CSS Studio — Full-screen Material 3 theme builder with a tappable 60fps live keyboard preview, 8 designer presets (Tokyo Night, Catppuccin Mocha, Sunset Glass, Matcha Cream, and more), 2-way synced Visual Builder + HSV/Alpha/Hex color picker, and 24 CSS properties including linear-gradient, rgba, key-opacity, space-bg, popup styling, and typography."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Quick-Paste Pill with Micro-Thumbnails — Recently copied text, images, or screenshots appear as a 1-tap Material 3 pill (with live rounded image previews and inline dismiss) directly in the idle top bar."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "3-Preset + Custom Animation Engine — Choose Crisp, Bouncy, or Ripple presets or fine-tune duration (50–220ms), press depth, spring bounce, keycap ripple glow, popup fade, and bar/panel transitions (100% zero-allocation inside onDraw)."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Save Recent Screenshots to Clipboard — Opt-in toggle inside Clipboard settings automatically detects new screenshots (with explicit runtime media permission) and surfaces them in Clipboard history and Quick-Paste."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Center-First Zero-Scroll Suggestion Bar & Evenly-Spaced Utility Bar — Primary suggestions center in a crisp tonal pill with 1-tap mid-word toolbar toggle (>), long-press to forget learned words, and balanced full-width idle tools including 1-tap Emoji Search."
                ),
                ChangeItem(
                    ChangeType.FIXED,
                    "Emoji Recents Snapshot — Opening the Emoji panel now refreshes the Recents tab immediately so newly used emojis appear right away."
                )
            )
        ),
        ReleaseNote(
            version = "1.6.0",
            date = "Nov 2026",
            headline = "Synthesized Keypress Audio Profiles, Backspace Re-compose & Dynamic Touch Precision",
            changes = listOf(
                ChangeItem(
                    ChangeType.NEW,
                    "Synthesized Keypress Audio Engine & Profiles — Custom SoundPool synthesizer (Soft, Thock, Pop) with an independent volume slider (10–100%) that works reliably even when system Touch Sounds are disabled (0 KB standby RAM)."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Backspace Re-compose — Press Backspace right after a space to pull the previous word back into composing mode and fix Vietnamese accents or letters instantly."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Dynamic Key Hitboxes, Touch Hysteresis & Progressive Backspace — Smart rim-touch weighting (~104 B static table), 6dp roll cushion to prevent neighbor slips, and automatic whole-word deletion when holding Backspace past 1 second."
                )
            )
        ),
        ReleaseNote(
            version = "1.5.0",
            date = "Nov 2026",
            headline = "Downloadable .tlpack Language Packs, Free-Order Vietnamese Telex & Async Cursor Protection",
            changes = listOf(
                ChangeItem(
                    ChangeType.NEW,
                    "Downloadable .tlpack Language Packs store in Settings with offline SAF import and SHA-256 verification (10 starter packs + 0 KB extra APK/RAM overhead when unused)."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Free-order Vietnamese Telex engine supporting end-of-word circumflex (toio → tôi, neues → nếu), single-w ưo → ươ (dduwongf → đường), checked-syllable tone correction (hofcj → học), and Backspace recovery."
                ),
                ChangeItem(
                    ChangeType.FIXED,
                    "Async cursor-selection protection preventing fast-typed Vietnamese words from splitting mid-word in chat and browser apps."
                )
            )
        ),
        ReleaseNote(
            version = "1.4.1",
            date = "Nov 2026",
            headline = "Android 5–6 Compatibility Fixes, Cleaner Memory Card & GPLv3 Launch",
            changes = listOf(
                ChangeItem(
                    ChangeType.FIXED,
                    "Guarded Android 7.0+ clipboard and updater API calls so Android 5.0–6.0 (API 21–23) devices run cleanly with zero compatibility crashes."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Simplified the Home Keyboard Memory card to show only live real-time telemetry with an instant Light / Normal status badge."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Licensed under GNU GPLv3 with refreshed public documentation and zero Android Lint errors."
                )
            )
        ),
        ReleaseNote(
            version = "1.4.0",
            date = "Nov 2026",
            headline = "One-Handed Mode, Emoji Search, Clipboard Pinning & Smarter Standby Trim",
            changes = listOf(
                ChangeItem(
                    ChangeType.NEW,
                    "One-Handed Mode (Left / Right) with an 82% thumb-friendly layout, 1-tap Top Utility Bar toggle, and side gutter Expand & Flip controls."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Inline offline English Emoji Search directly in the top strip plus long-press 6-shade skin-tone floating pill selector."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Shift + Spacebar horizontal drag selection to highlight text smoothly left or right."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Clipboard Pin & per-item Delete buttons, long-press to pin, Clear preserves pinned clips, and configurable auto-clear timers (Off / 15m / 30m / 60m)."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Redesigned Emoji Panel with an airy 7-column grid, Material 3 pill tab indicator, subtle scrollbar, and crisp pure-Canvas vector icons."
                ),
                ChangeItem(
                    ChangeType.PERFORMANCE,
                    "Aggressive standby memory trim releases Emoji, Search index, and transient caches shortly after hiding the keyboard."
                )
            )
        ),
        ReleaseNote(
            version = "1.3.0",
            date = "Nov 2026",
            headline = "100% Customization, Bulletproof Telex/VNI & -42% Active RAM",
            changes = listOf(
                ChangeItem(
                    ChangeType.NEW,
                    "Full keyboard element controls: toggle key preview popup, top utility bar, Emoji position (Top Bar / Bottom / Hidden), settings gear, comma, and period keys."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Vietnamese Phonotactics engine with English auto-restore (window, word, user, software, chrome, debug...) plus European accented long-press floating pill."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Haptic strength levels (Light / Medium / Strong), native keypress sound toggle, adjustable long-press delay (200–600 ms), and individual gesture switches."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "In-app What's New changelog viewer with full version history."
                ),
                ChangeItem(
                    ChangeType.FIXED,
                    "Fixed Telex double-w (ww → w, www → ww, nhww → nhw), compound ua+w (giuawx → giữa), and VNI mixed alphanumeric tokens (v1, mp3, h2o)."
                ),
                ChangeItem(
                    ChangeType.PERFORMANCE,
                    "Software-rendered IME window cuts active keyboard RAM by 42% (24.5 MB → 14.2 MB, 0 KB GPU/EGL) while keeping Settings hardware-accelerated."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Refreshed Material Design 3 Settings with theme color swatches, segmented pill selectors, and cleaner visual hierarchy."
                )
            )
        ),
        ReleaseNote(
            version = "1.2.2",
            date = "Nov 2026",
            headline = "5-Key Bottom Row, Image Clipboard & Keypress Animations",
            changes = listOf(
                ChangeItem(
                    ChangeType.NEW,
                    "Image clipboard support via commitContent with lazy RGB_565 micro-thumbnails recycled immediately on close."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Long-press Enter floating 2-option picker (Emoji / Newline) plus visual Shift + Enter newline icon."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Subtle 95 ms zero-allocation keypress scale and fade micro-animations."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Decluttered 5-key bottom row paired with an idle Top Utility Bar and hardened signed APK release builds."
                )
            )
        ),
        ReleaseNote(
            version = "1.2.1",
            date = "Nov 2026",
            headline = "Simplified M3 Dashboard & Live RAM Telemetry",
            changes = listOf(
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Cleaner Material Design 3 dashboard with live Active / Standby RAM comparison bars and pinned header status pill."
                ),
                ChangeItem(
                    ChangeType.IMPROVED,
                    "Public-ready project documentation and clearer setup flow."
                )
            )
        ),
        ReleaseNote(
            version = "1.2.0",
            date = "Nov 2026",
            headline = "Dual-Process Isolation, Expanded Emoji & Auto-Updater",
            changes = listOf(
                ChangeItem(
                    ChangeType.PERFORMANCE,
                    "Isolated Material Design 3 Settings into a separate :settings process over Binder IPC (0 AndroidX/Material/Network imports in IME)."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Expanded 12-category lazy-loaded Emoji, Kaomoji, and Math & Tech panel."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "On-demand GitHub Releases updater with SHA-256 verification strictly inside :settings."
                )
            )
        ),
        ReleaseNote(
            version = "1.1.0",
            date = "Nov 2026",
            headline = "Global-First Multi-Language Engine & Offline Suggestions",
            changes = listOf(
                ChangeItem(
                    ChangeType.NEW,
                    "Default English (US) with opt-in Vietnamese (Telex / VNI), French, German, Spanish, Russian, and Korean (Hangul)."
                ),
                ChangeItem(
                    ChangeType.NEW,
                    "Offline text suggestions, auto-correct with Backspace undo, Material You Dynamic Theme, and Custom CSS theme parser."
                ),
                ChangeItem(
                    ChangeType.PERFORMANCE,
                    "100% pure single-Canvas renderer with multi-touch 2-thumb rollover and zero per-frame allocations."
                )
            )
        )
    )
}
