package dev.aqua.client.gui.home;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.AquaClient;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.util.Util;
import net.minecraft.util.WorldSavePath;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The world or server you were in last, for "Jump back in" on the title screen. Kept in
 * {@code config/aqua/last_played.json} on this computer only.
 */
public record LastPlayed(boolean world, String id, String name) {
    @Nullable private static volatile LastPlayed last;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("aqua").resolve("last_played.json");
    }

    /** Reads the file and starts remembering what is joined. */
    public static void init() {
        try {
            if (Files.exists(file())) {
                JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
                last = new LastPlayed(o.get("world").getAsBoolean(), o.get("id").getAsString(), o.get("name").getAsString());
            }
        } catch (Exception e) {
            // Only a convenience: start without it.
            AquaClient.LOGGER.warn("Could not read last_played.json: {}", e.toString());
        }
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> remember(client));
    }

    private static void remember(MinecraftClient mc) {
        LastPlayed now = null;
        ServerInfo info = mc.getCurrentServerEntry();
        if (mc.isIntegratedServerRunning() && mc.getServer() != null) {
            Path dir = mc.getServer().getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
            now = new LastPlayed(true, dir.getFileName().toString(), mc.getServer().getSaveProperties().getLevelName());
        } else if (info != null && !info.isRealm() && !info.isLocal()) {
            now = new LastPlayed(false, info.address, info.name == null || info.name.isBlank() ? info.address : info.name);
        }
        if (now == null || now.equals(last)) {
            return;
        }
        last = now;
        LastPlayed save = now;
        Util.getIoWorkerExecutor().execute(() -> {
            JsonObject o = new JsonObject();
            o.addProperty("world", save.world);
            o.addProperty("id", save.id);
            o.addProperty("name", save.name);
            try {
                Files.createDirectories(file().getParent());
                Files.writeString(file(), o.toString());
            } catch (Exception e) {
                AquaClient.LOGGER.warn("Could not save last_played.json: {}", e.toString());
            }
        });
    }

    /** What can be joined again right now, or null (nothing yet, or the world has been deleted). */
    @Nullable
    public static LastPlayed get() {
        LastPlayed l = last;
        if (l == null) {
            return null;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (l.world) {
            return mc.getLevelStorage().levelExists(l.id) ? l : null;
        }
        return mc.isMultiplayerEnabled() && ServerAddress.isValid(l.id) ? l : null;
    }

    public void join(Screen from) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (world) {
            mc.createIntegratedServerLoader().start(id, () -> mc.setScreen(from));
        } else {
            ServerInfo info = new ServerInfo(name, id, ServerInfo.ServerType.OTHER);
            var list = new net.minecraft.client.option.ServerList(mc);
            list.loadFile();
            // The saved entry carries your choice about its resource pack.
            ServerInfo saved = list.get(id);
            ConnectScreen.connect(from, mc, ServerAddress.parse(id), saved != null ? saved : info, false, null);
        }
    }
}
