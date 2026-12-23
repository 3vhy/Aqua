package dev.aqua.client.donut.money.fx;

import dev.aqua.client.design.Paint;
import dev.aqua.client.donut.money.Money;
import dev.aqua.client.donut.money.ui.Heads;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;

/** The glass plate with the payer's head, the amount counting up, and a model of the tier. */
public final class Banner {
    private Banner() {}

    private static final int WHITE = 0xFFFFFFFF;

    /** Units of a 1080p layout per interface unit, never so small that text cannot be read. */
    public static float scale(int guiW, int guiH) {
        double f = net.minecraft.client.MinecraftClient.getInstance().getWindow().getScaleFactor();
        double px = Math.max(guiH * f / 1080.0, Math.min(0.72, guiW * f / 1000.0));
        return (float) (px / f);
    }

    static void draw(DrawContext ctx, Show s, float at, boolean full, boolean still) {
        int gw = ctx.getScaledWindowWidth(), gh = ctx.getScaledWindowHeight();
        float k = scale(gw, gh);
        float in = still ? Show.smooth(s.t / 0.4f) : Anim.easeOutBack(Anim.clamp01(s.t / 0.55f));
        float a = Show.smooth(s.t / 0.3f) * Show.smooth((s.tier.seconds - s.t) / 0.7f);
        if (a < 0.01f) {
            return;
        }
        int o = s.tier.ordinal();
        float size = new float[]{38, 42, 52, 56, 64, 76}[o];
        String all = full ? Money.full(s.amount) : Money.brief(s.amount);
        if (AquaFont.width(all, size, Weight.BOLD) * k > gw * 0.62f) {
            all = Money.brief(s.amount);
        }
        float amountW = AquaFont.width(all, size, Weight.BOLD);
        String who = s.incoming ? s.player + " paid you" : "You paid " + s.player;
        float head = size * 1.08f, model = size * 1.62f, pad = 20 + o * 2;
        float textW = Math.max(amountW, AquaFont.width(who, 17, Weight.SEMIBOLD) + 24 + AquaFont.width(s.tier.title, 13, Weight.SEMIBOLD) + 20);
        float h = size + 24 + pad * 1.5f;
        float w = pad + head + 18 + textW + 14 + model + pad * 0.6f;
        var m = ctx.getMatrices();
        m.pushMatrix();
        float grow = still ? 1f : 0.86f + 0.14f * in;
        m.translate(gw / 2f, gh * at + h * k / 2f - (still ? 0 : (1 - Math.min(1, in)) * 30 * k));
        m.scale(k * grow, k * grow);
        m.translate(-w / 2f, -h / 2f);

        Paint.glow(ctx, 0, 0, w, h, h * 0.32f, 22 + o * 7, Colors.withAlpha(s.tier.color, (0.20f + 0.03f * o) * a));
        MoneyGlass.panel(ctx, 0, 0, w, h, h * 0.32f, a, 0.40f);
        Paint.gradientH(ctx, 0, 0, w, h, h * 0.32f, Colors.withAlpha(s.tier.color, 0.05f * a), Colors.withAlpha(s.tier.color, 0.24f * a));

        Heads.draw(ctx, s.player, pad + head / 2f, h / 2f, head, a);
        float x = pad + head + 18, top = pad * 0.72f;
        AquaFont.draw(ctx, who, x, top, 17, Weight.SEMIBOLD, Colors.withAlpha(0xFFE9EDF4, 0.92f * a));
        float tagW = AquaFont.width(s.tier.title, 13, Weight.SEMIBOLD) + 18;
        float tx = x + textW - tagW, ty = top;
        Paint.fill(ctx, tx, ty, tagW, 21, 10.5f, Colors.withAlpha(s.tier.color, 0.26f * a));
        Paint.border(ctx, tx, ty, tagW, 21, 10.5f, 1f, Colors.withAlpha(s.tier.light, 0.45f * a));
        R2D.textCentered(ctx, s.tier.title, tx + tagW / 2f, ty + 10.5f, 13, Weight.SEMIBOLD, Colors.withAlpha(s.tier.light, a));

        // The amount counts up quickly at first, then settles on the exact figure.
        float c = still ? 1f : Anim.easeOutCubic(Anim.clamp01((s.t - 0.15f) / Math.min(1.9f, s.tier.seconds * 0.34f)));
        long now = c >= 1f ? s.amount : (long) (s.amount * (double) c);
        String text = all.contains(",") || !all.matches(".*[KMBTQ]") ? Money.full(now) : Money.brief(now);
        float ay = top + 24;
        metal(ctx, text, x, ay, size, s.tier, a);
        if (!still) {
            shine(ctx, text, x, ay, size, a, ((s.t - 0.9f) % 2.6f) / 1.1f);
        }
        float cx = w - pad * 0.6f - model / 2f, spin = still ? 0.5f : s.t;
        model(ctx, s.tier, cx, h / 2f, model, spin, a * Math.min(1f, s.t * 3f));
        if (s.preview) {
            float pw = AquaFont.width("Preview", 13, Weight.SEMIBOLD) + 22;
            MoneyGlass.panel(ctx, w / 2f - pw / 2f, h + 10, pw, 24, 12, a, 0.5f);
            R2D.textCentered(ctx, "Preview", w / 2f, h + 22, 13, Weight.SEMIBOLD, Colors.withAlpha(0xFFE9EDF4, a));
        }
        m.popMatrix();
    }

