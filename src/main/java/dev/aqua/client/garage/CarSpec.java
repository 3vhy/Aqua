package dev.aqua.client.garage;

/**
 * The measures one car is modelled from. Lengths are blocks; x points to the driver's left, y up and z forward.
 * Curves are {z, value} pairs from the tail to the nose.
 */
final class CarSpec {
    /** Length, half width and how square its outline is seen from above (2 = round, 6 = a box). */
    float length = 5.2f, half = 1.12f, square = 4f;
    /** Height of the lower edge. */
    float floor = 0.26f;
    /** Height of the edge between side and bonnet, along the car. */
    float[][] shoulder;
    /** How much higher the middle of bonnet and tail is than that edge. */
    float[][] crown;
    /** Width along the car as a share of the outline. */
    float[][] taper = {{-3, 1}, {3, 1}};
    /** Wheels stand free under wings of their own. */
    boolean wings;
    /** How far the wings bulge over the wheels. */
    float flareFront = 0.05f, flareRear = 0.07f;
    float axleFront = 1.6f, axleRear = -1.5f, wheelFront = 0.41f, wheelRear = 0.43f, tyre = 0.30f;
    /** How far the nose and the tail lean back from the bumper upwards. */
    float noseLean = 0.22f, tailLean = 0.12f;
    /** How much the sides lean in at the top. */
    float tumble = 0.07f;
    /** Cabin corners {x, y, z} on the left: foot of the windscreen, its top, top of the rear window, its foot. */
    float[] cowl, header, rearHeader, deck;
    /** Bulge of windscreen, side windows and rear window. */
    float bowFront = 0.16f, bowSide = 0.05f, bowRear = 0.10f, roofCrown = 0.06f;
    /** Door along the car, and the pillar behind it as shares of the side window. */
    float doorRear = -0.62f, doorFront = 0.95f, pillar = 0.62f, pillarWide = 0.05f;
    boolean scissor;
    boolean blackRoof;
    boolean quarterGlass = true;
    /** Where the driver's hips are, and the middle of the steering wheel. */
    float[] seat = {0.44f, 0.36f, -0.35f}, wheel = {0.44f, 0.86f, 0.36f};
    int spokes = 10;
    /** 0 split spokes, 1 star, 2 steel disc with chrome cap, 3 deep off-road, 4 wire. */
    int rim = 0;
    int rimColour = 0xFFB9BEC8, caliper = 0xFFD22A2A, leather = 0xFF1B1C22, trim = 0xFF8A5A34, stitch = 0xFFE0E2EA;
    boolean whitewall;
    int paint = 0xFFE9EDF2;
    /** Which face it wears; see {@link CarBuilder}. */
    String face = "lagoon";

    static float at(float[][] c, float z) {
        int n = c.length;
        if (z <= c[0][0]) {
            return c[0][1];
        }
        if (z >= c[n - 1][0]) {
            return c[n - 1][1];
        }
        int i = 0;
        while (z > c[i + 1][0]) {
            i++;
        }
        float h = c[i + 1][0] - c[i][0], t = (z - c[i][0]) / h;
        float m0 = slope(c, i) * h, m1 = slope(c, i + 1) * h, t2 = t * t, t3 = t2 * t;
        return (2 * t3 - 3 * t2 + 1) * c[i][1] + (t3 - 2 * t2 + t) * m0 + (3 * t2 - 2 * t3) * c[i + 1][1] + (t3 - t2) * m1;
    }

    /** Slopes that never overshoot. */
    private static float slope(float[][] c, int i) {
        if (i == 0 || i == c.length - 1) {
            return 0;
        }
        float a = (c[i][1] - c[i - 1][1]) / (c[i][0] - c[i - 1][0]), b = (c[i + 1][1] - c[i][1]) / (c[i + 1][0] - c[i][0]);
        return a * b <= 0 ? 0 : 2 * a * b / (a + b);
    }

    // ------------------------------------------------------------------ the six cars

    /** A round rear-engined coupe. */
    static CarSpec lagoon() {
        CarSpec s = new CarSpec();
        s.length = 5.25f;
        s.half = 1.13f;
        s.square = 3.3f;
        s.shoulder = new float[][]{{-2.62f, 0.80f}, {-2.2f, 0.96f}, {-1.5f, 1.05f}, {-0.6f, 0.99f}, {0.5f, 0.97f}, {1.6f, 1.00f}, {2.2f, 0.86f}, {2.62f, 0.62f}};
        s.crown = new float[][]{{-2.62f, 0.10f}, {-1.9f, 0.10f}, {-1.0f, 0.08f}, {0.8f, 0.04f}, {1.6f, -0.06f}, {2.2f, -0.02f}, {2.62f, 0.03f}};
        s.flareRear = 0.10f;
        s.axleFront = 1.62f;
        s.axleRear = -1.52f;
        s.noseLean = 0.30f;
        s.tailLean = 0.22f;
        s.cowl = new float[]{0.90f, 0.99f, 1.12f};
        s.header = new float[]{0.66f, 1.60f, 0.26f};
        s.rearHeader = new float[]{0.62f, 1.56f, -0.72f};
        s.deck = new float[]{0.66f, 1.12f, -2.02f};
        s.doorRear = -0.66f;
        s.pillar = 0.55f;
        s.rim = 0;
        return s;
    }

