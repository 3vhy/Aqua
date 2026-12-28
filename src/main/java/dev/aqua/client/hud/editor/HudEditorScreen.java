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
 * Shift-click or drag over empty space to select several and move or line them up together; drag a
 * corner of the selected element to resize it. The hotbar can be dragged and scrolled the same way.
 * The toolbar opens the gallery (every element with a live preview) and the presets, undoes and
 * redoes, resets the layout, and turns snapping and the custom hotbar on or off.
 *
 * <p>Elements are placed in HUD pixels ({@link HudManager}); the editor's own panels are drawn in
 * the menu's logical pixels.
 */
public final class HudEditorScreen extends Screen {
    private static final float SNAP = 6f;
    private static final String[] LEFT_COLUMN = {"watermark", "performance", "position", "clock", "memory", "speedometer", "network", "cps", "session_timer",
            "account", "keystrokes", "server_address"};
    private static final String[] RIGHT_COLUMN = {"module_list", "effects", "music_card"};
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
    private final float[][] chrome = new float[5][];
    /** Everything selected; {@link #selected} is the one clicked last. */
    private final java.util.Set<HudWidget> selection = new java.util.LinkedHashSet<>();
    /** Offsets of the other selected elements from the dragged one, while dragging. */
    private final java.util.Map<HudWidget, float[]> together = new java.util.HashMap<>();
    private final HudHistory history = new HudHistory();
    private boolean touched;
    private long touchedAt;
    private boolean presetsOpen;
    /** Corner being pulled (0 to 3: top left, top right, bottom left, bottom right), or -1. */
    private int corner = -1;
    /** Fixed corner x, y, its distance from the mouse and the scale when the pull began. */
    private final float[] pull = new float[4];
    /** Where a selection box began, or null. */
    @Nullable private float[] box;
    private boolean hotbarDrag;
    private boolean hotbarHover;
    private boolean hotbarSelected;
    private final float[] hotbarGrab = new float[4];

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
        history.commit();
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
        selection.clear();
        if (w != null) {
            selection.add(w);
            hotbarSelected = false;
        }
    }

    /** Every selected element (for the tests). */
    public java.util.Set<HudWidget> selection() {
        return selection;
    }

    public void undo() {
        if (history.undo()) {
            UiSounds.click(0.95f);
        }
    }

    public void redo() {
        if (history.redo()) {
            UiSounds.click(1.1f);
        }
    }

    /** Notes that something may have changed; it becomes one undo step once the mouse rests. */
    private void touch() {
        touched = true;
        touchedAt = System.currentTimeMillis();
    }

    public void apply(HudPreset p) {
        history.commit();
        p.apply();
        select(null);
        touch();
        Aqua.notifications().info("HUD", p.title + " preset");
    }

    /** Opens an element's (or the custom hotbar's) settings panel, as a right-click does. */
    public void openSettings(@Nullable Module m) {
        if (m != panelFor) {
            panelFor = m;
            rows = m != null ? new Rows("hed." + m.id() + ".") : null;
            panelScrollTarget = 0;
            panelScroll.snap(0f);
        }
        if (m instanceof HudWidget w && !selection.contains(w)) {
            select(w);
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
                for (var e : together.entrySet()) {
                    HudWidget o = e.getKey();
                    o.moveTo(clamp(dragging.sx + e.getValue()[0], sw - o.sw), clamp(dragging.sy + e.getValue()[1], sh - o.sh), sw, sh);
                }
            } else {
                dragging = null;
                together.clear();
                touch();
                Aqua.config().markDirty();
            }
        }
        if (corner >= 0) {
            if (gui.down && selected != null) {
                resizeTo(selected, hmx, hmy, sw, sh);
            } else {
                corner = -1;
                touch();
            }
        }
        CustomHotbar hot = Aqua.modules().get(CustomHotbar.class);
        if (hotbarDrag) {
            if (gui.down && hot != null) {
                dragHotbar(hot, mouseX, mouseY);
            } else {
                hotbarDrag = false;
                touch();
            }
        }
        if (box != null && !gui.down) {
            boxSelect(hmx, hmy);
            box = null;
        }
        if (touched && !gui.down && System.currentTimeMillis() - touchedAt > 250) {
            touched = false;
            history.commit();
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
        List<HudWidget> shown = new ArrayList<>();
        for (HudWidget w : Aqua.hud().widgets()) {
            if (visible(w)) {
                shown.add(w);
            }
        }
        Aqua.hud().columns(shown, sw, sh, true);
        for (HudWidget w : shown) {
            Aqua.hud().drawWidget(ctx, w, sw, sh, true, a);
            if (!overUi && dragging == null && hmx >= w.sx && hmy >= w.sy && hmx < w.sx + w.sw && hmy < w.sy + w.sh) {
                hovered = w;
            }
        }
        for (HudWidget w : Aqua.hud().widgets()) {
            if (!visible(w)) {
                continue;
            }
            boolean sel = selection.contains(w);
            boolean hov = w == hovered || w == dragging || box != null && inBox(w, hmx, hmy);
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
        hotbarHover = false;
        if (hot != null && hot.isEnabled() && client.player != null && hot.active(client.player)) {
            float u = HudManager.unit();
            float[] hb = hot.bounds();
            float bx = hb[0] / u;
            float by = hb[1] / u;
            float bw = hb[2] / u;
            float bh = hb[3] / u;
            hotbarHover = !overUi && hovered == null && dragging == null && hmx >= bx && hmy >= by && hmx < bx + bw && hmy < by + bh;
            int c = hotbarSelected ? acc : Colors.withAlpha(0xFFFFFFFF, hotbarHover || hotbarDrag ? 0.55f : 0.16f);
            Paint.border(ctx, bx - 5, by - 5, bw + 10, bh + 10, 12, hotbarSelected ? 1.5f : 1f, Colors.fade(c, a));
        }
        if (box != null) {
            float x0 = Math.min(box[0], hmx);
            float y0 = Math.min(box[1], hmy);
            float bw = Math.abs(hmx - box[0]);
            float bh = Math.abs(hmy - box[1]);
            Paint.fill(ctx, x0, y0, bw, bh, 4, Colors.withAlpha(acc, 0.12f * a));
            Paint.border(ctx, x0, y0, bw, bh, 4, 1f, Colors.withAlpha(acc, 0.8f * a));
        }
        if (selected != null && selection.size() == 1 && visible(selected) && !selected.locked()) {
            for (int i = 0; i < 4; i++) {
                float hx = selected.sx + (i % 2 == 0 ? -3 : selected.sw + 3);
                float hy = selected.sy + (i < 2 ? -3 : selected.sh + 3);
                boolean near = corner == i || Math.abs(hmx - hx) < HANDLE && Math.abs(hmy - hy) < HANDLE;
                float rr = near ? 6f : 4.5f;
                Paint.circle(ctx, hx, hy, rr + 1.2f, Colors.withAlpha(0xFF000000, 0.35f * a));
                Paint.circle(ctx, hx, hy, rr, Colors.withAlpha(0xFFFFFFFF, a));
                Paint.circle(ctx, hx, hy, rr - 1.8f, Colors.withAlpha(acc, a));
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
        chrome[3] = null;
        chrome[4] = null;
        if (presetsOpen) {
            presets(ctx, lw, a);
        }
        if (listOpen && !(narrow && panelFor != null)) {
            elementList(ctx, lw, lh, a);
        }
        if (panelFor != null) {
            settingsPanel(ctx, lw, lh, a);
        }
        if (selection.size() > 1) {
            lineUp(ctx, lw, a);
        } else if (!presetsOpen) {
            hint(ctx, lw, lh, a);
        }
        gui.renderOverlay();
        MenuScreen.tooltip(gui, ctx, lw, lh, a);
        Logical.pop(ctx);

        // ---------------------------------------------------------------- element input
        if (!overChrome(gui.mx, gui.my)) {
            if (gui.clicked) {
                gui.clicked = false;
                presetsOpen = false;
                int c = cornerAt(hmx, hmy);
                if (c >= 0) {
                    corner = c;
                    pull[0] = selected.sx + (c % 2 == 0 ? selected.sw : 0);
                    pull[1] = selected.sy + (c < 2 ? selected.sh : 0);
                    pull[2] = Math.max(8f, (float) Math.hypot(hmx - pull[0], hmy - pull[1]));
                    pull[3] = selected.scale();
                } else if (hovered != null) {
                    UiSounds.click(1.05f);
                    if (shiftDown()) {
                        // Adds to the selection, or takes back out of it.
                        if (!selection.remove(hovered)) {
                            selection.add(hovered);
                        }
                        selected = selection.contains(hovered) ? hovered : selection.isEmpty() ? null : selection.iterator().next();
                        hotbarSelected = false;
                    } else {
                        if (!selection.contains(hovered)) {
                            select(hovered);
                        }
                        selected = hovered;
                        hotbarSelected = false;
                    }
                    if (hovered.movable() && !hovered.locked() && selection.contains(hovered)) {
                        dragging = hovered;
                        grabX = hmx - hovered.sx;
                        grabY = hmy - hovered.sy;
                        together.clear();
                        for (HudWidget o : selection) {
                            if (o != hovered && o.movable() && !o.locked() && visible(o)) {
                                together.put(o, new float[]{o.sx - hovered.sx, o.sy - hovered.sy});
                            }
                        }
                    }
                    if (panelFor instanceof HudWidget) {
                        openSettings(hovered);
                    }
                } else if (hotbarHover) {
                    select(null);
                    hotbarSelected = true;
                    hotbarDrag = true;
                    hotbarGrab[0] = mouseX;
                    hotbarGrab[1] = mouseY;
                    hotbarGrab[2] = hot.offsetX.f();
                    hotbarGrab[3] = hot.offsetY.f();
                } else {
                    if (!shiftDown()) {
                        select(null);
                    }
                    hotbarSelected = false;
                    box = new float[]{hmx, hmy};
                }
            }
            if (gui.rightClicked) {
                gui.rightClicked = false;
                if (hovered != null || hotbarHover) {
                    UiSounds.click(1.1f);
                    openSettings(hovered != null ? hovered : hot);
                }
            }
            if (gui.scroll != 0 && hovered != null && !hovered.locked()) {
                // One 0.05 step per notch, at least one for a trackpad's fractional scroll.
                float steps = Math.signum(gui.scroll) * Math.max(1, Math.round(Math.abs(gui.scroll)));
                hovered.setScale(hovered.scale() + steps * 0.05f);
                if (!selection.contains(hovered)) {
                    select(hovered);
                }
                selected = hovered;
                scaleChip = String.format("%.2fx", hovered.scale());
                scaleChipAt = System.currentTimeMillis();
                gui.scroll = 0;
                touch();
            } else if (gui.scroll != 0 && hotbarHover) {
                hot.scale.set(Math.max(0.75, Math.min(1.5, hot.scale.d() + Math.signum(gui.scroll) * 0.05)));
                hotbarSelected = true;
                gui.scroll = 0;
                touch();
            }
        }
        if (gui.focus == null) {
            for (KeyInput k : gui.keys) {
                handleKey(k);
            }
        }
        gui.end();
        if (mouseWasUsed) {
            mouseWasUsed = false;
            touch();
        }
    }

    /** Set by any press or key: panels change settings on their own, so each counts as a possible step. */
    private boolean mouseWasUsed;
    private static final float HANDLE = 10f;

    private static float clamp(float v, float max) {
        return Math.max(0f, Math.min(Math.max(0f, max), v));
    }

    private int cornerAt(float x, float y) {
        if (selected == null || selection.size() != 1 || selected.locked() || !visible(selected)) {
            return -1;
        }
        for (int i = 0; i < 4; i++) {
            float hx = selected.sx + (i % 2 == 0 ? -3 : selected.sw + 3);
            float hy = selected.sy + (i < 2 ? -3 : selected.sh + 3);
            if (Math.abs(x - hx) < HANDLE && Math.abs(y - hy) < HANDLE) {
                return i;
            }
        }
        return -1;
    }

    /** Scales the element so the pulled corner follows the mouse; the opposite corner stays put. */
    private void resizeTo(HudWidget w, float mx, float my, float sw, float sh) {
        float d = (float) Math.hypot(mx - pull[0], my - pull[1]);
        w.setScale(pull[3] * d / pull[2]);
        w.layout(sw, sh, true);
        w.moveTo(clamp(pull[0] - (corner % 2 == 0 ? w.sw : 0), sw - w.sw), clamp(pull[1] - (corner < 2 ? w.sh : 0), sh - w.sh), sw, sh);
        w.layout(sw, sh, true);
        scaleChip = String.format("%.2fx", w.scale());
        scaleChipAt = System.currentTimeMillis();
    }

    /** Moves the hotbar with the mouse; it settles in the middle and at the bottom. */
    private void dragHotbar(CustomHotbar hot, float mx, float my) {
        float x = hotbarGrab[2] + mx - hotbarGrab[0];
        float y = hotbarGrab[3] - (my - hotbarGrab[1]);
        boolean snap = Aqua.hud().snapping.on() && !altDown();
        if (snap && Math.abs(x) < 6f) {
            x = 0f;
            guides.add(new float[]{0, HudManager.screenW() / 2f});
        }
        if (snap && y < 5f) {
            y = 0f;
        }
        hot.offsetX.set((double) Math.round(Math.max(-400f, Math.min(400f, x))));
        hot.offsetY.set((double) Math.round(Math.max(0f, Math.min(200f, y))));
    }

    private boolean inBox(HudWidget w, float mx, float my) {
        return box != null && w.sx < Math.max(box[0], mx) && w.sx + w.sw > Math.min(box[0], mx) && w.sy < Math.max(box[1], my)
                && w.sy + w.sh > Math.min(box[1], my);
    }

    private void boxSelect(float mx, float my) {
        if (box == null || Math.hypot(mx - box[0], my - box[1]) < 6) {
            return;
        }
        for (HudWidget w : Aqua.hud().widgets()) {
            if (visible(w) && inBox(w, mx, my)) {
                selection.add(w);
                selected = w;
            }
        }
    }

    private static boolean shiftDown() {
        long h = MinecraftClient.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(h, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(h, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    // ------------------------------------------------------------------ several at once

    private enum Line { LEFT, CENTRE, RIGHT, STACK }

    /** Lines the selected elements up with the one clicked last, or stacks them under one another. */
    private void line(Line how) {
        float sw = HudManager.screenW();
        float sh = HudManager.screenH();
        List<HudWidget> list = new ArrayList<>(selection);
        list.removeIf(w -> !visible(w) || w.locked() || !w.movable());
        if (selected == null || list.size() < 2) {
            return;
        }
        float left = selected.sx;
        float width = selected.sw;
        list.sort(java.util.Comparator.comparingDouble(w -> w.sy));
        float y = list.get(0).sy;
        for (HudWidget w : list) {
            float x = switch (how) {
                case LEFT, STACK -> left;
                case CENTRE -> left + (width - w.sw) / 2f;
                case RIGHT -> left + width - w.sw;
            };
            w.moveTo(clamp(x, sw - w.sw), clamp(how == Line.STACK ? y : w.sy, sh - w.sh), sw, sh);
            y += w.sh + HudKit.STACK;
        }
        touch();
    }

    private void lineUp(DrawContext ctx, float w, float a) {
        String[] names = {"Left", "Centre", "Right", "Stack"};
        String count = selection.size() + " selected";
        float gap = 6;
        float cw = Type.BODY_MEDIUM.width(count) + 16;
        float tw = 14 + cw;
        for (String n : names) {
            tw += Controls.buttonWidth(n, null) + gap;
        }
        tw += 4;
        float x = (w - tw) / 2f;
        float y = toolbarBottom + 8;
        chrome[4] = new float[]{x, y, tw, 46};
        Paint.modal(ctx, x, y, tw, 46, a);
        Type.BODY_MEDIUM.drawMid(ctx, count, x + 14, y + 23, Colors.withAlpha(Tokens.textSecondary(), a));
        float bx = x + 14 + cw;
        for (int i = 0; i < names.length; i++) {
            float bw = Controls.buttonWidth(names[i], null);
            if (Controls.button(gui, "hed.line." + i, bx, y + 7, bw, 32, names[i], null, Controls.Style.GLASS)) {
                line(Line.values()[i]);
            }
            bx += bw + gap;
        }
    }

    // ------------------------------------------------------------------ presets

    private void presets(DrawContext ctx, float w, float a) {
        float pw = Math.min(360, w - 40);
        float row = 60;
        float ph = 16 + HudPreset.values().length * row;
        float x = Math.max(20, Math.min(w - pw - 20, presetsX - pw / 2f));
        float y = toolbarBottom + 8;
        chrome[3] = new float[]{x, y, pw, ph};
        Paint.modal(ctx, x, y, pw, ph, a);
        float ry = y + 8;
        for (HudPreset p : HudPreset.values()) {
            String id = "hed.preset." + p.name();
            boolean over = gui.hover(x + 8, ry, pw - 16, row);
            float hov = gui.hoverFade(id, over);
            if (hov > 0.01f) {
                Paint.fill(ctx, x + 8, ry + 2, pw - 16, row - 4, 12, Colors.withAlpha(0xFFFFFFFF, 0.08f * hov * a));
            }
            Paint.iconTile(ctx, p.icon, x + 18, ry + (row - 38) / 2f, 38, 1f, a);
            Type.CARD_TITLE.drawMid(ctx, p.title, x + 68, ry + row / 2f - 9, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.CARD_DESC.drawMid(ctx, Type.CARD_DESC.fit(p.line, pw - 90), x + 68, ry + row / 2f + 11, Colors.withAlpha(Tokens.textSecondary(), a));
            if (gui.click(x + 8, ry, pw - 16, row)) {
                apply(p);
                presetsOpen = false;
            }
            ry += row;
        }
    }

    private float presetsX;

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
        float icon = h - 14;
        float bElements = Controls.buttonWidth("Elements", Icon.GRID);
        float bPresets = Controls.buttonWidth("Presets", Icon.LAYERS);
        float bDone = Controls.buttonWidth("Done", Icon.CHECK);
        String hb = "Hotbar";
        float snapW = Type.BODY_MEDIUM.width("Snap") + 10 + Tokens.TOGGLE_W;
        float hotW = Type.BODY_MEDIUM.width(hb) + 10 + Tokens.TOGGLE_W;
        float tw = 8 + bElements + 8 + bPresets + 14 + icon * 3 + 12 + (narrow ? 0 : 18 + snapW + 18 + hotW) + 18 + bDone + 8;
        float x = (w - tw) / 2f;
        float y = toolbarY(x, tw, h);
        toolbarBottom = y + h;
        chrome[0] = new float[]{x, y, tw, h};
        Paint.modal(ctx, x, y, tw, h, a);
        float bx = x + 8;
        float by = y + 7;
        float bh = h - 14;
        if (Controls.button(gui, "hed.elements", bx, by, bElements, bh, "Elements", Icon.GRID, listOpen ? Controls.Style.ACCENT : Controls.Style.GLASS)) {
            listOpen = !listOpen;
        }
        bx += bElements + 8;
        presetsX = bx + bPresets / 2f;
        if (Controls.button(gui, "hed.presets", bx, by, bPresets, bh, "Presets", Icon.LAYERS, presetsOpen ? Controls.Style.ACCENT : Controls.Style.GLASS)) {
            presetsOpen = !presetsOpen;
        }
        bx += bPresets + 14;
        if (Controls.iconButton(gui, "hed.undo", bx, by, icon, Icon.UNDO, history.canUndo() ? "Undo (Ctrl+Z)" : "Nothing to undo")) {
            undo();
        }
        bx += icon + 6;
        if (Controls.iconButton(gui, "hed.redo", bx, by, icon, Icon.REDO, history.canRedo() ? "Redo (Ctrl+Y)" : "Nothing to redo")) {
            redo();
        }
        bx += icon + 6;
        if (Controls.iconButton(gui, "hed.reset", bx, by, icon, Icon.RESET, "Reset layout")) {
            resetLayout();
        }
        bx += icon + 18;
        float cy = y + h / 2f;
        CustomHotbar hot = Aqua.modules().get(CustomHotbar.class);
        if (!narrow) {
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
        }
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
                : "Drag to move  ·  Scroll to resize  ·  Right-click for settings  ·  Shift-click for several  ·  Alt places freely";
        float tw = Type.HINT.width(t) + 28;
        float x = (w - tw) / 2f;
        // Under the toolbar, out of the way of the hotbar and whatever sits above it.
        float y = toolbarBottom + 10;
        Paint.fill(ctx, x, y, tw, 28, 14, Colors.withAlpha(0xFF0A0712, 0.6f * a));
        Type.HINT.drawMid(ctx, t, x + 14, y + 14, Colors.withAlpha(Tokens.textSecondary(), a));
    }

    // ------------------------------------------------------------------ element list

    private static final float CARD_H = 132f;

    /** The gallery: every element as a small live preview with its switch; click one for its settings. */
    private void elementList(DrawContext ctx, float w, float h, float a) {
        int cols = w > 1100 ? 2 : 1;
        float pw = Math.min(cols == 2 ? 470 : 260, w - 40);
        float x = 20;
        float y = toolbarBottom + 18;
        List<HudWidget> all = new ArrayList<>(Aqua.hud().widgets());
        all.sort((p, q) -> p.name().compareToIgnoreCase(q.name()));
        float gap = 10;
        float cw = (pw - 32 - gap * (cols - 1)) / cols;
        int lines = (all.size() + cols - 1) / cols;
        float content = 44 + 22 + lines * (CARD_H + gap);
        float ph = Math.min(h - y - 64, 64 + content);
        chrome[1] = new float[]{x, y, pw, ph};
        Paint.modal(ctx, x, y, pw, ph, a);
        Type.SECTION_TITLE.draw(ctx, "Elements", x + 20, y + 16, Colors.withAlpha(Tokens.textPrimary(), a));
        if (Controls.close(gui, "hed.list.close", x + pw - 44, y + 12)) {
            listOpen = false;
        }
        float top = y + 56;
        float viewH = ph - 56 - 8;
        Spring sc = gui.spring("hed.list.scroll", 0f, Motion.GLIDE);
        float wheel = gui.scrollIn(x, top, pw, viewH);
        float target = Math.max(0, Math.min(Math.max(0, content - viewH), sc.target() - wheel * 60f));
        sc.target(target);
        float off = sc.get();
        gui.pushClip(x, top, pw, viewH);
        float ry = top - off;
        CustomHotbar hot = Aqua.modules().get(CustomHotbar.class);
        if (hot != null) {
            elementRow(ctx, hot, x + 12, ry, pw - 24, 44, a);
        }
        ry += 56;
        for (int i = 0; i < all.size(); i++) {
            float cx = x + 16 + (i % cols) * (cw + gap);
            float cy = ry + (i / cols) * (CARD_H + gap);
            if (cy + CARD_H > top && cy < top + viewH) {
                card(ctx, all.get(i), cx, cy, cw, CARD_H, a);
            }
        }
        gui.popClip();
    }

    private void card(DrawContext ctx, HudWidget m, float x, float y, float w, float h, float a) {
        String id = "hed.card." + m.id();
        float hov = gui.hoverFade(id, gui.hover(x, y, w, h));
        boolean sel = m == panelFor || selection.contains(m);
        Paint.fill(ctx, x, y, w, h, 14, Colors.withAlpha(0xFFFFFFFF, (0.05f + 0.04f * hov) * a));
        Paint.border(ctx, x, y, w, h, 14, sel ? 1.5f : 1f, sel ? Colors.withAlpha(Tokens.accent(), a) : Colors.withAlpha(0xFFFFFFFF, 0.08f * a));
        float foot = 40;
        float on = Math.max(0f, Math.min(1f, gui.onSpring(id, m.isEnabled())));
        m.drawFitted(ctx, x + 12, y + 10, w - 24, h - foot - 14, 0.95f, Logical.unit(), (0.45f + 0.55f * on) * a);
        float cy = y + h - foot / 2f;
        Type.CARD_TITLE.drawMid(ctx, Type.CARD_TITLE.fit(m.name(), w - Tokens.TOGGLE_W - 34), x + 14, cy,
                Colors.withAlpha(m.isEnabled() ? Tokens.textPrimary() : Tokens.textSecondary(), a));
        float tx = x + w - Tokens.TOGGLE_W - 12;
        boolean now = Controls.toggle(gui, id + ".t", tx, cy - Tokens.TOGGLE_H / 2f, m.isEnabled());
        if (now != m.isEnabled()) {
            m.setEnabled(now, false);
            if (now) {
                select(m);
            }
        }
        if (gui.click(x, y, w, h - foot) || gui.click(x, y + h - foot, w - Tokens.TOGGLE_W - 20, foot) || gui.rightClick(x, y, w, h)) {
            UiSounds.click(1.05f);
            if (m.isEnabled()) {
                select(m);
            }
            openSettings(m);
        }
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
        CustomHotbar hot = Aqua.modules().get(CustomHotbar.class);
        if (hot != null) {
            hot.offsetX.reset();
            hot.offsetY.reset();
            hot.scale.reset();
        }
        autoArrange();
        touch();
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
            w.layout(sw, sh, false);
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
        float ry = 10;
        for (String id : RIGHT_COLUMN) {
            if (!(Aqua.modules().byId(id) instanceof HudWidget w) || !w.isEnabled()) {
                continue;
            }
            w.setLayout(Anchor.TOP_RIGHT, -10, ry);
            w.layout(sw, sh, true);
            ry += w.sh + HudKit.STACK;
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
    static float[] best(float pos, float size, List<Float> targets) {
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
        if (k.hasCtrl()) {
            switch (k.key()) {
                case GLFW.GLFW_KEY_Z -> {
                    if (k.hasShift()) {
                        redo();
                    } else {
                        undo();
                    }
                }
                case GLFW.GLFW_KEY_Y -> redo();
                case GLFW.GLFW_KEY_A -> {
                    for (HudWidget w : Aqua.hud().widgets()) {
                        if (visible(w)) {
                            selection.add(w);
                            selected = w;
                        }
                    }
                }
                default -> {
                }
            }
            return;
        }
        if (selection.isEmpty()) {
            return;
        }
        float step = k.hasShift() ? 10 : 1;
        float dx = 0;
        float dy = 0;
        boolean lock = selected != null && !selected.locked();
        for (HudWidget s : new ArrayList<>(selection)) {
            switch (k.key()) {
                case GLFW.GLFW_KEY_LEFT -> dx = -step;
                case GLFW.GLFW_KEY_RIGHT -> dx = step;
                case GLFW.GLFW_KEY_UP -> dy = -step;
                case GLFW.GLFW_KEY_DOWN -> dy = step;
                case GLFW.GLFW_KEY_L -> s.setLocked(lock);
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
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        gui.onClick(click.button(), doubled);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        gui.onRelease(click.button());
        mouseWasUsed = true;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        gui.onScroll(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        mouseWasUsed = true;
        if (gui.onKey(input)) {
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (presetsOpen) {
                presetsOpen = false;
                return true;
            }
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
