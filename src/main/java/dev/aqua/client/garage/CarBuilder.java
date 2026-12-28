package dev.aqua.client.garage;

import dev.aqua.client.cosmetic.Grain;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import org.joml.Vector3f;

/** Models a car from its {@link CarSpec}: skin, glass, doors, wheels, interior and its own face. */
final class CarBuilder {
    static final Material PAINT = new Material(0.10f, 0.97f, 0f, 0.10f), BLACK = new Material(0f, 0.75f, 0f, 0.1f), MATTE = new Material(0f, 0.18f, 0f, 0.1f),
            GLASS = new Material(0f, 1f, 0f, 0.05f), LEATHER = new Material(0f, 0.32f, 0f, 0.12f).grain(Grain.LEATHER, 0.035f), RUBBER = new Material(0f, 0.20f, 0f, 0.08f),
            CARBON = new Material(0.1f, 0.85f, 0f, 0.1f).grain(Grain.CARBON, 0.05f), WOOD = new Material(0f, 0.85f, 0f, 0.1f).grain(Grain.WOOD_X, 0.09f), FELT = new Material(0f, 0.05f, 0f, 0.15f),
            LAMP = new Material(0f, 0.9f, 1f, 0f);
    static final int WHITE = 0xFFFFFFFF, DARK = 0xFF0C0D10, COAL = 0xFF17181D, CHROME = 0xFFDDE1E8;
    private static final float PI = (float) Math.PI;

    private final CarSpec s;
    private final float hl;

    CarBuilder(CarSpec s) {
        this.s = s;
        hl = s.length / 2;
        // Windscreen and rear window stand on the skin, a hair below it.
        for (float[] foot : new float[][]{s.cowl, s.deck}) {
            Vector3f o = new Vector3f();
            top(foot[2], 1, o);
            top(foot[2], foot[0] / o.x, o);
            foot[1] = o.y - 0.012f;
        }
    }

    // ------------------------------------------------------------------ the skin as a formula

    private float widthAt(float z) {
        float q = Math.min(0.9995f, Math.abs(z / hl));
        return s.half * CarSpec.at(s.taper, z) * (float) Math.pow(1 - Math.pow(q, s.square), 1 / s.square);
    }

    /** How far below its top the skin has drawn in, by height share. */
    private float inset(float v) {
        float low = Math.max(0, 0.30f - v) / 0.30f, high = Math.max(0, v - 0.45f) / 0.55f;
        return 0.055f * low * low + s.tumble * high * high;
    }

    private float bottom(float z) {
        float y = s.floor;
        if (s.wings) {
            return y;
        }
        y = Math.max(y, arch(z, s.axleFront, s.wheelFront));
        y = Math.max(y, arch(z, s.axleRear, s.wheelRear));
        // The bumpers sit a little higher than the sills.
        float q = Math.abs(z / hl);
        return y + 0.06f * Math.max(0, q - 0.86f) / 0.14f;
    }

    private static float arch(float z, float axle, float wheel) {
        float r = wheel + 0.075f, d = z - axle;
        return Math.abs(d) >= r ? 0 : wheel + (float) Math.sqrt(r * r - d * d);
    }

    private float bump(float z, float v) {
        float k = 0;
        k += s.flareFront * (float) Math.exp(-sq((z - s.axleFront) / (s.wheelFront * 1.35f)));
        k += s.flareRear * (float) Math.exp(-sq((z - s.axleRear) / (s.wheelRear * 1.45f)));
        return k * (float) Math.sin(Math.min(1, 0.25f + v) * PI * 0.62f);
    }

    private static float sq(float x) {
        return x * x;
    }

    private float lean(float z, float v) {
        float q = Math.abs(z / hl), k = q * q * q * q * q * q;
        float a = z > 0 ? s.noseLean : s.tailLean;
        float low = Math.max(0, 0.32f - v) / 0.32f, high = Math.max(0, v - 0.32f) / 0.68f;
        return z - Math.signum(z) * k * (a * (float) Math.pow(high, 1.6) + 0.05f * low * low);
    }

    /** The side: z along the car, v from the lower edge (0) to the shoulder (1). */
    void side(float z, float v, float sign, Vector3f o) {
        float b = bottom(z), t = CarSpec.at(s.shoulder, z);
        float y = b + (t - b) * v, h = (y - s.floor) / Math.max(0.05f, t - s.floor);
        o.set(sign * (widthAt(z) * (1 - inset(h)) + bump(z, h)), y, lean(z, h));
    }

    /** Nose or tail: x as a share of the width, v from the lower edge to the shoulder. */
    void end(float x, float v, boolean front, Vector3f o) {
        float q = Math.min(0.9995f, Math.abs(x)), z = (front ? hl : -hl) * (float) Math.pow(1 - Math.pow(q, s.square), 1 / s.square);
        float b = bottom(z), t = CarSpec.at(s.shoulder, z), y = b + (t - b) * v, h = (y - s.floor) / Math.max(0.05f, t - s.floor);
        o.set(x * s.half * CarSpec.at(s.taper, z) * (1 - inset(h)) + Math.signum(x) * bump(z, h), y, lean(z, h));
    }

    /** Bonnet and tail: z along the car, x as a share of the width there. */
    void top(float z, float x, Vector3f o) {
        float w = widthAt(z) * (1 - inset(1)) + bump(z, 1), ax = Math.abs(x);
        float rise = (float) Math.sqrt(Math.max(0, 1 - Math.pow(Math.abs(z / hl), 14)));
        o.set(x * w, CarSpec.at(s.shoulder, z) + rise * (CarSpec.at(s.crown, z) * (1 - (float) Math.pow(ax, 2.6)) + 0.03f * (1 - (float) Math.pow(ax, 10))), lean(z, 1));
    }

    /** From the middle of the car to the middle of a tyre. */
    float track(boolean front) {
        return s.wings ? 0.965f : widthAt(front ? s.axleFront : s.axleRear) + (front ? s.flareFront : s.flareRear) * 0.6f - s.tyre / 2 - 0.02f;
    }

    private float corner() {
        return (float) Math.pow(0.5, 1 / s.square);
    }

    /** {@code v} spread so that the ends of the car, where it curves most, get the most faces. */
    private static float ease(float a, float b, float u) {
        return a + (b - a) * u;
    }

    private interface Skin {
        void at(float u, float v, Vector3f o);
    }

    private static void patch(Mesh m, int su, int sv, int c, float lift, Skin f) {
        if (lift == 0) {
            m.surface(su, sv, c, f::at);
            return;
        }
        m.surface(su, sv, c, (u, v, o) -> lifted(f, u, v, lift, o));
    }

    private static void lifted(Skin f, float u, float v, float lift, Vector3f o) {
        Vector3f a = new Vector3f(), b = new Vector3f(), c = new Vector3f(), d = new Vector3f();
        float e = 0.004f;
        f.at(u + e, v, a);
        f.at(u - e, v, b);
        f.at(u, v + e, c);
        f.at(u, v - e, d);
        a.sub(b).cross(c.sub(d));
        f.at(u, v, o);
        if (a.lengthSquared() > 1e-16f) {
            a.normalize();
            // Outwards: away from the middle of the car.
            float side = a.x * o.x + a.y * (o.y - 0.7f) + a.z * o.z * 0.6f;
            o.add(a.mul(side < 0 ? -lift : lift));
        }
    }

    /** A domed blob on the skin around (u0, v0): {@code p} gives its outline (2 = oval, 8 = a rounded bar). */
    private static void blob(Mesh m, Skin f, float u0, float v0, float ru, float rv, float p, float skew, float lift, int c) {
        m.surface(36, 7, c, (a, r, o) -> {
            double t = a * Math.PI * 2;
            float x = shape(Math.cos(t), p) * r, y = shape(Math.sin(t), p) * r;
            lifted(f, u0 + ru * x + skew * y, v0 + rv * y, lift * (1.02f - (float) Math.pow(r, 5)), o);
        });
    }

    static float shape(double c, float p) {
        return (float) (Math.signum(c) * Math.pow(Math.abs(c), 2 / p));
    }

    // ------------------------------------------------------------------ painted parts (white, tinted when drawn)

    void paint(Mesh m) {
        m.mat(PAINT);
        float k = corner() * hl;
        for (int sign : new int[]{-1, 1}) {
            // The side without the doors; the shut line is a dark gap.
            sidePatch(m, -k, s.doorRear - 0.008f, sign, 64);
            sidePatch(m, s.doorFront + 0.008f, k, sign, 64);
            sill(m, sign);
            if (!s.wings) {
                lip(m, s.axleFront, s.wheelFront, sign);
                lip(m, s.axleRear, s.wheelRear, sign);
            }
        }
        float c = corner();
        patch(m, 44, 16, WHITE, 0, (u, v, o) -> end(ease(-c, c, u), v, true, o));
        patch(m, 44, 16, WHITE, 0, (u, v, o) -> end(ease(-c, c, u), v, false, o));
        // Bonnet, tail, and the ledges beside the cabin.
        float zc = s.cowl[2] + s.bowFront * 0.2f, zd = s.deck[2];
        patch(m, 40, 26, WHITE, 0, (u, v, o) -> top(tip(zc, hl, v), u * 2 - 1, o));
        patch(m, 40, 26, WHITE, 0, (u, v, o) -> top(-tip(-zd, hl, v), u * 2 - 1, o));
        for (int sign : new int[]{-1, 1}) {
            ledge(m, zd, s.doorRear - 0.008f, sign);
            ledge(m, s.doorFront + 0.008f, zc, sign);
        }
        if (!s.blackRoof) {
            roof(m, 0, WHITE);
            pillars(m, 0, WHITE);
        }
        face(m, true);
    }

    /** From {@code a} to the very end, denser towards it. */
    private static float tip(float a, float end, float v) {
        return a + (end * 0.9995f - a) * (1 - (1 - v) * (1 - v) * (0.4f + 0.6f * (1 - v)));
    }

    private void sidePatch(Mesh m, float z0, float z1, int sign, int n) {
        patch(m, n, 16, WHITE, 0, (u, v, o) -> side(ease(z0, z1, u), v, sign, o));
    }

