package dev.aqua.client.gui;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.UiSettings;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Logo;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.gui.home.AccountCard;
import dev.aqua.client.gui.home.HomeGlass;
import dev.aqua.client.gui.home.HomeKit;
import dev.aqua.client.gui.home.HomeScale;
import dev.aqua.client.gui.home.LastPlayed;
import dev.aqua.client.gui.home.Me;
import dev.aqua.client.gui.home.TitleWorld;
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
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Aqua's title screen: a living block world, the logo, wide glass buttons for what Minecraft offers,
 * and everything of Aqua's own in small glass buttons along the bottom. Every control opens the real
 * thing.
 *
 * <p>It extends {@link TitleScreen}, so code that checks for the title screen keeps working. Nothing
 * here needs a world.
 */
public final class AquaTitleScreen extends TitleScreen {
    /** One-shot request to show the vanilla title screen (consumed by the screen-swap mixin). */
    public static boolean vanillaRequested;

    private enum Card { NONE, WALLPAPER, ACCOUNT }

    /** A button of the menu in the middle. */
    private record Button(HomeKit.Item item, float x, float y, float w, float h, boolean round) {}

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    /** Where the character walks: blocks in front of the viewer. */
    private static final float PATH = 6.6f;
    private static boolean opened;

    private final Zones zones = new Zones();
    private final Walker walker = new Walker();
    private final AccountCard accountCard = new AccountCard();
    private final WallpaperCard wallpaperCard = new WallpaperCard();
    private final Spring cardShow = new Spring(0f, Motion.STANDARD);
    private final Spring parX = new Spring(0f, new Motion(0.9f, 1f)), parY = new Spring(0f, new Motion(0.9f, 1f));
    private Card card = Card.NONE;
    private Card shown = Card.NONE;
    private final long openedAt = System.nanoTime();
    @Nullable private LastPlayed last;
    @Nullable private List<HomeKit.Item> items;
    private int focus = -1;
    private float lastYaw = Float.NaN;

    public AquaTitleScreen() {
        super(false, null);
        if (!opened) {
            opened = true;
            TitleWorld.intro();
        }
    }

