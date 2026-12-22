# Aqua 1.4.2 — Module testing report

Every result below comes from a real Minecraft 1.21.11 client, driven by the game-test section
`module_matrix` (`src/gametest/java/dev/aqua/gametest/ModuleMatrix.java`). It was run twice:

* **dev**: Loom's development client (Yarn names), Aqua and Fabric API.
* **release jar + Sodium + Iris + Mod Menu**: the remapped release jar `aqua-client-1.4.2+mc1.21.11.jar` in the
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

## Results: one row per registered module (121 modules)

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
| TP Macro | `tp_macro` | PASS dev, PASS Sodium/Iris; 11 / 11 settings | 1.4.2 (reported by the owner): the server's "User disabled tpahere requests" was not understood, so the player kept being asked up to the limit; the countdown then read "Next /tpahere" with no name although nothing was due; reaching the limit gave no reason; the command stepper changed with one click. 1.4.1, found while testing: a player not in the tab list showed as Queued until their turn came; the panel's countdown bar moved with no player set; the countdown pill covered the notification cards above the hotbar; long setting descriptions were cut off; the test's own /tp check read a command left over from an earlier step. | 1.4.2: "requests turned off" replies stop the requests to that player; the countdown always names the player or says who it waits on; a note gives the reason at the limit; No limit option; three command buttons. 1.4.1: online status refreshed twice a second; the bar only fills while a command is scheduled; the pill steps above the cards; shorter descriptions; Start over clears the last command. | Yes, after the fix, in both environments |
| Waypoints | `waypoints` | PASS dev, PASS Sodium/Iris; 7 / 10 (3 buttons not pressed) settings | None found | — | Not needed (no bug found) |
| Weather Notifier | `weather_notifier` | PASS dev, PASS Sodium/Iris; 3 / 3 settings | None found | — | Not needed (no bug found) |
| Zoom | `zoom` | PASS dev, PASS Sodium/Iris; 6 / 6 settings | None found | — | Not needed (no bug found) |

## Whole-client checks

dev:
* PASS  All modules on together, first and third person
* PASS  Nether, End and back to the Overworld with everything on
* PASS  Death and respawn with everything on
* PASS  GUI scales 1-4 and auto at 1280x720, 1920x1200, 2560x1080 and 1024x768, with the menu, title, pause screen and HUD
* Memory: 436 MB in use before everything was switched on, 494 MB after it was all switched off again (after a garbage collection; no leak seen)
* PASS  Profile switching keeps each profile's own settings

release jar + Sodium + Iris + Mod Menu:
* PASS  All modules on together, first and third person
* PASS  Nether, End and back to the Overworld with everything on
* PASS  Death and respawn with everything on
* PASS  GUI scales 1-4 and auto at 1280x720, 1920x1200, 2560x1080 and 1024x768, with the menu, title, pause screen and HUD
* Memory: 413 MB in use before everything was switched on, 470 MB after it was all switched off again (after a garbage collection; no leak seen)
* PASS  Profile switching keeps each profile's own settings

Frame times (software rendering, so only rough): baseline frame time with every module off: 39.7 ms in dev; baseline frame time with every module off: 42.2 ms with Sodium.
Per-module frame times on llvmpipe were within the run-to-run noise of the baseline: no module stood
out. They say nothing about a real graphics card, so they are not listed as performance results.

## TP Macro, end to end

