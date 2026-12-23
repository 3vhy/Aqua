package dev.aqua.client.donut.money.gamble;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.design.Paint;
import dev.aqua.client.donut.money.fx.MeshView;
import dev.aqua.client.donut.money.fx.MoneyMeshes;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The coin, the dice and the wheel, drawn at any moment of a round. */
public final class GameArt {
    private GameArt() {}

    /** Seconds until a round shows its result. */
    public static final float SECONDS = 2.6f;

    /** Heads is the dollar side of the gold coin, tails has a star. */
    private static final BakedMesh COIN = BakedMesh.of(m -> {
        MoneyMeshes.dollarFace(m, 1, 0xFFFFCB4E, 0xFFEFA52A, 56);
        m.mat(Material.GOLD);
        m.lathe(0, 0, new float[][]{{0, -0.42f}, {3.7f, -0.42f}, {3.95f, -0.72f}, {4.65f, -0.72f}, {5f, -0.45f}}, 56, i -> i < 2 ? 0xFFC9803A : 0xFFFFCB4E);
        m.lathe(0, 0, new float[][]{{5f, -0.45f}, {5.05f, 0}, {5f, 0.45f}}, 56, i -> i == 1 ? 0xFFEFA52A : 0xFFFFCB4E);
        float[][] star = new float[10][];
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 5 * i;
            float r = i % 2 == 0 ? 2.9f : 1.25f;
            star[i] = new float[]{(float) Math.sin(a) * r, (float) Math.cos(a) * r};
        }
        // Drawn in a plane facing -y, its tip towards +z: upright once the coin has turned over.
        m.rotatedX(90, 0, 0).mat(Material.GOLD).extrudeBevel(star, 0.95f, 0.38f, 0.18f, 0xFFFFE08A, 0xFFFFD062, 0xFFE09A2C);
    });

    private static final BakedMesh DIE = BakedMesh.of(m -> {
        m.mat(Material.LACQUER).roundedBox(-4, -4, -4, 4, 4, 4, 1.0f, 6, 0xFFF4F6FA);
        m.mat(Material.PLASTIC);
        for (int v = 1; v <= 6; v++) {
            Vector3f n = normal(v), a = Math.abs(n.y) > 0.5f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0), b = new Vector3f(n).cross(a);
            for (float[] p : pips(v)) {
                float x = n.x * 4 + a.x * p[0] + b.x * p[1], y = n.y * 4 + a.y * p[0] + b.y * p[1], z = n.z * 4 + a.z * p[0] + b.z * p[1];
                float r = v == 1 ? 1.15f : 0.78f;
                m.ellipsoid(x, y, z, r - Math.abs(n.x) * (r - 0.12f), r - Math.abs(n.y) * (r - 0.12f), r - Math.abs(n.z) * (r - 0.12f), 12, v == 1 ? 0xFFD8364F : 0xFF20262F);
            }
        }
    });

    private static Vector3f normal(int v) {
        return switch (v) {
            case 1 -> new Vector3f(0, 0, -1);
            case 6 -> new Vector3f(0, 0, 1);
            case 2 -> new Vector3f(0, -1, 0);
            case 5 -> new Vector3f(0, 1, 0);
            case 3 -> new Vector3f(1, 0, 0);
            default -> new Vector3f(-1, 0, 0);
        };
    }

    private static float[][] pips(int v) {
        float d = 1.95f;
        return switch (v) {
            case 1 -> new float[][]{{0, 0}};
            case 2 -> new float[][]{{d, d}, {-d, -d}};
            case 3 -> new float[][]{{d, d}, {0, 0}, {-d, -d}};
            case 4 -> new float[][]{{d, d}, {-d, -d}, {d, -d}, {-d, d}};
            case 5 -> new float[][]{{d, d}, {-d, -d}, {d, -d}, {-d, d}, {0, 0}};
            default -> new float[][]{{d, d}, {-d, -d}, {d, -d}, {-d, d}, {d, 0}, {-d, 0}};
        };
    }

    private static final int RED = 0xFFC32B42, BLACK = 0xFF20252E, GREEN = 0xFF1F9A62;

    private static final BakedMesh WHEEL = BakedMesh.of(m -> {
        // Lies flat with its axis along y, like the coin; seen from +y.
        m.mat(Material.LACQUER).lathe(0, 0, new float[][]{{8.9f, -0.59f}, {8.9f, 0.4f}, {8.9f, 0.4f}, {9.2f, 0.95f}, {9.9f, 1.0f}, {10.3f, 0.5f}, {10.3f, -0.6f}}, 74, 0xFF5B3018);
        int n = Game.AROUND.length;
        m.mat(Material.PLASTIC);
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * (i - 0.5) / n, a1 = Math.PI * 2 * (i + 0.5) / n;
            int v = Game.AROUND[i], c = v == 0 ? GREEN : Game.red(v) ? RED : BLACK;
            float s0 = (float) Math.sin(a0), c0 = -(float) Math.cos(a0), s1 = (float) Math.sin(a1), c1 = -(float) Math.cos(a1);
            // Wound so that the pockets face up, towards the light and the viewer.
            m.quad(s0 * 5.0f, 0.12f, c0 * 5.0f, s1 * 5.0f, 0.12f, c1 * 5.0f, s1 * 8.9f, 0.4f, c1 * 8.9f, s0 * 8.9f, 0.4f, c0 * 8.9f, c, 1f);
        }
        m.mat(Material.GOLD);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * (i + 0.5) / n;
            float s = (float) Math.sin(a), c = -(float) Math.cos(a);
            m.capsule(s * 5.0f, 0.2f, c * 5.0f, s * 8.9f, 0.45f, c * 8.9f, 0.055f, 5, 0xFFFFCB4E);
        }
        m.lathe(0, 0, new float[][]{{0, 1.7f}, {0.9f, 1.5f}, {1.2f, 0.9f}, {2.4f, 0.55f}, {4.7f, 0.25f}, {5.1f, 0.2f}}, 74, i -> i < 3 ? 0xFFFFCB4E : i == 3 ? 0xFF7A4420 : 0xFFFFCB4E);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 2 * i + Math.PI / 4;
            float s = (float) Math.sin(a), c = (float) Math.cos(a);
            m.capsule(0, 1.2f, 0, s * 3.4f, 1.0f, c * 3.4f, 0.24f, 10, 0xFFFFCB4E);
            m.sphere(s * 3.5f, 1.0f, c * 3.5f, 0.42f, 12, 0xFFFFCB4E);
        }
    });

    private static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    /**
     * Draws a game in a square.
     *
     * @param result what the round came to, or a resting picture before the first round
     * @param t      seconds since the round began; {@link #SECONDS} and later is the final picture
     */
    public static void draw(DrawContext ctx, Game game, int result, float t, float cx, float cy, float size) {
        float k = Math.min(1, t / SECONDS);
        switch (game) {
            case COIN -> {
                float e = ease(k), up = (float) Math.sin(Math.PI * Math.min(1, k * 1.12f)) * size * 0.16f;
                float angle = (float) Math.PI * (2 * 7 * e + result);
                MeshView.mesh(ctx, cx, cy - up, size * 0.5f, size / 14.5f, ms -> ms.multiply(new Quaternionf().rotateY(0.28f * (1 - 0.3f * e)).rotateX(-0.12f + angle)),
                        m -> COIN.draw(m.rotatedX(-90, 0, 0)));
            }
            case DICE -> {
                for (int i = 0; i < 2; i++) {
                    int v = i == 0 ? result / 10 : result % 10;
                    float e = ease(k * 1.08f - i * 0.08f), hop = Math.abs((float) Math.sin(e * Math.PI * 3)) * (1 - e) * size * 0.30f;
                    float x = cx + (i == 0 ? -1 : 1) * size * (0.235f + 0.12f * (1 - e));
                    // The final turn shows the number to the viewer, tilted a little so it stays a solid thing.
                    Quaternionf end = new Quaternionf().rotateX(0.30f).rotateY(i == 0 ? 0.38f : -0.34f).mul(new Quaternionf().rotationTo(normal(v), new Vector3f(0, 0, -1)));
                    Quaternionf turn = new Quaternionf().rotateAxis((1 - e) * (17 + i * 4), new Vector3f(0.6f, i == 0 ? 0.7f : -0.6f, 0.35f).normalize()).mul(end);
                    MeshView.mesh(ctx, x, cy + size * 0.03f - hop, size * 0.31f, size / 24f, ms -> ms.multiply(turn), DIE::draw);
                }
            }
            case WHEEL -> {
                int at = 0;
                for (int i = 0; i < Game.AROUND.length; i++) {
                    if (Game.AROUND[i] == result) {
                        at = i;
                    }
                }
                float step = (float) (Math.PI * 2 / Game.AROUND.length), e = ease(k), wheel = -at * step + (1 - e) * 11f, ball = -(1 - ease(k * 1.1f)) * 21f;
                float unit = size / 21.5f;
                MeshView.mesh(ctx, cx, cy, size * 0.52f, unit, ms -> ms.multiply(new Quaternionf().rotateZ(wheel)), m -> WHEEL.draw(m.rotatedX(-90, 0, 0)));
                var ms = ctx.getMatrices();
                for (int i = 0; i < Game.AROUND.length; i++) {
                    ms.pushMatrix();
                    ms.translate(cx, cy);
                    ms.rotate(wheel + i * step);
                    R2D.textCentered(ctx, Integer.toString(Game.AROUND[i]), 0, -8.1f * unit, 0.86f * unit, Weight.BOLD, 0xFFFFFFFF);
                    ms.popMatrix();
                }
                float r = (9.0f - 2.6f * ease((k - 0.45f) / 0.5f)) * unit, bx = cx + (float) Math.sin(ball) * r, by = cy - (float) Math.cos(ball) * r;
                Paint.circle(ctx, bx, by + 0.12f * unit, 0.52f * unit, 0x66000000);
                Paint.circle(ctx, bx, by, 0.46f * unit, 0xFFF4F6FA);
                Paint.circle(ctx, bx - 0.12f * unit, by - 0.14f * unit, 0.16f * unit, Colors.withAlpha(0xFFFFFFFF, 1f));
            }
        }
    }
}
