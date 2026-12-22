package dev.aqua.client.gui;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.home.HomeKit;
import dev.aqua.client.gui.home.Letters;
import dev.aqua.client.gui.home.Night;
import dev.aqua.client.hud.editor.HudEditorScreen;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Aqua's pause menu, in the same monochrome style as the title screen: the game blurred and darkened
 * behind, floating specks of light, your face and a greeting top left, the clock top right, the AQUA
 * letters, and a plain list on the left.
 *
 * <p>Underneath it is the vanilla pause menu. Vanilla builds its buttons (and other mods add theirs,
 * such as Mod Menu's), and each entry in the list presses the real button, so Open to LAN only shows
 * when it is available, Disconnect / Save and Quit behave exactly as in vanilla, and mod buttons keep
 * working. Escape resumes at once. It extends {@link GameMenuScreen}, so code that checks for the
 * pause menu keeps working.
 */
public final class AquaPauseScreen extends GameMenuScreen {
    private final HomeKit kit = new HomeKit();
    private final Letters letters = new Letters(false, 0.62f);
    private final List<ClickableWidget> buttons = new ArrayList<>();
    private final List<HomeKit.Item> items = new ArrayList<>();
    private boolean laidOut;
    /** Modules set to "In pause menu" (starred), as quiet switches in the bottom-right corner. */
    private final List<dev.aqua.client.module.Module> quick = new ArrayList<>();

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
        float k = HomeKit.k(height);
        return new float[]{45 * k, HomeKit.navTop(height, items().size()) + i * HomeKit.rowH(height) + HomeKit.rowH(height) / 2f};
    }

    /** Ids of the modules shown as quick switches (used by the in-game tests). */
    public List<String> quickToggleIds() {
        if (!laidOut) {
            layout();
        }
        return quick.stream().map(dev.aqua.client.module.Module::id).toList();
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
        for (dev.aqua.client.module.Module m : Aqua.modules().all()) {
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
        items.add(new HomeKit.Item("Aqua Settings", Icon.SPARKLES, () -> client.setScreen(Menus.create(this))));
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

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        if (!shouldShowMenu()) {
            return;
        }
        float o = kit.in(0f, 0.22f);
        // Darker towards the list on the left, a little darker overall.
        ctx.fill(0, 0, width, height, Colors.withAlpha(0xFF000000, 0.38f * o));
        R2D.roundGradientH(ctx, 0, 0, width * 0.45f, height, 0, Colors.withAlpha(0xFF000000, 0.45f * o), 0);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (!laidOut) {
            layout();
        }
        // The game draws renderBackground() just before render().
        if (!shouldShowMenu()) {
            String paused = "Game paused";
            float s = 12f;
            AquaFont.draw(ctx, paused, (width - AquaFont.width(paused, s, Weight.BOLD)) / 2f, 12, s, Weight.BOLD, 0xFFFFFFFF);
            return;
        }
        float w = width, h = height;
        float t = kit.since();
        float px = (mouseX / Math.max(1f, w) - 0.5f) * 2f, py = (mouseY / Math.max(1f, h) - 0.5f) * 2f;
        float o = kit.in(0f, 0.25f);
        Night.dust(ctx, w, h, px * 0.4f, py * 0.4f, t + 40f, 0.8f * o);
        letters.draw(ctx, w, h, w * 0.66f, px * 0.4f, py * 0.4f, 0.92f * o);
        kit.header(ctx, w, h, mouseX, mouseY, o);
        kit.nav(ctx, items, h, mouseX, mouseY, o);
        // Where you are, how long you have played, and what is playing.
        String where = client.isIntegratedServerRunning() ? "Singleplayer" : client.getCurrentServerEntry() != null
                ? client.getCurrentServerEntry().address : "Multiplayer";
        String time = Session.durationMs() >= 0 ? "  ·  " + Session.format(Session.durationMs()) + " played" : "";
        kit.version(ctx, h, where + time + "  ·  Aqua " + Aqua.VERSION, o);
        nowPlaying(ctx, h, o);
        quickToggles(ctx, w, h, mouseX, mouseY, o);
        kit.ripples(ctx, h);
    }

    private float quickRow(float h) {
        return 13 * HomeKit.k(h);
    }

    /** Starred modules as a small list in the bottom-right corner: a dot (filled when on) and the name. */
    private void quickToggles(DrawContext ctx, float w, float h, int mx, int my, float a) {
        if (quick.isEmpty()) {
            return;
        }
        float k = HomeKit.k(h);
        float right = w - 27 * k;
        float y = h - 17 * k - quick.size() * quickRow(h);
        AquaFont.draw(ctx, "QUICK SWITCHES", right - AquaFont.width("QUICK SWITCHES", 6f * k, Weight.SEMIBOLD, 0.8f * k), y - 12 * k,
                6f * k, Weight.SEMIBOLD, Colors.withAlpha(0xFF6E6E76, a), 0.8f * k);
        for (dev.aqua.client.module.Module m : quick) {
            float tw = AquaFont.width(m.name(), 7.5f * k, Weight.MEDIUM);
            boolean over = mx >= right - tw - 14 * k && mx <= right && my >= y && my < y + quickRow(h);
            int c = Colors.withAlpha(m.isEnabled() || over ? 0xFFFFFFFF : 0xFF9A9AA2, a);
            AquaFont.draw(ctx, m.name(), right - tw, y + 1 * k, 7.5f * k, Weight.MEDIUM, c);
            float dx = right - tw - 8 * k, dy = y + 5.5f * k;
            if (m.isEnabled()) {
                dev.aqua.client.design.Paint.circle(ctx, dx, dy, 2.6f * k, c);
            } else {
                dev.aqua.client.design.Paint.border(ctx, dx - 2.6f * k, dy - 2.6f * k, 5.2f * k, 5.2f * k, 2.6f * k, 0.9f, c);
            }
            y += quickRow(h);
        }
    }

    private boolean quickClick(double mx, double my) {
        if (quick.isEmpty()) {
            return false;
        }
        float k = HomeKit.k(height);
        float right = width - 27 * k;
        float y = height - 17 * k - quick.size() * quickRow(height);
        for (dev.aqua.client.module.Module m : quick) {
            float tw = AquaFont.width(m.name(), 7.5f * k, Weight.MEDIUM);
            if (mx >= right - tw - 14 * k && mx <= right && my >= y && my < y + quickRow(height)) {
                UiSounds.click(m.isEnabled() ? 0.9f : 1.1f);
                m.toggle();
                return true;
            }
            y += quickRow(height);
        }
        return false;
    }

    /** One quiet line with the song that is playing, above the bottom corner. */
    private void nowPlaying(DrawContext ctx, float h, float a) {
        MusicPlayer mp = MusicPlayer.get();
        if (mp == null || mp.current() == null) {
            return;
        }
        float k = HomeKit.k(h);
        var tr = mp.current();
        String line = tr.title() + (tr.artist().isEmpty() ? "" : "  —  " + tr.artist());
        float y = h - 31 * k;
        R2D.icon(ctx, mp.isPlaying() ? Icon.NOTE : Icon.PAUSE, 27 * k, y, 8 * k, Colors.withAlpha(0xFFFFFFFF, 0.85f * a));
        AquaFont.draw(ctx, AquaFont.ellipsize(line, 220 * k, 7.5f * k, Weight.MEDIUM), 39 * k, y, 7.5f * k, Weight.MEDIUM,
                Colors.withAlpha(0xFFC9C9CF, a));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (!shouldShowMenu()) {
            return super.mouseClicked(click, doubled);
        }
        kit.ripple(click.x(), click.y());
        if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return true;
        }
        int i = kit.hit(items, click.x(), click.y(), height);
        if (i >= 0) {
            kit.run(items.get(i));
            return true;
        }
        if (kit.gearHit(click.x(), click.y(), width, height)) {
            UiSounds.click(1f);
            client.setScreen(Menus.create(this));
            return true;
        }
        if (quickClick(click.x(), click.y())) {
            return true;
        }
        letters.click(click.x(), click.y(), width, height);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            // Resume straight away.
            client.setScreen(null);
            return true;
        }
        if (shouldShowMenu() && kit.key(items, input.key())) {
            return true;
        }
        return super.keyPressed(input);
    }
}
