package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.surface.SurfaceQueue;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.stream.giveaway.Entry;
import dev.aqua.client.stream.giveaway.Giveaway;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Plays one draw animation at a time, wherever it was asked for. */
public final class ShowRunner {
    private static final String TASK = "aqua_giveaway_show";
    private static final float OVERLAY_STAYS = 9f, WORLD_STAYS = 16f;
    private static final ShowRunner INSTANCE = new ShowRunner();

    private final StageView view = new StageView("giveaway");
    @Nullable private Scene scene;
    @Nullable private Giveaway.Draw draw;
    private ShowMode mode = ShowMode.WHEEL;
    private ShowPlace place = ShowPlace.GLASS;
    private String title = "", prize = "";
    private float pace = 1f;
    private float sinceReveal;
    private float fade;
    private boolean leaving;
    private boolean preview;
    private Vec3d at = Vec3d.ZERO;
    private float yaw;
    private long shows;
    /** Set by the in-game test to hold a moment for a picture. */
    private boolean frozen;

    private ShowRunner() {}

    public static ShowRunner get() {
        return INSTANCE;
    }

    /** Starts the animation for a draw that has been made. {@code pool} is who it was drawn from. */
    public void start(ShowMode mode, ShowPlace place, Giveaway.Draw draw, List<Entry> pool, float pace) {
        stop();
        MinecraftClient mc = MinecraftClient.getInstance();
        Giveaway g = Giveaway.get();
        this.mode = mode;
        this.place = mc.world == null ? ShowPlace.GLASS : place;
        this.draw = draw;
        this.pace = Math.max(0.4f, Math.min(2.5f, pace));
        title = g.title;
        prize = g.prize.label();
        scene = mode.scene(new Scene.Cast(draw.winner(), pool, g.prize.item.copy()), draw.time() * 31 + draw.index());
        sinceReveal = 0;
        fade = 0;
        leaving = false;
        preview = false;
        frozen = false;
        shows++;
        if (this.place == ShowPlace.WORLD && mc.player != null) {
            yaw = mc.player.getYaw();
            double r = Math.toRadians(yaw);
            at = new Vec3d(mc.player.getX() - Math.sin(r) * 7, mc.player.getY(), mc.player.getZ() + Math.cos(r) * 7);
        }
        SurfaceQueue.beforeWorld(TASK, this::frame);
    }

    /** Plays an animation with made-up names. Nothing is drawn or saved, and the screen says it is a preview. */
    public void preview(ShowMode mode, float pace) {
        List<Entry> pool = samples();
        Entry w = pool.get((int) (System.nanoTime() / 1000 % pool.size()));
        start(mode, ShowPlace.GLASS, new Giveaway.Draw(w, pool.indexOf(w), pool.size(), System.currentTimeMillis(), "", false), pool, pace);
        title = "Preview";
        prize = "Sample names, no real draw";
        preview = true;
    }

