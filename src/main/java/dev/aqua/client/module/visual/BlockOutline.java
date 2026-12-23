package dev.aqua.client.module.visual;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldView;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix4f;

/** The outline of the block you are looking at: glides from block to block, or shows only its corners. */
public final class BlockOutline extends Module {
    public enum Style implements EnumSetting.Displayable {
        EDGES("Edges"), CORNERS("Corners");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Style", Style.EDGES));
    private final ColorSetting color = add(new ColorSetting("color", "Outline", 0xFF52E4F2, true, true));
    private final NumberSetting width = add(new NumberSetting("width", "Width", 2.0, 0.5, 5.0, 0.25).unit(" px"));
    private final BoolSetting fill = add(new BoolSetting("fill", "Fill faces", true));
    private final ColorSetting fillColor = add(new ColorSetting("fill_color", "Fill", 0x2652E4F2, true, true).visibleWhen(fill::on));
    private final BoolSetting glow = add(new BoolSetting("glow", "Glow", false));
    private final BoolSetting glide = add(new BoolSetting("glide", "Glide between blocks", true));
    private final BoolSetting pulse = add(new BoolSetting("pulse", "Breathe", false).describe("The fill slowly brightens and dims"));

    /** The box as drawn now, on its way to the block: minX, minY, minZ, maxX, maxY, maxZ. */
    private final double[] at = new double[6];
    private final double[] to = new double[6];
    private float shown;
    private long lastNanos;
    private long lastFrame = -1;

    public BlockOutline() {
        super("block_outline", "Block Overlay", "Restyles the outline of the block you are looking at.", Category.RENDER, false,
                "outline", "selection", "highlight block", "block outline");
    }

    /** How far the drawn box still is from the block, in blocks (used by the in-game tests). */
    public double travelling() {
        double d = 0;
        for (int i = 0; i < 6; i++) {
            d = Math.max(d, Math.abs(at[i] - to[i]));
        }
        return d;
    }

    @Override
    public void onWorldChange() {
        lastNanos = 0;
    }

    public void draw(Fx fx, VertexConsumerProvider vcp, BlockPos pos, VoxelShape shape) {
        if (shape.isEmpty()) {
            return;
        }
        Box b = shape.getBoundingBox();
        to[0] = pos.getX() + b.minX;
        to[1] = pos.getY() + b.minY;
        to[2] = pos.getZ() + b.minZ;
        to[3] = pos.getX() + b.maxX;
        to[4] = pos.getY() + b.maxY;
        to[5] = pos.getZ() + b.maxZ;
        if (lastFrame != Anim.frameId()) {
            lastFrame = Anim.frameId();
            long now = System.nanoTime();
            float dt = (now - lastNanos) / 1.0e9f;
            lastNanos = now;
            boolean fresh = dt > 0.25f;
            if (fresh) {
                shown = 0f;
            }
            float speed = Aqua.ui().animationScale() <= 0f ? 1000f : 1f / Aqua.ui().animationScale();
            shown = Math.min(1f, shown + (fresh ? 0.016f : dt) * 9f * speed);
            // Far jumps (turning round) do not sweep through the world.
            double move = glide.on() && !fresh && travelling() < 6 ? 1 - Math.exp(-dt * 26f * speed) : 1;
            for (int i = 0; i < 6; i++) {
                at[i] += (to[i] - at[i]) * move;
                if (Math.abs(at[i] - to[i]) < 0.004) {
                    at[i] = to[i];
                }
            }
        }
        float ease = 1 - (1 - shown) * (1 - shown);
        VertexConsumer lines = vcp.getBuffer(glow.on() ? FxLayers.GLOW : FxLayers.COLOR);
        int c = Colors.fade(color.color(), ease);
        boolean still = travelling() == 0;
        double grow = 0.002;
        if (fill.on()) {
            VertexConsumer faces = vcp.getBuffer(FxLayers.COLOR);
            float wave = pulse.on() ? 0.65f + 0.35f * (float) Math.sin(System.nanoTime() / 1.0e9 * 2.4) : 1f;
            int f = Colors.fade(fillColor.color(), ease * wave);
            if (still) {
                shape.forEachBox((x0, y0, z0, x1, y1, z1) -> fx.box(faces, pos.getX() + x0 - grow, pos.getY() + y0 - grow, pos.getZ() + z0 - grow,
                        pos.getX() + x1 + grow, pos.getY() + y1 + grow, pos.getZ() + z1 + grow, f));
            } else {
                fx.box(faces, at[0] - grow, at[1] - grow, at[2] - grow, at[3] + grow, at[4] + grow, at[5] + grow, f);
            }
        }
        if (style.is(Style.CORNERS)) {
            box(fx, lines, grow, c, 0.26);
        } else if (still) {
            // The outer edges only, as Minecraft draws them: none between the parts of a stair or a fence.
            double mx = pos.getX() + (b.minX + b.maxX) / 2, my = pos.getY() + (b.minY + b.maxY) / 2, mz = pos.getZ() + (b.minZ + b.maxZ) / 2;
            shape.forEachEdge((x0, y0, z0, x1, y1, z1) -> edge(fx, lines, out(pos.getX() + x0, mx), out(pos.getY() + y0, my), out(pos.getZ() + z0, mz),
                    out(pos.getX() + x1, mx), out(pos.getY() + y1, my), out(pos.getZ() + z1, mz), c));
        } else {
            box(fx, lines, grow, c, 1);
        }
    }

