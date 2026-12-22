package dev.aqua.client.phone.ui;

import dev.aqua.client.design.Motion;

/** A vertically scrolling area with momentum and soft ends. */
public final class Scroll {
    float pos;
    float velocity;
    float wheel;
    float content;
    float view;
    boolean held;
    float x, y, w, h;

    public float offset() {
        return pos;
    }

    /** Height of the visible part. */
    public float view() {
        return view;
    }

    public void toTop() {
        pos = velocity = wheel = 0;
    }

    public void to(float p) {
        pos = p;
        velocity = wheel = 0;
    }

    public boolean atEnd() {
        return pos >= max() - 1;
    }

    float max() {
        return Math.max(0, content - view);
    }

    void drag(float dy, float dt) {
        float over = pos < 0 ? -pos : pos > max() ? pos - max() : 0;
        pos -= dy * (over > 0 ? Math.max(0.12f, 0.5f - over / 300) : 1);
        if (dt > 0.001f) {
            velocity = velocity * 0.6f - dy / dt * 0.4f;
        }
        wheel = 0;
    }

    void push(float dy) {
        wheel += dy;
        velocity = 0;
    }

    void step(float dt) {
        if (Math.abs(wheel) > 0.3f) {
            float k = Motion.reduced() ? 1 : 1 - (float) Math.exp(-dt * 16);
            float d = wheel * k;
            wheel -= d;
            float before = pos;
            pos = Math.max(Math.min(before, 0), Math.min(Math.max(before, max()), pos + d));
            if (pos == before) {
                wheel = 0;
            }
        } else {
            wheel = 0;
        }
        if (held) {
            return;
        }
        pos += velocity * dt;
        velocity *= (float) Math.exp(-dt * 3.2f);
        if (Math.abs(velocity) < 6) {
            velocity = 0;
        }
        float target = pos < 0 ? 0 : Math.min(pos, max());
        if (target != pos) {
            pos += (target - pos) * (1 - (float) Math.exp(-dt * 14));
            velocity *= (float) Math.exp(-dt * 16);
            if (Math.abs(target - pos) < 0.3f) {
                pos = target;
                velocity = 0;
            }
        }
    }
}
