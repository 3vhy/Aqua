package dev.aqua.client.gui;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.UiSettings;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.gui.home.AccountCard;
import dev.aqua.client.gui.home.Dock;
import dev.aqua.client.gui.home.GlassText;
import dev.aqua.client.gui.home.HomeGlass;
import dev.aqua.client.gui.home.HomeKit;
import dev.aqua.client.gui.home.HomeScale;
import dev.aqua.client.gui.home.LastPlayed;
import dev.aqua.client.gui.home.Me;
import dev.aqua.client.gui.home.Walker;
import dev.aqua.client.gui.home.Wallpaper;
import dev.aqua.client.gui.home.WallpaperCard;
import dev.aqua.client.gui.home.Zones;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.season.SeasonModule;
import dev.aqua.client.season.Seasons;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Aqua's title screen: a slowly moving wallpaper, your own character walking about on it, a glass
 * menu bar along the top, large glass letters, a way straight back into the last world or server, and
 * a dock with everything else. Every control opens the real thing.
 *
 * <p>It extends {@link TitleScreen}, so code that checks for the title screen keeps working. Nothing
 * here needs a world.
 */
public final class AquaTitleScreen extends TitleScreen {
    /** One-shot request to show the vanilla title screen (consumed by the screen-swap mixin). */
    public static boolean vanillaRequested;

    private enum Card { NONE, WALLPAPER, ACCOUNT }

    private static final float BAR = 34;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private final Dock dock = new Dock();
    private final Zones zones = new Zones();
    private final Walker walker = new Walker();
    private final GlassText headline = new GlassText();
    private final AccountCard accountCard = new AccountCard();
    private final WallpaperCard wallpaperCard = new WallpaperCard();
    private final Spring cardShow = new Spring(0f, Motion.STANDARD);
    private final Spring parX = new Spring(0f, new Motion(0.9f, 1f)), parY = new Spring(0f, new Motion(0.9f, 1f));
    private Card card = Card.NONE;
    private Card shown = Card.NONE;
    private final long opened = System.nanoTime();
    @Nullable private LastPlayed last;
    @Nullable private List<Dock.App> apps;

    public AquaTitleScreen() {
        super(false, null);
    }

    /** The dock's entries, in order (used by the in-game tests too). */
    public List<HomeKit.Item> items() {
        return apps().stream().map(Dock.App::item).toList();
    }

