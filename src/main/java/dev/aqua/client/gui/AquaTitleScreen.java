package dev.aqua.client.gui;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.theme.Theme;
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
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Aqua's title screen: a left-aligned column with the "Aqua" wordmark at the top left, the menu as a
 * plain list of text, a small row of secondary links, and the version and player name in the bottom
 * left corner. The background is Minecraft's panorama, darkened (or flat dark). Aqua's one accent colour
 * only marks the item under the mouse or the keyboard selection: a 2 px bar, and the text moves 4 px.
 *
 * <p>Everything sits on a 4-unit grid. Short windows (small window or large GUI scale) get a compact
 * version of the same layout.
 */
public final class AquaTitleScreen extends TitleScreen {
    private final Ui ui = new Ui();
    private final Anim intro = new Anim(0f, 150f);
    private int focused = -1;
    /** One-shot request to show the vanilla title screen (consumed by the screen-swap mixin). */
    public static boolean vanillaRequested;

    /** Hover and keyboard-selection transitions, in ms. */
    private static final float HOVER_MS = 120f;
    private static final int BACKDROP_DARKEN = 0x8C000000;
    private static final int FLAT_BACKGROUND = 0xFF0E1116;

    private record Item(String label, Runnable action, boolean secondary) {}

    public AquaTitleScreen() {
        // Extends TitleScreen so that code checking "instanceof TitleScreen" keeps working.
        super(false, null);
        intro.snap(0f).target(1f);
    }

