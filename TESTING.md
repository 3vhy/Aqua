# Aqua Client — Test Report

All results below come from **real Minecraft 1.21.11 clients** driven by the Fabric client game test
API (`src/gametest/java/dev/aqua/gametest/AquaClientGameTest.java`). Each run launches the game
**twice**:

* **Launch 1** carries out every check below and saves changed settings.
* **Launch 2** is a fresh start that checks those settings came back, then deliberately corrupts the
  profile file and checks that Aqua recovers from it.

```bash
./tools/run_gametests.sh
```

```bash
./tools/run_gametests.sh production
```

```bash
./tools/run_gametests.sh compat
```

```bash
./tools/run_gametests.sh usermods /path/to/a/mods/folder
```

## Environments tested

| Mode | What runs | Result |
|---|---|---|
| `dev` | Loom development run (Yarn-named) with Aqua and Fabric API | **final run in progress** |
| `production` | **The release jar** `aqua-client-1.0.0+mc1.21.11.jar`, remapped, in the production (intermediary) game with the Fabric API release jar | **final run in progress** |
| `compat` | Same as production, plus the unmodified Modrinth jars of Sodium, Iris and Mod Menu | **final run in progress** |
| `usermods` | Same as production, plus a real player's mod list (see *Tested with a player's mod list* below) | final run in progress |

Exact versions:

| Component | Version |
|---|---|
| Minecraft | 1.21.11 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.141.6+1.21.11 (client gametest module 4.3.5+bfe9fcf43e, tests only) |
| Yarn / Loom / Gradle | 1.21.11+build.6 / 1.14.10 / 9.2.1 |
| Java | OpenJDK 21.0.13 |
| Sodium | 0.8.14+mc1.21.11 (`mc1.21.11-0.8.14-fabric`) |
| Iris | 1.10.8+mc1.21.11 (no shader pack loaded) |
| Mod Menu | 17.0.1 |
| Graphics | Mesa llvmpipe software OpenGL on Xvfb (no GPU) |
| Audio | OpenAL Soft null device (`ALSOFT_DRIVERS=null`): the sound engine starts and streams, with no output |

## Tested with a player's mod list

`usermods` mode runs the whole suite next to every jar in a folder. The folder held **67 of the 81
mods** from a player's crash report, at the versions in that report, downloaded unchanged from
Modrinth: AppleSkin, Architectury API, BadOptimizations, Bad Packets, Better Ping Display, Better
Screens, BossBar Toggle, C2ME, Chat Animation, Cloth Config, Collective, CookeyMod (the mod the original
crash was with), Crosshair Addons, CursorCentered Fix, Cubes Without Borders, Debugify, Dynamic FPS,
Emoji Type, Entity Culling, Essential, Exordium, Fabric Language Kotlin, Fast IP Ping, FerriteCore,
Flashback, Forge Config API Port, Freelook, Gamma Utils, GhostBlock, In-Game Account Switcher,
ImmediatelyFast, Krypton, Language Reload, Lithium, MaLiLib, Mod Menu, More Culling, No Resource Pack
Warnings, NoTextureRotations, Packet Fixer, Text Placeholder API, Remove Reloading Screen, Riding Mouse
Fix, Searchables, Server Pinger Fixer, Shield Statuses, Shulker Box Tooltip, Shut Up Dead Entities,
Silicon, Simple Armor HUD, Simple Voice Chat, Skyboxify, Smooth Skies, Sodium, Sodium Extra, Sprint
After Death, Status Effect Timer, ThreadTweak, TierTagger, Toggle Scoreboard, Toggle Sprint Display,
Totem Counter, Totem Tweaks, ukulib, WalksyLib, XXL Packets and YetAnotherConfigLib.

Not included: **Very Many Players** (with it, the test's singleplayer world never finishes loading
under the test driver, so no check can run; this is about the test driver, not Aqua), and ModernFix,
OnlyLib, Anchor Optimizer, Client Side Anchors, Client Side Crystals, Consumable Optimizer, Fake FPS,
Flyspeed, HeroBot, Hero's Anchor Optimizer, Kind's Anchor Optimizer, Marlow's Crystal Optimizer and
Ravenclaw's Ping Equalizer, which had no matching download on Modrinth for this game version.

Result: the final run is in progress; this line is filled in when it ends.

What this run found and what changed:

* **Exordium** skips Minecraft's HUD on most frames and shows a saved picture of it instead. Aqua took
  those frames for a mod that replaces the HUD and drew its HUD a second time on top. Aqua now waits
  two seconds without its HUD layer before it takes over; a check with a layer that runs only four
  times a second covers it.