    /** From the shoulder up to the foot of the side windows. */
    private void ledge(Mesh m, float z0, float z1, int sign) {
        if (z1 - z0 < 0.01f) {
            return;
        }
        patch(m, 16, 5, WHITE, 0, (u, v, o) -> ledgeAt(ease(z0, z1, u), v, sign, o));
    }

    private void ledgeAt(float z, float v, int sign, Vector3f o) {
        Vector3f a = new Vector3f();
        side(z, 1, sign, a);
        cabinSide(beltShare(z), 0, a.x > 0 ? 1 : -1, o);
        float over = 0.02f * (float) Math.sin(v * PI);
        o.set(a.x + (o.x - a.x) * v, a.y + (o.y - a.y) * v + over, a.z + (z - a.z) * v);
    }

    private void lip(Mesh m, float axle, float wheel, int sign) {
        float r = wheel + 0.075f, y0 = Math.max(s.floor + 0.01f, 0);
        float a0 = (float) Math.asin(Math.max(-1, Math.min(1, (y0 - wheel) / r)));
        float[][] p = new float[19][];
        Vector3f o = new Vector3f();
        for (int i = 0; i < p.length; i++) {
            float a = a0 + (PI - 2 * a0) * i / (p.length - 1f), z = axle + (float) Math.cos(a) * r * 0.999f, y = wheel + (float) Math.sin(a) * r;
            float t = CarSpec.at(s.shoulder, z), h = (y - s.floor) / (t - s.floor);
            p[i] = new float[]{sign * (widthAt(z) * (1 - inset(h)) + bump(z, h) - 0.004f), y, lean(z, h), 0.020f};
        }
        m.tube(p, 40, 8, WHITE);
    }

    private void sill(Mesh m, int sign) {
        float z0 = s.axleRear + s.wheelRear + 0.09f, z1 = s.axleFront - s.wheelFront - 0.09f;
        Vector3f a = new Vector3f();
        side((z0 + z1) / 2, 0, sign, a);
        m.tube(new float[][]{{a.x * 0.985f, s.floor, z0, 0.035f}, {a.x, s.floor, (z0 + z1) / 2, 0.045f}, {a.x * 0.985f, s.floor, z1, 0.035f}}, 10, 8, WHITE);
    }

    // ------------------------------------------------------------------ cabin

    private float[] edge(float[] a, float[] b, float t, float bow) {
        float k = 4 * t * (1 - t);
        return new float[]{a[0] + (b[0] - a[0]) * t + bow * k * 0.6f, a[1] + (b[1] - a[1]) * t + bow * k, a[2] + (b[2] - a[2]) * t};
    }

    /** Side of the cabin: u from the windscreen (0) to the rear window (1), v from the belt to the roof. */
    void cabinSide(float u, float v, int sign, Vector3f o) {
        float[] f = edge(s.cowl, s.header, v, 0.035f), r = edge(s.deck, s.rearHeader, v, 0.035f);
        float k = 4 * u * (1 - u), arch = k * s.bowSide;
        float roof = 0.03f * k * v;
        o.set(sign * (f[0] + (r[0] - f[0]) * u + arch * (1 - 0.35f * v)), f[1] + (r[1] - f[1]) * u + roof, f[2] + (r[2] - f[2]) * u);
    }

    private float beltShare(float z) {
        return (z - s.cowl[2]) / (s.deck[2] - s.cowl[2]);
    }

    private void screen(float x, float v, boolean front, Vector3f o) {
        float[] p = front ? edge(s.cowl, s.header, v, 0.035f) : edge(s.deck, s.rearHeader, v, 0.035f);
        float bow = front ? s.bowFront : -s.bowRear, k = 1 - x * x;
        o.set(p[0] * x, p[1] + 0.03f * k + (front ? s.roofCrown * 0.8f * v * k : s.roofCrown * v * k * 0.8f), p[2] + bow * k * (1 - 0.35f * v));
    }

    private void roof(Mesh m, float lift, int c) {
        patch(m, 24, 18, c, lift, this::roofAt);
    }

    private void roofAt(float u, float v, Vector3f o) {
        float x = u * 2 - 1;
        Vector3f a = new Vector3f(), b = new Vector3f();
        screen(x, 1, true, a);
        screen(x, 1, false, b);
        float k = 4 * v * (1 - v);
        cabinSide(v, 1, 1, o);
        float edge = o.x;
        o.set(x * edge, a.y + (b.y - a.y) * v + 0.03f * k + s.roofCrown * 0.25f * k * (1 - x * x), a.z + (b.z - a.z) * v);
    }

    /** Frame of all windows: strips along the edges of screen and sides. */
    private void pillars(Mesh m, float lift, int c) {
        for (int sign : new int[]{-1, 1}) {
            // Beside the windscreen and the rear window.
            patch(m, 4, 14, c, lift, (u, v, o) -> screen(sign * (0.93f + 0.07f * u), v, true, o));
            patch(m, 4, 14, c, lift, (u, v, o) -> screen(sign * (0.88f + 0.12f * u), v, false, o));
            // Along the roof, the front edge, the pillar behind the door, and the tail of the cabin.
            patch(m, 20, 3, c, lift, (u, v, o) -> cabinSide(u, 0.93f + 0.07f * v, sign, o));
            patch(m, 3, 14, c, lift, (u, v, o) -> cabinSide(0.05f * u, v * 0.93f, sign, o));
            float p0 = s.pillar - s.pillarWide / 2, p1 = s.pillar + s.pillarWide / 2, last = s.quarterGlass ? 0.90f : p1;
            patch(m, 4, 14, c, lift, (u, v, o) -> cabinSide(ease(p0, p1, u), v * 0.93f, sign, o));
            patch(m, 10, 14, c, lift, (u, v, o) -> cabinSide(ease(last, 1, u), v * 0.93f, sign, o));
        }
        patch(m, 24, 3, c, lift, (u, v, o) -> screen(u * 2 - 1, 0.95f + 0.05f * v, true, o));
        patch(m, 24, 3, c, lift, (u, v, o) -> screen(u * 2 - 1, 0.93f + 0.07f * v, false, o));
    }

    // ------------------------------------------------------------------ glass

    void glass(Mesh m) {
        m.mat(GLASS);
        int tint = 0x3410151C, rear = 0x6210151C;
        patch(m, 24, 14, tint, 0, (u, v, o) -> screen((u * 2 - 1) * 0.935f, v * 0.955f, true, o));
        patch(m, 24, 12, rear, 0, (u, v, o) -> screen((u * 2 - 1) * 0.885f, v * 0.935f, false, o));
        if (s.quarterGlass) {
            for (int sign : new int[]{-1, 1}) {
                patch(m, 10, 10, rear, 0, (u, v, o) -> cabinSide(ease(s.pillar + s.pillarWide / 2, 0.90f, u), v * 0.935f, sign, o));
            }
        }
    }

    // ------------------------------------------------------------------ doors (as they stand when shut)

    /** Painted skin of one door. */
    void doorPaint(Mesh m, int sign) {
        m.mat(PAINT);
        patch(m, 40, 16, WHITE, 0, (u, v, o) -> side(ease(s.doorRear, s.doorFront, u), v, sign, o));
        patch(m, 20, 5, WHITE, 0, (u, v, o) -> ledgeAt(ease(s.doorRear, s.doorFront, u), v, sign, o));
        // Mirror housing on its stalk.
        Vector3f a = mirror(sign);
        m.surface(24, 14, WHITE, (u, v, o) -> {
            double t = u * Math.PI * 2, b = v * Math.PI;
            float fwd = -(float) Math.cos(b), r = (float) Math.pow(Math.max(0, Math.sin(b)), 0.6);
            o.set(a.x + shape(Math.cos(t), 3.4f) * 0.135f * r, a.y + shape(Math.sin(t), 3.4f) * 0.085f * r, a.z + 0.03f + (fwd > 0 ? fwd * 0.12f : fwd * 0.02f));
        });
    }

    /** Middle of a door mirror. */
    Vector3f mirror(int sign) {
        Vector3f a = new Vector3f();
        side(s.doorFront - 0.16f, 1, sign, a);
        return a.add(sign * 0.13f, 0.12f, 0.02f);
    }

    void doorTrim(Mesh m, int sign) {
        m.mat(MATTE);
        Vector3f a = mirror(sign), b = new Vector3f();
        side(s.doorFront - 0.18f, 1, sign, b);
        m.capsule(b.x - sign * 0.06f, b.y + 0.03f, b.z, a.x, a.y - 0.03f, a.z + 0.04f, 0.024f, 10, DARK);
        // Rubber along the window, and the inside of the door.
        m.tube(line(8, t -> {
            Vector3f o = new Vector3f();
            cabinSide(beltShare(ease(s.doorRear, s.doorFront, t)), 0.01f, sign, o);
            return new float[]{o.x, o.y, o.z, 0.011f};
        }), 16, 6, DARK);
        m.mat(LEATHER);
        patch(m, 24, 12, s.leather, -0.07f, (u, v, o) -> side(ease(s.doorRear + 0.03f, s.doorFront - 0.03f, u), 0.06f + v * 0.9f, sign, o));
        m.surface(24, 3, Colors.darken(s.leather, 0.2f), (u, v, o) -> cap(ease(s.doorRear + 0.012f, s.doorFront - 0.012f, u), v, sign, o));
        m.mat(BLACK);
        for (int e = 0; e < 2; e++) {
            float z = e == 0 ? s.doorRear : s.doorFront;
            // The edge of the door, seen when it is open.
            m.surface(3, 12, COAL, (u, v, o) -> {
                Vector3f p = new Vector3f(), q = new Vector3f();
                side(z, v, sign, p);
                q.set(p.x - sign * 0.07f, p.y, p.z);
                o.set(p).lerp(q, u);
            });
        }
        // Armrest, pull and speaker.
        Vector3f p = new Vector3f();
        side((s.doorRear + s.doorFront) / 2, 0.62f, sign, p);
        m.mat(LEATHER).roundedBox(Math.min(p.x - sign * 0.07f, p.x - sign * 0.17f), p.y - 0.05f, p.z - 0.34f, Math.max(p.x - sign * 0.07f, p.x - sign * 0.17f), p.y + 0.01f, p.z + 0.24f, 0.022f, 3, s.leather);
        m.mat(MATTE).capsule(p.x - sign * 0.085f, p.y + 0.12f, p.z + 0.22f, p.x - sign * 0.085f, p.y + 0.12f, p.z + 0.36f, 0.013f, 8, s.stitch);
        // Handle outside.
        side(s.doorRear + 0.16f, 0.80f, sign, p);
        m.mat("duchess".equals(s.face) ? Material.CHROME : BLACK).capsule(p.x + sign * 0.02f, p.y, p.z, p.x + sign * 0.02f, p.y, p.z + 0.17f, 0.014f, 8, "duchess".equals(s.face) ? CHROME : COAL);
    }

