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
        bgOpacity = add(new NumberSetting("bg_opacity", "Background strength", 0.72, 0.0, 1.0, 0.02)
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

    /** Whether the element currently has anything to show outside the editor. */
    public boolean hasContent() {
        return true;
    }

    /**
     * HUD pixels per unit the element draws in. Elements built on the older GUI-unit capsules
     * ({@link Pill}, {@link Panel}) return 2, which makes them the same size as the new ones.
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
        float w = width(preview) * s;
        float h = height(preview) * s;
        float x = anchor.fx * screenW + offX - anchor.fx * w;
        float y = anchor.fy * baseHeight(anchor, screenH) + offY - anchor.fy * h;
        x = Math.max(0, Math.min(screenW - w, x));
        y = Math.max(0, Math.min(screenH - h, y));
        sx = x;
        sy = y;
        sw = w;
        sh = h;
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
