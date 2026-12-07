# Phase 3 Plan (`v1.8.2`) — Visual Keymap, 4-Way Flick & Custom Layers Studio

> **Series:** `v1.8.x` Freedom Series (`v1.8.2`, `versionCode 13`)
> **Goal:** Let users freely customize any key's behavior (`Tap`, `Long-Press`, `4-Way Flick`, `Double-Tap`, `Width Weight`) and switch effortlessly into built-in **Coding** / **Numpad** or custom layers — all via a tactile **Tap-to-Edit Material 3 Studio** in `:settings`, compiled into flat preallocated `KeyModel` arrays with **0 allocations in `onDraw()`** and **< 8 KB** runtime RAM.

---

## 1. Core Architecture & Data Model (Zero-Alloc Runtime)

### 1.1 Per-Key Override & Action Model (`KeymapConfig.kt` *(NEW)*)
Every key override is keyed by a stable token (e.g., `a`, `q`, `space`, `enter`, `shift`, `del`, `sym`, or `r0_c0` inside custom layers):

```kotlin
data class KeyActionSpec(
    val kind: Int = KIND_TEXT,       // 0=TEXT, 1=ACTION, 2=SWITCH_LAYER
    val value: String = ""           // e.g. "=>" or "TAB" / "ESC" / "UNDO" / "COPY" / "PASTE" / "coding"
)

data class KeyOverrideSpec(
    val token: String,
    val label: String? = null,           // Custom label shown on keycap
    val tap: KeyActionSpec? = null,      // Overrides default tap output
    val longPress: KeyActionSpec? = null,// Overrides default long-press output
    val flickUp: KeyActionSpec? = null,  // Short flick up (>= 26dp)
    val flickDown: KeyActionSpec? = null,// Short flick down (>= 26dp)
    val flickLeft: KeyActionSpec? = null,// Short flick left (>= 26dp)
    val flickRight: KeyActionSpec? = null,// Short flick right (>= 26dp)
    val doubleTap: KeyActionSpec? = null,// Double-tap within 260ms
    val weight: Float? = null            // Relative key width (0.6f .. 4.0f)
)
```

Supported built-in `KIND_ACTION` values (100% pure Android `InputConnection` / `KeyEvent` — 0 dependencies):
- `TAB`, `ESC`, `UNDO`, `REDO`, `COPY`, `PASTE`, `CUT`, `SELECT_ALL`
- `CURSOR_LEFT`, `CURSOR_RIGHT`, `CURSOR_UP`, `CURSOR_DOWN`, `HOME`, `END`
- `SHIFT`, `DELETE`, `ENTER`, `SPACE`, `EMOJI`, `CLIPBOARD`, `HIDE_KB`, `LANG_SWITCH`

### 1.2 Built-in & Custom Layers (`CustomLayerSpec`)
```kotlin
data class CustomLayerSpec(
    val id: String,              // "coding", "numpad", "custom_1", ...
    val name: String,            // "Coding", "Numpad", ...
    val enabled: Boolean = true,
    val rows: List<List<CustomLayerKeySpec>>
)
```
**2 Curated Built-in Layers (ready out of the box, 1-tap toggle or fully editable):**
1. **`coding` ("Coding")**:
   - Row 1: `Esc` `Tab` `{` `}` `[` `]` `(` `)` `<` `>`
   - Row 2: `=` `!=` `==` `=>` `&&` `||` `!` `:` `;` `\`
   - Row 3: `_` `-` `+` `*` `/` `"` `'` `` ` `` `~` `Del`
   - Row 4: `ABC` `←` `↓` `↑` `→` `Space` `Enter`
2. **`numpad` ("Numpad")**:
   - Row 1: `7` `8` `9` `/` `(` `)`
   - Row 2: `4` `5` `6` `*` `-` `+`
   - Row 3: `1` `2` `3` `=` `%` `Del`
   - Row 4: `ABC` `0` `00` `.` `,` `Enter`
