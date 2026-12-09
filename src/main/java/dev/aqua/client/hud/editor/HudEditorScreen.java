package dev.aqua.client.hud.editor;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Logical;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.design.menu.Catalog;
import dev.aqua.client.design.menu.Controls;
import dev.aqua.client.design.menu.Gui;
import dev.aqua.client.design.menu.MenuScreen;
import dev.aqua.client.design.menu.Rows;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudManager;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.hud.hotbar.CustomHotbar;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The HUD layout editor. The world stays visible behind a light dim. Drag elements to move them;
 * they snap to the screen's edges and centre and to other elements, with accent guide lines (hold
 * Alt to place freely). Scroll over an element to resize it, right-click it for its settings.
 * The toolbar resets the layout, turns snapping and the custom hotbar on or off, and opens the
 * element list, where every element can be shown or hidden.
 *
 * <p>Elements are placed in HUD pixels ({@link HudManager}); the editor's own panels are drawn in
 * the menu's logical pixels.
 */
public final class HudEditorScreen extends Screen {
    private static final float SNAP = 6f;
    private static final String[] LEFT_COLUMN = {"watermark", "performance", "position", "network", "server_address", "clock",
            "session_timer", "cps", "effects", "account", "keybinds"};
    private static final String[] TOP_CENTRE = {"status_bar", "compass", "island"};

    @Nullable private final Screen parent;
    private final Gui gui = new Gui();
    private final Spring open = new Spring(0f, Motion.STANDARD);
    @Nullable private HudWidget selected;
    @Nullable private HudWidget dragging;
    @Nullable private HudWidget hovered;
    private float grabX;
    private float grabY;
    private final List<float[]> guides = new ArrayList<>();
    private boolean listOpen;
    private float toolbarTarget = 18;
    private float toolbarBottom = 66;
    @Nullable private Module panelFor;
    @Nullable private Rows rows;
    private final Spring panelScroll = new Spring(0f, Motion.GLIDE);
    private float panelScrollTarget;
    private float panelContentH;
    /** Panel rectangles from the last frame (logical pixels): toolbar, list, settings. */
    private final float[][] chrome = new float[3][];
    @Nullable private String scaleChip;
    private long scaleChipAt;

    public HudEditorScreen(@Nullable Screen parent) {
        super(Text.literal("Aqua HUD Editor"));
        this.parent = parent;
        open.target(1f);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        Aqua.config().save();
        client.setScreen(parent);
    }

    // ------------------------------------------------------------------ test / navigation API

    @Nullable
    public HudWidget selected() {
        return selected;
    }

    public void select(@Nullable HudWidget w) {
        selected = w;
    }

    /** Opens an element's (or the custom hotbar's) settings panel, as a right-click does. */
    public void openSettings(@Nullable Module m) {
        if (m != panelFor) {
            panelFor = m;
            rows = m != null ? new Rows("hed." + m.id() + ".") : null;
            panelScrollTarget = 0;
            panelScroll.snap(0f);
        }
        if (m instanceof HudWidget w) {
            selected = w;
        }
    }

    @Nullable
    public Module settingsFor() {
        return panelFor;
    }

    public void showList(boolean on) {
        listOpen = on;
    }

    public boolean listShown() {
        return listOpen;
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float deltaTicks) {
        if (client.world == null) {
            renderPanoramaBackground(ctx, deltaTicks);
            ctx.fill(0, 0, width, height, 0x70000000);
        } else {
            // Only a light dim: the world stays visible so the layout can be judged against it.
            ctx.fill(0, 0, width, height, 0x38000000);
        }
    }

    private boolean overChrome(float lx, float ly) {
        for (float[] r : chrome) {
            if (r != null && lx >= r[0] && ly >= r[1] && lx < r[0] + r[2] && ly < r[1] + r[3]) {
                return true;
            }
        }
        return false;
    }

