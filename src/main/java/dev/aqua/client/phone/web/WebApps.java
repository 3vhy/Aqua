package dev.aqua.client.phone.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.os.PhoneData;
import dev.aqua.client.phone.os.PhoneOs;

import java.util.List;
import java.util.Locale;

/** Websites as apps: the ones that come with the phone and the ones you add. */
public final class WebApps {
    record Site(String id, String name, String url, SiteArt art, boolean dark, boolean videos, boolean rawDrag) {}

    private static final List<Site> SITES = List.of(
            new Site("youtube", "YouTube", "https://m.youtube.com/", SiteArt.VIDEO, false, false, false),
            new Site("shorts", "Shorts", "https://m.youtube.com/shorts", SiteArt.SHORT, true, true, false),
            new Site("tiktok", "TikTok", "https://www.tiktok.com/", SiteArt.DANCE, true, true, false),
            new Site("instagram", "Instagram", "https://www.instagram.com/", SiteArt.PHOTO, false, false, false),
            new Site("google", "Google", "https://www.google.com/", SiteArt.SEARCH, false, false, false),
            new Site("maps", "Maps", "https://www.google.com/maps", SiteArt.MAP, false, false, true),
            new Site("discord", "Discord", "https://discord.com/app", SiteArt.CHAT, true, false, false),
            new Site("twitch", "Twitch", "https://m.twitch.tv/", SiteArt.LIVE, true, false, false),
            new Site("reddit", "Reddit", "https://www.reddit.com/", SiteArt.BOARD, false, false, false),
            new Site("wikipedia", "Wikipedia", "https://en.m.wikipedia.org/", SiteArt.WIKI, false, false, false),
            new Site("mcwiki", "Minecraft Wiki", "https://minecraft.wiki/", SiteArt.BLOCK, false, false, false));

    private static final int[] COLORS = {0xFF3478F6, 0xFFFF9F0A, 0xFF34A853, 0xFFAF52DE, 0xFFFF375F, 0xFF30B0C7, 0xFF8E6E53, 0xFF5E5CE6};
    static final int MAX = 40;

    private WebApps() {}

    public static void register() {
        for (Site s : SITES) {
            PhoneApps.register(new WebApp(s.id, s.name, s.url, s.art, 0, s.dark, s.videos, s.rawDrag));
        }
        for (JsonElement e : PhoneData.list("sites")) {
            if (e.isJsonObject()) {
                JsonObject o = e.getAsJsonObject();
                String id = PhoneData.text(o, "id", "");
                if (id.startsWith("site_")) {
                    PhoneApps.register(app(id, PhoneData.text(o, "name", "Site"), PhoneData.text(o, "url", "https://www.google.com/")));
                }
            }
        }
    }

    private static PhoneApp app(String id, String name, String url) {
        return new WebApp(id, name, url, SiteArt.LETTER, COLORS[Math.floorMod(PhoneWeb.host(url).hashCode(), COLORS.length)], false, false, false);
    }

    /** Puts any website on the home screen. Returns its app id, or null when there are too many. */
    public static String add(String name, String address) {
        if (PhoneData.list("sites").size() >= MAX) {
            return null;
        }
        String url = PhoneWeb.address(address);
        String n = name.isBlank() ? PhoneWeb.host(url) : name.trim();
        if (n.length() > 24) {
            n = n.substring(0, 24).trim();
        }
        String id = "site_" + Long.toString(System.currentTimeMillis(), 36).toLowerCase(Locale.ROOT);
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("name", n);
        o.addProperty("url", url);
        PhoneData.list("sites").add(o);
        PhoneData.changed();
        PhoneApps.register(app(id, n, url));
        return id;
    }

    public static boolean removable(String id) {
        return id.startsWith("site_");
    }

    public static void remove(String id) {
        PhoneApps.unregister(id);
        var l = PhoneData.list("sites");
        for (int i = l.size() - 1; i >= 0; i--) {
            if (l.get(i).isJsonObject() && id.equals(PhoneData.text(l.get(i).getAsJsonObject(), "id", ""))) {
                l.remove(i);
            }
        }
        PhoneData.changed();
    }

    /** Opens an address or a search in the browser app. */
    public static void browse(String query) {
        PhoneOs.get().open("browser");
        if (PhoneApps.byId("browser") instanceof BrowserApp b) {
            b.openTab(PhoneWeb.address(query));
        }
    }
}