    /** From the foot of the side window in to the lining below it. */
    private void cap(float z, float v, int sign, Vector3f o) {
        Vector3f a = new Vector3f();
        side(z, 0.95f, sign, a);
        cabinSide(beltShare(z), 0.004f, sign, o);
        float inner = Math.min(Math.abs(a.x) - 0.07f, Math.abs(o.x) - 0.012f);
        o.set(sign * (Math.abs(o.x) + (inner - Math.abs(o.x)) * v), o.y + (a.y - 0.01f - o.y) * v * v, z);
    }

    void doorGlass(Mesh m, int sign) {
        m.mat(GLASS);
        patch(m, 14, 10, 0x3010151C, 0, (u, v, o) -> cabinSide(ease(0.05f, s.pillar - s.pillarWide / 2, u), v * 0.935f, sign, o));
    }

    /** The mirror's glass: four corners seen from the driver, top left first. */
    Vector3f[] mirrorGlass(int sign) {
        Vector3f a = mirror(sign);
        float w = 0.118f, h = 0.068f, z = a.z + 0.005f, turn = 0.10f * sign;
        return new Vector3f[]{new Vector3f(a.x + w, a.y + h, z - turn * w), new Vector3f(a.x - w, a.y + h, z + turn * w), new Vector3f(a.x - w, a.y - h, z + turn * w), new Vector3f(a.x + w, a.y - h, z - turn * w)};
    }

    // ------------------------------------------------------------------ everything that is not painted

    interface Curve {
        float[] at(float t);
    }

    static float[][] line(int n, Curve c) {
        float[][] p = new float[n][];
        for (int i = 0; i < n; i++) {
            p[i] = c.at(i / (n - 1f));
        }
        return p;
    }

    void trim(Mesh m) {
        if (s.blackRoof) {
            boolean cloth = "duchess".equals(s.face);
            m.mat(cloth ? new Material(0f, 0.12f, 0f, 0.2f).grain(Grain.CLOTH, 0.06f) : BLACK);
            roof(m, 0, cloth ? 0xFF4A3526 : COAL);
            pillars(m, 0, cloth ? 0xFF4A3526 : COAL);
        }
        // Lining: the same shapes a little further in, so the paint does not show inside.
        m.mat(FELT);
        roof(m, -0.028f, 0xFF25262C);
        pillars(m, -0.02f, 0xFF1D1E23);
        // Underside and wheel wells.
        m.mat(MATTE);
        patch(m, 20, 6, DARK, 0, (u, v, o) -> {
            float z = ease(-hl * 0.97f, hl * 0.97f, u);
            o.set(widthAt(z) * 0.93f * (v * 2 - 1), s.floor + 0.02f, z);
        });
        for (int sign : new int[]{-1, 1}) {
            if (!s.wings) {
                well(m, s.axleFront, s.wheelFront, sign);
                well(m, s.axleRear, s.wheelRear, sign);
            }
            // Shut lines of bonnet and tail.
            m.tube(line(12, t -> {
                Vector3f o = new Vector3f();
                top(ease(s.cowl[2] + 0.12f, hl * 0.93f, t), sign * (0.80f - 0.08f * t), o);
                return new float[]{o.x, o.y - 0.002f, o.z, 0.006f};
            }), 24, 5, DARK);
        }
        m.tube(line(10, t -> {
            Vector3f o = new Vector3f();
            top(hl * 0.93f, (t * 2 - 1) * 0.72f, o);
            return new float[]{o.x, o.y - 0.002f, o.z, 0.006f};
        }), 18, 5, DARK);
        // The scuttle with the wipers.
        patch(m, 20, 3, DARK, 0.004f, (u, v, o) -> top(s.cowl[2] + 0.02f + 0.14f * v + s.bowFront * (1 - sq(u * 2 - 1)) * 0.8f, (u * 2 - 1) * 0.80f, o));
        for (int w = 0; w < 2; w++) {
            float x0 = w == 0 ? 0.50f : -0.18f, rest = w == 0 ? 0.12f : 0.05f;
            m.tube(line(5, t -> {
                Vector3f o = new Vector3f();
                screen(x0 - 0.62f * t + rest, 0.02f + 0.10f * t, true, o);
                return new float[]{o.x, o.y + 0.014f, o.z + 0.014f, 0.007f};
            }), 10, 5, DARK);
        }
        interior(m);
        face(m, false);
    }

    private void well(Mesh m, float axle, float wheel, int sign) {
        float r = wheel + 0.07f;
        m.surface(22, 5, DARK, (u, v, o) -> {
            float a = -0.35f + (PI + 0.7f) * u, z = axle + (float) Math.cos(a) * r, y = Math.max(s.floor + 0.02f, wheel + (float) Math.sin(a) * r);
            float t = CarSpec.at(s.shoulder, z), h = (y - s.floor) / (t - s.floor);
            float out = widthAt(z) * (1 - inset(h)) + bump(z, h) - 0.012f;
            o.set(sign * (out - (s.tyre + 0.14f) * v), y, z);
        });
        m.surface(22, 3, DARK, (u, v, o) -> {
            float a = -0.35f + (PI + 0.7f) * u, y = Math.max(s.floor + 0.02f, wheel + (float) Math.sin(a) * r * v);
            o.set(sign * (widthAt(axle) - s.tyre - 0.13f), y, axle + (float) Math.cos(a) * r * v);
        });
    }

    // ------------------------------------------------------------------ inside

    private void interior(Mesh m) {
        float in = Math.min(s.cowl[0], s.half * 0.86f), fl = s.floor + 0.05f, sy = s.seat[1], sz = s.seat[2], belt = s.cowl[1], dash = s.wheel[2] + 0.22f;
        // Floor, tunnel, firewall and the shelf behind the seats.
        m.mat(FELT);
        m.box(-in, fl, s.deck[2] * 0.8f, in, fl + 0.02f, s.cowl[2], 0xFF1A1B20);
        m.box(-in, fl, s.cowl[2] - 0.02f, in, belt - 0.02f, s.cowl[2], 0xFF111216);
        for (int sign : new int[]{-1, 1}) {
            // Behind the doors, down the sides.
            patch(m, 10, 8, 0xFF202127, -0.075f, (u, v, o) -> side(ease(Math.max(s.axleRear, s.deck[2]), s.doorRear, u), 0.05f + 0.95f * v, sign, o));
            m.surface(12, 3, 0xFF202127, (u, v, o) -> cap(ease(s.deck[2] + 0.02f, s.doorRear, u), v, sign, o));
            m.box(sign > 0 ? in : -s.half * 0.955f, fl, s.doorRear, sign > 0 ? s.half * 0.955f : -in, fl + 0.03f, s.doorFront, 0xFF17181C);
            patch(m, 6, 8, 0xFF202127, -0.075f, (u, v, o) -> side(ease(s.doorFront, Math.min(s.cowl[2] + 0.05f, s.axleFront - s.wheelFront - 0.1f), u), 0.05f + 0.95f * v, sign, o));
        }
        m.mat(LEATHER);
        float back = sz - 0.46f;
        m.surface(12, 6, Colors.darken(s.leather, 0.15f), (u, v, o) -> o.set((u * 2 - 1) * in * 0.98f, belt - 0.02f + (s.deck[1] - belt) * v, ease(back - 0.10f, s.deck[2] + 0.05f, v)));
        m.surface(12, 4, 0xFF15161A, (u, v, o) -> o.set((u * 2 - 1) * in * 0.98f, fl + (belt - 0.02f - fl) * v, back - 0.10f));
        // Seats.
        for (int side : new int[]{-1, 1}) {
            seat(m, side * s.seat[0], sy, sz);
        }
        // Tunnel with the lever.
        float tw = Math.max(0.09f, s.seat[0] - 0.29f);
        m.roundedBox(-tw, fl, back, tw, sy + 0.12f, dash, 0.035f, 3, Colors.darken(s.leather, 0.2f));
        boolean wood = "duchess".equals(s.face);
        m.mat(wood ? WOOD : "riptide".equals(s.face) ? CARBON : BLACK).roundedBox(-tw + 0.02f, sy + 0.10f, sz + 0.12f, tw - 0.02f, sy + 0.135f, dash - 0.05f, 0.012f, 2, wood ? s.trim : 0xFF22242B);
        m.mat(Material.CHROME).capsule(0, sy + 0.12f, sz + 0.42f, 0, sy + 0.24f, sz + 0.40f, 0.010f, 8, CHROME);
        m.mat(LEATHER).ellipsoid(0, sy + 0.255f, sz + 0.40f, 0.032f, 0.036f, 0.036f, 14, s.leather);
        // Dashboard: one profile drawn across the car, with a hood over the dials.
        float wy = s.wheel[1], face = s.wheel[2] + 0.16f;
        m.surface(44, 18, Colors.darken(s.leather, 0.1f), (u, v, o) -> {
            float x = (u * 2 - 1) * in * 1.0f, hood = (float) Math.exp(-sq((x - s.wheel[0]) / 0.20f)), end = 1 - (float) Math.pow(Math.abs(u * 2 - 1), 8);
            // v: from under the dash up its face, over the top and forward to the windscreen.
            float[][] p = {{belt - 0.42f, face + 0.20f}, {belt - 0.36f, face + 0.05f}, {belt - 0.20f, face + 0.01f}, {belt - 0.07f + 0.05f * hood, face + 0.015f - 0.03f * hood}, {belt - 0.025f + 0.085f * hood, face + 0.05f - 0.05f * hood},
                    {belt - 0.012f + 0.07f * hood, face + 0.17f}, {belt - 0.015f, s.cowl[2] - 0.05f}, {belt - 0.03f, s.cowl[2] + s.bowFront * (1 - sq(u * 2 - 1))}};
            float[] q = Mesh.spline(p, v);
            o.set(x, q[0] - 0.02f * (1 - end), q[1]);
        });
        m.mat(wood ? WOOD : "riptide".equals(s.face) ? CARBON : Material.BRUSHED);
        patch(m, 40, 3, wood ? s.trim : "riptide".equals(s.face) ? 0xFF2A2C33 : 0xFF6E727B, 0, (u, v, o) -> o.set((u * 2 - 1) * in * 0.96f, belt - 0.215f + 0.035f * v, face + 0.004f));
        // Round vents.
        for (float x : new float[]{in * 0.90f, 0.20f, 0.02f, -in * 0.90f}) {
            float y = belt - 0.105f;
            m.mat(Material.CHROME).torusZ(x, y, face - 0.008f, 0.052f, 0.007f, 24, 7, 0xFFB4B9C3);
            m.mat(BLACK).cylinderZ(x, y, face - 0.004f, face + 0.02f, 0.050f, 20, DARK);
            for (int i = -2; i <= 2; i++) {
                float hw = (float) Math.sqrt(0.048f * 0.048f - i * i * 0.018f * 0.018f);
                m.box(x - hw, y + i * 0.018f - 0.002f, face - 0.010f, x + hw, y + i * 0.018f + 0.003f, face + 0.002f, 0xFF33363E);
            }
        }
        // Binnacle for the dials (their light is drawn live).
        m.mat(BLACK).surface(20, 5, DARK, (u, v, o) -> {
            float x = (u * 2 - 1) * 0.165f, y = v * 0.115f;
            o.set(s.wheel[0] + x, belt - 0.075f + y * (1 - 0.35f * sq(u * 2 - 1)), face - 0.020f + 0.012f * v);
        });
        // The slab the screen sits on.
        float[] d = screenAt();
        m.mat(BLACK).roundedBox(d[0] - d[3] - 0.010f, d[1] - d[4] - 0.010f, d[2] + 0.002f, d[0] + d[3] + 0.010f, d[1] + d[4] + 0.010f, d[2] + 0.020f, 0.008f, 3, DARK);
        m.mat(MATTE).box(d[0] - 0.05f, belt - 0.05f, d[2] + 0.015f, d[0] + 0.05f, d[1], d[2] + 0.03f, DARK);
        // Pedals, column.
        for (int i = 0; i < 2; i++) {
            m.mat(Material.STEEL).roundedBox(s.wheel[0] - 0.07f - i * 0.14f, fl + 0.10f, dash + 0.10f, s.wheel[0] - i * 0.14f, fl + 0.22f, dash + 0.12f, 0.008f, 2, 0xFF9AA0AA);
        }
        m.mat(MATTE).capsule(s.wheel[0], wy, s.wheel[2] + 0.05f, s.wheel[0], wy - 0.05f, face + 0.12f, 0.040f, 12, COAL);
        for (int sign : new int[]{-1, 1}) {
            m.capsule(s.wheel[0], wy, s.wheel[2] + 0.075f, s.wheel[0] + sign * 0.15f, wy + 0.02f, s.wheel[2] + 0.06f, 0.008f, 7, 0xFF2C2E35);
        }
        // Inner mirror on the glass and the sun visors.
        Vector3f g = innerMirror();
        m.mat(BLACK).roundedBox(g.x - 0.135f, g.y - 0.036f, g.z + 0.003f, g.x + 0.135f, g.y + 0.036f, g.z + 0.030f, 0.014f, 3, DARK);
        m.capsule(g.x, g.y + 0.02f, g.z + 0.02f, g.x, g.y + 0.09f, g.z + 0.05f, 0.010f, 7, DARK);
        m.mat(FELT);
        for (int side : new int[]{-1, 1}) {
            Vector3f a = new Vector3f();
            screen(side * 0.45f, 0.985f, true, a);
            m.roundedBox(a.x - 0.19f, a.y - 0.050f, a.z - 0.19f, a.x + 0.19f, a.y - 0.034f, a.z - 0.04f, 0.007f, 2, 0xFF2B2C33);
        }
    }

