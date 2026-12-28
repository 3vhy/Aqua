# Aqua Client

A cosmetic, HUD and quality-of-life mod for **Minecraft Java Edition 1.21.11** on **Fabric**.

Aqua is a regular Fabric mod `.jar`: it goes in your `mods` folder and runs inside a normal Fabric
installation. **It is not a standalone launcher.**

Aqua contains **no cheats**: no combat or movement modules, no ESP, x-ray, radar, tracers, freecam or reach, and no bots that play for you. (Fullbright works in your own worlds; on servers only after you switch that on, because some do not allow it.) It
never buys, bids, pays, aims or places for you: one click sends one command. (TP Macro, made on request, repeats teleport
requests to players who agreed; see *Quality of life*.) (Freelook was added on request; it is a camera-only feature
that some servers still forbid, see *Quality of life*.) `REFERENCE_FEATURES.md` lists every feature from the reference
videos, including everything that was excluded and why. Server rules still apply. Check the rules of
each server before you play, because no client mod is approved everywhere.

---

## Installation

### Requirements

| Component | Version | Required? |
|---|---|---|
| Minecraft Java Edition | **1.21.11** (not 1.21.1) | required |
| Java | 21 or newer (the official launcher bundles it) | required |
| Fabric Loader | **0.20.1** or newer | required |
| Fabric API | **0.141.6+1.21.11** or newer for 1.21.11 | required |
| Mod Menu | for 1.21.11 | optional (Aqua has its own menu) |
| Sodium / Iris | for 1.21.11 | optional, see *Compatibility* |

### Steps

1. Install **Fabric Loader** for 1.21.11 using the Fabric installer from <https://fabricmc.net/use/installer/>.
   In the official launcher this creates a profile called `fabric-loader-1.21.11`.
2. Start that profile once and then close the game. This creates the `mods` folder.
3. Download **Fabric API** for 1.21.11 (from Modrinth or CurseForge) and put its `.jar` in your `mods` folder.
4. Put `aqua-client-2.1.0+mc1.21.11.jar` in the same `mods` folder:
   * Windows: `%APPDATA%\.minecraft\mods`
   * macOS: `~/Library/Application Support/minecraft/mods`
   * Linux: `~/.minecraft/mods`
5. Start the `fabric-loader-1.21.11` profile. The Aqua title screen appears.
6. Press **Right Shift**, or choose **Aqua Settings** on the title screen, to open the menu.

`dist/index.html` is a single-file download page with the jar built in, so it works on its own
wherever it is opened or hosted. It checks the jar's SHA-256 before the download starts. After
rebuilding the jar, regenerate it with `python3 tools/make_download_page.py`.

To check the download, compare its SHA-256 checksum with `aqua-client-2.1.0+mc1.21.11.jar.sha256`:

```bash
sha256sum aqua-client-2.1.0+mc1.21.11.jar
```

---

## Controls

