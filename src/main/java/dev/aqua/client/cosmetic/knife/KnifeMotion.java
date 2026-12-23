package dev.aqua.client.cosmetic.knife;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * How every knife is held and moves in first person: pulling it out, two swings, a stab and a long
 * inspect, written as tracks of keys that are joined by smooth curves. Pure maths, so the model viewer
 * can show a whole animation without the game.
 *
 * <p>Space: blocks in front of the camera (x right, y up, z towards you). The knife points along +y.
 */
public final class KnifeMotion {
    private KnifeMotion() {}

    // ------------------------------------------------------------------ channels

    /** Moves of hand and knife together. */
    public static final int X = 0, Y = 1, Z = 2, LEAN = 3, TILT = 4, TWIST = 5;
    /** Moves of the knife alone, around its pivot: spinning flat, end over end, rolling; thrown up; the hand open. */
    public static final int SPIN = 6, FLIP = 7, ROLL = 8, TOSS = 9, OPEN = 10;
    /** Folding parts, in degrees: the blade, and the loose handle of a butterfly knife. */
    public static final int FOLD = 11, FOLD2 = 12;
    public static final int CHANNELS = 13;
    private static final String[] NAMES = {"x", "y", "z", "lean", "tilt", "twist", "spin", "flip", "roll", "toss", "open", "fold", "fold2"};

    /** One animation: for every channel a list of (time 0..1, value) keys. Channels without keys stay at 0. */
    public static final class Clip {
        public final float seconds;
        private final float[][] times = new float[CHANNELS][];
        private final float[][] values = new float[CHANNELS][];
        private final float[][] slopes = new float[CHANNELS][];

        /** Keys as text: "time channel:value ... | time channel:value ...". A channel starts and ends at 0 unless told otherwise. */
        Clip(float seconds, String text) {
            this.seconds = seconds;
            java.util.List<java.util.List<float[]>> l = new java.util.ArrayList<>();
            for (int i = 0; i < CHANNELS; i++) {
                l.add(new java.util.ArrayList<>());
            }
            for (String key : text.split("\\|")) {
                String[] w = key.strip().split("\\s+");
                float t = Float.parseFloat(w[0]);
                for (int i = 1; i < w.length; i++) {
                    int c = w[i].indexOf(':');
                    l.get(channel(w[i].substring(0, c))).add(new float[]{t, Float.parseFloat(w[i].substring(c + 1))});
                }
            }
            for (int c = 0; c < CHANNELS; c++) {
                java.util.List<float[]> k = l.get(c);
                if (k.isEmpty()) {
                    continue;
                }
                k.sort(java.util.Comparator.comparing(a -> a[0]));
                if (k.getFirst()[0] > 0) {
                    k.addFirst(new float[]{0, 0});
                }
                if (k.getLast()[0] < 1) {
                    k.addLast(new float[]{1, 0});
                }
                int n = k.size();
                float[] t = times[c] = new float[n], v = values[c] = new float[n], m = slopes[c] = new float[n];
                for (int i = 0; i < n; i++) {
                    t[i] = k.get(i)[0];
                    v[i] = k.get(i)[1];
                }
                // Monotone curves: no swinging past a key that was not asked for, no stop at the ones in between.
                for (int i = 1; i < n - 1; i++) {
                    float a = (v[i] - v[i - 1]) / (t[i] - t[i - 1]), b = (v[i + 1] - v[i]) / (t[i + 1] - t[i]);
                    if (a * b > 0) {
                        float h0 = t[i] - t[i - 1], h1 = t[i + 1] - t[i], w1 = 2 * h1 + h0, w2 = h1 + 2 * h0;
                        m[i] = (w1 + w2) / (w1 / a + w2 / b);
                    }
                }
            }
        }

        private static int channel(String name) {
            for (int i = 0; i < CHANNELS; i++) {
                if (NAMES[i].equals(name)) {
                    return i;
                }
            }
            throw new IllegalArgumentException(name);
        }

