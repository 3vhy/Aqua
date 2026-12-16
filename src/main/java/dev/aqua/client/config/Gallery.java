package dev.aqua.client.config;

import dev.aqua.client.AquaClient;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Ready-made looks shipped in the jar ({@code assets/aqua/looks}). On the first start of a version
 * that has them, each look is copied into the profiles folder as "Aqua - Name.json", next to the
 * player's own configs. A marker file stops them coming back after the player deletes one.
 */
public final class Gallery {
    private static final String MARKER = ".aqua-looks-1.2";
    private static final String PREFIX = "Aqua - ";

    private Gallery() {}

    public static void install(Path profilesDir) {
        try {
            if (!Files.isDirectory(profilesDir)) {
                return;
            }
            Path marker = profilesDir.resolve(MARKER);
            if (Files.exists(marker)) {
                return;
            }
            try (InputStream index = Gallery.class.getResourceAsStream("/assets/aqua/looks/index.txt")) {
                if (index == null) {
                    return;
                }
                for (String name : new String(index.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                    name = name.strip();
                    if (!name.matches("[A-Za-z0-9 _-]{1,22}")) {
                        continue;
                    }
                    String res = "/assets/aqua/looks/" + name.toLowerCase(Locale.ROOT).replace(' ', '_') + ".json";
                    try (InputStream in = Gallery.class.getResourceAsStream(res)) {
                        if (in != null) {
                            Files.copy(in, profilesDir.resolve(PREFIX + name + ".json"));
                        }
                    } catch (FileAlreadyExistsException ignored) {
                        // The player already has it (or a config of the same name): keep theirs.
                    }
                }
                Files.createFile(marker);
            }
        } catch (SecurityException | IOException e) {
            AquaClient.LOGGER.warn("Aqua could not install the ready-made looks: {}", e.getMessage());
        }
    }
}
