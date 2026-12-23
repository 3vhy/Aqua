package dev.aqua.client.social.audio;

import dev.aqua.client.setting.EnumSetting;

/** Ringtones and call sounds, all made from sine waves. */
public final class Tones {
    private Tones() {}

    public enum Ringtone implements EnumSetting.Displayable {
        DROPLETS("Droplets"), TIDE("Tide"), CRYSTAL("Crystal"), CLASSIC("Classic");
        final String l;

        Ringtone(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private static float bell(double t, double f, double decay, double shine) {
        if (t < 0) {
            return 0;
        }
        double a = Math.min(1, t * 160) * Math.exp(-t * decay);
        return (float) (a * (Math.sin(2 * Math.PI * f * t) + shine * Math.exp(-t * decay * 2) * Math.sin(2 * Math.PI * f * 2.756 * t)
                + 0.25 * Math.sin(2 * Math.PI * f * 2 * t)));
    }

    private static float notes(double t, double step, double decay, double shine, double... hz) {
        float v = 0;
        for (int i = 0; i < hz.length; i++) {
            if (hz[i] > 0) {
                v += bell(t - i * step, hz[i], decay, shine);
            }
        }
        return v;
    }

    /** One sample of a ringtone, {@code t} seconds after it began; it repeats by itself. */
    static float ring(Ringtone r, double t) {
        return switch (r) {
            case DROPLETS -> {
                double q = t % 3.0;
                yield 0.34f * notes(q, 0.14, 7, 0.5, 880, 1174.7, 1568, 0, 1318.5, 1760, 0, 0, 880, 1174.7, 1568, 2093);
            }
            case TIDE -> {
                double q = t % 3.6;
                double swell = Math.sin(Math.PI * Math.min(1, q / 2.4));
                yield 0.24f * (float) (swell * swell * (Math.sin(2 * Math.PI * 392 * q) + Math.sin(2 * Math.PI * 493.9 * q) + 0.8 * Math.sin(2 * Math.PI * 587.3 * q)
                        + 0.3 * Math.sin(2 * Math.PI * 1174.7 * q + 3 * Math.sin(q * 5)))) + 0.2f * notes(q - 0.6, 0.45, 4, 0.2, 784, 987.8, 1174.7);
            }
            case CRYSTAL -> 0.3f * notes(t % 3.2, 0.21, 4.5, 0.9, 1046.5, 1318.5, 1568, 1318.5, 1975.5, 1568, 0, 1046.5);
            case CLASSIC -> {
                double q = t % 3.0;
                boolean on = q < 0.4 || q > 0.6 && q < 1.0;
                double w = Math.sin(2 * Math.PI * 22 * q) > 0 ? 1 : 0.35;
                yield on ? (float) (0.26 * w * (Math.sin(2 * Math.PI * 950 * q) + Math.sin(2 * Math.PI * 1180 * q))) : 0;
            }
        };
    }

    /** What the caller hears while it rings on the other side. */
    static float ringback(double t) {
        double q = t % 4.0;
        double e = q < 1.2 ? Math.min(1, Math.min(q, 1.2 - q) * 30) : 0;
        return (float) (0.09 * e * (Math.sin(2 * Math.PI * 440 * q) + Math.sin(2 * Math.PI * 480 * q)));
    }

    /** Two short notes: up when connected, down when the call ends. */
    static float chime(double t, boolean up) {
        return 0.3f * notes(t, 0.11, 13, 0.3, up ? 659.3 : 880, up ? 987.8 : 587.3);
    }
}