        /** Writes the pose at time 0..1. */
        public void at(float time, float[] out) {
            float x = Math.max(0f, Math.min(1f, time));
            for (int c = 0; c < CHANNELS; c++) {
                float[] t = times[c];
                if (t == null) {
                    out[c] = 0;
                    continue;
                }
                int i = 0;
                while (i < t.length - 2 && x > t[i + 1]) {
                    i++;
                }
                float h = t[i + 1] - t[i], s = Math.max(0f, Math.min(1f, (x - t[i]) / h)), s2 = s * s, s3 = s2 * s;
                out[c] = (2 * s3 - 3 * s2 + 1) * values[c][i] + (s3 - 2 * s2 + s) * h * slopes[c][i] + (3 * s2 - 2 * s3) * values[c][i + 1] + (s3 - s2) * h * slopes[c][i + 1];
            }
        }
    }

    // ------------------------------------------------------------------ how each knife is held

    /**
     * @param x,y,z        where the hand is
     * @param lean         degrees the point leans to the left
     * @param tilt         degrees the point leans away from you
     * @param twist        turn around the blade: which side you see
     * @param scale        blocks per model unit
     * @param gripY        where the hand holds it, model units along the knife
     * @param pivotX,pivotY what it spins around
     */
    public record Hold(float x, float y, float z, float lean, float tilt, float twist, float scale, float gripX, float gripY, float pivotX, float pivotY,
                       Clip draw, Clip slashA, Clip slashB, Clip stab, Clip inspect) {}

    /** Without a flourish: just comes up. */
    public static final Clip RAISE = new Clip(0.28f, "0 y:-.55 | 1 y:0");

    // Comes up from below, a touch too far, and settles.
    private static final Clip DRAW = new Clip(0.62f, "0 x:.14 y:-.70 lean:-70 tilt:26 twist:-60 | .46 x:-.03 y:.045 lean:13 tilt:-7 twist:12 | .72 x:.004 y:-.012 lean:-3 tilt:1 twist:-2");