3. **`+ New Layer`**: User can clone Coding/Numpad or create a blank 4-row layer, edit every key, rename, or delete.

### 1.3 Switching Layers in the Live IME
- Add `"layers"` as the **9th Top Bar tool** (pure Canvas vector stacked-layers icon):
  - 1 tap cycles active enabled custom layers (`ABC` -> `Coding` -> `Numpad` -> `ABC`), or opens a clean inline layer pill strip when 2+ custom layers are enabled!
- Any key can also be assigned `SWITCH_LAYER:<id>` on `Tap`, `Long-Press`, or `Flick` (e.g. long-press `?123` -> `Coding` layer!).

---

## 2. Preferences, Defaults & Per-Section Reset (`SECTION_KEYMAP`)

| Pref Key | Default | Range / Format |
| :--- | :--- | :--- |
| `KEY_KEYMAP_ENABLED` | `true` | Boolean (master toggle for custom key overrides & flick) |
| `KEY_KEYMAP_OVERRIDES_JSON` | `""` | Pure Kotlin JSON array of `KeyOverrideSpec` |
| `KEY_CUSTOM_LAYERS_JSON` | Built-in `Coding` + `Numpad` JSON | Pure Kotlin JSON array of `CustomLayerSpec` |
| `KEY_FLICK_ENABLED` | `true` | Boolean (4-way per-key flick toggle) |
| `KEY_FLICK_THRESHOLD_DP` | `26` | `18..48 dp` |
| `KEY_KEYMAP_REVISION` | `0` | `Int` bumped on every edit/reset |

- **Per-Section Reset**:
  - `SECTION_KEYMAP` resets all key overrides, custom layers (back to clean built-in Coding + Numpad), flick threshold, and bumps `keymapRevision`.
  - Inside **Keymap Studio**: **Reset This Key**, **Reset This Layer**, and **Reset All Keymaps**.
- **`.tlprofile` Integration**: `ProfileBundleCodec` exports and imports `keymapOverridesJson`, `customLayersJson`, `flickEnabled`, and `flickThresholdDp` so users can share full custom layouts + themes in 1 file!

---

## 3. Visual Tap-to-Edit Keymap Studio (`KeymapStudioDialog.kt` in `:settings`)

1. **Top App Bar**: `×` Close, `Keymap & Layers`, `Reset`, filled `Apply`.
2. **Layer Selector Strip**: Horizontal Material 3 pills (`QWERTY` | `Coding` | `Numpad` | `+ New Layer`) with enable/disable toggle for non-QWERTY layers.
3. **Pinned 60fps Interactive Keyboard Preview**:
   - Renders the selected layer using the user's real theme.
   - Displays subtle micro-hints on keys that have custom Flick/Long-Press assigned.
   - **Tap any key** to select it (crisp accent ring highlights the selected key).
4. **Bottom Key Inspector (Scrollable Material 3 Cards)**:
   - **Header**: Selected key badge (e.g. `Key: a` or `Key: Enter`) + **`Reset Key`** button.
   - **Primary Actions**: `Label`, `Tap Action`, `Long-Press Action`, `Double-Tap Action` (each opens a quick picker: *Type Text*, *Special Action* like `Tab`/`Esc`/`Copy`/`Paste`/`Undo`/`Cursor`, or *Switch Layer*).
   - **4-Way Flick Compass**: Visual cross-pad (`↑ Up`, `← Left`, `Center Key`, `→ Right`, `↓ Down`) — tap any direction pill to assign text or action.
   - **Key Width**: `Width weight` slider (`0.6x – 3.0x`) + (for custom layers) `Add Key` / `Delete Key` / `Move ← →`.
   - **Quick Jump**: `"Customize Key Color / Photo"` hint linking seamlessly with Theme & CSS Studio (`key[token]`).

---

