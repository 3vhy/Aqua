package dev.aqua.client.stream;

import dev.aqua.client.Aqua;
import dev.aqua.client.util.Problems;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Properties;

/**
 * API keys. They live in their own file ({@code config/aqua/private/stream-keys.properties}, readable by
 * the player's account only where the system allows it), never in a profile, a share code, Copy
 * Config or a log, and are only ever shown masked.
 */
public final class StreamSecrets {
    public static final String YOUTUBE_KEY = "youtube_api_key";

    private static Properties loaded;

    private StreamSecrets() {}

    private static Path file() {
        return Aqua.config().dir().resolve("private").resolve("stream-keys.properties");
    }

    private static synchronized Properties all() {
        if (loaded == null) {
            loaded = new Properties();
            if (Files.isRegularFile(file())) {
                try (var in = Files.newInputStream(file())) {
                    loaded.load(in);
                } catch (IOException | IllegalArgumentException e) {
                    Problems.report("Saved stream keys could not be read");
                }
            }
        }
        return loaded;
    }

    public static synchronized String get(String name) {
        return all().getProperty(name, "");
    }

    /** Stores a key ("" forgets it). Characters a key never has are dropped. */
    public static synchronized void set(String name, String value) {
        String v = value == null ? "" : value.replaceAll("[^A-Za-z0-9_\\-.~+/=]", "");
        if (v.length() > 200) {
            v = v.substring(0, 200);
        }
        if (v.isEmpty()) {
            all().remove(name);
        } else {
            all().setProperty(name, v);
        }
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            if (!Files.exists(f)) {
                Files.createFile(f);
            }
            try {
                Files.setPosixFilePermissions(f, PosixFilePermissions.fromString("rw-------"));
            } catch (UnsupportedOperationException | IOException ignored) {
                // Windows: the file sits in the player's own profile folder.
            }
            try (var out = Files.newOutputStream(f)) {
                all().store(out, "Aqua: private keys. Do not share this file.");
            }
        } catch (IOException e) {
            Problems.report("The key could not be saved");
        }
    }

    /** "••••••••3kQ2", or "" without a key. */
    public static String masked(String name) {
        String v = get(name);
        return v.isEmpty() ? "" : "\u2022".repeat(10) + (v.length() > 12 ? v.substring(v.length() - 4) : "");
    }
}
