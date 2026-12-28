package dev.aqua.client.season;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.gui.home.HomeScale;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.ScreenOverlay;
import dev.aqua.client.render.Sprites;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.time.Month;
import java.time.MonthDay;

/** Lanterns on the title screen, bats and leaves in menus, orange lights and a witch's hat. */
public final class Halloween extends SeasonModule implements ScreenOverlay {
    private static final int[] BULBS = {0xFFFF8A1E, 0xFF9B4DFF, 0xFFFFB347, 0xFF62D84E};
    private static final int[] LEAVES = {0xFFD9651B, 0xFFB5381C, 0xFFE0A12A, 0xFF8A4A1F};

    private final BoolSetting bats = add(new BoolSetting("bats", "Bats in menus", true));
    private final BoolSetting leaves = add(new BoolSetting("leaves", "Falling leaves in menus", true));
    private final NumberSetting amount = add(new NumberSetting("amount", "Amount", 1.0, 0.2, 2.5, 0.1).unit("x"));
    private final BoolSetting lights = add(new BoolSetting("lights", "Lights along the top", true));
    private final BoolSetting hat = add(new BoolSetting("hat", "Witch's hat", true).describe("On your own player, in place of another Aqua hat"));
    private final BoolSetting pumpkins = add(new BoolSetting("pumpkins", "Pumpkins on the title screen", true));
    private final BoolSetting countdown = add(new BoolSetting("countdown", "Countdown on the title screen", true));

    private final Prop prop = new Prop("pumpkins", 4.2f, 2.0f, 0f, Halloween::pumpkins);

    public Halloween() {
        super("halloween", "Halloween", "Pumpkins on the title screen, bats, leaves, orange lights and a witch's hat (you only).",
                dev.aqua.client.module.Category.COSMETICS, MonthDay.of(Month.OCTOBER, 31), 14, 1, "pumpkin", "bat", "spooky", "witch", "season", "october");
    }

    @Override
    public String dayName() {
        return "Halloween";
    }

    @Override
    public Icon icon() {
        return Icon.PUMPKIN;
    }

    @Override
    public String invitation() {
        return "Pumpkins, bats and a witch's hat?";
    }

    @Override
    public String greeting() {
        return "Happy Halloween";
    }

    @Override
    @Nullable
    public String countdown() {
        return countdown.on() ? super.countdown() : null;
    }

    // ------------------------------------------------------------------ pumpkins

    private static float rib(double a) {
        return 1f - 0.11f * (float) Math.pow(1 - Math.abs(Math.cos(a * 5)), 2.2);
    }

    /** A point on a pumpkin of radius r: angle {@code a} (front at 0), height -1..1. */
    private static void skin(double a, float up, float r, float out, org.joml.Vector3f o) {
        float ring = (float) Math.sqrt(Math.max(0f, 1f - up * up));
        float k = r * out * rib(a) * (float) Math.pow(ring, 0.72);
        float dip = 0.16f * (1f - ring) * Math.signum(up);
        o.set((float) Math.sin(a) * k, -r * 0.80f - (up - dip * 1.6f) * r * 0.80f, (float) -Math.cos(a) * k);
    }

