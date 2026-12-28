package dev.aqua.client.season;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Logo;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Sprites;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;

/** Snow falls in every menu and slowly settles on its cards, buttons and Aqua's drop. */
public final class SnowyMenus extends Module {
    private final NumberSetting amount = add(new NumberSetting("amount", "Snow amount", 1.0, 0.2, 2.5, 0.1).unit("x"));
    private final BoolSetting settles = add(new BoolSetting("settles", "Snow settles", true).describe("It grows on the top of cards, buttons and the logo"));
    private final BoolSetting always = add(new BoolSetting("always", "All year round", false).describe("Otherwise from 1 December to 7 January"));

    private static Object screen;
    private static long since;

    public SnowyMenus() {
        super("snowy_menus", "Snowy Menus", "Snow falls in the menus and settles on them.", Category.CHRISTMAS, true,
                "christmas", "winter", "snow", "menu", "flakes");
    }

    private static SnowyMenus module() {
        return Aqua.modules() == null ? null : Aqua.modules().get(SnowyMenus.class);
    }

    public static boolean on() {
        SnowyMenus m = module();
        return m != null && m.isEnabled() && (m.always.on() || Seasons.christmasTime());
    }

    static void fall(DrawContext ctx, float w, float h, float a) {
        if (on()) {
            Decor.snow(ctx, w, h, Math.round(110 * w / 1280f * module().amount.f() * Math.max(0.25f, Aqua.ui().particleBudget())), 0.85f * a);
        }
    }

    /** How deep the snow lies: a dusting when a menu opens, the whole of it after half a minute. */
    private static float depth() {
        Object now = mc.currentScreen;
        if (now == null || !on() || !module().settles.on()) {
            return 0f;
        }
        if (now != screen) {
            // Going from one menu to the next does not shake it off.
            since = screen == null || System.nanoTime() - last > 2_000_000_000L ? System.nanoTime() : since;
            screen = now;
        }
        last = System.nanoTime();
        float t = Math.min(1f, (last - since) / 28e9f);
        return 0.30f + 0.70f * t * (2 - t);
    }

    private static long last;

    /** On the top edge of a card or button with corner radius {@code r}. */
    public static void settle(DrawContext ctx, float x, float y, float w, float r, float size, float a) {
        float d = a > 0.05f ? depth() : 0f;
        if (d > 0f) {
            drift(ctx, x + r * 0.45f, x + w - r * 0.45f, y, size * d, a, Math.round(w * 1.3f) + Math.round(r * 7));
        }
    }

    private static void drift(DrawContext ctx, float from, float to, float y, float size, float a, int seed) {
        if (to - from < 12) {
            return;
        }
        Sprites s = Sprites.begin(ctx);
        int n = Math.max(4, Math.round((to - from) / 5.5f));
        for (int pass = 0; pass < 2; pass++) {
            int c = Colors.withAlpha(pass == 0 ? 0xFFB9CBE6 : 0xFFFFFFFF, (pass == 0 ? 0.75f : 0.96f) * a);
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n, edge = Math.min(1f, Math.min(u, 1 - u) * (to - from) / 16f + 0.22f);
                float swell = 0.62f + 0.38f * (float) Math.sin(u * (to - from) * 0.045f + seed) * (float) Math.sin(u * (to - from) * 0.021f + seed * 2.3f);
                float high = (0.8f + 3.1f * swell + 0.8f * Decor.rnd(seed + i, 4)) * edge * size;
                s.add(Sprites.DOT, from + u * (to - from), y + (pass == 0 ? 0.9f : 0f) * size, 5.4f, high, 0f, c);
            }
        }
        s.end();
    }

    /** On a round button. */
    public static void onBall(DrawContext ctx, float x, float y, float r, float a) {
        float d = a > 0.05f ? depth() : 0f;
        if (d <= 0f || r < 6) {
            return;
        }
        Sprites s = Sprites.begin(ctx);
        for (int i = -7; i <= 7; i++) {
            float u = i / 7f, an = u * 0.78f, edge = 1 - u * u * 0.9f;
            s.add(Sprites.DOT, x + r * (float) Math.sin(an), y - r * (float) Math.cos(an) + 0.4f, r * 0.13f, r * (0.05f + 0.10f * edge * (0.8f + 0.4f * Decor.rnd(i + 9, 3))) * d, an, Colors.withAlpha(0xFFFFFFFF, 0.95f * a));
        }
        s.end();
    }

    /** On the tip of Aqua's drop and its shoulders. */
    public static void onLogo(DrawContext ctx, float cx, float cy, float size, float a) {
        float d = a > 0.05f ? depth() : 0f;
        if (d <= 0f) {
            return;
        }
        float[][] edge = Logo.outlineTop();
        Sprites s = Sprites.begin(ctx);
        for (int i = 0; i < edge.length; i++) {
            float up = Math.max(0f, edge[i][2]);
            float r = size * (0.010f + 0.026f * up) * (0.8f + 0.4f * Decor.rnd(i, 6)) * d;
            s.add(Sprites.DOT, cx + edge[i][0] * size, cy + edge[i][1] * size, r * 1.5f, r, 0f, Colors.withAlpha(0xFFFFFFFF, 0.95f * a * Math.min(1f, up * 2.2f)));
        }
        s.end();
    }
}
