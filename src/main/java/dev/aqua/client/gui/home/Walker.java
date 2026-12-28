package dev.aqua.client.gui.home;

import dev.aqua.client.cosmetic.Look;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.render.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityType;
import net.minecraft.util.math.RotationAxis;

import java.util.Random;

/**
 * Your character living on the title screen: strolls along the ground, turns round, stops to look at
 * the mouse, waves, sits down for a while and jumps when clicked. It is the game's own player model
 * with your skin and whatever Aqua cosmetics you wear, posed by hand because no world is loaded. The
 * steps match the ground covered, so the feet do not slide.
 */
public final class Walker {
    public enum Act { WALK, STAND, WAVE, SIT }

    /** Model height in blocks. */
    public static final float TALL = 1.9f;
    private static final float LEG = 0.70f;
    /** Largest leg angle while walking (radians) and the distance one half step covers with it. */
    private static final float SWING = 0.52f;
    private static final float STRIDE = 2f * LEG * (float) Math.sin(SWING);
    private static final float SPEED = 1.35f;
    private static final float GRAVITY = 26f;

    private final Stage stage = new Stage("walker", 4.6f, 3.6f, 0.7f);
    /** Marks this figure as you; no entity in a world has this id. */
    public static final int ID = Integer.MIN_VALUE + 7;

    private final PlayerEntityRenderState state = new PlayerEntityRenderState();
    private final WalkPose pose = new WalkPose();
    private final CameraRenderState camera = new CameraRenderState();
    private final Random random = new Random();

    private Act act = Act.WALK;
    private float x = Float.NaN;
    private float goal;
    private float left;
    private float turn = 1f;
    private float speed;
    private float phase;
    private float swing;
    private float headYaw, headPitch;
    private float y, vy;
    private int jumps;
    private float time;
    private boolean greeted;
    private float minX, maxX, block = 72f, feet;

    public Act act() {
        return act;
    }

    /** Middle of the character and the ground under it, in the screen's design units. */
    public float x() {
        return x;
    }

    public float feet() {
        return feet;
    }

    public float block() {
        return block;
    }

    /** How often it has jumped (used by the in-game tests). */
    public int jumps() {
        return jumps;
    }

    public boolean broken() {
        return stage.broken();
    }

    public boolean hit(float mx, float my) {
        float top = feet - (TALL - 0.6f * pose.sit + y) * block;
        return !Float.isNaN(x) && Math.abs(mx - x) < 0.5f * block && my > top - 0.1f * block && my < feet + 0.1f * block;
    }

    public void jump() {
        if (y <= 0.001f) {
            vy = 7.4f;
            jumps++;
            if (act == Act.SIT) {
                start(Act.STAND, 1.2f);
            }
        }
    }

    /** Walks to this place. */
    public void call(float to) {
        goal = Math.max(minX, Math.min(maxX, to));
        act = Act.WALK;
    }

    /** The ground moved under the character by this much on the screen. */
    public void shift(float dx) {
        if (Math.abs(dx) < block * 4f) {
            x += dx;
            goal += dx;
        }
    }

    private void start(Act a, float seconds) {
        act = a;
        left = seconds;
    }

    private void next() {
        switch (act) {
            case WALK -> {
                if (!greeted) {
                    greeted = true;
                    start(Act.WAVE, 3.2f);
                } else {
                    float r = random.nextFloat();
                    if (r < 0.22f) {
                        start(Act.WAVE, 2.6f);
                    } else if (r < 0.48f) {
                        start(Act.SIT, 7f + random.nextFloat() * 6f);
                    } else {
                        start(Act.STAND, 2f + random.nextFloat() * 4f);
                    }
                }
            }
            case WAVE -> start(Act.STAND, 1.5f + random.nextFloat() * 3f);
            default -> {
                float span = maxX - minX;
                float to = minX + random.nextFloat() * span;
                if (Math.abs(to - x) < span * 0.18f) {
                    to = x + (x > (minX + maxX) / 2f ? -1 : 1) * span * 0.35f;
                }
                call(to);
            }
        }
    }

