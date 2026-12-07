# True Light Keyboard — 100% Freedom Architecture & Roadmap

## 1. Core Design Principle: Heavy Studio, Zero-Weight IME

True Light Keyboard uses a **dual-process Compile-on-Apply architecture** so users get 100% customization freedom without sacrificing speed, battery life, or memory:

| Process | Role | Constraints |
| :--- | :--- | :--- |
| **`com.truelight.ime:settings`** | Visual Studios, Crop/Blur pre-processor, Sound/Font importer, Layout/CSS/Snippet/Profile builders | Material Design 3 allowed; process terminates cleanly when user leaves Settings (0 background footprint). |
| **`com.truelight.ime`** | Active IME Runtime (`TrueLightIME` + `KeyboardCanvasView`) | Pure Android Framework only (**0** `androidx.*`, `material`, or networking imports), **0** allocations in `onDraw(Canvas)`, **Lazy-load on show**, **Trim/Recycle on hide** (`Graphics: 0 KB` standby). |

## 2. Global Invariants (Non-Negotiable)

1. **Per-Section Default & Reset**: Every settings group MUST define explicit `DEFAULT_*` constants in `KeyboardPrefs` and expose a dedicated **Reset** action (`resetSection(sectionId)`) in both `KeyboardPrefs` and the `:settings` UI, plus a global **Reset All** (`SECTION_ALL`).
2. **Zero-Standby Media Assets**: Every bitmap (keyboard backdrop, per-group/per-key images, clipboard thumbnails) and `SoundPool` instance MUST be released/recycled in `onWindowHidden()` / `onTrimMemory()`.
3. **Compile-on-Apply**: Heavy work (image resizing to exact `RGB_565` dimensions, Gaussian blur, CSS parsing, JSON layout flattening, audio validation) runs **once** in `:settings` when the user taps **Apply** — never per-frame inside the IME.
4. **Pure Vector Chrome**: Never use emoji characters as UI chrome icons; use Canvas vector paths in the IME and Material vector drawables in `:settings`.
5. **Offline & Private**: Zero telemetry, zero cloud sync, zero Accessibility permission required.

## 3. Memory Budget Targets

| Configuration | Active IME PSS | Standby IME PSS | Standby Graphics |
| :--- | :---: | :---: | :---: |
| Base IME (Solid / Gradient CSS) | `~15 – 22 MB` | `~8 – 11 MB` | `0 KB` |
| + Full Image Backdrop + Per-Key Images (`RGB_565`) | `~17 – 24 MB` | `~8 – 11 MB` | `0 KB` |
| + Custom Synth / Custom Audio (4 channels) | `+0.1 – 0.3 MB` | `~8 – 11 MB` | `0 KB` |
| + Custom Keymap, Flick & Layers | `< +16 KB` | `~8 – 11 MB` | `0 KB` |

## 4. Release Roadmap (`v1.8.x` = Freedom Series)

| Phase | Target | Focus | Status | Spec |
| :--- | :--- | :--- | :---: | :--- |
| **Phase 1 & 2** | `v1.8.0` | **Text, Control, Visual & Audio Freedom**: Per-Section Reset, Text Shortcuts (`{{date}}`/`{{time}}`/`{{clip}}`/`{{cursor}}`), Custom Top Bar (8 tools + Undo/Incognito), Remappable Gestures & Backspace Swipe Undo, `.tlprofile` Export/Import, Keyboard & Per-Group / Per-Key `RGB_565` Images (pre-blur + dim), Custom `.ttf`/`.otf` Font Import, Extended CSS (45+ properties + `key[char]`), Sound Studio (PCM Synth + 4-channel Custom Audio) & Release Haptics | Released (`v1.8.0`) | [V190_VISUAL_AUDIO_SPEC.md](V190_VISUAL_AUDIO_SPEC.md) |
| **Phase 3** | `v1.8.2` | **Visual Keymap, 4-Way Flick & Custom Layers Studio**: Tap-to-Edit on 60fps keyboard preview (`Tap`, `Long-Press`, `Flick U/D/L/R`, `Double-Tap`, `Weight`, per-key color/image jump), built-in **Coding Layer** (`{}[]()=>!=&&|| Tab Esc`) & **Numpad Layer**, user-defined layers, Top Bar Layer Switcher, Per-Key & Per-Layer Reset | Released (`v1.8.2`) | [V182_KEYMAP_LAYERS_PLAN.md](V182_KEYMAP_LAYERS_PLAN.md) |
| **Phase 4** | `v1.8.3` | **Contextual Profiles & Power Tools**: Offline Per-App Auto-Switch (`EditorInfo`), Macro Chains, User Dictionary Manager, Custom Kaomoji & Pinned Clipboard Folders | Planned | — |
| **Later** | `v1.9.0+` | Split Keyboard & Floating Mode (deferred per user priority) | Deferred | — |
