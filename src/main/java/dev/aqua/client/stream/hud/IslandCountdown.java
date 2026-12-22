package dev.aqua.client.stream.hud;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Category;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.stream.chat.Platform;
import dev.aqua.client.stream.giveaway.Entry;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.show.ShowRunner;
import dev.aqua.client.stream.show.Synth;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * The giveaway's countdown at the top centre. It opens up for a moment when someone joins; when many
 * join at once it gathers them ("Maya, Leo and 36 more") instead of falling behind.
 */
public final class IslandCountdown extends HudWidget implements Giveaway.Listener {
    private static final float SMALL_H = 42;
    private static final float JOIN_H = 62;
    private static final float BIG_H = 92;
    private static final long SHOW_ONE = 1700;
    private static final long SHOW_BUSY = 950;
    private static final int KEEP_WAITING = 64;

    private final BoolSetting joins = add(new BoolSetting("joins", "Open up when someone joins", true));
    private final BoolSetting big = add(new BoolSetting("big", "Big last ten seconds", true));

    /** People waiting to be shown; more than fit are only counted. */
    private final ArrayDeque<Entry> waiting = new ArrayDeque<>();
    private int uncounted;
    /** Who is on show right now. */
    private final List<Entry> shown = new ArrayList<>();
    private int shownMore;
    private long shownAt;
    private long shownFor;
    private long joinedShown;

    private final Spring w = new Spring(160, Motion.BOUNCY);
    private final Spring h = new Spring(SMALL_H, Motion.BOUNCY);
    private final Spring join = new Spring(0, Motion.STANDARD);
    private final Spring count = new Spring(0, Motion.STANDARD);
    private int lastSecond = -1;
    private long secondAt;

    public IslandCountdown() {
        super("giveaway_island", "Giveaway Island", "The giveaway's countdown and entry count at the top, opening up when someone joins.",
                Icon.GIFT, false, Anchor.TOP_CENTER, 0, 10, "giveaway", "countdown", "dynamic island", "stream");
        hide(align);
        Giveaway.get().listen(this);
    }

    @Override
    public Category category() {
        return Category.STREAM;
    }

    @Override
    public void joined(Entry e, int n) {
        if (!isEnabled() || !joins.on()) {
            return;
        }
        if (waiting.size() < KEEP_WAITING) {
            waiting.add(e);
        } else {
            uncounted++;
        }
    }

    @Override
    public void state(Giveaway.State now) {
        if (now == Giveaway.State.SETUP || now == Giveaway.State.DRAWN) {
            waiting.clear();
            uncounted = 0;
            shown.clear();
        }
    }

    @Override
    public boolean hasContent() {
        Giveaway g = Giveaway.get();
        return (g.running() || g.state() == Giveaway.State.CLOSED || g.state() == Giveaway.State.DRAWN && ShowRunner.get().revealed()) && !ShowRunner.get().onScreen();
    }

    /** Names shown so far, waiting ones not included (for the in-game tests). */
    public long joinedShown() {
        return joinedShown;
    }

    public int waiting() {
        return waiting.size() + uncounted;
    }

    public boolean expanded() {
        return !shown.isEmpty();
    }

    private void advance() {
        long now = System.currentTimeMillis();
        if (!shown.isEmpty() && now - shownAt >= shownFor) {
            shown.clear();
            shownMore = 0;
        }
        if (shown.isEmpty() && !waiting.isEmpty()) {
            int all = waiting.size() + uncounted;
            // One at a time while it keeps up, then in groups.
            int take = all == 1 ? 1 : Math.min(3, waiting.size());
            for (int i = 0; i < take; i++) {
                shown.add(waiting.poll());
            }
            shownMore = all > 3 ? all - take : 0;
            if (shownMore > 0) {
                waiting.clear();
                uncounted = 0;
            }
            joinedShown += take + shownMore;
            shownAt = now;
            shownFor = all == 1 ? SHOW_ONE : Math.max(SHOW_BUSY, SHOW_ONE - 100);
            Synth.play(Synth.Sfx.JOIN, 1f, 0.35f);
        }
    }

    private String joinText() {
        if (shown.size() == 1 && shownMore == 0) {
            return cut(shown.get(0).name(), 190);
        }
        StringBuilder b = new StringBuilder();
        int names = Math.min(2, shown.size());
        for (int i = 0; i < names; i++) {
            b.append(i > 0 ? (names == shown.size() && shownMore == 0 ? " and " : ", ") : "").append(cut(shown.get(i).name(), 110));
        }
        int rest = shown.size() - names + shownMore;
        return rest > 0 ? b + " and " + Giveaway.number(rest) + " more" : b.toString();
    }

    private static String cut(String s, float max) {
        return AquaFont.ellipsize(s, max, 17, Weight.SEMIBOLD);
    }

    private boolean bigTime() {
        Giveaway g = Giveaway.get();
        return big.on() && g.state() == Giveaway.State.OPEN && g.timed() && g.remainingMs() <= 10_000;
    }

    private String left(boolean preview) {
        Giveaway g = Giveaway.get();
        if (preview && !hasContent()) {
            return "1:24";
        }
        return switch (g.state()) {
            case PAUSED -> g.timed() ? Giveaway.clock(g.remainingMs()) : "Paused";
            case CLOSED -> "Closed";
            case DRAWN -> g.lastDraw() == null ? "Drawn" : cut(g.lastDraw().winner().name(), 200);
            default -> g.timed() ? Giveaway.clock(g.remainingMs()) : "Open";
        };
    }

    private String people(boolean preview) {
        Giveaway g = Giveaway.get();
        if (preview && !hasContent()) {
            return "128 joined";
        }
        return g.state() == Giveaway.State.DRAWN ? "wins" : Giveaway.number(g.count()) + " joined";
    }

