package dev.aqua.client.spatial;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A rectangle standing in the world, flat or bent like a curved monitor. It has its own coordinates,
 * "units": (0, 0) is the top left corner as seen from the front, x runs right and y down.
 * {@link #cast} turns a line of sight into units and {@link #at} turns units back into a place, so
 * what is drawn and what is clicked always agree.
 */
public final class Panel {
    /** Centre of the panel. */
    public Vec3d pos = Vec3d.ZERO;
    /** Size in units. */
    public float w = 640, h = 360;
    /** Blocks per unit. */
    public float unit = 0.0045f;
    /** Bend: 1 / radius in blocks (0 = flat). The edges come towards the viewer. */
    public float bend;

    /** To the viewer's right, up along the panel, and out of its front. */
    public final Vector3f right = new Vector3f(1, 0, 0);
    public final Vector3f up = new Vector3f(0, 1, 0);
    public final Vector3f normal = new Vector3f(0, 0, 1);
    private float yaw, pitch;

    /** Where a line hits the panel: units, and the distance along the line in blocks. */
    public record Hit(float x, float y, double distance, boolean front) {}

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    /**
     * Turns the panel. {@code yaw} and {@code pitch} are the look direction (Minecraft degrees) of
     * someone who sees it straight on.
     */
    public Panel turn(float yaw, float pitch) {
        this.yaw = MathHelper.wrapDegrees(yaw);
        this.pitch = MathHelper.clamp(pitch, -89f, 89f);
        double y = Math.toRadians(this.yaw), p = Math.toRadians(this.pitch);
        float cy = (float) Math.cos(y), sy = (float) Math.sin(y), cp = (float) Math.cos(p), sp = (float) Math.sin(p);
        // Look direction of the viewer is (-sin yaw cos pitch, -sin pitch, cos yaw cos pitch).
        normal.set(sy * cp, sp, -cy * cp);
        right.set(-cy, 0, -sy);
        up.set(normal).cross(right);
        return this;
    }

    /** Turns the panel to face a point (upright if {@code level}). */
    public Panel face(Vec3d eye, boolean level) {
        double dx = pos.x - eye.x, dy = pos.y - eye.y, dz = pos.z - eye.z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        float yw = flat < 1e-4 ? yaw : (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pt = (float) Math.toDegrees(-Math.atan2(dy, flat));
        return turn(yw, level ? 0 : pt);
    }

    public float width() {
        return w * unit;
    }

    public float height() {
        return h * unit;
    }

    public Panel copy() {
        Panel p = new Panel();
        p.set(this);
        return p;
    }

    public void set(Panel o) {
        pos = o.pos;
        w = o.w;
        h = o.h;
        unit = o.unit;
        bend = o.bend;
        turn(o.yaw, o.pitch);
    }

    /** The place of a point given in units, {@code lift} blocks in front of the surface, relative to {@code origin}. */
    public Vector3f at(float x, float y, float lift, Vec3d origin, Vector3f out) {
        float cx = (x - w / 2f) * unit, cy = (h / 2f - y) * unit;
        float r = cx, n = lift;
        if (bend > 1e-4f) {
            float radius = 1f / bend, a = cx * bend;
            float in = radius - lift;
            r = (float) Math.sin(a) * in;
            n = radius - (float) Math.cos(a) * in;
        }
        return out.set((float) (pos.x - origin.x) + right.x * r + up.x * cy + normal.x * n,
                (float) (pos.y - origin.y) + right.y * r + up.y * cy + normal.y * n,
                (float) (pos.z - origin.z) + right.z * r + up.z * cy + normal.z * n);
    }

    public Vec3d world(float x, float y, float lift) {
        Vector3f v = at(x, y, lift, pos, new Vector3f());
        return pos.add(v.x, v.y, v.z);
    }

    /** True if {@code eye} sees the front. */
    public boolean frontFrom(Vec3d eye) {
        double d = (eye.x - pos.x) * normal.x + (eye.y - pos.y) * normal.y + (eye.z - pos.z) * normal.z;
        if (bend > 1e-4f) {
            // Seen from inside the bend, even from beside its edges.
            float a = Math.min(1.5f, w / 2f * unit * bend);
            return d > 0 || d > -1e-3 && a > 1;
        }
        return d > 0;
    }

    /** Where a line of sight meets the (endless) surface, or null. Units outside 0..w, 0..h are beside the panel. */
    @Nullable
    public Hit cast(Vec3d from, Vec3d dir) {
        double ox = from.x - pos.x, oy = from.y - pos.y, oz = from.z - pos.z;
        double or = ox * right.x + oy * right.y + oz * right.z, ou = ox * up.x + oy * up.y + oz * up.z,
                on = ox * normal.x + oy * normal.y + oz * normal.z;
        double dr = dir.x * right.x + dir.y * right.y + dir.z * right.z, du = dir.x * up.x + dir.y * up.y + dir.z * up.z,
                dn = dir.x * normal.x + dir.y * normal.y + dir.z * normal.z;
        if (bend <= 1e-4f) {
            if (Math.abs(dn) < 1e-6) {
                return null;
            }
            double t = -on / dn;
            return t <= 0 ? null : hit(or + dr * t, ou + du * t, t, dn < 0);
        }
        double radius = 1 / bend;
        double oc = on - radius;
        double a = dr * dr + dn * dn, b = or * dr + oc * dn, c = or * or + oc * oc - radius * radius;
        double disc = b * b - a * c;
        if (a < 1e-9 || disc < 0) {
            return null;
        }
        double s = Math.sqrt(disc);
        // The nearest crossing that is on the half of the cylinder the panel is part of.
        for (double t : new double[]{(-b - s) / a, (-b + s) / a}) {
            if (t <= 0) {
                continue;
            }
            double r = or + dr * t, n = oc + dn * t;
            double angle = Math.atan2(r, -n);
            if (Math.abs(angle) > Math.PI * 0.6) {
                continue;
            }
            // Front = hit from the inside of the cylinder.
            boolean front = r * dr + n * dn > 0;
            return hit(angle * radius, ou + du * t, t, front);
        }
        return null;
    }

    private Hit hit(double cx, double cy, double t, boolean front) {
        return new Hit((float) (cx / unit) + w / 2f, h / 2f - (float) (cy / unit), t, front);
    }

    /** Receives one corner of a quad: camera-relative position and panel units. */
    interface Corner {
        void put(VertexConsumer vc, Matrix4f m, Vector3f p, float x, float y);
    }

    private static final Vector3f V = new Vector3f();

    /** Emits a rectangle of the panel (units) as quads, split along the bend. */
    void emit(VertexConsumer vc, Matrix4f m, Vec3d cam, float x0, float y0, float x1, float y1, float lift, Corner corner) {
        int n = 1;
        if (bend > 1e-4f) {
            n = Math.max(1, Math.min(32, (int) Math.ceil((x1 - x0) * unit * bend / 0.06f)));
        }
        for (int i = 0; i < n; i++) {
            float a = x0 + (x1 - x0) * i / n, b = x0 + (x1 - x0) * (i + 1) / n;
            corner.put(vc, m, at(a, y0, lift, cam, V), a, y0);
            corner.put(vc, m, at(a, y1, lift, cam, V), a, y1);
            corner.put(vc, m, at(b, y1, lift, cam, V), b, y1);
            corner.put(vc, m, at(b, y0, lift, cam, V), b, y0);
        }
    }
}
