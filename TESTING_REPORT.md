# Aqua 2.0.3: test report

Made by `tools/make_testing_report.py` from the result files of the runs. Every line comes from a real Minecraft 1.21.11 client; what the runs look like, and what they cannot show, is in [TESTING.md](TESTING.md).

## Runs in parts

Counted from the console of each run. A failed check is listed below the table.

| What ran | Game | Code | Passed | Failed |
|---|---|---|---|---|
| Main checks, then menu to effects (stopped by a mistake in the giveaway test) | Aqua alone | before the three Sodium fixes | 1693 | 0 |
| Main checks, giveaway to money, second start | Aqua alone | before the three Sodium fixes | 1259 | 0 |
| Main checks, then menu to effects (stopped by the same mistake) | with Sodium, Iris, Mod Menu | before the three Sodium fixes | 1730 | 0 |
| Main checks, giveaway (stopped by Fabric's test tool) | with Sodium, Iris, Mod Menu | before the three Sodium fixes | 777 | 0 |
| Main checks, Christmas to money | with Sodium, Iris, Mod Menu | before the three Sodium fixes | 1143 | 1 |
| Title screen | Aqua alone | before the three Sodium fixes | 50 | 0 |
| Title screen | with Sodium, Iris, Mod Menu | before the three Sodium fixes | 51 | 0 |
| Effects and older modules | Aqua alone | final | 281 | 0 |
| Effects and older modules | with Sodium, Iris, Mod Menu | final | 280 | 1 |
| Older modules again | Aqua alone | final | 208 | 0 |
| Older modules again | with Sodium, Iris, Mod Menu | final | 207 | 1 |
| Main checks, money, second start | Aqua alone | final | 890 | 0 |
| Main checks, money, second start | with Sodium, Iris, Mod Menu | final | 890 | 0 |

* Main checks, Christmas to money, with Sodium, Iris, Mod Menu: Water Colour recolours water (changes 2.50%, back to 2.04% when off)
* Effects and older modules, with Sodium, Iris, Mod Menu: Low Fire opens up the view while burning
* Older modules again, with Sodium, Iris, Mod Menu: Low Fire opens up the view while burning (flames on 2.62% of the lower half, then 0.57%)

What became of the failed checks: Water Colour did nothing next to Sodium; fixed, and it passes in the runs on the final code.
Low Fire works in every picture; the check itself was wrong, first comparing two single moments of dancing flames, then asking
for a larger fire than there was (2.62% of the lower half, 0.57% with Low Fire). The limit was corrected afterwards and that
check has not been run again next to Sodium and Iris.

## Every module (172)

For each module: on for twelve frames in first and third person, every setting through all its values (numbers at both ends, texts with accents and Chinese letters, lists filled and emptied), a key set and cleared, its config copied, changed and pasted back, then off. A module fails if anything in it throws, even if Aqua recovers.

172 of 172 modules pass.

| Module | Id | Settings tried | Development game | Release jar with Sodium and Iris | Notes |
|---|---|---|---|---|---|
| Aura | `orbit` | 4 / 4 | not run | PASS |  |
| Cape | `cape` | 2 / 2 | not run | PASS |  |
| Christmas | `christmas` | 12 / 13 (1 button not pressed) | not run | PASS |  |
| Floating Relics | `floating_relics` | 6 / 6 | not run | PASS |  |
| Halloween | `halloween` | 8 / 8 | not run | PASS |  |
| Halo | `halo` | 5 / 5 | not run | PASS |  |
| Hats | `hats` | 3 / 3 | not run | PASS |  |
| Jump Circles | `jump_circles` | 6 / 6 | not run | PASS |  |
| Jump Effects | `jump_effects` | 2 / 2 | not run | PASS |  |
| Motes | `particles` | 4 / 4 | not run | PASS |  |
| New Year | `new_year` | 7 / 7 | not run | PASS |  |
| Pet | `pet` | 3 / 3 | not run | PASS |  |
| Pharaoh Headdress | `pharaoh_headdress` | 3 / 3 | not run | PASS |  |
| Player Trail | `player_trail` | 3 / 3 | not run | PASS |  |
| Projectile Trails | `projectile_trails` | 2 / 2 | not run | PASS |  |
| Swing Trails | `swing_trails` | 4 / 4 | not run | PASS |  |
| Trail | `dash_trail` | 4 / 4 | not run | PASS |  |
| Wings | `wings` | 7 / 7 | not run | PASS |  |
| Auction Bar | `auction_hud` | 6 / 6 | not run | PASS |  |
| Auction Host | `auction_host` | 14 / 15 (1 button not pressed) | not run | PASS |  |
| Auction House | `auction_house` | 0 / 0 | not run | PASS |  |
| Baltop | `baltop` | 0 / 0 | not run | PASS |  |
| Donut SMP | `donut_hub` | 12 / 12 | not run | PASS |  |
| Gambling Profit | `gambling_profit` | 11 / 12 (1 button not pressed) | not run | PASS |  |
| Gambling Table | `gambling` | 4 / 5 (1 button not pressed) | not run | PASS |  |
| Glass Menus | `server_menus` | 3 / 3 | not run | PASS |  |
| Leaderboards | `leaderboards` | 0 / 0 | not run | PASS |  |
| Money Tracker | `money_tracker` | 9 / 10 (1 button not pressed) | not run | PASS |  |
| Orders | `donut_orders` | 0 / 0 | not run | PASS |  |
| Pay | `pay` | 2 / 3 (1 button not pressed) | not run | PASS |  |
| Pay Effects | `pay_tiers` | 24 / 31 (7 buttons not pressed) | not run | PASS |  |
| Payments | `payments` | 9 / 10 (1 button not pressed) | not run | PASS |  |
| Player Stats | `player_stats` | 0 / 0 | not run | PASS |  |
| Price Watch | `price_watch` | 1 / 1 | not run | PASS |  |
| Quick Commands | `quick_commands` | 0 / 0 | not run | PASS |  |
| Sell | `donut_sell` | 0 / 0 | not run | PASS |  |
| Shop | `donut_shop` | 0 / 0 | not run | PASS |  |
| Account | `account` | 7 / 7 | not run | PASS |  |
| Armour Alert | `armour_alert` | 3 / 3 | not run | PASS |  |
| Armour Status | `armor` | 11 / 11 | not run | PASS |  |
| Block Info | `block_info` | 9 / 9 | not run | PASS |  |
| Call | `call_window` | 8 / 8 | not run | PASS |  |
| Clock | `clock` | 9 / 9 | not run | PASS |  |
| Compass | `compass` | 8 / 8 | not run | PASS |  |
| Cooldowns | `cooldowns` | 6 / 6 | not run | PASS |  |
| Coordinates | `position` | 11 / 11 | not run | PASS |  |
| CPS | `cps` | 8 / 8 | not run | PASS |  |
| Custom Hotbar | `hotbar` | 18 / 18 | not run | PASS |  |
| Food Preview | `food_preview` | 2 / 2 | not run | PASS |  |
| FPS | `performance` | 10 / 10 | not run | PASS |  |
| Held Item | `held_item` | 9 / 9 | not run | PASS |  |
| Hotkeys | `keybinds` | 7 / 7 | not run | PASS |  |
| HUD | `hud` | 0 / 0 | not run | PASS |  |
| Inventory | `inventory` | 8 / 8 | not run | PASS |  |
| Island | `island` | 8 / 8 | not run | PASS |  |
| Item Counter | `item_counter` | 9 / 9 | not run | PASS |  |
| Keystrokes | `keystrokes` | 10 / 10 | not run | PASS |  |
| Mini Player | `web_mini` | 11 / 11 | not run | PASS |  |
| Module List | `module_list` | 12 / 12 | not run | PASS |  |
| Notifications | `notifications` | 6 / 6 | not run | PASS |  |
| Now Playing | `music_card` | 10 / 10 | not run | PASS |  |
| Pickup Log | `pickup_log` | 10 / 10 | not run | PASS |  |
| Ping | `network` | 10 / 10 | not run | PASS |  |
| Potion Effects | `effects` | 10 / 10 | not run | PASS |  |
| Scoreboard | `scoreboard` | 8 / 8 | not run | PASS |  |
| Season Countdown | `season_countdown` | 7 / 7 | not run | PASS |  |
| Server Address | `server_address` | 7 / 7 | not run | PASS |  |
| Session Timer | `session_timer` | 8 / 8 | not run | PASS |  |
| Status Bar | `status_bar` | 12 / 12 | not run | PASS |  |
| Target HUD | `target_hud` | 8 / 8 | not run | PASS |  |
| Watermark | `watermark` | 9 / 9 | not run | PASS |  |
| Weather | `weather_card` | 9 / 9 | not run | PASS |  |
| Aqua Phone | `phone` | 21 / 21 | not run | PASS |  |
| Calls and Messages | `calls` | 5 / 9 (4 buttons not pressed) | not run | PASS |  |
| VR Mode | `vr_mode` | 5 / 5 | not run | PASS |  |
| Web Browser | `web_browser` | 11 / 14 (3 buttons not pressed) | not run | PASS |  |
| Windows in the Air | `air_windows` | 12 / 14 (2 buttons not pressed) | not run | PASS |  |
| 3D Hand | `three_d_hand` | 0 / 0 | not run | PASS |  |
| 3D Skins | `character_skin` | 1 / 1 | not run | PASS |  |
| 3D Weapons | `weapon_models` | 13 / 13 | not run | PASS |  |
| CS Knife | `knives` | 20 / 21 (1 button not pressed) | not run | PASS |  |
| Emotes | `emotes` | 1 / 1 | not run | PASS |  |
| Hand Movement | `hand_pose` | 11 / 11 | not run | PASS |  |
| Hand Shader | `hand_shader` | 3 / 3 | not run | PASS |  |
| Name Protect | `name_protect` | 1 / 1 | not run | PASS |  |
| Skin Change | `skin_protect` | 2 / 3 (1 button not pressed) | not run | PASS |  |
| Slow Swing | `slow_swing` | 1 / 1 | not run | PASS |  |
| Swing Animation | `animations` | 9 / 9 | not run | PASS |  |
| Afterglow | `kill_effects` | 4 / 4 | not run | PASS |  |
| Ambience | `ambience` | 2 / 2 | not run | PASS |  |
| Attack Indicator | `attack_indicator` | 2 / 2 | not run | PASS |  |
| Block Overlay | `block_outline` | 8 / 8 | not run | PASS |  |
| Bokeh | `bokeh` | 3 / 3 | not run | PASS |  |
| Chroma | `chroma` | 5 / 5 | not run | PASS |  |
| Color Grading | `color_grading` | 7 / 7 | not run | PASS |  |
| Crystal Pulse | `crystal_pulse` | 1 / 1 | not run | PASS |  |
| Custom Crosshair | `crosshair` | 9 / 9 | not run | PASS |  |
| Custom Glint | `custom_glint` | 3 / 3 | not run | PASS |  |
| Custom Rain | `custom_rain` | 2 / 2 | not run | PASS |  |
| Cute World | `cute_world` | 7 / 7 | not run | PASS |  |
| Cyberspace | `cyberspace` | 5 / 5 | not run | PASS |  |
| Damage FX | `damage_fx` | 4 / 4 | not run | PASS |  |
| Fireflies | `fireflies` | 4 / 4 | not run | PASS |  |
| Floating Cubes | `floating_cubes` | 3 / 3 | not run | PASS |  |
| Glass | `glass` | 3 / 3 | not run | PASS |  |
| Glass Floor | `glass_floor` | 5 / 5 | not run | PASS |  |
| Hand Glow | `hand_glow` | 2 / 2 | not run | PASS |  |
| Haze | `world_tint` | 2 / 2 | not run | PASS |  |
| Hit FX | `hit_fx` | 9 / 9 | not run | PASS |  |
| Hit Particles | `hit_particles` | 2 / 2 | not run | PASS |  |
| Low Fire & Shield | `low_overlays` | 4 / 4 | not run | PASS |  |
| Low Health Warning | `low_health_warning` | 4 / 4 | not run | PASS |  |
| Mist | `custom_fog` | 3 / 3 | not run | PASS |  |
| Motion Blur | `motion_blur` | 1 / 1 | not run | PASS |  |
| Nametag Style | `nametag_style` | 4 / 4 | not run | PASS |  |
| Nametags | `nametags` | 18 / 18 | not run | PASS |  |
| No Block Rotation | `no_block_rotation` | 0 / 0 | not run | PASS |  |
| Place Animation | `place_animation` | 10 / 10 | not run | PASS |  |
| Radiance | `item_glow` | 1 / 1 | not run | PASS |  |
| Rain Splashes | `rain_splashes` | 2 / 2 | not run | PASS |  |
| Shockwave | `shockwave` | 3 / 3 | not run | PASS |  |
| Skeleton | `skeleton` | 4 / 4 | not run | PASS |  |
| Sky | `custom_sky` | 12 / 12 | not run | PASS |  |
| Sky Lyrics | `sky_lyrics` | 16 / 17 (1 button not pressed) | not run | PASS |  |
| Time Changer | `time_changer` | 3 / 3 | not run | PASS |  |
| Totem Pop Effect | `pop_effect` | 2 / 2 | not run | PASS |  |
| Totem Spirit | `totem_spirit` | 2 / 2 | not run | PASS |  |
| Water Colour | `water_colour` | 2 / 2 | not run | PASS |  |
| Weather Changer | `weather_changer` | 1 / 1 | not run | PASS |  |
| Wind | `wind` | 4 / 4 | not run | PASS |  |
| World Join Effect | `world_join_effect` | 2 / 2 | not run | PASS |  |
| Giveaway | `giveaway` | 14 / 15 (1 button not pressed) | not run | PASS |  |
| Giveaway Island | `giveaway_island` | 8 / 8 | not run | PASS |  |
| Giveaway Joins | `giveaway_feed` | 7 / 7 | not run | PASS |  |
| Live Chat | `live_chat` | 9 / 10 (1 button not pressed) | not run | PASS |  |
| Arrow Panel | `arrow_panel` | 7 / 7 | not run | PASS |  |
| Death Alerts | `death_alerts` | 4 / 4 | not run | PASS |  |
| Minecart Counter | `minecart_counter` | 7 / 7 | not run | PASS |  |
| Rail Timer | `rail_timer` | 11 / 12 (1 button not pressed) | not run | PASS |  |
| Target Card | `target_card` | 8 / 8 | not run | PASS |  |
| TNT Timers | `tnt_timers` | 2 / 2 | not run | PASS |  |
| Trap Kit | `trap_kit` | 18 / 18 | not run | PASS |  |
| Trap Planner | `trap_planner` | 0 / 0 | not run | PASS |  |
| Trap Status | `trap_status` | 8 / 8 | not run | PASS |  |
| Trap Zone | `trap_zone` | 9 / 11 (2 buttons not pressed) | not run | PASS |  |
| Aqua Badge | `aqua_badge` | 4 / 4 | not run | PASS |  |
| Auto Jump | `auto_jump` | 0 / 0 | not run | PASS |  |
| Auto Reconnect | `auto_reconnect` | 2 / 2 | not run | PASS |  |
| Background FPS Limit | `unfocused_fps` | 1 / 1 | not run | PASS |  |
| Break Ding | `break_ding` | 5 / 5 | not run | PASS |  |
| Chat Macro | `chat_macro` | 13 / 13 | not run | PASS |  |
| Chat Style | `chat_style` | 5 / 5 | not run | PASS |  |
| Coord Snapper | `coord_snapper` | 3 / 4 (1 button not pressed) | not run | PASS |  |
| Creamy Keys | `creamy_keys` | 2 / 2 | not run | PASS |  |
| Custom Fov | `custom_fov` | 1 / 1 | not run | PASS |  |
| Death Waypoints | `death_waypoints` | 3 / 3 | not run | PASS |  |
| Discord Presence | `discord_presence` | 3 / 3 | not run | PASS |  |
| Effect Budget | `effect_budget` | 1 / 2 (1 button not pressed) | not run | PASS |  |
| Freelook | `freelook` | 3 / 3 | not run | PASS |  |
| Media Hider | `media_hider` | 1 / 1 | not run | PASS |  |
| Music Player | `music` | 8 / 13 (5 buttons not pressed) | not run | PASS |  |
| Particle Limiter | `particle_limiter` | 1 / 1 | not run | PASS |  |
| Performance | `performance_mode` | 2 / 2 | not run | PASS |  |
| Screenshot Notifications | `screenshot_toast` | 2 / 2 | not run | PASS |  |
| Smooth Camera | `smooth_camera` | 1 / 1 | not run | PASS |  |
| Sneak | `toggle_sneak` | 0 / 0 | not run | PASS |  |
| Sprint | `toggle_sprint` | 0 / 0 | not run | PASS |  |
| Streamer Mode | `streamer_mode` | 2 / 2 | not run | PASS |  |
| TP Macro | `tp_macro` | 11 / 11 | not run | PASS |  |
| Waypoints | `waypoints` | 7 / 10 (3 buttons not pressed) | not run | PASS |  |
| Weather Notifier | `weather_notifier` | 3 / 3 | not run | PASS |  |
| Zoom | `zoom` | 6 / 6 | not run | PASS |  |
