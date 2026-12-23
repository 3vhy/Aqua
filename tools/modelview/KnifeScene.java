package dev.aqua.client.cosmetic;

import dev.aqua.client.cosmetic.knife.KnifeMotion;
import dev.aqua.client.cosmetic.model.Finish;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One moment of a knife animation, seen like in the game. */
final class KnifeScene {
    /** Stands in for the player's arm: skin at the hand's end, a sleeve, and red where the shoulder would show. */
    private static final BakedMesh ARM = BakedMesh.of(m -> {
        m.box(-3, 6, -2, 1, 10, 2, 0xFFC68E6B);
        m.box(-3.02f, -1.9f, -2.02f, 1.02f, 6, 2.02f, 0xFF3FA3A0);
        m.box(-3, -2, -2, 1, -1.9f, 2, 0xFFFF0000);
    });
    private static final Map<String, List<ModelViewer.Part>> KNIVES = new HashMap<>();

    static List<ModelViewer.Part> parts(String id, Finish f, KnifeMotion.Hold h, float[] p) {
        Matrix4f hand = new Matrix4f(), knife = new Matrix4f();
        KnifeMotion.place(h, p, 1f, hand, knife);
        List<ModelViewer.Part> l = new ArrayList<>(), k = KNIVES.computeIfAbsent(id, i -> Scenes.knife(i, f));
        if (id.equals("BUTTERFLY")) {
            Matrix4f swing = new Matrix4f(knife).translate(-0.72f, 0.1f, 0).rotateZ((float) Math.toRadians(p[KnifeMotion.FOLD])).translate(0.72f, -0.1f, 0);
            l.add(new ModelViewer.Part(k.get(1).mesh(), new Matrix4f(knife).translate(-0.72f, 0.1f, 0), -1));
            l.add(new ModelViewer.Part(k.get(0).mesh(), swing, -1));
            l.add(new ModelViewer.Part(k.get(2).mesh(), new Matrix4f(swing).translate(0.72f, 0.1f, 0).rotateZ((float) Math.toRadians(p[KnifeMotion.FOLD2])), -1));
        } else if (id.equals("SWITCH")) {
            l.add(new ModelViewer.Part(k.get(1).mesh(), knife, -1));
            l.add(new ModelViewer.Part(k.get(0).mesh(), new Matrix4f(knife).rotateZ((float) Math.toRadians(p[KnifeMotion.FOLD])), -1));
        } else {
            l.add(new ModelViewer.Part(k.get(0).mesh(), knife, -1));
        }
        Matrix4f arm = new Matrix4f();
        KnifeMotion.arm(h, p, hand, false, arm);
        l.add(new ModelViewer.Part(ARM, arm.scale(1f / 16f), -1));
        return l;
    }
}