    /** Moves on by {@code dt} seconds. The character stays between {@code minX} and {@code maxX}. */
    public void update(float dt, float minX, float maxX, float block, float mouseX, float mouseY) {
        this.block = block;
        this.minX = minX;
        this.maxX = maxX;
        dt = Math.min(dt, 0.1f);
        time += dt;
        boolean still = Motion.reduced();
        if (Float.isNaN(x)) {
            x = still ? minX + (maxX - minX) * 0.24f : minX - block * 1.6f;
            goal = minX + (maxX - minX) * 0.24f;
        }
        if (still && act != Act.STAND) {
            start(Act.STAND, 1f);
        }
        if (act != Act.WALK) {
            x = Math.max(minX, Math.min(maxX, x));
        }
        float want = 0f;
        if (act == Act.WALK) {
            float d = goal - x;
            if (Math.abs(d) < 0.03f * block) {
                next();
            } else {
                // Slows down over the last half block and only sets off once it has turned.
                float facing = Math.max(0f, turn * Math.signum(d));
                want = Math.signum(d) * SPEED * Math.min(1f, 0.25f + Math.abs(d) / block * 1.6f) * facing;
            }
        } else if (!still) {
            left -= dt;
            if (left <= 0f && y <= 0f) {
                next();
            }
        }
        speed = ease(speed, want, dt, 0.10f);
        float moved = speed * dt;
        x += moved * block;
        phase += Math.abs(moved) / STRIDE * (float) Math.PI;
        swing = ease(swing, Math.min(1f, Math.abs(speed) / SPEED * 1.15f), dt, 0.07f);
        // Facing: sideways while walking, towards the viewer (and a little to the mouse) otherwise.
        float dx = (mouseX - x) / block, dy = (feet - 1.55f * block - mouseY) / block;
        float look = (float) Math.atan(dx / 2.4f);
        float face = act == Act.WALK ? Math.signum(goal - x) : Math.max(-0.45f, Math.min(0.45f, look * 0.5f));
        turn = ease(turn, face, dt, 0.09f);
        float body = turn * 66f;
        float watch = act == Act.WALK ? 0.25f : 1f;
        float yaw = Math.max(-62f, Math.min(62f, (float) Math.toDegrees(look) * watch + body * (1f - watch) - body));
        headYaw = ease(headYaw, yaw, dt, 0.10f);
        headPitch = ease(headPitch, Math.max(-30f, Math.min(34f, (float) Math.toDegrees(Math.atan(dy / 3f)) * watch)), dt, 0.10f);
        if (vy != 0f || y > 0f) {
            y += vy * dt;
            vy -= GRAVITY * dt;
            if (y <= 0f) {
                y = 0f;
                vy = 0f;
            }
        }
        pose.t = time;
        pose.wave = ease(pose.wave, act == Act.WAVE ? 1f : 0f, dt, 0.09f);
        pose.sit = ease(pose.sit, act == Act.SIT ? 1f : 0f, dt, 0.12f);
        pose.air = ease(pose.air, y > 0.02f ? 1f : 0f, dt, 0.05f);
    }

    private static float ease(float v, float to, float dt, float half) {
        float r = to + (v - to) * (float) Math.pow(0.5, dt / half);
        return Math.abs(r - to) < 1.0e-4f ? to : r;
    }

    public float waving() {
        return pose.wave;
    }

    /** Draws the character standing on {@code feet}; {@code pixel} is screen pixels per design unit, {@code shade} how much light falls on it. */
    public void draw(DrawContext ctx, float feet, float pixel, float dark, float shade, float alpha) {
        this.feet = feet;
        if (Float.isNaN(x)) {
            return;
        }
        // Soft shadow: a wide one and a small dark one right under the feet; both spread while in the air.
        float up = Math.min(1f, y);
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, feet + 0.02f * block);
        m.scale(1f, 0.20f);
        float strength = (0.62f - 0.18f * dark) * (1f - 0.55f * up) * alpha;
        Paint.radial(ctx, 0, 0, block * (0.95f + 0.4f * up + 0.2f * pose.sit), Colors.withAlpha(0xFF050A1E, strength * 0.75f));
        Paint.radial(ctx, 0, 0, block * 0.52f, Colors.withAlpha(0xFF050A1E, strength));
        m.popMatrix();
        pose();
        stage.render(block * pixel, this::scene);
        // The body sinks as the legs open, which keeps the lower foot on the ground.
        stage.show(ctx, x, feet - y * block, block, shade, alpha);
    }

    private void pose() {
        PlayerEntityRenderState s = state;
        s.entityType = EntityType.PLAYER;
        s.id = ID;
        s.skinTextures = Me.skin();
        s.width = 0.6f;
        s.height = 1.8f;
        s.age = time * 20f;
        s.bodyYaw = 180f - turn * 66f;
        s.relativeHeadYaw = -headYaw;
        s.pitch = -headPitch;
        s.limbSwingAnimationProgress = phase / 0.6662f;
        s.limbSwingAmplitude = swing * SWING / 1.4f;
        s.field_53537 = 6f + swing * 34f + Math.max(0f, -vy) * 6f;
        s.field_53536 = 2f * (float) Math.sin(phase * 2f) * swing;
        Look.attach(s, Look.effective());
        ((FabricRenderState) s).setData(WalkPose.KEY, pose);
    }

    private void scene(MatrixStack ms, OrderedRenderCommandQueue queue) {
        float open = Math.abs((float) Math.cos(phase)) * swing * SWING;
        float sink = LEG * (1f - (float) Math.cos(open)) * (1f - pose.sit) + 0.62f * pose.sit;
        ms.translate(0f, sink, 0f);
        // Seen from slightly above.
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180f));
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-7f));
        MinecraftClient.getInstance().getEntityRenderDispatcher().render(state, camera, 0.0, 0.0, 0.0, ms, queue);
    }

    public void close() {
        stage.close();
    }
}
