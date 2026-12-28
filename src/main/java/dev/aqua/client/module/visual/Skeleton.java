package dev.aqua.client.module.visual;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.wear.BoneModels;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

/**
 * Skeleton (the reference's "X-Ray"): glowing bones drawn on players you can see, over a dark see-through
 * body, over their own skin, or over black. Players stay hidden behind walls exactly as in vanilla: the
 * bones are drawn on the player's own model and depth tested like it.
 */
public final class Skeleton extends Module {
    public enum Style implements EnumSetting.Displayable {
        XRAY("X-Ray film"), GLOW("Over the skin"), NEON("Neon on black");
        private final String label;

        Style(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public enum Who implements EnumSetting.Displayable {
        EVERYONE("Everyone"), ME("Only me"), OTHERS("Other players");
        private final String label;

        Who(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Look", Style.XRAY));
    private final ColorSetting colour = add(new ColorSetting("colour", "Bone colour", 0xFFEBDDFF, false, false));
    private final ColorSetting glowColour = add(new ColorSetting("glow", "Glow colour", 0xFFB46CFF, false, false));
    private final EnumSetting<Who> who = add(new EnumSetting<>("who", "Players", Who.EVERYONE));

    public Skeleton() {
        super("skeleton", "Skeleton", "See the bones of every player: three looks, one skeleton.", Category.RENDER, false,
                "bones", "skeleton", "x-ray film", "skull", "halloween", "spooky");
    }

    public Style style() {
        return style.get();
    }

    /** Whether the bones are drawn on this player (and its body restyled). */
    public boolean appliesTo(PlayerEntityRenderState s) {
        if (!isEnabled() || s.invisible || s.spectator) {
            return false;
        }
        boolean me = mc.player != null && s.id == mc.player.getId();
        return switch (who.get()) {
            case EVERYONE -> true;
            case ME -> me;
            case OTHERS -> !me;
        };
    }

    /** Body tint for the X-Ray and Neon looks (the model is drawn translucent with it). */
    public int bodyTint() {
        return style.is(Style.NEON) ? 0xF0050308 : 0x5C2A1E46;
    }

    // ------------------------------------------------------------------ drawing

    private static final float EPS = 0.06f;

    /**
     * Queues every bone on the posed model; far players get drawn lines instead of modelled bones. Part transforms are taken now: the model is shared by all
     * players and posed again for the next one before queued drawing runs.
     */
    public void submit(boolean near, MatrixStack matrices, PlayerEntityModel model, net.minecraft.client.render.command.OrderedRenderCommandQueue queue) {
        int core0 = colour.color();
        int glow = glowColour.color();
        int core = style.is(Style.NEON) ? Colors.lerp(core0, glow, 0.35f) : core0;
        boolean thin = model.thinArms;
        part(near, matrices, queue, model.head, core, glow, -4, -8, -4, 4, 0, 4, Bone.HEAD);
        part(near, matrices, queue, model.body, core, glow, -4, 0, -2, 4, 12, 2, Bone.BODY);
        part(near, matrices, queue, model.rightArm, core, glow, thin ? -2 : -3, -2, -2, 1, 10, 2, Bone.ARM);
        part(near, matrices, queue, model.leftArm, core, glow, -1, -2, -2, thin ? 2 : 3, 10, 2, Bone.ARM);
        part(near, matrices, queue, model.rightLeg, core, glow, -2, 0, -2, 2, 12, 2, Bone.LEG);
        part(near, matrices, queue, model.leftLeg, core, glow, -2, 0, -2, 2, 12, 2, Bone.LEG);
    }

    private enum Bone { HEAD, BODY, ARM, LEG }

    private void part(boolean near, MatrixStack matrices, net.minecraft.client.render.command.OrderedRenderCommandQueue queue, ModelPart part, int core, int glow,
                      float x0, float y0, float z0, float x1, float y1, float z1, Bone bone) {
        if (!part.visible) {
            return;
        }
        matrices.push();
        part.applyTransform(matrices);
        matrices.scale(1f / 16f, 1f / 16f, 1f / 16f);
        float cx = (x0 + x1) / 2f, cz = (z0 + z1) / 2f;
        if (style.is(Style.XRAY) && near) {
            // Real bones inside the see-through body: queued before it, so its film lies over them.
            queue.getBatchingQueue(-1).submitCustom(matrices, dev.aqua.client.render.world.FxLayers.solid(), (e, vc) ->
                    BoneModels.draw(new Mesh(e, vc, 1f), BoneModels.Part.values()[bone.ordinal()], bone == Bone.HEAD || bone == Bone.LEG ? 0 : cx, core, glow));
            matrices.pop();
            return;
        }
        queue.submitCustom(matrices, dev.aqua.client.render.world.FxLayers.GLOW, (entry, vc) -> {
            Matrix4f m = entry.getPositionMatrix();
            for (int face = 0; face < 4; face++) {
                Face f = new Face(m, vc, face, x0 - EPS, x1 + EPS, z0 - EPS, z1 + EPS, cx, cz);
                switch (bone) {
                    case HEAD -> head(f, face, core, glow);
                    case BODY -> body(f, face, core, glow);
                    case ARM -> arm(f, core, glow);
                    case LEG -> leg(f, face, core, glow);
                }
            }
        });
        matrices.pop();
    }

    /** One side of a box: 0 front (-z), 1 back (+z), 2 one side (-x), 3 the other (+x). */
    private record Face(Matrix4f m, VertexConsumer vc, int side, float x0, float x1, float z0, float z1, float cx, float cz) {
        float[] at(float s, float y) {
            return switch (side) {
                case 0 -> new float[]{cx + s, y, z0};
                case 1 -> new float[]{cx - s, y, z1};
                case 2 -> new float[]{x0, y, cz - s};
                default -> new float[]{x1, y, cz + s};
            };
        }

        boolean wide() {
            return side < 2;
        }

        void seg(float s0, float y0, float s1, float y1, float w, int color) {
            float dx = s1 - s0, dy = y1 - y0;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len < 1e-4f) {
                return;
            }
            float nx = -dy / len * w / 2f, ny = dx / len * w / 2f;
            // Stretch the ends a little so joined segments meet without gaps.
            float ex = dx / len * w * 0.35f, ey = dy / len * w * 0.35f;
            put(at(s0 - ex + nx, y0 - ey + ny), color);
            put(at(s0 - ex - nx, y0 - ey - ny), color);
            put(at(s1 + ex - nx, y1 + ey - ny), color);
            put(at(s1 + ex + nx, y1 + ey + ny), color);
        }

        private void put(float[] p, int color) {
            vc.vertex(m, p[0], p[1], p[2]).color(color);
        }
    }

    /** A glowing line: a wide faint halo and a bright core. */
    private static void line(Face f, int core, int glow, float... pts) {
        for (int i = 0; i + 3 < pts.length; i += 2) {
            f.seg(pts[i], pts[i + 1], pts[i + 2], pts[i + 3], 1.35f, Colors.fade(glow, 0.13f));
            f.seg(pts[i], pts[i + 1], pts[i + 2], pts[i + 3], 0.7f, Colors.fade(glow, 0.26f));
            f.seg(pts[i], pts[i + 1], pts[i + 2], pts[i + 3], 0.3f, Colors.fade(core, 0.95f));
        }
    }

    private static void ring(Face f, int core, int glow, float cs, float cy, float r) {
        int n = 10;
        float[] pts = new float[(n + 1) * 2];
        for (int i = 0; i <= n; i++) {
            double a = i * Math.PI * 2 / n;
            pts[i * 2] = cs + (float) Math.cos(a) * r;
            pts[i * 2 + 1] = cy + (float) Math.sin(a) * r;
        }
        line(f, core, glow, pts);
    }

    private static void head(Face f, int face, int core, int glow) {
        if (face == 0) {
            line(f, core, glow, -3.1f, -6.4f, -2.3f, -7.5f, 2.3f, -7.5f, 3.1f, -6.4f, 3.1f, -3.3f, 2.1f, -2.3f, 1.9f, -0.7f,
                    -1.9f, -0.7f, -2.1f, -2.3f, -3.1f, -3.3f, -3.1f, -6.4f);
            ring(f, core, glow, -1.45f, -4.5f, 0.85f);
            ring(f, core, glow, 1.45f, -4.5f, 0.85f);
            line(f, core, glow, 0f, -3.7f, -0.5f, -2.85f, 0.5f, -2.85f, 0f, -3.7f);
            line(f, core, glow, -1.5f, -1.45f, 1.5f, -1.45f);
            for (float s = -1.0f; s <= 1.01f; s += 0.66f) {
                line(f, core, glow, s, -1.85f, s, -1.05f);
            }
        } else {
            float h = f.wide() ? 3.1f : 3.2f;
            line(f, core, glow, -h, -6.3f, -h + 0.9f, -7.5f, h - 0.9f, -7.5f, h, -6.3f, h, -3.0f, h - 1.6f, -1.2f, -h + 1.6f, -1.2f, -h, -3.0f, -h, -6.3f);
            if (face >= 2) {
                ring(f, core, glow, face == 2 ? 1.8f : -1.8f, -4.4f, 0.7f);
            }
        }
    }

    private static void body(Face f, int face, int core, int glow) {
        if (face == 0) {
            line(f, core, glow, 0f, 0.4f, 0f, 10.0f);
            line(f, core, glow, -3.5f, 1.1f, -1.4f, 0.7f, 0f, 0.9f, 1.4f, 0.7f, 3.5f, 1.1f);
            for (int k = 0; k < 4; k++) {
                float y = 2.2f + k * 1.45f;
                float w = 3.3f - k * 0.25f;
                line(f, core, glow, 0f, y, -1.8f, y - 0.3f, -w, y + 0.45f, -w + 0.3f, y + 0.95f);
                line(f, core, glow, 0f, y, 1.8f, y - 0.3f, w, y + 0.45f, w - 0.3f, y + 0.95f);
            }
            line(f, core, glow, -3.2f, 9.4f, -1.3f, 10.4f, 0f, 10.1f, 1.3f, 10.4f, 3.2f, 9.4f);
            line(f, core, glow, -2.6f, 11.3f, -1.0f, 11.6f, 1.0f, 11.6f, 2.6f, 11.3f);
            line(f, core, glow, -3.2f, 9.4f, -2.6f, 11.3f);
            line(f, core, glow, 3.2f, 9.4f, 2.6f, 11.3f);
        } else if (face == 1) {
            line(f, core, glow, 0f, 0.4f, 0f, 11.0f);
            for (float y = 0.9f; y < 10.6f; y += 1.2f) {
                line(f, core, glow, -0.7f, y, 0.7f, y);
            }
            line(f, core, glow, -3.2f, 1.6f, -1.4f, 1.9f, -2.0f, 4.6f, -3.2f, 1.6f);
            line(f, core, glow, 3.2f, 1.6f, 1.4f, 1.9f, 2.0f, 4.6f, 3.2f, 1.6f);
            line(f, core, glow, -3.0f, 9.6f, 0f, 10.6f, 3.0f, 9.6f);
        } else {
            line(f, core, glow, 0.9f, 0.4f, 0.6f, 4.5f, 0.9f, 10.6f);
            for (int k = 0; k < 4; k++) {
                float y = 2.2f + k * 1.45f;
                line(f, core, glow, -1.5f, y + 0.5f, 0.6f, y);
            }
            line(f, core, glow, -1.4f, 9.6f, 0.2f, 11.4f, 1.4f, 10.0f);
        }
    }

    private static void arm(Face f, int core, int glow) {
        ring(f, core, glow, 0f, -1.1f, 0.8f);
        line(f, core, glow, -0.35f, -0.3f, -0.3f, 3.6f);
        line(f, core, glow, 0.35f, -0.3f, 0.3f, 3.6f);
        ring(f, core, glow, 0f, 4.2f, 0.6f);
        line(f, core, glow, -0.55f, 4.8f, -0.5f, 8.5f);
        line(f, core, glow, 0.55f, 4.8f, 0.5f, 8.5f);
        line(f, core, glow, -0.9f, 8.9f, 0.9f, 8.9f);
        for (float s = -0.6f; s <= 0.61f; s += 0.6f) {
            line(f, core, glow, s, 9.15f, s, 9.75f);
        }
    }

    private static void leg(Face f, int face, int core, int glow) {
        ring(f, core, glow, 0f, 0.5f, 0.7f);
        line(f, core, glow, -0.4f, 1.2f, -0.35f, 5.1f);
        line(f, core, glow, 0.4f, 1.2f, 0.35f, 5.1f);
        ring(f, core, glow, 0f, 5.85f, 0.72f);
        line(f, core, glow, -0.6f, 6.6f, -0.55f, 10.7f);
        line(f, core, glow, 0.5f, 6.6f, 0.45f, 10.7f);
        line(f, core, glow, -1.0f, 11.1f, 1.0f, 11.1f);
        if (face == 0) {
            for (float s = -0.9f; s <= 0.91f; s += 0.6f) {
                line(f, core, glow, s, 11.35f, s, 11.85f);
            }
        }
    }
}
