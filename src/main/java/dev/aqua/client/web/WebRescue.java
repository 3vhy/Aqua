package dev.aqua.client.web;

import dev.aqua.client.design.Tokens;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.net.URI;

/**
 * The bar over a page whose video player gave up ("Something went wrong"): carry on at the same place,
 * sign in, or watch in the player's own browser. It lies on the page and works in page coordinates, so
 * it is the same on the phone, in a window and in VR mode.
 */
public final class WebRescue {
    /** What a press on the bar does. */
    enum Act { CONTINUE, SIGN_IN, OUTSIDE, CLOSE }

    private static final float GAP = 8, HIGH = 34;
    private static final String TITLE = "YouTube stopped this video";

    private record Button(Act act, String label, float x, float y, float w) {}

    private WebRescue() {}

    /** Bar as x, y, width, height in page pixels. */
    private static float[] bar(float w, float h) {
        boolean narrow = w < 620;
        float bw = Math.min(w - 16, narrow ? 380 : 600), bh = narrow ? 92 : 54;
        return new float[]{(w - bw) / 2, h - bh - 14, bw, bh, narrow ? 1 : 0};
    }

    private static Button[] buttons(float[] b) {
        String[] names = {"Continue", "Sign in", "My browser"};
        Act[] acts = {Act.CONTINUE, Act.SIGN_IN, Act.OUTSIDE};
        Button[] out = new Button[3];
        boolean narrow = b[4] > 0;
        float each = narrow ? (b[2] - 24 - GAP * 2) / 3 : 102;
        float x = narrow ? b[0] + 12 : b[0] + b[2] - 44 - each * 3 - GAP * 2;
        float y = narrow ? b[1] + b[3] - HIGH - 10 : b[1] + (b[3] - HIGH) / 2;
        for (int i = 0; i < 3; i++) {
            out[i] = new Button(acts[i], names[i], x + i * (each + GAP), y, each);
        }
        return out;
    }

    /** What is under this place on the page: null for the page itself; the bar's empty parts swallow presses. */
    static boolean covers(BrowserView v, double x, double y) {
        if (v.stoppedAt() < 0) {
            return false;
        }
        float[] b = bar(v.width(), v.height());
        return x >= b[0] && y >= b[1] && x < b[0] + b[2] && y < b[1] + b[3];
    }

    @Nullable
    static Act at(BrowserView v, double x, double y) {
        if (!covers(v, x, y)) {
            return null;
        }
        float[] b = bar(v.width(), v.height());
        for (Button q : buttons(b)) {
            if (x >= q.x && x < q.x + q.w && y >= q.y && y < q.y + HIGH) {
                return q.act;
            }
        }
        return x > b[0] + b[2] - 40 && y < b[1] + 54 ? Act.CLOSE : null;
    }

    /** Same as pressing "Continue" on the bar. */
    public static void carryOn(WebView v) {
        if (v instanceof BrowserView b && b.stopped()) {
            b.rescue(Act.CONTINUE);
        }
    }

    /** Draws the bar if the page needs it. The place is where the whole page is drawn. */
    public static void draw(DrawContext ctx, WebView view, float x, float y, float w, float h, float alpha) {
        if (!(view instanceof BrowserView v) || v.stoppedAt() < 0 || v.error() != null || v.width() <= 0) {
            return;
        }
        float k = w / v.width();
        float[] b = bar(v.width(), h / k);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(k, k);
        R2D.shadow(ctx, b[0], b[1] + 3, b[2], b[3], 18, 18, Colors.withAlpha(0xFF000000, 0.45f * alpha));
        R2D.round(ctx, b[0], b[1], b[2], b[3], 18, Colors.withAlpha(0xFF20242D, 0.97f * alpha));
        R2D.outline(ctx, b[0], b[1], b[2], b[3], 18, 1, Colors.withAlpha(0xFFFFFFFF, 0.16f * alpha));
        Button[] all = buttons(b);
        float mid = b[4] > 0 ? b[1] + 25 : b[1] + b[3] / 2;
        float room = b[4] > 0 ? b[2] - 60 : all[0].x - b[0] - 28;
        R2D.textMid(ctx, AquaFont.ellipsize(TITLE, room, 14, Weight.SEMIBOLD), b[0] + 16, mid, 14, Weight.SEMIBOLD, Colors.withAlpha(0xFFF4F6FA, alpha));
        Act hover = at(v, v.pointerX(), v.pointerY());
        for (Button q : all) {
            boolean main = q.act == Act.CONTINUE, hov = hover == q.act;
            R2D.round(ctx, q.x, q.y, q.w, HIGH, HIGH / 2, main ? Colors.withAlpha(Tokens.accent(), (hov ? 1f : 0.9f) * alpha)
                    : Colors.withAlpha(0xFFFFFFFF, (hov ? 0.24f : 0.14f) * alpha));
            R2D.textCentered(ctx, q.label, q.x + q.w / 2, q.y + HIGH / 2, 13, Weight.SEMIBOLD, Colors.withAlpha(main ? Tokens.onAccent() : 0xFFF4F6FA, alpha));
        }
        R2D.icon(ctx, Icon.CLOSE, b[0] + b[2] - 30, mid - 8, 16, Colors.withAlpha(0xFFFFFFFF, (hover == Act.CLOSE ? 1f : 0.6f) * alpha));
        ctx.getMatrices().popMatrix();
    }

    /** The same video from a second on (a little earlier, to find back in). */
    static String continueAt(String url, double seconds) {
        try {
            URI u = URI.create(url);
            if (!"/watch".equals(u.getPath()) || u.getRawQuery() == null) {
                return url;
            }
            StringBuilder q = new StringBuilder();
            for (String part : u.getRawQuery().split("&")) {
                if (!part.startsWith("t=") && !part.startsWith("start=") && !part.isEmpty()) {
                    q.append(q.isEmpty() ? "" : "&").append(part);
                }
            }
            int from = (int) Math.max(0, seconds - 2);
            if (from > 0) {
                q.append("&t=").append(from).append('s');
            }
            return u.getScheme() + "://" + u.getRawAuthority() + "/watch?" + q;
        } catch (IllegalArgumentException e) {
            return url;
        }
    }
}
