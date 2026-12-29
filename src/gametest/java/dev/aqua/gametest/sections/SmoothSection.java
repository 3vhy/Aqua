package dev.aqua.gametest.sections;

import dev.aqua.client.cosmetic.character.RigPose;
import dev.aqua.client.cosmetic.character.Sway;
import dev.aqua.client.cosmetic.wear.CapeCloth;
import dev.aqua.client.cosmetic.wear.WearMotion;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;

import java.util.Locale;
import java.util.Random;

/** Loose parts move evenly: at any frame rate, with late frames, and when a player is drawn twice in a frame. */
public final class SmoothSection extends Section {
    @Override
    protected void run() {
        float[] sway = context.computeOnClient(mc -> sway());
        check(sway[0] < 0.02f, String.format(Locale.ROOT, "Tails and ears hang still at a steady walk, late frames or not (they waver by %.4f)", sway[0]));
        check(sway[1] == 0, "Drawn twice in a frame, nothing moves in between (" + sway[1] + ")");
        check(sway[2] < 0.2f, String.format(Locale.ROOT, "Sneaking is blended (at most %.2f of the way in a frame at 144 fps)", sway[2]));
        float[] cape = context.computeOnClient(mc -> cape());
        // Where a flutter turns round, two frames may agree by chance; in 60 steps a second 168 of them would.
        check(cape[0] < 4, String.format(Locale.ROOT, "The cape moves in every frame at 144 fps (%.0f of 288 without movement)", cape[0]));
        check(cape[1] < 0.5, String.format(Locale.ROOT, "And evenly: from one frame to the next its speed changes by %.2f of itself (moved in 60 steps a second: %.2f)", cape[1], cape[2]));
        check(cape[2] > 1, "The measure tells jerky from smooth (" + cape[2] + ")");
        // The real player, running: what the cosmetics see changes in every frame, not once in a tick.
        command("gamemode creative @a");
        command("tp @a 0.5 -60 0.5 0 0");
        ticks(5);
        context.getInput().holdKey(o -> o.forwardKey);
        ticks(4);
        int[] steps = context.computeOnClient(mc -> {
            int changed = 0;
            float last = WearMotion.me().forward;
            for (int i = 0; i < 10; i++) {
                try {
                    Thread.sleep(4);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                float f = WearMotion.me().forward;
                changed += f != last ? 1 : 0;
                last = f;
            }
            return new int[]{changed};
        });
        context.getInput().releaseKey(o -> o.forwardKey);
        check(steps[0] == 10, "Setting off, wings and hats see the speed grow in every frame (" + steps[0] + " of 10 within one tick)");
    }

    private static float[] sway() {
        PlayerEntityRenderState s = new PlayerEntityRenderState();
        Sway w = Sway.of(-4711);
        Random r = new Random(5);
        float lo = 9, hi = -9, twice = 0;
        s.age = 100;
        for (int i = 0; i < 900; i++) {
            // Frames of 2 to 24 ms, walking north at 4.3 blocks a second.
            s.age += (2 + r.nextInt(23)) / 50f;
            s.z = s.age / 20 * 4.3;
            RigPose a = new RigPose(), b = new RigPose();
            w.step(s, a);
            w.step(s, b);
            twice = Math.max(twice, Math.abs(a.dragBack - b.dragBack));
            if (i > 500) {
                lo = Math.min(lo, a.dragBack);
                hi = Math.max(hi, a.dragBack);
            }
        }
        float last = 0, most = 0;
        for (int i = 0; i < 60; i++) {
            s.age += 20 / 144f;
            s.z = s.age / 20 * 4.3;
            RigPose p = new RigPose();
            p.sneak = 1;
            w.step(s, p);
            most = Math.max(most, p.sneak - last);
            last = p.sneak;
        }
        return new float[]{hi - lo, twice, most};
    }

    private static float[] cape() {
        CapeCloth c = new CapeCloth();
        WearMotion m = WearMotion.me();
        float keep = m.forward;
        m.forward = 5.6f;
        int still = 0, n = 576;
        float[] h = new float[n], held = new float[n];
        for (int i = 0; i < n; i++) {
            c.advance(1 / 144f, m, 1f, 0.3f);
            h[i] = c.hem();
            still += i > 288 && h[i] == h[i - 1] ? 1 : 0;
        }
        // The same movement as it would look if it only went on 60 times a second.
        for (int i = 0; i < n; i++) {
            held[i] = h[(int) (Math.floor(i * 60 / 144.0) * 144 / 60)];
        }
        m.forward = keep;
        return new float[]{still, jerk(h), jerk(held)};
    }

    /** How much the step changes from one frame to the next, measured against the steps themselves. */
    private static float jerk(float[] h) {
        float step = 0, change = 0;
        for (int i = 290; i < h.length; i++) {
            step += Math.abs(h[i] - h[i - 1]);
            change += Math.abs(h[i] - 2 * h[i - 1] + h[i - 2]);
        }
        return change / step;
    }
}