Section `tp_macro` (`src/gametest/java/dev/aqua/gametest/TpMacroTest.java`). The test server gets
stand-in `/tpa` and `/tpahere` commands that answer the way teleport plugins do ("Teleport request
sent to …", "You must wait 7 seconds …", "Please do not spam …", "You do not have permission …", and
"User disabled tpahere requests", the exact reply from the owner's server).
Acceptances and refusals are sent to the player as server messages, so the macro reads them through
the real chat pipeline. The server's own count of commands it ran is compared with what the macro
says it sent. Vanilla `/tp` was tried with cheats off (the server does not offer it to the player)
and on (it runs and the game's "Teleported" reply ends the requests).

What it cannot test: a real multiplayer server and its own plugin's wording. The replies understood
are listed in the first checks; a plugin that words them very differently will still get the Delay,
the limit and the 3-second floor, but its accept and decline messages may not be recognised.

dev (inside the full suite, which leaves the world later on, so the leaving-the-world check is in the
release-jar run only):
```
NOTE  Player name in the test world: Player0
PASS  TP Macro is registered under Utility with id tp_macro
PASS  Joining the world reached TP Macro (join hook wired)
PASS  Other Utility modules are still there (Chat Macro and others)
PASS  Defaults: /tpa, single target, 10 s, sequential, repeat, max 5, notes and countdown on, off
PASS  Delay cannot go under 3 s or over 300 s; Maximum requests is at least 1
PASS  Command type offers /tp, /tpa and /tpahere
PASS  Rows show only when they apply (Username vs Target order, Maximum requests with Repeat)
PASS  Server replies understood: 27/27
PASS  Cooldown lengths read from replies (1 min 30 s = 90000 ms, 5 s = 5000 ms)
PASS  Add: names checked, duplicates refused in any letter case, Bedrock names (.Name) allowed
PASS  Add explains why a name was refused (already in the list, not a Minecraft name)
PASS  Edit: renames in place, refuses a name already in the list or an invalid one
PASS  Each name switches on and off on its own (an off name is skipped)
PASS  Remove takes a name out; removing a name not in the list does nothing
PASS  A saved list with duplicates or bad names loads cleaned (Zed, Kim off)
PASS  The list stops at 32 names and says it is full
PASS  Names and settings are written to the profile file on save
PASS  Settings copy and paste back exactly (names, on/off, delay, command, limit)
PASS  Turning it on sends /tpa Player0 (server ran it 1 time)
PASS  Notification for the request ("Sent /tpa to Player0 (1/5)")
PASS  The player is marked waiting for an answer, 1 request
PASS  Countdown shows the time to the next command (4942 ms)
PASS  Repeat asks again after the 5 s Delay while there is no answer (2 sent, 5098 ms apart)
PASS  "Player0 accepted your teleport request." marks them accepted
PASS  No more requests after they accepted (2 in all)
PASS  Status says finished and the countdown hides (Finished: Player0 accepted)
PASS  Only players online: Player0 asked, Ghost (not in the tab list) skipped
PASS  Ghost is shown as not online
PASS  "Player0 denied your teleport request." marks them declined
PASS  No more requests after a refusal (1 in all)
PASS  Order Sequential: [Ana, Ana, Ben, Ben, Cat, Cat] (server ran 6, limit 2 each, 7th try sent nothing)
PASS  Order Random: [Cat, Ana, Cat, Ana, Ben, Ben] (server ran 6, limit 2 each, 7th try sent nothing)
PASS  Order Round-robin: [Ana, Ben, Cat, Ana, Ben, Cat] (server ran 6, limit 2 each, 7th try sent nothing)
PASS  Repeat off: one request to each player (Ana 1, Ben 1)
PASS  Maximum requests 3: stops at 3 (3 sent)
PASS  Command type /tpahere sends /tpahere Player0
PASS  Cheats off: /tp is not offered, so nothing is sent and the macro stops (This server does not let you use /tp)
PASS  Cheats on: /tp Player0 runs and the game's "Teleported" reply marks it done (Accepted)
PASS  No second /tp once it went through
PASS  "You must wait 7 seconds" pushes the next command back (7714 ms left)
PASS  A request refused for cooldown does not count against the limit
PASS  Nothing is sent before the server's cooldown is over (3504 ms later, Delay 3 s)
PASS  A spam warning doubles the wait (×2.0, 5721 ms to the next command)
PASS  "No permission" stops the macro after the first try (Stopped: The server refused /tpa (no permission or unknown command))
PASS  Reads the server's command list: /tpa is offered, a missing command is not
PASS  Joining a server again clears the last server's refusal and tries afresh
PASS  "User disabled tpahere requests" marks the player as not accepting (Not accepting)
PASS  A note says why ("Player0 has /tpahere requests turned off. Not asking them again")
PASS  No more requests to a player who turned them off (1 sent in all)
PASS  Status says why it stopped and the countdown hides (Finished: Player0 has requests turned off)
PASS  The countdown names the command and the player ("/tpahere Player0  ·  1s")
PASS  With nothing due it says who it is waiting on, never a bare command ("Waiting for Player0 to answer")
PASS  At the limit it stops and says so ("Player0: no answer after 1 request. Not asking again (raise Maximum requests, or press Start over)")
PASS  Maximum requests at the top is No limit: keeps asking (8 of 8 tries sent)
PASS  Random order: the countdown shows the player who is then asked ([Cat→/tpa Cat, Ben→/tpa Ben, Ana→/tpa Ana, Cat→/tpa Cat, Ben→/tpa Ben, Cat→/tpa Cat])
PASS  Command type is chosen with three buttons in the panel (no stepper row that one click moves)
PASS  While disconnected nothing is sent and the status says paused
PASS  On rejoining it resumes after the Delay plus a short grace (33000 ms)
PASS  Turning it off clears the schedule at once: nothing sent afterwards
PASS  Notifications off: the request is sent without a note
PASS  Countdown off: no countdown on screen
PASS  Its key turns TP Macro on and off in game
PASS  No errors reported while testing TP Macro (0)
NOTE  All TP Macro checks passed
```

release jar + Sodium + Iris + Mod Menu:
```
NOTE  Player name in the test world: Player864
PASS  TP Macro is registered under Utility with id tp_macro
PASS  Joining the world reached TP Macro (join hook wired)
PASS  Other Utility modules are still there (Chat Macro and others)
PASS  Defaults: /tpa, single target, 10 s, sequential, repeat, max 5, notes and countdown on, off
PASS  Delay cannot go under 3 s or over 300 s; Maximum requests is at least 1
PASS  Command type offers /tp, /tpa and /tpahere
PASS  Rows show only when they apply (Username vs Target order, Maximum requests with Repeat)
PASS  Server replies understood: 27/27
PASS  Cooldown lengths read from replies (1 min 30 s = 90000 ms, 5 s = 5000 ms)
PASS  Add: names checked, duplicates refused in any letter case, Bedrock names (.Name) allowed
PASS  Add explains why a name was refused (already in the list, not a Minecraft name)
PASS  Edit: renames in place, refuses a name already in the list or an invalid one
PASS  Each name switches on and off on its own (an off name is skipped)
PASS  Remove takes a name out; removing a name not in the list does nothing
PASS  A saved list with duplicates or bad names loads cleaned (Zed, Kim off)
PASS  The list stops at 32 names and says it is full
PASS  Names and settings are written to the profile file on save
PASS  Settings copy and paste back exactly (names, on/off, delay, command, limit)
PASS  Turning it on sends /tpa Player864 (server ran it 1 time)
PASS  Notification for the request ("Sent /tpa to Player864 (1/5)")
PASS  The player is marked waiting for an answer, 1 request
PASS  Countdown shows the time to the next command (4698 ms)
PASS  Repeat asks again after the 5 s Delay while there is no answer (2 sent, 4998 ms apart)
PASS  "Player864 accepted your teleport request." marks them accepted
PASS  No more requests after they accepted (2 in all)
PASS  Status says finished and the countdown hides (Finished: Player864 accepted)
PASS  Only players online: Player864 asked, Ghost (not in the tab list) skipped
PASS  Ghost is shown as not online
PASS  "Player864 denied your teleport request." marks them declined
PASS  No more requests after a refusal (1 in all)
PASS  Order Sequential: [Ana, Ana, Ben, Ben, Cat, Cat] (server ran 6, limit 2 each, 7th try sent nothing)
PASS  Order Random: [Ana, Ben, Cat, Ana, Cat, Ben] (server ran 6, limit 2 each, 7th try sent nothing)
PASS  Order Round-robin: [Ana, Ben, Cat, Ana, Ben, Cat] (server ran 6, limit 2 each, 7th try sent nothing)
PASS  Repeat off: one request to each player (Ana 1, Ben 1)
PASS  Maximum requests 3: stops at 3 (3 sent)
PASS  Command type /tpahere sends /tpahere Player864
PASS  Cheats off: /tp is not offered, so nothing is sent and the macro stops (This server does not let you use /tp)
PASS  Cheats on: /tp Player864 runs and the game's "Teleported" reply marks it done (Accepted)
PASS  No second /tp once it went through
PASS  "You must wait 7 seconds" pushes the next command back (7719 ms left)
PASS  A request refused for cooldown does not count against the limit
PASS  Nothing is sent before the server's cooldown is over (3422 ms later, Delay 3 s)
PASS  A spam warning doubles the wait (×2.0, 5654 ms to the next command)
PASS  "No permission" stops the macro after the first try (Stopped: The server refused /tpa (no permission or unknown command))
PASS  Reads the server's command list: /tpa is offered, a missing command is not
PASS  Joining a server again clears the last server's refusal and tries afresh
PASS  "User disabled tpahere requests" marks the player as not accepting (Not accepting)
PASS  A note says why ("Player864 has /tpahere requests turned off. Not asking them again")
PASS  No more requests to a player who turned them off (1 sent in all)
PASS  Status says why it stopped and the countdown hides (Finished: Player864 has requests turned off)
PASS  The countdown names the command and the player ("/tpahere Player864  ·  1s")
PASS  With nothing due it says who it is waiting on, never a bare command ("Waiting for Player864 to answer")
PASS  At the limit it stops and says so ("Player864: no answer after 1 request. Not asking again (raise Maximum requests, or press Start over)")
PASS  Maximum requests at the top is No limit: keeps asking (8 of 8 tries sent)
PASS  Random order: the countdown shows the player who is then asked ([Ana→/tpa Ana, Ben→/tpa Ben, Ana→/tpa Ana, Ben→/tpa Ben, Cat→/tpa Cat, Ben→/tpa Ben])
PASS  Command type is chosen with three buttons in the panel (no stepper row that one click moves)
PASS  While disconnected nothing is sent and the status says paused
PASS  On rejoining it resumes after the Delay plus a short grace (33000 ms)
PASS  Turning it off clears the schedule at once: nothing sent afterwards
PASS  Notifications off: the request is sent without a note
PASS  Countdown off: no countdown on screen
PASS  Its key turns TP Macro on and off in game
PASS  No errors reported while testing TP Macro (0)
NOTE  All TP Macro checks passed
PASS  Leaving the world reached TP Macro: it pauses while disconnected (disconnect hook wired)
```

## Full suite and restart

The full game-test suite (`tools/run_gametests.sh`, dev) launches the game twice. **Launch 1: 468
checks PASS, 0 FAIL** (title screen, menus, every page, the HUD and its editor, keybinds, music and
lyrics, knives, nametags, the glass interface, cosmetics, a world join, the settings sweep and the
TP Macro section among them; TP Macro's own 63 checks are in `aqua-tp-macro.md`, all PASS).
**Launch 2, a fresh start: 6 checks PASS, 0 FAIL**: settings, theme, HUD layout and binds came back
after the restart, knife slots came back, the compass position came back, TP Macro's names (with
their on/off state), command, delay and username came back, and a deliberately broken profile file
was set aside with defaults restored.

The first full run of 1.4.2 stopped in launch 1 at the Waypoints step (after all TP Macro checks had
passed): Fabric's test harness reported "Detected interfacing with packets at a lower level" while
the integrated server was running 14 seconds behind under software rendering, and stopped the
game. That step and the code it runs are unchanged since 1.4.1, where it passed. The suite was run
again without changes and passed in full (the numbers above); the error did not come back.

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

* **TP Macro on a real server.** It was tested against stand-in /tpa and /tpahere commands and the
  game's own /tp. Each server's plugin words its replies its own way; the common wordings are
  understood (see the TP Macro section), others fall back to the Delay, the limit and the 3-second
  floor.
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
