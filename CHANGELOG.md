# Changelog

All notable changes to **True Light Keyboard** are documented in this file.

---

## [1.8.2] — 2026-12-07

### New
- **Visual Tap-to-Edit Keymap Studio**: Full-screen Material 3 editor inside **Settings → Typing → Keymap & Custom Layers** with a pinned 60fps interactive keyboard preview—tap any key to customize its **Label**, **Tap**, **Long-Press**, **Double-Tap**, **4-Way Flick Compass (`↑ ↓ ← →`)**, and **Width weight (`0.6x–3.0x`)** using custom text, 22 built-in system actions (`Tab`, `Esc`, `Copy`, `Paste`, `Cut`, `Select All`, `Undo`, `Redo`, `Cursor ←↑↓→`, `Home/End`, etc.), or `Switch Layer`.
- **Built-in Coding & Numpad Layers + Custom Layers**: Ready-to-use 4-row **Coding Layer** (`Esc`, `Tab`, `{}[]()<>`, `= != == => && ||`, arrows) and **Numpad Layer**, plus `+ New Layer` creation/cloning—compiled into flat preallocated `KeyModel` arrays (`0` allocations in `onDraw`).
- **9th Top Bar Tool (`Layers`) & 4-Way Flick Engine**: Added a pure-Canvas vector **Layers** button to **Customize Top Bar** for 1-tap cycling (`QWERTY ↔ Coding ↔ Numpad ↔ Custom`), configurable flick distance (`18–48dp`), and zero-allocation flick-up keycap hints.

### Improved
- **Granular Keymap Reset & `.tlprofile` Sync**: Reset individual keys, single layers, or all keymaps (`SECTION_KEYMAP`) to defaults, with full keymap and custom-layer support inside `.tlprofile` Export/Import bundles.

---

## [1.8.0] — 2026-12-07

### New
- **Images & Custom Fonts in Theme Studio**: Added an **Images & Font** tab inside **Theme & CSS Studio** supporting `RGB_565` photos for the keyboard backdrop (with instant pre-blur `0–25dp` and dim `0–90%`), per-group keys (`Keycap`, `Special`, `Spacebar`, `Enter`), and individual key overrides, plus custom `.ttf`/`.otf` font import — all bitmaps recycle immediately in `onWindowHidden()` for **0 KB standby graphics memory**.
- **Sound Studio & Release Haptics**: New full-screen **Sound Studio** with both a zero-asset programmable PCM **Synthesizer** (`Pitch`, `Decay`, `Click noise`, `Per-key variance`, distinct Space/Enter tone) and 4-channel **Custom Audio Import** (`.wav`/`.ogg`/`.mp3` for Normal, Space, Backspace, Enter) with a live 4-key Test Pad, plus **Haptic on Release** and custom vibration duration (`1–40ms`).
- **Text Shortcuts (Snippets)**: Create and live-test text expansion triggers (`;date`, `;time`, `;clip`, `{{date:dd/MM/yyyy}}`, `{{cursor}}`) that expand automatically on Space or Enter.
- **Custom Top Bar & Remappable Gestures**: Reorder and toggle 8 idle Top Bar tools (including new pure-vector **Undo** and session **Incognito** mode), customize Spacebar swipe, Swipe Up/Down gestures, Cursor glide sensitivity (`6–24dp`), and **Backspace Swipe-Right Undo**.
- **Extended CSS (45+ Properties) & Per-Key Selectors**: Added `enter-bg`, `enter-text-color`, `shift-active-bg`, `backspace-bg`, `number-row-bg`, `suggest-pill-bg/border`, `suggest-text-color`, `ripple-color`, `popup-radius/border`, `subtext-size`, `space-label`, `key-label-case`, `text-shadow`, and `key[token] { ... }` overrides.
- **Per-Section Reset & `.tlprofile` Portability**: Every settings card now includes a dedicated **Reset** button restoring that section's defaults, alongside `.tlprofile` JSON **Export / Import** and **Reset All Settings**.

---

## [1.7.0] — 2026-12-03

