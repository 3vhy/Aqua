package dev.aqua.client.cosmetic.knife;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.GpuMesh;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.ModelBatch;
import dev.aqua.client.cosmetic.ModelCache;
import dev.aqua.client.cosmetic.model.Finish;
import dev.aqua.client.cosmetic.model.GloveModel;
import dev.aqua.client.cosmetic.model.KnifeModels;
import dev.aqua.client.donut.money.fx.MeshView;
import dev.aqua.client.module.cosmetic.Knives;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix4f;

import java.util.function.Consumer;

/** Puts the parts of a knife together: still pieces, and the moving ones of folding knives. */
public final class KnifeSkins {
    private static final ModelCache CACHE = new ModelCache(96);

    private record Look(String part, String finish, int c1, int c2) {}

    private KnifeSkins() {}

    /**
     * Adds a knife to a batch.
     *
     * @param at    where the knife goes, copied
     * @param fold  degrees the blade is folded (folding knives)
     * @param fold2 degrees the loose handle of a butterfly knife is folded
     * @return false while a part is still being built (draw the normal item meanwhile)
     */
    public static boolean add(ModelBatch batch, Knives.Type type, String finish, int c1, int c2, float detail, Matrix4f at, float fold, float fold2) {
        boolean theme = finish.equals("THEME");
        Finish f = Finish.of(finish, c1, c2);
        String fin = type.sword ? "" : finish;
        int a = theme && !type.sword ? c1 : 0, b = theme && !type.sword ? c2 : 0;
        return switch (type) {
            case BUTTERFLY -> {
                GpuMesh blade = part("butterfly_blade", fin, a, b, detail, m -> KnifeModels.butterflyBlade(m, f));
                GpuMesh safe = part("butterfly_safe", fin, a, b, detail, m -> KnifeModels.butterflyHandle(m, f, false));
                GpuMesh bite = part("butterfly_bite", fin, a, b, detail, m -> KnifeModels.butterflyHandle(m, f, true));
                if (!(blade.ready() & safe.ready() & bite.ready())) {
                    yield false;
                }
                // The hand holds the safe handle; blade and bite handle swing around their pins.
                Matrix4f swing = new Matrix4f(at).translate(-0.72f, 0.1f, 0).rotateZ((float) Math.toRadians(fold)).translate(0.72f, -0.1f, 0);
                batch.add(safe, new Matrix4f(at).translate(-0.72f, 0.1f, 0), -1);
                batch.add(blade, swing, -1);
                batch.add(bite, new Matrix4f(swing).translate(0.72f, 0.1f, 0).rotateZ((float) Math.toRadians(fold2)), -1);
                yield true;
            }
            case SWITCH -> {
                GpuMesh blade = part("switch_blade", fin, a, b, detail, m -> KnifeModels.switchBlade(m, f));
                GpuMesh handle = part("switch_handle", fin, a, b, detail, m -> KnifeModels.switchHandle(m, f));
                if (!(blade.ready() & handle.ready())) {
                    yield false;
                }
                batch.add(handle, at, -1);
                batch.add(blade, new Matrix4f(at).rotateZ((float) Math.toRadians(fold)), -1);
                yield true;
            }
            default -> {
                GpuMesh g = part(type.name(), fin, a, b, detail, builder(type, f));
                if (!g.ready()) {
                    yield false;
                }
                batch.add(g, at, -1);
                yield true;
            }
        };
    }

