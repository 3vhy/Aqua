package dev.aqua.client.cosmetic.weapon;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.GpuMesh;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.ModelBatch;
import dev.aqua.client.cosmetic.ModelCache;
import dev.aqua.client.cosmetic.model.WeaponModels;
import dev.aqua.client.cosmetic.model.WeaponModels.Kind;
import dev.aqua.client.cosmetic.model.WeaponModels.Style;
import dev.aqua.client.cosmetic.model.WeaponModels.Tier;
import dev.aqua.client.module.visual.HandAura;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Puts a 3D weapon exactly where the game draws the item: same transform, same size, same light. */
public final class WeaponRenderer {
    /** The bend of a bow's limbs is built for this many steps of the draw. */
    private static final int STEPS = 6;
    private static final ModelCache CACHE = new ModelCache(160);
    private static final long[] SEEN = new long[2], RAISED = new long[2];
    private static long drawn;
    private static WeaponLook last;

    private record Part(String name, Style style, Tier tier) {}

    private WeaponRenderer() {}

    /** Weapons drawn so far (used by the in-game tests). */
    public static long drawn() {
        return drawn;
    }

    /** The weapon drawn last (used by the in-game tests). */
    public static WeaponLook last() {
        return last;
    }

    private static GpuMesh part(String name, WeaponLook w, java.util.function.Consumer<Mesh> b) {
        return CACHE.get(new Part(name, w.style(), w.tier()), w.detail(), b);
    }

    /** @return false while the model is being built; the normal item is drawn meanwhile */
    public static boolean render(MatrixStack matrices, OrderedRenderCommandQueue queue, WeaponLook w, Transformation at, boolean glint, int light) {
        ModelBatch batch = new ModelBatch().light(Mesh.lightFactor(light, 0f)).glint(glint ? 1f : 0f);
        if (!collect(batch, w)) {
            return false;
        }
        ItemDisplayContext ctx = w.context();
        matrices.push();
        at.apply(ctx.isLeftHand(), matrices.peek());
        place(matrices, w);
        HandAura ha = ctx.isFirstPerson() ? Aqua.modules().get(HandAura.class) : null;
        int aura = ha == null ? 0 : ha.outline(!ctx.isLeftHand());
        if (aura != 0) {
            batch.submitAura(matrices, queue, aura);
        }
        batch.submit(matrices, queue);
        matrices.pop();
        drawn++;
        last = w;
        return true;
    }

    /** From the unit box of an item picture to the model's own space (pixels). */
    private static void place(MatrixStack m, WeaponLook w) {
        boolean flat = switch (w.context()) {
            case GUI, GROUND, FIXED, ON_SHELF -> true;
            default -> false;
        };
        float px = 1 / 16f;
        switch (w.kind()) {
            case SHIELD -> m.scale(px, px, px);
            case TRIDENT -> {
                if (flat) {
                    diagonal(m, 0.70f);
                } else {
                    m.scale(px, px, px);
                    m.translate(0f, -27f, 0f);
                }
            }
            case SPEAR -> {
                if (flat) {
                    diagonal(m, 0.96f);
                } else {
                    // The in-hand picture runs from the bottom right to the top left, squashed to half depth.
                    m.translate(15.5f * px, 0.5f * px, 0.5f);
                    m.scale(1f, 1f, 2f);
                    m.multiply(new Quaternionf().rotationZ((float) Math.PI / 4));
                    m.scale(px * 0.96f, px * 0.96f, px * 0.96f);
                }
            }
            case BOW, CROSSBOW -> {
                m.translate(0.5f, 0.5f, 0.5f);
                m.multiply(new Quaternionf().rotationZ((float) Math.toRadians(135)));
                m.scale(px, px, px);
                if (w.kind() == Kind.BOW) {
                    m.translate(-0.86f, 0f, 0f);
                }
            }
            // Longer than a pickaxe: in a slot it has to shrink to fit.
            case STAR_WAND -> diagonal(m, flat ? 0.66f : 1f);
            default -> diagonal(m, 1f);
        }
    }