    /** Middle of the inner mirror. */
    Vector3f innerMirror() {
        Vector3f a = new Vector3f();
        screen(0, 0.86f, true, a);
        return a.add(0, -0.055f, -0.09f);
    }

    /** The dash screen: middle x, y, z, half width, half height. */
    float[] screenAt() {
        float belt = s.cowl[1];
        return new float[]{-0.02f, belt + 0.055f, s.wheel[2] + 0.15f, 0.165f, 0.0825f};
    }

    private void seat(Mesh m, float x, float y, float z) {
        int c = s.leather, d = Colors.darken(c, 0.25f);
        float w = 0.225f;
        m.mat(LEATHER);
        m.surface(24, 16, (u, v) -> Math.abs(u - 0.5f) < 0.004f ? s.stitch : v > 0.25f && Math.abs(v * 20 % 1 - 0.5f) < 0.03f && Math.abs(u - 0.5f) < 0.28f ? d : c, (u, v, o) -> {
            // Cushion then backrest in one sweep, with bolsters left and right.
            float a = u * 2 - 1, bol = (float) Math.pow(Math.abs(a), 3) * 0.055f;
            float[][] p = {{y - 0.10f, z + 0.34f}, {y - 0.01f, z + 0.36f}, {y, z + 0.10f}, {y - 0.02f, z - 0.16f}, {y + 0.10f, z - 0.24f}, {y + 0.42f, z - 0.31f}, {y + 0.66f, z - 0.38f}, {y + 0.70f, z - 0.42f}, {y + 0.60f, z - 0.46f}};
            float[] q = Mesh.spline(p, v), t = Mesh.spline(p, Math.min(1, v + 0.01f)), r = Mesh.spline(p, Math.max(0, v - 0.01f));
            float dy = t[0] - r[0], dz = t[1] - r[1], l = Math.max(1e-5f, (float) Math.sqrt(dy * dy + dz * dz));
            float narrow = v > 0.6f ? 1 - 0.30f * (float) Math.pow((v - 0.6f) / 0.4f, 2) : 1;
            o.set(x + a * w * narrow, q[0] - dz / l * bol, q[1] + dy / l * bol);
        });
        // Its shell and the headrest.
        m.mat("riptide".equals(s.face) ? CARBON : MATTE).roundedBox(x - w, y - 0.12f, z - 0.20f, x + w, y - 0.03f, z + 0.33f, 0.03f, 3, 0xFF1C1D22);
        m.surface(12, 8, 0xFF1C1D22, (u, v, o) -> o.set(x + (u * 2 - 1) * w * (1 - 0.25f * v * v), y - 0.05f + 0.72f * v, z - 0.27f - 0.17f * v));
        m.mat(LEATHER).roundedBox(x - 0.12f, y + 0.70f, z - 0.45f, x + 0.12f, y + 0.86f, z - 0.36f, 0.035f, 4, c);
        m.mat(Material.STEEL).box(x - 0.06f, y + 0.64f, z - 0.42f, x - 0.045f, y + 0.72f, z - 0.405f, 0xFF9AA0AA);
        m.box(x + 0.045f, y + 0.64f, z - 0.42f, x + 0.06f, y + 0.72f, z - 0.405f, 0xFF9AA0AA);
    }

    /** The steering wheel around its own middle, facing the driver. */
    static void steering(Mesh m, CarSpec s) {
        boolean old = "duchess".equals(s.face);
        float r = old ? 0.205f : 0.178f;
        m.mat(old ? WOOD : LEATHER).torusZ(0, 0, 0, r, old ? 0.011f : 0.0155f, 48, 12, old ? s.trim : Colors.darken(s.leather, 0.1f));
        if (!old) {
            m.mat(MATTE).box(-0.006f, r - 0.017f, -0.017f, 0.006f, r + 0.017f, 0.017f, s.stitch);
        }
        m.mat(old ? Material.CHROME : Material.BRUSHED);
        int metal = old ? CHROME : 0xFF7F848F;
        float[] at = old ? new float[]{90, 210, 330} : new float[]{0, 180, 270};
        for (float deg : at) {
            float a = deg * PI / 180, c = (float) Math.cos(a), k = (float) Math.sin(a);
            for (int i = -1; i <= 1; i += 2) {
                float off = (old ? 0.007f : 0.018f) * i;
                m.capsule(c * 0.04f - k * off, k * 0.04f + c * off, 0.018f, c * r * 0.97f - k * off * 0.7f, k * r * 0.97f + c * off * 0.7f, 0.001f, old ? 0.0045f : 0.0085f, 8, metal);
            }
        }
        m.mat(old ? Material.CHROME : LEATHER).surface(26, 8, old ? CHROME : COAL, (u, v, o) -> {
            double t = u * Math.PI * 2;
            float q = v;
            o.set((float) Math.cos(t) * 0.058f * q, (float) Math.sin(t) * 0.058f * q, 0.012f - 0.030f * (1 - q * q * q));
        });
        // Aqua's drop in the middle.
        m.mat(Material.CHROME).surface(16, 4, 0xFFE8ECF4, (u, v, o) -> {
            double t = u * Math.PI * 2;
            float y = (float) Math.cos(t), x = (float) Math.sin(t) * (y > 0 ? 1 - 0.75f * y : 1);
            o.set(x * 0.013f * v, y * 0.018f * v - 0.002f, -0.020f - 0.003f * (1 - v * v));
        });
    }

    // ------------------------------------------------------------------ wheels, turning around the x axis; +x is outside

    static void wheel(Mesh m, CarSpec s, boolean front) {
        float R = front ? s.wheelFront : s.wheelRear, w = s.tyre / 2, r = R * ("summit".equals(s.face) ? 0.60f : s.rim == 4 ? 0.70f : 0.76f);
        tyre(m, R, r, w, "summit".equals(s.face) ? 1 : 0, s.whitewall);
        rim(m, s.rim, s.spokes, r, w, s.rimColour);
    }

