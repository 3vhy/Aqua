package dev.aqua.client.design;

import dev.aqua.client.render.Anim;

/**
 * A value that follows its target like a damped spring: it keeps its speed when the target
 * changes halfway (a toggle flicked twice in a row reverses smoothly) and can overshoot a
 * little, which is what makes a motion feel physical rather than tweened.
 *
 * <p>Tuned by a {@link Motion} preset: {@code response} is the period of the undamped spring
 * (roughly how long the move takes) and {@code damping} the damping ratio (1 = no overshoot,
 * 0.7 = a small bounce). Steps once per rendered frame on the global frame clock, so any number
 * of reads per frame give the same value. With reduced animations on it jumps to the target.
 */
public final class Spring {
    /** Largest integration step, seconds: keeps the spring stable at any frame rate. */
    private static final float MAX_STEP = 1f / 240f;

    private float value;
    private float velocity;
    private float target;
    private Motion motion;
    private long lastFrame = -1;

    public Spring(float initial, Motion motion) {
        this.value = initial;
        this.target = initial;
        this.motion = motion;
    }

    public Spring(Motion motion) {
        this(0f, motion);
    }

    public Spring target(float t) {
        this.target = t;
        return this;
    }

    public Spring target(boolean on) {
        return target(on ? 1f : 0f);
    }

    public float target() {
        return target;
    }

    /** Jumps to {@code v} with no motion. */
    public Spring snap(float v) {
        value = v;
        target = v;
        velocity = 0f;
        return this;
    }

    public Spring motion(Motion m) {
        this.motion = m;
        return this;
    }

    /** Gives the value a push (units per second), e.g. from a flick of the mouse wheel. */
    public Spring impulse(float v) {
        velocity += v;
        return this;
    }

    public float velocity() {
        get();
        return velocity;
    }

    /** The current value; advances the spring the first time it is read in a frame. */
    public float get() {
        long f = Anim.frameId();
        if (f != lastFrame) {
            lastFrame = f;
            step(Anim.delta());
        }
        return value;
    }

    /** The value without advancing the spring. */
    public float peek() {
        return value;
    }

    /** {@link #peek()} clamped to 0..1. */
    public float get01Raw() {
        return Math.max(0f, Math.min(1f, value));
    }

    /** Like {@link #get()} but clamped to 0..1 (for alpha and progress, where overshoot must not show). */
    public float get01() {
        return Math.max(0f, Math.min(1f, get()));
    }

    public boolean settled() {
        get();
        return Math.abs(target - value) < 0.0005f && Math.abs(velocity) < 0.002f;
    }

    /** Advances by {@code dt} seconds (also used directly by tests and previews). */
    public void step(float dt) {
        if (Motion.reduced()) {
            value = target;
            velocity = 0f;
            return;
        }
        stepRaw(dt);
    }

    /** The physics alone, ignoring reduced animations (for plotting curves). */
    public void stepRaw(float dt) {
        float response = Math.max(0.016f, motion.response() * Motion.durationScale());
        float omega = (float) (2.0 * Math.PI / response);
        float k = omega * omega;
        float c = 2f * motion.damping() * omega;
        float remaining = Math.min(dt, 0.1f);
        while (remaining > 1e-6f) {
            float h = Math.min(MAX_STEP, remaining);
            // Semi-implicit Euler: stable for stiff springs at small steps.
            float accel = -k * (value - target) - c * velocity;
            velocity += accel * h;
            value += velocity * h;
            remaining -= h;
        }
        if (Math.abs(target - value) < 0.0002f && Math.abs(velocity) < 0.001f) {
            value = target;
            velocity = 0f;
        }
    }
}