    /** A low wedge with a big wing and doors that open upwards. */
    static CarSpec riptide() {
        CarSpec s = new CarSpec();
        s.length = 5.5f;
        s.half = 1.24f;
        s.square = 4.6f;
        s.floor = 0.22f;
        s.shoulder = new float[][]{{-2.75f, 0.94f}, {-1.9f, 1.06f}, {-1.3f, 1.08f}, {-0.4f, 0.96f}, {0.7f, 0.87f}, {1.6f, 0.94f}, {2.05f, 0.84f}, {2.4f, 0.64f}, {2.75f, 0.44f}};
        s.crown = new float[][]{{-2.75f, 0.04f}, {-1.5f, 0.10f}, {0.4f, 0.10f}, {1.2f, 0.03f}, {1.7f, -0.07f}, {2.75f, 0.0f}};
        s.flareFront = 0.07f;
        s.flareRear = 0.10f;
        s.axleFront = 1.70f;
        s.axleRear = -1.62f;
        s.wheelRear = 0.45f;
        s.wheelFront = 0.39f;
        s.noseLean = 0.12f;
        s.tailLean = 0.18f;
        s.tumble = 0.12f;
        s.cowl = new float[]{0.92f, 0.92f, 1.42f};
        s.header = new float[]{0.60f, 1.44f, 0.18f};
        s.rearHeader = new float[]{0.56f, 1.42f, -0.55f};
        s.deck = new float[]{0.70f, 1.12f, -1.55f};
        s.bowFront = 0.12f;
        s.doorRear = -0.55f;
        s.doorFront = 0.98f;
        s.pillar = 0.60f;
        s.pillarWide = 0.08f;
        s.quarterGlass = false;
        s.scissor = true;
        s.seat = new float[]{0.42f, 0.26f, -0.35f};
        s.wheel = new float[]{0.42f, 0.76f, 0.36f};
        s.rim = 1;
        s.spokes = 5;
        s.rimColour = 0xFF202228;
        s.caliper = 0xFFFFB21E;
        s.stitch = 0xFFFF8A2A;
        s.trim = 0xFF2A2C33;
        s.paint = 0xFFF26A12;
        s.face = "riptide";
        return s;
    }

    /** A pre-war tourer: long bonnet, separate wings, lots of chrome. */
    static CarSpec duchess() {
        CarSpec s = new CarSpec();
        s.length = 5.0f;
        s.half = 0.80f;
        s.square = 5.5f;
        s.floor = 0.42f;
        s.shoulder = new float[][]{{-2.5f, 0.86f}, {-2.0f, 1.06f}, {-1.2f, 1.14f}, {0f, 1.12f}, {0.9f, 1.12f}, {2.0f, 1.10f}, {2.5f, 1.08f}};
        s.crown = new float[][]{{-2.5f, 0.10f}, {-1.4f, 0.16f}, {0.7f, 0.16f}, {2.5f, 0.17f}};
        s.flareFront = 0;
        s.flareRear = 0;
        s.axleFront = 1.95f;
        s.axleRear = -1.55f;
        s.wheelFront = s.wheelRear = 0.47f;
        s.tyre = 0.22f;
        s.noseLean = 0.06f;
        s.tailLean = 0.36f;
        s.tumble = 0.05f;
        s.cowl = new float[]{0.70f, 1.18f, 0.72f};
        s.header = new float[]{0.62f, 1.74f, 0.44f};
        s.rearHeader = new float[]{0.58f, 1.72f, -0.98f};
        s.deck = new float[]{0.56f, 1.22f, -1.62f};
        s.bowFront = 0.05f;
        s.doorRear = -0.72f;
        s.doorFront = 0.66f;
        s.pillar = 0.66f;
        s.blackRoof = true;
        s.seat = new float[]{0.36f, 0.56f, -0.52f};
        s.wheel = new float[]{0.36f, 1.04f, 0.18f};
        s.rim = 4;
        s.rimColour = 0xFFD9DCE2;
        s.whitewall = true;
        s.leather = 0xFF6B2A22;
        s.trim = 0xFF7A4A26;
        s.caliper = 0xFF555860;
        s.paint = 0xFFEFE3C6;
        s.taper = new float[][]{{-2.5f, 0.90f}, {-1f, 1}, {0.5f, 1}, {1.2f, 0.86f}, {2.5f, 0.54f}};
        s.wings = true;
        s.face = "duchess";
        return s;
    }

