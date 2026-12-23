package dev.aqua.client.cosmetic.character;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.ModelViewer;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Characters in a few poses for the model viewer. */
public final class RigScene {
    private static final Map<Rig.Node, BakedMesh> BAKED = new IdentityHashMap<>();
    private static final Map<String, Rig> RIGS = new java.util.HashMap<>();

    private static Matrix4f bone(float x, float y, float z, float pitch, float yaw, float roll) {
        return new Matrix4f().translate(x, y, z).rotateZ((float) Math.toRadians(roll)).rotateY((float) Math.toRadians(yaw)).rotateX((float) Math.toRadians(pitch));
    }

    public static ModelViewer.Shot shot(String id, float yaw, String pose) {
        Rig rig = RIGS.computeIfAbsent(id, k -> Characters.make(Characters.valueOf(k)));
        RigPose p = RigPose.rest(0.4f);
        p.blink = pose.equals("blink") ? 1f : 0f;
        float arm = 0, leg = 0;
        if (pose.equals("walk")) {
            arm = 38;
            leg = 42;
            p.walk = 2.36f;
            p.stride = 1;
            p.dragBack = 0.9f;
        }
        Matrix4fc[] b = {new Matrix4f(), bone(0, 0, 0, 0, 0, 0), bone(0, 0, 0, pose.equals("walk") ? 5 : 0, pose.equals("walk") ? 18 : 0, 0), bone(-5, 2, 0, pose.equals("hold") ? -20 : arm, 0, 5), bone(5, 2, 0, -arm, 0, -5),
                bone(-1.9f, 12, 0, pose.equals("sit") ? -80 : -leg, pose.equals("sit") ? 18 : 0, 0), bone(1.9f, 12, 0, pose.equals("sit") ? -80 : leg, pose.equals("sit") ? -18 : 0, 0)};
        if (pose.equals("sit")) {
            p.sit = 1;
        }
        List<ModelViewer.Part> l = new ArrayList<>();
        rig.place(b, p, (n, at) -> l.add(new ModelViewer.Part(BAKED.computeIfAbsent(n, k -> BakedMesh.of(k.build)), new Matrix4f(at), -1)));
        int quads = 0;
        for (ModelViewer.Part q : l) {
            quads += q.mesh().quads();
        }
        return new ModelViewer.Shot(id + " " + quads + " / " + l.size(), l, 180 + yaw, 8, 0, 1f, true, null);
    }
}
