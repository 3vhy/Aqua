# Aqua redesign (Visuals edition): working notes

A record of the redesign, one milestone at a time. Each milestone stops for review.

## 1. Inspection report

### Platform
| | |
|---|---|
| Minecraft | **1.21.11** |
| Loader | **Fabric** 0.20.1, Fabric API 0.141.6+1.21.11, Yarn 1.21.11+build.6, Loom 1.14.10, Gradle 9.2.1, Java 21 |
| Sodium / Iris | optional; the `compat` game-test run loads the real Modrinth jars (Sodium 0.8.14, Iris 1.10.8) |

**How 1.21.11 draws GUI.** The GUI is *deferred*: a screen's `render` only records render-state
elements (`SimpleGuiElementRenderState`) into `GuiRenderState`. `GuiRenderer` prepares every layer's
vertices first and draws afterwards, layer by layer. Custom shaders are `RenderPipeline`s registered
with `RenderPipelines.register`, with GLSL in `assets/aqua/shaders/core` and uniforms as std140 blocks.
Vanilla allows **one blur per frame** (`DrawContext.applyBlur`, run between layers). Aqua's
`GuiRendererMixin` hooks the frame start, the blur layer and the frame end. Off-screen passes use
`GpuTexture`s with `CommandEncoder.createRenderPass`.

### What Aqua already has
* **Modules:** `module/Module` (id, name, description, category, default state, keywords, typed
  settings, a `Keybind`, "show in module list", toggle message, per-module copy/paste config).
  Registered in `Modules.create()`, owned by `ModuleManager`. About 110 modules.
* **Categories:** the `Category` enum (HUD, Visuals, Cosmetics, Quality of Life, Performance). The
  current panel menu regroups them into 8 video panels in `gui/click/MenuPanel`.
* **Settings:** Bool, Number (min/max/step/unit), Enum, Color, String, List, Key and Action. Each has
  a description, visibility rules, change listeners, validation and JSON.
* **Keybinds:** `KeybindManager` registers vanilla key bindings (menu = Right Shift, zoom, freelook,
  emote wheel, inspect, HUD editor, music). Per-module binds can be any key or mouse button, with
  conflict detection.
* **Config:** `ConfigManager` writes under `config/aqua/`: `aqua.json` (global) and
  `profiles/<name>.json` (modules, settings, binds, HUD layout, theme). Writes are atomic, broken
  files are quarantined, saving is debounced and sharing uses `AQUA1:` codes (deflate + base64).
* **ClickGUI:** `gui/ClickGuiScreen` is a floating-panel menu in a 640×360 virtual canvas. It is built
  on `gui/Ui` (an immediate-mode widget kit) and `SettingsCard`, with pages for Wardrobe, Music,
  Friends, Themes, Settings, Profiles and Keybinds.
* **HUD:** `hud/HudWidget` (a Module with anchor, offset, scale, opacity and lock), `HudManager`,
  `HudEditorScreen` (snapping, nudging, lock and hide) and 18 widgets. `HudFallback` covers mods that
  skip the HUD layer.
* **Rendering primitives:** an SDF rounded-rect shader (per-corner colours, border, soft shadow),
  frosted glass, the Inter TTF font baked into glyph atlases at each pixel size, a vector icon set
  rasterised per size, an exponential `Anim`, and a 7-colour `Theme`. World effects have their own
  buffers (`render/world/FxBuffers`) and post passes (`render/PostFx`).
* **Tests:** a real-client game-test suite (`src/gametest`) run under Xvfb with software GL. It
  launches twice to check persistence, and has `production` and `compat` (Sodium, Iris, Mod Menu)
  modes. It saves screenshots.