    /** @param tread 0 road, 1 big blocks, 2 smooth */
    static void tyre(Mesh m, float R, float r, float w, int tread, boolean white) {
        m.mat(RUBBER);
        float[][] p = {{-w * 0.80f, r}, {-w * 0.98f, r + (R - r) * 0.35f}, {-w, r + (R - r) * 0.62f}, {-w * 0.90f, R * 0.985f}, {-w * 0.55f, R}, {w * 0.55f, R}, {w * 0.90f, R * 0.985f}, {w, r + (R - r) * 0.62f}, {w * 0.98f, r + (R - r) * 0.35f}, {w * 0.80f, r}};
        m.surface(72, 22, (u, v) -> {
            float x = Mesh.spline(p, v)[0];
            boolean groove = tread == 0 && v > 0.40f && v < 0.60f && Math.abs((v - 0.40f) * 20 % 1 - 0.5f) < 0.18f;
            return white && x > 0 && v > 0.76f && v < 0.94f ? 0xFFECE9E0 : groove ? 0xFF060607 : 0xFF141519;
        }, (u, v, o) -> {
            float[] q = Mesh.spline(p, v);
            double a = u * Math.PI * 2;
            o.set(q[0], (float) Math.sin(a) * q[1], (float) Math.cos(a) * q[1]);
        });
        int n = tread == 1 ? 26 : 0;
        for (int i = 0; i < n; i++) {
            float a = 360f * i / n;
            for (int k = -1; k <= 1; k++) {
                Mesh t = m.rotatedX(a + (k == 0 ? 180f / n : 0), 0, 0);
                float h = R * 0.070f;
                t.box(k * w * 0.66f - w * 0.27f, R - 0.01f, -h * 0.9f, k * w * 0.66f + w * 0.27f, R + R * 0.045f, h * 0.9f, 0xFF17181C);
            }
        }
    }

    static void rim(Mesh m, int style, int spokes, float r, float w, int c) {
        m.mat(style == 4 || style == 2 ? Material.CHROME : new Material(0.9f, 0.80f, 0f, 0.1f));
        // Barrel with its lip, brake disc and calliper behind the spokes.
        float[][] p = {{w * 0.98f, r * 1.015f}, {w * 0.90f, r * 0.95f}, {w * 0.40f, r * 0.90f}, {-w * 0.85f, r * 0.92f}, {-w * 0.90f, r * 1.0f}};
        m.surface(56, 12, c, (u, v, o) -> {
            float[] q = Mesh.spline(p, v);
            double a = u * Math.PI * 2;
            o.set(q[0], (float) Math.sin(a) * q[1], (float) Math.cos(a) * q[1]);
        });
        float out = w * 0.72f;
        if (style != 4) {
            disc(m, r * 0.72f, w * 0.05f, 0xFF8E939C);
        }
        if (style == 0) {
            for (int i = 0; i < spokes; i++) {
                for (int k = -1; k <= 1; k += 2) {
                    spoke(m.rotatedX(360f * i / spokes, 0, 0), r, out, k * 0.028f, k * 0.075f, 0.017f, 0.021f, c);
                }
            }
        } else if (style == 1 || style == 3) {
            for (int i = 0; i < spokes; i++) {
                spoke(m.rotatedX(360f * i / spokes, 0, 0), r, style == 3 ? out * 0.55f : out, 0, 0, style == 3 ? 0.030f : 0.042f, style == 3 ? 0.040f : 0.060f, c);
            }
        } else if (style == 2) {
            disc(m, r * 0.93f, out * 0.6f, c);
        } else {
            for (int i = 0; i < 36; i++) {
                float a = 360f * i / 36, cross = i % 2 == 0 ? 0.20f : -0.20f;
                Mesh t = m.rotatedX(a, 0, 0);
                t.capsule(i % 4 < 2 ? w * 0.85f : -w * 0.1f, 0.05f, 0, w * 0.35f, r * 0.90f * (float) Math.cos(cross), r * 0.90f * (float) Math.sin(cross), 0.0045f, 5, 0xFFD6DAE2);
            }
        }
        float hub = style == 4 ? 0.085f : style == 2 ? 0.16f : 0.055f;
        m.surface(28, 7, style == 1 || style == 3 ? c : CHROME, (u, v, o) -> {
            double a = u * Math.PI * 2;
            o.set((style == 3 ? out * 0.55f : out) + 0.028f * (1 - v * v * v) + (style == 4 ? 0.04f : 0), (float) Math.sin(a) * hub * v, (float) Math.cos(a) * hub * v);
        });
        if (style != 4) {
            for (int i = 0; i < 5; i++) {
                double a = Math.PI * 2 * i / 5;
                m.ellipsoid((style == 3 ? out * 0.55f : out) + 0.012f, (float) Math.sin(a) * 0.078f, (float) Math.cos(a) * 0.078f, 0.010f, 0.010f, 0.010f, 8, 0xFF4A4E57);
            }
        }
    }

    static void disc(Mesh m, float r, float x, int c) {
        m.surface(40, 5, c, (u, v, o) -> {
            double a = u * Math.PI * 2;
            o.set(x - 0.004f * v, (float) Math.sin(a) * r * v, (float) Math.cos(a) * r * v);
        });
    }

    private static void spoke(Mesh m, float r, float x, float z0, float z1, float w0, float w1, int c) {
        m.surface(8, 8, c, (u, v, o) -> {
            // Around the spoke, then along it from the hub to the rim.
            double a = u * Math.PI * 2;
            float l = 0.030f + (r * 0.95f - 0.030f) * v, w = w0 + (w1 - w0) * v * v, z = z0 + (z1 - z0) * v;
            o.set(x - 0.020f * v * v + shape(Math.cos(a), 3f) * 0.014f, l, z + shape(Math.sin(a), 3f) * w * 0.8f);
        });
    }

    /** Brake calliper: stands still while the wheel turns. */
    static void caliper(Mesh m, CarSpec s, boolean front) {
        float r = (front ? s.wheelFront : s.wheelRear) * 0.76f * 0.60f;
        if (s.rim == 4) {
            return;
        }
        m.mat(new Material(0f, 0.8f, 0f, 0.1f)).roundedBox(-0.02f, -0.07f, r - 0.03f, 0.055f, 0.09f, r + 0.05f, 0.02f, 3, s.caliper);
    }

    // ------------------------------------------------------------------ faces

    private Skin front() {
        return (u, v, o) -> end(u, v, true, o);
    }

    private Skin rear() {
        return (u, v, o) -> end(u, v, false, o);
    }

    private Skin bonnet() {
        return (x, z, o) -> top(z, x, o);
    }

    /** A dark opening with slats. */
    private void grille(Mesh m, Skin f, float x, float v, float rx, float rv, float p, int bars, int c) {
        m.mat(MATTE);
        blob(m, f, x, v, rx, rv, p, 0, 0.012f, 0xFF050506);
        m.mat(c == CHROME ? Material.CHROME : BLACK);
        for (int i = 0; i < bars; i++) {
            float y = v + rv * ((i + 0.5f) / bars * 2 - 1) * 0.86f, half = rx * (float) Math.pow(1 - Math.pow(Math.abs((y - v) / rv), p), 1 / p) * 0.97f;
            m.tube(line(7, t -> {
                Vector3f o = new Vector3f();
                lifted(f, x + half * (t * 2 - 1), y, 0.018f, o);
                return new float[]{o.x, o.y, o.z, 0.0065f};
            }), 14, 5, c);
        }
    }

    private void frame(Mesh m, Skin f, float x, float v, float rx, float rv, float p, float r, int c) {
        m.tube(line(33, t -> {
            Vector3f o = new Vector3f();
            double a = t * Math.PI * 2;
            lifted(f, x + shape(Math.cos(a), p) * rx, v + shape(Math.sin(a), p) * rv, 0.010f, o);
            return new float[]{o.x, o.y, o.z, r};
        }), 64, 7, c);
    }

    /** An upright round lamp: pot, chrome ring, reflector and glass. */
    static void roundLamp(Mesh m, float x, float y, float z, float r, int ring) {
        m.mat(Material.CHROME).torusZ(x, y, z, r, r * 0.10f, 32, 9, ring);
        m.surface(28, 7, 0xFFE6EAF2, (u, v, o) -> {
            double a = u * Math.PI * 2;
            o.set(x + (float) Math.cos(a) * r * v, y + (float) Math.sin(a) * r * v, z - r * 0.55f * (1 - v * v));
        });
        m.mat(GLASS).surface(28, 7, 0x50E8F2FF, (u, v, o) -> {
            double a = u * Math.PI * 2;
            o.set(x + (float) Math.cos(a) * r * v, y + (float) Math.sin(a) * r * v, z + r * 0.32f * (1 - v * v));
        });
    }

    /** The plate: a light panel with AQUA in raised letters. */
    private void plate(Mesh m, boolean front, float v, float lift) {
        Vector3f o = new Vector3f();
        lifted(front ? front() : rear(), 0, v, lift, o);
        plate(m, front, o);
    }

    static void plate(Mesh m, boolean front, Vector3f o) {
        float dir = front ? 1 : -1, w = 0.235f, h = 0.052f;
        m.mat(BLACK).roundedBox(-w - 0.008f, o.y - h - 0.008f, o.z - 0.012f, w + 0.008f, o.y + h + 0.008f, o.z + 0.012f, 0.008f, 2, DARK);
        m.mat(new Material(0f, 0.4f, 0f, 0f)).box(-w, o.y - h, Math.min(o.z, o.z + dir * 0.0145f), w, o.y + h, Math.max(o.z, o.z + dir * 0.0145f), 0xFFF1F3F6);
        String[] rows = {"01110 01110 10001 01110", "10001 10001 10001 10001", "11111 10101 10001 11111", "10001 10010 10001 10001", "10001 01101 01110 10001"};
        float px = 0.0135f, tw = rows[0].length() * px, z = o.z + dir * 0.0155f;
        for (int i = 0; i < 5; i++) {
            for (int k = 0; k < rows[i].length(); k++) {
                if (rows[i].charAt(k) == '1') {
                    // Read from outside: the front is mirrored in x.
                    float x = (front ? 1 : -1) * (tw / 2 - k * px) , y = o.y + (2 - i) * px;
                    m.box(Math.min(x, x - (front ? px : -px)), y - px / 2, Math.min(z, z - dir * 0.004f), Math.max(x, x - (front ? px : -px)), y + px / 2, Math.max(z, z - dir * 0.004f), 0xFF14161C);
                }
            }
        }
    }

