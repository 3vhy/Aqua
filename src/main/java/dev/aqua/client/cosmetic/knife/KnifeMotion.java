package dev.aqua.client.cosmetic.knife;

import dev.aqua.client.module.cosmetic.Knives;
import dev.aqua.client.render.Anim;

/**
 * How the moving parts of folding knives stand while you draw or inspect them. Angles in degrees:
 * for a butterfly knife the swing of the blade around the handle in the hand, and of the loose handle
 * around the blade; for a switchblade how far the blade is folded. All zero is the open knife.
 */
public final class KnifeMotion {
    private KnifeMotion() {}

    private static float part(float t, float from, float to) {
        return Anim.easeInOutCubic(Anim.clamp01((t - from) / (to - from)));
    }

    /** Overshoots a little and settles, like steel hitting its stop. */
    private static float snap(float t) {
        float x = Anim.clamp01(t);
        return 1f + 1.9f * (float) Math.pow(x - 1, 3) + 0.9f * (float) Math.pow(x - 1, 2);
    }

    /** Folded: 180 and 180 for the butterfly knife, 180 for the switchblade. */
    public static float[] draw(Knives.Type type, float t) {
        if (t >= 1f) {
            return new float[2];
        }
        return switch (type) {
            case BUTTERFLY -> {
                float blade = 1f - snap(t / 0.62f), handle = 1f - snap((t - 0.30f) / 0.70f);
                yield new float[]{180f * blade, 180f * handle};
            }
            case SWITCH -> new float[]{180f * (1f - snap((t - 0.25f) / 0.45f)), 0f};
            default -> new float[2];
        };
    }

    public static float[] inspect(Knives.Type type, float t) {
        return switch (type) {
            case BUTTERFLY -> {
                // Roll the loose handle out, close, one full helicopter around the pin, open again.
                float h = part(t, 0.10f, 0.26f) - part(t, 0.56f, 0.74f), b = part(t, 0.22f, 0.40f) - part(t, 0.52f, 0.68f);
                float roll = 360f * part(t, 0.34f, 0.58f);
                yield new float[]{180f * b + roll, 180f * h};
            }
            case SWITCH -> {
                float shut = part(t, 0.16f, 0.32f);
                yield new float[]{180f * (shut - (t < 0.52f ? 0f : snap((t - 0.52f) / 0.12f))), 0f};
            }
            default -> new float[2];
        };
    }
}