    private static final Clip SLASH_A = new Clip(0.44f, "0 x:0 | .14 x:.07 y:.07 z:.04 lean:-34 tilt:-14 twist:16 | .36 x:-.40 y:.03 z:-.08 lean:62 tilt:10 twist:44 | .50 x:-.52 y:-.13 z:-.05 lean:92 tilt:8 twist:50 | .74 x:-.18 y:-.16 z:0 lean:38 tilt:8 twist:18");
    private static final Clip SLASH_B = new Clip(0.44f, "0 x:0 | .18 x:-.40 y:.10 z:-.06 lean:58 tilt:4 twist:-24 | .40 x:.02 y:-.05 z:-.10 lean:-40 tilt:18 twist:-52 | .54 x:.13 y:-.17 z:-.05 lean:-62 tilt:14 twist:-46 | .78 x:.04 y:-.07 lean:-20 tilt:6 twist:-12");
    private static final Clip STAB = new Clip(0.60f, "0 x:0 | .20 x:.06 y:-.03 z:.16 lean:6 tilt:-16 twist:-24 | .38 x:-.26 y:.12 z:-.30 lean:16 tilt:30 twist:28 | .50 x:-.27 y:.12 z:-.32 lean:18 tilt:32 twist:30 | .76 x:-.06 y:.02 z:-.02 lean:4 tilt:8 twist:4");
    private static final Clip THRUST_A = new Clip(0.36f, "0 z:0 | .16 x:.04 y:-.02 z:.12 tilt:-10 | .40 x:-.24 y:.10 z:-.28 lean:4 tilt:28 twist:20 | .54 x:-.24 y:.09 z:-.26 lean:6 tilt:26 twist:20 | .80 x:-.04 y:.01 z:.02 tilt:4 twist:2");
    private static final Clip THRUST_B = new Clip(0.36f, "0 z:0 | .16 x:-.06 y:.05 z:.10 tilt:-10 lean:20 | .40 x:-.14 y:.16 z:-.26 lean:-14 tilt:30 twist:-26 | .54 x:-.13 y:.14 z:-.24 lean:-14 tilt:28 twist:-26 | .80 x:-.02 y:.02 z:.02 lean:-4 tilt:4 twist:-4");
    // Long blades: wider, a little slower, with weight at the end.
    private static final Clip SWEEP_A = new Clip(0.52f, "0 x:0 | .20 x:.10 y:.12 z:.06 lean:-52 tilt:-22 twist:12 | .42 x:-.34 y:.04 z:-.10 lean:58 tilt:12 twist:36 | .56 x:-.50 y:-.14 z:-.06 lean:104 tilt:10 twist:44 | .78 x:-.20 y:-.18 lean:46 tilt:10 twist:16");
    private static final Clip SWEEP_B = new Clip(0.52f, "0 x:0 | .22 x:-.44 y:.06 z:-.04 lean:84 tilt:0 twist:-30 | .44 x:-.04 y:.02 z:-.12 lean:-30 tilt:20 twist:-60 | .58 x:.12 y:-.14 z:-.06 lean:-66 tilt:14 twist:-50 | .80 x:.04 y:-.08 lean:-24 tilt:6 twist:-14");
    private static final Clip CLEAVE = new Clip(0.70f, "0 y:0 | .30 x:-.10 y:.26 z:.12 lean:-22 tilt:-46 twist:-10 | .48 x:-.24 y:.02 z:-.20 lean:4 tilt:36 twist:4 | .58 x:-.24 y:-.12 z:-.20 lean:6 tilt:46 twist:4 | .80 x:-.08 y:-.12 z:-.04 lean:2 tilt:22 twist:0");
    private static final Clip REAP_A = new Clip(0.62f, "0 x:0 | .24 x:.16 y:.10 z:.04 lean:-46 tilt:-10 twist:-34 | .46 x:-.26 y:.02 z:-.16 lean:56 tilt:26 twist:34 | .58 x:-.42 y:-.08 z:-.10 lean:84 tilt:28 twist:48 | .80 x:-.14 y:-.10 lean:30 tilt:8 twist:14");
    private static final Clip REAP_B = new Clip(0.62f, "0 x:0 | .24 x:-.36 y:.04 lean:66 tilt:4 twist:120 | .46 x:.02 y:.04 z:-.16 lean:-24 tilt:32 twist:150 | .58 x:.12 y:-.06 z:-.08 lean:-46 tilt:24 twist:140 | .80 x:.04 y:-.06 lean:-14 tilt:6 twist:50");

    // Lifts a knife in front of you; every inspect of a small knife starts and ends with this.
    private static final String UP = "0 x:0 y:0 z:0 | .11 x:-.21 y:.17 z:.06 | .86 x:-.21 y:.16 z:.06 | ";

    private static final Clip INSPECT_TOSS = new Clip(3.0f, UP + "0 lean:0 tilt:0 twist:0 | .13 lean:-14 tilt:-22 twist:12 | .31 lean:-4 tilt:-26 twist:34 | .40 lean:-20 tilt:-14 twist:0 | "
            + ".43 toss:0 flip:0 open:0 | .47 open:.75 toss:.03 | .555 toss:.21 | .64 toss:0 flip:-360 open:.7 | .67 open:0 lean:-16 tilt:-8 | .79 lean:-8 tilt:-22 twist:-140 | .90 lean:0 twist:-158 tilt:-22 | 1 flip:-360");
    private static final Clip INSPECT_SWORD = new Clip(3.1f, "0 x:0 y:0 z:0 | .14 x:-.28 y:.06 z:-.10 lean:-8 tilt:-26 twist:10 | .34 x:-.28 y:.08 z:-.10 lean:4 tilt:-28 twist:34 | .50 x:-.28 y:.07 z:-.10 lean:-4 tilt:-26 twist:-138 | .66 x:-.26 y:.07 z:-.10 lean:6 tilt:-26 twist:-160 | "
            + ".75 x:-.10 y:.10 z:-.06 lean:40 tilt:-10 twist:20 | .83 x:.02 y:-.02 z:-.12 lean:-44 tilt:26 twist:-30 | .92 x:.01 y:-.02 lean:-10 tilt:4 twist:-6");