    /** Names for previews and thumbnails. */
    static List<Entry> samples() {
        String[] names = {"Maya", "Leo", "PixelPia", "Tomás", "Noor", "Finn", "Ava_9", "Kenji", "Zoe", "Otto", "Lina", "MrBricks", "Sofia", "Jonas", "Iris", "Theo", "Mango", "Ella"};
        dev.aqua.client.stream.chat.Platform[] p = {dev.aqua.client.stream.chat.Platform.TWITCH, dev.aqua.client.stream.chat.Platform.YOUTUBE,
                dev.aqua.client.stream.chat.Platform.TIKTOK, dev.aqua.client.stream.chat.Platform.MINECRAFT};
        java.util.ArrayList<Entry> l = new java.util.ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            l.add(new Entry(p[i % 4], names[i].toLowerCase(java.util.Locale.ROOT), names[i], 0));
        }
        return l;
    }

    public boolean isPreview() {
        return preview;
    }

    /** Ends the show at once. The draw itself stays. */
    public void stop() {
        if (scene != null) {
            scene = null;
            draw = null;
            SurfaceQueue.remove(TASK);
            view.close();
        }
    }

    /** Fades the overlay or the object in the world away. */
    public void leave() {
        leaving = true;
    }

    public void skip() {
        if (scene != null && !scene.revealed()) {
            scene.skip();
        }
    }

    // ------------------------------------------------------------------ state

    public boolean active() {
        return scene != null;
    }

    /** Playing on the screen, where the island would be in the way. */
    public boolean onScreen() {
        return scene != null && place != ShowPlace.WORLD;
    }

    /** True once the winner may be named: after the reveal, or when no show is running. */
    public boolean revealed() {
        return scene == null || scene.revealed();
    }

    public ShowPlace place() {
        return place;
    }

    public ShowMode mode() {
        return mode;
    }

    public String title() {
        return title;
    }

    public String prize() {
        return prize;
    }

    public String caption() {
        return scene == null || scene.revealed() ? "" : scene.caption();
    }

    @Nullable
    public Giveaway.Draw draw() {
        return draw;
    }

    /** Seconds since the winner could be seen. */
    public float sinceReveal() {
        return sinceReveal;
    }

    public float time() {
        return scene == null ? 0 : scene.time();
    }

    public float fade() {
        return fade;
    }

    public long shows() {
        return shows;
    }

    public void freeze(boolean on) {
        frozen = on;
    }

    /** Moves the animation on (used by the in-game tests to look at a certain moment). */
    public void seek(float seconds) {
        if (scene != null) {
            step(Math.max(0, seconds - scene.time()));
        }
    }

    // ------------------------------------------------------------------ every frame

    private void step(float dt) {
        boolean before = scene.revealed();
        scene.advance(dt);
        if (scene.revealed()) {
            if (!before) {
                float w = scene.halfWidth(), h = scene.height();
                scene.confetti.burst(-w * 1.05f, h * 0.12f, 0.8f, 0.42f, 1.25f, 130, h * 1.35f);
                scene.confetti.burst(w * 1.05f, h * 0.12f, 0.8f, -0.42f, 1.25f, 130, h * 1.35f);
                Synth.play(Synth.Sfx.FANFARE, 1f, 1f);
                Synth.play(Synth.Sfx.APPLAUSE, 1f, 0.7f);
                Synth.play(Synth.Sfx.SPARKLE, 1f, 0.5f);
            }
            sinceReveal += dt;
        }
    }

    private void frame() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (scene == null) {
            return;
        }
        // delta() is in seconds; a long hitch does not make the wheel jump.
        float dt = Math.min(0.1f, Anim.delta());
        if (!frozen) {
            step(dt * pace);
        }
        if (place == ShowPlace.GLASS && mc.currentScreen == null && !(mc.getOverlay() != null)) {
            // The screen was closed some other way.
            stop();
            return;
        }
        if (place != ShowPlace.GLASS && (mc.world == null || sinceReveal > (place == ShowPlace.WORLD ? WORLD_STAYS : OVERLAY_STAYS) * pace)) {
            leaving = true;
        }
        fade = Anim.clamp01(fade + (leaving ? -dt * 2.6f : dt * 3.2f));
        if (leaving && fade <= 0) {
            stop();
            return;
        }
        if (place != ShowPlace.WORLD) {
            picture();
        }
    }

    private void picture() {
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = mc.getWindow().getFramebufferWidth(), h = mc.getWindow().getFramebufferHeight();
        if (w < 16 || h < 16) {
            return;
        }
        // Drawn larger and shrunk for smooth edges; less so on big screens.
        double most = 4_400_000, ss = Math.max(1, Math.min(2, Math.sqrt(most / ((double) w * h))));
        StageView.Camera cam = new StageView.Camera();
        scene.camera(cam, (float) w / h);
        view.draw((int) (w * ss), (int) (h * ss), cam, s -> {
            scene.draw(s);
            if (scene.confetti.any()) {
                scene.confetti.draw(s);
            }
        });
    }

    public void show(DrawContext ctx, float x, float y, float w, float h, float alpha) {
        view.show(ctx, x, y, w, h, alpha);
    }

    /** Draws the show as a big object standing in the world. */
    public void world(Fx fx) {
        if (scene == null || place != ShowPlace.WORLD) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        MatrixStack ms = fx.matrices;
        float size = 5.4f / scene.height() * (0.2f + 0.8f * Scene.back(fade));
        ms.push();
        try {
            ms.translate(at.x - fx.cam.x, at.y - fx.cam.y, at.z - fx.cam.z);
            ms.multiply(new org.joml.Quaternionf().rotationY((float) Math.toRadians(180 - yaw)));
            ms.scale(size, size, size);
            BlockPos p = BlockPos.ofFloored(at.x, at.y + 2, at.z);
            int packed = net.minecraft.client.render.WorldRenderer.getLightmapCoordinates(mc.world, p);
            Stage s = new Stage(ms, Math.max(0.35f, Mesh.lightFactor(packed, 0f)), 0, fx.right, fx.up, new org.joml.Vector3f());
            try {
                scene.draw(s);
                if (scene.confetti.any()) {
                    scene.confetti.draw(s);
                }
                if (scene.revealed() && draw != null) {
                    float k = Scene.back(Scene.clamp((sinceReveal - 0.6f) * 2.2f));
                    if (k > 0.01f) {
                        s.push().move(0, scene.height() + 0.55f, 0).scale(k);
                        s.label(draw.winner().name() + " wins!", 0.3f, 0xFF3A2500, 0xFFFFD66B);
                        s.pop();
                    }
                }
                s.flush();
            } catch (Throwable t) {
                Stage.abandon();
                throw t;
            }
        } finally {
            ms.pop();
        }
    }
}
