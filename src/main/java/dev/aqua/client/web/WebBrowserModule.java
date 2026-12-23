package dev.aqua.client.web;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;


import java.util.List;

/** Settings of the in-game browser, and the key that opens it. */
public final class WebBrowserModule extends Module {
    /** Where typed words are searched. */
    public enum Search implements EnumSetting.Displayable {
        GOOGLE("Google", "https://www.google.com/search?q="),
        DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
        BING("Bing", "https://www.bing.com/search?q=");

        final String label;
        final String url;

        Search(String label, String url) {
            this.label = label;
            this.url = url;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public final KeySetting openKey = add(new KeySetting("open_key", "Open key"));
    public final StringSetting home = add(new StringSetting("home", "Home page", "", 300));
    public final EnumSetting<Search> search = add(new EnumSetting<>("search", "Search with", Search.GOOGLE));
    public final NumberSetting volume = add(new NumberSetting("volume", "Volume", 100, 0, 100, 5).unit("%"));
    public final BoolSetting darkPages = add(new BoolSetting("dark_pages", "Dark pages", true));
    public final NumberSetting frameRate = add(new NumberSetting("frame_rate", "Pictures per second", 30, 10, 60, 5));
    public final BoolSetting sharp = add(new BoolSetting("sharp", "Sharp pages", true));
    public final BoolSetting history = add(new BoolSetting("history", "Keep history", true));
    public final NumberSetting idleMinutes = add(new NumberSetting("idle_minutes", "Stop when unused after", 3, 1, 30, 1).unit(" min"));
    public final BoolSetting localAddresses = add(new BoolSetting("local_addresses", "Home network addresses", false));
    public final StringSetting browserPath = add(new StringSetting("browser_path", "Browser program", "", 400));

    public WebBrowserModule() {
        super("web_browser", "Web Browser", "Real web pages in game. Uses the Chrome, Edge, Brave or Chromium on this computer, without a window and "
                        + "with its own separate profile. It goes online only while you have a page open.",
                Category.PHONE, true, "internet", "google", "youtube", "tiktok", "instagram", "web", "chrome", "edge", "url", "video");
        hideFromModuleList();
        home.describe("Opened by the home button. Empty shows your bookmarks");
        darkPages.describe("Asks sites for their dark look");
        frameRate.describe("More is smoother and uses more of your processor");
        sharp.describe("Draws pages at your screen's full resolution. Off is faster");
        history.describe("Kept in config/aqua/browser.json on this computer");
        localAddresses.describe("Lets pages open addresses on this computer and your home network, such as your router");
        browserPath.describe("Leave empty to find it automatically");
        volume.describe("For everything pages play");
        add(new ActionSetting("open", "Browser", "Open", () -> mc.execute(WebScreen::open)));
        add(new ActionSetting("sign_in", "Sign in to sites", "Open window", () -> WebEngine.openSignInWindow("https://www.google.com")))
                .describe("Opens the same profile in an ordinary window. Sign in there yourself, close it, and in-game pages stay signed in");
        add(new ActionSetting("clear_data", "Cookies and sign-ins", "Delete", WebEngine::clearData));
    }

    public static void addTo(List<Module> m) {
        m.add(new WebBrowserModule());
        m.add(new WebMini());
    }

    private double lastVolume = 100;
    private boolean lastDark = true;

    @Override
    public void onTick() {
        WebAddress.searchUrl = search.get().url;
        WebAddress.allowLocal = localAddresses.on();
        if (lastVolume != volume.d() || lastDark != darkPages.on()) {
            lastVolume = volume.d();
            lastDark = darkPages.on();
            WebEngine.settingsChanged();
        }
    }

    @Override
    public void onKeySetting(KeySetting key) {
        if (key == openKey) {
            WebScreen.open();
        }
    }
}