    private static final Map<String, Hold> HOLDS = new HashMap<>();

    static {
        Clip karambitDraw = new Clip(0.95f, "0 x:.10 y:-.70 lean:-20 twist:-30 spin:-560 open:.8 | .34 y:.20 x:-.10 lean:10 twist:10 | .58 y:.18 lean:0 | .66 spin:14 open:.8 | .80 spin:0 open:0 y:-.012 lean:-5 twist:0 | .9 y:.002 lean:1");
        Clip karambitInspect = new Clip(3.2f, UP + "0 lean:0 tilt:0 twist:0 | .13 lean:-8 tilt:-20 twist:10 | .26 twist:30 lean:2 | .28 open:0 spin:0 toss:0 | .32 open:.85 | .35 y:.10 x:-.24 toss:.24 | .40 lean:-16 twist:-10 tilt:-12 | .62 spin:-1080 open:.85 lean:-10 y:.10 x:-.24 toss:.24 | .68 open:0 lean:-20 y:.17 x:-.21 toss:0 | "
                + ".77 lean:-6 twist:-138 tilt:-24 | .90 twist:-158 lean:4 tilt:-22 | 1 spin:-1080");
        put("KARAMBIT", hold(.43f, -.36f, -.82f, 34, 24, 160, .046f, .3f, -3.2f).pivot(1.15f, -8.0f).draw(karambitDraw).inspect(karambitInspect));

        Clip butterflyDraw = new Clip(1.05f, "0 x:.12 y:-.70 lean:-30 twist:-40 fold:180 fold2:180 open:.4 | .26 y:.05 x:-.04 lean:22 twist:10 fold:180 | .30 open:.6 | .46 fold:0 lean:-22 y:.02 fold2:180 | .60 lean:16 fold2:180 | .72 fold2:0 | .76 lean:-8 y:-.012 open:.5 twist:0 | .86 open:0 lean:3");
        Clip butterflyInspect = new Clip(3.4f, UP + "0 lean:0 tilt:0 twist:0 | .13 lean:-10 tilt:-18 twist:-20 open:.2 | .17 fold2:0 open:.65 | .25 fold2:180 fold:0 lean:14 | .33 fold:180 lean:-24 | .41 fold:360 lean:10 | .47 fold:540 lean:-22 | .53 fold:720 lean:12 fold2:180 | "
                + ".60 fold2:360 lean:-16 | .64 fold:720 open:.3 | .70 open:0 twist:-20 | .80 twist:-138 lean:-10 tilt:-20 | .90 twist:-156 lean:-2 | 1 fold:720 fold2:360");
        put("BUTTERFLY", hold(.42f, -.38f, -.80f, 26, 26, -24, .043f, 0, -4.8f).pivot(0, -4.8f).draw(butterflyDraw).inspect(butterflyInspect));

        Clip flipDraw = new Clip(0.78f, "0 x:.12 y:-.70 lean:-40 tilt:10 twist:-30 flip:-180 | .34 y:.06 x:-.03 lean:8 flip:-180 open:0 | .40 open:.7 | .56 toss:.10 | .70 flip:-360 toss:0 open:.6 y:.01 | .78 open:0 y:-.03 lean:-6 tilt:4 twist:0 | .90 y:.004 lean:1 | 1 flip:-360");
        put("BAYONET", hold(.42f, -.38f, -.82f, 26, 28, -28, .038f, 0, -3.6f).draw(flipDraw).inspect(INSPECT_TOSS));

        Clip rollInspect = new Clip(3.0f, UP + "0 lean:0 tilt:0 twist:0 | .13 lean:-10 tilt:-20 twist:14 | .24 lean:-4 twist:30 | .28 open:0 roll:0 | .32 open:.45 | .54 roll:900 open:.45 | .58 open:0 lean:-18 | .66 lean:44 tilt:-34 twist:-30 x:-.21 | .78 lean:50 tilt:-34 twist:-10 | .88 lean:10 tilt:-10 | 1 roll:1080 ");
        Clip rollDraw = new Clip(0.66f, "0 x:.12 y:-.70 lean:-50 tilt:30 roll:-540 open:.4 | .48 y:.05 x:-.04 z:-.10 lean:10 tilt:-4 | .64 roll:0 open:.4 z:-.06 | .76 open:0 y:-.01 lean:-3 z:0");
        put("STILETTO", hold(.42f, -.38f, -.82f, 24, 30, -30, .039f, 0, -3.8f).draw(rollDraw).attacks(THRUST_A, THRUST_B).inspect(rollInspect));

        Clip tantoDraw = new Clip(0.74f, "0 x:.12 y:-.70 lean:-20 spin:-180 | .32 y:.06 x:-.04 spin:-180 open:0 lean:14 | .40 open:.55 | .60 spin:-372 open:.55 | .70 open:0 spin:-360 lean:-8 y:-.015 | .86 lean:2 y:.002 | 1 spin:-360");
        Clip tantoInspect = new Clip(3.0f, UP + "0 lean:0 tilt:0 twist:0 | .13 lean:-10 tilt:-20 twist:12 | .28 twist:32 lean:0 | .36 twist:-10 open:0 spin:0 | .40 open:.6 | .43 y:.30 x:-.23 | .50 spin:-180 | .54 open:.1 spin:-184 lean:-26 | .60 open:.1 spin:-180 | .66 y:.29 x:-.23 | .75 y:.17 x:-.21 | .63 open:.6 | .72 spin:-360 open:.5 | .75 open:0 lean:-14 | .84 twist:-140 tilt:-22 lean:-8 | .92 twist:-154 lean:0 | 1 spin:-360");
        put("TANTO", hold(.42f, -.38f, -.82f, 26, 28, -26, .042f, 0, -3.8f).draw(tantoDraw).inspect(tantoInspect));

        Clip kunaiDraw = new Clip(0.80f, "0 x:.10 y:-.70 lean:-20 spin:-740 open:.75 | .36 y:.20 x:-.08 lean:10 | .62 spin:12 open:.75 y:.17 x:-.06 | .74 spin:0 open:0 y:-.012 lean:-5 | .88 lean:1");
        Clip kunaiInspect = new Clip(3.0f, UP + "0 lean:0 tilt:0 twist:0 | .13 lean:-10 tilt:-22 twist:10 | .24 twist:30 lean:-2 | .27 open:0 spin:0 | .31 open:.8 lean:-12 twist:-10 | .35 y:.27 x:-.24 | .60 spin:-1440 open:.8 y:.27 x:-.24 | .66 open:0 lean:-22 y:.17 x:-.21 | .72 lean:-14 | .82 twist:-140 tilt:-22 lean:-6 | .91 twist:-156 lean:2 | 1 spin:-1440");
        put("KUNAI", hold(.42f, -.38f, -.82f, 26, 28, -26, .042f, 0, -3.4f).pivot(0, -8.1f).draw(kunaiDraw).attacks(THRUST_A, SLASH_B).inspect(kunaiInspect));

        Clip switchDraw = new Clip(0.82f, "0 x:.12 y:-.70 lean:-40 twist:-30 fold:180 | .36 y:.05 x:-.03 lean:16 twist:16 fold:180 | .44 lean:20 fold:180 | .56 fold:-8 lean:-16 y:.0 | .63 fold:3 | .68 fold:0 lean:4 twist:-3 | .84 lean:-1");
        Clip switchInspect = new Clip(3.0f, UP + "0 lean:0 tilt:0 twist:0 fold:0 | .13 lean:-10 tilt:-20 twist:18 | .22 fold:0 lean:-6 twist:28 open:0 | .28 open:.35 | .36 fold:180 lean:-4 open:.2 | .42 twist:40 open:0 | .52 twist:-30 lean:10 fold:180 | .575 fold:-9 lean:-26 | .61 fold:3 | .64 fold:0 lean:-12 | .78 twist:-138 tilt:-22 lean:-8 | .90 twist:-156 lean:0");
        put("SWITCH", hold(.42f, -.38f, -.82f, 26, 28, -24, .044f, 0, -5.4f).draw(switchDraw).attacks(THRUST_A, SLASH_B).inspect(switchInspect));

        Clip bowieInspect = new Clip(3.0f, UP + "0 lean:0 tilt:0 twist:0 | .13 lean:-12 tilt:-20 twist:12 | .30 lean:0 twist:32 | .40 twist:-10 lean:-8 | .43 toss:0 spin:0 open:0 | .47 open:.75 toss:.03 | .56 toss:.20 | .66 toss:0 spin:-720 open:.7 | .69 open:0 lean:-22 | .76 lean:-14 | .83 twist:-140 tilt:-22 lean:-6 | .92 twist:-156 lean:2 | 1 spin:-720");
        put("BOWIE", hold(.42f, -.38f, -.82f, 26, 28, -28, .042f, .1f, -3.8f).draw(flipDraw).inspect(bowieInspect));
        put("KUKRI", hold(.44f, -.38f, -.84f, 30, 26, 154, .040f, 0, -3.6f).draw(DRAW).attacks(SWEEP_A, SWEEP_B).stab(CLEAVE).inspect(bowieInspect));

        // Long blades.
        Clip swordDraw = new Clip(0.72f, "0 x:.16 y:-.90 lean:-60 tilt:10 twist:-160 | .46 x:-.04 y:.05 lean:14 tilt:-10 twist:14 | .72 x:.004 y:-.014 lean:-4 tilt:2 twist:-3 | .88 lean:1");
        for (String id : new String[]{"FROST", "SUN", "VOID", "THORN", "FANG"}) {
            put(id, hold(.46f, -.42f, -.90f, 22, 24, id.equals("FANG") || id.equals("VOID") ? 158 : -30, .036f, 0, -3.8f).draw(swordDraw).attacks(SWEEP_A, SWEEP_B).inspect(INSPECT_SWORD));
        }
        // Out of an unseen sheath: drawn across, then up into guard.
        Clip katanaDraw = new Clip(0.92f, "0 x:-.46 y:-.62 lean:74 tilt:4 twist:40 | .22 x:-.40 y:-.12 lean:78 tilt:4 | .42 x:.10 y:.04 z:-.04 lean:66 tilt:10 twist:20 | .60 x:.06 y:.10 lean:-26 tilt:18 twist:-10 | .78 x:0 y:-.015 lean:-5 tilt:0 twist:0 | .9 lean:1");
        Clip katanaInspect = new Clip(3.2f, "0 x:0 y:0 z:0 | .15 x:.02 y:.20 z:-.08 lean:50 tilt:-20 twist:10 | .34 x:.02 y:.22 z:-.08 lean:42 tilt:-22 twist:32 | .50 x:.02 y:.21 z:-.08 lean:50 tilt:-22 twist:-138 | .65 x:.02 y:.21 z:-.08 lean:42 tilt:-22 twist:-158 | "
                + ".74 x:-.06 y:.16 lean:10 tilt:-20 twist:30 | .80 x:.08 y:-.08 z:-.10 lean:-62 tilt:30 twist:-20 | .85 x:.08 y:-.09 z:-.08 lean:-60 tilt:28 twist:-18 | .94 x:.01 lean:-8 tilt:3 y:-.01");
        put("KATANA", hold(.46f, -.42f, -.92f, 24, 26, 156, .037f, 0, -4.2f).draw(katanaDraw).attacks(SWEEP_A, SWEEP_B).inspect(katanaInspect));

        Clip greatDraw = new Clip(0.98f, "0 x:.20 y:-1.0 lean:-70 tilt:0 twist:-60 | .40 x:-.05 y:.10 z:.04 lean:18 tilt:-24 twist:12 | .60 x:.01 y:-.06 lean:-5 tilt:14 twist:-3 | .78 y:.012 tilt:-3 lean:1 twist:0");
        put("GREATSWORD", hold(.48f, -.44f, -.98f, 20, 24, -32, .038f, 0, -4.4f).draw(greatDraw).attacks(SWEEP_A, SWEEP_B).stab(CLEAVE).inspect(INSPECT_SWORD));

        Clip scytheDraw = new Clip(1.10f, "0 x:.40 y:-1.1 lean:-70 tilt:10 roll:-360 open:.35 | .40 x:-.04 y:.06 lean:12 tilt:-10 roll:-70 | .60 x:-.02 y:.05 lean:4 roll:8 open:.35 | .68 open:0 roll:0 | .74 y:-.05 lean:-3 tilt:7 twist:0 | .88 y:.008 tilt:-1");
        Clip scytheInspect = new Clip(3.3f, "0 x:0 y:0 z:0 | .14 x:-.20 y:-.02 z:-.20 lean:-14 tilt:-14 twist:-46 | .30 x:-.20 y:0 z:-.20 lean:-10 tilt:-16 twist:-58 | .33 roll:0 open:0 | .37 open:.4 | .42 twist:-20 | .66 x:-.18 y:.02 z:-.20 lean:-12 tilt:-12 twist:-14 roll:720 open:.4 | .70 open:0 | .82 x:.02 y:.07 lean:-14 tilt:-16 twist:0 | .89 y:-.06 tilt:7 lean:2 | .95 y:.006 | 1 roll:720");
        put("SCYTHE", hold(.50f, -.34f, -1.12f, 8, 14, -24, .036f, 0, -1.0f).draw(scytheDraw).attacks(REAP_A, REAP_B).stab(CLEAVE).inspect(scytheInspect));
    }

