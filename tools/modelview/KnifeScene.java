package dev.aqua.client.cosmetic;

import dev.aqua.client.cosmetic.knife.KnifeMotion;
import dev.aqua.client.cosmetic.model.Finish;
import dev.aqua.client.cosmetic.model.GloveModel;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One moment of a knife animation, seen like in the game. */
final class KnifeScene {
    private static final Map<Integer, BakedMesh> HANDS = new HashMap<>();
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
        int step = Math.round(Math.max(0, Math.min(1, p[KnifeMotion.OPEN])) * GloveModel.STEPS);
        Matrix4f glove = new Matrix4f(), arm = new Matrix4f();
        KnifeMotion.arm(h, p, hand, glove, arm);
        l.add(new ModelViewer.Part(HANDS.computeIfAbsent(step, s -> BakedMesh.of(m -> GloveModel.hand(m, (float) s / GloveModel.STEPS, 0xFF3D8BFF))), glove, -1));
        l.add(new ModelViewer.Part(HANDS.computeIfAbsent(-1, s -> BakedMesh.of(m -> GloveModel.arm(m, 0xFF3D8BFF))), arm, -1));
        return l;
    }
}
