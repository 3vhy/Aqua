# Aqua 1.4.0 — Module testing report

Every result below comes from a real Minecraft 1.21.11 client, driven by the game-test section
`module_matrix` (`src/gametest/java/dev/aqua/gametest/ModuleMatrix.java`). It was run twice:

* **dev**: Loom's development client (Yarn names), Aqua and Fabric API.
* **release jar + Sodium + Iris + Mod Menu**: the remapped release jar `aqua-client-1.4.0+mc1.21.11.jar` in the
  production game with Sodium 0.8.14, Iris 1.10.8 (no shader pack) and Mod Menu 17.0.1 (`runCompatGameTest`).

Graphics are Mesa llvmpipe (software OpenGL, no GPU) under Xvfb; sound is OpenAL's null device.

## What the matrix does for every module

1. Switches it on and draws three frames in first person, three in third person, then six more.
2. Tries every setting: every choice of every option, numbers at their minimum and at their maximum,
   switches both ways, colours, text with accents and Chinese characters, list entries added and
   removed, keys set and cleared. Buttons (such as "Reset all") are not pressed, as they act on
   the other settings; the count of buttons not pressed is in the table of the raw results.
3. Sets a key bind (F10) and clears it.
4. Exports its config, changes a number, imports the config back and checks the number came back.
5. Switches it off and puts its settings back.

A module **fails** if Aqua's error handling reported a problem while it was on (a render or tick
error, which also switches the module off), if a setting threw, if the key bind did not set or
clear, or if the config did not restore. **Retested** means the module was changed in this update and
went through the matrix again afterwards (in both environments).

## Results: one row per registered module (120 modules)