    /**
     * The Star Wand in first person: upright and whole beside the crosshair, with a swing of its own that keeps
     * it in view (the game's swing is made for something held low in the corner).
     *
     * @param lowered 1 while it is put away for another item
     * @return false for anything else, and while the model is being built
     */
    public static boolean wand(MatrixStack m, OrderedRenderCommandQueue queue, WeaponLook w, float swing, float lowered, boolean glint, int light, Runnable inspect) {
        ModelBatch batch = new ModelBatch().light(Mesh.lightFactor(light, 0f)).glint(glint ? 1f : 0f);
        if (w.kind() != Kind.STAR_WAND || !collect(batch, w)) {
            return false;
        }
        int side = w.context().isLeftHand() ? -1 : 1;
        // It rises into view when you change to it.
        long now = System.nanoTime();
        int hand = side > 0 ? 0 : 1;
        if (now - SEEN[hand] > 200_000_000L) {
            RAISED[hand] = now;
        }
        SEEN[hand] = now;
        float up = Math.min(1f, (now - RAISED[hand]) / 0.24e9f);
        lowered = Math.max(lowered, (1 - up) * (1 - up));
        float hit = (float) Math.sin(Math.sqrt(swing) * Math.PI), rad = (float) Math.PI / 180f, unit = 0.0204f;
        m.push();
        m.translate(side * (0.575f - 0.14f * hit), -0.40f + 0.05f * hit - 0.9f * lowered, -1.0f + 0.10f * hit);
        inspect.run();
        // Top forward and towards the crosshair, round the lower end of the staff.
        m.multiply(new Quaternionf().rotateX(-58 * hit * rad).rotateZ(side * (3 + 26 * hit) * rad).rotateY(side * (-24 + 14 * hit) * rad));
        m.scale(unit, unit, unit);
        m.translate(0f, -4f, 0f);
        HandAura ha = Aqua.modules().get(HandAura.class);
        int aura = ha == null ? 0 : ha.outline(!w.context().isLeftHand());
        if (aura != 0) {
            batch.submitAura(m, queue, aura);
        }
        batch.submit(m, queue);
        m.pop();
        drawn++;
        last = w;
        return true;
    }

    private static void diagonal(MatrixStack m, float scale) {
        m.translate(0.6f / 16f, 0.6f / 16f, 0.5f);
        m.multiply(new Quaternionf().rotationZ((float) -Math.PI / 4));
        m.scale(scale / 16f, scale / 16f, scale / 16f);
    }

    private static boolean collect(ModelBatch batch, WeaponLook w) {
        Kind kind = w.kind();
        Style s = w.style();
        Tier t = w.tier();
        GpuMesh body = part(kind.name(), w, m -> WeaponModels.build(m, kind, s, t));
        if (kind != Kind.BOW && kind != Kind.CROSSBOW) {
            if (!body.ready()) {
                return false;
            }
            batch.add(body);
            return true;
        }
        boolean bow = kind == Kind.BOW;
        float pull = Math.max(0f, Math.min(1f, w.pull()));
        int step = Math.round(pull * (STEPS - 1));
        float bent = step / (float) (STEPS - 1);
        GpuMesh limb = part(kind + "_limb" + step, w, m -> limb(m, bow, s, t, bent));
        GpuMesh string = part("string", w, m -> WeaponModels.string(m, s, t));
        GpuMesh load = switch (w.load()) {
            case ARROW -> part("arrow", w, m -> WeaponModels.arrow(m, s, t));
            case ROCKET -> part("rocket", w, WeaponModels::rocket);
            case NONE -> null;
        };
        boolean ready = body.ready() & string.ready() & limb.ready();
        if (load != null) {
            ready &= load.ready();
        }
        if (step == 0 && bow) {
            // Have the drawn shapes at hand before the first shot.
            for (int i = 1; i < STEPS; i++) {
                float b = i / (float) (STEPS - 1);
                part(kind + "_limb" + i, w, m -> limb(m, true, s, t, b));
            }
        }
        if (!ready) {
            return false;
        }
        batch.add(body);
        batch.add(limb);
        batch.add(limb, new Matrix4f().rotateX((float) Math.PI), -1);
        float[] n = bow ? WeaponModels.bowNock(s, bent) : WeaponModels.crossbowNock(bent);
        float sx = bow ? n[0] - 6.2f * pull : n[0] + (-5.6f - n[0]) * pull;
        float z = bow ? 0f : 1.15f;
        for (int q = -1; q <= 1; q += 2) {
            Vector3f d = new Vector3f(sx - n[0], -q * n[1], z);
            float len = d.length();
            batch.add(string, new Matrix4f().translate(n[0], q * n[1], 0).rotate(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), d.normalize())).scale(1, len, 1), -1);
        }
        if (load != null) {
            batch.add(load, new Matrix4f().translate(sx, 0, bow ? 0f : 1.3f), -1);
        }
        return true;
    }

    private static void limb(Mesh m, boolean bow, Style s, Tier t, float pull) {
        if (bow) {
            WeaponModels.bowLimb(m, s, t, pull);
        } else {
            WeaponModels.crossbowLimb(m, s, t, pull);
        }
    }
}