    /** A flat plate standing along the car at {@code x}; its outline is {y, z}. */
    private static void plateX(Mesh m, float x, float thick, float[][] yz, int c) {
        float[][] p = new float[yz.length][];
        for (int i = 0; i < yz.length; i++) {
            p[i] = new float[]{-yz[i][1], yz[i][0]};
        }
        m.transformed(q -> q.translate(x, 0, 0).rotateY(PI / 2)).extrudeBevel(p, -thick / 2, thick / 2, 0.006f, c, c, c);
    }

    /** A thin blade under the bumper that follows its outline and reaches {@code out} beyond it. */
    private void blade(Mesh m, boolean front, float y, float thick, float out, int c) {
        float k = corner() * 0.99f, dir = front ? 1 : -1;
        m.surface(40, 8, c, (u, v, o) -> {
            end(k * (u * 2 - 1), 0, front, o);
            float ex = o.x * (1 + out * 0.5f), ez = o.z + dir * out, a = v * PI * 2;
            // Round once: back edge under the car, then the outer edge.
            float reach = 0.5f - 0.5f * (float) Math.cos(a), side = Math.signum((float) Math.sin(a)) * Math.min(1, Math.abs((float) Math.sin(a)) * 3);
            o.set(ex, y + side * thick / 2, ez - dir * 0.34f * (1 - reach));
        });
    }

    static void pipe(Mesh m, float x, float y, float z, float r) {
        m.mat(Material.CHROME).surface(24, 6, 0xFFC9CED8, (u, v, o) -> {
            double a = u * Math.PI * 2;
            float q = v < 0.5f ? r : r * 0.86f, in = v < 0.5f ? v * 2 : 2 - v * 2;
            o.set(x + (float) Math.cos(a) * q, y + (float) Math.sin(a) * q, z + 0.16f * (1 - in));
        });
        m.mat(MATTE).cylinderZ(x, y, z + 0.05f, z + 0.07f, r * 0.86f, 18, 0xFF050506);
    }

    /** What makes each car itself. Called for the painted mesh and for the rest. */
    private void face(Mesh m, boolean paint) {
        switch (s.face) {
            case "lagoon" -> lagoon(m, paint);
            case "riptide" -> riptide(m, paint);
            case "duchess" -> duchess(m, paint);
            case "breaker" -> breaker(m, paint);
            case "summit" -> summit(m, paint);
            default -> pebble(m, paint);
        }
    }

    private void lagoon(Mesh m, boolean paint) {
        if (paint) {
            // A small lip on the tail.
            m.tube(line(9, t -> {
                Vector3f o = new Vector3f();
                top(-hl * 0.86f, (t * 2 - 1) * 0.80f, o);
                return new float[]{o.x, o.y + 0.02f, o.z, 0.028f};
            }), 20, 8, WHITE);
            return;
        }
        for (int sign : new int[]{-1, 1}) {
            ovalLamp(m, sign * 0.715f, 1.98f, 0.150f, 0.27f, sign);
            grille(m, front(), sign * 0.60f, 0.30f, 0.20f, 0.13f, 5, 4, 0xFF2A2C32);
            m.mat(LAMP.withEmissive(0.35f));
            blob(m, front(), sign * 0.60f, 0.52f, 0.19f, 0.025f, 8, 0, 0.012f, 0xFFF3F6FF);
            pipe(m, sign * 0.52f, 0.36f, -hl - 0.02f, 0.052f);
            pipe(m, sign * 0.40f, 0.36f, -hl - 0.02f, 0.052f);
        }
        grille(m, front(), 0, 0.17f, 0.34f, 0.10f, 6, 3, 0xFF2A2C32);
        plate(m, true, 0.36f, 0.012f);
        plate(m, false, 0.40f, 0.012f);
        // Vents over the engine.
        m.mat(BLACK);
        for (int i = 0; i < 6; i++) {
            float z = -1.98f - i * 0.055f;
            m.tube(line(7, t -> {
                Vector3f o = new Vector3f();
                lifted(bonnet(), (t * 2 - 1) * 0.52f, z - 0.10f, 0.004f, o);
                return new float[]{o.x, o.y, o.z, 0.009f};
            }), 14, 6, DARK);
        }
        tails(m, 0.62f, 0.66f, 0.34f, 0.055f, 6, true);
    }

    /** An oval lamp lying on the wing. */
    private void ovalLamp(Mesh m, float x, float z, float rx, float rz, int sign) {
        m.mat(BLACK);
        frame(m, bonnet(), x, z, rx, rz, 2.2f, 0.012f, DARK);
        m.mat(Material.CHROME);
        blob(m, bonnet(), x, z, rx * 0.96f, rz * 0.96f, 2.2f, 0, 0.003f, 0xFF6C717B);
        Vector3f o = new Vector3f();
        for (int k = -1; k <= 1; k += 2) {
            lifted(bonnet(), x, z + k * rz * 0.36f, 0.02f, o);
            m.mat(LAMP.withEmissive(0.45f)).ellipsoid(o.x, o.y, o.z, 0.055f, 0.045f, 0.055f, 16, 0xFFF4F7FF);
        }
        m.mat(GLASS);
        blob(m, bonnet(), x, z, rx * 0.97f, rz * 0.97f, 2.2f, 0, 0.035f, 0x40DCE8F5);
    }

    private void tails(Mesh m, float x, float v, float rx, float rv, float p, boolean bar) {
        Material red = new Material(0f, 0.95f, 0.30f, 0f);
        for (int sign : new int[]{-1, 1}) {
            m.mat(BLACK);
            blob(m, rear(), sign * x, v, rx * 1.05f, rv * 1.25f, p, 0, 0.014f, DARK);
            m.mat(red);
            blob(m, rear(), sign * x, v, rx, rv, p, 0, 0.026f, 0xFFC4141C);
        }
        if (bar) {
            m.mat(red);
            blob(m, rear(), 0, v, x - rx * 0.9f, rv * 0.35f, 10, 0, 0.018f, 0xFFC4141C);
        }
    }

    private void riptide(Mesh m, boolean paint) {
        if (paint) {
            // The wing's end plates and a fin over the engine.
            for (int sign : new int[]{-1, 1}) {
                plateX(m.mat(PAINT), sign * 1.06f, 0.03f, new float[][]{{1.42f, -2.90f}, {1.62f, -2.88f}, {1.62f, -2.46f}, {1.50f, -2.42f}, {1.42f, -2.52f}}, WHITE);
            }
            return;
        }
        m.mat(CARBON);
        int carbon = 0xFF26282F;
        // Wing, its stays, splitter, side blades and diffuser.
        m.surface(30, 14, carbon, (u, v, o) -> {
            double a = v * Math.PI * 2;
            float c = 0.20f;
            o.set((u * 2 - 1) * 1.05f, 1.56f + (float) Math.sin(a) * 0.022f - (float) Math.cos(a) * 0.030f - 0.04f * sq(u * 2 - 1), -2.66f + (float) Math.cos(a) * c);
        });
        for (int sign : new int[]{-1, 1}) {
            plateX(m, sign * 0.52f, 0.025f, new float[][]{{1.02f, -2.45f}, {1.55f, -2.76f}, {1.55f, -2.58f}, {1.06f, -2.16f}}, carbon);
            m.roundedBox(sign > 0 ? 1.12f : -1.30f, 0.17f, -0.95f, sign > 0 ? 1.30f : -1.12f, 0.215f, 1.05f, 0.015f, 2, carbon);
            for (int i = 0; i < 3; i++) {
                plateX(m, sign * (0.18f + 0.26f * i), 0.02f, new float[][]{{0.17f, -2.30f}, {0.17f, -2.78f}, {0.34f, -2.72f}, {0.34f, -2.30f}}, carbon);
            }
            // Air intakes behind the doors.
            m.mat(MATTE);
            Skin side = (u, v, o) -> side(u, v, sign, o);
            blob(m, side, -0.86f, 0.64f, 0.20f, 0.22f, 3, 0.07f, 0.010f, 0xFF060607);
            m.mat(CARBON);
            m.tube(line(33, t -> {
                Vector3f o = new Vector3f();
                double a = t * Math.PI * 2;
                float y = shape(Math.sin(a), 3);
                lifted(side, -0.86f + 0.20f * shape(Math.cos(a), 3) + 0.07f * y, 0.64f + 0.22f * y, 0.010f, o);
                return new float[]{o.x, o.y, o.z, 0.013f};
            }), 60, 7, carbon);
            // Lamps: a slit with a bright line over it.
            m.mat(BLACK);
            blob(m, bonnet(), sign * 0.72f, 2.18f, 0.125f, 0.34f, 3, sign * 0.05f, 0.006f, DARK);
            m.mat(LAMP.withEmissive(0.6f));
            for (int i = 0; i < 4; i++) {
                blob(m, bonnet(), sign * (0.745f - 0.025f * i), 2.40f - i * 0.115f, 0.038f, 0.032f, 5, 0, 0.018f, 0xFFF6F9FF);
            }
            m.tube(line(6, t -> {
                Vector3f o = new Vector3f();
                lifted(bonnet(), sign * (0.86f - 0.03f * t), 2.44f - 0.52f * t, 0.012f, o);
                return new float[]{o.x, o.y, o.z, 0.010f};
            }), 14, 6, 0xFFF6F9FF);
            grille(m, front(), sign * 0.56f, 0.42f, 0.27f, 0.30f, 3.2f, 3, 0xFF2A2C32);
        }
        m.mat(CARBON);
        blade(m, true, 0.20f, 0.03f, 0.07f, carbon);
        blade(m, false, 0.19f, 0.03f, 0.05f, carbon);
        // Engine cover with glowing louvres.
        m.mat(BLACK);
        for (int i = 0; i < 5; i++) {
            float z = -1.62f - i * 0.15f, wide = 0.60f - 0.03f * i;
            m.tube(line(7, t -> {
                Vector3f o = new Vector3f();
                lifted(bonnet(), (t * 2 - 1) * wide, z, 0.022f, o);
                return new float[]{o.x, o.y, o.z, 0.032f};
            }), 14, 6, DARK);
        }
        m.mat(MATTE);
        blob(m, rear(), 0, 0.42f, 0.62f, 0.24f, 5, 0, 0.018f, 0xFF08090B);
        m.mat(BLACK);
        blob(m, rear(), 0, 0.82f, 0.78f, 0.13f, 9, 0, 0.018f, DARK);
        // Tail: three-pointed lights.
        m.mat(new Material(0f, 0.95f, 0.40f, 0f));
        for (int sign : new int[]{-1, 1}) {
            for (int i = 0; i < 3; i++) {
                float x0 = sign * (0.30f + 0.16f * i);
                m.tube(line(5, t -> {
                    Vector3f o = new Vector3f();
                    lifted(rear(), x0 + sign * 0.10f * (t < 0.5f ? t * 2 : 2 - t * 2), 0.91f - 0.18f * t, 0.030f, o);
                    return new float[]{o.x, o.y, o.z, 0.012f};
                }), 10, 6, 0xFFE0202A);
            }
        }
        pipe(m, 0.14f, 0.52f, -hl - 0.06f, 0.075f);
        pipe(m, -0.14f, 0.52f, -hl - 0.06f, 0.075f);
    }