    /** A broad muscle car with stripes. */
    static CarSpec breaker() {
        CarSpec s = new CarSpec();
        s.length = 5.6f;
        s.half = 1.17f;
        s.square = 6f;
        s.floor = 0.27f;
        s.shoulder = new float[][]{{-2.8f, 0.98f}, {-2.3f, 1.06f}, {-1.5f, 1.07f}, {-0.5f, 1.00f}, {0.9f, 1.00f}, {1.8f, 1.02f}, {2.5f, 0.98f}, {2.8f, 0.92f}};
        s.crown = new float[][]{{-2.8f, 0.04f}, {-1.2f, 0.05f}, {0.9f, 0.10f}, {2.0f, 0.10f}, {2.8f, 0.04f}};
        s.flareFront = 0.06f;
        s.flareRear = 0.08f;
        s.axleFront = 1.82f;
        s.axleRear = -1.58f;
        s.wheelFront = s.wheelRear = 0.44f;
        s.tyre = 0.33f;
        s.noseLean = 0.02f;
        s.tailLean = 0.08f;
        s.cowl = new float[]{0.94f, 1.06f, 0.92f};
        s.header = new float[]{0.72f, 1.62f, 0.18f};
        s.rearHeader = new float[]{0.70f, 1.58f, -0.86f};
        s.deck = new float[]{0.80f, 1.10f, -1.98f};
        s.doorRear = -0.74f;
        s.doorFront = 0.88f;
        s.pillar = 0.60f;
        s.pillarWide = 0.07f;
        s.rim = 1;
        s.spokes = 6;
        s.rimColour = 0xFF9BA0AA;
        s.paint = 0xFF1E56D8;
        s.stitch = 0xFF6FA2FF;
        s.face = "breaker";
        return s;
    }

    /** A square off-roader. */
    static CarSpec summit() {
        CarSpec s = new CarSpec();
        s.length = 4.9f;
        s.half = 1.12f;
        s.square = 9f;
        s.floor = 0.52f;
        s.shoulder = new float[][]{{-2.45f, 1.36f}, {-0.5f, 1.36f}, {0.9f, 1.36f}, {2.45f, 1.32f}};
        s.crown = new float[][]{{-2.45f, 0.02f}, {0.8f, 0.05f}, {2.45f, 0.05f}};
        s.flareFront = s.flareRear = 0f;
        s.axleFront = 1.52f;
        s.axleRear = -1.42f;
        s.wheelFront = s.wheelRear = 0.52f;
        s.tyre = 0.34f;
        s.noseLean = 0.02f;
        s.tailLean = 0.01f;
        s.tumble = 0.03f;
        s.cowl = new float[]{0.98f, 1.40f, 0.86f};
        s.header = new float[]{0.92f, 2.10f, 0.60f};
        s.rearHeader = new float[]{0.92f, 2.10f, -2.18f};
        s.deck = new float[]{1.02f, 1.40f, -2.34f};
        s.bowFront = 0.04f;
        s.bowSide = 0.02f;
        s.bowRear = 0.02f;
        s.roofCrown = 0.04f;
        s.doorRear = -0.42f;
        s.doorFront = 0.82f;
        s.pillar = 0.42f;
        s.pillarWide = 0.05f;
        s.blackRoof = true;
        s.seat = new float[]{0.46f, 0.84f, -0.20f};
        s.wheel = new float[]{0.46f, 1.32f, 0.44f};
        s.rim = 3;
        s.spokes = 8;
        s.rimColour = 0xFF2B2D33;
        s.leather = 0xFF3A322A;
        s.caliper = 0xFF44474F;
        s.paint = 0xFF5B7150;
        s.face = "summit";
        return s;
    }

    /** A small round city car. */
    static CarSpec pebble() {
        CarSpec s = new CarSpec();
        s.length = 3.9f;
        s.half = 0.98f;
        s.square = 3.6f;
        s.floor = 0.27f;
        s.shoulder = new float[][]{{-1.95f, 1.04f}, {-1.4f, 1.12f}, {-0.4f, 1.08f}, {0.8f, 1.06f}, {1.4f, 1.00f}, {1.95f, 0.80f}};
        s.crown = new float[][]{{-1.95f, 0.05f}, {0.7f, 0.08f}, {1.4f, 0.06f}, {1.95f, 0.05f}};
        s.flareFront = 0.05f;
        s.flareRear = 0.05f;
        s.axleFront = 1.22f;
        s.axleRear = -1.22f;
        s.wheelFront = s.wheelRear = 0.36f;
        s.tyre = 0.24f;
        s.noseLean = 0.18f;
        s.tailLean = 0.06f;
        s.cowl = new float[]{0.82f, 1.12f, 0.92f};
        s.header = new float[]{0.70f, 1.72f, 0.34f};
        s.rearHeader = new float[]{0.68f, 1.68f, -1.22f};
        s.deck = new float[]{0.76f, 1.16f, -1.70f};
        s.doorRear = -0.58f;
        s.doorFront = 0.78f;
        s.pillar = 0.60f;
        s.pillarWide = 0.05f;
        s.blackRoof = true;
        s.seat = new float[]{0.38f, 0.42f, -0.34f};
        s.wheel = new float[]{0.38f, 0.94f, 0.28f};
        s.rim = 0;
        s.spokes = 7;
        s.rimColour = 0xFFF2F4F8;
        s.leather = 0xFF2A2C35;
        s.stitch = 0xFFFFD34A;
        s.paint = 0xFFF5C518;
        s.face = "pebble";
        return s;
    }
}
