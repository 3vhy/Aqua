package dev.aqua.client.util;

import net.minecraft.client.MinecraftClient;

import java.util.Locale;

/** Names the server or single-player world and the dimension you are in, for things remembered per place. */
public final class Place {
    private Place() {}

    public static String world() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getCurrentServerEntry() != null) {
            return "server:" + mc.getCurrentServerEntry().address.toLowerCase(Locale.ROOT);
        }
        if (mc.getServer() != null) {
            return "world:" + mc.getServer().getSaveProperties().getLevelName();
        }
        return "unknown";
    }

    public static String dimension() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.world != null ? mc.world.getRegistryKey().getValue().toString() : "";
    }
}
