package dev.aqua.client.render.world;

/**
 * Colours with 16 bits a channel, packed in a long, for painting skies: every blend keeps its
 * precision, and the last step to 8 bits is dithered, so wide gradients show no bands.
 */
final class Deep {
    private Deep() {}

    static long of(int rgb) {
        return (long) (rgb >> 16 & 255) * 257 << 32 | (long) (rgb >> 8 & 255) * 257 << 16 | (rgb & 255) * 257;
    }

    static long rgb(double r, double g, double b) {
        return channel(r) << 32 | channel(g) << 16 | channel(b);
    }

    private static long channel(double v) {
        return Math.round(Math.max(0, Math.min(1, v)) * 65535);
    }

    static double r(long c) {
        return (c >> 32 & 0xFFFF) / 65535.0;
    }

    static double g(long c) {
        return (c >> 16 & 0xFFFF) / 65535.0;
    }

    static double b(long c) {
        return (c & 0xFFFF) / 65535.0;
    }

    static long mix(long a, long b, double t) {
        t = Math.max(0, Math.min(1, t));
        return rgb(r(a) + (r(b) - r(a)) * t, g(a) + (g(b) - g(a)) * t, b(a) + (b(b) - b(a)) * t);
    }

    static long mix(long a, int b, double t) {
        return mix(a, of(b), t);
    }

    static long mix(int a, int b, double t) {
        return mix(of(a), of(b), t);
    }

    /** Adds light of a colour. */
    static long add(long a, long light, double k) {
        return rgb(r(a) + r(light) * k, g(a) + g(light) * k, b(a) + b(light) * k);
    }

    static long hsv(float h, float s, float v) {
        float x = (h - (float) Math.floor(h)) * 6, f = x - (float) Math.floor(x);
        float p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        return switch ((int) x) {
            case 0 -> rgb(v, t, p);
            case 1 -> rgb(q, v, p);
            case 2 -> rgb(p, v, t);
            case 3 -> rgb(p, q, v);
            case 4 -> rgb(t, p, v);
            default -> rgb(v, p, q);
        };
    }

    /** Opaque ARGB with ordered noise below one step, different per channel. */
    static int dither(long c, int x, int y) {
        return 0xFF000000 | step(r(c), x, y) << 16 | step(g(c), x + 37, y + 11) << 8 | step(b(c), x + 71, y + 53);
    }

    private static int step(double v, int x, int y) {
        double n = 52.9829189 * frac(x * 0.06711056 + y * 0.00583715);
        return (int) Math.max(0, Math.min(255, Math.floor(v * 255 + frac(n))));
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }
}