    private void duchess(Mesh m, boolean paint) {
        if (paint) {
            for (int sign : new int[]{-1, 1}) {
                wing(m, sign, s.axleFront, new float[][]{{0.60f, 0.52f}, {0.58f, 0.74f}, {0.42f, 0.96f}, {0.10f, 1.08f}, {-0.25f, 1.02f}, {-0.50f, 0.80f}, {-0.66f, 0.56f}, {-0.84f, 0.42f}, {-0.98f, 0.40f}});
                wing(m, sign, s.axleRear, new float[][]{{0.74f, 0.40f}, {0.62f, 0.46f}, {0.52f, 0.70f}, {0.36f, 0.94f}, {0.08f, 1.07f}, {-0.24f, 1.04f}, {-0.50f, 0.86f}, {-0.66f, 0.64f}, {-0.76f, 0.50f}});
            }
            return;
        }
        for (int sign : new int[]{-1, 1}) {
            // Running board between the wings, with rubber strips.
            m.mat(MATTE).roundedBox(sign > 0 ? 0.76f : -1.16f, 0.36f, -0.98f, sign > 0 ? 1.16f : -0.76f, 0.40f, 1.28f, 0.015f, 2, 0xFF1D1C1E);
            m.mat(Material.CHROME).capsule(sign * 1.16f, 0.385f, -0.96f, sign * 1.16f, 0.385f, 1.26f, 0.014f, 8, CHROME);
            // Lamps on a bar beside the grille.
            float x = sign * 0.60f, y = 1.10f, z = 2.52f, r = 0.165f;
            m.mat(Material.CHROME).surface(28, 12, CHROME, (u, v, o) -> {
                double a = u * Math.PI * 2;
                float k = (float) Math.cos(v * Math.PI / 2);
                o.set(x + (float) Math.cos(a) * r * k, y + (float) Math.sin(a) * r * k, z - 0.30f * (float) Math.sin(v * Math.PI / 2));
            });
            roundLamp(m, x, y, z, r * 0.97f, CHROME);
            m.mat(Material.CHROME).capsule(x, y - 0.16f, z - 0.10f, x * 0.75f, 0.90f, z - 0.24f, 0.022f, 8, CHROME);
            // Horns.
            float hx = sign * 0.40f;
            m.surface(22, 9, 0xFFE2C27A, (u, v, o) -> {
                double a = u * Math.PI * 2;
                float k = 0.025f + 0.055f * v * v * v;
                o.set(hx + (float) Math.cos(a) * k, 0.86f + (float) Math.sin(a) * k, 2.45f + 0.28f * v);
            });
            // Louvres in the bonnet's side.
            m.mat(MATTE);
            for (int i = 0; i < 11; i++) {
                Vector3f o = new Vector3f();
                side(1.02f + i * 0.085f, 0.62f, sign, o);
                m.capsule(o.x + sign * 0.004f, o.y - 0.12f, o.z, o.x - sign * 0.004f, o.y + 0.12f, o.z, 0.013f, 6, 0xFF6F665A);
            }
            m.mat(Material.CHROME).tube(line(9, t -> {
                Vector3f o = new Vector3f();
                side(ease(-2.0f, 2.36f, t), 0.985f, sign, o);
                return new float[]{o.x, o.y, o.z, 0.010f};
            }), 26, 6, CHROME);
            m.mat(new Material(0f, 0.95f, 0.30f, 0f)).ellipsoid(sign * 0.66f, 0.80f, -2.42f, 0.055f, 0.055f, 0.05f, 16, 0xFFC4141C);
            m.mat(Material.CHROME).torusZ(sign * 0.66f, 0.80f, -2.43f, 0.058f, 0.010f, 24, 7, CHROME);
        }
        // The upright grille with its surround and the drop on top.
        m.mat(MATTE).surface(16, 10, 0xFF08080A, (u, v, o) -> {
            float x = (u * 2 - 1), h = 0.46f + 0.80f * v;
            o.set(x * (0.36f - 0.06f * (1 - v)) * (v > 0.8f ? (float) Math.sqrt(Math.max(0, 1 - sq((v - 0.8f) / 0.2f) * 0.75f)) : 1), h, 2.52f - 0.05f * x * x);
        });
        m.mat(Material.CHROME);
        for (int i = -7; i <= 7; i++) {
            float x = i * 0.044f, top = 1.25f - 0.13f * sq(i / 7f);
            m.capsule(x * 0.86f, 0.48f, 2.54f - 0.05f * sq(i / 7f), x, top, 2.54f - 0.05f * sq(i / 7f), 0.0075f, 6, CHROME);
        }
        m.tube(new float[][]{{-0.31f, 0.44f, 2.50f, 0.024f}, {-0.35f, 0.80f, 2.50f, 0.026f}, {-0.36f, 1.12f, 2.50f, 0.030f}, {-0.22f, 1.27f, 2.52f, 0.034f}, {0, 1.31f, 2.53f, 0.036f}, {0.22f, 1.27f, 2.52f, 0.034f}, {0.36f, 1.12f, 2.50f, 0.030f}, {0.35f, 0.80f, 2.50f, 0.026f}, {0.31f, 0.44f, 2.50f, 0.024f}}, 56, 10, CHROME);
        m.surface(18, 12, CHROME, (u, v, o) -> {
            double a = u * Math.PI * 2;
            float k = (float) Math.sin(v * Math.PI) * (1.25f - 0.75f * v) * 0.034f;
            o.set((float) Math.cos(a) * k, 1.34f + 0.12f * v, 2.53f + (float) Math.sin(a) * k);
        });
        bumper(m, 2.66f, 0.50f, 1.02f, 0.06f);
        bumper(m, -2.60f, 0.52f, 1.00f, -0.06f);
        plate(m, false, 0.30f, 0.03f);
        // Spare wheel on the tail.
        Mesh t = m.transformed(q -> q.translate(0, 0.96f, -2.50f).rotateY(PI / 2).scale(0.8f));
        tyre(t, 0.44f, 0.30f, 0.09f, 0, true);
        rim(t, 2, 0, 0.30f, 0.09f, CHROME);
    }

    private static void bumper(Mesh m, float z, float y, float half, float bow) {
        m.mat(Material.CHROME);
        for (int i = 0; i < 2; i++) {
            float dy = i * 0.075f;
            m.tube(new float[][]{{-half, y + dy, z - bow * 3f, 0.024f}, {-half * 0.7f, y + dy, z - bow, 0.026f}, {0, y + dy, z, 0.027f}, {half * 0.7f, y + dy, z - bow, 0.026f}, {half, y + dy, z - bow * 3f, 0.024f}}, 26, 8, CHROME);
        }
    }

    /** A free-standing wing sweeping over a wheel; its line runs from the front to the back as {z from the axle, y}. */
    private static void wing(Mesh m, int sign, float axle, float[][] line) {
        m.mat(PAINT).surface(48, 16, WHITE, (u, v, o) -> {
            float[] q = Mesh.spline(line, u);
            float x = v * 2 - 1, drop = (float) Math.pow(Math.abs(x), 3.2), flat = q[1] < 0.55f ? (0.55f - q[1]) / 0.15f : 0;
            float[] n = Mesh.spline(line, Math.min(1, u + 0.02f)), l = Mesh.spline(line, Math.max(0, u - 0.02f));
            float dz = n[0] - l[0], dy = n[1] - l[1], k = 0.10f * drop / Math.max(1e-4f, (float) Math.sqrt(dz * dz + dy * dy));
            // The edges turn in towards the wheel.
            o.set(sign * (0.905f + x * 0.275f), q[1] + dz * k * (1 - 0.6f * Math.min(1, flat)), axle + q[0] - dy * k);
        });
    }