### What was missing for the new design (milestone 1 fills these)
| Needed | Before | Now |
|---|---|---|
| SDF rounded rects | yes | unchanged, plus a `RingState` SDF **ellipse ring** (line or glow, with the back half fading) for the orbit |
| Backdrop blur | quarter-size Gaussian, 1–5 passes, one global strength | **dual-filter Kawase** chain, strength per capture in levels relative to 1080p (resolution independent), **cached** while the camera is still |
| Glow | only via the soft-shadow path, which the "Soft shadows" setting turns off | `Paint.glow / radial / ringGlow` (never gated), with large glows drawn at a reduced scale |
| TTF font | per-size atlases, no kerning, no letter spacing | **pair kerning** read from Inter (one de Bruijn layout per weight at load) and **letter spacing** |
| Theme tokens | 7 colours, cyan default | `design/Tokens` (every token in the brief). New default theme **Nebula** (#880FF9). The gradient is derived from any accent so one colour drives everything |
| Animation | exponential approach | `design/Spring` (damped spring, keeps velocity, frame-rate independent) with `Motion` presets; honours *Reduced motion* and *Animation speed* |
| Scaling | 640×360 canvas scaled to the window | `design/Logical`: 1920×1080 logical px scaled by window height / 1080 × UI scale, independent of GUI scale. Portrait windows follow the vertical reference shots instead (576×1024 is a 432 px wide column, 1.33 px per logical px); the two rules blend between 5:4 and 9:10. `narrow()` for the 2-column portrait layout |
| Framebuffers for world effects | yes (`FxBuffers`, `PostFx`) | unchanged for now (Sky shader skies come in milestone 5) |

### Hard-rule audit (§0)
Two existing features are on the forbidden list and were **removed**: the **Staff List** HUD widget
and **Target Marker** (the same thing as "Target ESP"). Their tests and menu entries went with them.
The in-game test's static scan of module names and ids now also covers every name on the §0 list.

The old panel menu had a "Movement" panel (Auto Jump, Toggle Sneak, Toggle Sprint) and a "Combat"
panel (hit and kill effects, trails, attack indicator; all cosmetic). They are now **Controls** and
**Hit Effects**. The new menu in milestone 2 replaces these panels with the Render, Player,
Cosmetics, Utility and HUD categories.

Kept after review (not on the list, and none sees hidden information; the owner chose to keep them):
* **Toggle Sprint / Toggle Sneak / Auto Jump:** vanilla has all three as options.
* **Chat Macro:** one key press sends one chat message or command that the player wrote.
* **Waypoints / Death Waypoints:** markers the player places, drawn with a light beam.
* **Freelook:** listed as allowed (Utility), with the per-server disable list to come in Settings.

### Decisions from review
* The default accent stays violet `#880FF9` (not Aqua's cyan).
* The water drop is Aqua's mascot: it sits at the centre of the orbit, the splash and the title screen.
* The old panel menu is removed completely (no fallback). Its pages moved into the new menu:
  Theme, Interface, HUD options and Keybinds into **Settings**; Profiles into **Configs**; Friends
  into **Profile**; the Wardrobe's previews and the Music player into the settings sheets of their
  modules.
* Categories: every module now belongs to **Render**, **Player**, **Utility**, **HUD** or
  **Cosmetics** (`module/Category`). The old Visuals, Quality of Life and Performance groups are gone.

## 2. Milestones
1. **Inspection + design-system primitives**: done, see `design/` and `StyleGuideScreen`
   (Ctrl + Right Shift in game). Screenshots: `docs/screenshots/redesign/m1-*.jpg` (the in-game
   test's `design_system` section takes them at 1920×1080 and 576×1024).
2. **Orbit + category grid + settings sheet + all controls + search**: done, see `design/menu/`.
   Removing the old menu meant its pages had to move, so the Configs, Profile and Settings pages
   (milestone 4) were built here too. Screenshots: `docs/screenshots/redesign/m2-*.jpg` (the
   test's `menu_layouts` section takes them at 1920×1080 and 576×1024).
3. HUD framework + editor + 19 elements incl. the custom hotbar toggle.
4. Configs + Profile (mock `ClientApi`) + Settings: the pages exist (see 2); what is left is the
   import/export modals (refs 10–12) and the online profile.
5. Render modules (Sky first), then Player, Cosmetics, Utility.
6. Title screen, splash, other screens, toasts.
7. Live preview mode.

## 3. The menu (milestone 2)

`design/menu/MenuScreen` is the only Aqua menu (`gui/Menus.create`). It is drawn in logical pixels
with an immediate-mode input model (`Gui`): every control is a call that draws itself and reports
what happened this frame, keyed by a stable id that keeps its springs (hover, toggle, open).

| Piece | Class | Reference |
|---|---|---|
| Orbit: the mascot drop in a tilted ring of places; drag, scroll or ←/→ to turn, Enter to open | `OrbitView` | 01, 03 |
| Category page: top bar with morphing tabs, title, "• N of M active", 2–4 column card grid | `MenuScreen.pageView`, `ModuleGrid` | 02, 04 |
| Settings sheet: header, Enabled row, picture grids, setting rows, Module options, Reset | `Sheet`, `Rows` | 05, 06 |
| 3D preview for looks (360° turn, drag to spin, double-click resets) | `Stage` | 06 |
| Colour picker: SV square, hue and alpha bars, presets, "Follow the accent colour" | `Controls.picker` | 07 |
| Configs: library grid, current-config bar (load, rename, duplicate, copy code, save file, delete), import | `ConfigsPage` | 09 |
| Profile: Aqua ID card with the round head in an orbit ring; Friends with online players | `ProfilePage` | 13, 14 |
| Settings: theme and custom palette, keys with conflicts, interface, HUD, reset | `SettingsPage` | — |
| Search: modules, settings and places, ranked, grouped by category; ↑/↓ and Enter | `SearchView` | — |

Input, everywhere in the menu:
* Card: click toggles, right-click or the sliders glyph opens the sheet, middle-click waits for a key
  (Escape cancels, Backspace clears).
* Typing anywhere (or `/`) searches; a module whose name matches is the "Best match" at the top.
* Escape steps back: closes a dropdown or picker, then the sheet, then search, then the page (back
  to the orbit), then the menu. Tab / Shift+Tab move between pages.
* Toggles from the menu are quiet (no toast); when another mod already does a module's job the
  switch stays off and a note says which mod.

Wardrobe → sheets: Character looks, Wings, Hats and Cape show 3D picture grids; Knives and Kill
Effects show icon grids; Atmosphere shows painted sky thumbnails; Emotes has its emote grid; Music
has the now-playing card, lyrics and library.