    private static final class Build {
        float x, y, z, lean, tilt, twist, scale, gx, gy, px, py;
        Clip draw = DRAW, a = SLASH_A, b = SLASH_B, stab = STAB, inspect = INSPECT_TOSS;

        Build pivot(float x, float y) {
            px = x;
            py = y;
            return this;
        }

        Build draw(Clip c) {
            draw = c;
            return this;
        }

        Build attacks(Clip a, Clip b) {
            this.a = a;
            this.b = b;
            return this;
        }

        Build stab(Clip c) {
            stab = c;
            return this;
        }

        Build inspect(Clip c) {
            inspect = c;
            return this;
        }
    }

    private static Build hold(float x, float y, float z, float lean, float tilt, float twist, float scale, float gx, float gy) {
        Build b = new Build();
        b.x = x;
        b.y = y;
        b.z = z;
        b.lean = lean;
        b.tilt = tilt;
        b.twist = twist;
        b.scale = scale;
        b.gx = b.px = gx;
        b.gy = b.py = gy;
        return b;
    }

    private static void put(String id, Build b) {
        HOLDS.put(id, new Hold(b.x, b.y, b.z, b.lean, b.tilt, b.twist, b.scale, b.gx, b.gy, b.px, b.py, b.draw, b.a, b.b, b.stab, b.inspect));
    }

