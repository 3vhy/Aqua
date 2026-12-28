package dev.aqua.client.phone.hand;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.device.PhoneDevice;
import dev.aqua.client.phone.device.PhoneModel;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.os.PhoneState;
import dev.aqua.client.render.surface.SurfaceLayers;
import dev.aqua.client.render.world.FxBuffers;
import dev.aqua.client.render.world.FxLayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the phone in your hand in first person, with the arm that holds it. */
public final class PhoneHand {
    /** Blocks per millimetre at size 1. */
    private static final float SCALE = 0.0045f;
    /** 1 while the touch key is held: the phone comes closer and turns to you. */
    private static final Spring NEAR = new Spring(new Motion(0.40f, 0.88f));

    private PhoneHand() {}

    /** The hand that holds the phone: always the one without your main item. */
    public static Arm arm(ClientPlayerEntity p) {
        return p.getMainArm() == Arm.RIGHT ? Arm.LEFT : Arm.RIGHT;
    }

    /** How much of the phone is in view in the hand, 0 to 1. */
    public static float shown() {
        return PhoneModule.get() == null ? 0 : Math.max(0, PhoneState.held());
    }

    public static void render(MatrixStack ms, OrderedRenderCommandQueue queue, ClientPlayerEntity player, int light, float tickProgress) {
        float in = shown();
        if (in < 0.01f || !PhoneOs.get().ready()) {
            return;
        }
        PhoneModule m = PhoneModule.get();
        PhoneModel model = m.model.get();
        float side = arm(player) == Arm.LEFT ? -1 : 1;
        float near = NEAR.target(m.touching() ? 1 : 0).get();
        float open = model.folds() ? PhoneState.open() : 0;
        float size = m.size.get().floatValue() * SCALE * (model.folds() ? 0.92f - 0.14f * open : 1);
        float aspect = (float) MinecraftClient.getInstance().getWindow().getFramebufferWidth()
                / Math.max(1, MinecraftClient.getInstance().getWindow().getFramebufferHeight());
        // Narrow windows: move towards the middle so that the phone stays in view.
        float reach = Math.min(1, aspect / 1.7f);
        ms.push();
        float hidden = 1 - in;
        float turn = PhoneState.turn();
        float halfW = MathHelper.lerp(turn, model.deviceWidth(open > 0.5f), model.height) / 2, halfH = MathHelper.lerp(turn, model.height, model.deviceWidth(open > 0.5f)) / 2;
        // The place that looks natural, then moved and if need be shrunk until the whole phone is on the screen.
        float[] at = {side * ((0.55f + 0.10f * open) * reach - 0.16f * near), -0.25f + 0.10f * near, 1};
        fit(at, -0.82f + 0.10f * near, side, near, m.tilt.get().floatValue(), size, halfW, halfH, aspect);
        size *= at[2];
        ms.translate(at[0] + m.handX.get().floatValue() * 0.4f, at[1] + m.handY.get().floatValue() * 0.3f - hidden * 1.35f, -0.82f + 0.10f * near);
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-side * (19f - 9f * near) + m.tilt.get().floatValue() - side * hidden * 35));
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-13f + 7f * near - hidden * 40));
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-side * (-3.5f + 2f * near) + hidden * side * 20));
        ms.scale(size, -size, -size);
        ms.push();
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-90 * PhoneState.turn()));
        MatrixStack.Entry e = ms.peek();
        float lf = Mesh.lightFactor(light, 0f);
        float glare = MathHelper.wrapDegrees(player.getYaw(tickProgress)) / 60f + player.getPitch(tickProgress) / 90f;
        PhoneDevice.State s = PhoneState.device(glare);
        PhoneDevice.drawBody(new Mesh(e, FxBuffers.provider().getBuffer(FxLayers.solid()), lf), s);
        FxBuffers.flush();
        PhoneDevice.drawScreen(e, FxBuffers.provider().getBuffer(SurfaceLayers.of(PhoneOs.get().texture())), s);
        FxBuffers.flush();
        PhoneDevice.drawGlare(e, FxBuffers.provider().getBuffer(FxLayers.GLOW), s);
        FxBuffers.flush();
        ms.pop();
        if (m.showHand.on() && !player.isInvisible()) {
            hand(ms, queue, player, light, side, model, open);
        }
        ms.pop();
    }

    /** Half the height seen one block away. Minecraft draws hands at 70 degrees, whatever the FOV setting is. */
    private static final float SEEN = (float) Math.tan(Math.toRadians(35));

    /**
     * Moves the phone ({@code at}: x, y, size) so that all four corners are on the screen with a small margin,
     * and makes it smaller only when it would not fit otherwise.
     */
    private static void fit(float[] at, float z, float side, float near, float tilt, float size, float halfW, float halfH, float aspect) {
        Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(-side * (19f - 9f * near) + tilt))
                .rotateX((float) Math.toRadians(-13f + 7f * near)).rotateZ((float) Math.toRadians(-side * (-3.5f + 2f * near)));
        float bottom = -0.93f, top = 0.93f, edge = 0.97f;
        Vector3f p = new Vector3f();
        for (int round = 0; round < 6; round++) {
            float x0 = 9, x1 = -9, y0 = 9, y1 = -9;
            for (int i = 0; i < 4; i++) {
                p.set((i % 2 == 0 ? -halfW : halfW) * size * at[2], (i < 2 ? -halfH : halfH) * size * at[2], 0).rotate(q).add(at[0], at[1], z);
                float d = Math.max(0.05f, -p.z) * SEEN;
                x0 = Math.min(x0, p.x / d / aspect);
                x1 = Math.max(x1, p.x / d / aspect);
                y0 = Math.min(y0, p.y / d);
                y1 = Math.max(y1, p.y / d);
            }
            float fits = Math.min(1, Math.min((top - bottom) / (y1 - y0), 2 * edge / (x1 - x0)));
            at[2] *= fits;
            float d = -z * SEEN;
            at[1] += (y0 < bottom ? bottom - y0 : y1 > top ? top - y1 : 0) * d;
            at[0] += (x0 < -edge ? -edge - x0 : x1 > edge ? edge - x1 : 0) * d * aspect;
            lowest = y0;
            highest = y1;
        }
    }

    private static float lowest;
    private static float highest;

    /** Where the lower and the upper end of the phone are on the screen, -1 (bottom) to 1 (top); for the tests. */
    public static float[] ends() {
        return new float[] {lowest, highest};
    }

    /** The forearm behind the phone, a thumb on the near edge and three fingers round the far edge. */
    private static void hand(MatrixStack ms, OrderedRenderCommandQueue queue, ClientPlayerEntity player, int light, float side, PhoneModel model, float open) {
        float turn = PhoneState.turn();
        float half = MathHelper.lerp(turn, model.deviceWidth(open > 0.5f) / 2, model.height / 2), back = model.depth / 2;
        float px = 1 / (SCALE * 16);
        // Model units (blocks, y down) inside the millimetre space of the phone.
        ms.push();
        float hx = open > 0.02f ? side * half * 0.45f * open : side * half * 0.10f;
        ms.translate(hx, 34, back + 2.2f * px);
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * -24));
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(34));
        ms.scale(16 * px, 16 * px, 16 * px);
        // The arm part hangs from the shoulder at (5, 2) with the hand at the bottom; turn it upside down
        // so that the hand is up here and the shoulder is below the screen.
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180));
        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
        ms.translate(side * 6f / 16, -12f / 16, 0);
        @SuppressWarnings("unchecked")
        PlayerEntityRenderer<net.minecraft.client.network.AbstractClientPlayerEntity> r = (PlayerEntityRenderer<net.minecraft.client.network.AbstractClientPlayerEntity>)
                (Object) MinecraftClient.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        Identifier skin = player.getSkin().body().texturePath();
        if (side < 0) {
            r.renderLeftArm(ms, queue, light, skin, player.isModelPartVisible(PlayerModelPart.LEFT_SLEEVE));
        } else {
            r.renderRightArm(ms, queue, light, skin, player.isModelPartVisible(PlayerModelPart.RIGHT_SLEEVE));
        }
        ms.pop();
        fingers(ms, light, side, half, back, skin);
    }

    private static void fingers(MatrixStack ms, int light, float side, float half, float back, Identifier skin) {
        VertexConsumer vc = FxBuffers.provider().getBuffer(RenderLayers.entityCutoutNoCull(skin));
        MatrixStack.Entry e = ms.peek();
        // Skin of the hand's end of that arm: 4 pixels wide, the last rows of the arm.
        float u0 = side < 0 ? 36 : 44, v0 = side < 0 ? 60 : 28;
        // Fingers round the edge away from the arm.
        float far = -side * half;
        for (int i = 0; i < 4; i++) {
            float y = 2 + i * 13.5f, len = i == 3 ? 2.4f : i == 0 ? 3.4f : 3.9f;
            float in = -side * -1;
            float x0 = far + side * len, x1 = far - side * 5.5f;
            box(e, vc, Math.min(x0, x1), y, -back - 6.5f, Math.max(x0, x1), y + 11.5f, -back - 0.6f, u0 + i % 4, v0, light);
            box(e, vc, Math.min(far + in * 0.4f * -side, far - side * 5.5f), y, -back - 6.5f, Math.max(far + in * 0.4f * -side, far - side * 5.5f), y + 11.5f, back + 7, u0 + i % 4, v0, light);
        }
        // Thumb along the near edge, resting on the frame.
        float edge = side * half;
        ms.push();
        ms.translate(edge + side * 4.5f, 26, 0);
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * -14));
        e = ms.peek();
        box(e, vc, -6, -30, -back - 5.5f, 6, 12, back + 6, u0 + 1, v0, light);
        ms.pop();
        FxBuffers.flush();
    }

    /** A box coloured by one skin pixel column (three pixels tall). */
    private static void box(MatrixStack.Entry e, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, float u, float v, int light) {
        float a = (u + 0.1f) / 64, b = (u + 0.9f) / 64, c = (v + 0.1f) / 64, d = (v + 2.9f) / 64;
        face(e, vc, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1, a, b, c, d, light);
        face(e, vc, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0, 0, 1, a, b, c, d, light);
        face(e, vc, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1, 0, 0, a, b, c, d, light);
        face(e, vc, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1, 0, 0, a, b, c, d, light);
        face(e, vc, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0, -1, 0, a, b, c, d, light);
        face(e, vc, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0, a, b, c, d, light);
    }

    private static void face(MatrixStack.Entry e, VertexConsumer vc, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                             float dx, float dy, float dz, float nx, float ny, float nz, float u0, float u1, float v0, float v1, int light) {
        put(e, vc, ax, ay, az, u0, v0, nx, ny, nz, light);
        put(e, vc, bx, by, bz, u1, v0, nx, ny, nz, light);
        put(e, vc, cx, cy, cz, u1, v1, nx, ny, nz, light);
        put(e, vc, dx, dy, dz, u0, v1, nx, ny, nz, light);
    }

    private static void put(MatrixStack.Entry e, VertexConsumer vc, float x, float y, float z, float u, float v, float nx, float ny, float nz, int light) {
        vc.vertex(e, x, y, z).color(0xFFFFFFFF).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, nx, ny, nz);
    }
}