| Action | Default key |
|---|---|
| Open / close the Aqua menu | Right Shift |
| Search in the menu | Ctrl + Space, `/`, or just type |
| The menu as a window in the air | K, or `[` if you have Iris (`.` brings windows back in front of you, `,` turns pointing on or off) |
| VR mode | O, or `]` if you have Iris |
| Phone: take out / open in front of you | H / N |
| Phone: touch the screen (hold), next, previous | V, J, U |
| Phone in hand: scroll it; hotbar with the wheel (hold) | Mouse wheel; Z |
| Donut SMP window | I |
| Giveaway window | `\` |
| Call: answer, hang up, mute | `=`, `-`, M |
| Zoom (hold, scroll to adjust) | C |
| Freelook (hold) | Left Alt |
| Garage: call or send away your ride; next ride | R (; with Iris); X |
| Emote wheel | B |
| Inspect held item | Y |

Every key can be changed on the menu's **Keyboard** page, which also shows keys that are used twice. Any module can have
its own key: middle-click it.

In the HUD editor the arrow keys nudge an element (Shift for bigger steps), **L** locks it, **R** resets it, **H** hides
it, and holding **Alt** while dragging turns snapping off.

---

## Features

| Guide | What is in it |
|---|---|
| [The menu](docs/guide/menu.md) | The orbit, pages, search, Closet, themes, configs and Discover, profile |
| [Garage and effects](docs/guide/garage.md) | Nine rides, the living skies, weather and light |
| [Windows in the air and VR mode](docs/guide/spatial.md) | Leave the menu, browser or phone standing in the world; a home around you with apps |
| [Phone](docs/guide/phone.md) | A 3D phone in your left hand with web, videos, music, camera, games and an app store |
| [Web Browser](docs/guide/browser.md) | Real web pages in game, with a mini player |
| [Friends, messages and calls](docs/guide/social.md) | Across servers, through a relay you or a friend runs |
| [Donut SMP](docs/guide/donut.md) | Auctions, orders, prices, stats and one-click commands |
| [Payments, auctions and games of chance](docs/guide/money.md) | Pay log and effects, hosting an auction, gambling profit |
| [Giveaways and live chat](docs/guide/giveaway.md) | Twitch, YouTube, TikTok and Minecraft chat, `!join`, animated draws |
| [Trapping](docs/guide/trapping.md) | Timers, counters and zones that show and never act |
| [3D models](docs/guide/models.md) | Knives, weapons and characters |
| [HUD, hotbar, sky lyrics and wardrobe](docs/guide/hud.md) | The rebuilt HUD, hotbar and cosmetics |
| [Title screen and pause menu](docs/guide/title.md) | A living block world behind the title screen |
| [Seasons](docs/guide/season.md) | Christmas, Halloween and New Year |

What follows are the features from earlier versions that are not in a guide.

### Visuals update (1.3.0, from the Purxiy videos)
All of these are in the menu's **Render** page (Weather is in **HUD**) and change only your own view.
* **Sky**: six new painted skies: **Aether** (veins of light that flow through the sky; gold by
  default, any colour under *Light colour*, *Flow speed* 0 holds it still), **Nocturne**, **Opaline**,
  **Storm**, **Snow** and **Fire**. The Sky sheet now shows a real picture of every sky.
* **Glass Floor**: flat ground reflects the world like wet glass, always or only while it rains, with
  rain ripples. Reflections come from what is on screen.
* **Chroma**: the world turns grey; colour stays in a circle around you and lingers where you walked.
* **Cyberspace**: the world becomes dark glass with glowing block edges and outlines, under a dome of
  grid lines.
* **Skeleton** (Purxiy's "X-Ray"): glowing bones on every player you can see, as X-Ray film, over the
  skin, or neon on black. Players behind walls stay hidden, as in vanilla.
* **Cute World**: anime eyes (Sparkle, Happy, Sleepy, Wink), rosy cheeks and little smiles on mobs and
  players, pixel hearts floating up from them, and a soft Sakura, Lavender or Peach light.
* **Place Animation**: blocks you place grow into place (Grow, Pop, Drop in, Rise).
* **Hit FX**: new *Hit Splash* (glowing ink on the ground) and *Ripple* (rings and cracks of light)
  styles, and *Crits throw stars*.
* **CS Knife**: any item in your hotbar can be a knife, each with its own; 17 knives with a pull-out, swings, a use
  move and an inspect of their own.
* **Break Ding**: a ding when you break a block, climbing while you keep going.
* **Weather** (HUD): a weather card with the temperature where you stand, the condition, a
  "feels like" line and the world's day on a week strip.

Glass Floor, Chroma, Cyberspace and Cute World's pastel light share one full-screen pass that reads
the depth buffer. If the graphics driver cannot run it, those modules switch off and the reason is
logged. With Sodium, Place Animation still plays but the real block shows at full size meanwhile.

### Visuals
**Atmosphere** (custom sky: topographic contours, gradient, **Nebula** in violet, emerald, azure, crimson or
silver, **Aurora**, or glowing **Lava cells**, with optional **shooting stars**), Time Changer,
Weather Changer, Custom Rain, **Rain Splashes**, Custom Fog (colour, and it can only make fog
thicker), World Tint, Block Overlay, **Water Colour** (colour only; underwater visibility is
unchanged), **No Block Rotation**, Swing Animation (visual swing length and style, equip animation, hand
position and scale), Item Glow, **Hand Glow** (glowing outline around your held item; R7's "Hand aura"), Hand Shader,
**Smooth Camera** (eases mouse movement; every bit of movement is still applied), **Attack
Indicator** (ring or bar), **Low Fire & Shield**. The **inspect** key (Y) works on any held item.

### Nametags
**Nametags** (Visuals) replaces players' nametags with: the player's head (face and hat layer, as a
rounded tile), a pink **media badge** for the players you list (default: 3vhy), their rank (the
team prefix, or the rank in their tab-list name, with its colours), their name, and their health
with a pink heart, in Aqua's smooth bold font with a thin dark outline. Health is the real value
(health + absorption) as the server reports it, shown as hearts (9) or HP (18); if the server shows
a health score under names, that score is used instead, and if the server never sent a player's
health, none is shown. Switches for head, badge, health and a subtle background box, a size
setting, and **Show my own nametag** (third person; Essential's own "Show my nameplate in
third-person", on by default, shows it too). The tag follows the game's nametag rules: dim
through walls, and hidden behind walls and dimmed while the player sneaks; invisible players and F1
hide it. While it is on it takes over from Nametag Style.

### Cosmetics (visible only to you; nothing is networked)
Wings, Hats, Cape, Halo, Orbit, 3D Skins, **Glass** (your player as clear glass with glowing
edges), **CS Knife**, **Pet** (a floating companion), Kill Effects, **Hit FX**, **Damage FX**,
**Swing Trails**, **Player Trail** (ice footprints, afterimages or sparkles), Jump Circles (classic,
rune or electric) and landing shockwave, Jump Effects, Dash Trail, Projectile Trails (past path
only, no prediction), Fireflies, **Ambience** (cherry petals, autumn leaves, snow or Halloween bats),
Floating Cubes, Wind, **Sky Lyrics** (glowing 3D text from lyrics or your own text; it stands in the sky
where you put it), Totem Pop Effect, Hit Particles, Crystal Pulse (depth tested), World Join Effect (typewriter
title), Emotes (wheel plus wardrobe preview).

* **Hit FX:** when you hit something: a hit marker on the crosshair, a slash, burst or star at the
  hit, a ring at the target's feet that fades a second later, a floating **HIT** or **CRIT** marker
  and a hit sound of your choice (click, ding, chime, bell, pling, bonk, crystal, arrow). It shows
  no damage numbers or health, only that you hit and whether the game counted it as critical.
* **Damage FX:** the screen edges pulse red when you are hurt, and glow with a heartbeat while your
  health is low.

### Quality of life
Smooth Zoom, Freelook, Sprint (toggle sprint: holds the vanilla sprint key, so there is no omni-sprint), Sneak (Minecraft’s own toggle-sneak option), Auto Jump (Minecraft’s own option), Music Player (with Spotify),
Screenshot notifications with a thumbnail, Chat Style (frosted glass or a colour background, and timestamps), Death Waypoints
(your own deaths only), Streamer Mode (hides coordinates and the server address on your own screen),
**Creamy Keys** (soft keyboard sounds while you type), **Media Hider** (covers your hotbar, and
optionally inventory screens, with an Aqua banner for videos).

**Star** a module on its page to put it in the Control Centre and the pause menu. *Colour Sync* in Settings makes every
module colour follow your theme.

* **TP Macro** (Utility): sends `/tp`, `/tpa` or `/tpahere` to one player, or to a list of players
  who agreed to it, every few seconds, for servers that allow automated teleport requests. Settings:
  Command (three buttons at the top of its panel), Username, Multi-target, the Target list (add,
  rename, remove and switch each name on or off in the panel), Delay (3–300 s), Target order
  (Sequential, Random, Round-robin), Repeat, Maximum requests per player (1–50 or No limit), Only
  players online, Notifications, Countdown (a pill above the hotbar naming the next player) and its
  key. It reads the server's replies: a player who accepts, declines or has requests turned off is
  not asked again, "wait N seconds" is waited out, a spam warning doubles the delay, and "no
  permission" or "unknown command" stops it. It never sends a command the server does not list for you, pauses while
  you are disconnected, and stops at once when turned off. Names and settings are saved. **Check the
  server's rules first**: many servers do not allow automated requests.
* **Freelook**: hold **Left Alt** to look around your player in third person while you keep
  moving and facing the same way. Only the camera turns; your player's real direction, which the
  server and other players see, does not change. The camera still stops at walls. It can be set to
  toggle instead of hold, start from the front, or invert up and down. **Some servers, such as
  Hypixel, do not allow freelook mods**, so check the rules before using it.
* **Name Protect** replaces your username with an alias of your choice in everything the game draws:
  chat, tab list, nametags, scoreboard and the HUD.
* **Skin Change** shows another skin as yours, on your screen only. Type a player's name and
  press **Apply** to load their skin from Mojang, or pick Steve or a default skin (no network).
* **Aqua Badge** puts a small Aqua mark before the names of Aqua users in the tab list and on
  nametags. Aqua clients say hello on the `aqua:hello` channel, and a server that knows the channel
  shares who uses Aqua. That works in singleplayer and on LAN worlds hosted by an Aqua user. Normal
  multiplayer servers do not pass the hello on and Aqua has no central server, so there the badge is
  only shown next to your own name. You can turn the hello off with *Let others see that I use Aqua*.

### Performance
Effect Budget, Background FPS Limit and Particle Limiter. Under Settings you can also set **Effects
quality** (Low/Medium/High), **Cosmetic intensity**, **Reduced motion**, the **Interface style**
(Glass or Solid) and **Soft shadows**.

---

## Music and lyrics
1. Put **Ogg Vorbis** (`.ogg`) files in `config/aqua/music/`.
   * The title and artist come from the file's tags, or from a file name like `Artist - Title.ogg`.
   * Optional synced lyrics: add `Artist - Title.lrc` next to the song, using the standard
     `[mm:ss.xx] line` format. `[offset:]` is supported.
   * Cover art: covers embedded in the song's tags are used automatically. You can also add
     `Artist - Title.png` (or `.jpg`) or `cover.png` next to the song. Songs without one get a cover
     looked up online (see below).
2. Open the **Music** tab of the menu, press **Rescan**, then click a song. The Music page is a full player:
   seek bar, previous/play/next, shuffle, repeat, volume, a lyrics preview and your library. You can
   also use Quality of Life > Music Player and the play/pause and next keys.

**Spotify.** Play music in the Spotify app and Aqua shows it on the music card, the island and the
sky lyrics, with cover art, the song's progress and synced lyrics. This works whenever one of those
is on, even with the Music Player module off. Play/pause, next, previous and
the seek bar on the Music page control Spotify. Aqua reads this from your computer's media controls,
so there is no Spotify login and nothing is sent to Spotify:

* **Windows 10/11**: the system media session (what Windows shows next to the volume flyout), read
  by a small PowerShell script that ships inside the jar. Spotify hands Windows a new song's cover a
  moment after its title, so the cover is read again for a few seconds after every song change. If
  PowerShell is blocked on your PC, Aqua falls back to Spotify's window title, which gives the song
  but no progress or controls.
* **macOS**: AppleScript, only while Spotify is open. macOS asks once whether Minecraft may control
  Spotify.
* **Linux**: MPRIS over D-Bus, using the `gdbus` command.

Turn it off with the **Spotify** switch on the Music page or *Show music from Spotify* in the Music
Player settings. Set *Apps* to *Any music app* to also show browsers and other players. While a
song plays in Aqua's own player, that song is shown instead.

**Automatic covers.** When a song (yours or Spotify's) has no cover, Aqua looks one up with
Apple's public iTunes Search by artist and title and caches it in `config/aqua/cache/covers/`.
Turn this off with *Find cover art online* in the Music Player settings.

**Automatic lyrics.** When a song has no `.lrc` file, Aqua looks up lyrics on
[LRCLIB](https://lrclib.net), a free public lyrics database (no account): first the exact song
(title, artist, album and length), then a search, also with a cleaned title ("Song - Remastered
2011" becomes "Song"). Synced lyrics are used when they exist; otherwise plain lyrics, spread over
the song; instrumentals are recognised. Results are saved in `config/aqua/lyrics/` so each song is
looked up once. Only the song's **title, artist, album and length** are sent. Turn this off with
*Find lyrics online (LRCLIB)* in the Music Player settings.

**Sky Lyrics** shows the current line large and the next line smaller under it, and slides from
one to the next. **What is going on?** Hover the status line on the Music page: it lists where the
song comes from, whether the position is reported by the app or estimated, the song's length, and
what happened to its cover and lyrics.

**No lyrics at all.** Switch **Lyrics** off on the Music page (or in the Music Player settings) to
use the player on its own: the music card, island and sky text then show no lyrics. The music card
also has a **Compact** style.

Only `.ogg` files can be played. Other formats are listed as unsupported instead of failing silently.
No songs are bundled. Only Christmas Radio streams. Music plays through Minecraft's Jukebox/Note Blocks
volume.

---

## Configuration
Everything is stored under `config/aqua/`:

| Path | Contents |
|---|---|
| `aqua.json` | client-wide preferences and the active profile (versioned) |
| `profiles/<name>.json` | modules, settings, binds, HUD layout and theme for each profile |
| `exports/` | profiles you export to a file |
| `import/` | drop exported files here and press **Import** (processed files move to `import/done`) |
| `music/` | your music, lyrics and cover art |
| `lyrics/` | lyrics found online, cached per song |
| `cache/media/` | cover art of songs playing in Spotify, and the Windows media reader script |
| `social/` | your Aqua number, keys, friends and messages (not in configs or share codes) |
| `donut/` | the Donut SMP auctions, prices and stats you have seen, and your watch list (not in configs or share codes) |
| `private/` | your YouTube API key for live chat (not in configs or share codes) |
| `stream/` | giveaways and their history |
| `browser/` | the in-game browser's own profile |
| `spatial.json`, `stats.json`, `last_played.json` | windows in the air, play time, the last world or server |
| `cache/covers/` | covers embedded in your songs and covers found online |

Saves happen one second after a change and when the game closes. Each save goes to a temporary file
first and is then moved into place. A damaged file is renamed to `*.corrupt-<time>`, defaults are
restored, and an in-game notification tells you. Profiles can be shared as a text **share code**
(`AQUA1:...`): use the copy button on the Configs page, and Ctrl+V there to add one.

---

## Building from source

```bash
./gradlew build
```

The output is `build/libs/aqua-client-2.1.0+mc1.21.11.jar` (remapped release jar) plus a `.sha256`
file. Toolchain versions are pinned in `gradle.properties`: Minecraft 1.21.11, Yarn
1.21.11+build.6, Fabric Loader 0.20.1, Fabric API 0.141.6+1.21.11, Loom 1.14.10, Gradle 9.2.1 and
Java 21.

To run the in-game test suite you need Linux with Xvfb, Mesa and ffmpeg. Each run launches the game
twice; the second launch checks that settings were restored.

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
./tools/run_gametests.sh usermods /path/to/your/mods
```

