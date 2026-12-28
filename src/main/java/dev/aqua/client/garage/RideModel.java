package dev.aqua.client.garage;

import dev.aqua.client.cosmetic.GpuMesh;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** The pieces of one ride and where its moving parts, seat, lamps and mirrors are. x = the driver's left, y up, z forward. */
final class RideModel {
    record Wheel(float x, float r, float z, boolean steers, boolean mirrored, GpuMesh mesh, @Nullable GpuMesh still) {}

    /** A door: its pieces, the edge it turns around, and which way. */
    record Door(int side, GpuMesh paint, GpuMesh trim, GpuMesh glass, Vector3f hinge, boolean up) {}

    final List<Wheel> wheels = new ArrayList<>();
    final List<Door> doors = new ArrayList<>();
    /** Four corners each, seen by the driver: top left, top right, bottom right, bottom left. */
    final List<Vector3f[]> mirrors = new ArrayList<>();
    /** The door a mirror hangs on, or -1. */
    final List<Integer> mirrorDoor = new ArrayList<>();
    final List<Vector3f> lamps = new ArrayList<>(), tails = new ArrayList<>();
    GpuMesh paint, trim, glass, steer, steerPaint, crank;
    Vector3f[] screen, dials;
    boolean screenSteers;
    Vector3f hip, eye, pivot = new Vector3f(), axis = new Vector3f(0, 1, 0), crankAt = new Vector3f();
    /** Middle of each hand at rest, in the frame of the steering part, and of each foot. */
    Vector3f gripLeft, gripRight, footLeft, footRight;
    float wheelTilt, lampSize = 0.35f, length, half, height, front, rear;
    boolean car;

    static RideModel car(CarSpec s) {
        RideModel r = new RideModel();
        CarBuilder b = new CarBuilder(s);
        r.car = true;
        r.paint = GpuMesh.of(b::paint);
        r.trim = GpuMesh.of(b::trim);
        r.glass = GpuMesh.of(b::glass);
        r.steer = GpuMesh.of(m -> CarBuilder.steering(m, s));
        for (int sign : new int[]{1, -1}) {
            Vector3f hinge = new Vector3f();
            b.side(s.doorFront, 0.6f, sign, hinge);
            r.doors.add(new Door(sign, GpuMesh.of(m -> b.doorPaint(m, sign)), GpuMesh.of(m -> b.doorTrim(m, sign)), GpuMesh.of(m -> b.doorGlass(m, sign)), hinge, s.scissor));
            r.mirrors.add(b.mirrorGlass(sign));
            r.mirrorDoor.add(sign > 0 ? 0 : 1);
        }
        Vector3f g = b.innerMirror();
        r.mirrors.add(rect(g.x, g.y, g.z - 0.001f, 0.126f, 0.029f));
        r.mirrorDoor.add(-1);
        for (int f = 0; f < 2; f++) {
            boolean front = f == 0;
            GpuMesh wheel = GpuMesh.of(m -> CarBuilder.wheel(m, s, front)), still = GpuMesh.of(m -> CarBuilder.caliper(m, s, front));
            for (int sign : new int[]{1, -1}) {
                r.wheels.add(new Wheel(sign * b.track(front), front ? s.wheelFront : s.wheelRear, front ? s.axleFront : s.axleRear, front, sign < 0, wheel, still));
            }
        }
        r.hip = new Vector3f(s.seat[0], s.seat[1] + 0.02f, s.seat[2]);
        r.eye = new Vector3f(s.seat[0], s.seat[1] + 0.92f, s.seat[2] - 0.07f);
        r.pivot = new Vector3f(s.wheel[0], s.wheel[1], s.wheel[2]);
        r.wheelTilt = 0.36f;
        float grip = "duchess".equals(s.face) ? 0.200f : 0.176f;
        r.gripLeft = new Vector3f(grip * 0.94f, grip * 0.30f, -0.01f);
        r.gripRight = new Vector3f(-grip * 0.94f, grip * 0.30f, -0.01f);
        r.footLeft = new Vector3f(s.wheel[0] + 0.12f, s.floor + 0.16f, s.wheel[2] + 0.24f);
        r.footRight = new Vector3f(s.wheel[0] - 0.12f, s.floor + 0.16f, s.wheel[2] + 0.26f);
        float[] d = b.screenAt();
        r.screen = rect(d[0], d[1], d[2] - 0.001f, d[3], d[4]);
        r.dials = rect(s.wheel[0], s.cowl[1] - 0.022f, s.wheel[2] + 0.128f, 0.135f, 0.046f);
        Vector3f o = new Vector3f();
        for (int sign : new int[]{1, -1}) {
            r.lamps.add(lamp(b, s, sign));
            b.end(sign * 0.66f, 0.68f, false, o);
            r.tails.add(new Vector3f(o.x, o.y, o.z - 0.05f));
        }
        r.length = s.length;
        r.half = s.half;
        r.height = s.header[1] + 0.12f;
        r.front = s.axleFront;
        r.rear = s.axleRear;
        return r;
    }

