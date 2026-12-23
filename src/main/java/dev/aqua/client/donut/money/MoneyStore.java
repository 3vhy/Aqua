package dev.aqua.client.donut.money;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.util.Problems;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Small JSON files in {@code config/aqua/money}, read and written off the game thread, in order. */
public final class MoneyStore {
    private MoneyStore() {}

    private static final ExecutorService DISK = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Aqua money files");
        t.setDaemon(true);
        return t;
    });

    private static Path file(String name) {
        return Aqua.config().dir().resolve("money").resolve(name + ".json");
    }

    /** Reads a file; completes with null if it is missing. A damaged file is set aside, never overwritten. */
    public static CompletableFuture<JsonElement> read(String name) {
        Path f = file(name);
        return CompletableFuture.supplyAsync(() -> {
            if (!Files.isRegularFile(f)) {
                return null;
            }
            try {
                return JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8));
            } catch (Exception e) {
                try {
                    Files.move(f, f.resolveSibling(name + ".damaged-" + System.currentTimeMillis() + ".json"));
                } catch (IOException ignored) {
                    // Nothing more to do: the file stays where it is.
                }
                Problems.report("Could not read " + f.getFileName() + "; it was set aside", e);
                return null;
            }
        }, DISK);
    }

    public static void write(String name, @Nullable JsonElement content) {
        Path f = file(name);
        String text = content == null ? null : content.toString();
        DISK.execute(() -> {
            try {
                if (text == null) {
                    Files.deleteIfExists(f);
                    return;
                }
                Files.createDirectories(f.getParent());
                Path tmp = f.resolveSibling(name + ".tmp");
                Files.writeString(tmp, text, StandardCharsets.UTF_8);
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                Problems.report("Could not save " + f.getFileName(), e);
            }
        });
    }

    /** Waits for pending writes (when the game closes, and in tests). */
    public static void flush() {
        try {
            DISK.submit(() -> {}).get(5, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            // The game is closing: do not hold it up.
        }
    }
}