The default mode runs in the development environment. `production` runs the remapped release jar in
the real (intermediary-mapped) game. `compat` does the same with unmodified Sodium, Iris and Mod Menu
jars from Modrinth added. `usermods` does the same next to every mod jar in a folder (a player's mod
folder). Each run writes its results, logs and screenshots to
`build/test-results-<mode>/`. The music test uses a sine tone that is generated at test time
(`tools/make_test_music.sh`) and is never packaged.

### Replacing the logo
No logo file was included with the build request, so Aqua ships an original placeholder emblem. To
use the official artwork, save it as `branding/aqua_logo_source.png` (transparent background), then run:

```bash
python3 tools/make_logo.py
```

```bash
./gradlew build
```

This regenerates the mod icon, the menu emblem, the small emblem and `branding/icons/aqua_<size>.png`
(16–512 px), keeping the artwork's proportions and transparent edges.

---

## Troubleshooting

**The Aqua HUD is not showing**

1. Press **F1**: it hides the whole HUD, Aqua's included.
2. Open the menu's **HUD** page and check that the widgets you want are switched on. Use **Edit layout >
   Reset all** if they were moved off screen.
3. **Hide while F3 is open** (on by default) hides the HUD only while the F3 debug screen is
   open. Single debug options such as hitboxes (F3+B) or chunk borders (F3+G) do not hide it.
