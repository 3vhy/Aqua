package dev.aqua.client.gui.home;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Your own skin, also with no world loaded. The profile is looked up off the render thread. */
public final class Me {
    @Nullable private static volatile Supplier<SkinTextures> skin;
    @Nullable private static UUID askedFor;

    private Me() {}

    public static SkinTextures skin() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            return mc.player.getSkin();
        }
        UUID id = mc.getSession().getUuidOrNull();
        if (skin == null || id != null && !id.equals(askedFor)) {
            askedFor = id;
            SkinTextures fallback = id != null ? DefaultSkinHelper.getSkinTextures(id) : DefaultSkinHelper.getSteve();
            skin = () -> fallback;
            CompletableFuture.supplyAsync(mc::getGameProfile).thenAcceptAsync(
                    p -> skin = mc.getSkinProvider().supplySkinTextures(p, false), mc).exceptionally(e -> null);
        }
        SkinTextures s = skin.get();
        return s != null ? s : DefaultSkinHelper.getSteve();
    }

    /** The face with its hat layer. */
    public static void face(DrawContext ctx, float x, float y, float size, float alpha) {
        var tex = skin().body().texturePath();
        int c = Colors.withAlpha(0xFFFFFF, alpha);
        R2D.textureRegionNearest(ctx, tex, x, y, size, size, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, c);
        R2D.textureRegionNearest(ctx, tex, x, y, size, size, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, c);
    }
}