## 4. Zero-Allocation Runtime Execution (`KeyboardCanvasView.kt`)

- `KeyModel` gains flat, pre-resolved fields (zero maps or allocations during `onDraw` / `onTouchEvent`):
  - `var weight: Float = 1f`
  - `var customTapKind: Int`, `var customTapValue: String?`
  - `var customLongKind: Int`, `var customLongValue: String?`
  - `var flickUpKind/Value`, `flickDownKind/Value`, `flickLeftKind/Value`, `flickRightKind/Value`
  - `var doubleTapKind/Value`
- **4-Way Flick Detection**:
  - Uses existing `pointerDownX`/`pointerDownY` on `ACTION_UP`.
  - If `config.flickEnabled` and pressed key has a flick action in the dominant direction (`abs(dx)` or `abs(dy)` >= `flickThresholdPx`, and NOT Spacebar cursor glide or Backspace swipe-delete), fires the flick action with subtle visual directional feedback and cancels normal tap!
- **Double-Tap Detection**:
  - Only runs if the key has a configured `doubleTap` action (`lastTapKeyCode`, `lastTapTimeMs`, `< 260ms`) — zero latency added to normal typing!

---

## 5. Two-Agent Execution Split (Zero File Overlap)

- **`code-dev`** (Core Engine, Prefs, Compiler & Unit Tests):
  - `app/src/main/java/com/truelight/ime/config/KeymapConfig.kt` *(NEW)* — data classes, pure-Kotlin JSON parser/serializer, built-in Coding & Numpad layer definitions.
  - `app/src/main/java/com/truelight/ime/ui/KeyModel.kt` — add flat pre-resolved action/flick/weight fields.
  - `app/src/main/java/com/truelight/ime/ui/KeyboardLayout.kt` — add `Mode.CUSTOM_LAYER`, `applyKeymapConfig(...)`, custom layer layout & measurement (`weight`), and per-key override binding.
  - `app/src/main/java/com/truelight/ime/config/KeyboardPrefs.kt`, `KeyboardConfig.kt`, `PrefsProvider.kt`, `RemotePrefsClient.kt`, `ProfileBundleCodec.kt` — add `SECTION_KEYMAP` + 6 keymap prefs + `.tlprofile` support.
  - `app/src/main/java/com/truelight/ime/TrueLightIME.kt` — execute `KeyActionSpec` (`TEXT`, `TAB`, `ESC`, `COPY`, `PASTE`, `CUT`, `SELECT_ALL`, `UNDO`, `REDO`, `CURSOR_*`, `SWITCH_LAYER`).
  - `app/src/test/java/com/truelight/ime/config/KeymapConfigTest.kt` *(NEW)* — unit tests for round-trip JSON, built-in Coding/Numpad layers, malformed JSON resilience.
- **`ui-designer`** (Canvas 4-Way Flick, Layer Switcher & Tap-to-Edit Keymap Studio):
  - `app/src/main/java/com/truelight/ime/ui/KeyboardCanvasView.kt` — 0-alloc 4-way flick gesture detection, double-tap key action, `"layers"` Top Bar vector icon + inline layer switcher strip, flick mini-hint rendering.
  - `app/src/main/java/com/truelight/ime/settings/KeymapStudioDialog.kt` *(NEW, `:settings`)* — full-screen Tap-to-Edit Material 3 Keymap & Layers Studio with 60fps interactive preview, 4-Way Flick Compass, Action Picker, Weight slider, and Reset Key/Layer/All.
  - `app/src/main/java/com/truelight/ime/settings/ToolbarOrderDialog.kt` — add `"layers"` (`Layers`) as the 9th configurable Top Bar tool.
  - `app/src/main/java/com/truelight/ime/settings/SettingsActivity.kt` — add **Keymap & Custom Layers** card (master toggle, Flick toggle & sensitivity slider, `"Open Keymap Studio"` button, and per-section `Reset`).
