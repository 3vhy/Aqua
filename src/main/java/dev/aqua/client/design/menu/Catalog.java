package dev.aqua.client.design.menu;

import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Icon;

import java.util.HashMap;
import java.util.Map;

/**
 * How each module appears in the menu: its icon tile and a short, poetic one-line description
 * (the card and the top of its settings sheet). The module's own description, which says plainly
 * what it does, is shown under the Enabled row of the sheet.
 */
public final class Catalog {
    private Catalog() {}

    private record Entry(Icon icon, String line) {}

    private static final Map<String, Entry> ENTRIES = new HashMap<>();

    private static void put(String id, Icon icon, String line) {
        ENTRIES.put(id, new Entry(icon, line));
    }

    static {
        // Render
        put("custom_sky", Icon.ORBIT, "Eight living skies, from a galaxy to a sky on fire");
        put("time_changer", Icon.SUN, "Hold the sun wherever you like it");
        put("weather_changer", Icon.CLOUD, "Glassy rain, snow that settles, ember showers");
        put("mist", Icon.WAVE, "Soft mist that hangs low over the world");
        put("haze", Icon.SUN, "A soft haze of colour over the world around you");
        put("custom_rain", Icon.DROP, "Rain and snow in your colour");
        put("custom_fog", Icon.MIST, "Fog in your colour, as thick as you like");
        put("world_tint", Icon.PALETTE, "One soft tint over everything you see");
        put("block_outline", Icon.BOX, "A glowing edge on the block you look at");
        put("color_grading", Icon.SLIDERS, "Warmth, contrast and a quiet vignette");
        put("custom_glint", Icon.SPARKLE, "Enchantments that shimmer your way");
        put("motion_blur", Icon.WAVE, "Turns that leave a soft streak behind");
        put("nametags", Icon.USER, "Names written cleanly above every head");
        put("nametag_style", Icon.PERSON, "Bigger tags with ping, distance and friends");
        put("low_overlays", Icon.SHIELD, "Flames and shields that keep out of sight");
        put("rain_splashes", Icon.DROP, "Little ripples where the rain lands");
        put("water_colour", Icon.WAVE, "Water in any colour you dream of");
        put("no_block_rotation", Icon.GRID, "Grass and sand that line up neatly");
        put("ambience", Icon.SPARKLES, "Glowing particles drifting through the world");
        put("fireflies", Icon.STAR, "Tiny lights that wander around you");
        put("floating_cubes", Icon.BOX, "Glass cubes turning slowly in the sky");
        put("wind", Icon.WAVE, "Soft streaks of wind through the air");
        put("sky_lyrics", Icon.NOTE, "Your song, written across the sky");
        put("crystal_pulse", Icon.BOLT, "End crystals that breathe with light");
        put("hit_particles", Icon.DROP, "Drops of light splash where your hits land");
        put("ripple", Icon.WAVE, "The ground answers your steps like still water");
        put("fullbright", Icon.SUN, "Caves and nights as light as day");
        put("hud_hider", Icon.EYE, "Takes away the parts of the screen you do not need");
        put("kill_effects", Icon.GHOST, "The fallen dissolve into drifting light");
        put("totem_spirit", Icon.GHOST, "A spirit rises when a totem saves a life");
        put("pop_effect", Icon.SUN, "A burst of light when a totem gives way");
        put("crosshair", Icon.CROSSHAIR, "Your aim, drawn exactly how you like");
        put("low_health_warning", Icon.SKULL, "A heartbeat at the edges when you're low");
        put("damage_fx", Icon.BOLT, "A red pulse whenever something hurts");
        put("hit_fx", Icon.CROSSHAIR, "Markers, slashes and rings on every hit");
        put("attack_indicator", Icon.GAUGE, "Your cooldown as a calm little ring");
        put("glass", Icon.SPARKLE, "You, made of clear glass and soft light");
        put("item_glow", Icon.STAR, "Glowing outlines on hands, items and mobs");
        put("hand_glow", Icon.HAND, "A glowing outline around your hand");
        put("world_join_effect", Icon.GLOBE, "A typed-out welcome every time you arrive");
        // Player
        put("animations", Icon.HAND, "Swings, bobs and sways your way");
        put("hand_pose", Icon.MOVE, "Move your hand exactly where it feels right");
        put("hand_shader", Icon.PALETTE, "Your arm in a different light");
        put("three_d_hand", Icon.HAND, "Your character's own arm, in first person");
        put("slow_swing", Icon.CLOCK, "Swings as slow or quick as you like");
        put("knives", Icon.KNIFE_KARAMBIT, "Swap your sword for a blade with tricks");
        put("character_skin", Icon.PERSON, "Become someone else, just for you");
        put("emotes", Icon.SMILE, "Wave, dance and bow from a wheel");
        put("name_protect", Icon.LOCK, "Your name stays yours on screen");
        put("skin_protect", Icon.HANGER, "Wear another skin, just on your screen");
        // Cosmetics
        put("wings", Icon.WING, "Wings for every mood, feathered or crystal");
        put("halo", Icon.ORBIT, "A soft ring of light above you");
        put("hats", Icon.HAT, "Crowns, top hats, horns and ears");
        put("cape", Icon.CAPE, "A cape that flows behind you");
        put("pharaoh_headdress", Icon.HAT, "A golden headdress fit for a ruler");
        put("particles", Icon.SPARKLES, "Light that rises and swirls around you");
        put("orbit", Icon.ORBIT, "A ribbon of light spins around you");
        put("floating_relics", Icon.STAR, "Relics that drift and leave a trail");
        put("pet", Icon.SMILE, "A little companion at your side");
        put("player_trail", Icon.SPARKLE, "Footprints of ice, light or echoes");
        put("dash_trail", Icon.WAVE, "A ribbon of light wherever you run");
        put("jump_circles", Icon.ORBIT, "Rings of light at every jump");
        put("jump_effects", Icon.SPARKLES, "A little burst each time you leap");
        put("swing_trails", Icon.WAVE, "Every swing leaves an arc of light");
        put("projectile_trails", Icon.BOLT, "Arrows and pearls that leave a glow");
        // Utility
        put("zoom", Icon.SEARCH, "Look closer, smoothly");
        put("freelook", Icon.EYE, "Look around while you keep walking");
        put("smooth_camera", Icon.CAMERA, "A slow, cinematic camera");
        put("custom_fov", Icon.EYE, "See wider or narrower");
        put("music", Icon.NOTE, "Your music, playing while you play");
        put("chat_macro", Icon.COMMAND, "Words ready at the press of a key");
        put("tp_macro", Icon.COMPASS, "Teleport requests on a timer, for players who agreed");
        put("chat_style", Icon.LIST, "Chat on frosted glass");
        put("coord_snapper", Icon.PIN, "Your coordinates, copied in one press");
        put("break_ding", Icon.BELL, "A ding for every block you break");
        put("creamy_keys", Icon.KEYBOARD, "Every key press, soft and creamy");
        put("waypoints", Icon.PIN, "Places worth coming back to");
        put("death_waypoints", Icon.SKULL, "A light where you last fell");
        put("discord_presence", Icon.DISC, "Let your friends see where you are");
        put("media_hider", Icon.MONITOR, "Hides your hotbar for videos and streams");
        put("screenshot_toast", Icon.CAMERA, "A little preview of every screenshot");
        put("streamer_mode", Icon.MONITOR, "Keeps your location off the stream");
        put("toggle_sprint", Icon.BOLT, "Sprint without holding a key");
        put("toggle_sneak", Icon.SHIFT, "Sneak with one press");
        put("auto_elytra", Icon.FIREWORK, "The next rocket, right on time");
        put("auto_jump", Icon.MOVE, "Minecraft's own step-up, one click away");
        put("auto_reconnect", Icon.WIFI, "Back to the server after a drop");
        put("weather_notifier", Icon.CLOUD, "A note when the rain begins");
        put("aqua_badge", Icon.DROP, "A little drop beside fellow Aqua players");
        put("performance_mode", Icon.GAUGE, "Lighter on your computer, same look");
        put("effect_budget", Icon.SLIDERS, "Keeps the sparkle from costing frames");
        put("unfocused_fps", Icon.POWER, "Rests your computer while you're away");
        put("particle_limiter", Icon.SPARKLE, "Fewer particles, smoother frames");
        // HUD
        put("hud", Icon.GRID, "Everything worth a glance");
        put("watermark", Icon.DROP, "Aqua's little badge in the corner");
        put("account", Icon.USER, "Your name, quietly shown");
        put("performance", Icon.PULSE, "A heartbeat for your frame rate");
        put("position", Icon.COMPASS, "Where you stand, and which way you look");
        put("network", Icon.WIFI, "How far away the server feels");
        put("clock", Icon.CLOCK, "The hour, in the corner of your eye");
        put("speedometer", Icon.GAUGE, "How fast you are really going");
        put("memory", Icon.MEMORY, "How full Minecraft's memory is");
        put("region_map", Icon.GLOBE, "Donut SMP's regions, you and your waypoints");
        put("keybinds", Icon.COMMAND, "Your bound modules and their keys");
        put("effects", Icon.FLASK, "Every potion, and the time it has left");
        put("module_list", Icon.LIST, "What's on, neatly stacked");
        put("keystrokes", Icon.KEYBOARD, "Your keys and clicks, as you press them");
        put("cps", Icon.MOUSE, "How quickly your fingers fly");
        put("armor", Icon.SHIELD, "How much wear your armour can still take");
        put("inventory", Icon.BOX, "Your inventory, always in view");
        put("item_counter", Icon.BOX, "Counts the items you care about");
        put("compass", Icon.COMPASS, "North, always within reach");
        put("island", Icon.BELL, "One shape that grows for what matters");
        put("pickup_log", Icon.IMPORT, "What just landed in your pockets");
        put("block_info", Icon.BOX, "The block you look at, and the tool it needs");
        put("cooldowns", Icon.TIMER, "Pearls and shields, counted down");
        put("food_preview", Icon.DRUMSTICK, "What your food is worth, before you eat it");
        put("armour_alert", Icon.SHIELD_SOLID, "A word before your armour breaks");
        put("music_card", Icon.NOTE, "The song in your ears, on your screen");
        put("scoreboard", Icon.LIST, "The server's sidebar, restyled");
        put("status_bar", Icon.LIST, "Ping, server, time and frames in one quiet line");
        put("server_address", Icon.SERVER, "The name of the world you're visiting");
        put("session_timer", Icon.TIMER, "How long you've been away from the real world");
        put("held_item", Icon.SWORD, "What's in your hand, and how long it'll last");
        put("target_hud", Icon.CROSSHAIR, "A close look at whoever you're fighting");
        put("notifications", Icon.TOAST, "Little notes from Aqua, just above the hotbar");
        put("weather_card", Icon.SUN, "Today's weather where you stand, and how it feels");
        put("hotbar", Icon.HOTBAR, "Your hotbar, lighter, with a gliding highlight");
        put("shockwave", Icon.WAVE, "Land, and a wave runs through the ground");
        put("bokeh", Icon.DISC, "Sharp where you look, creamy light behind");
        put("chroma", Icon.PALETTE, "The world waltzes in grey, and colour blooms wherever you walk");
        put("cyberspace", Icon.GRID, "Step into a digital dimension of light, wires and data");
        put("glass_floor", Icon.DROP, "Rain like glass: the ground reflects the world");
        put("skeleton", Icon.SKULL, "See the bones of every player");
        put("place_animation", Icon.BOX, "Blocks grow into place as you build");
        put("cute_world", Icon.HEART, "Sparkling eyes, rosy cheeks and a world full of little smiles");
        put("donut_hub", Icon.GRID, "Auctions, orders, stats and commands in one window");
        put("auction_house", Icon.BOX, "Every auction, with what it usually sells for");
        put("donut_orders", Icon.EDIT, "Straight to the orders for an item");
        put("donut_shop", Icon.HANGER, "Straight to the shop category you want");
        put("donut_sell", Icon.EXPORT, "What your inventory is worth");
        put("player_stats", Icon.PERSON, "Look anyone up, or compare two players");
        put("leaderboards", Icon.STAR, "Who leads, in ten things");
        put("baltop", Icon.GAUGE, "The richest players");
        put("quick_commands", Icon.COMMAND, "One click, one command");
        put("money_tracker", Icon.PULSE, "Your money this session, on screen");
        put("price_watch", Icon.BELL, "Told when a watched item is cheap");
        put("server_menus", Icon.LAYOUT, "The server's shop menus, bigger and on glass");
        put("trap_planner", Icon.EDIT, "Zone, countdown, checklist and deaths");
        put("trap_status", Icon.LIST, "Your trap at a glance");
        put("trap_zone", Icon.CROSSHAIR, "A cue when someone you see is in the zone");
        put("target_card", Icon.PERSON, "Health, armour and distance of who you look at");
        put("minecart_counter", Icon.BOX, "TNT minecarts stacked in one place");
        put("tnt_timers", Icon.BOLT, "Seconds left above lit TNT");
        put("rail_timer", Icon.TIMER, "A countdown you start yourself");
        put("arrow_panel", Icon.EXPORT, "Arrows by kind, and the power of your shot");
        put("trap_kit", Icon.LAYERS, "Totems, pearls, charges and cooldowns");
        put("death_alerts", Icon.SKULL, "Told when a player has died");
        put("phone", Icon.HANDSET, "A real phone in your hand, with apps, games and the web");
        put("web_browser", Icon.GLOBE, "Real web pages inside the game");
        put("web_mini", Icon.WEB_MINI, "Keep watching in a corner while you play");
        put("calls", Icon.CALL, "Messages, voice and video with friends on any server");
        put("call_window", Icon.VIDEO_CAM, "Your friend's picture while you talk");
        put("air_windows", Icon.FLOAT, "Glass windows that stay where you leave them");
        put("vr_mode", Icon.EYE, "A home around you, with every app on glass");
        put("payments", Icon.LIST, "Every payment in and out, searchable");
        put("pay", Icon.EXPORT, "Pick a player, pick an amount, confirm");
        put("pay_tiers", Icon.SPARKLES, "Coins and light when you are paid, bigger with the amount");
        put("auction_host", Icon.BROADCAST, "Your item spins in the air while the bids come in");
        put("gambling", Icon.DISC, "Coin flip, dice and a wheel, with results anyone can check");
        put("gambling_profit", Icon.GAUGE, "What you really won or lost");
        put("auction_hud", Icon.TIMER, "Item, countdown, bid and leader at the top");
        put("giveaway", Icon.BROADCAST, "Your chat types a word, and a show picks the winner");
        put("live_chat", Icon.CHAT, "Twitch, YouTube, TikTok or Minecraft chat, read only");
        put("giveaway_island", Icon.TIMER, "Countdown and entries at the top of the screen");
        put("giveaway_feed", Icon.LIST, "The latest people who joined");
        put("snowy_menus", Icon.SNOWFLAKE, "Snow falls in the menus and settles on them");
        put("winter_menu", Icon.TREE, "The title screen's world turns to snow");
        put("christmas_radio", Icon.BROADCAST, "Christmas songs from sixteen live stations");
        put("christmas_hat", Icon.SPARKLES, "Santa, elf, frost, reindeer or a knitted hat");
        put("garage", Icon.GAUGE, "Six cars, a superbike, a quad and a bicycle to drive");
        put("sparring", Icon.CROSSHAIR, "Fight a Sword, Mace, Pot or UHC bot in your own world");
        put("christmas", Icon.TREE, "Snow, fairy lights, bells and a Santa hat");
        put("halloween", Icon.PUMPKIN, "Pumpkins, bats and a witch's hat");
        put("new_year", Icon.FIREWORK, "Fireworks and a countdown to midnight");
        put("season_countdown", Icon.CALENDAR, "Days left until the next holiday");
        put("weapon_models", Icon.SWORDS, "Swords, bows, shields and tools as detailed 3D models");
    }

    public static Icon icon(Module m) {
        Entry e = ENTRIES.get(m.id());
        if (e != null) {
            return e.icon;
        }
        return m instanceof HudWidget w ? w.icon() : m.category().icon;
    }

    /** The card's one-line description. */
    public static String line(Module m) {
        Entry e = ENTRIES.get(m.id());
        return e != null ? e.line : m.description();
    }

    /** True when every module has its own icon and line (checked by the in-game tests). */
    public static boolean covers(Module m) {
        return ENTRIES.containsKey(m.id());
    }
}
