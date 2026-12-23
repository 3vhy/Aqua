package dev.aqua.client.stream.show;

import dev.aqua.client.render.Anim;
import dev.aqua.client.render.surface.SurfaceQueue;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Small pictures of the draw animations for the menu, taken from the scenes themselves; the one under the mouse plays. */
public final class ModeThumbs {
    private static final String TASK = "aqua_giveaway_thumbs";
    private static final int W = 420, H = 270;

    private final StageView[] views = new StageView[ShowMode.values().length];
    private final Scene[] scenes = new Scene[views.length];
    private int live = -1;
    private int next;
    private long wanted;
    private boolean running;

    /** Shows a mode's picture. {@code play} lets it move. */
    public void draw(DrawContext ctx, ShowMode m, float x, float y, float w, float h, boolean play, float alpha) {
        wanted = System.currentTimeMillis();
        if (play) {
            live = m.ordinal();
        } else if (live == m.ordinal()) {
            live = -1;
        }
        if (!running) {
            running = true;
            SurfaceQueue.beforeWorld(TASK, this::render);
        }
        StageView v = views[m.ordinal()];
        if (v != null) {
            v.show(ctx, x, y, w, h, alpha);
        }
    }

    @Nullable
    private Scene scene(int i) {
        if (scenes[i] == null) {
            var pool = ShowRunner.samples();
            scenes[i] = ShowMode.values()[i].scene(new Scene.Cast(pool.get(2), pool, ItemStack.EMPTY), 11);
            scenes[i].quietly(scenes[i].pictureAt());
        }
        return scenes[i];
    }

    private void render() {
        if (System.currentTimeMillis() - wanted > 1000) {
            close();
            return;
        }
        // One still picture a frame until all are there, so opening the page does not stutter.
        if (next < views.length) {
            take(next++);
        }
        if (live >= 0 && live < next) {
            Scene s = scene(live);
            s.quietly(s.time() + Anim.delta());
            if (s.time() > s.revealAt() + 3) {
                scenes[live] = null;
                s = scene(live);
            }
            take(live);
        }
    }

    private void take(int i) {
        Scene s = scene(i);
        if (views[i] == null) {
            views[i] = new StageView("thumb " + i);
        }
        StageView.Camera cam = new StageView.Camera();
        s.camera(cam, (float) W / H);
        views[i].draw(W * 2, H * 2, cam, s::draw);
    }

    public void close() {
        SurfaceQueue.remove(TASK);
        running = false;
        next = 0;
        live = -1;
        for (int i = 0; i < views.length; i++) {
            if (views[i] != null) {
                views[i].close();
                views[i] = null;
            }
            scenes[i] = null;
        }
    }
}