    /** How the knife with this name ({@code Knives.Type}) is held. */
    public static Hold of(String type) {
        return HOLDS.get(type);
    }

    // ------------------------------------------------------------------ poses


    private static float rad(float deg) {
        return (float) Math.toRadians(deg);
    }

    /**
     * Turns a pose into the places of the hand and the knife, both in model units (the grip runs along y).
     *
     * @param p    channels
     * @param size the player's own size setting
     * @param hand,knife receive the matrices, on top of the camera's
     */
    public static void place(Hold h, float[] p, float size, Matrix4f hand, Matrix4f knife) {
        float s = h.scale * size;
        hand.identity().translate(h.x + p[X], h.y + p[Y], h.z + p[Z]).rotateZ(rad(h.lean + p[LEAN])).rotateX(rad(-h.tilt - p[TILT])).rotateY(rad(h.twist + p[TWIST])).scale(s)
                .translate(-h.gripX, -h.gripY, 0);
        knife.identity().translate(0, p[TOSS], 0).mul(hand).translate(h.pivotX, h.pivotY, 0).rotateZ(rad(p[SPIN])).rotateX(rad(p[FLIP])).rotateY(rad(p[ROLL])).translate(-h.pivotX, -h.pivotY, 0);
    }

    /** Size of the arm against the game's own model, and how much longer it is, so that its end stays out of view. */
    private static final float ARM = 0.62f, ARM_LONG = 1.5f, ARM_LONGEST = 2.4f;

