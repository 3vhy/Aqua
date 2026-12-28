package dev.aqua.client.module.cosmetic;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;

public final class Orbit extends Module implements WorldEffect {
    private final EnumSetting<Orbit.Style> style = this.add(new EnumSetting<>("style", "Style", Orbit.Style.SPIRAL));
    private final ColorSetting color = this.add(new ColorSetting("color", "Colour", -3634689, false, false));
    private final NumberSetting orbs = this.add(new NumberSetting("orbs", "Streams", 1.0, 1.0, 8.0, 1.0));
    private final NumberSetting speed = this.add(new NumberSetting("speed", "Speed", 1.0, 0.2, 3.0, 0.1).unit("x"));

    public Orbit() {
        super("orbit", "Orbit", "Spirals, comets, twin arcs or a cloud of stars.", Category.COSMETICS, false, "orbs", "spiral", "particles");
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (mc.player == null || mc.options.getPerspective().isFirstPerson() && mc.getCameraEntity() == mc.player) {
            return;
        }
        fx.sparks = vcp.getBuffer(FxLayers.spark());
        VertexConsumer glow = vcp.getBuffer(FxLayers.GLOW);
        Vec3d p = mc.player.getLerpedPos(fx.tickDelta);
        float t = (float) (System.currentTimeMillis() % 1000000L) / 1000f * speed.f(), h = mc.player.getHeight() / 1.8f;
        int n = orbs.i(), c = color.color(), hot = Colors.lerp(c, 0xFFFFFFFF, 0.7f);
        switch (style.get()) {
            case SPIRAL -> {
                // Ribbons climbing round you, wide in the middle, with light running up them.
                for (int i = 0; i < n; i++) {
                    double phase = Math.PI * 2 * i / n;
                    int steps = Math.max(28, 90 / n);
                    Vec3d last = null;
                    float lw = 0;
                    int lc = 0, lh = 0;
                    for (int k = 0; k <= steps; k++) {
                        float f = k / (float) steps;
                        double a = phase + t * 1.7 + f * 8.2, r = (0.42 + 0.34 * Math.sin(f * Math.PI)) * (1 + 0.05 * Math.sin(t * 2 + f * 9));
                        Vec3d q = p.add(Math.cos(a) * r, (0.04 + 2.02 * f) * h, Math.sin(a) * r);
                        float env = (float) Math.sin(Math.PI * f), run = 0.45f + 0.55f * (float) Math.pow(0.5 + 0.5 * Math.cos((f * 1.6 - t * 0.55 + i * 0.37) * Math.PI * 2), 3);
                        float w = 0.085f * env * (0.6f + 0.4f * run);
                        int col = Colors.fade(c, 0.42f * env * run), core = Colors.fade(hot, 0.85f * env * run);
                        if (last != null) {
                            fx.ribbon(glow, last, q, lw * 2.4f, w * 2.4f, Colors.fade(lc, 0.35f), Colors.fade(col, 0.35f));
                            fx.ribbon(glow, last, q, lw, w, lc, col);
                            fx.ribbon(glow, last, q, lw * 0.3f, w * 0.3f, lh, core);
                        }
                        last = q;
                        lw = w;
                        lc = col;
                        lh = core;
                        if (k % 9 == 4) { // a few sparks thrown off
                            float s = (t * 0.8f + k * 0.37f + i * 0.21f) % 1;
                            fx.spark(p.x + Math.cos(a) * (r + 0.35 * s), q.y + 0.25 * s, p.z + Math.sin(a) * (r + 0.35 * s), 0.035f * (1 - s) + 0.01f, Colors.fade(hot, 0.8f * (1 - s) * env));
                        }
                    }
                }
            }
            case COMET, BINARY -> {
                // Comets on tilted paths; in Binary they come in pairs that chase each other.
                boolean two = style.is(Style.BINARY);
                int count = two ? n * 2 : n;
                for (int i = 0; i < count; i++) {
                    int path = two ? i / 2 : i;
                    double tilt = 0.5 + 0.35 * Math.sin(path * 2.4), turn = path * 2.399, off = two ? Math.PI * (i % 2) : 0;
                    int ci = two && i % 2 == 1 ? Colors.lerp(c, 0xFFFFFFFF, 0.45f) : c;
                    Vec3d last = null;
                    int steps = Math.max(14, 44 / Math.max(1, count / 2));
                    for (int k = 0; k <= steps; k++) {
                        float f = k / (float) steps;
                        double a = t * 2.4 + off + path * 1.3 - f * (two ? 2.2 : 3.1), r = 0.78 + 0.05 * Math.sin(a * 2);
                        double x = Math.cos(a) * r, z = Math.sin(a) * r;
                        Vec3d q = p.add(x * Math.cos(turn) - z * Math.sin(turn), (1.0 + z * tilt * 1.25 + 0.12 * Math.sin(t + path)) * h, x * Math.sin(turn) + z * Math.cos(turn));
                        float w = 0.10f * (1 - f), w0 = 0.10f * (1 - (k - 1f) / steps);
                        if (last != null) {
                            float e = (1 - f) * (1 - f), e0 = (1 - (k - 1f) / steps) * (1 - (k - 1f) / steps);
                            fx.ribbon(glow, last, q, w0, w, Colors.fade(ci, 0.5f * e0), Colors.fade(ci, 0.5f * e));
                            fx.ribbon(glow, last, q, w0 * 0.35f, w * 0.35f, Colors.fade(hot, 0.9f * e0), Colors.fade(hot, 0.9f * e));
                        } else {
                            fx.spark(q.x, q.y, q.z, 0.22f, Colors.fade(ci, 0.8f));
                            fx.spark(q.x, q.y, q.z, 0.10f, hot);
                        }
                        last = q;
                    }
                }
            }
            case STARDUST -> {
                for (int i = 0; i < 40 * n; i++) {
                    double a = 2.39996 * i + 0.55 * t, f = (i * 0.61803399 + t * 0.16) % 1.0;
                    double r = 0.5 + 0.28 * Math.sin(i * 2.42 + t * 0.6);
                    float env = (float) Math.sin(Math.PI * f), twinkle = 0.35f + 0.65f * (float) Math.pow(0.5 + 0.5 * Math.sin(t * 4 + i * 1.9), 2);
                    boolean big = i % 7 == 0;
                    double x = p.x + r * Math.cos(a), y = p.y + 2.1 * f * h, z = p.z + r * Math.sin(a);
                    fx.spark(x, y, z, big ? 0.09f : 0.04f, Colors.fade(big ? hot : c, env * twinkle));
                    if (big) { // four-pointed stars
                        float l = 0.10f * env * twinkle;
                        Vec3d m = new Vec3d(x, y, z), up = new Vec3d(fx.up).multiply(l), side = new Vec3d(fx.right).multiply(l);
                        int bright = Colors.fade(hot, env * twinkle);
                        fx.ribbon(glow, m, m.add(up), 0.012f, 0, bright, 0);
                        fx.ribbon(glow, m, m.subtract(up), 0.012f, 0, bright, 0);
                        fx.ribbon(glow, m, m.add(side), 0.012f, 0, bright, 0);
                        fx.ribbon(glow, m, m.subtract(side), 0.012f, 0, bright, 0);
                    }
                }
            }
        }
    }

    public static enum Style {
        SPIRAL,
        COMET,
        BINARY,
        STARDUST;
    }
}
