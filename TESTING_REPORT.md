# Aqua 2.1.0: test report

Made by `tools/make_testing_report.py` from the result files of the runs. Every line comes from a real Minecraft 1.21.11 client; what the runs look like, and what they cannot show, is in [TESTING.md](TESTING.md).

## Runs in parts

Counted from the console of each run. A failed check is listed below the table.

| What ran | Game | Code | Passed | Failed |
|---|---|---|---|---|
| Whole suite, two starts of the game | Release jar, Aqua alone | before the last additions (Region Map as Donut's map, Star Wand, Auto Elytra, following Sky Lyrics) | 920 | 0 |
| Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go | Release jar with Sodium, Iris, Mod Menu | final | 221 | 22 |
| Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: again after the tests were corrected | Release jar with Sodium, Iris, Mod Menu | final | 216 | 0 |

* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Sky Lyrics, view 4 (yaw 40, pitch -22, at 25 1): 514 of 793 points of the text are where a fixed object would be
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Panel 'target_card' is on the screen
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Panel 'trap_status' is on the screen
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Panel 'minecart_counter' is on the screen
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Panel 'arrow_panel' is on the screen
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Panel 'trap_kit' is on the screen
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Panel 'rail_timer' is on the screen
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: You are alive after a lost round
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Default HUD: nothing overlaps or leaves the screen at 854x480 effects off screen; module_list off screen; held_item off screen; 
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Default HUD: nothing overlaps or leaves the screen at 1280x720 held_item off screen; 
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: A busy HUD keeps itself apart at 1280x720 held_item off screen; 
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Top-centre elements stand clear of a boss bar (0.0 to 0.0)
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Compact, Standard and Expanded grow in that order (32.0, 32.0, 32.0)
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: The chat's mouse finds an element
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Scrolling over it resizes it (1.0)
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Dragging moves it (0.0 to 0.0)
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: The cross beside a key removes it (5 left)
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: The music card's buttons work from the chat
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: A right click opens its settings
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: It grows for a live activity (0.0 to 0.0)
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: A message comes before a live activity
* Region Map, Auto Elytra, Garage, Sky Lyrics, Trapping, Sparring, HUD, keys: first go, Release jar with Sodium, Iris, Mod Menu: Then the activity is back

What became of the failed checks: they came from the tests, not from Aqua. The Garage test left every module switched off and its
trees standing, so the HUD was missing and a tree hid the lyrics in the tests after it; the Sparring check read your health before the
server's answer had arrived. Both tests were corrected, and everything passes in the run below it.

## By area

Each area in a game of its own.

| Area | Passed | Failed |
|---|---|---|
| airborne menu | 5 | 0 |
| Checks of the older modules | 13 | 0 |
| auto elytra | 13 | 0 |
| Web browser, TP Macro | 60 | 0 |
| containers | 10 | 0 |
| design system | 9 | 0 |
| event features, identity, anubis, video modules, preview new, menu sweep, hud fallback, debug overlay | 60 | 0 |
| garage | 106 | 0 |
| Hotbar | 38 | 0 |
| HUD | 21 | 0 |
| hud editor | 6 | 0 |
| hud elements | 12 | 0 |
| identity | 6 | 0 |
| keybinds | 4 | 0 |
| menu layouts | 1 | 0 |
| menu pages, World effects | 100 | 0 |
| Knives, swords and characters | 6 | 0 |
| Every module, every setting, Glass menu | 169 | 0 |
| music, external media, media pipeline, sky lyrics, Sky Lyrics in the world, settings sweep, toggle modules, 3D materials | 419 | 0 |
| nametags | 7 | 0 |
| panels | 8 | 0 |
| region map | 14 | 0 |
| Sky Lyrics in the world | 26 | 0 |
| Calls, messages, video calls, friends (two real clients of the relay) | 171 | 0 |
| sparring | 17 | 0 |
| Windows in the air and VR mode | 47 | 0 |
| Title screen and pause menu | 56 | 0 |
| Trapping | 44 | 0 |
| Wings, hats, capes, pets and relics | 47 | 0 |
| world fx | 10 | 0 |

## Every module (187)

For each module: on for twelve frames in first and third person, every setting through all its values (numbers at both ends, texts with accents and Chinese letters, lists filled and emptied), a key set and cleared, its config copied, changed and pasted back, then off. A module fails if anything in it throws, even if Aqua recovers.

187 of 187 modules pass.

| Module | Id | Settings tried | Development game | Release jar with Sodium and Iris | Notes |
|---|---|---|---|---|---|
| Christmas | `christmas` | 12 / 13 (1 button not pressed) | PASS | PASS |  |
| Christmas Hat | `christmas_hat` | 5 / 5 | PASS | PASS |  |
| Christmas Radio | `christmas_radio` | 11 / 12 (1 button not pressed) | PASS | PASS |  |
| Snowy Menus | `snowy_menus` | 3 / 3 | PASS | PASS |  |
| Winter Menu | `winter_menu` | 1 / 1 | PASS | PASS |  |
| Aura | `particles` | 6 / 6 | PASS | PASS |  |
| Cape | `cape` | 2 / 2 | PASS | PASS |  |
| Floating Relics | `floating_relics` | 6 / 6 | PASS | PASS |  |
| Halloween | `halloween` | 8 / 8 | PASS | PASS |  |
| Halo | `halo` | 5 / 5 | PASS | PASS |  |
| Hats | `hats` | 3 / 3 | PASS | PASS |  |
| Jump Circles | `jump_circles` | 6 / 6 | PASS | PASS |  |
| Jump Effects | `jump_effects` | 2 / 2 | PASS | PASS |  |
| New Year | `new_year` | 7 / 7 | PASS | PASS |  |
| Orbit | `orbit` | 4 / 4 | PASS | PASS |  |
| Pet | `pet` | 3 / 3 | PASS | PASS |  |
| Pharaoh Headdress | `pharaoh_headdress` | 3 / 3 | PASS | PASS |  |
| Projectile Trails | `projectile_trails` | 2 / 2 | PASS | PASS |  |
| Ribbon | `dash_trail` | 4 / 4 | PASS | PASS |  |
| Swing Trails | `swing_trails` | 4 / 4 | PASS | PASS |  |
| Trail | `player_trail` | 3 / 3 | PASS | PASS |  |
| Wings | `wings` | 7 / 7 | PASS | PASS |  |
| Auction Bar | `auction_hud` | 6 / 6 | PASS | PASS |  |
| Auction Host | `auction_host` | 14 / 15 (1 button not pressed) | PASS | PASS |  |
| Auction House | `auction_house` | 0 / 0 | PASS | PASS |  |
| Baltop | `baltop` | 0 / 0 | PASS | PASS |  |
| Donut SMP | `donut_hub` | 12 / 12 | PASS | PASS |  |
| Gambling Profit | `gambling_profit` | 11 / 12 (1 button not pressed) | PASS | PASS |  |
| Gambling Table | `gambling` | 4 / 5 (1 button not pressed) | PASS | PASS |  |
| Glass Menus | `server_menus` | 3 / 3 | PASS | PASS |  |
| Leaderboards | `leaderboards` | 0 / 0 | PASS | PASS |  |
| Money Tracker | `money_tracker` | 9 / 10 (1 button not pressed) | PASS | PASS |  |
| Orders | `donut_orders` | 0 / 0 | PASS | PASS |  |
| Pay | `pay` | 2 / 3 (1 button not pressed) | PASS | PASS |  |
| Pay Effects | `pay_tiers` | 24 / 31 (7 buttons not pressed) | PASS | PASS |  |
| Payments | `payments` | 9 / 10 (1 button not pressed) | PASS | PASS |  |
| Player Stats | `player_stats` | 0 / 0 | PASS | PASS |  |
| Price Watch | `price_watch` | 1 / 1 | PASS | PASS |  |
| Quick Commands | `quick_commands` | 0 / 0 | PASS | PASS |  |
| Sell | `donut_sell` | 0 / 0 | PASS | PASS |  |
| Shop | `donut_shop` | 0 / 0 | PASS | PASS |  |
| Account | `account` | 7 / 7 | PASS | PASS |  |
| Armour Alert | `armour_alert` | 3 / 3 | PASS | PASS |  |
| Armour Status | `armor` | 11 / 11 | PASS | PASS |  |
| Block Info | `block_info` | 9 / 9 | PASS | PASS |  |
| Call | `call_window` | 8 / 8 | PASS | PASS |  |
| Clock | `clock` | 9 / 9 | PASS | PASS |  |
| Compass | `compass` | 8 / 8 | PASS | PASS |  |
| Cooldowns | `cooldowns` | 6 / 6 | PASS | PASS |  |
| Coordinates | `position` | 11 / 11 | PASS | PASS |  |
| CPS | `cps` | 8 / 8 | PASS | PASS |  |
| Custom Hotbar | `hotbar` | 18 / 18 | PASS | PASS |  |
| Food Preview | `food_preview` | 2 / 2 | PASS | PASS |  |
| FPS | `performance` | 10 / 10 | PASS | PASS |  |
| Held Item | `held_item` | 9 / 9 | PASS | PASS |  |
| HUD | `hud` | 0 / 0 | PASS | PASS |  |
| Inventory | `inventory` | 8 / 8 | PASS | PASS |  |
| Island | `island` | 8 / 8 | PASS | PASS |  |
| Item Counter | `item_counter` | 9 / 9 | PASS | PASS |  |
| Keybinds | `keybinds` | 8 / 8 | PASS | PASS |  |
| Keystrokes | `keystrokes` | 10 / 10 | PASS | PASS |  |
| Memory | `memory` | 8 / 8 | PASS | PASS |  |
| Mini Player | `web_mini` | 11 / 11 | PASS | PASS |  |
| Module List | `module_list` | 12 / 12 | PASS | PASS |  |
| Notifications | `notifications` | 6 / 6 | PASS | PASS |  |
| Now Playing | `music_card` | 10 / 10 | PASS | PASS |  |
| Pickup Log | `pickup_log` | 10 / 10 | PASS | PASS |  |
| Ping | `network` | 10 / 10 | PASS | PASS |  |
| Potion Effects | `effects` | 10 / 10 | PASS | PASS |  |
| Region Map | `region_map` | 14 / 14 | PASS | PASS |  |
| Scoreboard | `scoreboard` | 8 / 8 | PASS | PASS |  |
| Season Countdown | `season_countdown` | 7 / 7 | PASS | PASS |  |
| Server Address | `server_address` | 7 / 7 | PASS | PASS |  |
| Session Timer | `session_timer` | 8 / 8 | PASS | PASS |  |
| Speedometer | `speedometer` | 8 / 8 | PASS | not run |  |
| Status Bar | `status_bar` | 12 / 12 | PASS | PASS |  |
| Target HUD | `target_hud` | 8 / 8 | PASS | PASS |  |
| Watermark | `watermark` | 10 / 10 | PASS | PASS |  |
| Weather Card | `weather_card` | 9 / 9 | PASS | PASS |  |
| Aqua Phone | `phone` | 21 / 21 | PASS | PASS |  |
| Calls and Messages | `calls` | 5 / 9 (4 buttons not pressed) | PASS | PASS |  |
| VR Mode | `vr_mode` | 5 / 5 | PASS | PASS |  |
| Web Browser | `web_browser` | 11 / 14 (3 buttons not pressed) | PASS | PASS |  |
| Windows in the Air | `air_windows` | 12 / 14 (2 buttons not pressed) | PASS | PASS |  |
| 3D Hand | `three_d_hand` | 0 / 0 | PASS | PASS |  |
| 3D Skins | `character_skin` | 1 / 1 | PASS | PASS |  |
| 3D Weapons | `weapon_models` | 14 / 14 | PASS | PASS |  |
| CS Knife | `knives` | 20 / 21 (1 button not pressed) | PASS | PASS |  |
| Emotes | `emotes` | 4 / 4 | PASS | PASS |  |
| Garage | `garage` | 13 / 13 | PASS | PASS |  |
| Hand Movement | `hand_pose` | 11 / 11 | PASS | PASS |  |
| Hand Shader | `hand_shader` | 3 / 3 | PASS | PASS |  |
| Name Protect | `name_protect` | 1 / 1 | PASS | PASS |  |
| Ripple | `ripple` | 5 / 5 | PASS | PASS |  |
| Skin Change | `skin_protect` | 2 / 3 (1 button not pressed) | PASS | PASS |  |
| Slow Swing | `slow_swing` | 1 / 1 | PASS | PASS |  |
| Sparring | `sparring` | 8 / 9 (1 button not pressed) | PASS | PASS |  |
| Swing Animation | `animations` | 9 / 9 | PASS | PASS |  |
| Afterglow | `kill_effects` | 4 / 4 | PASS | PASS |  |
| Ambience | `ambience` | 2 / 2 | PASS | PASS |  |
| Attack Indicator | `attack_indicator` | 2 / 2 | PASS | PASS |  |
| Block Overlay | `block_outline` | 8 / 8 | PASS | PASS |  |
| Bokeh | `bokeh` | 4 / 4 | PASS | PASS |  |
| Chroma | `chroma` | 5 / 5 | PASS | PASS |  |
| Color Grading | `color_grading` | 7 / 7 | PASS | PASS |  |
| Crystal Pulse | `crystal_pulse` | 1 / 1 | PASS | PASS |  |
| Custom Crosshair | `crosshair` | 9 / 9 | PASS | PASS |  |
| Custom Glint | `custom_glint` | 3 / 3 | PASS | PASS |  |
| Custom Rain | `custom_rain` | 2 / 2 | PASS | PASS |  |
| Cute World | `cute_world` | 7 / 7 | PASS | PASS |  |
| Cyberspace | `cyberspace` | 7 / 7 | PASS | PASS |  |
| Damage FX | `damage_fx` | 4 / 4 | PASS | PASS |  |
| Fireflies | `fireflies` | 4 / 4 | PASS | PASS |  |
| Floating Cubes | `floating_cubes` | 3 / 3 | PASS | PASS |  |
| Fog Colour | `custom_fog` | 3 / 3 | PASS | PASS |  |
| Fullbright | `fullbright` | 2 / 2 | PASS | PASS |  |
| Glass | `glass` | 3 / 3 | PASS | PASS |  |
| Glass Floor | `glass_floor` | 5 / 5 | PASS | PASS |  |
| Hand Glow | `hand_glow` | 2 / 2 | PASS | PASS |  |
| Haze | `haze` | 5 / 5 | PASS | PASS |  |
| Hit FX | `hit_fx` | 9 / 9 | PASS | PASS |  |
| Hit Splash | `hit_particles` | 3 / 3 | PASS | PASS |  |
| Low Fire & Shield | `low_overlays` | 4 / 4 | PASS | PASS |  |
| Low Health Warning | `low_health_warning` | 4 / 4 | PASS | PASS |  |
| Mist | `mist` | 6 / 6 | PASS | PASS |  |
| Motion Blur | `motion_blur` | 1 / 1 | PASS | PASS |  |
| Nametag Style | `nametag_style` | 4 / 4 | PASS | PASS |  |
| Nametags | `nametags` | 19 / 19 | PASS | PASS |  |
| No Block Rotation | `no_block_rotation` | 0 / 0 | PASS | PASS |  |
| Place Animation | `place_animation` | 11 / 11 | PASS | PASS |  |
| Radiance | `item_glow` | 6 / 6 | PASS | PASS |  |
| Rain Splashes | `rain_splashes` | 2 / 2 | PASS | PASS |  |
| Shockwave | `shockwave` | 4 / 4 | PASS | PASS |  |
| Skeleton | `skeleton` | 4 / 4 | PASS | PASS |  |
| Sky | `custom_sky` | 15 / 15 | PASS | PASS |  |
| Sky Lyrics | `sky_lyrics` | 19 / 20 (1 button not pressed) | PASS | PASS |  |
| Time Changer | `time_changer` | 3 / 3 | PASS | PASS |  |
| Totem Pop Effect | `pop_effect` | 2 / 2 | PASS | PASS |  |
| Totem Spirit | `totem_spirit` | 2 / 2 | PASS | PASS |  |
| Water Colour | `water_colour` | 2 / 2 | PASS | PASS |  |
| Weather | `weather_changer` | 6 / 6 | PASS | PASS |  |
| Wind | `wind` | 4 / 4 | PASS | PASS |  |
| World Join Effect | `world_join_effect` | 2 / 2 | PASS | PASS |  |
| World Tint | `world_tint` | 2 / 2 | PASS | PASS |  |
| Giveaway | `giveaway` | 14 / 15 (1 button not pressed) | PASS | PASS |  |
| Giveaway Island | `giveaway_island` | 8 / 8 | PASS | PASS |  |
| Giveaway Joins | `giveaway_feed` | 7 / 7 | PASS | PASS |  |
| Live Chat | `live_chat` | 9 / 10 (1 button not pressed) | PASS | PASS |  |
| Arrow Panel | `arrow_panel` | 7 / 7 | PASS | PASS |  |
| Death Alerts | `death_alerts` | 4 / 4 | PASS | PASS |  |
| Minecart Counter | `minecart_counter` | 7 / 7 | PASS | PASS |  |
| Rail Timer | `rail_timer` | 11 / 12 (1 button not pressed) | PASS | PASS |  |
| Target Card | `target_card` | 8 / 8 | PASS | PASS |  |
| TNT Timers | `tnt_timers` | 2 / 2 | PASS | PASS |  |
| Trap Kit | `trap_kit` | 18 / 18 | PASS | PASS |  |
| Trap Planner | `trap_planner` | 0 / 0 | PASS | PASS |  |
| Trap Status | `trap_status` | 8 / 8 | PASS | PASS |  |
| Trap Zone | `trap_zone` | 9 / 11 (2 buttons not pressed) | PASS | PASS |  |
| Aqua Badge | `aqua_badge` | 4 / 4 | PASS | PASS |  |
| Auto Elytra | `auto_elytra` | 2 / 2 | PASS | not run |  |
| Auto Jump | `auto_jump` | 0 / 0 | PASS | PASS |  |
| Auto Reconnect | `auto_reconnect` | 2 / 2 | PASS | PASS |  |
| Background FPS Limit | `unfocused_fps` | 1 / 1 | PASS | PASS |  |
| Break Ding | `break_ding` | 5 / 5 | PASS | PASS |  |
| Chat Macro | `chat_macro` | 13 / 13 | PASS | PASS |  |
| Chat Style | `chat_style` | 5 / 5 | PASS | PASS |  |
| Coord Snapper | `coord_snapper` | 3 / 4 (1 button not pressed) | PASS | PASS |  |
| Creamy Keys | `creamy_keys` | 2 / 2 | PASS | PASS |  |
| Custom Fov | `custom_fov` | 1 / 1 | PASS | PASS |  |
| Death Waypoints | `death_waypoints` | 3 / 3 | PASS | PASS |  |
| Discord Presence | `discord_presence` | 3 / 3 | PASS | PASS |  |
| Effect Budget | `effect_budget` | 1 / 2 (1 button not pressed) | PASS | PASS |  |
| Freelook | `freelook` | 3 / 3 | PASS | PASS |  |
| HUD Hider | `hud_hider` | 11 / 11 | PASS | PASS |  |
| Media Hider | `media_hider` | 1 / 1 | PASS | PASS |  |
| Music Player | `music` | 8 / 13 (5 buttons not pressed) | PASS | PASS |  |
| Particle Limiter | `particle_limiter` | 1 / 1 | PASS | PASS |  |
| Performance | `performance_mode` | 2 / 2 | PASS | PASS |  |
| Screenshot Notifications | `screenshot_toast` | 2 / 2 | PASS | PASS |  |
| Smooth Camera | `smooth_camera` | 1 / 1 | PASS | PASS |  |
| Sneak | `toggle_sneak` | 0 / 0 | PASS | PASS |  |
| Sprint | `toggle_sprint` | 0 / 0 | PASS | PASS |  |
| Streamer Mode | `streamer_mode` | 2 / 2 | PASS | PASS |  |
| TP Macro | `tp_macro` | 11 / 11 | PASS | PASS |  |
| Waypoints | `waypoints` | 7 / 10 (3 buttons not pressed) | PASS | PASS |  |
| Weather Notifier | `weather_notifier` | 3 / 3 | PASS | PASS |  |
| Zoom | `zoom` | 6 / 6 | PASS | PASS |  |
