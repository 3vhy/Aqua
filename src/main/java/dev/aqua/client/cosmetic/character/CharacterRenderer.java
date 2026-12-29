package dev.aqua.client.cosmetic.character;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.ModelBatch;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Draws a 3D character in place of the player model, posed by the player model's animation. */
public final class CharacterRenderer {
    private static final int HURT = 0xFFFF8A80;
    public static final double FAR = 24 * 24;
    private static long drawn;

    private CharacterRenderer() {}

    /** How many times a character has been submitted for drawing (used by the in-game tests). */
    public static long drawn() {
        return drawn;
    }

    /** @return false while the figure is still being built: draw the normal player for that moment */
    public static boolean render(MatrixStack ms, OrderedRenderCommandQueue queue, PlayerEntityModel model, PlayerEntityRenderState state,
                                 Characters character) {
        if (state.invisible) {
            return true;
        }
        Rig rig = character.rig();
        boolean near = state.squaredDistanceToCamera < FAR;
        if (!rig.ready(near)) {
            // Walking away or up to someone for the first time: the other model stands in until this one is built.
            near = !near;
            if (!rig.ready(near)) {
                return false;
            }
        }
        boolean detailed = near;
        drawn++;
        model.setAngles(state);
        Matrix4fc[] bones = {new Matrix4f().scale(1f / 16f), bone(model.body), bone(model.head), bone(model.rightArm), bone(model.leftArm), bone(model.rightLeg), bone(model.leftLeg)};
        // Parts are placed in blocks but modelled in pixels.
        ModelBatch batch = new ModelBatch().light(light(state.light));
        int tint = state.hurt || state.deathTime > 0 ? HURT : 0xFFFFFFFF;
        rig.place(bones, pose(state), (n, at) -> batch.add(n.mesh(detailed), at, tint));
        batch.submit(ms, queue);
        return true;
    }

    /** The first-person arm: {@code ms} is at the arm's own place already. */
    public static boolean arm(MatrixStack ms, OrderedRenderCommandQueue queue, Characters character, boolean right, int packedLight) {
        Rig rig = character.rig();
        if (!rig.ready(true)) {
            return false;
        }
        ModelBatch batch = new ModelBatch().light(light(packedLight));
        rig.placeArm(right, RigPose.rest((System.currentTimeMillis() % 1_000_000L) / 1000f), (n, at) -> batch.add(n.mesh(true), at, 0xFFFFFFFF));
        ms.push();
        ms.scale(1f / 16f, 1f / 16f, 1f / 16f);
        batch.submit(ms, queue);
        ms.pop();
        return true;
    }

    private static float light(int packed) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return Mesh.lightFactor(packed, mc.world != null ? mc.world.getAmbientDarkness() / 11f : 0f);
    }

    private static Matrix4f bone(ModelPart p) {
        MatrixStack ms = new MatrixStack();
        p.applyTransform(ms);
        return new Matrix4f(ms.peek().getPositionMatrix()).scale(1f / 16f);
    }

    private static RigPose pose(PlayerEntityRenderState s) {
        RigPose p = new RigPose();
        p.idle(s.age / 20f, s.id);
        p.walk = s.limbSwingAnimationProgress;
        p.stride = Math.min(1f, s.limbSwingAmplitude);
        p.headYaw = s.relativeHeadYaw;
        p.headPitch = s.pitch;
        p.glide = s.isGliding ? 1f : 0f;
        p.swim = s.leaningPitch;
        p.sit = s.hasVehicle ? 1f : 0f;
        p.sneak = s.isInSneakingPose ? 1f : 0f;
        if (s.sleepingDirection != null || s.deathTime > 0) {
            p.blink = 1f;
        }
        Sway.of(s.id).step(s, p);
        return p;
    }
}