    private static Vector3f lamp(CarBuilder b, CarSpec s, int sign) {
        Vector3f o = new Vector3f();
        switch (s.face) {
            case "lagoon" -> b.top(2.02f, sign * 0.71f, o);
            case "riptide" -> b.top(2.30f, sign * 0.72f, o);
            case "duchess" -> o.set(sign * 0.60f, 1.10f, 2.56f);
            case "breaker" -> b.end(sign * 0.57f, 0.66f, true, o);
            case "summit" -> b.end(sign * 0.70f, 0.72f, true, o);
            default -> b.end(sign * 0.66f, 0.80f, true, o);
        }
        return new Vector3f(o.x, o.y + 0.02f, o.z + 0.07f);
    }

    /** An upright rectangle that faces the driver. */
    private static Vector3f[] rect(float x, float y, float z, float w, float h) {
        return new Vector3f[]{new Vector3f(x + w, y + h, z), new Vector3f(x - w, y + h, z), new Vector3f(x - w, y - h, z), new Vector3f(x + w, y - h, z)};
    }

    private static Vector3f[] slope(float w, float y0, float z0, float y1, float z1) {
        return new Vector3f[]{new Vector3f(w, y1, z1), new Vector3f(-w, y1, z1), new Vector3f(-w, y0, z0), new Vector3f(w, y0, z0)};
    }

