package dev.aqua.client.stream;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.util.Problems;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Small files under {@code config/aqua/stream}, written one after another off the client thread. */
public final class StreamFiles {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Aqua stream files");
        t.setDaemon(true);
        return t;
    });

    private StreamFiles() {}

    public static Path dir() {
        return Aqua.config().dir().resolve("stream");
    }

    @Nullable
    public static JsonObject read(String name) {
        Path p = dir().resolve(name);
        if (!Files.isRegularFile(p)) {
            return null;
        }
        try {
            JsonElement e = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
            return e.isJsonObject() ? e.getAsJsonObject() : null;
        } catch (IOException | RuntimeException e) {
            try {
                // Keep the broken file beside the new one, so nothing is lost silently.
                Files.move(p, p.resolveSibling(name + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // The next save replaces it.
            }
            Problems.report("Stream file " + name + " could not be read");
            return null;
        }
    }

    public static void write(String name, JsonObject o) {
        String text = GSON.toJson(o);
        WRITER.execute(() -> save(dir().resolve(name), text));
    }

    public static void writeText(Path file, String text, Runnable done) {
        WRITER.execute(() -> {
            if (save(file, text)) {
                done.run();
            }
        });
    }

    private static boolean save(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, text, StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            Problems.report("Could not save " + file.getFileName(), e);
            return false;
        }
    }

    /** Waits for everything written so far (when the game closes, and in tests). */
    public static void flush() {
        try {
            WRITER.submit(() -> {
            }).get(5, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            // The files are written when the writer gets to them.
        }
    }
}
