package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.hud.hotbar.SweepState;
import dev.aqua.client.hud.island.Island;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.music.Track;
import dev.aqua.client.notify.Notification;
import dev.aqua.client.notify.Notifications;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * One glass shape at the top that is always just as big as what it has to say: a slim capsule with
 * the brand or the song that is playing, and a larger card for a new song, a message or a live
 * activity (see {@link Island}). It springs from one size to the next while the contents cross-fade.
 */
public final class IslandWidget extends HudWidget {
    private final BoolSetting showMusic = add(new BoolSetting("music", "Show playing music", true));
    private final BoolSetting showIdle = add(new BoolSetting("idle", "Show brand when idle", true));

    private static final float SLIM = 34f;
    private static final float TALL = 58f;
    private static final float TILE = 38f;
    private static final float MAX_TEXT = 260f;
    /** How long a new song stays open before it folds into the slim capsule. */
    private static final long OPEN_MS = 3500;

    /** Everything needed to draw one state; two views with the same key are the same thing, updated. */
    private record View(Object key, boolean tall, @Nullable Icon icon, @Nullable Identifier art, int tone, String title, String sub, String trailing,
                        float progress, boolean music) {}

    private final Spring width = new Spring(120f, Motion.BOUNCY);
    private final Spring height = new Spring(SLIM, Motion.BOUNCY);
    private final Spring swap = new Spring(1f, Motion.SNAPPY);
    private View view;
    @Nullable private View leaving;
    private boolean placed;
    private String track = "";
    private long trackSince;

    public IslandWidget() {
        super("island", "Island", "Brand, now playing and notifications in one shape that grows and folds.", Icon.BELL, false, Anchor.TOP_CENTER, 0, 10,
                "notifications", "dynamic island", "now playing", "live activity");
        hide(align);
        view = brand();
    }

    private View brand() {
        return new View("brand", false, null, WatermarkWidget.EMBLEM, 0, Aqua.NAME, "", "", -1f, false);
    }

    /** What the Island has to say now. */
    private View pick() {
        Island.Activity a = Island.current();
        if (a != null && a.priority() >= Island.HIGH) {
            return activity(a);
        }
        Notification n = Aqua.notifications().current();
        if (n != null) {
            String sub = n.message.isEmpty() ? "" : Character.toUpperCase(n.message.charAt(0)) + n.message.substring(1);
            return new View(n, true, n.icon, n.thumbnail, Notifications.dotColor(n, Aqua.theme()), n.title, sub, "", -1f, false);
        }
        if (a != null) {
            return activity(a);
        }
        MusicPlayer mp = MusicPlayer.get();
        Track t = mp.current();
        if (showMusic.on() && t != null && mp.isPlaying()) {
            String key = t.title() + "\n" + t.artist();
            long now = System.currentTimeMillis();
            if (!key.equals(track)) {
                track = key;
                trackSince = now;
            }
            boolean open = now - trackSince < OPEN_MS;
            float p = t.durationMs() > 0 ? Math.min(1f, mp.positionMs() / (float) t.durationMs()) : -1f;
            return new View(open ? "song" : "playing", open, Icon.NOTE, mp.cover(), 0, t.title(), t.artist(), "", p, true);
        }
        return brand();
    }

    private static View activity(Island.Activity a) {
        return new View(a.id(), true, a.icon(), null, a.tone(), a.title(), a.subtitle(), a.trailing(), a.progress(), false);
    }

    /** The key of what is shown (for the tests): "brand", "playing", "song", an activity's id or a notification. */
    public Object showing() {
        return view.key;
    }

    @Override
    protected void prepare(boolean preview) {
        View now = pick();
        if (!now.key.equals(view.key)) {
            leaving = view;
            swap.snap(0f);
        }
        view = now;
        swap.target(1f).get();
        float w = widthOf(view);
        float h = view.tall ? TALL : SLIM;
        if (!placed) {
            placed = true;
            width.snap(w);
            height.snap(h);
        }
        width.target(w).get();
        height.target(h).get();
    }

    @Override
    public boolean hasContent() {
        return showIdle.on() || !"brand".equals(pick().key);
    }

    private static float textWidth(View v) {
        if (!v.tall) {
            String s = v.music && !v.sub.isEmpty() ? v.title + "  " + v.sub : v.title;
            return Math.min(MAX_TEXT, HudKit.width(s, HudKit.BODY, Weight.SEMIBOLD));
        }
        return Math.min(MAX_TEXT, Math.max(HudKit.width(v.title, 16f, Weight.SEMIBOLD), HudKit.width(v.sub, 13f, Weight.MEDIUM)));
    }

    private static float widthOf(View v) {
        if (!v.tall) {
            return 11 + 20 + 9 + textWidth(v) + (v.music ? 12 + 19 : 0) + 15;
        }
        float right = v.music || v.progress >= 0f ? 14 + 26 : v.trailing.isEmpty() ? 0 : 14 + HudKit.width(v.trailing, 16f, Weight.SEMIBOLD);
        return Math.max(190, 10 + TILE + 12 + textWidth(v) + right + 18);
    }

    @Override
    public float width(boolean preview) {
        return Math.max(60, width.peek());
    }

