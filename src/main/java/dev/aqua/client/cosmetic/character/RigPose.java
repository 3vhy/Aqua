package dev.aqua.client.cosmetic.character;

/**
 * What a figure's own moving parts react to in one frame. The {@code drag} values follow the player
 * with a little delay and overshoot (see {@link Sway}), so tails, capes and ears swing naturally.
 */
public final class RigPose {
    /** Seconds, for idle movement. */
    public float t;
    /** Phase and strength (0..1) of the walk. */
    public float walk, stride;
    /** Head turned against the body and tilted, degrees. */
    public float headYaw, headPitch;
    /** Eyes: 0 open, 1 shut. */
    public float blink;
    /** Where the eyes wander to, -1..1. */
    public float lookX, lookY;
    /** Trailing behind: moving forwards, sideways, falling (positive) or rising, and turning (degrees). */
    public float dragBack, dragSide, dragUp, dragTurn;
    /** 0..1: gliding with an elytra, swimming, sitting, sneaking. */
    public float glide, swim, sit, sneak;

    /** Standing still at time t with nothing trailing (pictures and the first-person arm). */
    public static RigPose rest(float t) {
        RigPose p = new RigPose();
        p.idle(t, 0);
        return p;
    }

    /** Fills in time, blinking and wandering eyes. {@code seed} keeps figures out of step. */
    public void idle(float time, int seed) {
        t = time;
        float s = time + (seed & 15) * 1.7f;
        // A blink every few seconds, now and then a double one.
        int n = (int) Math.floor(s / 3.4f);
        float in = s - n * 3.4f - 1.2f - 1.1f * hash(n);
        blink = Math.max(lid(in), hash(n + 57) > 0.7f ? lid(in - 0.26f) : 0f);
        int g = (int) Math.floor(s / 2.3f);
        float k = Math.min(1f, (s - g * 2.3f) / 0.12f);
        lookX = mix(glance(g - 1), glance(g), k);
        lookY = mix(glance(g + 400), glance(g + 401), k) * 0.6f;
    }

    private static float glance(int n) {
        float h = hash(n);
        return h < 0.5f ? 0f : (h - 0.75f) * 4f;
    }

    private static float mix(float a, float b, float k) {
        return a + (b - a) * k;
    }

    private static float lid(float x) {
        return x < 0f || x > 0.2f ? 0f : (float) Math.sin(x / 0.2f * Math.PI);
    }

    private static float hash(int n) {
        double x = Math.sin(n * 127.1 + 311.7) * 43758.5453;
        return (float) (x - Math.floor(x));
    }

    /** A slow wave for idle movement: speed in turns per second. */
    public float wave(float speed, float offset) {
        return (float) Math.sin((t * speed + offset) * Math.PI * 2);
    }
}