    private boolean visible(HudWidget w) {
        return w.isEnabled();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float a = open.get01();
        gui.begin(ctx, Logical.fromGui(mouseX), Logical.fromGui(mouseY));
        float hmx = HudManager.fromGui(mouseX);
        float hmy = HudManager.fromGui(mouseY);
        float sw = HudManager.screenW();
        float sh = HudManager.screenH();
        boolean overUi = overChrome(gui.mx, gui.my);

        // Dragging (with snapping) before drawing, so the element follows the mouse this frame.
        guides.clear();
        if (dragging != null) {
            if (gui.down) {
                dragTo(dragging, hmx, hmy, sw, sh);
            } else {
                dragging = null;
                Aqua.config().markDirty();
            }
        }

        // ---------------------------------------------------------------- elements (HUD pixels)
        HudManager.push(ctx);
        int acc = Tokens.accent();
        if (Aqua.hud().snapping.on()) {
            // Faint centre lines show where elements snap to.
            Paint.fill(ctx, sw / 2f - 0.5f, 0, 1, sh, 0, Colors.withAlpha(acc, 0.16f * a));
            Paint.fill(ctx, 0, sh / 2f - 0.5f, sw, 1, 0, Colors.withAlpha(acc, 0.16f * a));
        }
        hovered = null;
        for (HudWidget w : Aqua.hud().widgets()) {
            if (!visible(w)) {
                continue;
            }
            Aqua.hud().drawWidget(ctx, w, sw, sh, true, a);
            if (!overUi && dragging == null && hmx >= w.sx && hmy >= w.sy && hmx < w.sx + w.sw && hmy < w.sy + w.sh) {
                hovered = w;
            }
        }
        for (HudWidget w : Aqua.hud().widgets()) {
            if (!visible(w)) {
                continue;
            }
            boolean sel = w == selected;
            boolean hov = w == hovered || w == dragging;
            int c = sel ? acc : Colors.withAlpha(0xFFFFFFFF, hov ? 0.55f : 0.16f);
            Paint.border(ctx, w.sx - 3, w.sy - 3, w.sw + 6, w.sh + 6, 8, sel ? 1.5f : 1f, Colors.fade(c, a));
            if (w.locked()) {
                Paint.icon(ctx, Icon.LOCK, w.sx + w.sw - 9, w.sy - 13, 11, Colors.withAlpha(Tokens.textSecondary(), a));
            }
            if (!w.hasContent()) {
                sampleTag(ctx, w, a);
            }
        }
        for (float[] g : guides) {
            if (g[0] == 0) {
                Paint.fill(ctx, g[1] - 0.75f, 0, 1.5f, sh, 0, Colors.withAlpha(acc, 0.9f * a));
            } else {
                Paint.fill(ctx, 0, g[1] - 0.75f, sw, 1.5f, 0, Colors.withAlpha(acc, 0.9f * a));
            }
        }
        if (selected != null && visible(selected)) {
            label(ctx, selected, sw, sh, a);
        }
        HudManager.pop(ctx);

        // ---------------------------------------------------------------- panels (logical pixels)
        Logical.push(ctx);
        float lw = Logical.width();
        float lh = Logical.height();
        gui.alpha = a;
        toolbar(ctx, lw, a);
        boolean narrow = Logical.narrow();
        chrome[1] = null;
        chrome[2] = null;
        if (listOpen && !(narrow && panelFor != null)) {
            elementList(ctx, lw, lh, a);
        }
        if (panelFor != null) {
            settingsPanel(ctx, lw, lh, a);
        }
        hint(ctx, lw, lh, a);
        gui.renderOverlay();
        MenuScreen.tooltip(gui, ctx, lw, lh, a);
        Logical.pop(ctx);

        // ---------------------------------------------------------------- element input
        if (!overChrome(gui.mx, gui.my)) {
            if (gui.clicked) {
                gui.clicked = false;
                if (hovered != null) {
                    selected = hovered;
                    UiSounds.click(1.05f);
                    if (hovered.movable() && !hovered.locked()) {
                        dragging = hovered;
                        grabX = hmx - hovered.sx;
                        grabY = hmy - hovered.sy;
                    }
                    if (panelFor instanceof HudWidget) {
                        openSettings(hovered);
                    }
                } else {
                    selected = null;
                }
            }
            if (gui.rightClicked) {
                gui.rightClicked = false;
                if (hovered != null) {
                    UiSounds.click(1.1f);
                    openSettings(hovered);
                }
            }
            if (gui.scroll != 0 && hovered != null && !hovered.locked()) {
                // One 0.05 step per notch, at least one for a trackpad's fractional scroll.
                float steps = Math.signum(gui.scroll) * Math.max(1, Math.round(Math.abs(gui.scroll)));
                hovered.setScale(hovered.scale() + steps * 0.05f);
                selected = hovered;
                scaleChip = String.format("%.2fx", hovered.scale());
                scaleChipAt = System.currentTimeMillis();
                gui.scroll = 0;
            }
        }
        if (gui.focus == null) {
            for (KeyInput k : gui.keys) {
                handleKey(k);
            }
        }
        gui.end();
    }

