package dev.aqua.client.gui;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.home.HomeGlass;
import dev.aqua.client.gui.home.HomeKit;
import dev.aqua.client.gui.home.HomeScale;
import dev.aqua.client.gui.home.Me;
import dev.aqua.client.gui.home.Zones;
import dev.aqua.client.hud.editor.HudEditorScreen;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.season.Seasons;
import dev.aqua.client.util.Session;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.TranslatableTextContent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Aqua's pause menu: the game softly blurred behind, a slim menu bar on top, a glass card with the menu
 * and, next to it, where you are, what is playing and your quick switches.
 *
 * <p>Underneath it is the vanilla pause menu. Vanilla builds its buttons (and other mods add theirs,
 * such as Mod Menu's), and each row of the card presses the real button, so Open to LAN only shows
 * when it is available, Disconnect / Save and Quit behave exactly as in vanilla, and mod buttons keep
 * working. Escape resumes at once. It extends {@link GameMenuScreen}, so code that checks for the
 * pause menu keeps working.
 */
public final class AquaPauseScreen extends GameMenuScreen {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final float BAR = 34, LEFT = 380, RIGHT = 330, GAP = 18, PAD = 12;

    private final Zones zones = new Zones();
    private final long opened = System.nanoTime();
    private int keyboard = -1;
    private final List<ClickableWidget> buttons = new ArrayList<>();
    private final List<HomeKit.Item> items = new ArrayList<>();
    private boolean laidOut;
    /** Modules set to "In pause menu" (starred), as quick switches. */
    private final List<Module> quick = new ArrayList<>();

    public AquaPauseScreen(boolean showMenu) {
        super(showMenu);
    }

    @Override
    protected void init() {
        super.init();
        // Other mods add their buttons after init, so the list is made on the first frame.
        laidOut = false;
    }

    /** The vanilla (and mod) buttons behind the list (used by the in-game tests). */
    public List<ClickableWidget> menuButtons() {
        if (!laidOut) {
            layout();
        }
        return buttons;
    }

    /** The entries of the list, in order (used by the in-game tests). */
    public List<HomeKit.Item> items() {
        if (!laidOut) {
            layout();
        }
        return items;
    }

    /** The middle of entry {@code i} of the list, in GUI units (used by the in-game tests). */
    public float[] itemCenter(int i) {
        return controlCenter("item" + i);
    }

    /** The middle of a control in GUI units, or null when it isn't shown (used by the in-game tests). */
    @Nullable
    public float[] controlCenter(String id) {
        float[] c = zones.center(id);
        HomeScale s = HomeScale.of(width, height);
        return c == null ? null : new float[]{s.gui(c[0]), s.gui(c[1])};
    }

    /** Ids of the modules shown as quick switches (used by the in-game tests). */
    public List<String> quickToggleIds() {
        if (!laidOut) {
            layout();
        }
        return quick.stream().map(Module::id).toList();
    }

    @Nullable
    private static String key(ClickableWidget w) {
        return w.getMessage().getContent() instanceof TranslatableTextContent t ? t.getKey() : null;
    }

    private void layout() {
        laidOut = true;
        buttons.clear();
        items.clear();
        quick.clear();
        for (Module m : Aqua.modules().all()) {
            if (Aqua.ui().isStarred(m.id())) {
                quick.add(m);
            }
        }
        for (Element e : children()) {
            if (e instanceof ClickableWidget w && !(e instanceof TextWidget)) {
                buttons.add(w);
                // Hidden: the list below presses them instead.
                w.visible = false;
            } else if (e instanceof TextWidget tw) {
                tw.visible = false;
            }
        }
        buttons.sort(Comparator.comparingInt(ClickableWidget::getY).thenComparingInt(ClickableWidget::getX));
        ClickableWidget resume = null, advancements = null, stats = null, options = null, lan = null, exit = null;
        List<ClickableWidget> others = new ArrayList<>();
        for (ClickableWidget w : buttons) {
            String k = key(w);
            if (k == null) {
                others.add(w);
                continue;
            }
            switch (k) {
                case "menu.returnToGame" -> resume = w;
                case "gui.advancements" -> advancements = w;
                case "gui.stats" -> stats = w;
                case "menu.options" -> options = w;
                case "menu.shareToLan" -> lan = w;
                case "menu.disconnect", "menu.returnToMenu" -> exit = w;
                case "menu.sendFeedback", "menu.reportBugs", "menu.feedback" -> {
                    // Links to minecraft.net: left out of the list.
                }
                default -> others.add(w);
            }
        }
        if (resume != null) {
            items.add(press("Resume Game", Icon.PLAY, resume));
        } else {
            items.add(new HomeKit.Item("Resume Game", Icon.PLAY, () -> client.setScreen(null)));
        }
        if (advancements != null) {
            items.add(press("Advancements", Icon.STAR, advancements));
        }
        if (stats != null) {
            items.add(press("Statistics", Icon.LIST, stats));
        }
        if (options != null) {
            items.add(press("Options", Icon.GEAR, options));
        }
        items.add(new HomeKit.Item("Aqua Settings", Icon.DROP, () -> client.setScreen(Menus.create(this))));
        items.add(new HomeKit.Item("HUD Editor", Icon.MOVE, () -> client.setScreen(new HudEditorScreen(this))));
        for (ClickableWidget w : others) {
            String label = w.getMessage().getString();
            if (!label.isBlank()) {
                items.add(press(label, Icon.BOX, w));
            }
        }
        if (lan != null && lan.active) {
            items.add(press("Open to LAN", Icon.WIFI, lan));
        }
        if (exit != null) {
            boolean quit = "menu.returnToMenu".equals(key(exit));
            items.add(press(quit ? "Save & Quit" : "Disconnect", Icon.POWER, exit));
        }
    }

    private static HomeKit.Item press(String label, Icon icon, ClickableWidget w) {
        return new HomeKit.Item(label, icon, () -> {
            if (w instanceof PressableWidget p && w.active) {
                p.onPress(new KeyInput(GLFW.GLFW_KEY_ENTER, 0, 0));
            }
        });
    }

    /** The blur taken behind the glass is of the finished background, so all of it is drawn here. */
    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        if (shouldShowMenu()) {
            ctx.fill(0, 0, width, height, Colors.withAlpha(0xFF080B12, 0.22f * in(0f, 0.2f)));
        }
    }

    private float in(float delay, float dur) {
        float t = (System.nanoTime() - opened) / 1.0e9f;
        return Anim.easeOutCubic(Math.max(0f, Math.min(1f, (t - delay) / dur)));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (!laidOut) {
            layout();
        }
        if (!shouldShowMenu()) {
            float s = 12f;
            AquaFont.draw(ctx, "Game paused", (width - AquaFont.width("Game paused", s, Weight.BOLD)) / 2f, 12, s, Weight.BOLD, 0xFFFFFFFF);
            return;
        }
        HomeScale s = HomeScale.of(width, height);
        float[] m = s.mouse(mouseX, mouseY);
        float w = s.w(), h = s.h(), a = in(0f, 0.22f);
        s.push(ctx);
        Seasons.drawFront(ctx, w, h, 0.8f * a);
        Glass.backdrop(ctx, false);
        zones.begin(m[0], m[1]);
        menuBar(ctx, w, a);
        Seasons.drawTop(ctx, w, BAR - 1, a);

        float rise = (1f - a) * 12f;
        float room = h - BAR - 2 * 34;
        // Rows give way when other mods add many buttons.
        float row = Math.min(46f, (room - 2 * PAD - 10) / items.size());
        float cardH = 2 * PAD + 10 + row * items.size();
        float side = sideHeight(room);
        float x = (w - LEFT - GAP - RIGHT) / 2f;
        float top = BAR + (h - BAR) / 2f;
        menu(ctx, x, top - cardH / 2f + rise, cardH, row, s, a);
        side(ctx, x + LEFT + GAP, top - Math.max(side, cardH) / 2f + rise, room, s, in(0.05f, 0.25f));
        HomeScale.pop(ctx);
    }

    private float px(HomeScale s) {
        return s.unit() * Math.max(1, client.getWindow().getScaleFactor());
    }

    private static int[] colors(Icon i) {
        return switch (i) {
            case PLAY -> new int[]{0xFF66DD7E, 0xFF22A447};
            case STAR -> new int[]{0xFFFFCB5C, 0xFFF29A1A};
            case LIST -> new int[]{0xFF6FC6FF, 0xFF1F7BEA};
            case GEAR -> new int[]{0xFFABB1BD, 0xFF6A707D};
            case DROP -> new int[]{0xFF5BC8FF, 0xFF1479F5};
            case MOVE -> new int[]{0xFF5FE0D2, 0xFF14A098};
            case WIFI -> new int[]{0xFF8C9BFF, 0xFF4E5BE0};
            case POWER -> new int[]{0xFFFF857B, 0xFFE0352C};
            default -> new int[]{0xFF8E97A8, 0xFF565E6E};
        };
    }

    private void menu(DrawContext ctx, float x, float y, float h, float row, HomeScale s, float a) {
        HomeGlass.panel(ctx, x, y, LEFT, h, 24, 0.42f, a);
        Seasons.drawEdge(ctx, x, y, LEFT, 24, a);
        float ry = y + PAD;
        float tile = Math.min(28f, row - 6), text = Math.min(15.5f, row * 0.44f);
        int atlas = Math.max(8, Math.round(28 * 0.54f * px(s)));
        for (int i = 0; i < items.size(); i++) {
            HomeKit.Item it = items.get(i);
            if (i > 0 && i == items.size() - 1) {
                R2D.rect(ctx, x + PAD + 10, ry + 4.5f, LEFT - 2 * PAD - 20, 1, Colors.withAlpha(0xFFFFFF, 0.16f * a));
                ry += 10;
            }
            float hv = Math.max(zones.add("item" + i, x + PAD, ry, LEFT - 2 * PAD, row, it.action()), i == keyboard ? 1f : 0f);
            float gap = row > 34 ? 2f : 0.5f;
            if (hv > 0.01f) {
                HomeGlass.chip(ctx, x + PAD, ry + gap, LEFT - 2 * PAD, row - 2 * gap, Math.min(13f, row / 2.6f), hv, 0f, a * hv);
            }
            if (i == keyboard) {
                R2D.outline(ctx, x + PAD, ry + gap, LEFT - 2 * PAD, row - 2 * gap, Math.min(13f, row / 2.6f), 1.5f, Colors.withAlpha(0xFFFFFF, 0.8f * a));
            }
            int[] c = colors(it.icon());
            HomeGlass.tile(ctx, it.icon(), x + PAD + 10, ry + (row - tile) / 2f, tile, atlas, c[0], c[1], 0xFFFFFFFF, hv, a);
            R2D.textMid(ctx, AquaFont.ellipsize(it.label(), LEFT - 2 * PAD - tile - 60, text, Weight.SEMIBOLD), x + PAD + 10 + tile + 13, ry + row / 2f, text, Weight.SEMIBOLD,
                    Colors.withAlpha(HomeGlass.TEXT, a));
            if (i == 0 && row > 26) {
                R2D.textRight(ctx, "Esc", x + LEFT - PAD - 14, ry + row / 2f, 12.5f, Weight.MEDIUM, Colors.withAlpha(HomeGlass.SOFT, 0.75f * a));
            }
            ry += row;
        }
    }

    // ------------------------------------------------------------------ the right column

    private static boolean playing() {
        MusicPlayer mp = MusicPlayer.get();
        return mp != null && mp.current() != null;
    }

    /** Height of a quick switch; they give way when there are many. */
    private float quickRow(float room) {
        int rows = (quick.size() + 1) / 2;
        float free = room - 84 - GAP - (playing() ? 112 + GAP : 0) - 50;
        return Math.min(44f, free / Math.max(1, rows));
    }

    private float sideHeight(float room) {
        float h = 84 + (playing() ? GAP + 112 : 0);
        return quick.isEmpty() ? h : h + GAP + 50 + quickRow(room) * ((quick.size() + 1) / 2);
    }

    private void side(DrawContext ctx, float x, float y, float room, HomeScale s, float a) {
        String where = client.isIntegratedServerRunning() && client.getServer() != null ? client.getServer().getSaveProperties().getLevelName()
                : client.getCurrentServerEntry() != null ? client.getCurrentServerEntry().address : "Multiplayer";
        String kind = client.isIntegratedServerRunning() ? "Singleplayer" : "Multiplayer";
        String time = Session.durationMs() >= 0 ? "  ·  " + Session.format(Session.durationMs()) + " played" : "";
        HomeGlass.panel(ctx, x, y, RIGHT, 84, 22, 0.42f, a);
        Seasons.drawEdge(ctx, x, y, RIGHT, 22, a);
        Me.face(ctx, x + 18, y + 18, 48, a);
        R2D.textMid(ctx, AquaFont.ellipsize(where, RIGHT - 100, 16, Weight.BOLD), x + 80, y + 32, 16, Weight.BOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        R2D.textMid(ctx, AquaFont.ellipsize(kind + time, RIGHT - 100, 13, Weight.REGULAR), x + 80, y + 54, 13, Weight.REGULAR, Colors.withAlpha(HomeGlass.SOFT, a));
        y += 84 + GAP;
        if (playing()) {
            music(ctx, x, y, a);
            y += 112 + GAP;
        }
        if (!quick.isEmpty()) {
            switches(ctx, x, y, quickRow(room), a);
        }
    }

    private void music(DrawContext ctx, float x, float y, float a) {
        MusicPlayer mp = MusicPlayer.get();
        var tr = mp.current();
        HomeGlass.panel(ctx, x, y, RIGHT, 112, 22, 0.42f, a);
        Seasons.drawEdge(ctx, x, y, RIGHT, 22, a);
        var cover = mp.cover();
        if (cover != null) {
            R2D.texture(ctx, cover, x + 16, y + 16, 44, 44, Colors.withAlpha(0xFFFFFF, a));
        } else {
            HomeGlass.tile(ctx, Icon.NOTE, x + 16, y + 16, 44, Math.max(8, Math.round(44 * 0.54f * px(HomeScale.of(width, height)))), 0xFFFF7D9C, 0xFFE8345F, 0xFFFFFFFF, 0f, a);
        }
        boolean named = !tr.artist().isEmpty();
        R2D.textMid(ctx, AquaFont.ellipsize(tr.title(), RIGHT - 92, 14.5f, Weight.SEMIBOLD), x + 74, y + (named ? 29 : 38), 14.5f, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        if (named) {
            R2D.textMid(ctx, AquaFont.ellipsize(tr.artist(), RIGHT - 92, 13, Weight.REGULAR), x + 74, y + 48, 13, Weight.REGULAR, Colors.withAlpha(HomeGlass.SOFT, a));
        }
        round(ctx, "music_previous", Icon.PREV, x + RIGHT / 2f - 50, y + 86, 16, a, mp::previous);
        round(ctx, "music_play", mp.isPlaying() ? Icon.PAUSE : Icon.PLAY, x + RIGHT / 2f, y + 86, 18, a, mp::togglePause);
        round(ctx, "music_next", Icon.NEXT, x + RIGHT / 2f + 50, y + 86, 16, a, mp::next);
    }

    private void round(DrawContext ctx, String id, Icon icon, float cx, float cy, float r, float a, Runnable run) {
        float hv = zones.add(id, cx - r, cy - r, 2 * r, 2 * r, run);
        HomeGlass.chip(ctx, cx - r, cy - r, 2 * r, 2 * r, r, hv, 0f, a);
        R2D.icon(ctx, icon, cx - 7, cy - 7, 14, Colors.withAlpha(HomeGlass.TEXT, a));
    }

    /** Starred modules, two in a row; lit when on. */
    private void switches(DrawContext ctx, float x, float y, float row, float a) {
        int rows = (quick.size() + 1) / 2;
        HomeGlass.panel(ctx, x, y, RIGHT, 50 + row * rows, 22, 0.42f, a);
        Seasons.drawEdge(ctx, x, y, RIGHT, 22, a);
        R2D.textMid(ctx, "Quick switches", x + 18, y + 22, 13, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.SOFT, a));
        float cw = (RIGHT - 2 * 14 - 8) / 2f, ch = row - Math.min(8f, row * 0.18f), size = Math.min(13f, ch * 0.42f);
        for (int i = 0; i < quick.size(); i++) {
            Module m = quick.get(i);
            float cx = x + 14 + (i % 2) * (cw + 8), cy = y + 40 + (i / 2) * row;
            float hv = zones.add("quick_" + m.id(), cx, cy, cw, ch, m::toggle);
            HomeGlass.chip(ctx, cx, cy, cw, ch, Math.min(12f, ch / 2f), hv, m.isEnabled() ? 1f : 0f, a);
            R2D.textCentered(ctx, AquaFont.ellipsize(m.name(), cw - 16, size, Weight.SEMIBOLD), cx + cw / 2f, cy + ch / 2f, size, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        }
    }

    private void menuBar(DrawContext ctx, float w, float a) {
        float y = (a - 1f) * BAR, mid = y + BAR / 2f;
        HomeGlass.sheet(ctx, -2, y - 2, w + 4, BAR + 2, 0, 0.35f, a);
        R2D.icon(ctx, Icon.DROP, 14, mid - 8, 16, Colors.withAlpha(HomeGlass.TEXT, a));
        R2D.textMid(ctx, "Aqua", 35, mid, 14, Weight.BOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        R2D.textMid(ctx, "Game menu", 35 + AquaFont.width("Aqua", 14, Weight.BOLD) + 18, mid, 14, Weight.MEDIUM, Colors.withAlpha(HomeGlass.SOFT, a));
        LocalDateTime now = Seasons.now();
        String time = now.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())) + "   " + now.format(CLOCK);
        R2D.textRight(ctx, time, w - 14, mid, 14, Weight.MEDIUM, Colors.withAlpha(HomeGlass.TEXT, a));
        R2D.textRight(ctx, client.getSession().getUsername(), w - 14 - AquaFont.width(time, 14, Weight.MEDIUM) - 24, mid, 14, Weight.MEDIUM, Colors.withAlpha(HomeGlass.TEXT, a));
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (!shouldShowMenu()) {
            return super.mouseClicked(click, doubled);
        }
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            HomeScale s = HomeScale.of(width, height);
            zones.click(s.of(click.x()), s.of(click.y()));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            // Resume straight away.
            client.setScreen(null);
            return true;
        }
        if (!shouldShowMenu() || items().isEmpty()) {
            return super.keyPressed(input);
        }
        switch (key) {
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_TAB -> keyboard = (keyboard + 1) % items.size();
            case GLFW.GLFW_KEY_UP -> keyboard = keyboard <= 0 ? items.size() - 1 : keyboard - 1;
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (keyboard >= 0 && keyboard < items.size()) {
                    UiSounds.click(1f);
                    items.get(keyboard).action().run();
                }
            }
            default -> {
                return super.keyPressed(input);
            }
        }
        return true;
    }
}