    /** Large type filled with a gradient from the tier's light to its colour. */
    public static void metal(DrawContext ctx, String text, float x, float y, float size, Tier tier, float a) {
        float h = AquaFont.height(size, Weight.BOLD), w = AquaFont.width(text, size, Weight.BOLD) + 4;
        float cap = size * 0.76f, capTop = y + (h - cap) / 2f;
        int strips = 7;
        // The whole word first: the strips over it may leave hairlines between them at odd scales.
        AquaFont.draw(ctx, text, x, y, size, Weight.BOLD, Colors.withAlpha(tier.light, a));
        for (int i = 0; i < strips; i++) {
            float y0 = i == 0 ? y : Math.round(capTop + cap * i / strips), y1 = i == strips - 1 ? y + h : Math.round(capTop + cap * (i + 1) / strips);
            float t = i / (strips - 1f);
            // Light at the top, a darker band under the middle, light again at the foot: polished metal.
            int c = t < 0.5f ? Colors.lerp(WHITE, tier.light, t * 2) : Colors.lerp(Colors.lerp(tier.light, tier.color, 0.85f), tier.light, (t - 0.5f) * 1.5f);
            R2D.pushClip(ctx, x - 4, y0 - 0.5f, w + 8, y1 - y0 + 1);
            AquaFont.draw(ctx, text, x, y, size, Weight.BOLD, Colors.withAlpha(c, a));
            R2D.popClip(ctx);
        }
    }

    private static void shine(DrawContext ctx, String text, float x, float y, float size, float a, float t) {
        if (t < 0 || t > 1) {
            return;
        }
        float w = AquaFont.width(text, size, Weight.BOLD), h = AquaFont.height(size, Weight.BOLD);
        for (int i = -3; i <= 3; i++) {
            float sx = Math.round(x + t * (w + 60) - 30 + i * 6);
            R2D.pushClip(ctx, sx, y, 6, h);
            AquaFont.draw(ctx, text, x, y, size, Weight.BOLD, Colors.withAlpha(WHITE, a * (0.75f - Math.abs(i) * 0.2f)));
            R2D.popClip(ctx);
        }
    }

    /** An angle that keeps turning but lingers while a face shows, so a flat thing is rarely seen edge-on. */
    public static float spin(float a) {
        return a - 0.42f * (float) Math.sin(2 * a);
    }

    /** The tier's model, turning. */
    public static void model(DrawContext ctx, Tier tier, float cx, float cy, float size, float t, float grow) {
        if (grow < 0.02f) {
            return;
        }
        float unit = size / 12f * grow;
        MeshView.mesh(ctx, cx, cy, size * 0.62f, unit, ms -> {
            ms.multiply(new org.joml.Quaternionf().rotateX(-0.22f).rotateY(spin(t * 1.7f)));
        }, mesh -> {
            switch (tier) {
                case COIN -> MoneyMeshes.COPPER_COIN_FINE.draw(mesh.rotatedX(-90, 0, 0));
                case SILVER -> MoneyMeshes.SILVER_COIN_FINE.draw(mesh.rotatedX(-90, 0, 0));
                case GOLD -> MoneyMeshes.GOLD_COIN_FINE.draw(mesh.rotatedX(-90, 0, 0));
                case DIAMOND -> MoneyMeshes.GEM.draw(mesh.scaled(1.25f, 1.25f, 1.25f, 0, 0.6f, 0));
                case NEBULA -> MoneyMeshes.PLANETS[1].draw(mesh.rotatedX(-20, 0, 0).scaled(0.72f, 0.72f, 0.72f, 0, 0, 0));
                case MYTHIC -> MoneyMeshes.MYTHIC_COIN.draw(mesh.rotatedX(-90, 0, 0).scaled(0.88f, 0.88f, 0.88f, 0, 0, 0));
            }
        });
    }
}