    private List<Item> items() {
        List<Item> l = new ArrayList<>();
        l.add(new Item("Singleplayer", () -> client.setScreen(new SelectWorldScreen(this)), false));
        l.add(new Item("Multiplayer", () -> {
            if (!client.isMultiplayerEnabled()) {
                Aqua.notifications().warn("Multiplayer", "Multiplayer is disabled for this account");
                return;
            }
            client.setScreen(client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this));
        }, false));
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu")) {
            l.add(new Item("Mods", () -> client.setScreen(dev.aqua.client.compat.ModMenuIntegration.modsScreen(this)), false));
        }
        l.add(new Item("Options", () -> client.setScreen(new OptionsScreen(this, client.options)), false));
        l.add(new Item("Aqua Settings", () -> client.setScreen(Menus.create(this)), false));
        l.add(new Item("Quit Game", () -> client.scheduleStop(), false));
        l.add(new Item("Language", () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager())), true));
        l.add(new Item("Accessibility", () -> client.setScreen(new AccessibilityOptionsScreen(this, client.options)), true));
        l.add(new Item("Vanilla title screen", () -> {
            vanillaRequested = true;
            client.setScreen(new TitleScreen(false, null));
        }, true));
        return l;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void init() {
        // Aqua draws its own controls; vanilla title widgets are intentionally not added.
    }

    @Override
    public void tick() {
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (Aqua.ui().titleBackground.get() == dev.aqua.client.config.UiSettings.TitleBackground.FLAT) {
            ctx.fill(0, 0, width, height, FLAT_BACKGROUND);
        } else {
            renderPanoramaBackground(ctx, delta);
            ctx.fill(0, 0, width, height, BACKDROP_DARKEN);
        }
    }

    /** Sizes for this window: normal, or compact when the window is short. */
    private record Metrics(float margin, float top, float word, float wordGap, float row, float itemSize, float linksGap, float linkSize) {
        static Metrics of(int w, int h) {
            boolean compact = h < 300;
            float margin = w < 320 ? 16 : w < 640 ? 24 : 40;
            return compact ? new Metrics(margin, 16, 24, 12, 16, 7f, 8, 5.5f) : new Metrics(margin, 36, 40, 24, 20, 8.5f, 12, 6f);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Theme t = Aqua.theme();
        ui.begin(ctx, mouseX, mouseY);
        float a = intro.get();
        int accent = t.accent();
        int text = 0xFFF2F4F7;
        int muted = 0xFFA3AAB4;
        Metrics m = Metrics.of(width, height);
        float x = m.margin();
        float y = m.top();

        // Wordmark
        R2D.text(ctx, "Aqua", x, y, m.word(), AquaFont.Weight.BOLD, Colors.withAlpha(text, a));
        y += AquaFont.height(m.word(), AquaFont.Weight.BOLD) + m.wordGap();

        List<Item> items = items();
        float listW = 0;
        for (Item it : items) {
            if (!it.secondary()) {
                listW = Math.max(listW, R2D.width(it.label(), m.itemSize(), AquaFont.Weight.MEDIUM));
            }
        }
        // Main menu: a plain list of text
        int index = 0;
        Item clickedItem = null;
        for (Item it : items) {
            if (it.secondary()) {
                continue;
            }
            int i = index++;
            float rowY = y;
            boolean hov = ui.hover(x - 8, rowY, listW + 16, m.row());
            float p = ui.anim("title" + i, HOVER_MS, 0).target(hov || focused == i).get();
            if (p > 0.01f) {
                float barH = m.row() - 8;
                ctx.fill((int) (x - 8), (int) (rowY + 4), (int) (x - 6), (int) (rowY + 4 + barH), Colors.withAlpha(accent, a * p));
            }
            R2D.textMid(ctx, it.label(), x + 4 * p, rowY + m.row() / 2f, m.itemSize(), AquaFont.Weight.MEDIUM,
                    Colors.withAlpha(Colors.lerp(Colors.darken(text, 0.08f), text, p), a));
            if (a > 0.5f && ui.clickedIn(x - 8, rowY, listW + 16, m.row())) {
                clickedItem = it;
            }
            y += m.row();
        }

        // Secondary links: one small row
        y += m.linksGap();
        float lx = x;
        float linkH = 12;
        for (Item it : items) {
            if (!it.secondary()) {
                continue;
            }
            int i = index++;
            float w = R2D.width(it.label(), m.linkSize(), AquaFont.Weight.MEDIUM);
            boolean hov = ui.hover(lx - 2, y, w + 4, linkH);
            float p = ui.anim("title" + i, HOVER_MS, 0).target(hov || focused == i).get();
            R2D.textMid(ctx, it.label(), lx, y + linkH / 2f - 1, m.linkSize(), AquaFont.Weight.MEDIUM,
                    Colors.withAlpha(Colors.lerp(muted, text, p), a));
            if (p > 0.01f) {
                ctx.fill((int) lx, (int) (y + linkH - 2), (int) (lx + w * p), (int) (y + linkH), Colors.withAlpha(accent, a * p));
            }
            if (a > 0.5f && ui.clickedIn(lx - 2, y, w + 4, linkH)) {
                clickedItem = it;
            }
            lx += w + 16;
        }

        // Footer: version and player name, small, bottom left; the legal line bottom right.
        String who = client != null && client.getSession() != null
                ? dev.aqua.client.module.qol.NameProtect.filter(client.getSession().getUsername()) : "";
        String footer = "Aqua " + Aqua.VERSION + "  ·  Minecraft " + SharedConstants.getGameVersion().name() + (who.isEmpty() ? "" : "  ·  " + who);
        float fy = height - 12;
        R2D.textMid(ctx, footer, x, fy, 5f, AquaFont.Weight.MEDIUM, Colors.withAlpha(muted, a * 0.9f));
        if (width > R2D.width(footer, 5f, AquaFont.Weight.MEDIUM) + R2D.width("Not an official Minecraft product.", 5f, AquaFont.Weight.REGULAR) + x * 2 + 16) {
            R2D.textRight(ctx, "Not an official Minecraft product.", width - x, fy, 5f, AquaFont.Weight.REGULAR, Colors.withAlpha(muted, a * 0.7f));
        }

        ui.drawTooltip(width, height);
        ui.end();
        Aqua.notifications().render(ctx);
        if (clickedItem != null) {
            UiSounds.click(1f);
            clickedItem.action().run();
        }
    }

    @Override
    public void removed() {
    }

    @Override
    public void onDisplayed() {
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        focused = -1;
        ui.onClick(click.button());
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        ui.onRelease(click.button());
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        List<Item> items = items();
        int n = items.size();
        // Keyboard order follows the screen: the main list, then the links.
        List<Item> ordered = new ArrayList<>();
        for (Item it : items) {
            if (!it.secondary()) {
                ordered.add(it);
            }
        }
        for (Item it : items) {
            if (it.secondary()) {
                ordered.add(it);
            }
        }
        switch (input.key()) {
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_TAB -> {
                focused = (focused + 1 + n) % n;
                return true;
            }
            case GLFW.GLFW_KEY_UP -> {
                focused = (focused - 1 + n) % n;
                return true;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (focused >= 0 && focused < n) {
                    ordered.get(focused).action().run();
                    return true;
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
}