### New
- **Theme & CSS Studio**: Full-screen Material 3 theme studio with an interactive, tappable 60fps live keyboard preview, 8 curated designer presets (**Precision Dark**, **Paper Light**, **AMOLED Pure**, **Nord Slate**, **Tokyo Night**, **Catppuccin Mocha**, **Sunset Glass**, **Matcha Cream**), a 2-way synced **Visual Builder** (solid or `linear-gradient` backgrounds, 14 color swatches with inline HSV + Alpha + Hex picker, shape & typography sliders) and **CSS Code Editor** (live diagnostics, quick-insert chips, copy/paste) supporting **24 CSS properties** (`linear-gradient`, `rgba`, `key-opacity`, `space-bg`, `popup-bg`, `popup-text-color`, `key-shadow-color`, `font-weight`, `font-family`, and more).
- **Quick-Paste Pill with Micro-Thumbnails**: Recently copied text, images, or screenshots automatically appear as a sleek 1-tap Material 3 pill with live rounded image micro-thumbnails (for image/screenshot clips) and an inline dismiss (`×`) button in the idle top bar.
- **Configurable Zero-Allocation Animation Engine**: Choose **Crisp**, **Bouncy**, or **Ripple** presets—or expand **Customize** under **Settings → Style → Keypress & UI animation** to fine-tune duration (`50–220 ms`), press depth (`0–100%`), spring bounce (`0–100%`), keycap ripple glow, popup lift & fade, and bar/panel transitions (100% zero-allocation inside `onDraw` and zero frames when disabled).
- **Save Recent Screenshots to Clipboard**: Opt-in toggle under **Settings → Typing → Clipboard history** requests media image permission (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`) and automatically adds recent screenshots to your RAM clipboard and Quick-Paste bar.

### Improved
- **Center-First Zero-Scroll Suggestion Bar & Evenly-Spaced Idle Utility Bar**: Primary suggestions anchor in the center as a Material 3 tonal pill alongside a left `>` button to reveal the utility bar mid-word, long-press any suggestion to forget mistakenly learned words, and balanced full-width idle utility tools including 1-tap **Emoji Search**.

### Fixed
- **Emoji Recents Refresh**: Opening the Emoji panel immediately refreshes the Recents snapshot so newly tapped emojis appear without needing to switch tabs.

---

## [1.6.0] — 2026-11-29

### New
- **Synthesized Keypress Audio Engine & Profiles**: Custom `SoundPool` audio synthesizer with 3 selectable profiles (**Soft**, **Thock**, **Pop**), an independent volume slider (`10–100%`), and live Settings preview — works reliably even when Android system Touch Sounds are disabled (`0 KB` standby RAM).
- **Backspace Re-compose**: Press **Backspace** right after a space to pull the previous word back into composing mode and edit Vietnamese accents or letters seamlessly.

### Improved
- **Dynamic Key Hitboxes, Touch Hysteresis & Progressive Word Deletion**: Subtle rim-touch weighting for likely next letters (`~104 B` static table), a `6dp` touch hysteresis cushion to prevent accidental neighbor slips on key release, and automatic progressive word deletion when holding **Backspace** past 1 second.

---

## [1.5.0] — 2026-11-29

### New
- **Downloadable `.tlpack` Language Packs Store**: Browse and install 10 downloadable starter language packs (European, Asian, and Middle Eastern layouts with optional offline dictionaries) directly from **Settings → Typing → Language Packs**, with SHA-256 verification and offline `.tlpack` file import via Android Storage Access Framework — adding **0 KB** extra APK or RAM overhead when unused.

### Improved
- **Free-Order Vietnamese Telex Engine**: Supports end-of-word circumflex (`toio → tôi`, `neues → nếu`), single-`w` `ưo → ươ` (`dduwongf → đường`), checked-syllable tone correction (`hofcj → học`), and Backspace recovery.

### Fixed
- **Async Cursor-Selection Protection**: Prevents fast-typed Vietnamese words from splitting mid-word in chat and browser apps when `onUpdateSelection` callbacks arrive asynchronously.

---

## [1.4.1] — 2026-11-25

### Fixed
- **Android 5.0 – 6.0 (API 21–23) Compatibility**: Guarded `ClipDescription.extras` in clipboard monitoring and `HttpURLConnection.contentLengthLong` in the in-app updater with API 24 checks so older Android devices run with zero `NoSuchMethodError` crashes (0 Android Lint errors across API 21–36+).

### Improved
- **Cleaner Home Memory Card**: Replaced static reference bars with a minimal live memory summary (`Active`/`Standby` + `Light`/`Normal` badge) backed 100% by real OS memory telemetry.
- **Public Launch Hygiene**: Added official **GNU GPLv3** `LICENSE`, updated `README.md` with reproducible footprint instructions and Android compatibility matrix, and cleaned up stray local scripts.

---

## [1.4.0] — 2026-11-25

### New
- **One-Handed Mode (Left / Right)**: Shrinks keyboard width to ~82% with quick side-gutter vector controls to flip sides or expand back to full width (0 KB RAM).
- **Pinned Clipboard & Privacy Auto-Clear**: Pin favorite clips to keep them at the top across clears, delete individual items, and optionally auto-clear unpinned clips after 15, 30, or 60 minutes.
- **Shift + Spacebar Text Selection**: Hold Shift and glide horizontally on the Spacebar to select text left or right (0 KB RAM).
- **Offline English Emoji Search**: Tap the vector search icon inside the Emoji panel to filter emojis in real time directly above the keyboard with zero extra views.
- **Emoji Skin-Tone Picker**: Long-press supported hand and people emojis to pick a skin tone cleanly.

### Improved
- **Polished Emoji Panel UI**: Airier 7-column grid, Material 3 pill category tabs, crisp vector icons (Search & Recent), and cleaner category headers.

### Performance
- **Aggressive Standby RAM Trim**: Automatically releases transient Emoji/search caches and thumbnails shortly after the keyboard hides to keep standby memory minimal.

---

## [1.3.0] — 2026-11-23

### New
- **100% Granular Keyboard Customization**: Toggle key preview popup, top utility bar, comma/period keys, settings button, emoji button placement (`Top Bar` / `Bottom` / `Hidden`), keypress sound, haptic strength (`Light` / `Medium` / `Strong`), long-press delay (`200–600ms`), spacebar cursor glide, spacebar long-press language switch, swipe backspace word delete, and smart punctuation.
- **Vietnamese Phonotactics & Auto-Restore**: Automatic English/foreign word restoration while typing in Vietnamese mode (`window`, `word`, `work`, `user`, `software`, `chrome`, `debug`, `camera`, etc.) with a dedicated toggle.
- **European Accented Character Popups**: Long-press base letters in French, German, and Spanish layouts to pick accented variants cleanly.
- **In-App Changelog ("What's New")**: Dedicated Material 3 changelog sheet inside Settings with categorized badges (`New`, `Improved`, `Fixed`, `RAM`) and clean release cards.

### Fixed
- **Telex Double-`w` & Compound `ua+w` Bugs**: Typing `ww` now produces `w` (`www` → `ww`, `nhww` → `nhw`) instead of `uw` while keeping `uww` → `uw` and `luuww` → `luuw` accurate; compound `ua+w` (`giuawx` → `giữa`, `muaw` → `mưa`, `suawx` → `sữa`) now transforms properly while preserving `quawn` → `quăn`.
- **VNI Mixed Alphanumeric Guard**: Words like `v1`, `mp3`, `h2o`, `chrome1`, and `covid19` no longer get corrupted by VNI tone digits.

### Performance
- **-42% Active Keyboard RAM**: Software-rendered IME window (`android:hardwareAccelerated="false"` on IME, `"true"` on `:settings`) cuts active Alpha keyboard RAM from **24.5 MB → 14.2 MB** (**0 KB** GPU/EGL overhead) with razor-sharp Canvas & Color Emoji rendering.

---

## [1.2.2] — 2026-11-23

### New
- **Image Clipboard Support**: Paste copied images directly via `commitContent` with lazy `RGB_565` micro-thumbnails that recycle immediately when the panel closes.
- **Zero-Allocation Keypress Animation**: Subtle 95ms spring-like key press animation with zero heap allocations inside `onDraw`.
- **Enter Long-Press Floating Mini-Popup**: Choose between Emoji and Newline without losing newline access, plus visual `↵` icon when holding Shift + Enter.

### Improved
- **Decluttered 5-Key Bottom Row**: Clean `?123`, `,`, `Space`, `.`, `Enter` bottom bar paired with an idle Top Utility Bar (`Clipboard`, `Emoji`, `Language`, `Settings`).
- **Hardened Signed Release Pipeline**: Verified keystore signing in GitHub Actions so every release ships a properly signed `app-release.apk`.

---

## [1.2.1] — 2026-11-23

### Improved
- **Simplified Material 3 Settings UI**: Removed confusing memory jargon and pinned a clean live `Active` / `Standby` RAM pill in the Settings header.
- **Public-Ready README**: Polished project documentation with clear architecture overview and privacy guarantees.

---

## [1.2.0] — 2026-11-23

### New
- **Dual-Process Isolation (`:settings`)**: Material Design 3 Settings and In-App GitHub Auto-Updater run in an isolated `:settings` process communicating over Binder IPC, keeping zero AndroidX/Material/Network imports inside the main IME process.
- **Expanded 12-Category Emoji Panel**: Lazy-loaded Emoji, Kaomoji, and Math & Tech symbols.
- **In-App GitHub Auto-Updater**: On-demand update check with SHA-256 verification inside `:settings`.

---

## [1.1.0] — 2026-11-22

### New
- **Global-First Multi-Language Support**: Default English (US) with opt-in Vietnamese (Telex / VNI), French, German, Spanish, Russian, and Korean (Hangul).
- **2-Toggle Text Suggestions**: Independent `Suggestions` and `Auto-correct` toggles with Backspace Undo and English code-switching protection.
- **Material You Dynamic Theme & Custom Theme Parser**: Android 12+ dynamic colors plus custom CSS-like theme support.
- **Multi-Touch 2-Thumb Rollover**: Zero dead zones with crisp vector Canvas icons.
