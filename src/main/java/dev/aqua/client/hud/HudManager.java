package dev.aqua.client.hud;

import com.google.gson.JsonObject;
import dev.aqua.client.Aqua;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Owns HUD widgets, the global HUD options and HUD layout persistence. */
public final class HudManager {
    /** Version of the units saved layouts are in: 2 = HUD pixels (see {@link #ratio()}). */
    public static final int LAYOUT_UNITS = 2;
    private final List<HudWidget> widgets = new ArrayList<>();
    /** Set when the layout is fresh (new profile / reset); the first frame arranges the Fern cluster. */
    public boolean needsArrange = true;
    private final List<Setting<?>> settings = new ArrayList<>();
    public final NumberSetting scale = add(new NumberSetting("scale", "HUD scale", 1.0, 0.5, 2.0, 0.05).unit("x"));
    public final BoolSetting backgrounds = add(new BoolSetting("backgrounds", "Element backgrounds", true));
    public final BoolSetting hideInDebug = add(new BoolSetting("hide_debug", "Hide while F3 is open", true));
    public final BoolSetting snapping = add(new BoolSetting("snapping", "Editor snapping", true));
    public final NumberSetting grid = add(new NumberSetting("grid", "Editor grid size", 8, 4, 32, 1).unit(" px"));

    public final BoolSetting keepApart = add(new BoolSetting("keep_apart", "Keep elements apart", true)
            .describe("Elements that would overlap move aside, also for boss bars"));
    public final BoolSetting evenColumns = add(new BoolSetting("same_width", "Even columns", false)
            .describe("Elements stacked under one another share one width"));

    public final BoolSetting editInChat = add(new BoolSetting("edit_in_chat", "Move elements from the chat", true)
            .describe("Open the chat, then drag an element, scroll over it to resize it or right-click it for its settings"));

    private <S extends Setting<?>> S add(S s) {
        settings.add(s);
        s.setDirtyHook(() -> Aqua.config().markDirty());
        return s;
    }

    public List<Setting<?>> settings() {
        return settings;
    }

    public void register(HudWidget w) {
        widgets.add(w);
    }

    public List<HudWidget> widgets() {
        return Collections.unmodifiableList(widgets);
    }

    public float globalScale() {
        return scale.f();
    }

    public boolean backgrounds() {
        return backgrounds.on();
    }

    // ------------------------------------------------------------------ HUD pixels

    /**
     * Physical pixels per HUD pixel. The HUD is laid out in pixels of a 1080-row screen and scales
     * with the window's height only, so it is the same size whatever Minecraft's GUI scale is, and a
     * portrait window keeps the proportions of a landscape one. Smaller windows shrink it more
     * slowly than their height (by its square root), so text stays readable at 720 and 480 rows.
     */
    public static float ratio() {
        Window w = MinecraftClient.getInstance().getWindow();
        float r = Math.max(1, w.getFramebufferHeight()) / 1080f;
        return Math.max(0.5f, Math.min(4f, r < 1f ? (float) Math.sqrt(r) : r));
    }

    /** GUI units per HUD pixel. */
    public static float unit() {
        return ratio() / Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
    }

    /** Screen width in HUD pixels. */
    public static float screenW() {
        return MinecraftClient.getInstance().getWindow().getFramebufferWidth() / ratio();
    }

    /** Screen height in HUD pixels. */
    public static float screenH() {
        return MinecraftClient.getInstance().getWindow().getFramebufferHeight() / ratio();
    }

    /** Converts a GUI-unit coordinate (the mouse) to HUD pixels. */
    public static float fromGui(double gui) {
        return (float) (gui / unit());
    }

    /** Starts drawing in HUD pixels. */
    public static void push(DrawContext ctx) {
        float u = unit();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(u, u);
    }

    public static void pop(DrawContext ctx) {
        ctx.getMatrices().popMatrix();
    }

