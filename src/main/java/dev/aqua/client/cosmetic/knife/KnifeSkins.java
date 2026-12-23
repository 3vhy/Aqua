package dev.aqua.client.cosmetic.knife;

import dev.aqua.client.cosmetic.GpuMesh;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.ModelBatch;
import dev.aqua.client.cosmetic.ModelCache;
import dev.aqua.client.cosmetic.model.Finish;
import dev.aqua.client.cosmetic.model.KnifeModels;
import dev.aqua.client.module.cosmetic.Knives;
import org.joml.Matrix4f;

import java.util.function.Consumer;

/** Puts the parts of a knife together: still pieces, and the moving ones of folding knives. */
public final class KnifeSkins {
    private static final ModelCache CACHE = new ModelCache(48);

    private record Look(String part, String finish, int c1, int c2) {}

    private KnifeSkins() {}

    /**
     * Adds a knife to a batch.
     *
     * @param pose how the moving parts stand, see {@link KnifeMotion}
     * @return false while a part is still being built (draw the normal item meanwhile)
     */
    public static boolean add(ModelBatch batch, Knives.Type type, String finish, int c1, int c2, float detail, float[] pose) {
        boolean theme = finish.equals("THEME");
        Finish f = Finish.of(finish, c1, c2);
        String fin = type.sword ? "" : finish;
        int a = theme && !type.sword ? c1 : 0, b = theme && !type.sword ? c2 : 0;
        Matrix4f id = new Matrix4f();
        return switch (type) {
            case BUTTERFLY -> {
                GpuMesh blade = part("butterfly_blade", fin, a, b, detail, m -> KnifeModels.butterflyBlade(m, f));
                GpuMesh safe = part("butterfly_safe", fin, a, b, detail, m -> KnifeModels.butterflyHandle(m, f, false));
                GpuMesh bite = part("butterfly_bite", fin, a, b, detail, m -> KnifeModels.butterflyHandle(m, f, true));
                if (!(blade.ready() & safe.ready() & bite.ready())) {
                    yield false;
                }
                // The hand holds the safe handle; blade and bite handle swing around their pins.
                Matrix4f swing = new Matrix4f().translate(-0.72f, 0.1f, 0).rotateZ((float) Math.toRadians(pose[0])).translate(0.72f, -0.1f, 0);
                batch.add(safe, new Matrix4f().translate(-0.72f, 0.1f, 0), -1);
                batch.add(blade, swing, -1);
                batch.add(bite, new Matrix4f(swing).translate(0.72f, 0.1f, 0).rotateZ((float) Math.toRadians(pose[1])), -1);
                yield true;
            }
            case SWITCH -> {
                GpuMesh blade = part("switch_blade", fin, a, b, detail, m -> KnifeModels.switchBlade(m, f));
                GpuMesh handle = part("switch_handle", fin, a, b, detail, m -> KnifeModels.switchHandle(m, f));
                if (!(blade.ready() & handle.ready())) {
                    yield false;
                }
                batch.add(handle, id, -1);
                batch.add(blade, new Matrix4f().rotateZ((float) Math.toRadians(pose[0])), -1);
                yield true;
            }
            default -> {
                GpuMesh g = part(type.name(), fin, a, b, detail, builder(type, f));
                if (!g.ready()) {
                    yield false;
                }
                batch.add(g, id, -1);
                yield true;
            }
        };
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
