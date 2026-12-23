package dev.aqua.client.gui.home;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** The account you are signed in with: face, name, kind and UUID, with a button that copies the UUID. */
public final class AccountCard {
    private static final float W = 380, H = 206;
    private long copiedAt;

    public void draw(DrawContext ctx, Zones zones, float w, float h, float a, Runnable close) {
        float x = (w - W) / 2f, y = (h - H) / 2f + (1f - a) * 12f;
        HomeGlass.panel(ctx, x, y, W, H, 26, 0.85f, a);
        zones.add("account_card", x, y, W, H, () -> { });
        var session = MinecraftClient.getInstance().getSession();
        Me.face(ctx, x + 24, y + 24, 60, a);
        R2D.text(ctx, AquaFont.ellipsize(session.getUsername(), 250, 20, Weight.SEMIBOLD), x + 100, y + 28, 20, Weight.SEMIBOLD, Colors.withAlpha(HomeGlass.TEXT, a));
        R2D.text(ctx, session.getXuid().isPresent() ? "Microsoft account" : "Offline account", x + 100, y + 56, 14, Weight.REGULAR,
                Colors.withAlpha(HomeGlass.SOFT, a));
        String uuid = session.getUuidOrNull() != null ? session.getUuidOrNull().toString() : "No UUID (offline)";
        R2D.text(ctx, uuid, x + 24, y + 100, 13, Weight.REGULAR, Colors.withAlpha(HomeGlass.SOFT, a));
        R2D.text(ctx, "To switch accounts, use your launcher.", x + 24, y + 120, 13, Weight.REGULAR, Colors.withAlpha(HomeGlass.SOFT, a));
        boolean copied = System.currentTimeMillis() - copiedAt < 1500;
        button(ctx, zones, "account_copy", copied ? "Copied" : "Copy UUID", x + 24, y + H - 54, 160, 0f, a, () -> {
            if (session.getUuidOrNull() != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(session.getUuidOrNull().toString());
                copiedAt = System.currentTimeMillis();
            }
        });
        button(ctx, zones, "account_close", "Done", x + W - 24 - 160, y + H - 54, 160, 1f, a, close);
    }

    static void button(DrawContext ctx, Zones zones, String id, String label, float x, float y, float w, float on, float a, Runnable run) {
        float hv = zones.add(id, x, y, w, 34, run);
        HomeGlass.chip(ctx, x, y, w, 34, 17, hv, on, a);
        R2D.textCentered(ctx, label, x + w / 2f, y + 17, 14, Weight.MEDIUM, Colors.withAlpha(HomeGlass.TEXT, a));
    }
}