    /**
     * How far above the bottom of the screen Minecraft's own bottom HUD reaches (hotbar, experience,
     * hearts, armour, air and the held item's name), in HUD pixels. Bottom-centre elements are
     * placed above it, so notifications sit just over the hotbar at any GUI scale.
     */
    public float hotbarClearance() {
        MinecraftClient mc = MinecraftClient.getInstance();
        float gui = 26;
        if (mc.player != null && mc.interactionManager != null) {
            if (mc.player.isSpectator()) {
                gui = 26;
            } else if (mc.interactionManager.hasStatusBars()) {
                float maxHealth = Math.max(mc.player.getMaxHealth(), mc.player.getHealth());
                int rows = (int) Math.ceil((maxHealth + mc.player.getAbsorptionAmount()) / 2f / 10f);
                int rowH = Math.max(10 - (rows - 2), 3);
                float top = 39 + Math.max(0, rows - 1) * rowH;
                if (mc.player.getArmor() > 0) {
                    top += 10;
                }
                // The held item's name sits above the bars.
                gui = Math.max(top, 59) + 10;
            } else {
                gui = 55;
            }
        } else {
            gui = 69;
        }
        dev.aqua.client.hud.hotbar.CustomHotbar custom = Aqua.modules().get(dev.aqua.client.hud.hotbar.CustomHotbar.class);
        if (custom != null && custom.active(mc.player)) {
            gui = custom.clearance(mc.player);
        }
        return gui / unit();
    }