    /** Moves a coordinate a hair away from the middle of the block, off its faces. */
    private static double out(double v, double middle) {
        return v + (v < middle ? -0.002 : v > middle ? 0.002 : 0);
    }

    /** The twelve edges of the moving box; {@code part} below 1 draws only that share of each from both ends. */
    private void box(Fx fx, VertexConsumer vc, double grow, int c, double part) {
        for (int axis = 0; axis < 3; axis++) {
            int u = (axis + 1) % 3, v = (axis + 2) % 3;
            double lo = at[axis] - grow, hi = at[axis + 3] + grow, len = (hi - lo) * part;
            for (int k = 0; k < 4; k++) {
                double a = (k & 1) == 0 ? at[u] - grow : at[u + 3] + grow, b = (k & 2) == 0 ? at[v] - grow : at[v + 3] + grow;
                if (part >= 1) {
                    along(fx, vc, axis, lo, hi, a, b, c);
                } else {
                    along(fx, vc, axis, lo, lo + len, a, b, c);
                    along(fx, vc, axis, hi - len, hi, a, b, c);
                }
            }
        }
    }

    private void along(Fx fx, VertexConsumer vc, int axis, double from, double end, double a, double b, int c) {
        switch (axis) {
            case 0 -> edge(fx, vc, from, a, b, end, a, b, c);
            case 1 -> edge(fx, vc, b, from, a, b, end, a, c);
            default -> edge(fx, vc, a, b, from, a, b, end, c);
        }
    }

    /** One edge, the chosen number of pixels wide at any distance. */
    private void edge(Fx fx, VertexConsumer vc, double x0, double y0, double z0, double x1, double y1, double z1, int c) {
        float ax = (float) (x0 - fx.cam.x), ay = (float) (y0 - fx.cam.y), az = (float) (z0 - fx.cam.z);
        float bx = (float) (x1 - fx.cam.x), by = (float) (y1 - fx.cam.y), bz = (float) (z1 - fx.cam.z);
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float mx = (ax + bx) / 2, my = (ay + by) / 2, mz = (az + bz) / 2;
        float sx = dy * mz - dz * my, sy = dz * mx - dx * mz, sz = dx * my - dy * mx;
        float n = MathHelper.sqrt(sx * sx + sy * sy + sz * sz);
        if (n < 1.0e-6f) {
            return;
        }
        float px = width.f() / 2f * (mc.getWindow().getFramebufferHeight() / 1080f);
        float wa = WorldView.pixel(Math.sqrt(ax * ax + ay * ay + az * az)) * px / n;
        float wb = WorldView.pixel(Math.sqrt(bx * bx + by * by + bz * bz)) * px / n;
        // Each end runs on by half a width, so the corners close.
        float len = MathHelper.sqrt(dx * dx + dy * dy + dz * dz), ea = wa * n / len, eb = wb * n / len;
        ax -= dx * ea;
        ay -= dy * ea;
        az -= dz * ea;
        bx += dx * eb;
        by += dy * eb;
        bz += dz * eb;
        Matrix4f m = fx.matrices.peek().getPositionMatrix();
        vc.vertex(m, ax - sx * wa, ay - sy * wa, az - sz * wa).color(c);
        vc.vertex(m, ax + sx * wa, ay + sy * wa, az + sz * wa).color(c);
        vc.vertex(m, bx + sx * wb, by + sy * wb, bz + sz * wb).color(c);
        vc.vertex(m, bx - sx * wb, by - sy * wb, bz - sz * wb).color(c);
    }
}
