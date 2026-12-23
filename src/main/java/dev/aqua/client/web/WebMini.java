package dev.aqua.client.web;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.KeySetting;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

/** The mini player: a web page's video (or the page itself) in a corner while you play. */
public final class WebMini extends HudWidget {
    private static final float W = 340;
    @Nullable private static WebView pinned;

    private final BoolSetting follow = add(new BoolSetting("follow", "Follow playing videos", true)
            .describe("A video that still plays when you close the browser moves here by itself"));
    private final BoolSetting onlyVideo = add(new BoolSetting("only_video", "Only the video", true).describe("Off shows the whole page"));
    private final KeySetting playKey = add(new KeySetting("play_key", "Play or pause key"));
    private final KeySetting muteKey = add(new KeySetting("mute_key", "Sound key"));
    private final KeySetting closeKey = add(new KeySetting("close_key", "Close key"));
    private final Anim ratio = new Anim(0.5625f, 180f);
    private final Anim icon = new Anim(0f, 200f);

    public WebMini() {
        super("web_mini", "Mini Player", "A web video in a corner while you play. Press the mini player button in the browser, or just close the browser "
                + "while a video plays.", Icon.WEB_MINI, true, Anchor.BOTTOM_RIGHT, -12, -12, "video", "picture in picture", "youtube", "web", "browser");
        hide(align, accent, shadow);
    }

    // ------------------------------------------------------------------ which page

    /** Shows a page in the corner; it keeps running while no browser window is open. */
    public static void pin(WebView v) {
        if (pinned != null && pinned != v && !pinned.closed()) {
            pinned.setVisible(false);
        }
        pinned = v;
        v.setVisible(true);
        WebMini m = Aqua.modules().get(WebMini.class);
        if (m != null && !m.isEnabled()) {
            m.setEnabled(true, false);
        }
    }

    public static void unpin() {
        WebView v = pinned;
        pinned = null;
        if (v != null && !v.closed() && !(mc.currentScreen instanceof WebScreen s && s.page() == v)) {
            v.setVisible(false);
        }
    }

    public static boolean pinned(@Nullable WebView v) {
        return v != null && v == pinned;
    }

    /** The browser window closes with this page in front. */
    static void browserClosed(@Nullable WebView v) {
        WebMini m = Aqua.modules().get(WebMini.class);
        if (m == null || !m.isEnabled()) {
            pinned = null;
        } else if (v != null && m.follow.on() && pinned == null && v.media() != null && v.media().playing() && v.media().video()) {
            pinned = v;
        }
    }

    @Override
    protected void onDisable() {
        unpin();
    }

    @Override
    public void onTick() {
        if (pinned != null && pinned.closed()) {
            pinned = null;
        }
    }

