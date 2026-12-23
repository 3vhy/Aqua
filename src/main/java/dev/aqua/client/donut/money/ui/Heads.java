package dev.aqua.client.donut.money.ui;

import dev.aqua.client.design.Paint;
import dev.aqua.client.donut.money.Payments;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.render.world.NametagRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Round player heads. Players who are not online keep the head they had, or get a disc with their initial. */
public final class Heads {
    private Heads() {}

    private static final Map<String, Identifier> SEEN = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Identifier> e) {
            return size() > 256;
        }
    };

    public static void draw(DrawContext ctx, String name, float cx, float cy, float size, float alpha) {
        String key = name.toLowerCase(Locale.ROOT);
        Identifier id = SEEN.get(key);
        if (id == null) {
            PlayerListEntry e = Payments.entry(name);
            MinecraftClient mc = MinecraftClient.getInstance();
            var skin = e != null ? e.getSkinTextures() : mc.player != null && name.equalsIgnoreCase(mc.getSession().getUsername()) ? mc.player.getSkin() : null;
            if (skin != null && skin.body() != null) {
                id = NametagRenderer.HeadIcons.round(skin.body().texturePath());
                if (id != null) {
                    SEEN.put(key, id);
                }
            }
        }
        if (id != null) {
            R2D.texture(ctx, id, cx - size / 2f, cy - size / 2f, size, size, Colors.withAlpha(0xFFFFFFFF, alpha));
            return;
        }
        int c = Colors.hsv((key.hashCode() & 0xFF) / 255f, 0.35f, 0.62f, 255);
        Paint.circle(ctx, cx, cy, size / 2f, Colors.withAlpha(c, alpha));
        Paint.ring(ctx, cx, cy, size / 2f - 0.5f, size / 2f - 0.5f, 1.2f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.4f * alpha), Colors.withAlpha(0xFFFFFFFF, 0.4f * alpha));
        String i = name.replaceAll("[^A-Za-z0-9]", "");
        R2D.textCentered(ctx, i.isEmpty() ? "?" : i.substring(0, 1).toUpperCase(Locale.ROOT), cx, cy, size * 0.46f, Weight.BOLD, Colors.withAlpha(0xFFFFFFFF, alpha));
    }
}
