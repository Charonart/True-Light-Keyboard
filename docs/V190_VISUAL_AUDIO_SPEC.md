# Phase 2 Specification (`v1.9.0`) — Visual & Audio Freedom Max

> **Goal:** Give users complete visual and tactile/audio freedom (backdrop & per-key images, custom fonts, 45+ CSS properties, programmable PCM synth + custom audio files, and release haptics) while keeping Standby Graphics at **0 KB** and `onDraw()` at **0 allocations**.

---

## 1. Image Backdrop, Per-Group & Per-Key Images (`RGB_565` Pipeline)

### 1.1 Supported Image Slots
Users can assign an image to any combination of slots, each independently resettable:
1. **`bg`** — Full keyboard backdrop (`max 1080 × 720 px`, `RGB_565`, ~1.4 MB active, **0 KB standby**).
2. **Per-Group Slots** (`max 128 × 144 px` each, `RGB_565`, ~22–36 KB each):
   - `key` (normal letter/number keys)
   - `special` (Shift, Backspace, `?123`, comma/period)
   - `space` (`max 480 × 128 px`, ~112 KB)
   - `enter` (action / Enter key)
3. **Per-Key Overrides** (`max 96 × 120 px` each, `RGB_565`, ~22 KB each):
   - Keyed by stable key token (e.g., `a`, `q`, `space`, `enter`, `shift`, `del`, `sym`), stored as `filesDir/theme_assets/key_<token>.webp`.
   - Hard cap of **40 per-key image files** (<= 880 KB total RAM even at maximum).

### 1.2 Compile-on-Apply Pipeline (`:settings` only)
- User picks an image via `Intent.ACTION_OPEN_DOCUMENT` (`image/*`).
- `:settings` crops to aspect ratio, scales down to slot bounds, applies optional **pre-blur (`0–25dp`)** using fast pure-Kotlin StackBlur on the scaled bitmap (0 GPU cost during typing!), and saves compressed WebP (`quality = 88`) into `filesDir/theme_assets/`.
- IME core (`KeyboardTheme.kt`) decodes with `BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }` lazily when `onStartInputView()` runs, pre-builds reusable `Rect` / `BitmapShader` objects, and **recycles every bitmap in `onWindowHidden()`**.

### 1.3 Preferences & Defaults (`SECTION_MEDIA_THEME`)
- `KEY_BG_IMAGE_ENABLED` (`false`), `KEY_BG_IMAGE_BLUR_DP` (`0`, `0..25`), `KEY_BG_IMAGE_DIM` (`35`, `0..90` %)
- `KEY_KEY_IMAGE_DIM` (`25`, `0..90` %)
- `KEY_CUSTOM_FONT_NAME` (`""` = system default) -> stored at `filesDir/theme_assets/custom_font.ttf`
- `KEY_THEME_ASSETS_REVISION` (`Int`, incremented whenever `:settings` writes/deletes an asset so IME reloads cleanly across processes).
- **Reset**: `SECTION_IMAGES` (deletes `theme_assets/*.webp` and resets image prefs) and `SECTION_FONT` (deletes `custom_font.ttf` and resets font pref).

---

## 2. Extended CSS Engine (45+ Properties + Per-Key Selectors)

Building on `v1.7.0`'s 24 properties in `CssThemeParser.kt`:

### 2.1 New Global Properties
| Property | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `enter-bg` | Color | `accent` | Enter / Action key background |
| `enter-text-color` | Color | `text-on-accent` | Enter / Action icon & text color |
| `shift-active-bg` | Color | `accent` | Shift key background when shifted / CapsLock |
| `backspace-bg` | Color | `key-special-bg` | Backspace key background |
| `number-row-bg` | Color | `key-bg` | Dedicated number row key background |
| `suggest-pill-bg` | Color | Tonal `accent` | Center primary suggestion pill fill |
| `suggest-pill-border` | Color | Subtle `accent` | Center primary suggestion pill stroke |
| `suggest-text-color` | Color | `text-color` | Suggestion strip text color |
| `ripple-color` | Color | `accent` | Keycap press ripple color |
| `popup-radius` | `dp` (`0..24`) | `10dp` | Preview popup corner radius |
| `popup-border` | Color | `key-border` | Preview popup stroke color |
| `key-radius-tl/tr/bl/br` | `dp` (`0..32`) | `key-radius` | Per-corner keycap radii |
| `subtext-size` | `sp` (`7..16`) | `10sp` | Hint sub-label font size |
| `space-label` | String | Language label | Custom Spacebar text (`""` to hide) |
| `key-label-case` | Enum | `auto` | `auto`, `lower`, `upper` |
| `text-shadow` | `dp` (`0..4`) | `0dp` | Subtle text legibility shadow over photos |