    /**
     * Where the player's own blocky arm goes with {@link #place}: the grip runs through its end, and the
     * arm always comes from the elbow, out of view at the lower right.
     *
     * @param hand from {@link #place}
     * @param slim the narrow arm of some skins
     * @param arm  receives the matrix; it takes the space of the right arm's model part (blocks, y towards
     *             the hand, origin at the shoulder)
     */
    public static void arm(Hold h, float[] p, Matrix4f hand, boolean slim, Matrix4f arm) {
        Vector3f grip = hand.transformPosition(new Vector3f(h.gripX, h.gripY, 0));
        Vector3f y = new Vector3f(h.x + 0.40f + 0.45f * p[X], h.y - (h.z < -1 ? 0.62f : 0.34f) + 0.6f * p[Y], h.z + 0.62f + 0.6f * p[Z]).sub(grip).normalize().negate();
        // Just long enough to leave the picture at the bottom, whatever the pose.
        float shown = (0.8f * grip.z - grip.y) / Math.min(-0.05f, -y.y + 0.8f * y.z);
        float longer = Math.max(ARM_LONG, Math.min(ARM_LONGEST, shown / (ARM * 9.5f / 16f)));
        // The arm turns with the grip; where the two point the same way, a fixed direction takes over.
        Vector3f z = hand.transformDirection(new Vector3f(0, 1, 0)).normalize();
        z.fma(-z.dot(y), y);
        Vector3f steady = new Vector3f(0, 1, 0).fma(-y.y, y).normalize();
        z.fma(0.25f, steady).normalize().negate();
        Vector3f x = y.cross(z, new Vector3f());
        arm.set(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, grip.x, grip.y, grip.z, 1)
                .scale(ARM, ARM * longer, ARM).translate((slim ? 0.5f : 1f) / 16f, -(10f - 2.2f / longer) / 16f, 0);
    }

    /** From pose a to b, k = 0..1. Turns take the short way round. */
    public static void blend(float[] a, float[] b, float k, float[] out) {
        for (int i = 0; i < CHANNELS; i++) {
            float from = a[i];
            if (i >= SPIN && i <= ROLL || i >= FOLD || i == TWIST) {
                from = b[i] + turn(from - b[i]);
            }
            out[i] = from + (b[i] - from) * k;
        }
    }

    private static float turn(float d) {
        float t = d % 360f;
        return t > 180 ? t - 360 : t < -180 ? t + 360 : t;
    }

    /** How far the butterfly knife stands from fully open in this pose, 0..1. */
    public static float open(float[] p) {
        return Math.max(Math.abs(turn(p[FOLD2])) / 180f, Math.abs(turn(p[FOLD])) / 180f);
    }
}
