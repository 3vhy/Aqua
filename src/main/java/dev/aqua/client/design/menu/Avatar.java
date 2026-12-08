package dev.aqua.client.design.menu;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.world.NametagRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** The player's own face, round, for the orbit's Profile node and the Profile page. */
public final class Avatar {
    private Avatar() {}

    @Nullable private static Supplier<SkinTextures> session;

    /** The round face texture for the local player, or null while the skin is not ready. */
    @Nullable
    public static Identifier face() {
        MinecraftClient mc = MinecraftClient.getInstance();
        SkinTextures skin;
        if (mc.player != null) {
            skin = mc.player.getSkin();
        } else {
            if (session == null) {
                session = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
            }
            skin = session.get();
        }
        if (skin == null || skin.body() == null) {
            return null;
        }
        return NametagRenderer.HeadIcons.round(skin.body().texturePath());
    }

    /** Draws the face as a circle of the given diameter, or a person icon until it is ready. */
    public static void draw(DrawContext ctx, float cx, float cy, float size, float alpha) {
        Identifier id = face();
        if (id != null) {
            R2D.texture(ctx, id, cx - size / 2f, cy - size / 2f, size, size, Colors.withAlpha(0xFFFFFF, alpha));
        } else {
            Paint.circle(ctx, cx, cy, size / 2f, Colors.withAlpha(Tokens.bgPanel(), alpha));
            float is = size * 0.5f;
            Paint.icon(ctx, Icon.USER, cx - is / 2f, cy - is / 2f, is, Colors.withAlpha(Tokens.textSecondary(), alpha));
        }
    }
}