    private static void pumpkin(Mesh all, float x, float z, float r, float turn, int face) {
        Mesh m = all.moved(x, 0f, z).rotatedY(turn, 0f, 0f);
        m.mat(Material.PLASTIC.withGloss(0.35f)).surface(90, 24, (u, v) -> {
            float groove = (float) Math.pow(1 - Math.abs(Math.cos(u * Math.PI * 2 * 5)), 1.5);
            return Colors.lerp(Colors.lerp(0xFFF08A1C, 0xFFE46A10, v), 0xFFA23F08, groove * 0.75f);
        }, (u, v, o) -> skin(Math.PI * 2 * u, v * 1.998f - 0.999f, r, 1f, o));
        float[][] stem = {{0, -r * 1.36f, 0, r * 0.17f}, {0, -r * 1.62f, 0, r * 0.11f}, {r * 0.10f, -r * 1.80f, 0, r * 0.10f}, {r * 0.24f, -r * 1.90f, 0, r * 0.12f}};
        m.mat(Material.MATTE).tube(stem, 14, 9, 0xFF5B7A2C);
        Material lit = Material.GLOW;
        for (int side = -1; side <= 1; side += 2) {
            // Eyes: triangles that lean together or apart.
            float s = side;
            m.mat(lit).surface(8, 8, (u, v) -> Colors.lerp(0xFFFFD34A, 0xFFFFF3B0, v), (u, v, o) -> {
                float half = 0.21f * (1f - v);
                float mid = 0.40f + (face == 0 ? -0.10f : 0.06f) * v;
                skin(s * mid + (0.5f - u) * 2f * half, 0.14f + 0.34f * v, r, 1.012f, o);
            });
        }
        m.mat(lit).surface(5, 5, 0xFFFFD34A, (u, v, o) -> skin((0.5f - u) * 0.20f * (1f - v), -0.02f + 0.13f * v, r, 1.012f, o));
        // The mouth: a curved band with teeth left standing.
        m.mat(lit).surface(60, 4, (u, v) -> Colors.lerp(0xFFFFB52E, 0xFFFFEA8C, v), (u, v, o) -> {
            float w = (0.5f - u) * 2f, bend = face == 0 ? 0.20f * w * w : 0.10f * (float) Math.cos(w * 5);
            float thick = 0.19f * (float) Math.sqrt(Math.max(0f, 1f - w * w));
            boolean top = Math.abs(w) > 0.18f && Math.abs(w) < 0.36f, low = Math.abs(w) > 0.48f && Math.abs(w) < 0.64f || Math.abs(w) < 0.08f;
            float hi = -0.27f + bend + (top ? 0.02f : thick * 0.55f), lo = -0.27f + bend - (low ? 0.02f : thick);
            skin(w * 0.72f, lo + (hi - lo) * v, r, 1.012f, o);
        });
    }

    private static BakedMesh pumpkins() {
        return BakedMesh.of(m -> {
            pumpkin(m, 0f, 0f, 9.5f, -8f, 0);
            pumpkin(m, -15f, -5f, 6.4f, 14f, 1);
            pumpkin(m, 15.5f, -4f, 5.2f, -20f, 0);
        });
    }

    @Override
    public void drawBehind(DrawContext ctx, float w, float h, float block, float parX, float pixel, float alpha) {
        if (!pumpkins.on()) {
            return;
        }
        float x = w * 0.82f, y = prop.draw(ctx, x, h, block, parX, pixel, 1.6f, alpha);
        if (y < 0f) {
            return;
        }
        x -= parX * 0.03f * h;
        // Candle light flickers in front of the faces.
        float t = Decor.seconds();
        Sprites s = Sprites.begin(ctx);
        float[][] at = {{0f, 9.5f, -9f}, {-15f, 6.4f, -11f}, {15.5f, 5.2f, -9f}};
        for (int i = 0; i < at.length; i++) {
            float[] p = prop.project(at[i][0], -at[i][1] * 0.8f, at[i][2]);
            float f = 0.75f + 0.15f * (float) Math.sin(t * 7.3 + i * 2) + 0.10f * (float) Math.sin(t * 12.7 + i);
            s.add(Sprites.GLOW, x + p[0] * block, y + p[1] * block, block * at[i][1] / 7f, Colors.withAlpha(0xFFA22E, 0.42f * f * alpha));
        }
        s.end();
    }

    // ------------------------------------------------------------------ menus and play

