package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

/**
 * Heading compass. Strip: {@code NW | | N | | NE | | E} sliding under a centre mark, North in the
 * accent, with your bearing in degrees beneath. Dial: a small round compass. It only shows which
 * way you face, never entities, players or blocks.
 */
public final class CompassWidget extends HudWidget {
    public enum Style implements EnumSetting.Displayable {
        STRIP("Strip"), DIAL("Dial");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Style", Style.STRIP));
    private final BoolSetting degrees = add(new BoolSetting("degrees", "Degrees", true).describe("Your bearing under the strip, like 37°"));

    private static final float STRIP_W = 264f;
    private static final float STRIP_H = 32f;
    private static final float PX_PER_DEG = 1.5f;
    private static final float DIAL = 88f;
    private static final String[] NAMES = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    public CompassWidget() {
        super("compass", "Compass", "Shows the direction you are facing.", Icon.COMPASS, true, Anchor.TOP_CENTER, 0, 10,
                "direction", "heading", "north", "bearing");
        hide(align);
    }

    /** Compass bearing: 0 = north, 90 = east, 180 = south, 270 = west. */
    private float bearing() {
        if (mc.player == null) {
            return 37f;
        }
        float yaw = mc.player.getYaw(mc.getRenderTickCounter().getTickProgress(true));
        // Minecraft yaw: 0 = south, 90 = west, 180 = north, -90 = east.
        float b = MathHelper.wrapDegrees(yaw + 180f);
        return b < 0 ? b + 360f : b;
    }

    @Override
    public float width(boolean preview) {
        return style.is(Style.DIAL) ? DIAL : STRIP_W;
    }

    @Override
    public float height(boolean preview) {
        if (style.is(Style.DIAL)) {
            return DIAL + (degrees.on() ? 20 : 0);
        }
        return STRIP_H + (degrees.on() ? 28 : 6);
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        if (style.is(Style.DIAL)) {
            drawDial(ctx, alpha);
        } else {
            drawStrip(ctx, alpha);
        }
    }

    private void drawStrip(DrawContext ctx, float alpha) {
        float w = STRIP_W;
        float b = bearing();
        HudKit.surface(ctx, this, 0, 0, w, height(false), degrees.on() ? HudKit.CARD_R + 2 : height(false) / 2f, alpha);
        int text = Tokens.textPrimary();
        int acc = accentColor();
        float cy = STRIP_H / 2f + 2f;
        R2D.pushClip(ctx, 6, 0, w - 12, STRIP_H);
        // Ticks every 15 degrees, names every 45.
        int first = (int) Math.floor((b - 95) / 15f);
        int last = (int) Math.ceil((b + 95) / 15f);
        for (int i = first; i <= last; i++) {
            float deg = i * 15f;
            float x = w / 2f + (deg - b) * PX_PER_DEG;
            float fade = 1f - Math.min(1f, Math.abs(x - w / 2f) / (w / 2f - 8));
            fade = fade * fade * (3 - 2 * fade);
            if (fade <= 0.01f) {
                continue;
            }
            int idx = Math.floorMod(i, 24);
            if (idx % 3 == 0) {
                String n = NAMES[idx / 3];
                boolean cardinal = n.length() == 1;
                int c = "N".equals(n) ? acc : text;
                float size = cardinal ? 17f : 13.5f;
                HudKit.textCentered(ctx, this, n, x, cy, size, cardinal ? Weight.BOLD : Weight.SEMIBOLD,
                        Colors.withAlpha(c, alpha * fade * (cardinal ? 1f : 0.82f)));
            } else {
                Paint.fill(ctx, x - 0.75f, cy - 3.5f, 1.5f, 7f, 0.75f, Colors.withAlpha(text, alpha * fade * 0.35f));
            }
        }
        R2D.popClip(ctx);
        // Centre mark and the bearing.
        Paint.gradientH(ctx, w / 2f - 9, STRIP_H - 0.5f, 18, 2.5f, 1.25f, Colors.withAlpha(accented() ? Tokens.gradientStart() : acc, alpha),
                Colors.withAlpha(accented() ? Tokens.gradientEnd() : acc, alpha));
        if (degrees.on()) {
            HudKit.textCentered(ctx, this, Math.round(b) % 360 + "°", w / 2f, STRIP_H + 14f, 13.5f, Weight.SEMIBOLD,
                    Colors.withAlpha(Tokens.textPrimary(), 0.92f * alpha));
        }
    }

    private void drawDial(DrawContext ctx, float alpha) {
        float r = DIAL / 2f;
        float b = bearing();
        if (showBackground()) {
            HudKit.surface(ctx, this, 0, 0, DIAL, DIAL, r, alpha);
        }
        int text = Tokens.textPrimary();
        int acc = accentColor();
        R2D.ring(ctx, r, r, r - 24, 1f, Colors.withAlpha(text, 0.15f * alpha));
        for (int i = 0; i < 4; i++) {
            String n = NAMES[i * 2];
            // Screen angle: the way you face points up.
            double a = Math.toRadians(i * 90 - b - 90);
            float x = r + (float) Math.cos(a) * (r - 13);
            float y = r + (float) Math.sin(a) * (r - 13);
            HudKit.textCentered(ctx, this, n, x, y, 13.5f, Weight.BOLD, Colors.withAlpha("N".equals(n) ? acc : text, alpha));
        }
        Paint.fill(ctx, r - 1.25f, 9, 2.5f, 9, 1.25f, Colors.withAlpha(acc, alpha));
        Paint.circle(ctx, r, r, 2.5f, Colors.withAlpha(acc, alpha));
        if (degrees.on()) {
            HudKit.textCentered(ctx, this, Math.round(b) % 360 + "°", r, DIAL + 11, 14f, Weight.SEMIBOLD,
                    Colors.withAlpha(Tokens.textPrimary(), 0.92f * alpha));
        }
    }
}
