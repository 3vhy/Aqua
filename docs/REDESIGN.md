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
* **TP Macro (added in 1.4.1 at the owner's request; "auto tpa" was on the §0 list until then):**
  sends /tp, /tpa or /tpahere on a timer only to names the player lists, for servers that allow
  automated requests. Safeguards: never faster than one command every 3 s; a command missing from the
  server's command list is never sent; "no permission" or "unknown command" stops it; "wait N
  seconds" replies are waited out; a spam warning doubles the delay; a player who accepts or declines
  is not asked again; nothing is sent while disconnected. "auto tpa" was taken off the test's
  banned-name scan with a comment saying why.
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
3. **HUD framework + editor + 19 elements + the custom hotbar toggle**: done, see `hud/`. Screenshots:
   `docs/screenshots/redesign/m3-*.jpg` (the test's `hud_editor` and `hud_elements` sections).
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

## 4. The HUD (milestone 3)

**HUD pixels.** The HUD is laid out in pixels of a 1080-row screen (`HudManager.ratio()`, `unit()`,
`push`/`pop`): it scales with the window's height only, so it is the same size whatever Minecraft's
GUI scale is and a portrait window keeps a landscape one's proportions. Layouts saved before this
change are in GUI units; a config without the `"units": 2` marker resets every element to its default
place once (and the left column and top centre are stacked again). Elements docked bottom-centre sit
above Minecraft's own bottom HUD (`hotbarClearance()`: hotbar, bars, armour and the held item's name).

**Every element** (`HudWidget`) has a Look group: scale, background and its strength, accent colour,
text shadow and alignment (Auto follows the screen side). Shared parts live in `HudKit` (glass pills,
rows of icon + value + unit, bars, a live graph) and `HudData` (ping, server, clock, session).

| # | Element | id | Default | Reference |
|---|---|---|---|---|
| 1 | Watermark: drop + AQUA wordmark | `watermark` | on, top-left | 18 |
| 2 | FPS: pulse icon, value, live bar graph | `performance` | on | 18 |
| 3 | Coordinates: Card (X/Y/Z + facing, "South +Z") or Inline (X · Y · Z) | `position` | on | 18, 19 |
| 4 | Compass: strip (ticks, names, N in accent, heading mark and degrees) or dial | `compass` | on, top centre | 18 |
| 5 | Module List: Pills (accent bar on the outer edge) or Clean; slides in and out | `module_list` | on, top-right | 18, 25 |
| 6 | Keystrokes: minimal W/A S D, LMB/RMB with CPS, a line for Space; or Boxes. A key lights the instant it goes down and fades in 60 ms | `keystrokes` | off | 22 |
| 7 | CPS | `cps` | off | — |
| 8 | Status Bar: ping, server, clock, FPS; accent icons, no background | `status_bar` | off | 24 |
| 9–11 | Ping, Server Address, Clock | `network`, `server_address`, `clock` | off | — |
| 12 | Notifications: glass card, accent tile, accent sub-line, lifetime line | `notifications` | on, above the hotbar | 19, 21 |
| 13 | Target HUD: face, name, item tag, hearts, distance, segmented bar, pops / off-hand / armour | `target_hud` | on, beside the crosshair | 20, 23 |
| 14 | Custom hotbar (a switch, not a widget; see below) | `hotbar` | off | 21 |
| 15 | Armour Status | `armor` | off | — |
| 16 | Held Item: icon, durability left (or the stack count), thin bar | `held_item` | on, right middle | 18 |
| 17 | Potion Effects: pills with the effect icon, "Night Vision II", timer, tinted outline | `effects` | on | — |
| 18 | Now Playing (Music) | `music_card` | on, hidden while idle | — |
| 19 | Session Timer | `session_timer` | off | — |

The Target HUD shows only the entity you are hitting, and hides 3 s after your last hit. Its heart
number is the target's health as the server already sends it to every client (vanilla shows it for
mounts, not for other mobs or players); it is a setting, **Health number**, on by default. Armour %
comes from armour points, which follow from the armour you can see them wearing.

**Custom hotbar** (`hud/hotbar/CustomHotbar`): off means the vanilla hotbar. On: no stone frame;
each slot sits on its own soft frosted tile (rounded, or circles), the off-hand to the side with a gap,
and the row floats 7.5 GUI units above the bottom of the screen. Hearts, armour, hunger, air, the
experience bar and the held item's name move up by the same amount (`Hooks.hotbarLift()`), as in
refs 19–21. The selected slot is an accent tile that slides (Box, Underline or Glow) in 70 ms by
default, without overshoot (**Slide time**, 0–200 ms; 0 jumps); pale durability bars,
counts in the UI font, the experience bar as a thin accent line with the level in a small dark badge
just above it, and "• Item name" in accent that fades after about 2 s. Settings: scale, spacing, slot
backgrounds, highlight style, slide time, durability bars, experience line, item name. It is switched from the HUD tab's header
and the editor's toolbar (right-click there for its settings).

**HUD editor** (`hud/editor/HudEditorScreen`; HUD tab → Edit layout, or its key): the world stays
visible behind a light dim. Drag an element (it snaps to the screen's edges and centre and to other
elements, with accent guide lines; hold Alt to place freely); scroll over it to scale; right-click for
its settings in a side panel; arrows nudge (Shift for 10), L locks, R resets, H or Delete hides.
The toolbar holds Elements (a list to show, hide and open any element), Reset layout, Snap, the
Custom hotbar switch and Done, and moves down out of the way of anything at the top centre.
Esc closes the panel, then the list, then the editor.
