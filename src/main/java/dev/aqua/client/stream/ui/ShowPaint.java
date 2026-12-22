package dev.aqua.client.stream.ui;

import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.chat.Platform;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.hud.StreamPaint;
import dev.aqua.client.stream.show.ShowRunner;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/** The words over a draw animation: title, how the names are shown, and the winner's card. Units: the screen is 720 high. */
public final class ShowPaint {
    public static final float CARD_H = 92;

    private ShowPaint() {}

    /** Units per GUI pixel for a surface of this size; narrow windows shrink a little more. */
    public static float scale(float w, float h) {
        return Math.min(h / 720f, w / 900f);
    }

    /** {@code w}, {@code h} in units. {@code cardBottom} is where the winner's card ends. */
    public static void draw(DrawContext ctx, float w, float h, float cardBottom, float alpha) {
        ShowRunner r = ShowRunner.get();
        String title = r.title().isEmpty() ? "Giveaway" : r.title();
        String prize = r.prize();
        float in = Anim.easeOutCubic(Anim.clamp01(r.time() * 2.2f)) * alpha;
        float tw = R2D.width(title, 17, Weight.BOLD), pw = prize.isEmpty() ? 0 : R2D.width(prize, 15, Weight.MEDIUM) + 26;
        float bw = tw + pw + 44, y = 18 - 20 * (1 - in);
        Glass.toast(ctx, w / 2 - bw / 2, y, bw, 40, 20, in);
        R2D.textMid(ctx, title, w / 2 - bw / 2 + 22, y + 20, 17, Weight.BOLD, Colors.fade(0xFFFFFFFF, in));
        if (!prize.isEmpty()) {
            R2D.circle(ctx, w / 2 - bw / 2 + 22 + tw + 13, y + 20, 2, Colors.fade(0x99FFFFFF, in));
            R2D.textMid(ctx, prize, w / 2 - bw / 2 + 22 + tw + 26, y + 20, 15, Weight.MEDIUM, Colors.fade(0xFFE4EBF3, in));
        }
        String cap = r.caption();
        if (!cap.isEmpty()) {
            float a = Anim.clamp01(r.time() * 1.6f - 0.6f) * alpha;
            float cw = R2D.width(cap, 13, Weight.MEDIUM) + 28;
            Glass.toast(ctx, w / 2 - cw / 2, y + 48, cw, 28, 14, a);
            R2D.textCentered(ctx, cap, w / 2, y + 62, 13, Weight.MEDIUM, Colors.fade(0xFFF1F5F9, a));
        }
        Giveaway.Draw d = r.draw();
        float since = r.sinceReveal() - 0.55f;
        if (d == null || !r.revealed() || since <= 0) {
            return;
        }
        float k = Anim.clamp01(since / 0.5f), a = Anim.clamp01(since / 0.25f) * alpha, pop = Anim.easeOutBack(k);
        ItemStack item = Giveaway.get().prize.item;
        String name = AquaFont.ellipsize(d.winner().name(), 330, 28, Weight.BOLD);
        String where = d.winner().platform() == Platform.MANUAL ? "" : " on " + d.winner().platform().label;
        String small = r.isPreview() ? "Sample name. Nobody has won anything." : "Won with a chance of " + d.odds();
        float cw = Math.max(330, 92 + Math.max(R2D.width(name, 28, Weight.BOLD), R2D.width(small, 13, Weight.MEDIUM)) + (item.isEmpty() ? 28 : 100));
        float x = w / 2 - cw / 2, cy = cardBottom - CARD_H / 2;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(w / 2, cy + 50 * (1 - Anim.easeOutCubic(k)));
        ctx.getMatrices().scale(0.8f + 0.2f * pop, 0.8f + 0.2f * pop);
        ctx.getMatrices().translate(-w / 2, -cy);
        float t = cardBottom - CARD_H;
        Glass.popup(ctx, x, t, cw, CARD_H, 26, a);
        R2D.outline(ctx, x, t, cw, CARD_H, 26, 1.4f, Colors.fade(Colors.withAlpha(0xFFFFD66B, 0.65f + 0.25f * (float) Math.sin(since * 3)), a));
        StreamPaint.avatar(ctx, x + 18, t + 17, 58, d.winner().name(), d.winner().platform() == Platform.MANUAL ? null : d.winner().platform(), a);
        R2D.textMid(ctx, r.isPreview() ? "Preview" : "Winner" + where, x + 92, t + 20, 13, Weight.SEMIBOLD, Colors.fade(0xFFFFD66B, a));
        R2D.textMid(ctx, name, x + 92, t + 45, 28, Weight.BOLD, Colors.fade(0xFFFFFFFF, a));
        R2D.textMid(ctx, small, x + 92, t + 71, 13, Weight.MEDIUM, Colors.fade(0xFFD3DCE7, a));
        if (!item.isEmpty()) {
            PrizeView.draw(ctx, item, x + cw - 88, t + 10, 72, a);
        }
        ctx.getMatrices().popMatrix();
    }
}
