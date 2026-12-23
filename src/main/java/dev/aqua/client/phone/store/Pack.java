package dev.aqua.client.phone.store;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.phone.os.PhoneData;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * One web app: a .zip with app.json, index.html, icon.png and whatever else the page needs. It is read into
 * memory and never unpacked to disk, so a bad file name inside it cannot reach any other file.
 */
public final class Pack {
    static final int MAX_ZIP = 8 << 20;
    private static final int MAX_UNPACKED = 24 << 20, MAX_FILES = 300;
    static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9_-]{0,31}");
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9 _@()+,.-]+(/[A-Za-z0-9 _@()+,.-]+)*");

    public final String id, name, version, author, description;
    public final int top, bottom;
    public final boolean dark;
    /** Null until {@link #read} was asked for the contents. */
    final Map<String, byte[]> files;

    private Pack(JsonObject o, Map<String, byte[]> files) throws IOException {
        id = PhoneData.text(o, "id", "");
        if (!ID.matcher(id).matches()) {
            throw new IOException("Its app.json has no proper id");
        }
        name = line(o, "name", 24);
        if (name.isEmpty()) {
            throw new IOException("Its app.json has no name");
        }
        version = line(o, "version", 16);
        author = line(o, "author", 40);
        description = line(o, "description", 400);
        int[] c = colors(o);
        top = c[0];
        bottom = c[1];
        dark = PhoneData.flag(o, "dark", true);
        this.files = files;
    }

    static String line(JsonObject o, String key, int max) {
        String s = PhoneData.text(o, key, "").replaceAll("[\\p{Cntrl}§]", " ").strip();
        return s.length() > max ? s.substring(0, max) : s;
    }

    static int[] colors(JsonObject o) {
        int[] c = {0xFF4A90E2, 0xFF2A5CB0};
        if (o.get("colors") instanceof JsonArray a) {
            for (int i = 0; i < 2 && i < a.size(); i++) {
                String s = a.get(i).isJsonPrimitive() ? a.get(i).getAsString() : "";
                if (s.matches("#[0-9a-fA-F]{6}")) {
                    c[i] = 0xFF000000 | Integer.parseInt(s.substring(1), 16);
                }
            }
        }
        return c;
    }

    static Pack read(Path zip) throws IOException {
        if (Files.size(zip) > MAX_ZIP) {
            throw new IOException("It is larger than 8 MB");
        }
        return read(Files.readAllBytes(zip));
    }

    /** Reads and checks a whole pack. The message of the exception is fit to show. */
    static Pack read(byte[] zip) throws IOException {
        if (zip.length > MAX_ZIP) {
            throw new IOException("It is larger than 8 MB");
        }
        Map<String, byte[]> files = new HashMap<>();
        int total = 0, count = 0;
        byte[] buf = new byte[16384];
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip), StandardCharsets.UTF_8)) {
            for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
                if (++count > MAX_FILES) {
                    throw new IOException("It holds too many files");
                }
                String n = e.getName();
                if (e.isDirectory()) {
                    n = n.substring(0, n.length() - 1);
                }
                if (n.length() > 200 || !NAME.matcher(n).matches() || ("/" + n + "/").contains("/../") || ("/" + n + "/").contains("/./")) {
                    throw new IOException("It holds a file with a forbidden name");
                }
                if (e.isDirectory()) {
                    continue;
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                for (int k; (k = in.read(buf)) > 0; ) {
                    total += k;
                    if (total > MAX_UNPACKED) {
                        throw new IOException("It is too large when unpacked");
                    }
                    out.write(buf, 0, k);
                }
                files.put(n, out.toByteArray());
            }
        } catch (IllegalArgumentException e) {
            throw new IOException("It is not a proper .zip file");
        }
        byte[] meta = files.get("app.json");
        if (meta == null || !files.containsKey("index.html")) {
            throw new IOException("It has no app.json or index.html");
        }
        JsonObject o;
        try {
            o = JsonParser.parseString(new String(meta, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IOException("Its app.json cannot be read");
        }
        if (PhoneData.number(o, "format", 1) > 1) {
            throw new IOException("It needs a newer version of Aqua");
        }
        return new Pack(o, files);
    }

    byte[] icon() {
        return files.get("icon.png");
    }

    /** The pack without its contents: they are read again when the app opens. */
    Pack light() {
        return new Pack(this);
    }

    private Pack(Pack p) {
        id = p.id;
        name = p.name;
        version = p.version;
        author = p.author;
        description = p.description;
        top = p.top;
        bottom = p.bottom;
        dark = p.dark;
        files = null;
    }

    static String appId(String id) {
        return "pack_" + id;
    }
}
