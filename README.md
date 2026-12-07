<div align="center">

# True Light Keyboard

**An ultra-lightweight, privacy-first, single-canvas Android keyboard built for 100% customization freedom.**

[![Android CI](https://github.com/Charonart/True-Light-Keyboard/actions/workflows/ci.yml/badge.svg)](https://github.com/Charonart/True-Light-Keyboard/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/Charonart/True-Light-Keyboard?label=release&color=blue)](https://github.com/Charonart/True-Light-Keyboard/releases/latest)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-5.0%2B%20(API%2021%E2%80%9336%2B)-3DDC84?logo=android&logoColor=white)](#android-compatibility)
[![Offline IME](https://img.shields.io/badge/IME%20Process-100%25%20Offline-2ea44f)](#architecture--privacy)

[Download Latest APK](https://github.com/Charonart/True-Light-Keyboard/releases/latest) · [Features](#features) · [Architecture](#architecture--privacy) · [Roadmap](docs/FREEDOM_ROADMAP.md) · [Changelog](CHANGELOG.md) · [Build from Source](#build-from-source)

</div>

---

## Why True Light?

Most modern Android keyboards bundle heavy UI frameworks, embedded web engines, analytics pipelines, and background services—often consuming **130–160+ MB of RAM** even when idle.

**True Light Keyboard** takes a fundamentally different approach: **Heavy Studio, Zero-Weight IME**.

- **Pure-Framework Single-Canvas IME (`com.truelight.ime`)** — Renders the entire keyboard on one native Android `View` with preallocated `Paint`, `RectF`, and `Path` objects (**zero heap allocations inside `onDraw`**). Contains **zero** AndroidX/Material libraries, **zero** native `.so` binaries, and **zero** networking code.
- **Isolated Material 3 Studios (`com.truelight.ime:settings`)** — All visual builders (Theme & CSS Studio, Images & Fonts, Sound Studio, Text Shortcuts, Custom Top Bar, Language Store, and the on-demand GitHub updater) live in an isolated `:settings` process over Binder IPC. Heavy work (cropping, pre-blurring `RGB_565` textures, CSS/profile compilation) runs **once** on Apply—when you leave Settings, Android reclaims 100% of its memory.

---

## Measured Footprint (Reproducible)

Measured with `adb shell dumpsys meminfo com.truelight.ime` on the signed **Release APK (`v1.8.0`, `1.67 MB`)** on an AOSP Android Emulator (1080×2400, 420 dpi) — **0 native `.so` libraries**, **0 SQLite databases**, **0 background services**:

| Process State | Total PSS | Graphics / GPU | Notes |
| :--- | ---: | ---: | :--- |
| **Cold Standby** (`com.truelight.ime`) | **~9 – 11 MB** | **0 KB** | Media bitmaps & `SoundPool` released in `onWindowHidden()` |
| **Active Typing** (`v1.8.0` Release) | **~15.3 MB** | **0 KB** | Single-Canvas software renderer, 0-alloc `onDraw()` |
| **Active Emoji Panel** | **~17 – 19 MB** | **0 KB** | System `NotoColorEmoji.ttf` memory-mapped on demand |
| **Settings & Studios** (`:settings`) | *Separate process* | *Reclaimed on exit* | Material 3 UI loaded only while Settings is open |

> **Full transparency on physical devices:** Total PSS varies by Android version, screen DPI, and OEM font overlays (typically **15–25 MB** active on physical devices). Verify anytime on your own device:
> ```bash
> adb shell dumpsys meminfo com.truelight.ime
> ```

---

## Features

### 1. Theme, Media & CSS Studio (`45+` Native CSS Properties)
- **Live 60fps Interactive Preview:** Tap keys inside **Theme & CSS Studio** to test press depth, floating popups, and ripples in real time before applying.
- **3-Tab Builder (`Visual` · `Images & Font` · `CSS Code`):**
  - **8 Curated Designer Presets:** *Precision Dark, Paper Light, AMOLED Pure, Nord Slate, Tokyo Night, Catppuccin Mocha, Sunset Glass, Matcha Cream*.
  - **Visual Builder:** Solid or `linear-gradient(...)` backdrops, inline HSV + Alpha + Hex color picker, shape/shadow/opacity sliders, and typography selectors.
  - **Photo Backdrops & Per-Key Images (`RGB_565`):** Assign photos to the keyboard backdrop (with live **pre-blur `0–25dp`** and **dim `0–90%`**), key groups (*Keycap, Special, Spacebar, Enter*), or individual keys—all compiled to compact `RGB_565` WebP and **recycled on hide (`0 KB` standby GPU)**.
  - **Custom Fonts:** Import any `.ttf` or `.otf` font from device storage.
  - **45+ CSS Properties & Per-Key Selectors:** Parsed directly into native `Canvas` paints (no WebView), with exact line-number diagnostics:

```css
keyboard {
  bg: linear-gradient(135deg, #1A1B26, #24283B);
  key-bg: #292E42;
  key-opacity: 0.94;
  enter-bg: #7AA2F7;
  space-label: "True Light";
  font-weight: medium;
}
key[enter] { bg: #F7768E; text-color: #15161E; radius: 22dp; }
```

### 2. Sound Studio, Release Haptics & Custom Animation Engine
- **Programmable Zero-Asset PCM Synthesizer:** Tune `Pitch (80–2400 Hz)`, `Decay (8–60 ms)`, `Click noise (0–100%)`, `Per-key pitch variance (0–15%)`, and distinct Space/Enter tone—or start from **Soft / Thock / Pop** presets. Works reliably even when Android system Touch Sounds are muted (`0 KB` standby Ashmem).
- **4-Channel Custom Audio Import:** Import short `.wav`, `.ogg`, or `.mp3` clips independently for **Normal Key**, **Spacebar**, **Backspace**, and **Enter**, with a live **4-Key Test Pad**.
- **Precision Haptics:** Light / Medium / Strong profiles, custom vibration duration (`1–40 ms`), and optional **Haptic on Release** for tactile-switch feedback.
- **Zero-Allocation Animation Engine:** Choose **Crisp**, **Bouncy**, or **Ripple** presets—or customize duration (`50–220 ms`), press depth, spring bounce, keycap ripple glow, popup lift & fade, and bar/panel transitions (or disable completely for 0 extra frames).

### 3. Fast, Ergonomic Typing & Control Freedom
- **Accuracy & Speed:** Multi-touch 2-thumb rollover, **dynamic key hitboxes** (`~104 B` static rim-touch weighting), `6dp` touch hysteresis, **Backspace re-compose** (tap Backspace right after Space to re-open and edit the previous word), and automatic **progressive word deletion** when holding Backspace.
- **Text Shortcuts (Snippets):** Expand triggers like `;date`, `;time`, `;clip`, or custom templates with `{{date:dd/MM/yyyy}}`, `{{time:HH:mm}}`, `{{clip}}`, and `{{cursor}}` automatically on Space or Enter, with a live Test Box in Settings.
- **Visual Keymap, 4-Way Flick & Custom Layers (`v1.8.2`):** Tap any key in **Keymap Studio** to remap `Label`, `Tap`, `Long-Press`, `Double-Tap`, **4-Way Flick (`↑ ↓ ← →`)**, and `Width weight` to custom text, **22 built-in actions** (`Tab`, `Esc`, `Copy/Paste/Cut/Select All`, `Undo/Redo`, `Cursor ←↑↓→`, `Home/End`), or `Switch Layer`. Ships with built-in **Coding** & **Numpad** layers plus unlimited custom layers, all compiled to flat zero-alloc arrays.
- **Custom Top Bar (9 Reorderable Tools):** Toggle and reorder **Emoji**, **Emoji Search**, **Clipboard**, **One-Handed**, **Cursor Pad**, **Undo**, session **Incognito**, **Layers**, and **Settings**—rendered with pure Canvas vectors.
- **Remappable Gestures:**
  - **Spacebar Swipe:** Cursor glide (with adjustable `6–24dp` sensitivity), Hold `Shift + Spacebar` to select text, or switch languages.
  - **Backspace Swipe:** Swipe left to delete a word, swipe right immediately to **Undo**.
  - **Vertical Swipes:** Remap Swipe Up / Swipe Down to Shift, Clipboard, Emoji, or Hide Keyboard.
- **Per-Section Reset & `.tlprofile` Portability:** Every settings section includes a dedicated **Reset** button restoring its exact defaults, plus 1-tap **`.tlprofile` JSON Export / Import** and **Reset All Settings**.

### 4. Multi-Language Typing & Downloadable `.tlpack` Store (100% Offline)
Defaults to **English (US)** with 8 built-in layouts plus an on-demand **Language Packs Store** (`Settings → Typing → Language Packs`) offering **10 downloadable `.tlpack` starter packs** (SHA-256 verified, offline file import supported, **0 KB** overhead when unused):

| Language | Input Method / Layout | Highlights |
| :--- | :--- | :--- |
| **English (US)** *(default)* | QWERTY | Offline suggestions & auto-correct with Backspace Undo |
| **Vietnamese** | **Telex** & **VNI** | Free-order Telex (`toio → tôi`, `neues → nếu`, `dduwongf → đường`, `hofcj → học`, Backspace recovery), phonotactics validation, Old (`hòa, thúy`) & Modern (`hoà, thuý`) tone rules, English auto-restore (`window`, `work`, `chrome`), VNI alphanumeric guard (`v1`, `mp3`, `h2o`) |
| **French / German / Spanish** | AZERTY / QWERTZ / QWERTY | Long-press accented character popups |
| **Russian** | Cyrillic (ЙЦУКЕН) | Full Cyrillic layout |
| **Korean** | 2-Bulsik Hangul | Built-in Hangul Jamo composition automaton |
| **Language Packs (`.tlpack`)** | 10 Starter Packs | On-demand Europe / Asia / Middle East layouts & optional offline dictionaries |

### 5. Suggestions, RAM Clipboard & Emoji Panel
- **Center-First Zero-Scroll Suggestion Bar:** Primary suggestion anchors in a center Material 3 tonal pill with a left `>` button to toggle the utility bar mid-word, long-press to forget learned words, and 2 independent toggles (*Suggestions* / *Auto-correct*). Turn off Suggestions to unload dictionaries completely (`0 MB`).
- **Privacy-First RAM Clipboard:** Stores up to 10 recent clips in RAM only (never written to disk), skips password/sensitive clips on Android 13+, supports **Pin**, **Auto-Clear** (15/30/60m), **Quick-Paste Pill** with rounded `RGB_565` micro-thumbnails, direct image paste (`commitContent`, Android 7.1+), and opt-in **Save recent screenshots**.
- **Emoji, Kaomoji & Math Panel:** 12 lazy-loaded tabs (**Spam-safe frozen Recents**, 9 Unicode Emoji tabs, 54 Kaomoji, 96 Math & Tech symbols), **450+ offline English Emoji Search**, and 6-tone long-press Skin-Tone picker.

---

## Architecture & Privacy

```text
┌─────────────────────────────────────────────┐     Binder IPC      ┌──────────────────────────────────────────┐
│   com.truelight.ime  (Main IME Process)     │ ◄─────────────────► │   com.truelight.ime:settings             │
│   • 100% Pure Android Framework             │    PrefsProvider    │   • Material Design 3 Settings & Studios │
│   • ZERO AndroidX / ZERO Network imports    │  (exported = false) │   • Theme/CSS, Images/Font, Sound, Snippets│
│   • Single-Canvas View (0-alloc onDraw)     │                     │   • Compile-on-Apply (RGB_565 / Pre-blur)  │
│   • Lazy-load on show · Recycle on hide     │                     │   • Live RAM Pill & GitHub Releases Sync │
└─────────────────────────────────────────────┘                     └──────────────────────────────────────────┘
```

- **Zero Telemetry, Zero Ads, Zero Tracking:** Everything you type stays strictly on your device.
- **CI-Enforced Isolation:** Every build runs a static audit confirming `com.truelight.ime` (outside `settings/`) has **0** networking (`java.net`, `javax.net`, `okhttp`) and **0** AndroidX/Material imports.
- **Permissions Explained:**
  - `VIBRATE` — Optional keypress & release haptic feedback.
  - `READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE` *(API ≤ 32)* — **Strictly opt-in**, requested only if you enable *Save recent screenshots to Clipboard*.
  - `INTERNET` & `REQUEST_INSTALL_PACKAGES` — Used **exclusively** in `:settings` when you manually tap *Check for Updates* or download optional `.tlpack` language packs (verified with `SHA-256`).

---

## Android Compatibility

Supports **Android 5.0 (API 21)** through **Android 16+ (API 36+)** with zero native `.so` libraries (100% compatible with Android 15+ 16 KB memory pages):

| Android Version | API Level | Support Status |
| :--- | :---: | :--- |
| **Android 13 – 16+** | 33 – 36+ | Full support, including sensitive/password clipboard auto-skip (`EXTRA_IS_SENSITIVE`) and Material You Dynamic Color |
| **Android 12** | 31 – 32 | Full support, including Material You Dynamic Color and `VibratorManager` |
| **Android 8.0 – 11** | 26 – 30 | Full support, including amplitude/duration-controlled `VibrationEffect` haptics |
| **Android 7.1** | 25 | Core keyboard + Image Clipboard (`commitContent`) + standard vibration fallback |
| **Android 5.0 – 7.0** | 21 – 24 | Core keyboard, multi-language typing, themes, sound studio, text clipboard, emoji search *(Image Clipboard requires Android 7.1+)* |

---

## Installation

1. Download the latest signed APK from [**GitHub Releases**](https://github.com/Charonart/True-Light-Keyboard/releases/latest).
2. Install the APK and open **True Light**.
3. On the **Home** tab, complete the 2-step setup: **Enable Keyboard** → **Select Default**.

> Every release ships with `SHA256SUMS.txt` so you can verify APK integrity before installing.

---

## Build from Source

### Prerequisites
- **JDK 17+** (Android Studio JBR 17–25 recommended)
- **Android SDK Platform 34**
- **Gradle 9.1.0** (included via `./gradlew`)

### Commands
```bash
# Run all unit tests
./gradlew testDebugUnitTest

# Run Android Lint (0 errors required)
./gradlew lintDebug

# Build Debug and Release APKs
./gradlew assembleDebug assembleRelease
```

### Signed Release Builds
```bash
export RELEASE_STORE_FILE=/path/to/keystore.jks
export RELEASE_STORE_PASSWORD=your_store_password
export RELEASE_KEY_ALIAS=your_alias
export RELEASE_KEY_PASSWORD=your_key_password
./gradlew assembleRelease
```

Pushing a semver tag (`git tag vX.Y.Z && git push origin vX.Y.Z`) triggers [`.github/workflows/release.yml`](.github/workflows/release.yml) to build, sign, generate `SHA256SUMS.txt`, and publish the GitHub Release automatically.

---

## Documentation & Roadmap

- [Freedom 100% Architecture & Roadmap](docs/FREEDOM_ROADMAP.md)
- [v1.8.0 Visual & Audio Freedom Spec](docs/V190_VISUAL_AUDIO_SPEC.md)
- [v1.8.2 Keymap, 4-Way Flick & Custom Layers Plan](docs/V182_KEYMAP_LAYERS_PLAN.md)
- [Full Changelog](CHANGELOG.md)

---

## License

True Light Keyboard is free and open-source software licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) for details.
