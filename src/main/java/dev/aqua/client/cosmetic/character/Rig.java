package dev.aqua.client.cosmetic.character;

import dev.aqua.client.cosmetic.GpuMesh;
import dev.aqua.client.cosmetic.Mesh;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A 3D figure: still pieces tied to the parts of the player model, plus joints of its own (tails, ears,
 * capes, eyes) that move by themselves. Everything is modelled in the space of its body part: pixels, y
 * down, front = -z. Part pivots: head (0,0,0), body (0,0,0), right arm (-5,2,0), left arm (5,2,0),
 * legs (+-1.9,12,0); the hand is at about y 9 of an arm.
 */
public final class Rig {
    public enum Bone { ROOT, BODY, HEAD, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG }

    /** Moves a joint: change {@code m}, whose origin is the joint. */
    public interface Motion {
        void apply(Matrix4f m, RigPose p);
    }

    public static final class Node {
        final Bone bone;
        final Node parent;
        final float x, y, z;
        final Motion motion;
        public final Consumer<Mesh> build;
        private GpuMesh near, far;
        private final Matrix4f at = new Matrix4f();

        private Node(Bone bone, Node parent, float x, float y, float z, Motion motion, Consumer<Mesh> build) {
            this.bone = bone;
            this.parent = parent;
            this.x = x;
            this.y = y;
            this.z = z;
            this.motion = motion;
            this.build = build;
        }

        /** The piece's model; {@code detailed} false for a simpler one to be seen from afar. */
        public GpuMesh mesh(boolean detailed) {
            if (detailed) {
                return near == null ? near = GpuMesh.of(build) : near;
            }
            return far == null ? far = GpuMesh.of(0.4f, build) : far;
        }
    }

    /** Receives every piece with its place. */
    public interface Out {
        void piece(Node node, Matrix4fc at);
    }

    private final List<Node> nodes = new ArrayList<>();
    private Motion whole = (m, p) -> {
    };

    /** A still piece on a body part. */
    public Node on(Bone bone, Consumer<Mesh> build) {
        return joint(bone, 0, 0, 0, null, build);
    }

    /** A moving piece on a body part; the joint is at x, y, z, the piece is still modelled in the part's space. */
    public Node joint(Bone bone, float x, float y, float z, Motion motion, Consumer<Mesh> build) {
        Node n = new Node(bone, null, x, y, z, motion, build);
        nodes.add(n);
        return n;
    }

    /** A moving piece hanging on another one. */
    public Node joint(Node parent, float x, float y, float z, Motion motion, Consumer<Mesh> build) {
        Node n = new Node(parent.bone, parent, x, y, z, motion, build);
        nodes.add(n);
        return n;
    }

    /** Moves the whole figure (floating, hopping). */
    public Rig whole(Motion m) {
        whole = m;
        return this;
    }

    /** The points of the head at rest (x, y, z, ...), for fitting hats: its fixed parts and those hung directly on it. */
    public float[] headPoints() {
        return dev.aqua.client.cosmetic.BakedMesh.of(m -> {
            for (Node n : nodes) {
                if (n.bone == Bone.HEAD && n.parent == null) {
                    n.build.accept(m);
                }
            }
        }).points();
    }

    public List<Node> nodes() {
        return nodes;
    }

    /**
     * Places every piece.
     *
     * @param bones where each {@link Bone} is, by ordinal; null leaves that part out
     */
    public void place(Matrix4fc[] bones, RigPose p, Out out) {
        Matrix4f all = new Matrix4f();
        whole.apply(all, p);
        for (Node n : nodes) {
            if (bones[n.bone.ordinal()] == null) {
                continue;
            }
            if (n.parent != null) {
                n.at.set(n.parent.at);
            } else {
                n.at.set(bones[Bone.ROOT.ordinal()] == null ? bones[n.bone.ordinal()] : lifted(all, bones, n.bone));
            }
            if (n.motion != null) {
                n.at.translate(n.x, n.y, n.z);
                n.motion.apply(n.at, p);
                n.at.translate(-n.x, -n.y, -n.z);
            }
            out.piece(n, n.at);
        }
    }

    /** The bone moved by the whole figure's own movement, which is given in pixels of the root. */
    private static Matrix4f lifted(Matrix4f all, Matrix4fc[] bones, Bone b) {
        Matrix4fc root = bones[Bone.ROOT.ordinal()];
        return new Matrix4f(root).mul(all).mul(new Matrix4f(root).invert()).mul(bones[b.ordinal()]);
    }

    /** Only one arm, for the first-person view. */
    public void placeArm(boolean right, RigPose p, Out out) {
        Matrix4fc[] b = new Matrix4fc[Bone.values().length];
        b[(right ? Bone.RIGHT_ARM : Bone.LEFT_ARM).ordinal()] = new Matrix4f();
        Motion w = whole;
        whole = (m, q) -> {
        };
        place(b, p, out);
        whole = w;
    }

    /** Whether all pieces can be drawn; starts building the missing ones. */
    public boolean ready(boolean detailed) {
        boolean ok = true;
        for (Node n : nodes) {
            ok &= n.mesh(detailed).ready();
        }
        return ok;
    }

    public int quads(boolean detailed) {
        int q = 0;
        for (Node n : nodes) {
            q += n.mesh(detailed).quads();
        }
        return q;
    }
}