    private static void sampleTag(DrawContext ctx, HudWidget w, float a) {
        float tw = AquaFont.width("SAMPLE", 8.5f, Weight.BOLD, 1f) + 10;
        float x = w.sx + w.sw - tw;
        float y = w.sy - 17;
        if (y < 0) {
            y = w.sy + w.sh + 5;
        }
        Paint.fill(ctx, x, y, tw, 13, 6.5f, Colors.withAlpha(Tokens.accent(), 0.9f * a));
        AquaFont.draw(ctx, "SAMPLE", x + 5, y + 6.5f - AquaFont.height(8.5f, Weight.BOLD) / 2f, 8.5f, Weight.BOLD,
                Colors.withAlpha(Tokens.onAccent(), a), 1f);
    }

    /** The selected element's name (and its scale while you resize it) beside it. */
    private void label(DrawContext ctx, HudWidget w, float sw, float sh, float a) {
        String text = w.name();
        if (scaleChip != null && System.currentTimeMillis() - scaleChipAt < 1200) {
            text += "  ·  " + scaleChip;
        }
        float size = 11.5f;
        float tw = AquaFont.width(text, size, Weight.SEMIBOLD) + 16;
        float x = Math.max(4, Math.min(sw - tw - 4, w.sx));
        float y = w.sy + w.sh + 8;
        if (y + 22 > sh) {
            y = w.sy - 30;
        }
        Paint.shadow(ctx, x, y, tw, 22, 11, 10, 3, 0.4f * a);
        Paint.fill(ctx, x, y, tw, 22, 11, Colors.withAlpha(0xFF0E0A18, 0.92f * a));
        Paint.border(ctx, x, y, tw, 22, 11, 1f, Colors.withAlpha(Tokens.accent(), 0.6f * a));
        HudKit.text(ctx, null, text, x + 8, y + 11, size, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), a));
    }

    // ------------------------------------------------------------------ toolbar

    private void toolbar(DrawContext ctx, float w, float a) {
        boolean narrow = Logical.narrow();
        float h = 48;
        String[] labels = {"Elements", "Reset layout"};
        float bElements = Controls.buttonWidth(labels[0], Icon.LIST);
        float bReset = narrow ? 36 : Controls.buttonWidth(labels[1], Icon.RESET);
        float bDone = Controls.buttonWidth("Done", Icon.CHECK);
        float snapW = Type.BODY_MEDIUM.width("Snap") + 10 + Tokens.TOGGLE_W;
        String hb = narrow ? "Hotbar" : "Custom hotbar";
        float hotW = Type.BODY_MEDIUM.width(hb) + 10 + Tokens.TOGGLE_W;
        float tw = 8 + bElements + 8 + bReset + 18 + snapW + 18 + hotW + 18 + bDone + 8;
        float x = (w - tw) / 2f;
        float y = toolbarY(x, tw, h);
        toolbarBottom = y + h;
        chrome[0] = new float[]{x, y, tw, h};
        Paint.modal(ctx, x, y, tw, h, a);
        float bx = x + 8;
        float by = y + 7;
        float bh = h - 14;
        if (Controls.button(gui, "hed.elements", bx, by, bElements, bh, labels[0], Icon.LIST, listOpen ? Controls.Style.ACCENT : Controls.Style.GLASS)) {
            listOpen = !listOpen;
        }
        bx += bElements + 8;
        boolean reset = narrow ? Controls.iconButton(gui, "hed.reset", bx, by, bh, Icon.RESET, "Reset layout")
                : Controls.button(gui, "hed.reset", bx, by, bReset, bh, labels[1], Icon.RESET, Controls.Style.GLASS);
        if (reset) {
            resetLayout();
        }
        bx += bReset + 18;
        float cy = y + h / 2f;
        Type.BODY_MEDIUM.drawMid(ctx, "Snap", bx, cy, Colors.withAlpha(Tokens.textSecondary(), a));
        bx += Type.BODY_MEDIUM.width("Snap") + 10;
        boolean snap = Aqua.hud().snapping.on();
        boolean ns = Controls.toggle(gui, "hed.snap", bx, cy - Tokens.TOGGLE_H / 2f, snap);
        if (ns != snap) {
            Aqua.hud().snapping.set(ns);
        }
        bx += Tokens.TOGGLE_W + 18;
        Type.BODY_MEDIUM.drawMid(ctx, hb, bx, cy, Colors.withAlpha(Tokens.textSecondary(), a));
        bx += Type.BODY_MEDIUM.width(hb) + 10;
        CustomHotbar hot = Aqua.modules().get(CustomHotbar.class);
        if (hot != null) {
            boolean on = hot.isEnabled();
            boolean nh = Controls.toggle(gui, "hed.hotbar", bx, cy - Tokens.TOGGLE_H / 2f, on);
            if (nh != on) {
                hot.setEnabled(nh, false);
            }
            if (gui.rightClick(bx - Type.BODY_MEDIUM.width(hb) - 10, y, Type.BODY_MEDIUM.width(hb) + 10 + Tokens.TOGGLE_W, h)) {
                openSettings(hot);
            }
        }
        bx += Tokens.TOGGLE_W + 18;
        if (Controls.button(gui, "hed.done", bx, by, bDone, bh, "Done", Icon.CHECK, Controls.Style.ACCENT)) {
            close();
        }
    }

    /**
     * The toolbar sits at the top centre, moving down below any element there (the compass or the
     * status bar) so it never covers one. It stays put while you drag.
     */
    private float toolbarY(float x, float tw, float h) {
        if (dragging == null) {
            float u = HudManager.unit();
            float y = 18;
            for (int pass = 0; pass < 4; pass++) {
                float ny = y;
                for (HudWidget hw : Aqua.hud().widgets()) {
                    if (!visible(hw)) {
                        continue;
                    }
                    float lx = Logical.fromGui((hw.sx - 4) * u);
                    float ly = Logical.fromGui((hw.sy - 4) * u);
                    float lw = Logical.fromGui((hw.sw + 8) * u);
                    float lh = Logical.fromGui((hw.sh + 8) * u);
                    if (lx < x + tw && lx + lw > x && ly < y + h && ly + lh > y && ly < Logical.height() * 0.3f) {
                        ny = Math.max(ny, ly + lh + 8);
                    }
                }
                if (ny == y) {
                    break;
                }
                y = ny;
            }
            toolbarTarget = Math.min(y, Logical.height() * 0.35f);
        }
        Spring sp = gui.spring("hed.toolbar.y", toolbarTarget, Motion.SNAPPY);
        sp.target(toolbarTarget);
        return sp.get();
    }

    private void hint(DrawContext ctx, float w, float h, float a) {
        String t = Logical.narrow() ? "Drag to move  ·  Scroll to resize  ·  Right-click for settings"
                : "Drag to move  ·  Scroll to resize  ·  Right-click for settings  ·  Hold Alt to place freely  ·  Arrows nudge";
        float tw = Type.HINT.width(t) + 28;
        float x = (w - tw) / 2f;
        // Under the toolbar, out of the way of the hotbar and whatever sits above it.
        float y = toolbarBottom + 10;
        Paint.fill(ctx, x, y, tw, 28, 14, Colors.withAlpha(0xFF0A0712, 0.6f * a));
        Type.HINT.drawMid(ctx, t, x + 14, y + 14, Colors.withAlpha(Tokens.textSecondary(), a));
    }

    // ------------------------------------------------------------------ element list

    private void elementList(DrawContext ctx, float w, float h, float a) {
        float pw = Math.min(320, w - 40);
        float x = 20;
        float y = toolbarBottom + 18;
        List<HudWidget> all = new ArrayList<>(Aqua.hud().widgets());
        all.sort((p, q) -> p.name().compareToIgnoreCase(q.name()));
        float rowH = 44;
        float ph = Math.min(h - y - 64, 62 + all.size() * rowH + 30 + rowH + 12);
        chrome[1] = new float[]{x, y, pw, ph};
        Paint.modal(ctx, x, y, pw, ph, a);
        Type.SECTION_TITLE.draw(ctx, "Elements", x + 20, y + 16, Colors.withAlpha(Tokens.textPrimary(), a));
        if (Controls.close(gui, "hed.list.close", x + pw - 44, y + 12)) {
            listOpen = false;
        }
        float top = y + 56;
        float viewH = ph - 56 - 8;
        float content = all.size() * rowH + 30 + rowH;
        Spring sc = gui.spring("hed.list.scroll", 0f, Motion.GLIDE);
        float wheel = gui.scrollIn(x, top, pw, viewH);
        float target = Math.max(0, Math.min(content - viewH, sc.target() - wheel * 50f));
        sc.target(target);
        float off = sc.get();
        gui.pushClip(x, top, pw, viewH);
        float ry = top - off;
        for (HudWidget wd : all) {
            if (ry + rowH > top - rowH && ry < top + viewH + rowH) {
                elementRow(ctx, wd, x + 12, ry, pw - 24, rowH, a);
            }
            ry += rowH;
        }
        ry += 12;
        Paint.sectionLabel(ctx, "Hotbar", x + 20, ry + 9, a);
        ry += 18;
        CustomHotbar hot = Aqua.modules().get(CustomHotbar.class);
        if (hot != null) {
            elementRow(ctx, hot, x + 12, ry, pw - 24, rowH, a);
        }
        gui.popClip();
    }

    private void elementRow(DrawContext ctx, Module m, float x, float y, float w, float h, float a) {
        String id = "hed.row." + m.id();
        boolean over = gui.hover(x, y, w, h);
        float hov = gui.hoverFade(id, over);
        boolean sel = m == selected || m == panelFor;
        if (sel || hov > 0.01f) {
            Paint.fill(ctx, x, y + 2, w, h - 4, 10, Colors.withAlpha(sel ? Tokens.accent() : 0xFFFFFFFF, (sel ? 0.16f : 0.05f * hov) * a));
        }
        float on = gui.onSpring(id, m.isEnabled());
        Paint.iconTile(ctx, Catalog.icon(m), x + 6, y + (h - 30) / 2f, 30, Math.max(0f, Math.min(1f, on)), a);
        Type.CARD_TITLE.drawMid(ctx, Type.CARD_TITLE.fit(m.name(), w - 110), x + 46, y + h / 2f,
                Colors.withAlpha(m.isEnabled() ? Tokens.textPrimary() : Tokens.textSecondary(), a));
        float tx = x + w - Tokens.TOGGLE_W - 8;
        boolean now = Controls.toggle(gui, id + ".t", tx, y + (h - Tokens.TOGGLE_H) / 2f, m.isEnabled());
        if (now != m.isEnabled()) {
            m.setEnabled(now, false);
        }
        if (Controls.iconButton(gui, id + ".s", tx - 36, y + (h - 28) / 2f, 28, Icon.SLIDERS, "Settings")) {
            openSettings(m);
        }
        if (gui.click(x, y, w - Tokens.TOGGLE_W - 50, h) || gui.rightClick(x, y, w, h)) {
            UiSounds.click(1.05f);
            if (m instanceof HudWidget wd) {
                selected = wd;
            }
            openSettings(m);
        }
    }

    // ------------------------------------------------------------------ settings panel

    private void settingsPanel(DrawContext ctx, float w, float h, float a) {
        Module m = panelFor;
        float pw = Math.min(400, w - 40);
        float x = w - pw - 20;
        float y = toolbarBottom + 18;
        float ph = h - y - 64;
        chrome[2] = new float[]{x, y, pw, ph};
        Paint.modal(ctx, x, y, pw, ph, a);
        float p = 22;
        Paint.iconTile(ctx, Catalog.icon(m), x + p, y + p, 40, m.isEnabled() ? 1f : 0f, a);
        Type.SECTION_TITLE.draw(ctx, Type.SECTION_TITLE.fit(m.name(), pw - 170), x + p + 54, y + p - 1, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(Catalog.line(m), pw - 170), x + p + 54, y + p + 24, Colors.withAlpha(Tokens.textSecondary(), a));
        boolean on = Controls.toggle(gui, "hed.panel.on." + m.id(), x + pw - p - 44 - Tokens.TOGGLE_W - 10, y + p + 10, m.isEnabled());
        if (on != m.isEnabled()) {
            m.setEnabled(on, false);
        }
        if (Controls.close(gui, "hed.panel.close", x + pw - p - 32, y + p + 4)) {
            if (rows == null || !rows.back()) {
                openSettings(null);
                return;
            }
        }
        float top = y + 84;
        Paint.hairline(ctx, x + p, top - 1, pw - p * 2, a);
        float viewH = ph - (top - y) - 8;
        float wheel = gui.scrollIn(x, top, pw, viewH);
        if (wheel != 0) {
            panelScrollTarget -= wheel * 56f;
        }
        panelScrollTarget = Math.max(0, Math.min(Math.max(0, panelContentH - viewH + 10), panelScrollTarget));
        float off = panelScroll.target(panelScrollTarget).get();
        gui.pushClip(x, top, pw, viewH);
        gui.translate(0, -off);
        float cy = top + 6;
        Map<String, List<Setting<?>>> groups = new LinkedHashMap<>();
        groups.put("Settings", new ArrayList<>());
        for (Setting<?> s : m.settings()) {
            if (s.isVisible()) {
                String g = m.settingGroup(s);
                groups.computeIfAbsent(g != null ? g : "Settings", k -> new ArrayList<>()).add(s);
            }
        }
        for (var e : groups.entrySet()) {
            if (e.getValue().isEmpty()) {
                continue;
            }
            cy += 8;
            Paint.sectionLabel(ctx, e.getKey(), x + p, cy + 8, a);
            cy += 22;
            for (Setting<?> s : e.getValue()) {
                cy = rows.setting(gui, s, x + p, cy, pw - p * 2, a);
            }
        }
        if (m instanceof HudWidget wd) {
            cy += 16;
            float bw = (pw - p * 2 - 10) / 2f;
            if (Controls.button(gui, "hed.panel.resetpos", x + p, cy, bw, 36, "Reset position", Icon.RESET, Controls.Style.GLASS)) {
                wd.resetLayout();
            }
            if (Controls.button(gui, "hed.panel.lock", x + p + bw + 10, cy, bw, 36, wd.locked() ? "Unlock" : "Lock",
                    wd.locked() ? Icon.UNLOCK : Icon.LOCK, Controls.Style.GLASS)) {
                wd.setLocked(!wd.locked());
            }
            cy += 36;
        }
        panelContentH = cy + 14 - top;
        gui.untranslate();
        gui.popClip();
    }

    // ------------------------------------------------------------------ layout

    private void resetLayout() {
        for (HudWidget w : Aqua.hud().widgets()) {
            w.resetLayout();
        }
        autoArrange();
        Aqua.notifications().info("HUD", "Layout reset");
    }

    /**
     * Arranges the default layout: the left column (watermark, FPS, coordinates and whichever
     * other small elements are on) stacked from the top-left corner, and the top-centre elements
     * (status bar, compass) one under another.
     */
    public static void autoArrange() {
        float sw = HudManager.screenW();
        float sh = HudManager.screenH();
        float y = 10;
        for (String id : LEFT_COLUMN) {
            if (!(Aqua.modules().byId(id) instanceof HudWidget w) || !w.isEnabled()) {
                continue;
            }
            w.setLayout(Anchor.TOP_LEFT, 10, y);
            w.layout(sw, sh, true);
            y += w.sh + HudKit.STACK;
        }
        float ty = 10;
        for (String id : TOP_CENTRE) {
            if (!(Aqua.modules().byId(id) instanceof HudWidget w) || !w.isEnabled()) {
                continue;
            }
            w.setLayout(Anchor.TOP_CENTER, 0, ty);
            w.layout(sw, sh, true);
            ty += w.sh + HudKit.STACK;
        }
        Aqua.hud().needsArrange = false;
    }

    private static boolean altDown() {
        long h = MinecraftClient.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(h, GLFW.GLFW_KEY_LEFT_ALT) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(h, GLFW.GLFW_KEY_RIGHT_ALT) == GLFW.GLFW_PRESS;
    }

    /** Moves the element being dragged so the point it was grabbed at is under the mouse. */
    private void dragTo(HudWidget w, float mx, float my, float sw, float sh) {
        float nx = mx - grabX;
        float ny = my - grabY;
        if (Aqua.hud().snapping.on() && !altDown()) {
            float[] s = snap(w, nx, ny, sw, sh);
            nx = s[0];
            ny = s[1];
        }
        nx = Math.max(0, Math.min(sw - w.sw, nx));
        ny = Math.max(0, Math.min(sh - w.sh, ny));
        w.moveTo(nx, ny, sw, sh);
    }

    /** Snaps a top-left to screen edges, the centre and other elements; records the guide lines. */
    private float[] snap(HudWidget w, float x, float y, float sw, float sh) {
        float margin = 10;
        List<Float> xs = new ArrayList<>(List.of(margin, sw - margin, sw / 2f, 0f, sw));
        List<Float> ys = new ArrayList<>(List.of(margin, sh - margin, sh / 2f, 0f, sh));
        for (HudWidget o : Aqua.hud().widgets()) {
            if (o == w || !visible(o)) {
                continue;
            }
            xs.add(o.sx);
            xs.add(o.sx + o.sw);
            xs.add(o.sx + o.sw / 2f);
            xs.add(o.sx + o.sw + HudKit.STACK);
            xs.add(o.sx - HudKit.STACK);
            ys.add(o.sy);
            ys.add(o.sy + o.sh);
            ys.add(o.sy + o.sh / 2f);
            ys.add(o.sy + o.sh + HudKit.STACK);
            ys.add(o.sy - HudKit.STACK);
        }
        float[] rx = best(x, w.sw, xs);
        float[] ry = best(y, w.sh, ys);
        float outX = x;
        float outY = y;
        if (rx != null) {
            outX = rx[0];
            guides.add(new float[]{0, rx[1]});
        } else {
            float g = Aqua.hud().grid.f();
            outX = Math.round(x / g) * g;
        }
        if (ry != null) {
            outY = ry[0];
            guides.add(new float[]{1, ry[1]});
        } else {
            float g = Aqua.hud().grid.f();
            outY = Math.round(y / g) * g;
        }
        return new float[]{outX, outY};
    }

    /** The nearest snap of an edge or the centre of [pos, pos + size] to a target: {new pos, line}. */
    @Nullable
    private static float[] best(float pos, float size, List<Float> targets) {
        float bestD = SNAP + 0.001f;
        float[] out = null;
        float[] edges = {0, size / 2f, size};
        for (float t : targets) {
            for (float e : edges) {
                float d = Math.abs(pos + e - t);
                if (d < bestD) {
                    bestD = d;
                    out = new float[]{t - e, t};
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ input

    private void handleKey(KeyInput k) {
        HudWidget s = selected;
        if (s == null) {
            return;
        }
        float step = k.hasShift() ? 10 : 1;
        float dx = 0;
        float dy = 0;
        switch (k.key()) {
            case GLFW.GLFW_KEY_LEFT -> dx = -step;
            case GLFW.GLFW_KEY_RIGHT -> dx = step;
            case GLFW.GLFW_KEY_UP -> dy = -step;
            case GLFW.GLFW_KEY_DOWN -> dy = step;
            case GLFW.GLFW_KEY_L -> s.setLocked(!s.locked());
            case GLFW.GLFW_KEY_R -> s.resetLayout();
            case GLFW.GLFW_KEY_H, GLFW.GLFW_KEY_DELETE -> s.setEnabled(!s.isEnabled(), false);
            default -> {
            }
        }
        if ((dx != 0 || dy != 0) && !s.locked() && s.movable()) {
            float sw = HudManager.screenW();
            float sh = HudManager.screenH();
            s.layout(sw, sh, true);
            s.moveTo(s.sx + dx, s.sy + dy, sw, sh);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        gui.onClick(click.button(), doubled);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        gui.onRelease(click.button());
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        gui.onScroll(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (gui.onKey(input)) {
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (panelFor != null) {
                if (rows == null || !rows.back()) {
                    openSettings(null);
                }
                return true;
            }
            if (listOpen) {
                listOpen = false;
                return true;
            }
            close();
            return true;
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        gui.onChar(input);
        return true;
    }
}
