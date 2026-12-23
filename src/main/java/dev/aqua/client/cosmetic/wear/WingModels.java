package dev.aqua.client.cosmetic.wear;

import org.joml.Matrix4f;

/** Every wing design. Body space: pixels, y down, front = -z; the back is at z = 2. */
public final class WingModels {
    private WingModels() {}

    /** Designs, independent of the module's setting. */
    public enum Design { ANGEL, DEVIL, BUTTERFLY, CRYSTAL, AQUA, DRAGON, MECHANICAL, FAIRY, PHOENIX, RAVEN, STAINED_GLASS, SPIRIT }

    /** Between the shoulder blades: well below the neck, which is at 0. */
    static final float ROOT_Y = 5.1f;

    /** Moves from body space into a wing's own space (u outwards, v up, w back). */
    private static void place(Matrix4f m, int side, WingPose p, float size, float root) {
        m.translate(side * (root + 0.7f), ROOT_Y, 2.35f).rotateY((float) Math.toRadians(-side * p.open())).scale(side * size, -size, size)
                .rotateZ((float) Math.toRadians(p.raise()));
    }

    /** @param c colours: near the body, tips, dark parts */
    public static void draw(WearCanvas canvas, Design d, int[] c, WingPose p, float size) {
        switch (d) {
            case ANGEL -> feathered(canvas, FeatherWing.ANGEL, c, p, size * 0.94f);
            case AQUA -> feathered(canvas, FeatherWing.AQUA, c, p, size * 0.94f);
            case RAVEN -> feathered(canvas, FeatherWing.RAVEN, c, p, size * 0.94f);
            case PHOENIX -> feathered(canvas, FeatherWing.PHOENIX, c, p, size * 0.94f);
            case DEVIL, DRAGON -> {
                float k = d == Design.DRAGON ? size * 0.96f : size * 0.98f;
                MembraneWing w = new MembraneWing(d == Design.DRAGON, c, p);
                canvas.solid(m -> both(side -> w.bones(m.transformed(x -> place(x, side, p, k, 1.4f)))));
                canvas.cutout(WearTex.MEMBRANE, m -> both(side -> w.skin(m.transformed(x -> place(x, side, p, k, 1.4f)))));
            }
            case BUTTERFLY -> {
                InsectWing w = new InsectWing(c, p);
                canvas.solid(m -> both(side -> w.hinge(m.transformed(x -> place(x, side, p, size, 0.7f)), c[2])));
                canvas.cutout(WearTex.BUTTERFLY, m -> both(side -> w.butterfly(m.transformed(x -> place(x, side, p, size, 0.7f)).surface(false, 0.55f, 0.12f, 0.5f), 0, 0)));
                canvas.cutout(WearTex.BUTTERFLY_SPOTS, m -> both(side -> {
                    TexMesh t = m.transformed(x -> place(x, side, p, size, 0.7f)).surface(false, 0.4f, 0.5f, 0.2f);
                    w.butterfly(t, 1, 0.07f);
                    w.butterfly(t, 1, -0.07f);
                }));
            }
            case FAIRY -> {
                InsectWing w = new InsectWing(c, p);
                canvas.solid(m -> both(side -> w.fairyFrame(m.transformed(x -> place(x, side, p, size, 0.8f)))));
                canvas.translucent(WearTex.FAIRY, m -> both(side -> w.fairy(m.transformed(x -> place(x, side, p, size, 0.8f)).surface(false, 0.95f, 0.35f, 0.8f))));
                canvas.aura(m -> both(side -> w.dust(m.transformed(x -> place(x, side, p, size, 0.8f)), 14)));
            }
            case STAINED_GLASS -> {
                // Both pictures are painted in the background the first time: no hinges without wings meanwhile.
                if (WearTex.GLASS_LEAD.id() == null | WearTex.GLASS_PANES.id() == null) {
                    return;
                }
                InsectWing w = new InsectWing(c, p);
                canvas.solid(m -> both(side -> w.hinge(m.transformed(x -> place(x, side, p, size, 0.7f)), c[2])));
                canvas.cutout(WearTex.GLASS_LEAD, m -> both(side -> w.lead(m.transformed(x -> place(x, side, p, size, 0.7f)))));
                canvas.translucent(WearTex.GLASS_PANES, m -> both(side -> w.panes(m.transformed(x -> place(x, side, p, size, 0.7f)))));
            }
            case CRYSTAL -> {
                RigidWing w = new RigidWing(c, p);
                canvas.solid(m -> both(side -> w.crystals(m.transformed(x -> place(x, side, p, size, 1.2f)))));
                canvas.aura(m -> both(side -> w.crystalLight(m.transformed(x -> place(x, side, p, size, 1.2f)))));
            }
            case MECHANICAL -> {
                RigidWing w = new RigidWing(c, p);
                canvas.solid(m -> both(side -> w.machine(m.transformed(x -> place(x, side, p, size * 0.92f, 1.4f)))));
                canvas.aura(m -> both(side -> w.machineLight(m.transformed(x -> place(x, side, p, size * 0.92f, 1.4f)))));
            }
            case SPIRIT -> {
                RigidWing w = new RigidWing(c, p);
                canvas.aura(m -> both(side -> w.spirit(m.transformed(x -> place(x, side, p, size, 1f)))));
            }
        }
    }

    private static void feathered(WearCanvas canvas, FeatherWing.Kind kind, int[] c, WingPose p, float size) {
        FeatherWing w = new FeatherWing(kind, c, p);
        canvas.solid(m -> both(side -> w.arm(m.transformed(x -> place(x, side, p, size, 1.3f)))));
        canvas.cutout(kind.flight(), m -> both(side -> w.feathers(m.transformed(x -> place(x, side, p, size, 1.3f)), false)));
        canvas.cutout(kind.covert(), m -> both(side -> w.feathers(m.transformed(x -> place(x, side, p, size, 1.3f)), true)));
        if (kind.fire()) {
            canvas.aura(m -> both(side -> w.light(m.transformed(x -> place(x, side, p, size, 1.3f)))));
        }
    }

    private static void both(java.util.function.IntConsumer side) {
        side.accept(-1);
        side.accept(1);
    }
}
