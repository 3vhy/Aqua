package dev.aqua.client.stream.hud;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.chat.Platform;
import dev.aqua.client.stream.giveaway.Entry;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

/** Small shared pictures of the streaming features. */
public final class StreamPaint {
    private StreamPaint() {}

    /** A round avatar with the name's initial, and a dot in the platform's colour. */
    public static void avatar(DrawContext ctx, float x, float y, float size, String name, @Nullable Platform p, float alpha) {
        if (alpha <= 0.01f) {
            return;
        }
        int c = Entry.color(name);
        R2D.roundGradientV(ctx, x, y, size, size, size / 2f, Colors.fade(Colors.brighten(c, 0.22f), alpha), Colors.fade(Colors.darken(c, 0.22f), alpha));
        R2D.textCentered(ctx, Entry.initial(name), x + size / 2f, y + size / 2f, size * 0.5f, Weight.BOLD, Colors.fade(0xFFFFFFFF, alpha));
        if (p != null) {
            float r = size * 0.17f, cx = x + size - r * 0.9f, cy = y + size - r * 0.9f;
            R2D.circle(ctx, cx, cy, r + Math.max(1f, size * 0.045f), Colors.fade(0xFF10151D, alpha));
            R2D.circle(ctx, cx, cy, r, Colors.fade(p.color, alpha));
        }
    }

    /** "3 s", "4 min", "2 h", "5 days". */
    public static String ago(long time) {
        long s = Math.max(0, (System.currentTimeMillis() - time) / 1000);
        return s < 5 ? "now" : s < 60 ? s + " s" : s < 3600 ? s / 60 + " min" : s < 86_400 ? s / 3600 + " h" : s / 86_400 + (s < 172_800 ? " day" : " days");
    }
}