    /** The buttons in the middle, in reading order (used by the in-game tests too). */
    public List<HomeKit.Item> items() {
        if (items == null) {
            List<HomeKit.Item> l = new ArrayList<>();
            l.add(new HomeKit.Item("Singleplayer", Icon.PERSON, () -> client.setScreen(new SelectWorldScreen(this))));
            l.add(new HomeKit.Item("Multiplayer", Icon.GLOBE, () -> {
                if (!client.isMultiplayerEnabled()) {
                    Aqua.notifications().warn("Multiplayer", "Multiplayer is disabled for this account");
                    return;
                }
                client.setScreen(client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this));
            }));
            l.add(new HomeKit.Item("Minecraft Realms", Icon.GLOBE, () -> client.setScreen(new RealmsMainScreen(this))));
            l.add(new HomeKit.Item("Language", Icon.TRANSLATE, () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager()))));
            l.add(new HomeKit.Item("Options...", Icon.GEAR, () -> client.setScreen(new OptionsScreen(this, client.options))));
            l.add(new HomeKit.Item("Quit Game", Icon.POWER, () -> client.scheduleStop()));
            l.add(new HomeKit.Item("Accessibility", Icon.ACCESSIBILITY, () -> client.setScreen(new AccessibilityOptionsScreen(this, client.options))));
            items = l;
        }
        return items;
    }

    /** The menu's middle column for a screen of this size. */
    private List<Button> buttons(float w, float h) {
        float k = Math.min(1.12f, Math.min(h / 720f, w / 700f));
        float bw = 500 * k, bh = 49 * k, x = (w - bw) / 2f, step = 60 * k, y = h * 0.452f - bh / 2f, low = y + step * 2 + 90 * k, gap = 12 * k, half = (bw - gap) / 2f;
        List<HomeKit.Item> l = items();
        return List.of(new Button(l.get(0), x, y, bw, bh, false), new Button(l.get(1), x, y + step, bw, bh, false), new Button(l.get(2), x, y + step * 2, bw, bh, false),
                new Button(l.get(3), x - gap - bh, low, bh, bh, true), new Button(l.get(4), x, low, half, bh, false),
                new Button(l.get(5), x + half + gap, low, half, bh, false), new Button(l.get(6), x + bw + gap, low, bh, bh, true));
    }

    private void open(Card c) {
        card = card == c ? Card.NONE : c;
        if (card != Card.NONE) {
            shown = card;
        }
    }

    // ------------------------------------------------------------------ for the in-game tests

    /** Middle of one of {@link #items} in GUI units. */
    public float[] itemCenter(int i) {
        HomeScale s = HomeScale.of(width, height);
        Button b = buttons(s.w(), s.h()).get(i);
        return gui(new float[]{b.x + b.w / 2f, b.y + b.h / 2f});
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
        return (System.nanoTime() - openedAt) / 1.0e9f;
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
        logo(ctx, w, h, a);
        menu(ctx, w, h);
        corners(ctx, w, h, in(0.25f, 0.5f));
        Seasons.drawTop(ctx, w, -1, a);
        suggestion(ctx, w, a);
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
                wallpaperCard.draw(ctx, zones, w, h - 92, show, () -> {
                    vanillaRequested = true;
                    client.setScreen(new TitleScreen(false, null));
                });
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
        boolean world = Wallpaper.picture() == Wallpaper.Picture.WORLD;
        float block = world ? TitleWorld.blockAt(PATH) * h : h * 0.104f;
        float a = in(0.1f, 0.6f);
        if (!world) {
            Seasons.drawBehind(ctx, w, h, block, px, pixel(s), a);
        } else {
            Seasons.greet();
        }
        if (Aqua.ui().titleCharacter.on() && !walker.broken()) {
            float minX = w * 0.08f, maxX = w * 0.92f, feet;
            if (world) {
                feet = TitleWorld.groundAt(PATH) * h;
                minX = w * 0.20f;
                maxX = w * 0.80f;
                // The camera turns: the character stays on the spot of grass it stands on.
                float yaw = TitleWorld.yaw();
                if (!Float.isNaN(lastYaw) && !Float.isNaN(walker.x())) {
                    walker.shift(TitleWorld.turned((walker.x() - w / 2f) / h, yaw - lastYaw) * h);
                }
                lastYaw = yaw;
                a *= Math.min(1f, Math.max(0f, TitleWorld.reveal() * 3f - 1f)) * (feet > h * 1.6f ? 0f : 1f);
            } else {
                float at = (Float.isNaN(walker.x()) ? 0f : walker.x() - px * 0.03f * h) / h;
                float ground = Wallpaper.groundY(at, px);
                feet = ground < 0f ? h * 0.93f : ground * h + block * 0.10f;
                lastYaw = Float.NaN;
            }
            walker.update(Anim.delta(), minX, maxX, block, mx, my);
            float dark = Wallpaper.darkness();
            walker.draw(ctx, feet, pixel(s), dark, world ? 1f - 0.42f * dark : 1f, a);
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

    private void logo(DrawContext ctx, float w, float h, float a) {
        UiSettings.Headline what = Aqua.ui().titleHeadline.get();
        float k = Math.min(1.12f, Math.min(h / 720f, w / 700f)), cx = w / 2f, rise = (1f - a) * 14f;
        if (what != UiSettings.Headline.OFF) {
            float cy = h * 0.163f + rise;
            Paint.radial(ctx, cx, cy, 170 * k, Colors.withAlpha(Logo.color(), 0.16f * a));
            Logo.draw(ctx, cx, cy, 138 * k, a);
            dev.aqua.client.season.SnowyMenus.onLogo(ctx, cx, cy, 138 * k, a);
            float wy = h * 0.319f + rise;
            if (what == UiSettings.Headline.CLOCK) {
                R2D.textCentered(ctx, Seasons.now().format(CLOCK), cx, wy, 46 * k, Weight.BOLD, Colors.withAlpha(HomeGlass.TEXT, a));
            } else {
                Logo.word(ctx, cx, wy, 23 * k, a);
            }
        }
        // The days left, on a small pill of its own.
        String season = Seasons.countdown();
        String line = season != null ? season : Seasons.greeting();
        if (line != null) {
            float tw = AquaFont.width(line, 14, Weight.SEMIBOLD) + 30, y = h * 0.319f + 21 * k;
            HomeGlass.pill(ctx, cx - tw / 2f, y, tw, 27 * k, 0f, a);
            R2D.textCentered(ctx, line, cx, y + 13.5f * k, 14 * k, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        }
    }

    private void menu(DrawContext ctx, float w, float h) {
        List<Button> l = buttons(w, h);
        for (int i = 0; i < l.size(); i++) {
            Button b = l.get(i);
            float a = in(0.10f + 0.035f * i, 0.45f), y = b.y + (1f - a) * 12f;
            float hv = Math.max(zones.add("item_" + i, b.x, b.y, b.w, b.h, b.item.action()), focus == i ? 1f : 0f);
            HomeGlass.pill(ctx, b.x, y, b.w, b.h, hv, a);
            if (focus == i) {
                Paint.border(ctx, b.x - 3, y - 3, b.w + 6, b.h + 6, b.h / 2f + 3, 1.5f, Colors.withAlpha(Tokens.gradientEnd(), a));
            }
            if (b.round) {
                float is = b.h * 0.50f;
                R2D.icon(ctx, b.item.icon(), b.x + (b.w - is) / 2f, y + (b.h - is) / 2f, is, Colors.withAlpha(HomeGlass.TEXT, a));
            } else {
                R2D.textCentered(ctx, b.item.label(), b.x + b.w / 2f, y + b.h / 2f, b.h * 0.42f, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
            }
        }
    }

    /** Bottom left: Aqua, you, mods and the last place you played. Bottom right: the scene. Top right: the music. */
    private void corners(DrawContext ctx, float w, float h, float a) {
        float r = 23, y = h - 82, cy = y + r, x = 20;
        float hv = zones.add("aqua", x, y, r * 2, r * 2, () -> client.setScreen(Menus.create(this)));
        HomeGlass.pill(ctx, x, y, r * 2, r * 2, hv, a);
        Logo.draw(ctx, x + r, cy, r * 1.15f, a);
        x += r * 2 + 9;
        hv = zones.add("profile", x, y, r * 2, r * 2, () -> open(Card.ACCOUNT));
        HomeGlass.pill(ctx, x, y, r * 2, r * 2, hv, a);
        Me.face(ctx, x + r - 11, cy - 11, 22, a);
        x += r * 2 + 9;
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu")) {
            hv = zones.add("mods", x, y, r * 2, r * 2, () -> client.setScreen(dev.aqua.client.compat.ModMenuIntegration.modsScreen(this)));
            HomeGlass.pill(ctx, x, y, r * 2, r * 2, hv, a);
            R2D.icon(ctx, Icon.BOX, x + r - 11, cy - 11, 22, Colors.withAlpha(HomeGlass.TEXT, a));
            x += r * 2 + 9;
        }
        // Right: another place, and everything about the background.
        float rx = w - 20 - r * 2;
        if (Wallpaper.picture() == Wallpaper.Picture.WORLD) {
            hv = zones.add("place", rx, y, r * 2, r * 2, TitleWorld::next);
            HomeGlass.pill(ctx, rx, y, r * 2, r * 2, hv, a);
            float grow = TitleWorld.reveal();
            float busy = grow < 1f ? 1f : hv;
            Paint.ring(ctx, rx + r, cy, r - 1, r - 1, 2f, 1f, Colors.withAlpha(Tokens.gradientStart(), 0.9f * busy * a), Colors.withAlpha(Tokens.gradientEnd(), 0.9f * busy * a));
            R2D.icon(ctx, Icon.SPROUT, rx + r - 11, cy - 11, 22, Colors.withAlpha(HomeGlass.TEXT, a));
            rx -= 12;
        } else {
            rx += r * 2;
        }
        float sw = 126;
        rx -= sw;
        hv = zones.add("wallpaper", rx, y, sw, r * 2, () -> open(Card.WALLPAPER));
        Paint.accentPill(ctx, rx, y, sw, r * 2, 0.55f + 0.45f * hv, 0.80f * a);
        R2D.textMid(ctx, "Scene", rx + 22, cy, 18, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        R2D.icon(ctx, Icon.SLIDERS, rx + sw - 41, cy - 10, 20, Colors.withAlpha(HomeGlass.TEXT, a));
        if (last != null) {
            LastPlayed l = last;
            String lead = "Jump back in";
            float lw = AquaFont.width(lead, 14, Weight.MEDIUM), room = rx - x - 90 - lw;
            boolean words = room > 70;
            String name = words ? AquaFont.ellipsize(l.name(), Math.min(220, room), 14, Weight.SEMIBOLD) : "";
            float pw = words ? 44 + lw + 8 + AquaFont.width(name, 14, Weight.SEMIBOLD) + 20 : r * 2;
            hv = zones.add("rejoin", x, y, pw, r * 2, () -> l.join(this));
            HomeGlass.pill(ctx, x, y, pw, r * 2, hv, a);
            R2D.icon(ctx, l.world() ? Icon.PLAY : Icon.GLOBE, x + 16, cy - 8, 16, Colors.withAlpha(HomeGlass.TEXT, a));
            if (words) {
                R2D.textMid(ctx, lead, x + 41, cy, 14, Weight.MEDIUM, Colors.withAlpha(HomeGlass.SOFT, a));
                R2D.textMid(ctx, name, x + 49 + lw, cy, 14, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
            }
        }
        int soft = Colors.withAlpha(HomeGlass.TEXT, 0.62f * a);
        R2D.textMid(ctx, "Minecraft " + SharedConstants.getGameVersion().name() + "  ·  Aqua " + Aqua.VERSION, 22, h - 17, 13.5f, Weight.MEDIUM, soft);
        R2D.textRight(ctx, "Copyright Mojang AB. Do not distribute!", w - 22, h - 17, 13.5f, Weight.MEDIUM, soft);
        MusicPlayer mp = MusicPlayer.get();
        if (mp != null && mp.current() != null) {
            var tr = mp.current();
            String song = AquaFont.ellipsize(tr.title() + (tr.artist().isEmpty() ? "" : " – " + tr.artist()), 220, 14, Weight.MEDIUM);
            float mw = 44 + AquaFont.width(song, 14, Weight.MEDIUM) + 20, mxx = w - 20 - mw;
            hv = zones.add("music", mxx, 18, mw, 38, mp::togglePause);
            HomeGlass.pill(ctx, mxx, 18, mw, 38, hv, a);
            R2D.icon(ctx, mp.isPlaying() ? Icon.PAUSE : Icon.PLAY, mxx + 17, 29, 16, Colors.withAlpha(HomeGlass.TEXT, a));
            R2D.textMid(ctx, song, mxx + 43, 37, 14, Weight.MEDIUM, Colors.withAlpha(HomeGlass.TEXT, a));
        }
    }

    /** Offers the season whose time it is; asked once a year. */
    private void suggestion(DrawContext ctx, float w, float a) {
        SeasonModule s = Seasons.suggestion();
        if (s == null || card != Card.NONE) {
            return;
        }
        float cw = 292, ch = 112, x = w - cw - 14, y = 68 + (1f - a) * 10f;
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
        if (Aqua.ui().titleCharacter.on() && walker.hit(mx, my)) {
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
        int n = items().size();
        switch (input.key()) {
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_RIGHT -> focus = (focus + 1) % n;
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_LEFT -> focus = focus <= 0 ? n - 1 : focus - 1;
            case GLFW.GLFW_KEY_TAB -> focus = (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? (focus <= 0 ? n - 1 : focus - 1) : (focus + 1) % n;
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (focus >= 0) {
                    UiSounds.click(1f);
                    items().get(focus).action().run();
                }
            }
            default -> {
            }
        }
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
    }
}
