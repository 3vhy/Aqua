package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.wear.RelicModels;
import dev.aqua.client.cosmetic.wear.WearCanvas;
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


/**
 * Floating Relics (reference video): glowing orbs float around you and leave a trail as they
 * move. Only you see them.
 */
public final class FloatingRelics extends Module implements WorldEffect {
    public enum Shape implements EnumSetting.Displayable {
        ORBS("Orbs"), GEMS("Gems"), ARTEFACTS("Artefacts"), PLANETS("Planets"), BLADES("Blades of light");
        final String l;

        Shape(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Shape> shape = add(new EnumSetting<>("shape", "Shape", Shape.ORBS));
    private final NumberSetting count = add(new NumberSetting("count", "Relics", 4, 1, 8, 1));
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFFF2C94C, false, false));
    private final NumberSetting trail = add(new NumberSetting("trail", "Trail length", 14, 0, 30, 1));

    private final NumberSetting speed = add(new NumberSetting("speed", "Speed", 1.0, 0.0, 3.0, 0.1).unit("x"));
    private final NumberSetting size = add(new NumberSetting("size", "Size", 1.0, 0.5, 2.0, 0.1).unit("x"));

    private float time;
    private long last;
    private long drawn;

    public FloatingRelics() {
        super("floating_relics", "Floating Relics", "Orbs, gems, old treasures or small planets circle you and leave a trail of light.", Category.COSMETICS, false,
                "relics", "orbs", "floating", "trail", "gems", "artefacts", "planets");
    }

    /** Frames drawn (used by the in-game tests). */
    public long drawn() {
        return drawn;
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (mc.player == null) {
            return;
        }
        drawn++;
        double tall = mc.player.getHeight();
        Vec3d c = mc.player.getLerpedPos(fx.tickDelta).add(0, tall * 0.6, 0);
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        time = (time + dt * speed.f()) % 36000f;
        float t = time;
        int n = count.i();
        VertexConsumer glow = vcp.getBuffer(FxLayers.GLOW);
        int col = color.color();
        float intensity = Math.min(1.5f, Aqua.ui().effectIntensity.f());
        boolean inside = mc.options.getPerspective().isFirstPerson();
        float light = Mesh.lightFactor(mc.getEntityRenderDispatcher().getLight(mc.player, fx.tickDelta), mc.world.getAmbientDarkness() / 11f);
        Shape s = shape.get();
        // The ring they fly on sways, so they never march in a flat circle.
        double lean = 0.32 * Math.sin(t * 0.23), roll = 0.32 * Math.cos(t * 0.31);
        for (int i = 0; i < n; i++) {
            Vec3d p = place(c, t, i, n, lean, roll);
            if (trail.i() > 0) {
                // The path behind it is known, so the trail is exact and needs no memory.
                int steps = Math.max(4, trail.i());
                float span = 0.055f * trail.f();
                Vec3d prev = p;
                for (int k = 1; k <= steps; k++) {
                    float f = 1f - k / (float) steps, f0 = 1f - (k - 1) / (float) steps;
                    Vec3d q = place(c, t - span * k / steps, i, n, lean, roll);
                    float w0 = 0.075f * f0, w1 = 0.075f * f;
                    fx.ribbon(glow, prev, q, w0, w1, Colors.fade(col, 0.38f * f0 * f0 * intensity), Colors.fade(col, 0.38f * f * f * intensity));
                    fx.ribbon(glow, prev, q, w0 * 0.35f, w1 * 0.35f, Colors.fade(Colors.brighten(col, 0.5f), 0.5f * f0 * f0 * intensity), Colors.fade(Colors.brighten(col, 0.5f), 0.5f * f * f * intensity));
                    prev = q;
                }
            }
            if (inside && p.squaredDistanceTo(fx.cam) < 0.5) {
                continue; // never in your face
            }
            fx.matrices.push();
            fx.matrices.translate(p.x - fx.cam.x, p.y - fx.cam.y, p.z - fx.cam.z);
            float out = (float) Math.atan2(p.x - c.x, p.z - c.z);
            // Fronts face away from you, for whoever is looking.
            fx.matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotation(out + 0.5f * (float) Math.sin(t * 0.8f + i * 2)));
            float k = size.f() / 16f * (s == Shape.ORBS || s == Shape.GEMS ? 0.8f : 0.85f);
            fx.matrices.scale(-k, -k, -k);
            fx.matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotation(0.12f * (float) Math.sin(t * 1.1f + i)));
            WearCanvas canvas = WearCanvas.buffers(vcp, fx.matrices, light);
            switch (s) {
                case ORBS -> RelicModels.orb(canvas, col, t, i);
                case GEMS -> {
                    fx.matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotation(t * 1.6f + i));
                    RelicModels.gem(canvas, col, t, i);
                }
                case ARTEFACTS -> RelicModels.draw(canvas, RelicModels.Relic.values()[i % 8], col, t + i * 1.7f);
                case PLANETS -> {
                    fx.matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotation(t * 0.8f + i));
                    RelicModels.planet(canvas, i, t);
                }
                case BLADES -> RelicModels.blade(canvas, col, t, i);
            }
            fx.matrices.pop();
        }
    }

    private Vec3d place(Vec3d c, float t, int i, int n, double lean, double roll) {
        double a = t * 0.9 + i * Math.PI * 2 / n, r = 1.0 + 0.10 * Math.sin(t * 0.7 + i);
        double x = Math.cos(a) * r, z = Math.sin(a) * r;
        return c.add(x, x * lean + z * roll + 0.16 * Math.sin(t * 1.3 + i * 1.7), z);
    }

    @Override
    protected void onDisable() {
        last = 0;
    }
}