    static RideModel cycle(Ride.Kind kind) {
        RideModel r = new RideModel();
        switch (kind) {
            case BIKE -> {
                r.paint = GpuMesh.of(CycleBuilder::bikePaint);
                r.trim = GpuMesh.of(CycleBuilder::bikeTrim);
                r.glass = GpuMesh.of(CycleBuilder::bikeGlass);
                r.steer = GpuMesh.of(m -> CycleBuilder.bikeFork(m, false));
                r.steerPaint = GpuMesh.of(m -> CycleBuilder.bikeFork(m, true));
                r.wheels.add(new Wheel(0, 0.36f, 0.88f, true, false, GpuMesh.of(m -> CycleBuilder.bikeWheel(m, true)), null));
                r.wheels.add(new Wheel(0, 0.36f, -0.82f, false, false, GpuMesh.of(m -> CycleBuilder.bikeWheel(m, false)), null));
                r.pivot.set(0, 1.0f, 0.51f);
                r.axis.set(0, 0.86f, -0.50f).normalize();
                r.hip = new Vector3f(0, 0.95f, -0.30f);
                r.eye = new Vector3f(0, 1.47f, -0.24f);
                r.gripLeft = new Vector3f(0.31f, 0.992f, 0.43f);
                r.gripRight = new Vector3f(-0.31f, 0.992f, 0.43f);
                r.footLeft = new Vector3f(0.22f, 0.54f, -0.30f);
                r.footRight = new Vector3f(-0.22f, 0.54f, -0.30f);
                r.screen = slope(0.082f, 1.050f, 0.470f, 1.118f, 0.520f);
                for (int sign : new int[]{1, -1}) {
                    r.mirrors.add(rect(sign * 0.35f, 1.235f, 0.655f, 0.074f, 0.041f));
                    r.mirrorDoor.add(-1);
                    r.lamps.add(new Vector3f(sign * 0.09f, 1.0f, 0.97f));
                }
                r.tails.add(new Vector3f(0, 1.10f, -1.06f));
                r.length = 2.2f;
                r.half = 0.38f;
                r.height = 1.3f;
                r.front = 0.88f;
                r.rear = -0.82f;
                r.lampSize = 0.22f;
            }
            case QUAD -> {
                r.paint = GpuMesh.of(CycleBuilder::quadPaint);
                r.trim = GpuMesh.of(CycleBuilder::quadTrim);
                r.steer = GpuMesh.of(CycleBuilder::quadBars);
                GpuMesh wheel = GpuMesh.of(CycleBuilder::quadWheel);
                for (int z = 1; z >= -1; z -= 2) {
                    for (int sign : new int[]{1, -1}) {
                        r.wheels.add(new Wheel(sign * 0.50f, 0.36f, z * 0.70f, z > 0, sign < 0, wheel, null));
                    }
                }
                r.pivot.set(0, 1.0f, 0.42f);
                r.axis.set(0, 0.95f, -0.31f).normalize();
                r.hip = new Vector3f(0, 0.98f, -0.30f);
                r.eye = new Vector3f(0, 1.68f, -0.46f);
                r.gripLeft = new Vector3f(0.36f, 1.232f, 0.245f);
                r.gripRight = new Vector3f(-0.36f, 1.232f, 0.245f);
                r.footLeft = new Vector3f(0.34f, 0.48f, 0.16f);
                r.footRight = new Vector3f(-0.34f, 0.48f, 0.16f);
                r.screen = slope(0.095f, 1.204f, 0.335f, 1.232f, 0.425f);
                r.screenSteers = true;
                for (int sign : new int[]{1, -1}) {
                    r.lamps.add(new Vector3f(sign * 0.24f, 0.86f, 0.98f));
                    r.tails.add(new Vector3f(sign * 0.13f, 0.87f, -1.12f));
                }
                r.length = 2.4f;
                r.half = 0.66f;
                r.height = 1.25f;
                r.front = 0.70f;
                r.rear = -0.70f;
                r.lampSize = 0.25f;
            }
            default -> {
                r.paint = GpuMesh.of(CycleBuilder::cyclePaint);
                r.trim = GpuMesh.of(CycleBuilder::cycleTrim);
                r.steer = GpuMesh.of(m -> CycleBuilder.cycleFork(m, false));
                r.steerPaint = GpuMesh.of(m -> CycleBuilder.cycleFork(m, true));
                r.crank = GpuMesh.of(CycleBuilder::crank);
                r.crankAt.set(0, 0.38f, -0.04f);
                GpuMesh wheel = GpuMesh.of(CycleBuilder::cycleWheel);
                r.wheels.add(new Wheel(0, 0.40f, 0.62f, true, false, wheel, null));
                r.wheels.add(new Wheel(0, 0.40f, -0.62f, false, false, wheel, null));
                r.pivot.set(0, 0.90f, 0.43f);
                r.axis.set(0, 0.95f, -0.28f).normalize();
                r.hip = new Vector3f(0, 1.09f, -0.24f);
                r.eye = new Vector3f(0, 1.62f, -0.58f);
                r.gripLeft = new Vector3f(0.28f, 1.15f, 0.12f);
                r.gripRight = new Vector3f(-0.28f, 1.15f, 0.12f);
                r.footLeft = new Vector3f(0.14f, 0.42f, -0.02f);
                r.footRight = new Vector3f(-0.14f, 0.42f, -0.02f);
                r.screen = slope(0.064f, 1.163f, 0.366f, 1.227f, 0.405f);
                r.screenSteers = true;
                r.lamps.add(new Vector3f(0, 0.90f, 0.57f));
                r.tails.add(new Vector3f(0, 0.80f, -1.06f));
                r.length = 1.95f;
                r.half = 0.30f;
                r.height = 1.25f;
                r.front = 0.62f;
                r.rear = -0.62f;
                r.lampSize = 0.16f;
            }
        }
        return r;
    }

    boolean ready() {
        boolean ok = paint.ready() & trim.ready() & steer.ready();
        for (Wheel w : wheels) {
            ok &= w.mesh.ready();
        }
        for (Door d : doors) {
            ok &= d.paint.ready() & d.trim.ready() & d.glass.ready();
        }
        return ok;
    }

    /** Where the steering part stands: {@code turn} is the angle of the front wheels, to the left. */
    Matrix4f steering(float turn) {
        if (car) {
            return new Matrix4f().translate(pivot).rotateX(wheelTilt).rotateZ(-turn * 4.6f);
        }
        return new Matrix4f().translate(pivot).rotate(turn, axis).translate(-pivot.x, -pivot.y, -pivot.z);
    }

    /** Where a door stands, {@code open} from 0 to 1. */
    Matrix4f door(Door d, float open) {
        Matrix4f m = new Matrix4f().translate(d.hinge);
        if (d.up) {
            m.rotateZ(-d.side * 0.16f * open).rotateX(1.15f * open);
        } else {
            m.rotateY(-d.side * 1.12f * open);
        }
        return m.translate(-d.hinge.x, -d.hinge.y, -d.hinge.z);
    }
}
