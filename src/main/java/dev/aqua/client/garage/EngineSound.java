package dev.aqua.client.garage;

import dev.aqua.client.music.PcmSound;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

import java.util.Random;
import java.util.concurrent.CompletableFuture;

/** Engines, horns and doors: every sound is worked out once in memory, and an engine goes round without a seam while its pitch follows the speed. */
final class EngineSound {
    private static final Identifier ID = Identifier.of("aqua", "season.bells");

    enum Voice {
        //      cylinders, firing uneven, growl, hiss, base Hz
        BOXER(6, 0.22, 0.75, 0.16, 26), RACE(10, 0.04, 0.95, 0.20, 34), OLD(6, 0.10, 0.45, 0.10, 17), MUSCLE(8, 0.34, 0.90, 0.12, 20),
        TRUCK(6, 0.14, 0.60, 0.30, 18), SMALL(4, 0.08, 0.50, 0.14, 26), BIKE(4, 0.10, 0.95, 0.18, 44), QUAD(1, 0.0, 0.80, 0.22, 42), CYCLE(0, 0, 0, 0, 0);

        final int cylinders;
        final double uneven, growl, hiss, base;
        private CompletableFuture<short[]> loop;

        Voice(int cylinders, double uneven, double growl, double hiss, double base) {
            this.cylinders = cylinders;
            this.uneven = uneven;
            this.growl = growl;
            this.hiss = hiss;
            this.base = base;
        }

        synchronized CompletableFuture<short[]> loop() {
            if (loop == null) {
                loop = CompletableFuture.supplyAsync(this::render);
            }
            return loop;
        }

        /** A whole number of engine turns, so that the end runs into the beginning. */
        private short[] render() {
            Random rnd = new Random(7 + ordinal());
            int turns = 40;
            if (cylinders == 0) {
                // A freewheel: small dry ticks.
                short[] out = new short[PcmSound.RATE];
                for (int t = 0; t < 14; t++) {
                    int at = t * out.length / 14;
                    for (int i = 0; i < 260; i++) {
                        out[at + i] = (short) (Math.exp(-i / 38.0) * Math.sin(i * 0.62) * (rnd.nextDouble() * 0.4 + 0.6) * 5200);
                    }
                }
                return out;
            }
            int per = (int) (PcmSound.RATE / base), n = per * turns;
            double[] a = new double[n];
            // Every ignition is a short thump; the pipes ring after it.
            double[] strength = new double[cylinders], late = new double[cylinders];
            for (int c = 0; c < cylinders; c++) {
                strength[c] = 1 - uneven * (c % 3 == 1 ? 1 : c % 2 * 0.5);
                late[c] = uneven * 0.35 * Math.sin(c * 2.4);
            }
            for (int t = 0; t < turns; t++) {
                for (int c = 0; c < cylinders; c++) {
                    int at = (int) ((t + (c + late[c]) / cylinders) * per);
                    double s = strength[c] * (0.90 + 0.20 * rnd.nextDouble());
                    int len = per * 2;
                    double f1 = 0.0105 + 0.004 * growl, f2 = f1 * 2.7, tail = per * (0.16 + 0.55 / cylinders);
                    for (int i = 0; i < len; i++) {
                        double e = Math.exp(-i / tail) * (1 - Math.exp(-i / 14.0));
                        a[(at + i) % n] += s * e * (Math.sin(i * f1) + 0.45 * growl * Math.sin(i * f2 + 0.6) + 0.20 * growl * Math.sin(i * f2 * 2.3));
                    }
                }
            }
            // Air rushing through it, stronger while it fires.
            double low = 0, prev = 0;
            for (int i = 0; i < n * 2; i++) {
                low += (rnd.nextDouble() * 2 - 1 - low) * 0.20;
                if (i >= n) {
                    int k = i - n;
                    a[k] += low * hiss * (0.7 + Math.min(1.2, Math.abs(prev)));
                    prev += (a[k] - prev) * 0.01;
                }
            }
            double top = 1e-6;
            for (double v : a) {
                top = Math.max(top, Math.abs(v));
            }
            short[] out = new short[n];
            int seam = 400;
            for (int i = 0; i < n; i++) {
                double v = Math.tanh(a[i] / top * (1.4 + growl));
                double edge = Math.min(1, Math.min(i, n - 1 - i) / (double) seam);
                out[i] = (short) (v * (0.92 + 0.08 * edge) * 21000);
            }
            return out;
        }
    }

