package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;

/**
 * Cyberspace: the world becomes dark glass drawn in glowing lines along every block edge and around
 * every shape, under a dome of grid lines (drawn by {@link dev.aqua.client.render.WorldFx}). It only
 * restyles what you can already see.
 */
public final class Cyberspace extends Module implements dev.aqua.client.render.world.WorldEffect {
    private final ColorSetting colour = add(new ColorSetting("colour", "Line colour", 0xFFC9A7FF, false, false));
    private final NumberSetting glow = add(new NumberSetting("glow", "Glow", 0.7, 0, 1, 0.05));
    private final NumberSetting width = add(new NumberSetting("line_width", "Line width", 0.005, 0.0, 0.08, 0.005)
            .describe("Extra width of the block edges, in blocks"));
    private final NumberSetting darkness = add(new NumberSetting("darkness", "Darkness", 0.6, 0, 1, 0.05));
    private final BoolSetting dome = add(new BoolSetting("dome", "Grid sky", true)
            .describe("A dome of grid lines in place of the sky"));

    private final BoolSetting circuits = add(new BoolSetting("circuits", "Circuits on the ground", true));
    private final NumberSetting packets = add(new NumberSetting("packets", "Packets of light", 14, 0, 40, 1)
            .describe("Glowing cubes that race through the air and turn corners"));

    /** A cube of light that flies straight ahead, turning a corner now and then. */
    private static final class Packet {
        final java.util.ArrayDeque<net.minecraft.util.math.Vec3d> path = new java.util.ArrayDeque<>();
        net.minecraft.util.math.Vec3d at, way;
        float speed, size, left;
    }

    private final java.util.List<Packet> flying = new java.util.ArrayList<>();
    private final java.util.Random random = new java.util.Random();
    private long begun, lastFrame;

    @Override
    protected void onEnable() {
        begun = System.nanoTime();
    }

    @Override
    protected void onDisable() {
        flying.clear();
    }

    /** The new world spreads out from you when it is switched on. */
    public float spread() {
        float t = (System.nanoTime() - begun) / 1.0e9f;
        return t > 4f ? 1000f : 2f + t * t * 26f;
    }

    public float circuits() {
        return circuits.on() ? 1f : 0f;
    }

    private net.minecraft.util.math.Vec3d turn(@org.jetbrains.annotations.Nullable net.minecraft.util.math.Vec3d from) {
        while (true) {
            int k = random.nextInt(8);
            var v = k < 3 ? new net.minecraft.util.math.Vec3d(random.nextBoolean() ? 1 : -1, 0, 0) : k < 6 ? new net.minecraft.util.math.Vec3d(0, 0, random.nextBoolean() ? 1 : -1)
                    : new net.minecraft.util.math.Vec3d(0, random.nextBoolean() ? 1 : -1, 0);
            if (from == null || Math.abs(from.dotProduct(v)) < 0.5) {
                return v;
            }
        }
    }

    @Override
    public Phase phase() {
        return Phase.AFTER;
    }

    @Override
    public void renderWorld(dev.aqua.client.render.world.Fx fx, net.minecraft.client.render.VertexConsumerProvider vcp) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1.0e9f);
        lastFrame = now;
        int most = packets.get().intValue();
        while (flying.size() < most) {
            Packet p = new Packet();
            double a = random.nextDouble() * Math.PI * 2, r = 4 + random.nextDouble() * 18;
            p.at = new net.minecraft.util.math.Vec3d(Math.floor(fx.cam.x + Math.cos(a) * r) + 0.5, Math.floor(fx.cam.y + random.nextDouble() * 9 - 1), Math.floor(fx.cam.z + Math.sin(a) * r) + 0.5);
            p.way = turn(null);
            p.speed = 7 + random.nextFloat() * 11;
            p.size = 0.05f + random.nextFloat() * random.nextFloat() * 0.20f;
            p.left = 2 + random.nextInt(9);
            flying.add(p);
        }
        while (flying.size() > most) {
            flying.removeLast();
        }
        int col = colour.color();
        fx.sparks = vcp.getBuffer(dev.aqua.client.render.world.FxLayers.spark());
        var vc = vcp.getBuffer(dev.aqua.client.render.world.FxLayers.GLOW);
        for (var it = flying.iterator(); it.hasNext(); ) {
            Packet p = it.next();
            float go = p.speed * dt;
            while (go > 0) {
                float d = Math.min(go, p.left);
                p.at = p.at.add(p.way.multiply(d));
                p.left -= d;
                go -= d;
                p.path.addLast(p.at);
                if (p.left <= 0.001f) {
                    p.way = turn(p.way);
                    p.left = 2 + random.nextInt(9);
                }
            }
            while (p.path.size() > 26) {
                p.path.removeFirst();
            }
            double far = p.at.distanceTo(fx.cam);
            if (far > 42) {
                it.remove();
                continue;
            }
            float near = (float) Math.min(1, Math.max(0, (far - 1.5) / 2.5)) * (float) Math.min(1, (42 - far) / 8);
            net.minecraft.util.math.Vec3d before = null;
            int i = 0, size = p.path.size();
            for (var q : p.path) {
                if (before != null) {
                    float a0 = (i - 1f) / size, a1 = (float) i / size;
                    fx.ribbon(vc, before, q, p.size * 0.35f * a0, p.size * 0.35f * a1, Colors.withAlpha(col, 0.75f * a0 * a0 * near), Colors.withAlpha(col, 0.75f * a1 * a1 * near));
                }
                before = q;
                i++;
            }
            double s = p.size;
            fx.box(vc, p.at.x - s, p.at.y - s, p.at.z - s, p.at.x + s, p.at.y + s, p.at.z + s, Colors.withAlpha(Colors.lerp(col, 0xFFFFFFFF, 0.6f), 0.55f * near));
            fx.spark(p.at.x, p.at.y, p.at.z, p.size * 2.6f, Colors.withAlpha(col, 0.55f * near));
        }
    }

    public Cyberspace() {
        super("cyberspace", "Cyberspace", "Step into a digital dimension of light, wires and data.", Category.RENDER, false,
                "wireframe", "grid", "digital", "neon", "tron", "matrix", "cyber");
    }

    public int colour() {
        return colour.color();
    }

    public float glow() {
        return glow.f();
    }

    public float width() {
        return width.f();
    }

    public float darkness() {
        return darkness.f();
    }

    public float dome() {
        return dome.on() ? 1f : 0f;
    }
}
