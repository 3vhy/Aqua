package dev.aqua.client.social.ui;

import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Skins of friends, fetched once from Mojang by account id. Until then the standard skin is shown. */
public final class Faces {
    private static final UUID NOBODY = new UUID(0, 0);
    private static final Map<UUID, SkinTextures> SKINS = new ConcurrentHashMap<>();

    private Faces() {}

    public static SkinTextures skin(@Nullable UUID id) {
        UUID u = id == null ? NOBODY : id;
        SkinTextures s = SKINS.get(u);
        if (s != null) {
            return s;
        }
        SkinTextures standard = DefaultSkinHelper.getSkinTextures(u);
        SKINS.put(u, standard);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (u.equals(mc.getSession().getUuidOrNull()) && mc.player != null) {
            SKINS.put(u, mc.player.getSkin());
            return mc.player.getSkin();
        }
        // Version 4 ids belong to real accounts; others are made up by offline servers.
        if (u.version() == 4) {
            CompletableFuture.supplyAsync(() -> {
                ProfileResult r = mc.getApiServices().sessionService().fetchProfile(u, true);
                return r == null ? null : r.profile();
            }, net.minecraft.util.Util.getDownloadWorkerExecutor()).thenAccept(p -> {
                if (p != null) {
                    mc.execute(() -> mc.getSkinProvider().fetchSkinTextures(p).thenAccept(t -> t.ifPresent(x -> SKINS.put(u, x))));
                }
            }).exceptionally(e -> null);
        }
        return standard;
    }

    /** A round face. */
    public static void draw(DrawContext ctx, @Nullable UUID id, float cx, float cy, float r, float alpha) {
        Picture.face(ctx, skin(id).body().texturePath(), cx - r, cy - r, r * 2, r, alpha);
    }
}