    private PcmSound running;
    private float level;

    /** @param rev 0 idling .. 1 flat out */
    void run(Voice v, float rev, float volume) {
        if (volume <= 0.001f) {
            stop();
            return;
        }
        var sounds = MinecraftClient.getInstance().getSoundManager();
        if (running == null || !sounds.isPlaying(running) && running.age() > 40) {
            try {
                running = new PcmSound(ID, v.loop(), 0.02f, true);
                sounds.play(running);
                level = 0;
            } catch (RuntimeException e) {
                Problems.report("Engine sound", e);
            }
        }
        if (running != null) {
            level += (1 - level) * 0.12f;
            float k = v == Voice.CYCLE ? Math.min(1, rev * 3) * 0.6f : 0.42f + 0.58f * rev;
            running.voice(v == Voice.CYCLE ? 0.6f + rev * 1.2f : 0.72f + 1.18f * rev, volume * level * k);
        }
    }

    void stop() {
        if (running != null) {
            running.fade();
            running = null;
        }
    }

    boolean sounding() {
        return running != null;
    }

    // ------------------------------------------------------------------ single sounds

    private static CompletableFuture<short[]> horn, open, shut, bell;

    private static CompletableFuture<short[]> make(double seconds, java.util.function.DoubleUnaryOperator f) {
        return CompletableFuture.supplyAsync(() -> {
            short[] d = new short[(int) (seconds * PcmSound.RATE)];
            for (int i = 0; i < d.length; i++) {
                double t = i / (double) PcmSound.RATE, end = Math.min(1, (seconds - t) * 40);
                d[i] = (short) (Math.max(-1, Math.min(1, f.applyAsDouble(t) * end)) * 24000);
            }
            return d;
        });
    }

    static void horn(Ride.Kind kind, float volume) {
        if (kind == Ride.Kind.CYCLE) {
            if (bell == null) {
                bell = make(1.4, t -> {
                    double a = 0;
                    for (int k = 0; k < 5; k++) {
                        double u = t - k * 0.055;
                        if (u > 0) {
                            a += Math.exp(-u * 5) * (Math.sin(u * 2 * Math.PI * 2650) + 0.5 * Math.sin(u * 2 * Math.PI * 4310) + 0.3 * Math.sin(u * 2 * Math.PI * 6900));
                        }
                    }
                    return a * 0.16;
                });
            }
            play(bell, volume);
            return;
        }
        if (horn == null) {
            horn = make(0.55, t -> {
                double a = 0;
                for (int h = 1; h <= 9; h++) {
                    a += (Math.sin(t * 2 * Math.PI * 392 * h) + Math.sin(t * 2 * Math.PI * 494 * h)) / (h * (h < 4 ? 0.8 : 1.6));
                }
                return Math.tanh(a * 0.6) * Math.min(1, t * 60) * 0.55;
            });
        }
        play(horn, volume);
    }

    static void door(boolean opening, float volume) {
        Random r = new Random(3);
        if (open == null) {
            double[] n = r.doubles(PcmSound.RATE).map(v -> v * 2 - 1).toArray();
            open = make(0.22, t -> Math.exp(-t * 60) * Math.sin(t * 2 * Math.PI * 900) * 0.5 + Math.exp(-Math.abs(t - 0.05) * 90) * n[(int) (t * PcmSound.RATE)] * 0.35);
            shut = make(0.40, t -> Math.exp(-t * 22) * (Math.sin(t * 2 * Math.PI * (92 - 60 * t)) + 0.35 * n[(int) (t * PcmSound.RATE)] * Math.exp(-t * 45)) * 0.9);
        }
        play(opening ? open : shut, volume);
    }

    private static void play(CompletableFuture<short[]> pcm, float volume) {
        if (volume > 0.001f) {
            try {
                MinecraftClient.getInstance().getSoundManager().play(new PcmSound(ID, pcm, Math.min(1, volume), false));
            } catch (RuntimeException e) {
                Problems.report("Garage sound", e);
            }
        }
    }
}
