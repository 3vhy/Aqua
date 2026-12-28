package dev.aqua.client.phone.hand;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.apps.PhoneCamera;
import dev.aqua.client.phone.device.PhoneDevice;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.os.PhoneState;
import dev.aqua.client.render.surface.SurfaceLayers;
import dev.aqua.client.render.world.FxLayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;

/** The phone on your own player model (third person, inventory). Nobody else sees it. */
public final class PhoneHandFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final float SCALE = 1 / 235f;
    public PhoneHandFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    /** 0..1 for your own player while the phone is out. */
    public static float amount(PlayerEntityRenderState state) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || state.id != mc.player.getId() || PhoneModule.get() == null) {
            return 0;
        }
        return Math.max(0, Math.min(1, PhoneState.held()));
    }

    /** Raises the arm so that the phone is in front of the face. */
    public static void pose(BipedEntityModel<?> m, PlayerEntityRenderState state) {
        float a = amount(state);
        boolean selfie = PhoneCamera.selfie() && MinecraftClient.getInstance().player != null && state.id == MinecraftClient.getInstance().player.getId();
        if (a < 0.01f && !selfie) {
            return;
        }
        boolean left = PhoneHand.arm(MinecraftClient.getInstance().player) == Arm.LEFT;
        var arm = left ? m.leftArm : m.rightArm;
        float s = left ? 1 : -1;
        if (selfie) {
            // The arm reaches past the camera, as it does in a real selfie.
            arm.pitch = -1.62f + m.head.pitch;
            arm.yaw = m.head.yaw + s * 0.10f;
            arm.roll = 0;
            return;
        }
        arm.pitch = mix(arm.pitch, -1.22f + m.head.pitch * 0.35f, a);
        arm.yaw = mix(arm.yaw, s * 0.34f + m.head.yaw * 0.4f, a);
        arm.roll = mix(arm.roll, 0, a);
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    @Override
    public void render(MatrixStack ms, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        float a = amount(state);
        if (a < 0.05f || PhoneCamera.selfie() || state.invisible || !PhoneOs.get().ready()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        Arm arm = PhoneHand.arm(mc.player);
        float s = arm == Arm.LEFT ? 1 : -1;
        ms.push();
        getContextModel().setArmAngle(state, arm, ms);
        // Palm: the end of the arm, on the side that looks at the face.
        ms.translate(s * 1f / 16, 11f / 16, -2.6f / 16);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90 + 24));
        ms.translate(0, -0.17f, 0);
        float k = SCALE * a;
        ms.scale(k, k, k);
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-90 * PhoneState.turn()));
        float lf = Mesh.lightFactor(light, mc.world == null ? 0 : 0f);
        PhoneDevice.State d = PhoneState.device(state.bodyYaw / 60f);
        queue.submitCustom(ms, FxLayers.solid(), (entry, vc) -> PhoneDevice.drawBody(new Mesh(entry, vc, lf), d));
        queue.submitCustom(ms, SurfaceLayers.of(PhoneOs.get().texture()), (entry, vc) -> PhoneDevice.drawScreen(entry, vc, d));
        queue.submitCustom(ms, FxLayers.GLOW, (entry, vc) -> PhoneDevice.drawGlare(entry, vc, d));
        ms.pop();
    }
}
