package dev.aqua.client.hud;

import com.google.gson.JsonObject;
import dev.aqua.client.Aqua;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.Setting;
import net.minecraft.client.gui.DrawContext;

import java.util.Set;

/**
 * A draggable HUD element. Elements are drawn in HUD pixels: pixels of a 1080-row screen, so they
 * keep the same size on screen whatever Minecraft's GUI scale is (see {@link HudManager#ratio()}).
 *
 * <p>Every element shares the same look settings: scale, background (and its strength), accent
 * colour, text shadow and alignment. Elements that have no use for one hide it with
 * {@link #hide(Setting[])}; elements whose look differs change a default with
 * {@link Setting#withDefault(Object)} in their constructor. Position, anchor, opacity and lock are
 * layout values stored with the HUD layout.
 */
public abstract class HudWidget extends Module {
    /** How multi-line content lines up. Auto follows the screen side the element is anchored to. */
    public enum Align implements EnumSetting.Displayable {
        AUTO("Auto"), LEFT("Left"), CENTER("Centre"), RIGHT("Right");
        final String l;

        Align(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final Anchor defaultAnchor;
    private final float defaultX;
    private final float defaultY;
    private final Icon icon;

    private Anchor anchor;
    private float offX;
    private float offY;
    private float opacity = 1f;
    private boolean locked;

    /** Screen rectangle from the last layout pass, in HUD pixels (scaled size). */
    public float sx, sy, sw, sh;
    /** The top edge without any push. */
    float restY;

    /** Whether a column of elements may widen this one so their edges line up. */
    protected boolean stretches;
    /** Width shared by the column this element stands in, in HUD pixels (0 = its own width). */
    float columnW;
    /** How far neighbours or Minecraft's boss bars push the element away from its place, in HUD pixels. */
    private final dev.aqua.client.render.Anim push = new dev.aqua.client.render.Anim(0f, 180f);
    private boolean pushed;

    protected final NumberSetting scale;
    protected final BoolSetting background;
    protected final NumberSetting bgOpacity;
    protected final BoolSetting accent;
    protected final BoolSetting shadow;
    protected final EnumSetting<Align> align;
    private final Set<Setting<?>> look;

    protected HudWidget(String id, String name, String description, Icon icon, boolean enabledByDefault,
                        Anchor anchor, float x, float y, String... keywords) {
        super(id, name, description, Category.HUD, enabledByDefault, keywords);
        this.icon = icon;
        this.defaultAnchor = anchor;
        this.defaultX = x;
        this.defaultY = y;
        this.anchor = anchor;
        this.offX = x;
        this.offY = y;
        hideFromModuleList();
        scale = add(new NumberSetting("scale", "Scale", 1.0, 0.4, 3.0, 0.05).unit("x")
                .describe("Size of this element on screen; scroll over it in the layout editor too"));
        background = add(new BoolSetting("background", "Background", true).describe("The dark glass behind it"));
        bgOpacity = add(new NumberSetting("bg_opacity", "Background strength", 0.55, 0.0, 1.0, 0.02)
                .visibleWhen(background::on));
        accent = add(new BoolSetting("accent", "Accent colour", true).describe("Icons and highlights in your accent; off is plain white"));
        shadow = add(new BoolSetting("shadow", "Text shadow", false).describe("A soft shadow under the text, for bright skies"));
        align = add(new EnumSetting<>("align", "Alignment", Align.AUTO).describe("Auto lines up with the side of the screen it sits on"));
        look = Set.of(scale, background, bgOpacity, accent, shadow, align);
    }

    public Icon icon() {
        return icon;
    }

    /** Unscaled content width (in the element's own units, see {@link #unitScale()}). */
    public abstract float width(boolean preview);

    /** Unscaled content height. */
    public abstract float height(boolean preview);

    /** Draws at local origin (0,0); the manager applies translation, scale and opacity. */
    public abstract void draw(DrawContext ctx, boolean preview, float alpha);

    /** Called once before each layout, before the element is measured. */
    protected void prepare(boolean preview) {}

    /** The width to draw in: the element's own, or its column's when it is widened. */
    protected final float boxW(boolean preview) {
        float own = width(preview);
        return stretches && columnW > 0 ? Math.max(own, columnW / drawScale()) : own;
    }

    /** Whether the element steps aside for others it would overlap (free-floating ones do not). */
    public boolean stacks() {
        return anchor.fx != 0.5f || anchor.fy != 0.5f;
    }

    /** Moves the element {@code dy} HUD pixels from its place until told otherwise. */
    void pushBy(float dy) {
        if (!pushed) {
            pushed = true;
            push.snap(dy);
        }
        push.target(dy);
    }

    float pushTarget() {
        return pushed ? push.target() : 0f;
    }

    /** Forgets the push, so the element appears in the right place when it is next shown. */
    void unpushed() {
        pushed = false;
        push.snap(0f);
    }

    /** Whether the element currently has anything to show outside the editor. */
    public boolean hasContent() {
        return true;
    }

    /**
     * HUD pixels per unit the element draws in. 1 for nearly all of them.
     */
    public float unitScale() {
        return 1f;
    }

    /** Whether the element can be dragged in the layout editor (the hotbar stays where vanilla's is). */
    public boolean movable() {
        return true;
    }

    // ------------------------------------------------------------------ look

    /** Hides shared look settings this element has no use for. */
    protected final void hide(Setting<?>... settings) {
        for (Setting<?> s : settings) {
            s.visibleWhen(() -> false);
        }
    }

    /** True for the shared look settings (shown in their own group of the settings sheet). */
    public boolean isLookSetting(Setting<?> s) {
        return look.contains(s);
    }

    @Override
    public String settingGroup(Setting<?> s) {
        return look.contains(s) ? "Look" : null;
    }

    public boolean showBackground() {
        return background.on() && Aqua.hud().backgrounds();
    }

    public int bg(float alpha) {
        return Colors.fade(Aqua.theme().hudBg((float) bgOpacity.d()), alpha * opacity);
    }

    /**
     * The element's accent: the player's accent colour lifted a little toward white, so a deep
     * accent such as the default violet still reads on dark glass; plain text colour with Accent off.
     */
    public int accentColor() {
        return accent.on() ? Colors.lerp(Tokens.accent(), 0xFFFFFFFF, 0.22f) : Tokens.textPrimary();
    }

    /** Whether the element uses the accent colour. */
    public boolean accented() {
        return accent.on();
    }

    // ------------------------------------------------------------------ while the chat is open

    /** Where the mouse is over the element while it can be edited, in its own units (NaN = elsewhere). */
    protected float overX = Float.NaN;
    protected float overY = Float.NaN;

    public final void over(float x, float y) {
        overX = x;
        overY = y;
    }

    /** What the point under the mouse does when clicked, or null when it only moves the element. */
    @org.jetbrains.annotations.Nullable
    public String actionAt(float x, float y) {
        return null;
    }

    /** Does what {@link #actionAt} promised. */
    public void act(float x, float y) {}

    public boolean textShadow() {
        return shadow.on();
    }

    /** The alignment in effect, with Auto resolved from the anchor's screen column. */
    public Align alignment() {
        if (align.get() != Align.AUTO) {
            return align.get();
        }
        return anchor.fx < 0.25f ? Align.LEFT : (anchor.fx > 0.75f ? Align.RIGHT : Align.CENTER);
    }

    /** Left edge of a line {@code lineW} wide inside a box {@code boxW} wide, per the alignment. */
    public float alignX(float lineW, float boxW) {
        return switch (alignment()) {
            case RIGHT -> boxW - lineW;
            case CENTER -> (boxW - lineW) / 2f;
            default -> 0f;
        };
    }

    // ------------------------------------------------------------------ layout

    public Anchor anchor() {
        return anchor;
    }

    public float offX() {
        return offX;
    }

    public float offY() {
        return offY;
    }

    public float scale() {
        return scale.f();
    }

    public float opacity() {
        return opacity;
    }

    public boolean locked() {
        return locked;
    }

    public void setLocked(boolean l) {
        locked = l;
        Aqua.config().markDirty();
    }

    public void setScale(float s) {
        scale.set((double) Math.max(0.4f, Math.min(3f, Math.round(s * 20f) / 20f)));
    }

    public void setOpacity(float o) {
        opacity = Math.max(0.1f, Math.min(1f, o));
        Aqua.config().markDirty();
    }

    public void setLayout(Anchor a, float x, float y) {
        anchor = a;
        offX = x;
        offY = y;
        Aqua.config().markDirty();
    }

    /** Effective scale including the global HUD scale (not the unit scale). */
    public float totalScale() {
        return scale() * Aqua.hud().globalScale();
    }

    /** HUD pixels per drawing unit, everything included. */
    public float drawScale() {
        return totalScale() * unitScale();
    }

    /** Height of the screen an anchor measures from: bottom-centre elements sit above the hotbar. */
    private static float baseHeight(Anchor a, float screenH) {
        return a == Anchor.BOTTOM_CENTER ? screenH - Aqua.hud().hotbarClearance() : screenH;
    }

    /** Computes the on-screen rectangle, clamped to stay visible. */
    public void layout(float screenW, float screenH, boolean preview) {
        float s = drawScale();
        float old = HudKit.measureIn(HudManager.unit() * s);
        prepare(preview);
        s = drawScale();
        float w = boxW(preview) * s;
        float h = height(preview) * s;
        HudKit.measureIn(old);
        float x = anchor.fx * screenW + offX - anchor.fx * w;
        float y = anchor.fy * baseHeight(anchor, screenH) + offY - anchor.fy * h;
        x = Math.max(0, Math.min(screenW - w, x));
        restY = Math.max(0, Math.min(screenH - h, y));
        y = preview ? restY : Math.max(0, Math.min(screenH - h, restY + push.get()));
        // On whole pixels, so rims and vanilla's own font stay sharp.
        float ratio = HudManager.ratio();
        sx = Math.round(x * ratio) / ratio;
        sy = Math.round(y * ratio) / ratio;
        sw = w;
        sh = h;
    }

    @org.jetbrains.annotations.Nullable private Throwable failure;

    /** {@link #layout}, keeping an error for {@link #rethrow()} so one element cannot stop the others. */
    void layoutSafely(float screenW, float screenH, boolean preview) {
        try {
            layout(screenW, screenH, preview);
        } catch (Throwable t) {
            failure = t;
        }
    }

    void rethrow() throws Throwable {
        Throwable t = failure;
        failure = null;
        if (t != null) {
            throw t;
        }
    }

    /** Sets the shared width of the column this element stands in; it widens and narrows smoothly. */
    void column(float w) {
        if (w <= 0f) {
            columnW = 0f;
            columnAnim.snap(0f);
        } else if (columnW <= 0f) {
            columnW = columnAnim.snap(w).get();
        } else {
            columnW = columnAnim.target(w).get();
        }
    }

    private final dev.aqua.client.render.Anim columnAnim = new dev.aqua.client.render.Anim(0f, 160f);

    /** Draws the element small enough to fit a box, centred in it (the editor's gallery); units are the caller's. */
    public void drawFitted(DrawContext ctx, float x, float y, float boxW, float boxH, float most, float guiPerUnit, float alpha) {
        float keep = columnW;
        columnW = 0f;
        float old = HudKit.measureIn(guiPerUnit);
        ctx.getMatrices().pushMatrix();
        try {
            prepare(true);
            float us = unitScale();
            float w = Math.max(1f, width(true)) * us;
            float h = Math.max(1f, height(true)) * us;
            float s = Math.min(most, Math.min(boxW / w, boxH / h));
            ctx.getMatrices().translate(x + (boxW - w * s) / 2f, y + (boxH - h * s) / 2f);
            ctx.getMatrices().scale(s * us, s * us);
            HudKit.measureIn(guiPerUnit * s * us);
            draw(ctx, true, alpha);
        } catch (Throwable t) {
            dev.aqua.client.util.Problems.report("Preview of HUD element " + id(), t);
        } finally {
            ctx.getMatrices().popMatrix();
            HudKit.measureIn(old);
            columnW = keep;
        }
    }

    /** Applies the push of this frame to the position the last layout gave. */
    void place(float screenH) {
        float ratio = HudManager.ratio();
        sy = Math.round(Math.max(0, Math.min(screenH - sh, restY + push.get())) * ratio) / ratio;
    }

    /** Converts an absolute top-left position into anchor-relative offsets (choosing the nearest anchor). */
    public void moveTo(float x, float y, float screenW, float screenH) {
        Anchor a = Anchor.nearest(x + sw / 2f, y + sh / 2f, screenW, screenH);
        float ox = x - a.fx * screenW + a.fx * sw;
        float oy = y - a.fy * baseHeight(a, screenH) + a.fy * sh;
        setLayout(a, ox, oy);
    }

    public void resetLayout() {
        anchor = defaultAnchor;
        offX = defaultX;
        offY = defaultY;
        scale.reset();
        opacity = 1f;
        locked = false;
        Aqua.config().markDirty();
    }

    @Override
    public void resetToDefaults() {
        super.resetToDefaults();
        resetLayout();
    }

    public JsonObject layoutJson() {
        JsonObject o = new JsonObject();
        o.addProperty("anchor", anchor.name());
        o.addProperty("x", offX);
        o.addProperty("y", offY);
        o.addProperty("scale", scale());
        o.addProperty("opacity", opacity);
        o.addProperty("locked", locked);
        return o;
    }

    public void layoutFromJson(JsonObject o) {
        try {
            Anchor a = Anchor.valueOf(o.get("anchor").getAsString());
            float x = o.get("x").getAsFloat();
            float y = o.get("y").getAsFloat();
            if (Float.isFinite(x) && Float.isFinite(y) && Math.abs(x) < 10000 && Math.abs(y) < 10000) {
                anchor = a;
                offX = x;
                offY = y;
            }
            if (o.has("scale")) {
                float s = o.get("scale").getAsFloat();
                if (Float.isFinite(s)) {
                    scale.set((double) Math.max(0.4f, Math.min(3f, s)));
                }
            }
            if (o.has("opacity")) {
                float op = o.get("opacity").getAsFloat();
                if (Float.isFinite(op)) {
                    opacity = Math.max(0.1f, Math.min(1f, op));
                }
            }
            if (o.has("locked")) {
                locked = o.get("locked").getAsBoolean();
            }
        } catch (Exception ignored) {
            // keep defaults
        }
    }
}
