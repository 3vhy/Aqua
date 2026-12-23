package dev.aqua.client.donut.money.fx;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import org.joml.Matrix4f;

/** Small pieces of light shared by the pay effects and the auction display. */
public final class WorldLight {
    private WorldLight() {}

    /** An upright shaft of light: brightest along its core, fading out at the top. */
    public static void shaft(Fx f, double x, double y, double z, float width, float tall, int color, float a) {
        if (tall < 0.05f || a < 0.004f) {
            return;
        }
        float px = (float) (x - f.cam.x), py = (float) (y - f.cam.y), pz = (float) (z - f.cam.z);
        float len = Math.max(0.001f, (float) Math.sqrt(px * px + pz * pz));
        float sx = -pz / len * width, sz = px / len * width;
        // Close up a shaft would fill the view: it thins out instead.
        a *= Math.min(1f, len / 2.2f);
        Matrix4f m = f.matrices.peek().getPositionMatrix();
        int core = Colors.withAlpha(color, a), none = Colors.withAlpha(color, 0f), mid = Colors.withAlpha(color, a * 0.55f);
        float h1 = tall * 0.45f;
        for (int s = -1; s <= 1; s += 2) {
            f.glow.vertex(m, px, py, pz).color(core);
            f.glow.vertex(m, px + sx * s, py, pz + sz * s).color(none);
            f.glow.vertex(m, px + sx * s, py + h1, pz + sz * s).color(none);
            f.glow.vertex(m, px, py + h1, pz).color(mid);
            f.glow.vertex(m, px, py + h1, pz).color(mid);
            f.glow.vertex(m, px + sx * s, py + h1, pz + sz * s).color(none);
            f.glow.vertex(m, px + sx * s, py + tall, pz + sz * s).color(none);
            f.glow.vertex(m, px, py + tall, pz).color(none);
        }
    }

    /** A fixed pseudo-random number 0..1 for piece i, quality k. */
    public static float hash(int i, int k) {
        double s = Math.sin(i * 127.1 + k * 311.7) * 43758.5453;
        return (float) (s - Math.floor(s));
    }
}
