package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.wear.WearCanvas;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;

/**
 * Glass cubes drifting high in the sky. Each keeps its own place in the world, so you walk under them; when
 * one is far behind you it fades and another appears ahead.
 */
public final class FloatingCubes extends Module implements WorldEffect {
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0x55FFFFFF, true, false));
    private final NumberSetting amount = add(new NumberSetting("amount", "Amount", 14, 4, 40, 1));
    private final NumberSetting size = add(new NumberSetting("size", "Size", 1.6, 0.5, 4.0, 0.1));

    private static final int MAX = 40;
    private static final float SPAN = 88;
    private final float[] bx = new float[MAX], by = new float[MAX], bz = new float[MAX], ph = new float[MAX], sc = new float[MAX];
    private double base = Double.NaN;

    public FloatingCubes() {
        super("floating_cubes", "Floating Cubes", "Glass cubes slowly turning in the sky, each with a light inside.", Category.RENDER, false,
                "cubes", "ambient", "sky decoration");
        Random r = Random.create(42);
        for (int i = 0; i < MAX; i++) {
            // Evenly spread (a golden-ratio lattice), so there are never bare patches or clumps.
            bx[i] = (i * 0.7548777f % 1) * SPAN;
            bz[i] = (i * 0.5698403f % 1) * SPAN;
            by[i] = 11 + r.nextFloat() * 18;
            ph[i] = r.nextFloat() * 10;
            sc[i] = 0.55f + r.nextFloat() * r.nextFloat() * 1.3f;
        }
    }

    private static double around(double b, double p) {
        return p + (((b - p) % SPAN + SPAN) % SPAN) - SPAN / 2 ;
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (mc.player == null) {
            return;
        }
        float time = (System.currentTimeMillis() % 10000000L) / 1000f;
        int n = Math.min(MAX, Math.round(amount.f() * Math.max(0.3f, Aqua.ui().particleBudget())));
        double px = mc.player.getX(), pz = mc.player.getZ();
        // The sky they hang in follows your height slowly, not every jump.
        double y = mc.player.getY();
        base = Double.isNaN(base) || Math.abs(base - y) > 40 ? y : base + (y - base) * Math.min(1, dev.aqua.client.render.Anim.delta() * 0.4);
        int argb = color.color();
        float alpha = (argb >>> 24) / 255f, day = 0.55f + 0.45f * (1 - mc.world.getAmbientDarkness() / 11f);
        for (int i = 0; i < n; i++) {
            double wx = around(bx[i], px), wz = around(bz[i], pz);
            double d = Math.hypot(wx - px, wz - pz);
            float near = (float) Math.max(0, Math.min(1, (SPAN / 2 - d) / 9));
            if (near <= 0) {
                continue;
            }
            fx.matrices.push();
            fx.matrices.translate(wx - fx.cam.x, base + by[i] + Math.sin(time * 0.4 + ph[i]) * 0.8 - fx.cam.y, wz - fx.cam.z);
            fx.matrices.multiply(RotationAxis.POSITIVE_Y.rotation(time * 0.25f + ph[i]));
            fx.matrices.multiply(RotationAxis.POSITIVE_X.rotation(time * 0.18f + ph[i] * 0.5f));
            float s = size.f() * sc[i] * (0.4f + 0.6f * near);
            fx.matrices.scale(s, s, s);
            WearCanvas w = WearCanvas.buffers(vcp, fx.matrices, day);
            int glass = Colors.withAlpha(argb, alpha * near * 0.9f), edge = Colors.withAlpha(Colors.lerp(argb, 0xFFFFFFFF, 0.6f), Math.min(1, alpha * 2.4f) * near);
            float turn = time * 0.7f + ph[i];
            w.glass(m -> {
                m.mat(new Material(0, 1, 0.12f, 0.8f)).roundedBox(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.09f, 2, glass);
                m.mat(new Material(0, 1, 0.55f, 0.5f));
                for (int k = 0; k < 4; k++) { // bright edges
                    float a = (k & 1) == 0 ? -0.47f : 0.47f, b = (k & 2) == 0 ? -0.47f : 0.47f;
                    m.capsule(-0.44f, a, b, 0.44f, a, b, 0.022f, 5, edge);
                    m.capsule(a, -0.44f, b, a, 0.44f, b, 0.022f, 5, edge);
                    m.capsule(a, b, -0.44f, a, b, 0.44f, 0.022f, 5, edge);
                }
                Mesh in = m.transformed(x -> x.rotateY(turn).rotateX(turn * 0.7f)); // a smaller cube inside
                in.mat(new Material(0, 1, 0.45f, 0.8f)).roundedBox(-0.17f, -0.17f, -0.17f, 0.17f, 0.17f, 0.17f, 0.05f, 2, Colors.withAlpha(argb, Math.min(1, alpha * 1.8f) * near));
            });
            w.aura(m -> m.mat(new Material(0, 0.2f, 0, 0)).sphere(0, 0, 0, 0.62f, 12, Colors.fade(Colors.withAlpha(argb, 1f), 0.16f * near * Math.min(1, alpha * 3))));
            fx.matrices.pop();
        }
    }
}
