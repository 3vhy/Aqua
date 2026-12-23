package dev.aqua.client.stream.hud;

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
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.stream.chat.Platform;
import dev.aqua.client.stream.giveaway.Entry;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.show.ShowRunner;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayDeque;
import java.util.List;

/** The latest people who joined, as a short list of cards. */
public final class JoinFeed extends HudWidget implements Giveaway.Listener {
    private static final float W = 262, ROW = 50, GAP = 6;
    private static final List<Entry> SAMPLE = List.of(new Entry(Platform.TWITCH, "a", "Sample name", 0), new Entry(Platform.YOUTUBE, "b", "Another name", 0),
            new Entry(Platform.MINECRAFT, "c", "Third name", 0));

    private final NumberSetting rows = add(new NumberSetting("rows", "People shown", 5, 2, 10, 1));
    private final ArrayDeque<Entry> latest = new ArrayDeque<>();
    private final Spring slide = new Spring(0, Motion.STANDARD);
    private int arrived;

    public JoinFeed() {
        super("giveaway_feed", "Giveaway Joins", "A list of the latest people who joined your giveaway.", Icon.LIST, false,
                Anchor.MIDDLE_RIGHT, -12, -40, "giveaway", "entries", "notification centre", "stream");
        hide(align);
        Giveaway.get().listen(this);
    }

    @Override
    public Category category() {
        return Category.STREAM;
    }

    @Override
    public void joined(Entry e, int count) {
        latest.addFirst(e);
        while (latest.size() > 11) {
            latest.removeLast();
        }
        arrived++;
    }

    @Override
    public void state(Giveaway.State now) {
        if (now == Giveaway.State.SETUP) {
            latest.clear();
        }
    }

    @Override
    public boolean hasContent() {
        return Giveaway.get().running() && !latest.isEmpty() && !ShowRunner.get().onScreen();
    }

    @Override
    public float width(boolean preview) {
        return W;
    }

    @Override
    public float height(boolean preview) {
        int n = preview && !hasContent() ? SAMPLE.size() : Math.min(rows.i(), latest.size());
        return n * (ROW + GAP) - GAP;
    }

    @Override
    public void layout(float screenW, float screenH, boolean preview) {
        super.layout(screenW, screenH, preview);
        if (!preview) {
            TopSpace.settle(this, screenW, screenH);
        }
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        boolean sample = preview && !hasContent();
        if (arrived > 0) {
            // However many came in at once, the list moves at most two rows: smooth instead of frantic.
            slide.snap(Math.min(2, arrived + slide.peek())).target(0);
            arrived = 0;
        }
        float off = sample ? 0 : -Math.max(0, slide.get()) * (ROW + GAP);
        float h = height(preview);
        int i = 0;
        for (Entry e : sample ? SAMPLE : latest) {
            float y = i * (ROW + GAP) + off;
            i++;
            if (y >= h - 2) {
                break;
            }
            // Cards appear at the top edge and leave at the bottom edge.
            float a = Anim.clamp01(1 + Math.min(0, y) / ROW) * Anim.clamp01((h - y) / ROW) * alpha;
            if (a < 0.02f) {
                continue;
            }
            float s = 0.92f + 0.08f * Anim.clamp01(1 + y / ROW);
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(W / 2, y + ROW / 2);
            ctx.getMatrices().scale(s, s);
            ctx.getMatrices().translate(-W / 2, -ROW / 2);
            HudKit.surface(ctx, this, 0, 0, W, ROW, 16, a);
            StreamPaint.avatar(ctx, 9, 8, 34, e.name(), e.platform(), a);
            HudKit.text(ctx, this, AquaFont.ellipsize(e.name(), 150, 16, Weight.SEMIBOLD), 54, ROW / 2 - 8, 16, Weight.SEMIBOLD, Colors.fade(0xFFFFFFFF, a));
            HudKit.text(ctx, this, sample ? "Preview" : e.platform() == Platform.MANUAL ? "Added by you" : "Joined on " + e.platform().label, 54, ROW / 2 + 10, 12.5f,
                    Weight.MEDIUM, Colors.fade(0xFFC3CEDC, a));
            if (!sample) {
                HudKit.textRight(ctx, this, StreamPaint.ago(e.joinedAt()), W - 14, ROW / 2 - 8, 12.5f, Weight.MEDIUM, Colors.fade(0xFFAAB6C6, a));
            }
            ctx.getMatrices().popMatrix();
        }
    }
}
