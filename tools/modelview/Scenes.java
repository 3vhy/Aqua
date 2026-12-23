package dev.aqua.client.cosmetic;

import dev.aqua.client.cosmetic.knife.KnifeMotion;
import dev.aqua.client.cosmetic.model.Finish;
import dev.aqua.client.cosmetic.model.KnifeModels;
import dev.aqua.client.cosmetic.model.WeaponModels;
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
        return knife(id, finish(fin));
    }

    static List<ModelViewer.Part> knife(String id, Finish f) {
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

    static ModelViewer.Shot weapon(String style, String tier, String kind, float pull) {
        WeaponModels.Style st = WeaponModels.Style.valueOf(style);
        WeaponModels.Kind k = WeaponModels.Kind.valueOf(kind);
        WeaponModels.Tier t = k == WeaponModels.Kind.MACE ? WeaponModels.Tier.CORE : k == WeaponModels.Kind.TRIDENT ? WeaponModels.Tier.PRISMARINE : WeaponModels.Tier.valueOf(tier);
        List<ModelViewer.Part> l = new ArrayList<>();
        l.add(part(m -> WeaponModels.build(m, k, st, t)));
        boolean bow = k == WeaponModels.Kind.BOW;
        if (bow || k == WeaponModels.Kind.CROSSBOW) {
            BakedMesh limb = BakedMesh.of(m -> {
                if (bow) {
                    WeaponModels.bowLimb(m, st, t, pull);
                } else {
                    WeaponModels.crossbowLimb(m, st, t, pull);
                }
            });
            l.add(new ModelViewer.Part(limb, new Matrix4f(), -1));
            l.add(new ModelViewer.Part(limb, new Matrix4f().scale(1, -1, 1), -1));
            float[] n = bow ? WeaponModels.bowNock(st, pull) : WeaponModels.crossbowNock(pull);
            float sx = bow ? n[0] - 6.2f * pull : n[0] - (n[0] + 5.6f) * pull;
            BakedMesh str = BakedMesh.of(m -> WeaponModels.string(m, st, t));
            float z = bow ? 0 : 1.15f * pull;
            for (int s = -1; s <= 1; s += 2) {
                org.joml.Vector3f d = new org.joml.Vector3f(sx - n[0], -s * n[1], z);
                l.add(new ModelViewer.Part(str, new Matrix4f().translate(n[0], s * n[1], 0).rotate(new org.joml.Quaternionf().rotationTo(new org.joml.Vector3f(0, 1, 0), new org.joml.Vector3f(d).normalize())).scale(1, d.length(), 1), -1));
            }
            if (pull > 0) {
                l.add(new ModelViewer.Part(BakedMesh.of(m -> WeaponModels.arrow(m, st, t)), new Matrix4f().translate(sx, 0, bow ? 0 : 1.3f), -1));
            }
        }
        boolean front = k == WeaponModels.Kind.SHIELD, sp = bow || k == WeaponModels.Kind.CROSSBOW;
        return shot(style + " " + t + " " + kind, l, front ? -28 : sp ? 25 : 28, front ? 8 : sp && !bow ? 35 : 12, front ? 0 : sp ? 45 : -45);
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
            case "hand" -> {
                for (float o : new float[]{0, 0.5f, 1}) {
                    for (float y : new float[]{-25, 60, 150}) {
                        out.add(shot("open " + o, List.of(part(m -> dev.aqua.client.cosmetic.model.GloveModel.hand(m, o, 0xFF3D8BFF))), y, 10, 0));
                    }
                }
            }
            case "clip" -> { // clip:KNIFE,..:draw|a|b|stab|inspect|hold:frames[:finish]
                int n = Integer.parseInt(a[3]);
                for (String id : a[1].isEmpty() ? KNIVES : a[1].split(",")) {
                    KnifeMotion.Hold h = KnifeMotion.of(id);
                    KnifeMotion.Clip c = switch (a[2]) {
                        case "draw" -> h.draw();
                        case "a" -> h.slashA();
                        case "b" -> h.slashB();
                        case "stab" -> h.stab();
                        default -> h.inspect();
                    };
                    for (int i = 0; i < n; i++) {
                        float[] p = new float[KnifeMotion.CHANNELS];
                        if (!a[2].equals("hold")) {
                            c.at((i + 0.5f) / n, p);
                        }
                        out.add(new ModelViewer.Shot(id + " " + a[2] + " " + i, KnifeScene.parts(id, finish(a.length > 4 ? a[4] : "FADE"), h, p), 0, 0, 0, 0, false, null));
                    }
                }
            }
            case "finishes" -> {
                for (String f : FINISHES) {
                    out.add(shot(f, knife(a.length > 1 ? a[1] : "KARAMBIT", f), 25, 8, -40));
                }
            }
            case "char" -> { // char:ID,..:yaw,yaw:pose
                for (String id : a.length > 1 && !a[1].isEmpty() ? a[1].split(",") : new String[]{"DROPLET", "ROBO", "PENGUIN", "SEA_DRAGON", "GHOST", "KNIGHT", "SHARK", "SNOWMAN", "BLOB", "ASTRAL", "SAKURA", "SHADE"}) {
                    for (String y : a.length > 2 && !a[2].isEmpty() ? a[2].split(",") : new String[]{"25", "205"}) {
                        out.add(dev.aqua.client.cosmetic.character.RigScene.shot(id, Float.parseFloat(y), a.length > 3 ? a[3] : "stand"));
                    }
                }
            }
            case "weapon" -> { // weapon:STYLE,..:TIER,..:KIND,..
                for (String st : a.length > 1 && !a[1].isEmpty() ? a[1].split(",") : new String[]{"CLASSIC", "KATANA", "ROYAL", "NEON", "CRYSTAL", "RUNIC"}) {
                    for (String ti : a.length > 2 && !a[2].isEmpty() ? a[2].split(",") : new String[]{"IRON"}) {
                        for (String ki : a.length > 3 ? a[3].split(",") : new String[]{"SWORD", "AXE", "PICKAXE", "SHOVEL", "HOE", "MACE", "SPEAR", "TRIDENT", "BOW", "CROSSBOW", "SHIELD"}) {
                            out.add(weapon(st, ti, ki, a.length > 4 ? Float.parseFloat(a[4]) : 0f));
                        }
                    }
                }
            }
            default -> throw new IllegalArgumentException(name);
        }
        return out;
    }
}
