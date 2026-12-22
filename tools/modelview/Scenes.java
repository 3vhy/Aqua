package dev.aqua.client.cosmetic;

import dev.aqua.client.cosmetic.model.Finish;
import dev.aqua.client.cosmetic.model.KnifeModels;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** What the model viewer can show. */
final class Scenes {
    static final String[] KNIVES = {"KARAMBIT", "BUTTERFLY", "BAYONET", "STILETTO", "FROST", "SUN", "VOID", "THORN", "KATANA", "GREATSWORD", "SCYTHE",
            "KUKRI", "KUNAI", "TANTO", "SWITCH", "BOWIE", "FANG"};
    static final String[] FINISHES = {"EMERALD", "CRIMSON", "SILVER", "URBAN", "NIGHT", "FADE", "GOLD", "THEME", "FOLDED", "MARBLE", "WIDOW", "AURORA", "TEMPERED", "CARBON",
            "PEARL", "MAGMA", "GALAXY"};

    static ModelViewer.Part part(Consumer<Mesh> b) {
        return new ModelViewer.Part(BakedMesh.of(b), new Matrix4f(), -1);
    }

    static ModelViewer.Shot shot(String label, List<ModelViewer.Part> p, float yaw, float pitch, float roll) {
        return new ModelViewer.Shot(label, p, yaw, pitch, roll, 1f, false, null);
    }

    static Finish finish(String f) {
        return Finish.of(f, 0xFF3D8BFF, 0xFF7CE0FF);
    }

    static List<ModelViewer.Part> knife(String id, String fin) {
        Finish f = finish(fin);
        List<ModelViewer.Part> l = new ArrayList<>();
        switch (id) {
            case "KARAMBIT" -> l.add(part(m -> KnifeModels.karambit(m, f)));
            case "BUTTERFLY" -> {
                l.add(part(m -> KnifeModels.butterflyBlade(m, f)));
                l.add(new ModelViewer.Part(BakedMesh.of(m -> KnifeModels.butterflyHandle(m, f, true)), new Matrix4f().translate(-0.72f, 0.1f, 0), -1));
                l.add(new ModelViewer.Part(BakedMesh.of(m -> KnifeModels.butterflyHandle(m, f, false)), new Matrix4f().translate(0.72f, 0.1f, 0), -1));
            }
            case "BAYONET" -> l.add(part(m -> KnifeModels.bayonet(m, f)));
            case "STILETTO" -> l.add(part(m -> KnifeModels.stiletto(m, f)));
            case "FROST" -> l.add(part(KnifeModels::frost));
            case "SUN" -> l.add(part(KnifeModels::sun));
            case "VOID" -> l.add(part(KnifeModels::voidrend));
            case "THORN" -> l.add(part(KnifeModels::thorn));
            case "KATANA" -> l.add(part(m -> KnifeModels.katana(m, f)));
            case "GREATSWORD" -> l.add(part(m -> KnifeModels.greatsword(m, f)));
            case "SCYTHE" -> l.add(part(m -> KnifeModels.scythe(m, f)));
            case "KUKRI" -> l.add(part(m -> KnifeModels.kukri(m, f)));
            case "KUNAI" -> l.add(part(m -> KnifeModels.kunai(m, f)));
            case "TANTO" -> l.add(part(m -> KnifeModels.tanto(m, f)));
            case "SWITCH" -> {
                l.add(part(m -> KnifeModels.switchBlade(m, f)));
                l.add(part(m -> KnifeModels.switchHandle(m, f)));
            }
            case "BOWIE" -> l.add(part(m -> KnifeModels.bowie(m, f)));
            case "FANG" -> l.add(part(KnifeModels::fang));
        }
        return l;
    }

    static List<ModelViewer.Shot> get(String name) {
        List<ModelViewer.Shot> out = new ArrayList<>();
        String[] a = name.split(":");
        switch (a[0]) {
            case "knives" -> {
                String[] ids = a.length > 1 && !a[1].isEmpty() ? a[1].split(",") : KNIVES;
                String fin = a.length > 2 ? a[2] : "SILVER";
                for (String id : ids) {
                    List<ModelViewer.Part> k = knife(id, fin);
                    out.add(shot(id, k, 0, 0, -45));
                    out.add(shot(id + " 3/4", k, 48, 18, -30));
                }
            }
            case "finishes" -> {
                for (String f : FINISHES) {
                    out.add(shot(f, knife(a.length > 1 ? a[1] : "KARAMBIT", f), 25, 8, -40));
                }
            }
            default -> throw new IllegalArgumentException(name);
        }
        return out;
    }
}
