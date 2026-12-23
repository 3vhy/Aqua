package dev.aqua.client.stream.ui;

import dev.aqua.client.render.Anim;
import dev.aqua.client.render.surface.SurfaceQueue;
import dev.aqua.client.stream.show.StageView;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/** The prize as a turning 3D item. Only drawn while something shows it. */
public final class PrizeView {
    private static final String TASK = "aqua_giveaway_prize";
    private static final int SIZE = 320;
    private static final StageView VIEW = new StageView("prize");
    private static ItemStack stack = ItemStack.EMPTY;
    private static long wanted;
    private static boolean running;

    private PrizeView() {}

    public static void draw(DrawContext ctx, ItemStack item, float x, float y, float size, float alpha) {
        if (item.isEmpty()) {
            return;
        }
        stack = item;
        wanted = System.currentTimeMillis();
        if (!running) {
            running = true;
            SurfaceQueue.beforeWorld(TASK, PrizeView::render);
        }
        VIEW.show(ctx, x, y, size, size, alpha);
    }

    private static void render() {
        if (System.currentTimeMillis() - wanted > 1500) {
            SurfaceQueue.remove(TASK);
            running = false;
            VIEW.close();
            return;
        }
        float t = (Anim.frameId() == 0 ? 0 : System.nanoTime() % 3_600_000_000_000L / 1e9f);
        StageView.Camera cam = new StageView.Camera().at(0, 0.42f, 3.1f).look(0, 0, 0);
        cam.fov = 26f;
        VIEW.draw(SIZE, SIZE, cam, s -> {
            s.push().move(0, 0.03f * (float) Math.sin(t * 1.8f), 0).rotY(t * 1.1f);
            s.item(stack);
            s.pop();
        });
    }
}