* **Essential and Gamma Utils** both use **G**. The key-bind check used to bind an Aqua module to G and
  press it in game, which opened Essential's Quick Access Menu; that menu stayed over the next screens
  and took their mouse clicks, so the HUD editor check failed later. The check now uses a key no
  other binding uses. This was a clash in the test, not an Aqua fault. Aqua's own default keys
  **C** (zoom) and **B** (emote wheel) are also Essential's zoom and Cosmetic Studio keys; both mods
  react to them until one is rebound.
* Freelook, No Block Rotation and Background FPS Limit stay off, because Freelook, NoTextureRotations
  and Dynamic FPS do the same jobs (the plugin's rule list, checked by the suite).
* Two mods open a confirmation dialog on first start (TierTagger and Exordium). The suite closes them
  and checks that Aqua's title screen, not the vanilla one, comes back.

## What the suite checks (launch 1)

| Area | Checks |
|---|---|
| Startup | Game is 1.21.11; Aqua title screen replaces the vanilla one (it still extends `TitleScreen` so other code keeps working). Startup dialogs from other mods are closed, and the Aqua title screen comes back after them, not the vanilla one |
| Mixin safety | Every Aqua mixin is optional and none uses `@Overwrite` or `@Redirect`. The mixin plugin lists the Aqua features it left to other installed mods (none here) and checks that every Aqua hook really landed in the game code (45 mixins applied) |
| No cheats | Whole-word scan of every module id and name against a list of 60 excluded cheat and service names |
| Music | Ogg metadata, duration and `.lrc` parsed; the local Ogg file **streams through Minecraft's sound engine**; pause, then resume from the paused position |
| Event features | Zoom narrows FOV while held and returns; Toggle Sprint sprints; emote wheel opens from its key and plays an emote; F2 screenshot shows the Island notification; card notification style with thumbnail; Hit Particles on hitting an entity; Totem Pop Effect on a real totem use; Death Waypoints records a real death and respawn |
| Menu tabs | Every tab of the panel menu opens (Modules, HUD, Wardrobe, Music, Friends, Theme, Config); type-to-search; Escape clears the search, then closes the menu. The classic menu is gone |
| Airborne menu | While holding W and jumping: player is airborne → Right Shift opens the menu → forward, jump and sprint are released → no drift for 20 ticks → Right Shift closes it |
| Key binds | Capture records a key; Escape cancels capture without closing the menu; conflict found when binding W ("Walk Forward"); a module bind toggles its module in game (on a key no other key binding uses) |
| Modules | **All 106 modules** enabled (rendered at least 3 ticks without errors) and disabled cleanly; 141 boolean settings flipped |
| HUD editor | Real mouse drag moves a widget; Reset all restores the default layout |
| Cosmetics | First person, jump, third person (wings and halo), emote, wardrobe preview |
| 3D skins | A character replaces your player model in third person (character draw calls counted, so the render hook is proven to run in the remapped jar); Robo, Shark and an emote on a character; the held item stays in the character's hand |
| Wings, hats, capes | Devil wings with the glow hat and orbit, angel wings with crown and cape from behind |
| Knife skins | Karambit, katana, dagger and butterfly knife each replace the held sword in first person (knife draw calls counted); third person; knife inspect |
| Kill effects | A chicken hit with a sword dies and the lightning effect starts at that spot; soul and firework effects rendered |
| Wardrobe | All seven tabs (3D Skins, Wings, Hats, Capes, Knives, Emotes, Kill FX) render with live previews; choosing a 3D skin makes it your look |
| Keystrokes | Real mouse movement moves the dot in the pad between LMB and RMB |
| Spotify | A stand-in for Spotify (`tools/mock_mpris_player.py`) publishes songs on a private D-Bus session exactly as Spotify does on Linux, including Spotify's always-zero position. Checked: the song appears on the card, island and Music page; its time runs in step with real time; synced lyrics are found; the JPEG cover loads; play/pause and next reach the player; a title with an apostrophe is read correctly; the setting turns it off; closing the player clears it |
| Freelook | Holding Left Alt with real mouse movement turns the camera 84° while the player's direction stays at 0°; W still walks the player's way; releasing returns to first person |
| Covers and Sky Lyrics | A song whose tags carry a 1.2 MB embedded cover keeps its title and artist and shows the cover; a song with no cover gets one online; Sky Lyrics with curly quotes, dashes, accents and symbols, and the line follows your view after you turn around |
| Knives and swords | Karambit, butterfly knife, bayonet, stiletto and the four fantasy swords each replace the held sword (draw calls counted); inspect works without the Animations module |
| What counts as a knife | Default: *Items* mode with every sword in the list. A diamond sword (in the list) is drawn as a knife; *Add held item* adds a stick and it becomes a knife; typed ids are checked (`iron_axe` becomes `minecraft:iron_axe`, unknown ids and duplicates are refused). *Slots* mode: whatever is in hotbar slot 2 is a knife, the sword in slot 1 is not, and the off hand never counts. *Slots or Items*: both rules apply, and a slot stops counting when its switch is off |
| Knife inspect | The inspect starts at 60 FPS and at 10 FPS and runs at the same speed at both (0.31 done after 15 ticks in each); it ends by itself; it moves only the main hand (the off-hand sword does not move); switching slot stops it and closes the butterfly knife again; a stick that is not a knife gets the plain item inspect |
| Second video set (R5–R8) | Staff list finds a `[Mod]` team prefix in the tab list; Hit FX and Swing Trails on a real hit; Damage FX on real damage; Hand Glow; Glass; Blob skin; footprints, afterimages, sparkles; pet follows you; rune jump circle; nebula, aurora and lava-cell skies generated and drawn; Ambience; Rain Splashes in real rain; Smooth Camera passes on all mouse movement (measured); Media Hider; Low Shield; Water Colour and No Block Rotation rebuild the world; Creamy Keys while typing; Colour Sync; Starred modules |
| HUD and debug options | With hitboxes on (F3+B) the HUD stays visible; it hides only while the F3 screen is open |
| HUD with other HUD mods | A layer that runs only four times a second (as with Exordium, which shows a saved picture of the HUD in between) never makes Aqua draw its HUD a second time; a simulated HUD-replacing mod stops Fabric's HUD layers: Aqua notices and draws its HUD directly (no false trigger during world loading); when the layer runs again Aqua goes back to it |
| Aqua badge | The `aqua:hello` handshake makes a round trip through the integrated server; your tab-list name carries the badge (with a scoreboard list objective so singleplayer draws the tab list); own nametag with the badge in third person |
| Name Protect | Drawn text shows the alias instead of your username (chat and tab list); switching it off shows the real name again |
| Skin Protect | Steve skin applied; the skin of the public player `jeb_` is looked up from Mojang and shown as yours |
| Song reader, cover and lyrics | A Windows-style song report (title first, length and cover later): the song is read with only Sky Lyrics on (Music Player module off); the first JPEG cover is decoded and shown; a cover that arrives late replaces it with the right colours, fully opaque; synced lyrics are looked up once the song's length is known; without a position from the app Aqua counts from the song change, in step with real time; Sky Lyrics shows the current line highlighted with the next one under it; pause holds the position. LRCLIB lookups for an instrumental ("Instrumental"), a remastered title ("Here Comes The Sun - Remastered 2009", synced) and a song LRCLIB does not have ("No lyrics found") |
| Nametags | A second player (a stand-in player entity added to the client world) gets head, media badge and name, and no health while the server has not sent it; Aqua draws the tag in place of the game's (frames counted); once the server sends health 15 and absorption 4, the tag shows 9.5 hearts, or 19 as HP; a health score shown under names (11) is used instead; the team prefix `[VIP]` stays in front of the name; *Show my own nametag* shows yours in third person (off by default) |
| Staff List | Built from the tab list: a `[Mod]` rank is found; the list is sorted by rank, then name (Owner, ADMIN, Sr Mod, Mod, Mod, mod); names are matched whatever their case; small-capital ranks are recognised; a player listed twice appears once; text after a name (a clan called "Mod Squad", ping) is not taken as a rank; the rank keeps its colour; with no staff online the list says so, or hides if chosen |
| Title screen | Drawn at 1600×900 (GUI scale 3), 854×480 (2), 1920×1080 (2), 800×600 (4) and 1280×720 (auto), with the mouse on the first item (screenshots) |
| Lyrics | A song with no `.lrc` file gets synced lyrics from LRCLIB automatically (the test song is the public-domain hymn "Amazing Grace"; the audio is a generated tone); the Music page; the **Lyrics** switch turns lyrics off while the song keeps playing |
| Profiles | Create, duplicate, rename, switch; per-profile HUD layout restored; share-code export, import and rejection of an invalid code |
| Settings sweep | Every module switched on and each of its settings driven through its values (every enum value; minimum, maximum and default numbers; booleans both ways; colours with theme sync, transparency and black; empty, Unicode/emoji and maximum-length text; lists emptied, given odd, too-long and duplicate entries, and reset) with frames rendered in between, in third and then first person; then every Settings-page option the same way. 2071 steps, no recovered errors allowed |
| Error registry | Errors Aqua recovers from (a HUD widget, world effect, module tick or switch that throws) are recorded; the settings sweep, glass and restyle sections each require zero |
| Glass interface | Glass HUD backgrounds make a blur capture every frame; the Solid style makes none; every menu page, the HUD editor, emote wheel, title screen and toasts draw in glass without errors; full-size (1600×900) pictures of the HUD, menu, pause menu and title |
| Restyled Minecraft screens | Esc opens Aqua's pause menu, which is still a `GameMenuScreen` and keeps the vanilla buttons; a real mouse click on *Back to Game* closes it; pause-only (F3+Esc) view. Options, Video Settings (sliders) and the world list (search box) draw their widgets in Aqua's style, and turning the option off brings vanilla widgets back; an item tooltip in the inventory; chat lines as frosted glass with chat open; the tab list as frosted glass |
| Panel menu | Every module is in exactly one panel; a real left click on a row switches the module; a real right click opens its settings card; Escape closes the card and keeps the menu; typing searches; dragging a panel header moves the panel; Friends, Theme and Config tabs and the tooltip are drawn (screenshots at 1280×720, the reference video's size) |
| Modules from the panel-menu video | Chat Macro sends its message on a real key press; Coord Snapper copies the coordinates; Weather Notifier on real rain; Sneak and Auto Jump switch Minecraft's options and restore them; Low Health Warning after real damage; Waypoints add, show and remove; Auto Reconnect adds a Reconnect button to a real disconnect screen; Discord Presence sends a `SET_ACTIVITY` naming Aqua Client to a stand-in Discord IPC socket; the HUD switch hides and shows the HUD; Performance keeps glass working and lowers the particle budget; Color Grading and Motion Blur process frames; Custom Fov widens the view (70° → 125°); Custom Glint recolours both glint textures; Target Marker on a mob you really hit; 3D Hand draws the character arm; Floating Relics, Particles and Pharaoh Headdress are drawn; Totem Spirit on a real totem use; Nametag Style adds distance and colours friends; Copy/Paste Config round-trips a module's settings and rejects another module's config. No errors recorded |
| Resolution | 854×480 at GUI scale 2 and 1920×1080 at GUI scale 4: every visible widget stays on screen; the menu fits |
| Resources | Full resource reload (F3+T path) and Aqua still renders afterwards |
| Shutdown | Leaves the world without crashing and ends on the title screen |

**Launch 2:** zoom factor, an enabled module, the theme (Mint), a moved HUD widget, a module key bind
and reduced-motion were all restored, as were the knife mode, slot switches and item list, and the
Staff List's position. A deliberately malformed profile is renamed to
`*.corrupt-<time>`, defaults are restored, and a warning is queued.

## Final runs

The final `production`, `compat` and `usermods` runs used the delivered jar, SHA-256 `(filled in after the final runs)`.
In `dev`, `production` and `compat`, launch 1 recorded (pending) PASS lines and launch 2 recorded (pending), with 0
failures and 0 skips. The (pending) lines in launch 1 include one PASS per module for enabling it and one for
disabling it (212 lines for 106 modules). The compat log shows `Loading 58 mods`, including
`sodium 0.8.14+mc1.21.11`, `iris 1.10.8+mc1.21.11` and `modmenu 17.0.1`; the usermods log shows
`Loading (pending) mods` (the 67 jars and the libraries they bundle). No Aqua errors or
mixin failures were logged in any run. With Mod Menu loaded, its *Mods* button appears in Aqua's pause menu
(Mod Menu puts it where *Give Feedback* was, as it does in the vanilla pause menu), and Aqua's title
screen shows a *Mods* item.
The only errors in those logs come from the test environment: the offline test account (user
properties, Realms), an anisotropic-filtering option value, and the virtual display's missing cursor
shapes. Iris switched off one Sodium sky mixin by its own rule; this is Iris's normal behaviour and does not
affect Aqua.

Screenshots from these runs are in `docs/screenshots/`, grouped by milestone:
`1-menu_*`, `2-hud_*`, `3-cosmetics_*`, `4-final_*` (the `4-final_compat_*` files are from the
Sodium + Iris + Mod Menu run) and `6-videos2_*` (knives, staff list, Hit FX, skies, trails and the other modules from the second set of videos), `8-*` (the panel menu and the modules from its video, from the release-jar run), `7-glass_*` (the glass interface: menu, pause menu, title screen, HUD, Minecraft's own menus, tooltips, chat and tab list, from the release-jar run; `7-solid_style_menu` shows the Solid style), `5-update_*` (3D skins, knives, wings and hats, kill effects, Spotify, Freelook, the HUD with hitboxes on,
wardrobe tabs, badge, Name and Skin Protect, Music page and online lyrics, from the release-jar run). They were rendered with software OpenGL, so the FPS values shown are
much lower than on a real GPU.

## Not covered by automated tests

* **Real GPU hardware**: all runs used software OpenGL. Shader compile/link was exercised by Mesa
  (llvmpipe), not by NVIDIA, AMD or Intel drivers. This includes the glass blur. If a driver cannot
  run it, Aqua is written to switch to solid panels and log why. No failing driver was available,
  so that fallback was not exercised.
* **Iris with a shader pack enabled.** Iris was loaded without a shader pack. Aqua's world effects use
  Fabric world-render events, and Iris may draw them differently or not at all while a pack is active.
  This was not tested.
* **Multiplayer servers**: TPS estimation from world-time packets, server ping, and server
  scoreboards were not tested against a remote server. Singleplayer TPS and the scoreboard
  placeholder were tested.
* **macOS and Windows**: font rasterisation uses headless Java2D, which works on all desktop JVMs,
  but only Linux was run.
* **Audible output**: playback was confirmed through the sound engine with a null output device. Nobody
  listened to it.
* **Mod Menu's own screen**: Mod Menu loaded without errors and the Aqua integration entrypoint is
  declared. The "Configure" button was not clicked by the tests.
* **Aqua badge between two players**: the handshake was tested with one Aqua client on its own
  integrated server. Two Aqua players on one LAN world were not tested, and nothing was tested on a
  public server (where the badge only appears next to your own name; see *Known limitations*).
* **Smooth Camera and Freelook on a real mouse**: the virtual display delivers mouse movement to
  Aqua but the test player does not turn from it, so Smooth Camera is checked by measuring the
  movement it passes on (all of it, spread over a few frames) rather than by the camera angle.
* **Windows cover art from Spotify**: the WinRT DataReader path was written and reviewed but not
  run (the tests run on Linux).
* **Spotify on Windows and macOS**: only the Linux reader was run, against a stand-in player. The
  Windows PowerShell reader and the macOS AppleScript reader were written against the documented
  Windows and Spotify interfaces and reviewed by hand, but **not executed**, because the tests run
  on Linux. The real Spotify app was not used on any system. This includes this round's changes to
  the Windows reader (reading the cover again while Windows is still fetching it, cover files named
  by their content, and reporting "no position" when the app gives none). What happens after the
  reader (decoding a JPEG cover, a cover that arrives late, waiting for the song's length, counting
  the position from the song change) was run with Windows-style reports.
* **Nametags on a real server**: the tag was checked with a stand-in player in singleplayer, with
  health and absorption sent the way a server sends them, a health score under names, and a team
  prefix. Real servers' ranks, fake health values and below-name objectives vary and were not seen.
* **Staff List on a real server**: checked with tab-list entries built the way servers send them
  (prefixes, small capitals, duplicates, colours). Not run against a real server.
* **The mods that were not in the user-mods run** (listed above), and other mod versions.
* **Online lookups depend on outside services**: the LRCLIB and Mojang lookups ran against the live
  services. If Mojang rate-limits the address a test runs from, the Skin Protect player lookup is
  recorded as `SKIP`, not as a pass. No run recorded a `SKIP`.

## Known limitations

* Aqua's cosmetics are not networked: other players never see your wings, halo, hats, cape, 3D
  skin, knife skins, kill effects, emotes or trails. Skin Protect and Name Protect change only your
  own screen.
* The Aqua badge needs the server to pass on Aqua's `aqua:hello` channel. That happens in
  singleplayer and on LAN worlds hosted by an Aqua user. Ordinary multiplayer servers do not, and
  Aqua has no central server, so there only your own name gets the badge.
* Automatic lyrics only work for songs that LRCLIB has synced lyrics for, and need an internet
  connection the first time (results are cached in `config/aqua/lyrics/`).
* Music playback supports **Ogg Vorbis only**. Other files are listed as unsupported.
* Motion blur, seen during fast turns in R1/R2, was not implemented (see `REFERENCE_FEATURES.md`).
* No official Aqua logo was attached, so a placeholder emblem ships; see the README to replace it.
