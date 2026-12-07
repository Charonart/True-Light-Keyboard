# Phase 3 Specification (`v2.0.0`) — Visual Keymap, 4-Way Flick & Custom Layers Studio

> **Goal:** Let users customize every single key's actions, size, flick directions, and custom layers through a tactile **Tap-to-Edit** Material 3 Studio — compiled into flat `KeyModel[]` arrays for **0-allocation 60/120fps rendering**.

---

## 1. Data Model: Compiled Layout & Layers

### 1.1 Per-Key Schema (`CustomKeySpec`)
Every key in a row supports:
- `id`: stable identifier (e.g. `r1_c0`, `enter`, `space`)
- `label`: primary displayed text or vector icon token
- `tap`: `KeyAction` (`TEXT`, `SHIFT`, `BACKSPACE`, `ENTER`, `SPACE`, `EMOJI`, `CLIPBOARD`, `SYMBOLS`, `LANG_SWITCH`, `CURSOR_LEFT/RIGHT/UP/DOWN`, `TAB`, `ESC`, `UNDO`, `REDO`, `COPY`, `PASTE`, `SELECT_ALL`, `SWITCH_LAYER:<id>`, `HIDE_KB`)
- `longPress`: optional `KeyAction` or `popupChars: List<String>`
- `flickUp`, `flickDown`, `flickLeft`, `flickRight`: optional `KeyAction` (triggered by a short directional flick `>= 26dp` starting on that key!)
- `doubleTap`: optional `KeyAction`
- `weight`: `Float` (`0.5f .. 6.0f`, default `1.0f`)
- `spacerBefore`: `Float` (`0.0f .. 2.0f`) — optional gap before key

### 1.2 Layer Schema (`CustomLayerSpec`)
- `id`: unique layer ID (`"qwerty"`, `"coding"`, `"numpad"`, `"custom_1"`, ...)
- `name`: display name (e.g., `"Coding"`, `"Numpad"`)
- `rows`: `List<CustomRowSpec>` (`3..6` rows, each with `heightWeight: Float` `0.6f..1.4f` and `keys: List<CustomKeySpec>`)
- **Starter Built-in Layers** (1-tap enable or clone & edit):
  1. **Coding Layer (`coding`)**:
     - Row 1: `Esc` `Tab` `{` `}` `[` `]` `(` `)` `<` `>`
     - Row 2: `=` `!=` `==` `=>` `&&` `||` `!` `:` `;` `\`
     - Row 3: `Ctrl` `_` `-` `+` `*` `/` `"` `'` `` ` `` `Del`
     - Row 4: `ABC` `←` `↓` `↑` `→` `Space` `Enter`
  2. **Numpad Layer (`numpad`)**:
     - Classic calculator/numpad 4×4 grid (`7 8 9 /`, `4 5 6 *`, `1 2 3 -`, `0 . = +`) with `ABC`, `Del`, `Enter`.

---

## 2. Visual Tap-to-Edit Keymap Studio (`:settings`)

### 2.1 UX Flow
1. **Top Pinned Interactive Preview (60fps)**:
   - Displays the currently selected Layer (`QWERTY` | `Symbols` | `Coding` | `Numpad` | `+ New Layer`).
   - Tapping any key highlights it with an accent ring and loads its properties into the bottom **Key Inspector**.
2. **Bottom Key Inspector** (scrollable Material 3 cards):
   - **Actions**: `Tap`, `Long-Press / Popup`, `Double-Tap` selectors (type text, pick special action, or pick `Switch Layer`).
   - **4-Way Flick Compass**: Visual 4-direction mini-pad (`↑`, `↓`, `←`, `→`) around the selected key — tap any direction to assign a character or action.
   - **Geometry & Style**: `Width Weight` slider (`0.5x – 4.0x`), `Add/Remove Key`, `Move Left/Right`, plus shortcut to per-key **Color / Image override**.
   - **Reset Controls**:
     - **Reset This Key** (restores single key to default).
     - **Reset This Layer** (restores entire layer to default).
     - **Reset All Layouts** (`SECTION_LAYOUT`).

---

## 3. Runtime Performance Guarantee (`com.truelight.ime`)

- `CustomLayoutCompiler.kt` deserializes JSON **only once** on config revision change into flat `Array<Array<KeyModel>>`.
- 4-Way Flick detection reuses existing pointer tracking coordinates (`downX`, `downY`, `lastX`, `lastY`) with **0 object allocations** per touch event.
- Total runtime memory overhead: **< 16 KB** even with 5 full custom layers.
