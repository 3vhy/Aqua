package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.regex.Pattern;

/**
 * The player's own Donut SMP API key. It lives alone in {@code config/aqua/donut/api-key.txt}, which
 * no profile, export, share code or Copy Config reads, is only ever sent to api.donutsmp.net, and is
 * shown and logged nowhere (the screen shows its last four characters).
 */
public final class ApiKey {
    private ApiKey() {}

    private static final Pattern SHAPE = Pattern.compile("[A-Za-z0-9._\\-+/=]{16,512}");

    @Nullable private static String key;
    private static boolean loaded;

    public static Path file() {
        return Aqua.config().dir().resolve("donut").resolve("api-key.txt");
    }

    @Nullable
    static synchronized String get() {
        if (!loaded) {
            loaded = true;
            try {
                Path f = file();
                if (Files.isRegularFile(f) && Files.size(f) < 4096) {
                    String s = Files.readString(f, StandardCharsets.UTF_8).strip();
                    key = valid(s) ? s : null;
                }
            } catch (IOException | RuntimeException e) {
                key = null;
            }
        }
        return key;
    }

    public static boolean present() {
        return get() != null;
    }

    /** What the player pasted, without quotes, spaces or a leading "Bearer". */
    public static String clean(String pasted) {
        String s = pasted.strip();
        if (s.regionMatches(true, 0, "Bearer ", 0, 7)) {
            s = s.substring(7);
        }
        return s.replaceAll("[\\s\"'`]", "");
    }

    public static boolean valid(String s) {
        return SHAPE.matcher(s).matches();
    }

    /** Stores a key; false when it does not look like one or the file could not be written. */
    public static synchronized boolean set(String pasted) {
        String s = clean(pasted);
        if (!valid(s)) {
            return false;
        }
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling("api-key.tmp");
            Files.deleteIfExists(tmp);
            if (tmp.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                Files.createFile(tmp, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            }
            Files.writeString(tmp, s, StandardCharsets.UTF_8);
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            return false;
        }
        key = s;
        loaded = true;
        DonutApi.get().forgetAll();
        return true;
    }

    public static synchronized void remove() {
        key = null;
        loaded = true;
        try {
            Files.deleteIfExists(file());
        } catch (IOException ignored) {
            // The key is gone from memory; a file that cannot be deleted is emptied instead.
            try {
                Files.writeString(file(), "");
            } catch (IOException alsoIgnored) {
                // nothing more to do
            }
        }
        DonutApi.get().forgetAll();
    }

    /** "•••••••• 4f2a", never more than the last four characters. */
    public static String masked() {
        return mask(get());
    }

    static String mask(@Nullable String k) {
        return k == null ? "" : "••••••••••••  " + k.substring(k.length() - 4);
    }
}
