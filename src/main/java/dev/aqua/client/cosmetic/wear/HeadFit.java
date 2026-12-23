package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.character.Characters;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/**
 * How big a head is, so hats and glasses sit on it: the plain player head, or the head of a 3D character,
 * measured once from its own model.
 *
 * @param top   y of the top of the head (-8 for a player)
 * @param width how wide it is compared with a player's head
 * @param face  z of the front of the face at eye height (-4 for a player)
 */
public record HeadFit(float top, float width, float face) {
    private static final HeadFit PLAYER = new HeadFit(-8, 1, -4);
    private static final Map<Characters, HeadFit> MEASURED = new EnumMap<>(Characters.class);

    public static HeadFit of(@Nullable Characters c) {
        return c == null ? PLAYER : MEASURED.computeIfAbsent(c, HeadFit::measure);
    }

    private static HeadFit measure(Characters c) {
        float[] p = c.rig().headPoints();
        int n = p.length / 3;
        // The top above the middle of the head, ignoring ears, antennas and single tufts.
        float[] mid = new float[n], side = new float[n], front = new float[n];
        int a = 0, b = 0, f = 0;
        for (int i = 0; i < n; i++) {
            float x = p[i * 3], y = p[i * 3 + 1], z = p[i * 3 + 2];
            if (Math.hypot(x, z) < 2.2) {
                mid[a++] = y;
            }
            if (y < -4 && y > -8 && Math.abs(z) < 3) {
                side[b++] = Math.abs(x);
            }
            if (y < -2.5f && y > -5.5f && Math.abs(x) < 2.6f && z < 0) {
                front[f++] = z;
            }
        }
        float top = a < 12 ? -8 : pick(mid, a, 0.12f), wide = b < 12 ? 4 : pick(side, b, 0.8f), face = f < 6 ? -4 : pick(front, f, 0.15f);
        // Their heads are round: a hat sits a little below the very top.
        return new HeadFit(Math.max(-13, Math.min(-5, top)) + 1.1f, Math.max(0.85f, Math.min(1.5f, wide / 4.1f)), Math.max(-7, Math.min(-3, face)));
    }

    /** Puts an item made for a player's head onto this one. */
    public void hat(net.minecraft.client.util.math.MatrixStack ms, boolean helmet) {
        float s = width * (helmet ? 1.13f : 1);
        ms.translate(0, top + (helmet ? -0.9f : 0), 0);
        ms.scale(s, s, s);
        ms.translate(0, 8, 0);
    }

    private static float pick(float[] v, int n, float at) {
        float[] s = Arrays.copyOf(v, n);
        Arrays.sort(s);
        return s[Math.min(n - 1, (int) (n * at))];
    }
}