    /** The box around a knife seen from its side: x0, x1, y0, y1. */
    private static float[] box(Knives.Type type) {
        return switch (type) {
            case KARAMBIT -> new float[]{-1.6f, 4.6f, -10.1f, 9.9f};
            case BUTTERFLY -> new float[]{-1.5f, 1.5f, -10.7f, 12f};
            case BAYONET -> new float[]{-3.7f, 2.8f, -8.1f, 18.6f};
            case STILETTO -> new float[]{-2.6f, 2.6f, -8.3f, 17.2f};
            case FROST, SUN, VOID, THORN, FANG -> new float[]{-4.5f, 4.5f, -10f, 22.3f};
            case KATANA -> new float[]{-2.5f, 2.2f, -13.4f, 25.3f};
            case GREATSWORD -> new float[]{-7.1f, 7.1f, -13.5f, 31.9f};
            case SCYTHE -> new float[]{-25.8f, 9.2f, -30.6f, 34.2f};
            case KUKRI -> new float[]{-1.6f, 5.7f, -8.8f, 16.6f};
            case KUNAI -> new float[]{-2.1f, 2.1f, -11.6f, 15.9f};
            case SWITCH -> new float[]{-2f, 2f, -11.4f, 10.8f};
            case BOWIE -> new float[]{-2.4f, 3f, -7.9f, 15.4f};
            case TANTO -> new float[]{-1.5f, 2.3f, -8.3f, 15f};
        };
    }

    /** Draws a knife as a picture in the interface, tip to the upper right, filling a box of w by h around its centre. */
    public static void picture(DrawContext ctx, Knives.Type type, String finish, float cx, float cy, float w, float h, float turn) {
        float[] b = box(type);
        // Room it takes once leaned over by 52 degrees.
        double a = Math.toRadians(type == Knives.Type.SCYTHE ? 24 : 52);
        float bw = b[1] - b[0], bh = b[3] - b[2], sin = (float) Math.sin(a), cos = (float) Math.cos(a);
        float scale = Math.min(w / (bh * sin + bw * cos), h / (bh * cos + bw * sin));
        ModelBatch batch = new ModelBatch();
        Matrix4f at = new Matrix4f().rotateZ((float) -a).rotateY((float) Math.toRadians(-18 + turn)).translate(-(b[0] + b[1]) / 2, -(b[2] + b[3]) / 2, 0);
        if (add(batch, type, finish, Aqua.theme().accent(), Aqua.theme().accent2(), 1f, at, 0, 0)) {
            MeshView.batch(ctx, cx, cy, Math.max(w, h) / 2 + 2, scale, m -> m.scale(1f, -1f, -1f), batch);
        }
    }

    /** Adds the gloved hand (see {@link KnifeMotion#arm}); {@code open} is 0 for a fist. */
    public static void hand(ModelBatch batch, float open, int accent, Matrix4f glove, Matrix4f arm) {
        for (int i = 0; i <= GloveModel.STEPS; i++) {
            // All steps are built up front, so an opening hand never waits for one.
            int step = i;
            GpuMesh g = part("glove" + i, "", accent, 0, 1f, m -> GloveModel.hand(m, (float) step / GloveModel.STEPS, accent));
            if (i == Math.round(Math.max(0f, Math.min(1f, open)) * GloveModel.STEPS)) {
                batch.add(g, glove, -1);
            }
        }
        batch.add(part("arm", "", accent, 0, 1f, m -> GloveModel.arm(m, accent)), arm, -1);
    }

    private static GpuMesh part(String part, String finish, int c1, int c2, float detail, Consumer<Mesh> b) {
        return CACHE.get(new Look(part, finish, c1, c2), detail, b);
    }

    private static Consumer<Mesh> builder(Knives.Type type, Finish f) {
        return switch (type) {
            case KARAMBIT -> m -> KnifeModels.karambit(m, f);
            case BAYONET -> m -> KnifeModels.bayonet(m, f);
            case STILETTO -> m -> KnifeModels.stiletto(m, f);
            case FROST -> KnifeModels::frost;
            case SUN -> KnifeModels::sun;
            case VOID -> KnifeModels::voidrend;
            case THORN -> KnifeModels::thorn;
            case KATANA -> m -> KnifeModels.katana(m, f);
            case GREATSWORD -> m -> KnifeModels.greatsword(m, f);
            case SCYTHE -> m -> KnifeModels.scythe(m, f);
            case KUKRI -> m -> KnifeModels.kukri(m, f);
            case KUNAI -> m -> KnifeModels.kunai(m, f);
            case TANTO -> m -> KnifeModels.tanto(m, f);
            case BOWIE -> m -> KnifeModels.bowie(m, f);
            case FANG -> KnifeModels::fang;
            case BUTTERFLY, SWITCH -> throw new IllegalArgumentException(type.name());
        };
    }
}