    /** Renders every enabled widget; called from the HUD layer. */
    public void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden || dev.aqua.client.module.qol.HudHider.ownHidden() && !(mc.currentScreen instanceof dev.aqua.client.hud.editor.HudEditorScreen)) {
            return;
        }
        // Only the F3 text screen counts. shouldShowDebugHud() is also true while any single debug
        // option is on (hitboxes with F3+B, chunk borders, ...), which must not hide the HUD.
        if (hideInDebug.on() && mc.debugHudEntryList.isF3Enabled()) {
            return;
        }
        if (mc.currentScreen instanceof dev.aqua.client.hud.editor.HudEditorScreen) {
            return;
        }
        HudModule master = dev.aqua.client.Aqua.modules().get(HudModule.class);
        if (master != null && !master.isEnabled()) {
            return;
        }
        frames++;
        float sw = screenW();
        float sh = screenH();
        if (needsArrange) {
            dev.aqua.client.hud.editor.HudEditorScreen.autoArrange();
        }
        push(ctx);
        // The vanilla tab list is drawn at the top centre; widgets there step aside while it is open.
        boolean tab = mc.options.playerListKey.isPressed() && mc.currentScreen == null && mc.world != null;
        float tabFade = tabAnim.target(tab).get();
        active.clear();
        for (HudWidget w : widgets) {
            if (w.isEnabled() && !suspended.contains(w) && w.hasContent()) {
                active.add(w);
            } else {
                w.unpushed();
            }
        }
        columns(active, sw, sh, false);
        arrange(sw, sh);
        for (HudWidget w : active) {
            float a = 1f;
            if (tabFade > 0.001f) {
                boolean topCentre = w.sy < sh * 0.25f && w.sx < sw / 2f + 40 && w.sx + w.sw > sw / 2f - 40;
                if (topCentre) {
                    a = 1f - tabFade;
                    if (a <= 0.01f) {
                        continue;
                    }
                }
            }
            paint(ctx, w, false, a);
        }
        pop(ctx);
    }

    private final List<HudWidget> active = new ArrayList<>();

    /** True if the element was part of the last frame. */
    public boolean showing(String id) {
        return active.stream().anyMatch(w -> w.id().equals(id));
    }

    private final List<HudWidget> order = new ArrayList<>();

    /**
     * Lays every element out and gives those stacked in one column (same side, same edge, no more
     * than a small gap between them) the width of the widest, so their edges line up.
     */
    public void columns(List<HudWidget> list, float sw, float sh, boolean preview) {
        boolean even = evenColumns.on();
        for (HudWidget w : list) {
            w.layoutSafely(sw, sh, preview);
        }
        for (HudWidget w : list) {
            float want = 0f;
            if (even && w.stretches && w.anchor().fx != 0.5f) {
                want = w.width(preview) * w.drawScale();
                for (HudWidget o : list) {
                    if (o != w && o.stretches && o.anchor().fx == w.anchor().fx && Math.abs(o.offX() - w.offX()) < 1f
                            && connected(list, w, o)) {
                        want = Math.max(want, o.width(preview) * o.drawScale());
                    }
                }
                if (want > 420f) {
                    want = 0f;
                }
            }
            w.column(want);
        }
        for (HudWidget w : list) {
            if (w.stretches) {
                w.layoutSafely(sw, sh, preview);
            }
        }
    }

    /** Whether two elements of one edge belong to one stack: nothing wider than a gap between them. */
    private static boolean connected(List<HudWidget> list, HudWidget a, HudWidget b) {
        HudWidget top = a.sy <= b.sy ? a : b;
        HudWidget low = top == a ? b : a;
        float y = top.sy + top.sh;
        for (int guard = 0; guard < list.size() + 1; guard++) {
            if (low.sy - y <= HudKit.STACK * 2.5f) {
                return true;
            }
            float next = y;
            for (HudWidget o : list) {
                if (o.anchor().fx == a.anchor().fx && Math.abs(o.offX() - a.offX()) < 1f && o.sy - y <= HudKit.STACK * 2.5f && o.sy + o.sh > next) {
                    next = o.sy + o.sh;
                }
            }
            if (next <= y) {
                return false;
            }
            y = next;
        }
        return false;
    }

    /** Height of Minecraft's boss bars at the top centre, in HUD pixels (0 = none). */
    private static float bossBars(float sh) {
        var bars = ((dev.aqua.client.mixin.BossBarHudAccessor) MinecraftClient.getInstance().inGameHud.getBossBarHud()).aqua$bossBars();
        int n = bars.size();
        if (n == 0) {
            return 0f;
        }
        int gui = 12;
        int limit = MinecraftClient.getInstance().getWindow().getScaledHeight() / 3;
        for (int i = 0; i < n; i++) {
            gui += 19;
            if (gui >= limit) {
                break;
            }
        }
        return Math.min(sh / 2f, (gui - 12) / unit());
    }

    /**
     * Keeps elements apart: from the top down (or, along the bottom edge, from the bottom up), an
     * element that would cover an earlier one moves just past it. The saved positions are untouched.
     */
    private void arrange(float sw, float sh) {
        boolean on = keepApart.on();
        order.clear();
        for (HudWidget w : active) {
            if (!on || !w.stacks()) {
                w.pushBy(0f);
            } else {
                order.add(w);
            }
        }
        if (order.isEmpty()) {
            return;
        }
        float boss = bossBars(sh);
        float bossHalf = 95f / unit();
        order.sort(ORDER);
        for (int i = 0; i < order.size(); i++) {
            HudWidget w = order.get(i);
            boolean up = w.anchor().fy == 1f;
            float y = w.restY;
            if (!up && boss > 0f && w.sx < sw / 2f + bossHalf && w.sx + w.sw > sw / 2f - bossHalf && y < boss) {
                y = boss + 2f;
            }
            for (int guard = 0; guard <= i; guard++) {
                boolean moved = false;
                for (int j = 0; j < i; j++) {
                    HudWidget o = order.get(j);
                    float oy = o.restY + o.pushTarget();
                    if (w.sx < o.sx + o.sw - 1.5f && w.sx + w.sw > o.sx + 1.5f && y < oy + o.sh - 1.5f && y + w.sh > oy + 1.5f) {
                        y = up ? oy - HudKit.STACK - w.sh : oy + o.sh + HudKit.STACK;
                        moved = true;
                    }
                }
                if (!moved) {
                    break;
                }
            }
            // Out of room: better on top of a neighbour than off the screen.
            if (y < 0f || y + w.sh > sh) {
                y = w.restY;
            }
            w.pushBy(y - w.restY);
        }
        for (HudWidget w : active) {
            w.place(sh);
        }
    }

    /** Top and middle elements first, from the top down; then the bottom ones from the bottom up. */
    private static final java.util.Comparator<HudWidget> ORDER = (a, b) -> {
        boolean ua = a.anchor().fy == 1f;
        boolean ub = b.anchor().fy == 1f;
        if (ua != ub) {
            return ua ? 1 : -1;
        }
        int c = ua ? Float.compare(b.restY + b.sh, a.restY + a.sh) : Float.compare(a.restY, b.restY);
        return c != 0 ? c : a.id().compareTo(b.id());
    };

    private final dev.aqua.client.render.Anim tabAnim = new dev.aqua.client.render.Anim(0f, 140f);
    private final java.util.Set<HudWidget> suspended = new java.util.HashSet<>();
    private long frames;

    /** Frames in which the HUD was drawn (used by the in-game tests). */
    public long frames() {
        return frames;
    }

    public void drawWidget(DrawContext ctx, HudWidget w, float sw, float sh, boolean preview, float alpha) {
        w.layoutSafely(sw, sh, preview);
        paint(ctx, w, preview, alpha);
    }

    /** Draws an element where the last layout put it. */
    private void paint(DrawContext ctx, HudWidget w, boolean preview, float alpha) {
        float measured = HudKit.measureIn(unit() * w.drawScale());
        ctx.getMatrices().pushMatrix();
        try {
            w.rethrow();
            ctx.getMatrices().translate(w.sx, w.sy);
            float s = w.drawScale();
            ctx.getMatrices().scale(s, s);
            w.draw(ctx, preview, alpha * w.opacity());
        } catch (Throwable t) {
            // Skip the widget for this session only; its saved on/off state is left alone, so one
            // error never makes the HUD disappear permanently.
            if (suspended.add(w)) {
                dev.aqua.client.util.Problems.report("HUD widget " + w.id() + " failed to render; skipping it until restart", t);
                dev.aqua.client.Aqua.notifications().warn("HUD", w.name() + " hit an error and is hidden until restart");
            }
        } finally {
            ctx.getMatrices().popMatrix();
            HudKit.measureIn(measured);
        }
    }

    public void resetAll() {
        for (Setting<?> s : settings) {
            s.reset();
        }
        for (HudWidget w : widgets) {
            w.resetLayout();
        }
        needsArrange = true;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        JsonObject g = new JsonObject();
        for (Setting<?> s : settings) {
            g.add(s.id(), s.toJson());
        }
        o.add("options", g);
        JsonObject l = new JsonObject();
        for (HudWidget w : widgets) {
            l.add(w.id(), w.layoutJson());
        }
        o.add("layout", l);
        o.addProperty("units", LAYOUT_UNITS);
        o.addProperty("arranged", !needsArrange);
        return o;
    }

    public void fromJson(JsonObject o) {
        if (o.has("options") && o.get("options").isJsonObject()) {
            JsonObject g = o.getAsJsonObject("options");
            for (Setting<?> s : settings) {
                if (g.has(s.id())) {
                    s.fromJson(g.get(s.id()));
                }
            }
        }
        if (o.has("layout") && o.get("layout").isJsonObject()) {
            if (!o.has("units") || o.get("units").getAsInt() != LAYOUT_UNITS) {
                // Saved by an older Aqua in GUI units: those positions no longer fit, so start from the
                // new default layout once (the elements' on/off state and settings are kept).
                for (HudWidget w : widgets) {
                    w.resetLayout();
                }
                needsArrange = true;
                return;
            }
            needsArrange = o.has("arranged") && !o.get("arranged").getAsBoolean();
            JsonObject l = o.getAsJsonObject("layout");
            for (HudWidget w : widgets) {
                if (l.has(w.id()) && l.get(w.id()).isJsonObject()) {
                    w.layoutFromJson(l.getAsJsonObject(w.id()));
                }
            }
        }
    }

    /** Small "SAMPLE" tag drawn on widgets showing preview data in the editor. */
    public static void sampleTag(DrawContext ctx, HudWidget w) {
        float tw = dev.aqua.client.render.font.AquaFont.width("SAMPLE", 4.2f, dev.aqua.client.render.font.AquaFont.Weight.BOLD);
        float x = w.sx + w.sw - tw - 5;
        float y = w.sy - 7.5f;
        if (y < 0) {
            y = w.sy + w.sh + 1.5f;
        }
        dev.aqua.client.render.R2D.round(ctx, x - 2.5f, y, tw + 5, 6.5f, 2.5f, Colors.withAlpha(Aqua.theme().accent(), 0.9f));
        dev.aqua.client.render.R2D.textMid(ctx, "SAMPLE", x, y + 3.25f, 4.2f, dev.aqua.client.render.font.AquaFont.Weight.BOLD,
                Aqua.theme().onAccent());
        Anim.clamp01(0);
    }
}
