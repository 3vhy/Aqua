package dev.aqua.client.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.CuteWorld;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.FxLayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.ModelWithHead;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/**
 * Cute World's faces: a painted face on the front of any model with a head (mobs and players), over a
 * fill in the creature's own skin colour so the old eyes and mouth do not show through.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public final class CuteFaceFeature<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends FeatureRenderer<S, M> {
    private final LivingEntityRenderer renderer;

    public CuteFaceFeature(LivingEntityRenderer renderer) {
        super(renderer);
        this.renderer = renderer;
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, S state, float limbAngle, float limbDistance) {
        if (Aqua.modules() == null || state.invisible) {
            return;
        }
        CuteWorld cw = Aqua.modules().get(CuteWorld.class);
        boolean player = state instanceof PlayerEntityRenderState;
        if (cw == null || !cw.faceOn(player)) {
            return;
        }
        if (player) {
            Look look = Look.of((PlayerEntityRenderState) state);
            if (look != null && look.character() != null) {
                return;
            }
        }
        // The head: the model's own, or its part named "head" (and "real_head" inside it, as wolves have).
        EntityModel<?> model = getContextModel();
        ModelPart head;
        if (model instanceof ModelWithHead mh) {
            head = mh.getHead();
        } else if (model.getRootPart().hasChild("head")) {
            head = model.getRootPart().getChild("head");
        } else {
            return;
        }
        if (!head.visible || head.hidden) {
            return;
        }
        ModelPart inner = null;
        if (head.cuboids.isEmpty()) {
            if (!head.hasChild("real_head")) {
                return;
            }
            inner = head.getChild("real_head");
            if (inner.cuboids.isEmpty()) {
                return;
            }
        }
        ModelPart shape = inner != null ? inner : head;
        ModelPart.Cuboid box = null;
        float best = 0;
        for (ModelPart.Cuboid c : shape.cuboids) {
            float v = (c.maxX - c.minX) * (c.maxY - c.minY) * (c.maxZ - c.minZ);
            if (v > best) {
                best = v;
                box = c;
            }
        }
        if (box == null || box.maxX - box.minX < 2.5f || box.maxY - box.minY < 2.5f) {
            return;
        }
        float u0 = 1, v0 = 1, u1 = 0, v1 = 0;
        boolean found = false;
        for (ModelPart.Quad q : box.sides) {
            if (q.direction().z() < -0.9f) {
                for (ModelPart.Vertex vx : q.vertices()) {
                    u0 = Math.min(u0, vx.u());
                    u1 = Math.max(u1, vx.u());
                    v0 = Math.min(v0, vx.v());
                    v1 = Math.max(v1, vx.v());
                }
                found = true;
            }
        }
        int fill = 0;
        if (found) {
            Identifier tex = renderer.getTexture(state);
            if (tex != null) {
                fill = CuteWorld.faceColour(tex, u0, v0, u1, v1);
            }
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        float dark = mc.world != null ? mc.world.getAmbientDarkness() / 11f : 0f;
        float lf = Mesh.lightFactor(light, dark);
        int fillColour = fill == 0 ? 0 : Colors.withAlpha(Colors.darken(fill, 1f - lf), 1f);
        int tint = Colors.withAlpha(Colors.darken(0xFFFFFFFF, 1f - Math.max(0.35f, lf)), 1f);
        float x0 = box.minX, x1 = box.maxX, y0 = box.minY, y1 = box.maxY, z = box.minZ;
        // A face is laid out on a square: fit it into the head's front, centred and a little low.
        float w = x1 - x0, h = y1 - y0;
        float size = Math.min(w, h * 1.1f);
        float fx0 = (x0 + x1) / 2f - size / 2f, fx1 = fx0 + size;
        float fy0 = y1 - size * 1.02f, fy1 = fy0 + size;
        int expr = cw.expression().ordinal();
        boolean cheeks = cw.cheeks();
        CuteWorld.ensurePainted();
        matrices.push();
        head.applyTransform(matrices);
        if (inner != null) {
            inner.applyTransform(matrices);
        }
        matrices.scale(1f / 16f, 1f / 16f, 1f / 16f);
        int fc = fillColour;
        float fy = y0 + h * 0.34f;
        float cells = CuteWorld.CELLS;
        // One layer, one call: the fill, then the face, then the cheeks, in that order.
        float ccx = (x0 + x1) / 2f, ccy = (y0 + y1) / 2f;
        queue.submitCustom(matrices, FxLayers.textured(CuteWorld.FACES), (entry, vc) -> {
            Matrix4f m = entry.getPositionMatrix();
            // Only when the face looks towards the camera (these decals do not wait for the head's depth).
            org.joml.Vector3f centre = m.transformPosition(new org.joml.Vector3f(ccx, ccy, z));
            org.joml.Vector3f normal = entry.getNormalMatrix().transform(new org.joml.Vector3f(0, 0, -1));
            if (normal.dot(centre) >= 0f) {
                return;
            }
            if (fc != 0) {
                quad(m, vc, x0 + 0.02f, fy, x1 - 0.02f, y1 - 0.02f, z - 0.035f, 6.25f / cells, 0.25f, 6.75f / cells, 0.75f, fc, true);
            }
            quad(m, vc, fx0, fy0, fx1, fy1, z - 0.07f, expr / cells, 0, (expr + 1) / cells, 1, tint, true);
            if (cheeks) {
                quad(m, vc, fx0, fy0, fx1, fy1, z - 0.09f, 5f / cells, 0, 6f / cells, 1, Colors.fade(0xFFFFFFFF, 0.9f), true);
            }
        });
        matrices.pop();
    }

    private static void quad(Matrix4f m, VertexConsumer vc, float x0, float y0, float x1, float y1, float z,
                             float u0, float v0, float u1, float v1, int color, boolean textured) {
        if (textured) {
            vc.vertex(m, x0, y0, z).texture(u1, v0).color(color);
            vc.vertex(m, x0, y1, z).texture(u1, v1).color(color);
            vc.vertex(m, x1, y1, z).texture(u0, v1).color(color);
            vc.vertex(m, x1, y0, z).texture(u0, v0).color(color);
        } else {
            vc.vertex(m, x0, y0, z).color(color);
            vc.vertex(m, x0, y1, z).color(color);
            vc.vertex(m, x1, y1, z).color(color);
            vc.vertex(m, x1, y0, z).color(color);
        }
    }
}