    @Override
    public float height(boolean preview) {
        return Math.max(28, height.peek());
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        float w = width(preview);
        float h = height(preview);
        HudKit.surface(ctx, this, 0, 0, w, h, Math.min(h / 2f, 22f), alpha);
        float s = Math.max(0f, Math.min(1f, swap.peek()));
        R2D.pushClip(ctx, 0, 0, w, h);
        if (leaving != null && s < 0.5f) {
            content(ctx, leaving, w, h, alpha * (1f - s * 2f), 1f - 0.06f * s);
        } else if (s >= 0.999f) {
            leaving = null;
        }
        if (leaving == null || s > 0.25f) {
            float in = leaving == null ? 1f : Math.min(1f, (s - 0.25f) / 0.6f);
            content(ctx, view, w, h, alpha * in, 0.94f + 0.06f * in);
        }
        R2D.popClip(ctx);
    }

    /** One state's contents, centred in the shape while it still grows or shrinks. */
    private void content(DrawContext ctx, View v, float w, float h, float a, float scale) {
        if (a <= 0.01f) {
            return;
        }
        float vw = widthOf(v);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(w / 2f, h / 2f);
        ctx.getMatrices().scale(scale, scale);
        ctx.getMatrices().translate(-vw / 2f, 0);
        int text = Colors.withAlpha(Tokens.textPrimary(), a);
        int muted = Colors.withAlpha(HudKit.muted(), a);
        int tone = v.tone != 0 ? v.tone : accentColor();
        if (!v.tall) {
            float x = 11;
            if (v.art != null) {
                R2D.texture(ctx, v.art, x, -10, 20, 20, Colors.withAlpha(0xFFFFFF, Math.round(a * 255)));
            } else if (v.icon != null) {
                HudKit.icon(ctx, this, v.icon, x + 1, -9, 18, Colors.withAlpha(tone, a));
            }
            x += 29;
            float room = textWidth(v);
            float tw = HudKit.width(v.title, HudKit.BODY, Weight.SEMIBOLD);
            HudKit.text(ctx, this, HudKit.fit(v.title, room + 0.5f, HudKit.BODY, Weight.SEMIBOLD), x, 0, HudKit.BODY, Weight.SEMIBOLD, text);
            float left = room - tw - HudKit.width("  ", HudKit.BODY, Weight.SEMIBOLD);
            if (v.music && !v.sub.isEmpty() && left > 24) {
                HudKit.text(ctx, this, HudKit.fit(v.sub, left + 4f, HudKit.BODY, Weight.MEDIUM), x + room - left, 0, HudKit.BODY, Weight.MEDIUM, muted);
            }
            if (v.music) {
                equaliser(ctx, x + room + 12, 6.5f, 13f, Colors.withAlpha(tone, a));
            }
        } else {
            if (v.art != null) {
                R2D.texture(ctx, v.art, 10, -TILE / 2f, TILE, TILE, Colors.withAlpha(0xFFFFFF, Math.round(a * 255)));
                Paint.border(ctx, 10, -TILE / 2f, TILE, TILE, 8, 1f, Colors.withAlpha(0xFFFFFFFF, 0.14f * a));
            } else {
                HudKit.tile(ctx, v.icon != null ? v.icon : Icon.INFO, 10, -TILE / 2f, TILE, tone, a);
            }
            float x = 10 + TILE + 12;
            float room = textWidth(v) + 0.5f;
            boolean two = !v.sub.isEmpty();
            HudKit.text(ctx, this, HudKit.fit(v.title, room, 16f, Weight.SEMIBOLD), x, two ? -8.5f : 0, 16f, Weight.SEMIBOLD, text);
            if (two) {
                HudKit.text(ctx, this, HudKit.fit(v.sub, room, 13f, Weight.MEDIUM), x, 10, 13f, Weight.MEDIUM, muted);
            }
            float right = vw - 18;
            if (v.music) {
                equaliser(ctx, right - 19, 8, 16f, Colors.withAlpha(tone, a));
            } else if (v.progress >= 0f) {
                SweepState.ring(ctx, right - 13, 0, 13, 3.5f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.14f * a));
                SweepState.ring(ctx, right - 13, 0, 13, 3.5f, Math.min(1f, v.progress), Colors.withAlpha(tone, a));
            } else if (!v.trailing.isEmpty()) {
                HudKit.textRight(ctx, this, v.trailing, right, 0, 16f, Weight.SEMIBOLD, Colors.withAlpha(tone, a));
            }
        }
        ctx.getMatrices().popMatrix();
    }

    private static void equaliser(DrawContext ctx, float x, float base, float h, int color) {
        boolean playing = MusicPlayer.get().isPlaying();
        float time = (System.currentTimeMillis() % 100000L) / 1000f;
        for (int i = 0; i < 4; i++) {
            float bh = playing ? 3f + (h - 3f) * (0.5f + 0.5f * (float) Math.sin(time * (5.5f + i * 1.7f) + i * 1.3f)) : 3f;
            Paint.fill(ctx, x + i * 5f, base - bh, 3f, bh, 1.5f, color);
        }
    }
}