### 2.2 Per-Key CSS Selector Syntax
```css
key[enter] { bg: #FF5555; text-color: #FFFFFF; radius: 24dp; }
key[a]     { bg: #2E3440; border: #88C0D0; }
```
- Parsed into `Map<String, PerKeyCssOverride>` and compiled into a flat index table inside `KeyboardTheme` (`O(1)` lookup, **0 allocations in `onDraw`**).

---

## 3. Sound Studio (Programmable PCM Synth + 4-Channel Custom Audio) & Release Haptics

### 3.1 Preferences & Defaults (`SECTION_FEEDBACK`)
| Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `soundMode` | `SOUND_MODE_SYNTH` (`0`) | `0=Synth`, `1=Custom Audio` | Active audio engine mode |
| `soundPitchHz` | `420` | `80..2400` Hz | Synth fundamental pitch |
| `soundDecayMs` | `22` | `8..60` ms | Synth envelope decay |
| `soundClickNoise` | `35` | `0..100` % | Mechanical switch click transient |
| `soundPitchVariance` | `6` | `0..15` % | Subtle natural per-key pitch jitter |
| `soundModifierOffset` | `true` | Boolean | Deeper Spacebar, crisper Enter/Backspace |
| `hapticOnRelease` | `false` | Boolean | Light tactile tick on finger release |
| `hapticDurationMs` | `12` | `1..40` ms | Custom vibration duration (API 26+) |

### 3.2 Custom Audio Import (4 Channels)
- Channels: `normal`, `space`, `backspace`, `enter` stored at `filesDir/sound_assets/<channel>.audio`.
- `:settings` imports `.wav` / `.ogg` / `.mp3` via `ACTION_OPEN_DOCUMENT`, validates file size (`<= 128 KB`), copies into `sound_assets/`, and bumps `KEY_SOUND_ASSETS_REVISION`.
- `KeypressSoundPlayer.kt` loads custom files (falling back cleanly to Synth per channel if a channel has no custom file) lazily into `SoundPool`, and calls `release()` on `onWindowHidden()` (**0 KB standby Ashmem**).

---

## 4. Two-Agent Execution Split (Zero File Overlap)

- **`code-dev`**:
  - `KeyboardPrefs.kt`, `KeyboardConfig.kt`, `PrefsProvider.kt`, `RemotePrefsClient.kt`
  - `CssThemeParser.kt`, `KeyboardTheme.kt`, `KeypressSoundPlayer.kt`, `TrueLightIME.kt`
  - `ThemeAssetStore.kt` *(NEW — pure Android file/bitmap `RGB_565` & StackBlur helper)*
  - Unit tests: `CssThemeParserTest.kt`, `ThemeAssetStoreTest.kt`
- **`ui-designer`**:
  - `KeyboardCanvasView.kt` (render `RGB_565` backdrop/group/per-key bitmaps, per-key CSS overrides, `space-label`, `key-label-case`, `hapticOnRelease`)
  - `CssThemeStudioDialog.kt` (add **Images & Font** tab inside Theme & CSS Studio with live crop/blur/dim preview + per-slot Reset)
  - `SoundStudioDialog.kt` *(NEW, `:settings` — Synth sliders + 4-channel Custom Audio picker + live Test button + Reset)*
  - `SettingsActivity.kt` (wire Sound Studio, Haptic on Release & Duration slider, per-section Reset)
