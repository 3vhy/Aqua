package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.qol.StreamerMode;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;

/**
 * The world as Minecraft stores it: regions of 512 by 512 blocks, each with its number, and an arrow
 * where you stand. It only knows your own position; no terrain, players or blocks are shown.
 */
public final class RegionMapWidget extends HudWidget {
    private final NumberSetting regions = add(new NumberSetting("regions", "Regions across", 3, 1, 7, 2));
    private final BoolSetting numbers = add(new BoolSetting("numbers", "Region numbers", true));
    private static final float SIZE = 132f;
    private static final float PAD = 8f;

    public RegionMapWidget() {
        super("region_map", "Region Map", "Which region of the world you stand in.", Icon.GLOBE, false, Anchor.BOTTOM_LEFT, 10, -10, "map", "region", "chunks", "minimap");
        hide(align);
    }

    private boolean hidden() {
        StreamerMode sm = Aqua.modules().get(StreamerMode.class);
        return sm != null && sm.isEnabled() && sm.hideCoordinates();
    }

    @Override
    public float width(boolean preview) {
        return SIZE + PAD * 2;
    }

    @Override
    public float height(boolean preview) {
        return SIZE + PAD * 2 + 22;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        HudKit.surface(ctx, this, 0, 0, width(preview), height(preview), HudKit.CARD_R, alpha);
        double px = mc.player != null ? mc.player.getX() : 210;
        double pz = mc.player != null ? mc.player.getZ() : -90;
        boolean secret = hidden();
        int rx = (int) Math.floor(px / 512);
        int rz = (int) Math.floor(pz / 512);
        int n = regions.i();
        float cell = SIZE / n;
        float mid = PAD + SIZE / 2f;
        HudKit.well(ctx, PAD, PAD, SIZE, SIZE, 9, alpha);
        R2D.pushClip(ctx, PAD, PAD, SIZE, SIZE);
        // You stay in the middle; the grid slides under you.
        for (int i = -n / 2 - 1; i <= n / 2 + 1; i++) {
            for (int j = -n / 2 - 1; j <= n / 2 + 1; j++) {
                float x = mid + (float) ((rx + i) * 512.0 - px) / 512f * cell;
                float y = mid + (float) ((rz + j) * 512.0 - pz) / 512f * cell;
                if (i == 0 && j == 0) {
                    Paint.fill(ctx, x + 1, y + 1, cell - 2, cell - 2, 5, Colors.withAlpha(accentColor(), 0.22f * alpha));
                }
                Paint.border(ctx, x + 1, y + 1, cell - 2, cell - 2, 5, 1f, Colors.withAlpha(0xFFFFFFFF, 0.12f * alpha));
                if (numbers.on() && !secret && cell > 30) {
                    HudKit.text(ctx, this, (rx + i) + " " + (rz + j), x + 6, y + 10, 9f, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), 0.8f * alpha));
                }
            }
        }
        R2D.popClip(ctx);
        float yaw = mc.player != null ? mc.player.getYaw() : 200;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(mid, mid);
        ctx.getMatrices().rotate((float) Math.toRadians(yaw + 180));
        Paint.radial(ctx, 0, 0, 13, Colors.withAlpha(accentColor(), 0.4f * alpha));
        R2D.icon(ctx, Icon.HEADING, -8, -8, 16, Colors.withAlpha(0xFFFFFFFF, alpha));
        ctx.getMatrices().popMatrix();
        float cy = PAD + SIZE + 13;
        HudKit.text(ctx, this, "Region", PAD + 3, cy, HudKit.SMALL, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
        HudKit.textRight(ctx, this, secret ? "Hidden" : "r." + rx + "." + rz, PAD + SIZE - 3, cy, HudKit.SMALL, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), alpha));
    }
}