    private float targetWidth(boolean preview) {
        float base = 14 + 20 + 10 + HudKit.width(left(preview), 18, Weight.BOLD) + 14 + HudKit.width(people(preview), 15, Weight.MEDIUM) + 18;
        if (preview && !hasContent()) {
            return base;
        }
        if (bigTime()) {
            return Math.max(230, base);
        }
        if (!shown.isEmpty()) {
            float avatars = 36 + (shown.size() - 1) * 20;
            return Math.max(base + 20, 14 + avatars + 12 + Math.max(HudKit.width(joinText(), 17, Weight.SEMIBOLD), 120) + 18 + HudKit.width(left(preview), 18, Weight.BOLD) + 22);
        }
        return base;
    }

    @Override
    public float width(boolean preview) {
        if (preview && !hasContent()) {
            return targetWidth(true);
        }
        return Math.max(80, w.target(targetWidth(preview)).get());
    }

    @Override
    public float height(boolean preview) {
        if (preview && !hasContent()) {
            return SMALL_H;
        }
        return Math.max(30, h.target(!shown.isEmpty() ? JOIN_H : bigTime() ? BIG_H : SMALL_H).get());
    }

    @Override
    public void layout(float screenW, float screenH, boolean preview) {
        if (!preview) {
            advance();
        }
        super.layout(screenW, screenH, preview);
        if (!preview) {
            TopSpace.settle(this, screenW, screenH);
        }
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        Giveaway g = Giveaway.get();
        boolean sample = preview && !hasContent();
        float cw = width(preview), ch = height(preview);
        HudKit.surface(ctx, this, 0, 0, cw, ch, Math.min(ch / 2f, 26), alpha);
        float jo = sample ? 0 : Anim.clamp01(join.target(shown.isEmpty() ? 0 : 1).get());
        float bo = sample ? 0 : Anim.clamp01(count.target(bigTime() && shown.isEmpty() ? 1 : 0).get());
        float rest = Anim.clamp01(1 - Math.max(jo, bo) * 1.8f) * alpha;
        int text = 0xFFFFFFFF, dim = 0xFFC3CEDC;
        R2D.pushClip(ctx, 0, 0, cw, ch);
        String left = left(preview);
        if (rest > 0.01f) {
            float cy = ch / 2f;
            Icon ic = g.state() == Giveaway.State.PAUSED ? Icon.PAUSE : g.state() == Giveaway.State.DRAWN ? Icon.TROPHY : Icon.GIFT;
            HudKit.icon(ctx, this, ic, 14, cy - 10, 20, Colors.fade(accentColor(), rest));
            float x = 44 + HudKit.text(ctx, this, left, 44, cy, 18, Weight.BOLD, Colors.fade(text, rest));
            HudKit.text(ctx, this, people(preview), x + 14, cy, 15, Weight.MEDIUM, Colors.fade(dim, rest));
            if (g.timed() && g.running() && !sample) {
                // Time left as a thin line along the bottom.
                float f = Math.min(1f, g.remainingMs() / (float) Math.max(1, g.totalMs()));
                R2D.round(ctx, 20, ch - 4.5f, cw - 40, 2, 1, Colors.fade(0x40FFFFFF, rest));
                R2D.round(ctx, 20, ch - 4.5f, Math.max(2, (cw - 40) * f), 2, 1, Colors.fade(accentColor(), rest));
            }
        }
        if (jo > 0.01f && !shown.isEmpty()) {
            float a = Anim.clamp01(jo * 1.6f - 0.6f) * alpha;
            float x = 14;
            for (int i = shown.size() - 1; i >= 0; i--) {
                Entry e = shown.get(i);
                float pop = 0.7f + 0.3f * Anim.easeOutBack(Anim.clamp01((System.currentTimeMillis() - shownAt - i * 50) / 260f));
                float s = 36 * pop;
                StreamPaint.avatar(ctx, x + i * 20 + (36 - s) / 2, ch / 2f - s / 2, s, e.name(), e.platform() == Platform.MANUAL ? null : e.platform(), a);
            }
            x += 36 + (shown.size() - 1) * 20 + 12;
            HudKit.text(ctx, this, joinText(), x, ch / 2f - 9, 17, Weight.SEMIBOLD, Colors.fade(text, a));
            HudKit.text(ctx, this, (shown.size() + shownMore > 1 ? "have joined · " : "has joined · ") + Giveaway.number(g.count()), x, ch / 2f + 11, 13.5f,
                    Weight.MEDIUM, Colors.fade(dim, a));
            boolean hurry = g.timed() && g.remainingMs() <= 10_000;
            HudKit.textRight(ctx, this, left, cw - 20, ch / 2f, 18, Weight.BOLD, Colors.fade(hurry ? 0xFFFF7A6B : accentColor(), a));
        }
        if (bo > 0.01f) {
            int sec = (int) ((g.remainingMs() + 999) / 1000);
            long now = System.currentTimeMillis();
            if (sec != lastSecond) {
                lastSecond = sec;
                secondAt = now;
            }
            float p = Anim.clamp01((now - secondAt) / 260f);
            float size = 50 * (1.25f - 0.25f * Anim.easeOutCubic(p));
            int c = sec <= 3 ? 0xFFFF7A6B : text;
            R2D.textCentered(ctx, Integer.toString(sec), cw / 2f, ch / 2f - 10, size, Weight.BOLD, Colors.fade(c, bo * alpha));
            HudKit.textCentered(ctx, this, "Last seconds to join · " + Giveaway.number(g.count()), cw / 2f, ch - 19, 13.5f, Weight.MEDIUM, Colors.fade(dim, bo * alpha));
        }
        R2D.popClip(ctx);
    }
}