4. Another HUD mod, or a modded client with its own HUD, can replace Minecraft's HUD drawing so
   that Fabric's HUD layers never run. Aqua notices this after two seconds and draws its HUD itself;
   `latest.log` then contains `Aqua is drawing its HUD directly`. Mods that only redraw the HUD a
   few times a second (Exordium) do not trigger this. If the HUD still does not appear, please share
   `logs/latest.log` and your list of mods.

**A key does two things at once**

Other mods bind keys too. With Essential's default keys, **C** is also Essential's zoom and **B**
opens Essential's Cosmetic Studio, so pressing them works in both mods. The menu's
**Keyboard** page marks such clashes in amber; click the key there and change one of the two.

## Privacy and network use
Aqua makes no network requests unless you use one of these features:

| Feature | Sends | To |
|---|---|---|
| Automatic lyrics | song title, artist, album and length (for your songs and Spotify's) | `lrclib.net` |
| Spotify cover art (macOS, Linux) | nothing (downloads the cover image Spotify links to) | Spotify's image server (`i.scdn.co`) |
| Automatic covers | song artist and title | Apple iTunes Search (`itunes.apple.com`, images from `mzstatic.com`) |
| Skin Change (player name) | the player name you typed | Mojang (`api.mojang.com`, `sessionserver.mojang.com`, `textures.minecraft.net`) |
| Discord Presence (only if you turn it on and enter an application ID) | "Aqua Client", play time, and the server address unless Streamer Mode hides it | Only the Discord app on your own computer, over its local IPC socket; Aqua sends nothing over the internet for this |
| Aqua Badge hello | the Aqua version | only the server you are connected to |
| TP Macro (only while it is on) | the `/tp`, `/tpa` or `/tpahere` commands you set up | only the server you are connected to |
| Friends, messages and calls (only after you enter a relay address and press Connect) | your Aqua number and public keys, and encrypted envelopes; whatever you chose to share, encrypted for your friends | the relay you entered |
| Verified names in Friends (can be turned off) | a one-time code, the same way joining a server does it | Mojang (`sessionserver.mojang.com`) |
| Christmas Radio (only while a station plays) | nothing (plays the station you picked) | that station's own server (SomaFM, 181.FM, Christmas FM and others) |
| Discover (only while connected to a relay) | what you search for; the look, its name and your player name if you share one | the relay you entered |
| Web Browser, web apps on the phone, Cinema in VR mode | what the page you open loads and sends, like any browser | the pages you open |
| Phone's app store, when you open it | nothing (downloads the list and the apps you pick) | `raw.githubusercontent.com` |
| Live Chat for giveaways (only for the chats you switch on) | the channel name; for YouTube your own API key | `irc-ws.chat.twitch.tv`, `www.googleapis.com`, or the public chat page in the in-game browser |
| Pay, auctions and Donut SMP buttons | one command or chat line for each click | only the server you are connected to |

Your password and login are never read or sent by Aqua. When a friend checks your name, the game's own login confirms it with
Mojang, as when you join a server.

## Compatibility
Aqua's mixins only use hooks that chain with other mods' (`@Inject` and MixinExtras wraps; no
`@Overwrite` or `@Redirect`), and none of them is required: if another mod rewrites code Aqua hooks,
only that one Aqua feature switches off (it is listed in Aqua's problem list and the log), and the
game keeps running. Where another installed mod already does the same job on the same code, Aqua
leaves it to that mod and its module says so: Background FPS Limit with Dynamic FPS, Freelook with
another freelook mod, No Block Rotation with NoTextureRotations. Aqua bundles two
libraries, the Opus voice codec for calls and JLayer for the radio.

Aqua's whole test suite was also run next to a real player's mod list (about 65 mods, including
Sodium, Lithium, ImmediatelyFast, Essential, Exordium, CookeyMod, TierTagger and Simple Voice Chat).

See `TESTING.md` for exactly what was tested and the versions involved.

## Licence
Aqua Client is released under the MIT licence. The bundled Inter font is under the SIL OFL 1.1 and the
Concentus voice codec under a BSD licence; JLayer, which reads the radio, is under the LGPL 2.1; see
`THIRD_PARTY_NOTICES.md`.
