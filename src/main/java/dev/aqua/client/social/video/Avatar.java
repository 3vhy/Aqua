package dev.aqua.client.social.video;

import dev.aqua.client.render.Anim;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.surface.GuiSurface;
import dev.aqua.client.render.surface.SurfaceQueue;
import dev.aqua.client.social.ui.Faces;
import dev.aqua.client.social.ui.Picture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.EntityType;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.ByteBuffer;
import java.util.UUID;

/**
 * A player shown as their Minecraft self: the skin, turning head, walking, sneaking, hitting, and a
 * body that moves with the voice. Only a few numbers travel, ten times a second.
 */
public final class Avatar {
    /** Head and movement at one moment. */
    public record Pose(float headYaw, float pitch, float turn, float limb, float stride, boolean sneaking, float swing) {
        static final Pose IDLE = new Pose(0, 0, 0, 0, 0, false, 0);

        byte[] bytes() {
            return ByteBuffer.allocate(12).putShort((short) (headYaw * 100)).putShort((short) (pitch * 100)).putShort((short) (turn * 100))
                    .putShort((short) (limb % 300 * 100)).put((byte) Math.round(stride * 100)).put((byte) (sneaking ? 1 : 0))
                    .putShort((short) (swing * 1000)).array();
        }

        @Nullable
        static Pose read(byte[] b) {
            if (b.length != 12) {
                return null;
            }
            ByteBuffer p = ByteBuffer.wrap(b);
            return new Pose(MathHelper.clamp(p.getShort() / 100f, -90, 90), MathHelper.clamp(p.getShort() / 100f, -90, 90),
                    MathHelper.clamp(p.getShort() / 100f, -40, 40), p.getShort() / 100f, MathHelper.clamp(p.get() / 100f, 0, 1),
                    (p.get() & 1) != 0, MathHelper.clamp(p.getShort() / 1000f, 0, 1));
        }

        /** What this player does right now. */
        static Pose of(ClientPlayerEntity p, float lastYaw) {
            return new Pose(MathHelper.wrapDegrees(p.getHeadYaw() - p.bodyYaw), p.getPitch(), MathHelper.clamp(MathHelper.wrapDegrees(p.getHeadYaw() - lastYaw), -40, 40),
                    p.limbAnimator.getAnimationProgress(), Math.min(1, p.limbAnimator.getSpeed()), p.isInSneakingPose(), p.getHandSwingProgress(1));
        }
    }

    private static final int TALL = 400;

    private final String key;
    private final GuiSurface surface;
    @Nullable private UUID who;
    private Pose to = Pose.IDLE;
    private float head, pitch, turn, limb, stride, swing, voice, mouth;
    private long wantedFrame = -10;
    private boolean queued;

    public Avatar(String key) {
        this.key = "aqua_avatar_" + key;
        surface = new GuiSurface("avatar_" + key, 280, TALL, 2);
    }

    public void pose(Pose p) {
        to = p;
    }

    /** Draws the avatar into a rounded rectangle. The picture itself is made before the next frame. */
    public void draw(DrawContext ctx, @Nullable UUID id, float level, float x, float y, float w, float h, float r, float alpha) {
        who = id;
        voice = level;
        wantedFrame = Anim.frameId();
        int width = Math.max(140, Math.min(900, Math.round(TALL * w / h)));
        if (Math.abs(width - surface.width()) > 3) {
            surface.resize(width, TALL, 2);
        }
        if (!queued) {
            queued = true;
            SurfaceQueue.beforeWorld(key, this::paint);
        }
        if (surface.ready()) {
            Picture.cover(ctx, surface.texture(), surface.width() / (float) TALL, true, x, y, w, h, r, alpha);
        } else {
            R2D.round(ctx, x, y, w, h, r, dev.aqua.client.render.Colors.withAlpha(0xFF123A78, alpha));
        }
    }

    private void paint() {
        if (Anim.frameId() - wantedFrame > 3) {
            SurfaceQueue.remove(key);
            queued = false;
            return;
        }
        float dt = Math.min(0.1f, Anim.delta());
        float k = 1 - (float) Math.exp(-dt * 11);
        head += (to.headYaw - head) * k;
        pitch += (to.pitch - pitch) * k;
        turn += (to.turn - turn) * k * 0.6f;
        stride += (to.stride - stride) * k;
        limb += stride * dt * 20;
        // A hit is a short swing: it starts when the other side's begins and then runs by itself.
        swing = swing > 0 ? (swing + dt * 3.4f >= 1 ? 0 : swing + dt * 3.4f) : to.swing > 0.02f && to.swing < 0.6f ? 0.02f : 0;
        mouth += (Math.min(1, voice * 1.8f) - mouth) * (1 - (float) Math.exp(-dt * 16));
        double t = System.nanoTime() / 1e9;
        surface.draw(ctx -> {
            int w = surface.width();
            R2D.roundGradientV(ctx, 0, 0, w, TALL, 0, 0xFF63B9FF, 0xFF0B3E9E);
            R2D.circle(ctx, w / 2f, TALL * 0.46f, TALL * (0.36f + 0.02f * mouth), 0x26FFFFFF);
            R2D.circle(ctx, w / 2f, TALL * 0.46f, TALL * (0.27f + 0.03f * mouth), 0x26FFFFFF);
            PlayerEntityRenderState s = new PlayerEntityRenderState();
            s.entityType = EntityType.PLAYER;
            s.id = -1;
            s.width = 0.6f;
            s.height = 1.8f;
            s.skinTextures = Faces.skin(who);
            s.age = (float) (t * 20 % 100000);
            s.isInSneakingPose = to.sneaking;
            s.bodyYaw = 180 + MathHelper.clamp(turn, -30, 30) * 0.8f + (float) Math.sin(t * 0.7) * 2;
            s.relativeHeadYaw = MathHelper.clamp(head, -70, 70) + (float) Math.sin(t * 5.1) * 3.5f * mouth;
            s.pitch = MathHelper.clamp(pitch, -60, 60) + (float) Math.sin(t * 11) * 6 * mouth;
            s.limbSwingAnimationProgress = limb;
            s.limbSwingAmplitude = Math.max(stride, 0.12f * mouth);
            s.handSwingProgress = swing;
            s.capeVisible = false;
            // From the waist up, like someone in front of a camera.
            ctx.addEntity(s, Math.round(TALL / 1.42f), new Vector3f(0, to.sneaking ? 1.18f : 1.32f, 0), new Quaternionf().rotateZ((float) Math.PI), null, 0, 0, w, TALL);
        });
    }

    /** True once a picture exists (used by the in-game tests). */
    public boolean ready() {
        return surface.ready();
    }

    public GuiSurface surface() {
        return surface;
    }
}
