package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.Aqua;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;

/** Crisp, customisable crosshair (R4 0:54 "Crosshair"). Purely cosmetic - no aiming aid. */
public final class CustomCrosshair extends Module {
    public enum Style implements EnumSetting.Displayable {
        CROSS("Cross"), CROSS_DOT("Cross + dot"), DOT("Dot"), CIRCLE("Circle"), T("T-shape"), CIRCLE_DOT("Circle + dot"),
        BRACKETS("Corner brackets"), CHEVRON("Chevron");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    /** Ready-made looks; picking one fills in the settings below it. */
    public enum Preset implements EnumSetting.Displayable {
        CUSTOM("My own", null, 0, 0, 0, 0, false),
        PRECISE("Precise", Style.CROSS_DOT, 0xFFFFFFFF, 4, 3, 1, true),
        MINT("Mint", Style.CROSS, 0xFF4DFFB8, 5, 2, 1.25, true),
        PEARL("Pearl", Style.DOT, 0xFFFFFFFF, 5, 2, 1.5, true),
        HALO("Halo", Style.CIRCLE_DOT, 0xFF8FE9FF, 5.5, 2, 1, true),
        LENS("Lens", Style.BRACKETS, 0xFFFFFFFF, 6, 2, 1, true),
        ARROW("Arrow", Style.CHEVRON, 0xFFFFC24D, 5, 2, 1.5, true),
        WIDE("Wide", Style.CROSS, 0xFFFFFFFF, 7, 5, 1, true),
        COMPACT("Compact", Style.CROSS, 0xFFFF6B8A, 3, 1, 1.5, true);

        final String l;
        @org.jetbrains.annotations.Nullable final Style style;
        final int color;
        final double size;
        final double gap;
        final double thickness;
        final boolean outline;

        Preset(String l, Style style, int color, double size, double gap, double thickness, boolean outline) {
            this.l = l;
            this.style = style;
            this.color = color;
            this.size = size;
            this.gap = gap;
            this.thickness = thickness;
            this.outline = outline;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Preset> preset = add(new EnumSetting<>("preset", "Preset", Preset.CUSTOM));
    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Style", Style.CROSS));
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFFFFFFFF, true, false));
    private final NumberSetting size = add(new NumberSetting("size", "Size", 5, 2, 12, 0.5));
    private final NumberSetting gap = add(new NumberSetting("gap", "Gap", 2, 0, 8, 0.5).visibleWhen(this::hasGap));
    private final NumberSetting thickness = add(new NumberSetting("thickness", "Thickness", 1, 0.5, 3, 0.25));
    private final BoolSetting outline = add(new BoolSetting("outline", "Outline", true));
    private final BoolSetting spread = add(new BoolSetting("spread", "Open up while moving", false).visibleWhen(this::hasGap));
    private final BoolSetting cooldown = add(new BoolSetting("cooldown", "Attack cooldown", true)
            .describe("A thin bar under the crosshair while your attack recharges, if Minecraft's own is set to Crosshair"));
    private final Anim open = new Anim(0f, 140f);
    private boolean applying;

    public CustomCrosshair() {
        super("crosshair", "Custom Crosshair", "A crisp crosshair, from ready-made looks or your own.", Category.RENDER, false, "crosshair", "reticle", "aim");
        preset.onChange(p -> apply(p));
        style.onChange(v -> edited());
        color.onChange(v -> edited());
        size.onChange(v -> edited());
        gap.onChange(v -> edited());
        thickness.onChange(v -> edited());
        outline.onChange(v -> edited());
    }

    private boolean hasGap() {
        return switch (style.get()) {
            case CROSS, CROSS_DOT, T -> true;
            default -> false;
        };
    }

    private void apply(Preset p) {
        if (p.style == null || applying) {
            return;
        }
        applying = true;
        try {
            style.set(p.style);
            color.set(p.color);
            size.set(p.size);
            gap.set(p.gap);
            thickness.set(p.thickness);
            outline.set(p.outline);
        } finally {
            applying = false;
        }
    }

    /** Changing any part of a preset makes it your own. */
    private void edited() {
        Preset p = preset.get();
        if (applying || p.style == null) {
            return;
        }
        if (style.get() != p.style || color.get() != p.color || size.d() != p.size || gap.d() != p.gap || thickness.d() != p.thickness
                || outline.on() != p.outline) {
            applying = true;
            preset.set(Preset.CUSTOM);
            applying = false;
        }
    }