    private List<Dock.App> apps() {
        if (apps == null) {
            List<Dock.App> l = new ArrayList<>();
            l.add(app("Singleplayer", Icon.PERSON, 0xFF6FE07C, 0xFF1FA54B, () -> client.setScreen(new SelectWorldScreen(this))));
            l.add(app("Multiplayer", Icon.GLOBE, 0xFF5CBCFF, 0xFF0A6BF2, () -> {
                if (!client.isMultiplayerEnabled()) {
                    Aqua.notifications().warn("Multiplayer", "Multiplayer is disabled for this account");
                    return;
                }
                client.setScreen(client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this));
            }));
            l.add(app("Accounts", Icon.USER, 0xFFFFC04D, 0xFFFB7A1E, () -> open(Card.ACCOUNT)));
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu")) {
                l.add(app("Mods", Icon.BOX, 0xFF62DDDF, 0xFF1590B4, () -> client.setScreen(dev.aqua.client.compat.ModMenuIntegration.modsScreen(this))));
            }
            l.add(app("Options", Icon.GEAR, 0xFFB4BAC6, 0xFF626A7A, () -> client.setScreen(new OptionsScreen(this, client.options))));
            l.add(new Dock.App(new HomeKit.Item("Aqua", Icon.DROP, () -> client.setScreen(Menus.create(this))), 0xFFFFFFFF, 0xFFD7E4F6, 0xFF1479F5, false));
            l.add(new Dock.App(new HomeKit.Item("Quit", Icon.POWER, () -> client.scheduleStop()), 0xFFFF857B, 0xFFE0352C, 0xFFFFFFFF, true));
            apps = l;
        }
        return apps;
    }

    private static Dock.App app(String label, Icon icon, int top, int bottom, Runnable run) {
        return new Dock.App(new HomeKit.Item(label, icon, run), top, bottom, 0xFFFFFFFF, false);
    }

    private void open(Card c) {
        card = card == c ? Card.NONE : c;
        if (card != Card.NONE) {
            shown = card;
        }
    }

    // ------------------------------------------------------------------ for the in-game tests

    /** Middle of a dock entry in GUI units. */
    public float[] itemCenter(int i) {
        return gui(dock.center(i));
    }

    /** Middle of another control in GUI units, or null while it is not on the screen. */
    @Nullable
    public float[] controlCenter(String id) {
        float[] c = zones.center(id);
        return c == null ? null : gui(c);
    }

    public Walker walker() {
        return walker;
    }

    /** The character's chest in GUI units. */
    public float[] walkerCenter() {
        return gui(new float[]{walker.x(), walker.feet() - walker.block()});
    }

    private float[] gui(float[] c) {
        HomeScale s = HomeScale.of(width, height);
        return new float[]{s.gui(c[0]), s.gui(c[1])};
    }

    // ------------------------------------------------------------------ screen

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void init() {
        // Aqua draws its own controls; vanilla title widgets are intentionally not added.
        last = LastPlayed.get();
    }

    @Override
    public void tick() {
    }

    private float since() {
        return (System.nanoTime() - opened) / 1.0e9f;
    }

    private float in(float delay, float dur) {
        return Motion.reduced() ? 1f : Anim.easeOutCubic(Math.max(0f, Math.min(1f, (since() - delay) / dur)));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // Everything is drawn in render(), where the glass is taken from the finished scene.
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        HomeScale s = HomeScale.of(width, height);
        float[] m = s.mouse(mouseX, mouseY);
        float w = s.w(), h = s.h(), mx = m[0], my = m[1];
        float px = parX.target(Motion.reduced() ? 0f : (mx / w - 0.5f) * 2f).get(), py = parY.target(Motion.reduced() ? 0f : (my / h - 0.5f) * 2f).get();
        if (!Wallpaper.draw(ctx, width, height, px, py)) {
            renderPanoramaBackground(ctx, delta);
            ctx.fill(0, 0, width, height, 0x40000000);
        }
        s.push(ctx);
        scene(ctx, s, w, h, mx, my, px);
        Glass.backdrop(ctx, false);
        float show = cardShow.target(card != Card.NONE).get01();
        boolean covered = card != Card.NONE;
        zones.begin(covered ? -1000 : mx, covered ? -1000 : my);
        float a = in(0.05f, 0.5f);
        headline(ctx, w, h, a);
        menuBar(ctx, w, in(0f, 0.4f));
        Seasons.drawTop(ctx, w, BAR - 1, a);
        suggestion(ctx, w, a);
        dock.draw(ctx, apps(), w, h, covered ? -1000 : mx, covered ? -1000 : my, pixel(s), in(0.1f, 0.5f));
        version(ctx, h, a);
        if (show > 0.01f) {
            ctx.createNewRootLayer();
            if (covered) {
                zones.cover(mx, my);
                zones.add("outside", 0, 0, w, h, () -> card = Card.NONE);
            }
            if (shown == Card.ACCOUNT) {
                R2D.rect(ctx, 0, 0, w, h, Colors.withAlpha(0xFF05070C, 0.35f * show));
                accountCard.draw(ctx, zones, w, h, show, () -> card = Card.NONE);
            } else {
                wallpaperCard.draw(ctx, zones, w, BAR + 8, show);
            }
            if (!covered) {
                // Fading away: no longer clickable.
                zones.begin(mx, my);
            }
        }
        HomeScale.pop(ctx);
    }

    private float pixel(HomeScale s) {
        return s.unit() * Math.max(1, client.getWindow().getScaleFactor());
    }

    /** The ground, what stands on it and who walks on it. */
    private void scene(DrawContext ctx, HomeScale s, float w, float h, float mx, float my, float px) {
        float block = h * 0.104f;
        float a = in(0.1f, 0.6f);
        Seasons.drawBehind(ctx, w, h, block, px, pixel(s), a);
        if (Aqua.ui().titleCharacter.on() && !walker.broken()) {
            float shift = -px * 0.03f * h;
            float minX = w * 0.08f, maxX = w * 0.92f;
            float at = (Float.isNaN(walker.x()) ? 0f : walker.x() + shift) / h;
            float ground = Wallpaper.groundY(at, px);
            if (ground < 0f) {
                // No ground in this picture: along the top of the dock.
                minX = dock.right() > dock.left() ? dock.left() + block * 0.6f : w * 0.25f;
                maxX = dock.right() > dock.left() ? dock.right() - block * 0.6f : w * 0.75f;
            }
            float feet = ground < 0f ? Dock.top(h) + 1f : ground * h + block * 0.10f;
            walker.update(Anim.delta(), minX, maxX, block, mx, my);
            walker.draw(ctx, feet, pixel(s), Wallpaper.darkness(), a);
            bubble(ctx, a);
        }
        Seasons.drawFront(ctx, w, h, a);
    }

    /** A few words next to the character while it waves. */
    private void bubble(DrawContext ctx, float a) {
        float v = walker.waving() * a;
        if (v <= 0.02f) {
            return;
        }
        String season = Seasons.greeting();
        String text = season != null ? season + "!" : "Hi, " + client.getSession().getUsername() + "!";
        float tw = AquaFont.width(text, 14, Weight.SEMIBOLD), bw = tw + 24, bh = 30;
        float x = walker.x() + walker.block() * 0.55f, y = walker.feet() - walker.block() * 2.25f + (1f - v) * 8f;
        Paint.shadow(ctx, x, y, bw, bh, 15, 12, 3, 0.25f * v);
        R2D.round(ctx, x, y, bw, bh, 15, Colors.withAlpha(0xFFFFFFFF, 0.94f * v));
        R2D.circle(ctx, x + 6, y + bh + 1, 4, Colors.withAlpha(0xFFFFFFFF, 0.94f * v));
        R2D.circle(ctx, x - 1, y + bh + 8, 2.2f, Colors.withAlpha(0xFFFFFFFF, 0.94f * v));
        R2D.textCentered(ctx, text, x + bw / 2f, y + bh / 2f, 14, Weight.SEMIBOLD, Colors.withAlpha(0xFF1B2130, v));
    }

    private void headline(DrawContext ctx, float w, float h, float a) {
        UiSettings.Headline what = Aqua.ui().titleHeadline.get();
        LocalDateTime now = Seasons.now();
        float cx = w / 2f, y = h * 0.235f;
        float size = Math.min(h * 0.215f, w * 0.15f);
        if (what != UiSettings.Headline.OFF) {
            headline.draw(ctx, what == UiSettings.Headline.CLOCK ? now.format(CLOCK) : "Aqua", cx, y + (1f - a) * 14f, size, a);
            y += size * 0.5f + 32;
        }
        String season = Seasons.greeting();
        String line = season != null ? season : greeting(now.getHour()) + ", " + client.getSession().getUsername();
        HomeGlass.onPicture(ctx, line, cx, y, 18, Weight.SEMIBOLD, a);
        String extra = Seasons.countdown();
        if (extra != null) {
            HomeGlass.onPicture(ctx, extra, cx, y + 23, 14, Weight.MEDIUM, 0.9f * a);
            y += 20;
        }
        if (last != null) {
            LastPlayed l = last;
            String name = AquaFont.ellipsize(l.name(), 260, 14, Weight.SEMIBOLD);
            String lead = "Jump back in";
            float lw = AquaFont.width(lead, 14, Weight.REGULAR), nw = AquaFont.width(name, 14, Weight.SEMIBOLD);
            float pw = 18 + 16 + 10 + lw + 8 + nw + 20, x = cx - pw / 2f, py = y + 26;
            float hv = zones.add("rejoin", x, py, pw, 38, () -> l.join(this));
            HomeGlass.panel(ctx, x, py, pw, 38, 19, 0.45f - 0.2f * hv, a);
            Seasons.drawEdge(ctx, x, py, pw, 19, a);
            R2D.round(ctx, x, py, pw, 38, 19, Colors.withAlpha(0xFFFFFF, 0.12f * hv * a));
            R2D.icon(ctx, l.world() ? Icon.PLAY : Icon.GLOBE, x + 18, py + 11, 16, Colors.withAlpha(HomeGlass.TEXT, a));
            R2D.textMid(ctx, lead, x + 44, py + 19, 14, Weight.REGULAR, Colors.withAlpha(HomeGlass.SOFT, a));
            R2D.textMid(ctx, name, x + 52 + lw, py + 19, 14, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        }
    }

    /** Offers the season whose time it is; asked once a year. */
    private void suggestion(DrawContext ctx, float w, float a) {
        SeasonModule s = Seasons.suggestion();
        if (s == null || card != Card.NONE) {
            return;
        }
        float cw = 292, ch = 112, x = w - cw - 14, y = BAR + 14 + (1f - a) * 10f;
        HomeGlass.panel(ctx, x, y, cw, ch, 18, 0.5f, a);
        HomeGlass.tile(ctx, s.icon(), x + 14, y + 14, 38, Math.round(22 * pixel(HomeScale.of(width, height))), 0xFF5AB1FF, 0xFF1F6FEB, 0xFFFFFFFF, 0f, a);
        R2D.textMid(ctx, s.name(), x + 64, y + 24, 15, Weight.BOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        R2D.textMid(ctx, AquaFont.ellipsize(s.invitation(), cw - 78, 12.5f, Weight.REGULAR), x + 64, y + 43, 12.5f, Weight.REGULAR, Colors.withAlpha(HomeGlass.SOFT, a));
        float bw = (cw - 28 - 8) / 2f, by = y + ch - 44;
        HomeGlass.chip(ctx, x + 14, by, bw, 30, 15, zones.add("season_no", x + 14, by, bw, 30, () -> Seasons.turnDown(s)), 0f, a);
        R2D.textCentered(ctx, "Not now", x + 14 + bw / 2f, by + 15, 13, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        HomeGlass.chip(ctx, x + 22 + bw, by, bw, 30, 15, zones.add("season_yes", x + 22 + bw, by, bw, 30, () -> s.setEnabled(true, false)), 1f, a);
        R2D.textCentered(ctx, "Turn on", x + 22 + bw * 1.5f, by + 15, 13, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
    }

    private static String greeting(int hour) {
        return hour < 5 ? "Good night" : hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
    }

    // ------------------------------------------------------------------ menu bar

    private void menuBar(DrawContext ctx, float w, float a) {
        float y = (a - 1f) * BAR;
        HomeGlass.sheet(ctx, -2, y - 2, w + 4, BAR + 2, 0, 0.35f, a);
        float x = 14;
        float hv = zones.add("aqua", x - 6, 3, 34 + AquaFont.width("Aqua", 14, Weight.BOLD), BAR - 6, () -> client.setScreen(Menus.create(this)));
        hoverPill(ctx, x - 6, y, 34 + AquaFont.width("Aqua", 14, Weight.BOLD), hv, a);
        R2D.icon(ctx, Icon.DROP, x, y + BAR / 2f - 8, 16, Colors.withAlpha(HomeGlass.TEXT, a));
        R2D.textMid(ctx, "Aqua", x + 21, y + BAR / 2f, 14, Weight.BOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        x += 34 + AquaFont.width("Aqua", 14, Weight.BOLD) + 4;
        x = barText(ctx, "language", "Language", x, y, a, () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager())));
        x = barText(ctx, "accessibility", "Accessibility", x, y, a, () -> client.setScreen(new AccessibilityOptionsScreen(this, client.options)));
        barText(ctx, "vanilla", "Vanilla menu", x, y, a, () -> {
            vanillaRequested = true;
            client.setScreen(new TitleScreen(false, null));
        });
        // Right side, from the edge inwards: clock, you, wallpaper, music.
        LocalDateTime now = Seasons.now();
        String time = now.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())) + "   " + now.format(CLOCK);
        float r = w - 14;
        R2D.textRight(ctx, time, r, y + BAR / 2f, 14, Weight.MEDIUM, Colors.withAlpha(HomeGlass.TEXT, a));
        r -= AquaFont.width(time, 14, Weight.MEDIUM) + 14;
        String name = AquaFont.ellipsize(client.getSession().getUsername(), 130, 14, Weight.MEDIUM);
        float pw = 18 + 7 + AquaFont.width(name, 14, Weight.MEDIUM) + 16;
        r -= pw;
        hoverPill(ctx, r, y, pw, zones.add("profile", r, 3, pw, BAR - 6, () -> open(Card.ACCOUNT)), a);
        Me.face(ctx, r + 8, y + BAR / 2f - 9, 18, a);
        R2D.textMid(ctx, name, r + 33, y + BAR / 2f, 14, Weight.MEDIUM, Colors.withAlpha(HomeGlass.TEXT, a));
        r -= 38;
        hoverPill(ctx, r, y, 34, Math.max(card == Card.WALLPAPER ? 1f : 0f, zones.add("wallpaper", r, 3, 34, BAR - 6, () -> open(Card.WALLPAPER))), a);
        R2D.icon(ctx, Icon.PALETTE, r + 9, y + BAR / 2f - 8, 16, Colors.withAlpha(HomeGlass.TEXT, a));
        MusicPlayer mp = MusicPlayer.get();
        if (mp != null && mp.current() != null) {
            var tr = mp.current();
            String song = AquaFont.ellipsize(tr.title() + (tr.artist().isEmpty() ? "" : " – " + tr.artist()), 190, 13, Weight.MEDIUM);
            float mw = 16 + 7 + AquaFont.width(song, 13, Weight.MEDIUM) + 16;
            r -= mw + 4;
            hoverPill(ctx, r, y, mw, zones.add("music", r, 3, mw, BAR - 6, mp::togglePause), a);
            R2D.icon(ctx, mp.isPlaying() ? Icon.PAUSE : Icon.PLAY, r + 8, y + BAR / 2f - 7, 14, Colors.withAlpha(HomeGlass.TEXT, a));
            R2D.textMid(ctx, song, r + 29, y + BAR / 2f, 13, Weight.MEDIUM, Colors.withAlpha(HomeGlass.SOFT, a));
        }
    }

    private static void hoverPill(DrawContext ctx, float x, float y, float w, float hover, float a) {
        if (hover > 0.01f) {
            R2D.round(ctx, x, y + 4, w, BAR - 8, 7, Colors.withAlpha(0xFFFFFF, 0.18f * hover * a));
        }
    }

    private float barText(DrawContext ctx, String id, String text, float x, float y, float a, Runnable run) {
        float tw = AquaFont.width(text, 14, Weight.MEDIUM);
        hoverPill(ctx, x, y, tw + 18, zones.add(id, x, 3, tw + 18, BAR - 6, run), a);
        R2D.textMid(ctx, text, x + 9, y + BAR / 2f, 14, Weight.MEDIUM, Colors.withAlpha(HomeGlass.TEXT, a));
        return x + tw + 18;
    }

    private void version(DrawContext ctx, float h, float a) {
        int c = Colors.withAlpha(HomeGlass.TEXT, 0.72f * a);
        R2D.text(ctx, "Minecraft " + SharedConstants.getGameVersion().name(), 16, h - 42, 13, Weight.REGULAR, c);
        R2D.text(ctx, "Aqua " + Aqua.VERSION, 16, h - 25, 13, Weight.REGULAR, c);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return true;
        }
        HomeScale s = HomeScale.of(width, height);
        float mx = s.of(click.x()), my = s.of(click.y());
        if (zones.click(mx, my) || card != Card.NONE) {
            return true;
        }
        int i = dock.hit(mx, my);
        if (i >= 0) {
            Dock.run(apps().get(i).item());
        } else if (Aqua.ui().titleCharacter.on() && walker.hit(mx, my)) {
            UiSounds.click(1.3f);
            walker.jump();
        } else if (Aqua.ui().titleCharacter.on() && my > s.h() * 0.55f && !Motion.reduced()) {
            // A click on the ground calls the character over.
            walker.call(mx);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (card != Card.NONE) {
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                card = Card.NONE;
            }
            return true;
        }
        dock.key(apps(), input.key());
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        return true;
    }

    @Override
    public void removed() {
        super.removed();
        walker.close();
        headline.close();
    }
}