    private void breaker(Mesh m, boolean paint) {
        if (paint) {
            // Power dome with two scoops.
            m.mat(PAINT);
            for (int sign : new int[]{-1, 1}) {
                blob(m, bonnet(), sign * 0.24f, 1.72f, 0.11f, 0.42f, 3, 0, 0.055f, WHITE);
            }
            m.tube(line(9, t -> {
                Vector3f o = new Vector3f();
                top(-hl * 0.965f, (t * 2 - 1) * 0.90f, o);
                return new float[]{o.x, o.y + 0.055f, o.z - 0.01f, 0.036f};
            }), 20, 8, WHITE);
            return;
        }
        // Two stripes over bonnet, roof and tail.
        m.mat(PAINT);
        for (int sign : new int[]{-1, 1}) {
            float a = sign * 0.05f, b = sign * 0.20f;
            float zc = s.cowl[2] + s.bowFront + 0.12f;
            patch(m, 5, 24, 0xFFF4F6FA, 0.004f, (u, v, o) -> top(ease(zc, hl * 0.985f, v), ease(a, b, u), o));
            patch(m, 5, 10, 0xFFF4F6FA, 0.004f, (u, v, o) -> top(ease(-hl * 0.985f, s.deck[2], v), ease(a, b, u), o));
            patch(m, 5, 14, 0xFFF4F6FA, 0.004f, (u, v, o) -> roofAt(0.5f + ease(a, b, u) * 0.72f, v, o));
            m.mat(MATTE);
            Vector3f q = new Vector3f();
            lifted(bonnet(), sign * 0.24f, 2.10f, 0.03f, q);
            m.ellipsoid(q.x, q.y, q.z, 0.10f, 0.022f, 0.035f, 14, DARK);
            m.mat(PAINT);
        }
        // One dark mouth holding four round lamps.
        m.mat(MATTE);
        blob(m, front(), 0, 0.66f, 0.80f, 0.21f, 7, 0, 0.014f, 0xFF060607);
        m.mat(Material.CHROME);
        frame(m, front(), 0, 0.66f, 0.81f, 0.22f, 7, 0.013f, CHROME);
        m.mat(BLACK);
        for (int i = 0; i < 5; i++) {
            float v = 0.51f + i * 0.075f;
            m.tube(line(5, t -> {
                Vector3f o = new Vector3f();
                lifted(front(), (t * 2 - 1) * 0.36f, v, 0.020f, o);
                return new float[]{o.x, o.y, o.z, 0.006f};
            }), 8, 5, 0xFF3A3D45);
        }
        Vector3f o = new Vector3f();
        for (int sign : new int[]{-1, 1}) {
            for (float x : new float[]{0.66f, 0.47f}) {
                lifted(front(), sign * x, 0.66f, 0.040f, o);
                roundLamp(m, o.x, o.y, o.z, 0.085f, CHROME);
            }
            pipe(m, sign * 0.62f, 0.33f, -hl - 0.03f, 0.055f);
            m.mat(new Material(0f, 0.95f, 0.30f, 0f));
            for (int i = 0; i < 3; i++) {
                blob(m, rear(), sign * (0.38f + 0.17f * i), 0.72f, 0.065f, 0.12f, 6, 0, 0.014f, 0xFFC4141C);
            }
        }
        m.mat(BLACK);
        blob(m, front(), 0, 0.18f, 0.72f, 0.12f, 6, 0, 0.012f, DARK);
        blade(m, true, 0.24f, 0.035f, 0.04f, DARK);
        plate(m, false, 0.40f, 0.012f);
    }

    private void summit(Mesh m, boolean paint) {
        if (paint) {
            return;
        }
        for (int sign : new int[]{-1, 1}) {
            // Square wheel arches, rails, ladder, step.
            for (int k = 0; k < 2; k++) {
                float axle = k == 0 ? s.axleFront : s.axleRear, r = s.wheelFront + 0.10f;
                m.mat(MATTE).tube(new float[][]{{sign * 1.14f, 0.50f, axle + r + 0.10f, 0.055f}, {sign * 1.17f, 0.86f, axle + r, 0.055f}, {sign * 1.18f, 1.15f, axle + r * 0.55f, 0.055f}, {sign * 1.18f, 1.18f, axle, 0.055f},
                        {sign * 1.18f, 1.15f, axle - r * 0.55f, 0.055f}, {sign * 1.17f, 0.86f, axle - r, 0.055f}, {sign * 1.14f, 0.50f, axle - r - 0.10f, 0.055f}}, 34, 8, 0xFF1B1C20);
            }
            m.capsule(sign * 1.16f, 0.46f, -0.72f, sign * 1.16f, 0.46f, 0.82f, 0.045f, 10, 0xFF1B1C20);
            m.mat(Material.STEEL).capsule(sign * 0.80f, 2.24f, 0.42f, sign * 0.80f, 2.24f, -2.05f, 0.022f, 8, 0xFF2B2D33);
            for (int i = 0; i < 4; i++) {
                m.capsule(sign * 0.80f, 2.12f, 0.35f - i * 0.78f, sign * 0.80f, 2.24f, 0.35f - i * 0.78f, 0.016f, 7, 0xFF2B2D33);
            }
            Vector3f o = new Vector3f();
            end(sign * 0.70f, 0.72f, true, o);
            roundLamp(m, o.x, o.y, o.z + 0.012f, 0.125f, 0xFF2B2D33);
            m.mat(new Material(0f, 0.9f, 0.25f, 0f)).ellipsoid(o.x + sign * 0.18f, o.y, o.z - 0.01f, 0.045f, 0.045f, 0.03f, 12, 0xFFFF9A2A);
            m.mat(new Material(0f, 0.95f, 0.30f, 0f));
            blob(m, rear(), sign * 0.86f, 0.62f, 0.055f, 0.17f, 8, 0, 0.018f, 0xFFC4141C);
        }
        for (int i = 0; i < 6; i++) {
            m.mat(Material.STEEL).capsule(-0.80f, 2.24f, 0.35f - i * 0.46f, 0.80f, 2.24f, 0.35f - i * 0.46f, 0.014f, 7, 0xFF2B2D33);
        }
        // Seven tall slots, bull bar with a winch, light bar.
        m.mat(BLACK);
        for (int i = -3; i <= 3; i++) {
            blob(m, front(), i * 0.115f, 0.70f, 0.034f, 0.19f, 5, 0, 0.010f, 0xFF060607);
        }
        m.mat(MATTE).roundedBox(-1.08f, 0.56f, 2.42f, 1.08f, 0.76f, 2.66f, 0.04f, 3, 0xFF1B1C20);
        m.mat(Material.STEEL).tube(new float[][]{{-0.62f, 0.74f, 2.62f, 0.032f}, {-0.60f, 1.10f, 2.64f, 0.032f}, {-0.45f, 1.28f, 2.60f, 0.032f}, {0, 1.30f, 2.60f, 0.032f}, {0.45f, 1.28f, 2.60f, 0.032f}, {0.60f, 1.10f, 2.64f, 0.032f}, {0.62f, 0.74f, 2.62f, 0.032f}}, 40, 9, 0xFF2B2D33);
        m.mat(BLACK).roundedBox(-0.62f, 2.20f, 0.44f, 0.62f, 2.31f, 0.54f, 0.02f, 3, DARK);
        m.mat(LAMP.withEmissive(0.45f));
        for (int i = 0; i < 8; i++) {
            m.box(-0.56f + i * 0.142f, 2.225f, 0.53f, -0.44f + i * 0.142f, 2.285f, 0.546f, 0xFFF3F6FF);
        }
        m.mat(MATTE).roundedBox(-1.06f, 0.56f, -2.62f, 1.06f, 0.72f, -2.42f, 0.035f, 3, 0xFF1B1C20);
        Mesh t = m.transformed(q -> q.translate(-0.10f, 1.16f, -2.58f).rotateY(PI / 2));
        tyre(t, 0.46f, 0.28f, 0.14f, 1, false);
        rim(t, 3, 8, 0.28f, 0.14f, 0xFF2B2D33);
        // Air pipe up the windscreen's edge.
        m.mat(MATTE).tube(new float[][]{{-1.10f, 1.12f, 1.05f, 0.045f}, {-1.10f, 1.42f, 0.98f, 0.045f}, {-1.04f, 1.80f, 0.80f, 0.045f}, {-1.02f, 2.14f, 0.68f, 0.045f}, {-1.02f, 2.26f, 0.72f, 0.06f}}, 22, 9, 0xFF141518);
    }

    private void pebble(Mesh m, boolean paint) {
        Vector3f o = new Vector3f();
        if (paint) {
            // Round housings that grow out of the wings.
            for (int sign : new int[]{-1, 1}) {
                end(sign * 0.66f, 0.80f, true, o);
                float x = o.x, y = o.y, z = o.z + 0.06f;
                m.surface(32, 14, WHITE, (u, v, q) -> {
                    double a = u * Math.PI * 2;
                    float k = (float) Math.sqrt(Math.max(0, 1 - Math.pow(v, 2.4))) * 0.165f;
                    q.set(x + (float) Math.cos(a) * k, y + (float) Math.sin(a) * k + 0.05f * v * v, z - 0.42f * v);
                });
            }
            return;
        }
        for (int sign : new int[]{-1, 1}) {
            end(sign * 0.66f, 0.80f, true, o);
            roundLamp(m, o.x, o.y, o.z + 0.062f, 0.150f, CHROME);
            m.mat(LAMP.withEmissive(0.35f));
            lifted(front(), sign * 0.70f, 0.30f, 0.01f, o);
            m.ellipsoid(o.x, o.y, o.z, 0.050f, 0.050f, 0.02f, 14, 0xFFF3F6FF);
            m.mat(new Material(0f, 0.95f, 0.30f, 0f));
            blob(m, rear(), sign * 0.80f, 0.70f, 0.085f, 0.17f, 4, 0, 0.022f, 0xFFC4141C);
            m.mat(Material.CHROME);
            frame(m, rear(), sign * 0.80f, 0.70f, 0.09f, 0.18f, 4, 0.010f, CHROME);
            // Chrome line along the belt.
            m.tube(line(9, t -> {
                Vector3f p = new Vector3f();
                side(ease(-1.45f, 1.30f, t), 0.985f, sign, p);
                return new float[]{p.x, p.y, p.z, 0.009f};
            }), 24, 6, CHROME);
        }
        m.mat(MATTE);
        blob(m, front(), 0, 0.42f, 0.44f, 0.17f, 3, 0, 0.012f, 0xFF060607);
        m.mat(Material.CHROME);
        frame(m, front(), 0, 0.42f, 0.45f, 0.18f, 3, 0.016f, CHROME);
        for (int i = 0; i < 3; i++) {
            float v = 0.33f + i * 0.09f;
            m.tube(line(5, t -> {
                Vector3f p = new Vector3f();
                lifted(front(), (t * 2 - 1) * 0.40f, v, 0.018f, p);
                return new float[]{p.x, p.y, p.z, 0.008f};
            }), 8, 5, CHROME);
        }
        plate(m, true, 0.12f, 0.02f);
        plate(m, false, 0.42f, 0.012f);
        pipe(m, 0.10f, 0.30f, -hl - 0.02f, 0.045f);
        pipe(m, -0.02f, 0.30f, -hl - 0.02f, 0.045f);
        // White stripes over the bonnet.
        m.mat(PAINT);
        for (int sign : new int[]{-1, 1}) {
            patch(m, 4, 18, 0xFFF7F8FA, 0.004f, (u, v, p) -> top(ease(s.cowl[2] + s.bowFront + 0.14f, hl * 0.97f, v), sign * ease(0.24f, 0.40f, u), p));
        }
    }
}