    public void draw(DrawContext ctx) {
        if (mc.player == null || mc.interactionManager == null || !mc.options.getPerspective().isFirstPerson() || mc.options.hudHidden) {
            return;
        }
        // Like Minecraft's, it goes away in spectator mode.
        if (mc.interactionManager.getCurrentGameMode() == net.minecraft.world.GameMode.SPECTATOR) {
            return;
        }
        float px = 1f / Math.max(1, mc.getWindow().getScaleFactor());
        float t = Math.max(px, snap(thickness.f(), px));
        // The middle of the crosshair sits on the pixel grid, so every arm is equally sharp.
        float cx = centre(ctx.getScaledWindowWidth() / 2f, t, px), cy = centre(ctx.getScaledWindowHeight() / 2f, t, px);
        int c = color.color();
        open.target(spread.on() && mc.player.getVelocity().horizontalLengthSquared() > 0.006);
        float s = snap(size.f(), px), g = snap(gap.f() + open.get() * 2.5f, px);
        if (outline.on()) {
            shape(ctx, cx, cy, s, g, t, Math.max(px, 0.5f), Colors.withAlpha(0x000000, Colors.a(c) * 0.55f));
        }
        shape(ctx, cx, cy, s, g, t, 0f, c);
        AttackIndicator ai = Aqua.modules().get(AttackIndicator.class);
        if (cooldown.on() && (ai == null || !ai.isEnabled())
                && mc.options.getAttackIndicator().getValue() == net.minecraft.client.option.AttackIndicator.CROSSHAIR) {
            float p = mc.player.getAttackCooldownProgress(0f);
            if (p < 1f) {
                AttackIndicator.bar(ctx, cx, cy + Math.max(9f, g + s + 4f), 14f, p, c);
            }
        }
    }

    private static float snap(float v, float px) {
        return Math.round(v / px) * px;
    }

    private static float centre(float mid, float thickness, float px) {
        return snap(mid - thickness / 2f, px) + thickness / 2f;
    }

    /** One pass of the shape, grown by {@code pad} on every side (the outline pass). */
    private void shape(DrawContext ctx, float cx, float cy, float s, float g, float t, float pad, int c) {
        float h = t / 2f;
        switch (style.get()) {
            case DOT -> R2D.circle(ctx, cx, cy, t + 0.3f + pad, c);
            case CIRCLE, CIRCLE_DOT -> {
                R2D.ring(ctx, cx, cy, s + pad, t + pad * 2, c);
                if (style.is(Style.CIRCLE_DOT)) {
                    R2D.circle(ctx, cx, cy, t * 0.75f + pad, c);
                }
            }
            case BRACKETS -> {
                float arm = Math.max(t * 1.5f, s * 0.45f);
                for (int i = 0; i < 4; i++) {
                    int dx = i % 2 == 0 ? -1 : 1, dy = i < 2 ? -1 : 1;
                    float x = cx + dx * s, y = cy + dy * s;
                    box(ctx, Math.min(x, x - dx * arm), y - h, arm, t, pad, c);
                    // Starts past the corner, so see-through colours do not overlap there.
                    box(ctx, x - h, dy < 0 ? y + h + pad : y - arm, t, arm - h - pad, dy < 0 ? pad : pad, c);
                }
            }
            case CHEVRON -> {
                R2D.line(ctx, cx - s * 0.8f, cy + s * 0.8f, cx, cy, t + pad * 2, c);
                R2D.line(ctx, cx, cy, cx + s * 0.8f, cy + s * 0.8f, t + pad * 2, c);
            }
            default -> {
                if (!style.is(Style.T)) {
                    box(ctx, cx - h, cy - g - s, t, s, pad, c);
                }
                box(ctx, cx - h, cy + g, t, s, pad, c);
                box(ctx, cx - g - s, cy - h, s, t, pad, c);
                box(ctx, cx + g, cy - h, s, t, pad, c);
                if (style.is(Style.CROSS_DOT)) {
                    R2D.circle(ctx, cx, cy, t * 0.7f + pad, c);
                }
            }
        }
    }

    private static void box(DrawContext ctx, float x, float y, float w, float h, float pad, int c) {
        R2D.round(ctx, x - pad, y - pad, w + pad * 2, h + pad * 2, Math.min(w, h) * 0.3f + pad, c);
    }
}