| Module | Id | Status | Bugs found | Fix applied | Retested |
|---|---|---|---|---|---|
| Aura | `orbit` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Cape | `cape` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Floating Relics | `floating_relics` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Halo | `halo` | PASS dev, PASS Sodium/Iris; 5 / 5 settings | None found | — | Not needed (no bug found) |
| Hats | `hats` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Jump Circles | `jump_circles` | PASS dev, PASS Sodium/Iris; 6 / 6 settings | None found | — | Not needed (no bug found) |
| Jump Effects | `jump_effects` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Motes | `particles` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Pet | `pet` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Pharaoh Headdress | `pharaoh_headdress` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Player Trail | `player_trail` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Projectile Trails | `projectile_trails` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Swing Trails | `swing_trails` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Trail | `dash_trail` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Wings | `wings` | PASS dev, PASS Sodium/Iris; 6 / 6 settings | None found | — | Not needed (no bug found) |
| Account | `account` | PASS dev, PASS Sodium/Iris; 6 / 6 settings | None found | — | Not needed (no bug found) |
| Armour Status | `armor` | PASS dev, PASS Sodium/Iris; 11 / 11 settings | None found | — | Not needed (no bug found) |
| Clock | `clock` | PASS dev, PASS Sodium/Iris; 8 / 8 settings | None found | — | Not needed (no bug found) |
| Compass | `compass` | PASS dev, PASS Sodium/Iris; 8 / 8 settings | None found | — | Not needed (no bug found) |
| Coordinates | `position` | PASS dev, PASS Sodium/Iris; 11 / 11 settings | None found | — | Not needed (no bug found) |
| CPS | `cps` | PASS dev, PASS Sodium/Iris; 7 / 7 settings | None found | — | Not needed (no bug found) |
| Custom Hotbar | `hotbar` | PASS dev, PASS Sodium/Iris; 8 / 8 settings | None found | — | Not needed (no bug found) |
| FPS | `performance` | PASS dev, PASS Sodium/Iris; 9 / 9 settings | None found | — | Not needed (no bug found) |
| Held Item | `held_item` | PASS dev, PASS Sodium/Iris; 8 / 8 settings | None found | — | Not needed (no bug found) |
| Hotkeys | `keybinds` | PASS dev, PASS Sodium/Iris; 7 / 7 settings | None found | — | Not needed (no bug found) |
| HUD | `hud` | PASS dev, PASS Sodium/Iris; 0 / 0 settings | None found | — | Not needed (no bug found) |
| Inventory | `inventory` | PASS dev, PASS Sodium/Iris; 7 / 7 settings | None found | — | Not needed (no bug found) |
| Island | `island` | PASS dev, PASS Sodium/Iris; 8 / 8 settings | None found | — | Not needed (no bug found) |
| Item Counter | `item_counter` | PASS dev, PASS Sodium/Iris; 9 / 9 settings | None found | — | Not needed (no bug found) |
| Keystrokes | `keystrokes` | PASS dev, PASS Sodium/Iris; 10 / 10 settings | None found | — | Not needed (no bug found) |
| Module List | `module_list` | PASS dev, PASS Sodium/Iris; 12 / 12 settings | None found | — | Not needed (no bug found) |
| Notifications | `notifications` | PASS dev, PASS Sodium/Iris; 6 / 6 settings | None found | — | Not needed (no bug found) |
| Now Playing | `music_card` | PASS dev, PASS Sodium/Iris; 10 / 10 settings | Did not match the reference layout. | New default Island style: card with controls and progress, lyric pill with equaliser and line transitions, next line below. | Yes, after the fix, in both environments |
| Ping | `network` | PASS dev, PASS Sodium/Iris; 8 / 8 settings | None found | — | Not needed (no bug found) |
| Potion Effects | `effects` | PASS dev, PASS Sodium/Iris; 9 / 9 settings | None found | — | Not needed (no bug found) |
| Scoreboard | `scoreboard` | PASS dev, PASS Sodium/Iris; 8 / 8 settings | None found | — | Not needed (no bug found) |
| Server Address | `server_address` | PASS dev, PASS Sodium/Iris; 6 / 6 settings | None found | — | Not needed (no bug found) |
| Session Timer | `session_timer` | PASS dev, PASS Sodium/Iris; 7 / 7 settings | None found | — | Not needed (no bug found) |
| Status Bar | `status_bar` | PASS dev, PASS Sodium/Iris; 11 / 11 settings | None found | — | Not needed (no bug found) |
| Target HUD | `target_hud` | PASS dev, PASS Sodium/Iris; 8 / 8 settings | None found | — | Not needed (no bug found) |
| Watermark | `watermark` | PASS dev, PASS Sodium/Iris; 8 / 8 settings | None found | — | Not needed (no bug found) |
| Weather | `weather_card` | PASS dev, PASS Sodium/Iris; 9 / 9 settings | None found | — | Not needed (no bug found) |
| 3D Hand | `three_d_hand` | PASS dev, PASS Sodium/Iris; 0 / 0 settings | None found | — | Not needed (no bug found) |
| 3D Skins | `character_skin` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| CS Knife | `knives` | PASS dev, PASS Sodium/Iris; 15 / 16 (1 button not pressed) settings | None found | — | Not needed (no bug found) |
| Emotes | `emotes` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Hand Movement | `hand_pose` | PASS dev, PASS Sodium/Iris; 11 / 11 settings | None found | — | Not needed (no bug found) |
| Hand Shader | `hand_shader` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Name Protect | `name_protect` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Skin Change | `skin_protect` | PASS dev, PASS Sodium/Iris; 2 / 3 (1 button not pressed) settings | None found | — | Not needed (no bug found) |
| Slow Swing | `slow_swing` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Swing Animation | `animations` | PASS dev, PASS Sodium/Iris; 9 / 9 settings | None found | — | Not needed (no bug found) |
| Afterglow | `kill_effects` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Ambience | `ambience` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Attack Indicator | `attack_indicator` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Block Overlay | `block_outline` | PASS dev, PASS Sodium/Iris; 5 / 5 settings | None found | — | Not needed (no bug found) |
| Bokeh | `bokeh` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Chroma | `chroma` | PASS dev, PASS Sodium/Iris; 5 / 5 settings | None found | — | Not needed (no bug found) |
| Color Grading | `color_grading` | PASS dev, PASS Sodium/Iris; 7 / 7 settings | None found | — | Not needed (no bug found) |
| Crystal Pulse | `crystal_pulse` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Custom Crosshair | `crosshair` | PASS dev, PASS Sodium/Iris; 6 / 6 settings | None found | — | Not needed (no bug found) |
| Custom Glint | `custom_glint` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Custom Rain | `custom_rain` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Cute World | `cute_world` | PASS dev, PASS Sodium/Iris; 7 / 7 settings | None found | — | Not needed (no bug found) |
| Cyberspace | `cyberspace` | PASS dev, PASS Sodium/Iris; 5 / 5 settings | None found | — | Not needed (no bug found) |
| Damage FX | `damage_fx` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Fireflies | `fireflies` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Floating Cubes | `floating_cubes` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Glass | `glass` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Glass Floor | `glass_floor` | PASS dev, PASS Sodium/Iris; 5 / 5 settings | None found | — | Not needed (no bug found) |
| Hand Glow | `hand_glow` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Haze | `world_tint` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Hit FX | `hit_fx` | PASS dev, PASS Sodium/Iris; 9 / 9 settings | None found | — | Not needed (no bug found) |
| Hit Particles | `hit_particles` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Low Fire & Shield | `low_overlays` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Low Health Warning | `low_health_warning` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Mist | `custom_fog` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Motion Blur | `motion_blur` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Nametag Style | `nametag_style` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Nametags | `nametags` | PASS dev, PASS Sodium/Iris; 18 / 18 settings | No ping, distance, armour or held items; health always white; no opacity, outline, spacing or distance-size settings. | Rounded pill with head, badge, rank, name, coloured health, ping and distance; armour and held items with glint and durability; new settings; item pictures reused per player and dropped 5 s after a player is gone. | Yes, after the fix, in both environments |
| No Block Rotation | `no_block_rotation` | PASS dev, PASS Sodium/Iris; 0 / 0 settings | None found | — | Not needed (no bug found) |
| Place Animation | `place_animation` | PASS dev, PASS Sodium/Iris; 10 / 10 settings | Only four styles; no duration, speed, starting scale, easing, glow, transparency, particle or limit settings. (Fixed in 1.3.0: the block was not hidden under Fabric's renderer; the growing copy was drawn black.) | Seven modes (Smooth Scale, Bounce, Fade In, Slide Up, Pop, Elastic, Glow) and every requested setting; blocks drawn by code keep their own picture; refused placements give the block back. | Yes, after the fix, in both environments |
| Radiance | `item_glow` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Rain Splashes | `rain_splashes` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Shockwave | `shockwave` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Skeleton | `skeleton` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Sky | `custom_sky` | PASS dev, PASS Sodium/Iris; 12 / 12 settings | None found | — | Not needed (no bug found) |
| Sky Lyrics | `sky_lyrics` | PASS dev, PASS Sodium/Iris; 11 / 11 settings | A repeated line (a chorus) did not count as a new line; pausing hid the lyrics; a seek or skip slid through lines; no glow strength, opacity or height setting; lyrics in other scripts showed '?'. | Lines tracked by song and line number; paused lines stay (dimmed); stop or song change clears at once; seeks fade straight to the right line; Glow, Opacity and Height added; system-font fallback for other scripts. | Yes, after the fix, in both environments |
| Time Changer | `time_changer` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Totem Pop Effect | `pop_effect` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Totem Spirit | `totem_spirit` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Water Colour | `water_colour` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Weather Changer | `weather_changer` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Wind | `wind` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| World Join Effect | `world_join_effect` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Aqua Badge | `aqua_badge` | PASS dev, PASS Sodium/Iris; 4 / 4 settings | None found | — | Not needed (no bug found) |
| Auto Jump | `auto_jump` | PASS dev, PASS Sodium/Iris; 0 / 0 settings | None found | — | Not needed (no bug found) |
| Auto Reconnect | `auto_reconnect` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Background FPS Limit | `unfocused_fps` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Chat Macro | `chat_macro` | PASS dev, PASS Sodium/Iris; 13 / 13 settings | None found | — | Not needed (no bug found) |
| Chat Style | `chat_style` | PASS dev, PASS Sodium/Iris; 5 / 5 settings | None found | — | Not needed (no bug found) |
| Coord Snapper | `coord_snapper` | PASS dev, PASS Sodium/Iris; 3 / 4 (1 button not pressed) settings | None found | — | Not needed (no bug found) |
| Creamy Keys | `creamy_keys` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Custom Fov | `custom_fov` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Death Waypoints | `death_waypoints` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Discord Presence | `discord_presence` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Effect Budget | `effect_budget` | PASS dev, PASS Sodium/Iris; 1 / 2 (1 button not pressed) settings | None found | — | Not needed (no bug found) |
| Freelook | `freelook` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Media Hider | `media_hider` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Music Player | `music` | PASS dev, PASS Sodium/Iris; 8 / 13 (5 buttons not pressed) settings | None found | — | Not needed (no bug found) |
| Particle Limiter | `particle_limiter` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Performance | `performance_mode` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Screenshot Notifications | `screenshot_toast` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Smooth Camera | `smooth_camera` | PASS dev, PASS Sodium/Iris; 1 / 1 settings | None found | — | Not needed (no bug found) |
| Sneak | `toggle_sneak` | PASS dev, PASS Sodium/Iris; 0 / 0 settings | None found | — | Not needed (no bug found) |
| Sprint | `toggle_sprint` | PASS dev, PASS Sodium/Iris; 0 / 0 settings | None found | — | Not needed (no bug found) |
| Streamer Mode | `streamer_mode` | PASS dev, PASS Sodium/Iris; 2 / 2 settings | None found | — | Not needed (no bug found) |
| Waypoints | `waypoints` | PASS dev, PASS Sodium/Iris; 7 / 10 (3 buttons not pressed) settings | None found | — | Not needed (no bug found) |
| Weather Notifier | `weather_notifier` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Zoom | `zoom` | PASS dev, PASS Sodium/Iris; 6 / 6 settings | None found | — | Not needed (no bug found) |

## Whole-client checks

dev:
* PASS  All modules on together, first and third person
* PASS  Nether, End and back to the Overworld with everything on
* PASS  Death and respawn with everything on
* PASS  GUI scales 1-4 and auto at 1280x720, 1920x1200, 2560x1080 and 1024x768, with the menu, title, pause screen and HUD
* Memory: 436 MB in use before everything was switched on, 493 MB after it was all switched off again (after a garbage collection; no leak seen)
* PASS  Profile switching keeps each profile's own settings

release jar + Sodium + Iris + Mod Menu:
* PASS  All modules on together, first and third person
* PASS  Nether, End and back to the Overworld with everything on
* PASS  Death and respawn with everything on
* PASS  GUI scales 1-4 and auto at 1280x720, 1920x1200, 2560x1080 and 1024x768, with the menu, title, pause screen and HUD
* Memory: 411 MB in use before everything was switched on, 467 MB after it was all switched off again (after a garbage collection; no leak seen)
* PASS  Profile switching keeps each profile's own settings

Frame times (software rendering, so only rough): baseline frame time with every module off: 51.8 ms in dev; baseline frame time with every module off: 41.4 ms with Sodium.
Per-module frame times on llvmpipe were within the run-to-run noise of the baseline: no module stood
out. They say nothing about a real graphics card, so they are not listed as performance results.

## Full suite and restart

The full game-test suite (`tools/run_gametests.sh`, dev) launches the game twice. **Launch 1: 466
checks PASS, 0 FAIL** (title screen, menus, every page, the HUD and its editor, keybinds, music and
lyrics, knives, nametags, the glass interface, cosmetics, a world join and the settings sweep among
them). **Launch 2, a fresh start: 5 checks PASS, 0 FAIL**: settings, theme, HUD layout and binds came
back after the restart, knife slots came back, the compass position came back, and a deliberately
broken profile file was set aside with defaults restored.

## Menus

`visuals_home` pressed every entry of both menus and checked what opened (dev and release jar with
Sodium, Iris and Mod Menu, both all PASS):

* Title: Singleplayer → world list; Multiplayer → the multiplayer warning (first time) or server list;
  Options → options. Accounts opens the account panel (checked in screenshots).
* Pause: Advancements, Statistics, Options, Aqua Settings, HUD Editor, Open to LAN, Resume Game.

## Other checks run in this update

* `sky_lyrics` and `music`: lyrics with curly quotes, dashes, accents and symbols; following your view
  after turning round; .lrc parsing; pause and resume from the position; synced lyrics fetched from
  LRCLIB for a song without a .lrc file; covers; lyrics switched off. All PASS.
* `nametags`: head, badge and name; no health until the server sends it; real health with absorption;
  HP and hearts; the server's below-name health score; the team prefix kept; your own tag in third
  person; armour and held items with glint and durability (screenshot). All PASS.
* `visuals_hits`: every Place Animation mode placed and caught mid-animation (screenshots), and the
  mesh hide counted for every placement.

## Bugs found outside single modules (all fixed and retested)

| Where | Bug | Fix | Retested |
|---|---|---|---|
| Pause menu | The new menu drew its blurred background twice per frame, and the game allows one blur per frame: the client crashed when the menu opened. | The background is drawn once, by the game, before the menu. | Yes: `visuals_home` (dev and release jar with Sodium/Iris) and the full suite |
| Text everywhere | Letters Inter lacks (Chinese, Japanese, Korean, Thai, ...) were drawn as "?". | The system's sans-serif font draws them. | Yes: `sky_lyrics` and the matrix's text setting values |
| Test suite | The menu checks compared class names, which are obfuscated in the release jar, so they reported failures for screens that had opened correctly. | They compare the classes themselves. | Yes: all entries PASS with the release jar |
| Test suite | The banned-name scan flagged the cosmetic named Aura (from 1.2.0) as a combat aura. | That one cosmetic's name is exempt; its id is still scanned. | Yes: full suite |
| Test suite | A check still expected the vanilla hotbar by default, which 1.3.1 changed on purpose. | The check expects the square hotbar. | Yes: full suite |

## Not tested in Minecraft (and why)

* **Real multiplayer servers.** The test client has no network and no account. Multiplayer code
  paths were tested with the integrated server, and other players with a client-side player
  (nametags, health from the server, ranks, the below-name score). Ping on nametags only shows when
  a server reports a latency, which the integrated server does not.
* **Quit** on the title screen and **Disconnect / Save & Quit** on the pause menu were not pressed by
  the matrix (they end the test). They press the game's own buttons, which the full suite's restart
  run uses.
* **Accounts switching**: not possible from inside the game; the panel shows the current account.
* **Iris with a shader pack**: Iris was loaded without a shader pack; with a pack, Iris draws the
  world itself and the depth effects (Chroma, Cyberspace, Glass Floor) may not apply.
* **A real graphics card**: all runs used software OpenGL. Frame times on real hardware were not
  measured.
* **Chinese, Japanese and Korean letters** depend on the fonts installed on your computer; the test
  machine has none, so those letters were checked only for not crashing.