    @Override
    public void drawFront(DrawContext ctx, float w, float h, float alpha) {
        float t = Decor.seconds(), k = amount.f() * Math.max(0.25f, Aqua.ui().particleBudget());
        Sprites s = Sprites.begin(ctx);
        if (leaves.on()) {
            int n = Math.round(26 * k * w / 1280f);
            for (int i = 0; i < n; i++) {
                float near = Decor.rnd(i, 1), r = 5f + 7f * near;
                float x = Decor.wrap(Decor.rnd(i, 2) * (w + 80) + t * (10 + 16 * near) + (float) Math.sin(t * 0.9f + i) * 34f, w + 80) - 40;
                float y = Decor.wrap(Decor.rnd(i, 3) * (h + 60) + t * (26 + 30 * near), h + 60) - 30;
                float tumble = (float) Math.sin(t * (1.2f + Decor.rnd(i, 4)) + i * 2);
                s.add(Sprites.LEAF, x, y, r, r * (0.35f + 0.65f * Math.abs(tumble)), t * (Decor.rnd(i, 5) - 0.5f) * 2f + tumble, Colors.withAlpha(LEAVES[i % LEAVES.length], 0.85f * alpha));
            }
        }
        if (bats.on()) {
            int n = Math.round(9 * k * w / 1280f);
            for (int i = 0; i < n; i++) {
                float far = Decor.rnd(i + 90, 1), r = 9f + 15f * far, dir = i % 3 == 0 ? -1f : 1f;
                float x = Decor.wrap(Decor.rnd(i + 90, 2) * (w + 200) + dir * t * (34 + 40 * far), w + 200) - 100;
                float y = h * (0.10f + 0.42f * Decor.rnd(i + 90, 3)) + (float) Math.sin(t * 1.3f + i * 1.7f) * 26f + (float) Math.sin(t * 3.1f + i) * 7f;
                float flap = 0.45f + 0.55f * Math.abs((float) Math.sin(t * (7f - 2f * far) + i));
                s.add(Sprites.BAT, x, y, r, r * flap, (float) Math.sin(t * 1.3f + i) * 0.18f, Colors.withAlpha(0xFF0B0712, 0.82f * alpha));
            }
        }
        s.end();
    }

    @Override
    public void drawTop(DrawContext ctx, float w, float y, float alpha) {
        if (lights.on()) {
            Decor.lights(ctx, -30, w + 30, y, 1f, BULBS, alpha);
        }
    }

    @Override
    public void renderOverlay(DrawContext ctx, float tickDelta) {
        if (lights.on() && Seasons.active() == this) {
            HomeScale s = HomeScale.of(ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight());
            s.push(ctx);
            Decor.lights(ctx, -30, s.w() + 30, -4, 0.85f, BULBS, 0.95f);
            HomeScale.pop(ctx);
        }
    }

    // ------------------------------------------------------------------ the hat

    private static final float[][] CONE = {{0f, -8.3f, 0f, 4.6f}, {0f, -10f, 0.1f, 4.1f}, {0.1f, -12.4f, 0.5f, 3.2f}, {0.5f, -14.6f, 1.1f, 2.3f},
            {1.5f, -16.4f, 1.9f, 1.4f}, {3.0f, -17.4f, 2.7f, 0.6f}, {3.9f, -17.3f, 3.1f, 0.15f}};

    private static final BakedMesh HAT = BakedMesh.of(m -> {
        m.mat(Material.CLOTH).loft(SantaHat.cloth(CONE), (u, v) -> v < 0.16f ? 0xFF7B2FD0 : 0xFF221B2E);
        // Upper and lower side of the wide brim.
        for (int side = 0; side < 2; side++) {
            float s = side == 0 ? 1f : -1f, y0 = side == 0 ? -8.5f : -8.1f;
            m.mat(Material.CLOTH).surface(48, 8, 0xFF1C1626, (u, v, o) -> {
                double a = s * Math.PI * 2 * u;
                float c = (float) Math.cos(a), z = (float) Math.sin(a);
                float r = (4.2f + 5.2f * (1f - v)) * SantaHat.box(c, z) * (1f - 0.10f * (1f - v));
                float wave = (1f - v) * (1f - v) * (0.7f * (float) Math.sin(a * 2 + 0.6) + 0.35f * (float) Math.sin(a * 3)) + (1f - v) * 0.5f;
                o.set(c * r, y0 + wave, z * r);
            });
        }
        // A buckle on the band.
        m.mat(Material.GOLD).box(-1.3f, -10.1f, -5.1f, 1.3f, -9.6f, -4.3f, 0xFFF3C54B);
        m.mat(Material.GOLD).box(-1.3f, -8.7f, -5.2f, 1.3f, -8.2f, -4.4f, 0xFFF3C54B);
        m.mat(Material.GOLD).box(-1.3f, -10.1f, -5.1f, -0.8f, -8.2f, -4.4f, 0xFFF3C54B);
        m.mat(Material.GOLD).box(0.8f, -10.1f, -5.1f, 1.3f, -8.2f, -4.4f, 0xFFF3C54B);
    });

    @Override
    public boolean wearsHat() {
        return hat.on();
    }

    @Override
    public void drawHat(Mesh m, float seconds) {
        HAT.draw(m);
    }

    @Override
    protected void onDisable() {
        prop.close();
    }
}