    @Override
    public void onKeySetting(KeySetting key) {
        if (pinned == null) {
            return;
        }
        if (key == playKey) {
            pinned.playPause();
        } else if (key == muteKey) {
            pinned.setMuted(!pinned.muted());
        } else if (key == closeKey) {
            unpin();
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public boolean hasContent() {
        return pinned != null && !pinned.closed() && pinned.texture() != null && !(mc.currentScreen instanceof WebScreen);
    }

    /** The part of the page to show, in CSS pixels: x, y, width, height. */
    private float[] part(WebView v) {
        WebMedia m = v.media();
        if (onlyVideo.on() && m != null && m.hasPicture()) {
            float x0 = Math.max(0, m.x()), y0 = Math.max(0, m.y());
            float x1 = Math.min(v.width(), m.x() + m.width()), y1 = Math.min(v.height(), m.y() + m.height());
            if (x1 - x0 > 40 && y1 - y0 > 30) {
                return new float[]{x0, y0, x1 - x0, y1 - y0};
            }
        }
        return new float[]{0, 0, v.width(), v.height()};
    }

    private float shape() {
        if (hasContent()) {
            float[] p = part(pinned);
            ratio.target(Math.max(0.4f, Math.min(1.9f, p[3] / p[2])));
        }
        return ratio.get();
    }

    /** Tall pictures get narrower instead of filling the screen's height. */
    @Override
    public float width(boolean preview) {
        float r = preview ? 0.5625f : shape();
        return r > 1f ? Math.max(170, W * 1.15f / r) : W;
    }

    @Override
    public float height(boolean preview) {
        return width(preview) * (preview ? 0.5625f : shape());
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        float w = width(preview), h = height(preview);
        R2D.shadow(ctx, 0, 3, w, h, 14, 14, Colors.withAlpha(0xFF000000, 0.4f * alpha));
        if (!hasContent()) {
            R2D.roundGradientV(ctx, 0, 0, w, h, 14, Colors.withAlpha(0xFF2A3344, alpha), Colors.withAlpha(0xFF161B25, alpha));
            R2D.icon(ctx, Icon.PLAY, w / 2 - 16, h / 2 - 24, 32, Colors.withAlpha(0xFFFFFFFF, 0.9f * alpha));
            R2D.textCentered(ctx, "Preview", w / 2, h / 2 + 26, 13, Weight.MEDIUM, Colors.withAlpha(0xFFB8C0CE, alpha));
            rim(ctx, w, h, alpha);
            return;
        }
        WebView v = pinned;
        float[] p = part(v);
        R2D.round(ctx, 0, 0, w, h, 14, Colors.withAlpha(0xFF000000, alpha));
        if (v.error() != null) {
            WebDraw.page(ctx, v, 0, 0, w, h, 14, 14, 11, alpha);
        } else {
            WebDraw.picture(ctx, v.texture(), 0, 0, w, h, 14, 14, p[0] / v.width(), p[1] / v.height(), (p[0] + p[2]) / v.width(), (p[1] + p[3]) / v.height(), alpha);
        }
        WebMedia m = v.media();
        if (m != null) {
            float pause = icon.target(!m.playing()).get();
            if (pause > 0.01f) {
                R2D.round(ctx, 0, 0, w, h, 14, Colors.withAlpha(0xFF000000, 0.35f * pause * alpha));
                R2D.icon(ctx, Icon.PAUSE, w / 2 - 15, h / 2 - 15, 30, Colors.withAlpha(0xFFFFFFFF, pause * alpha));
            }
            if (m.duration() > 0) {
                float f = (float) Math.max(0, Math.min(1, m.position() / m.duration()));
                R2D.round(ctx, 12, h - 9, w - 24, 3, 1.5f, Colors.withAlpha(0xFFFFFFFF, 0.3f * alpha));
                R2D.round(ctx, 12, h - 9, Math.max(3, (w - 24) * f), 3, 1.5f, Colors.withAlpha(Tokens.accent(), alpha));
            }
        }
        if (v.muted()) {
            HudKit.icon(ctx, this, Icon.WEB_MUTED, w - 26, 10, 16, Colors.withAlpha(0xFFFFFFFF, 0.9f * alpha));
        }
        if (m == null) {
            String t = AquaFont.ellipsize(v.title(), w - 28, 11, Weight.SEMIBOLD);
            R2D.round(ctx, 8, h - 27, R2D.width(t, 11, Weight.SEMIBOLD) + 14, 19, 9.5f, Colors.withAlpha(0xFF000000, 0.6f * alpha));
            R2D.textMid(ctx, t, 15, h - 17.5f, 11, Weight.SEMIBOLD, Colors.withAlpha(0xFFFFFFFF, alpha));
        }
        rim(ctx, w, h, alpha);
    }

    private static void rim(DrawContext ctx, float w, float h, float alpha) {
        R2D.outlineGradientV(ctx, 0, 0, w, h, 14, 1.2f, R2D.ALL, Colors.withAlpha(0xFFFFFFFF, 0.35f * alpha), Colors.withAlpha(0xFFFFFFFF, 0.1f * alpha));
    }
}
