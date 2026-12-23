package dev.aqua.client.music;

import dev.aqua.client.Aqua;
import dev.aqua.client.AquaClient;
import dev.aqua.client.music.external.ExternalMedia;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Plays user-provided Ogg Vorbis files from {@code config/aqua/music} through Minecraft's sound
 * engine (Jukebox/Note Blocks volume). Lyrics come from a matching {@code .lrc} file and cover art
 * from a matching {@code .png}/{@code .jpg} or {@code cover.png}. Nothing is streamed or bundled.
 */
public final class MusicPlayer {
    private static final MusicPlayer INSTANCE = new MusicPlayer();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Aqua Music IO");
        t.setDaemon(true);
        return t;
    });

    /** Files the SoundLoader mixin may open, keyed by sound token. */
    record Pending(Path path, long offsetMs) {}

    static final ConcurrentHashMap<Integer, Pending> TOKENS = new ConcurrentHashMap<>();
    private static int nextToken = 1;

    public enum State { EMPTY, STOPPED, PLAYING, PAUSED }

    private volatile List<Track> library = List.of();
    private volatile boolean scanning;
    private int index = -1;
    private State state = State.EMPTY;
    private AquaMusicSound sound;
    private boolean sawPlaying;
    private long startedAt;
    private long pausedAt;
    private long pausedTotal;
    private long resumeAt;
    private int startWaitTicks;
    /** Loaded cover textures by cover file (most recently used last); a few are kept so switching back is instant. */
    private final java.util.LinkedHashMap<Path, Identifier> coverTextures = new java.util.LinkedHashMap<>(8, 0.75f, true);
    private final java.util.Set<Path> coverLoading = ConcurrentHashMap.newKeySet();
    private record DecodedCover(Path file, NativeImage image) {}

    private final java.util.concurrent.ConcurrentLinkedQueue<DecodedCover> decodedCovers = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private int coverSerial;
    private int lyricRecheck;
    private String lastError = "";
    private final ConcurrentHashMap<Path, List<LyricLine>> onlineLyrics = new ConcurrentHashMap<>();
    /** The last lookup per song: its result, whether it knew the song's length, and when it ended. */
    private record LyricLookup(LyricsFetcher.Result result, boolean knewLength, long at, String status) {}

    private final ConcurrentHashMap<Path, LyricLookup> lyricLookups = new ConcurrentHashMap<>();
    private final java.util.Set<Path> lyricsInFlight = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<Path, Path> onlineCovers = new ConcurrentHashMap<>();
    private final java.util.Set<Path> coverRequested = ConcurrentHashMap.newKeySet();
    private volatile String lyricStatus = "";
    private volatile String coverStatus = "";
    private final Random random = new Random();

    public static MusicPlayer get() {
        return INSTANCE;
    }

    public Path folder() {
        return Aqua.config().dir().resolve("music");
    }

    public List<Track> library() {
        return library;
    }

    public boolean scanning() {
        return scanning;
    }

    public String lastError() {
        return lastError;
    }

    /** Scans the music folder on a background thread. */
    public void rescan() {
        if (scanning) {
            return;
        }
        scanning = true;
        Path dir = folder();
        IO.execute(() -> {
            List<Track> out = new ArrayList<>();
            try {
                Files.createDirectories(dir);
                try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir)) {
                    for (Path p : ds) {
                        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                        if (Files.isRegularFile(p) && (n.endsWith(".ogg") || n.endsWith(".mp3") || n.endsWith(".wav")
                                || n.endsWith(".flac") || n.endsWith(".m4a"))) {
                            out.add(readTrack(p));
                        }
                    }
                }
            } catch (Exception e) {
                AquaClient.LOGGER.warn("Music folder scan failed", e);
            }
            out.sort((a, b) -> a.file().getFileName().toString().compareToIgnoreCase(b.file().getFileName().toString()));
            library = Collections.unmodifiableList(out);
            scanning = false;
        });
    }

    private static Track readTrack(Path p) {
        String file = p.getFileName().toString();
        String base = file.substring(0, file.lastIndexOf('.'));
        String title = base;
        String artist = "";
        int dash = base.indexOf(" - ");
        if (dash > 0) {
            artist = base.substring(0, dash).trim();
            title = base.substring(dash + 3).trim();
        }
        if (!file.toLowerCase(Locale.ROOT).endsWith(".ogg")) {
            return new Track(p, title, artist, -1, List.of(), null, false, "Unsupported format (use .ogg Vorbis)");
        }
        long duration = -1;
        boolean ok = true;
        String problem = "";
        byte[] embeddedPicture = null;
        try {
            OggInfo info = OggInfo.read(p);
            embeddedPicture = info.picture;
            if (!info.vorbis) {
                ok = false;
                problem = "Not an Ogg Vorbis file";
            } else {
                duration = info.durationMs;
                if (info.comments.containsKey("TITLE")) {
                    title = info.comments.get("TITLE");
                }
                if (info.comments.containsKey("ARTIST")) {
                    artist = info.comments.get("ARTIST");
                }
            }
        } catch (Exception e) {
            ok = false;
            problem = "Unreadable file";
        }
        List<LyricLine> lyrics = List.of();
        Path lrc = p.resolveSibling(base + ".lrc");
        if (Files.exists(lrc)) {
            try {
                if (Files.size(lrc) < 512 * 1024) {
                    lyrics = List.copyOf(LrcParser.parse(Files.readString(lrc, StandardCharsets.UTF_8)));
                }
            } catch (Exception e) {
                AquaClient.LOGGER.warn("Could not read lyrics {}", lrc);
            }
        }
        Path cover = null;
        for (String c : new String[]{base + ".png", base + ".jpg", base + ".jpeg", "cover.png", "cover.jpg", "folder.png", "folder.jpg"}) {
            Path cp = p.resolveSibling(c);
            if (Files.exists(cp)) {
                cover = cp;
                break;
            }
        }
        if (cover == null && embeddedPicture != null) {
            cover = saveEmbeddedCover(p, embeddedPicture);
        }
        return new Track(p, limit(title), limit(artist), duration, lyrics, cover, ok, problem);
    }

    /** Writes cover art embedded in a song to config/aqua/cache/covers so it loads like a cover file. */
    @Nullable
    private static Path saveEmbeddedCover(Path song, byte[] image) {
        try {
            Path dir = Aqua.config().dir().resolve("cache").resolve("covers");
            Files.createDirectories(dir);
            String key = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-1")
                    .digest((song.toAbsolutePath() + "|" + Files.getLastModifiedTime(song).toMillis()).getBytes(StandardCharsets.UTF_8)), 0, 10);
            Path file = dir.resolve("embedded_" + key + ".img");
            if (!Files.exists(file)) {
                Files.write(file, image);
            }
            return file;
        } catch (Exception e) {
            AquaClient.LOGGER.warn("Could not save the cover art embedded in {}", song.getFileName());
            return null;
        }
    }

    private static String limit(String s) {
        s = s.replaceAll("\\p{Cntrl}", "");
        return s.length() > 80 ? s.substring(0, 80) : s;
    }

    @Nullable
    private Track localCurrent() {
        List<Track> lib = library;
        return index >= 0 && index < lib.size() && state != State.EMPTY ? lib.get(index) : null;
    }

    /**
     * The other app's track when it should be shown instead of Aqua's own player: Aqua's own song
     * while it plays, otherwise a song playing in Spotify, otherwise Aqua's paused song, otherwise a
     * paused song in Spotify.
     */
    @Nullable
    private Track externalShown() {
        ExternalMedia em = ExternalMedia.get();
        Track et = em.track();
        if (et == null || state == State.PLAYING) {
            return null;
        }
        if (em.playing()) {
            return et;
        }
        return state == State.PAUSED ? null : et;
    }

    /** True while the shown song is playing in another app (Spotify, ...) rather than in Aqua. */
    public boolean isExternal() {
        return externalShown() != null;
    }

    /** "Spotify" etc. while showing another app's song, otherwise null. */
    @Nullable
    public String sourceApp() {
        return isExternal() ? ExternalMedia.get().appName() : null;
    }

    @Nullable
    public Track current() {
        Track ext = externalShown();
        return ext != null ? ext : localCurrent();
    }

    public State state() {
        if (externalShown() != null) {
            return ExternalMedia.get().playing() ? State.PLAYING : State.PAUSED;
        }
        return state;
    }

    public boolean isPlaying() {
        return state() == State.PLAYING;
    }

    private long resumedAt;

    public void play(int i) {
        play(i, 0);
    }

    public void play(int i, long offsetMs) {
        List<Track> lib = library;
        if (i < 0 || i >= lib.size()) {
            return;
        }
        Track t = lib.get(i);
        stopSound();
        index = i;
        if (!t.supported()) {
            lastError = t.title() + ": " + t.problem();
            Aqua.notifications().warn("Music", lastError);
            state = State.STOPPED;
            return;
        }
        int token = nextToken++;
        TOKENS.put(token, new Pending(t.file(), offsetMs));
        sound = new AquaMusicSound(token, volume());
        MinecraftClient.getInstance().getSoundManager().play(sound);
        state = State.PLAYING;
        sawPlaying = false;
        startWaitTicks = 0;
        startedAt = System.currentTimeMillis() - offsetMs;
        pausedTotal = 0;
        pausedAt = 0;
        requestCover(t);
        requestLyrics(t);
    }

    private void requestLyrics(Track t) {
        MusicModule m = Aqua.modules().get(MusicModule.class);
        if (!t.lyrics().isEmpty()) {
            lyricStatus = "Lyrics from .lrc file";
            return;
        }
        LyricLookup last = lyricLookups.get(t.file());
        if (last != null && !shouldRetry(last, t)) {
            lyricStatus = last.status();
            return;
        }
        if (m == null || !m.fetchOnline()) {
            lyricStatus = "";
            return;
        }
        if (isExternalTrack(t) && t.durationMs() <= 0 && ExternalMedia.get().trackAge() < 3000) {
            // Apps report the song's length a moment after its title; the length picks the right version.
            lyricStatus = "Waiting for the song's length…";
            return;
        }
        if (!lyricsInFlight.add(t.file())) {
            return;
        }
        lyricStatus = "Searching lyrics on LRCLIB…";
        String album = isExternalTrack(t) ? ExternalMedia.get().album() : "";
        LyricsFetcher.fetch(t, album).thenAccept(o -> {
            String status = switch (o.result()) {
                case SYNCED -> "Synced lyrics from LRCLIB";
                case PLAIN -> o.lines().isEmpty() ? "Only unsynced lyrics on LRCLIB (song length unknown)"
                        : "Unsynced lyrics from LRCLIB (timing estimated)";
                case INSTRUMENTAL -> "Instrumental (no lyrics)";
                case NOT_FOUND -> "No lyrics found on LRCLIB";
                case FAILED -> "Lyrics lookup failed: " + o.detail();
            };
            if (o.result() != LyricsFetcher.Result.FAILED) {
                onlineLyrics.put(t.file(), List.copyOf(o.lines()));
            }
            lyricLookups.put(t.file(), new LyricLookup(o.result(), t.durationMs() > 0, System.currentTimeMillis(), status));
            lyricsInFlight.remove(t.file());
            Track cur = current();
            if (cur != null && cur.file().equals(t.file())) {
                lyricStatus = status;
            }
        });
    }

    /**
     * A failed lookup is tried again after 30 seconds; a lookup made before the song's length was known
     * (the media controls often report it a moment late) is tried again once it is known.
     */
    private static boolean shouldRetry(LyricLookup last, Track t) {
        if (last.result() == LyricsFetcher.Result.FAILED) {
            return System.currentTimeMillis() - last.at() > 30_000;
        }
        // Found without knowing the length: it may be another version with other timings; look again.
        return last.result() != LyricsFetcher.Result.INSTRUMENTAL && !last.knewLength() && t.durationMs() > 0;
    }

    private static boolean isExternalTrack(Track t) {
        return t.file().getNameCount() > 0 && "external".equals(t.file().getName(0).toString());
    }

    /** Lyrics for a track: its .lrc file first, otherwise lyrics found online. Empty when lyrics are off. */
    public List<LyricLine> lyricsFor(@Nullable Track t) {
        if (t == null) {
            return List.of();
        }
        MusicModule m = Aqua.modules().get(MusicModule.class);
        if (m != null && !m.lyricsEnabled()) {
            return List.of();
        }
        if (!t.lyrics().isEmpty()) {
            return t.lyrics();
        }
        return onlineLyrics.getOrDefault(t.file(), List.of());
    }

    public String lyricStatus() {
        MusicModule m = Aqua.modules().get(MusicModule.class);
        return m != null && !m.lyricsEnabled() ? "Lyrics off" : lyricStatus;
    }

    /** Every step for the current song, one line each (shown when hovering the Music page status). */
    public List<String> diagnostics() {
        List<String> l = new java.util.ArrayList<>();
        Track t = current();
        ExternalMedia em = ExternalMedia.get();
        if (isExternal()) {
            l.add("Song: " + em.status());
            l.add("Position: " + (em.exactPosition() ? "reported by " + em.appName() : "estimated (" + em.appName()
                    + " does not report it; counted from the song change)"));
        } else {
            l.add("Song: " + (t == null ? "none" : "Aqua's own player"));
        }
        l.add("Length: " + (t != null && t.durationMs() > 0 ? dev.aqua.client.util.Session.format(t.durationMs()) : "unknown"));
        l.add("Cover: " + (coverStatus.isEmpty() ? "-" : coverStatus));
        l.add("Lyrics: " + (lyricStatus().isEmpty() ? "-" : lyricStatus()));
        return l;
    }

    /** One line about the cover of the current song, for the Music page. */
    public String coverStatus() {
        return coverStatus;
    }

    /** Restarts the current track from a position (used by the seek bar). */
    public void seek(long ms) {
        if (isExternal()) {
            ExternalMedia.get().seek(ms);
            return;
        }
        Track t = localCurrent();
        if (t == null) {
            return;
        }
        long clamped = Math.max(0, t.durationMs() > 0 ? Math.min(ms, t.durationMs() - 500) : ms);
        play(index, clamped);
    }

    public int index() {
        return index;
    }

    private float volume() {
        MusicModule m = Aqua.modules().get(MusicModule.class);
        return m != null ? m.volume() : 1f;
    }

    public void togglePause() {
        if (isExternal()) {
            ExternalMedia.get().togglePause();
            return;
        }
        if (state == State.PLAYING) {
            pause();
        } else if (state == State.PAUSED) {
            resume();
        } else if (!library.isEmpty()) {
            play(Math.max(0, index));
        }
    }

    public void pause() {
        if (state != State.PLAYING || sound == null) {
            return;
        }
        // Minecraft's sound manager has no per-instance pause; stop and remember the position.
        pausedAt = System.currentTimeMillis();
        resumeAt = positionMs();
        MinecraftClient.getInstance().getSoundManager().stop(sound);
        state = State.PAUSED;
    }

    public void resume() {
        if (state != State.PAUSED) {
            return;
        }
        // Restart the stream and skip decoded audio up to the paused position.
        play(index, resumeAt);
    }

    public void next() {
        if (isExternal()) {
            ExternalMedia.get().next();
            return;
        }
        List<Track> lib = library;
        if (lib.isEmpty()) {
            return;
        }
        MusicModule m = Aqua.modules().get(MusicModule.class);
        int n = (m != null && m.shuffle()) ? random.nextInt(lib.size()) : (index + 1) % lib.size();
        play(n);
    }

    public void previous() {
        if (isExternal()) {
            ExternalMedia.get().previous();
            return;
        }
        List<Track> lib = library;
        if (lib.isEmpty()) {
            return;
        }
        if (positionMs() > 3000) {
            play(index);
        } else {
            play((index - 1 + lib.size()) % lib.size());
        }
    }

    public void stop() {
        stopSound();
        state = library.isEmpty() ? State.EMPTY : State.STOPPED;
    }

    private void stopSound() {
        if (sound != null) {
            MinecraftClient.getInstance().getSoundManager().stop(sound);
            sound = null;
        }
    }

    public long positionMs() {
        if (isExternal()) {
            return ExternalMedia.get().positionMs();
        }
        if (state == State.EMPTY || state == State.STOPPED) {
            return 0;
        }
        long now = state == State.PAUSED ? pausedAt : System.currentTimeMillis();
        long p = now - startedAt - pausedTotal;
        Track t = localCurrent();
        if (t != null && t.durationMs() > 0) {
            p = Math.min(p, t.durationMs());
        }
        return Math.max(0, p);
    }

    /** Index of the lyric line active at the current position, or -1. */
    public int lyricIndex() {
        Track t = current();
        List<LyricLine> lines = lyricsFor(t);
        if (t == null || lines.isEmpty()) {
            return -1;
        }
        long pos = positionMs();
        int idx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timeMs() <= pos) {
                idx = i;
            } else {
                break;
            }
        }
        return idx;
    }

    @Nullable
    private Path externalLyricsFor;
    @Nullable
    private Path externalCoverFor;

    public void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ExternalMedia.get().tick();
        Track ext = externalShown();
        if (ext != null) {
            if (!ext.file().equals(externalLyricsFor)) {
                externalLyricsFor = ext.file();
                externalCoverFor = null;
                requestLyrics(ext);
            } else if (++lyricRecheck % 20 == 0) {
                // Once a second: retry a failed lookup, or look again now the song's length is known.
                requestLyrics(ext);
            }
        } else if (externalLyricsFor != null) {
            externalLyricsFor = null;
            externalCoverFor = null;
            Track local = localCurrent();
            if (local != null && state != State.STOPPED && state != State.EMPTY) {
                requestCover(local);
                requestLyrics(local);
            }
        }
        // Covers are decoded on a worker thread; textures are created here, on the game thread.
        DecodedCover dc;
        while ((dc = decodedCovers.poll()) != null) {
            Identifier id = Identifier.of("aqua", "dynamic/music_cover_" + (coverSerial++));
            mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "aqua_cover", dc.image()));
            Identifier old = coverTextures.put(dc.file(), id);
            if (old != null) {
                mc.getTextureManager().destroyTexture(old);
            }
            coverLoading.remove(dc.file());
            while (coverTextures.size() > 6) {
                var eldest = coverTextures.entrySet().iterator().next();
                mc.getTextureManager().destroyTexture(eldest.getValue());
                coverTextures.remove(eldest.getKey());
            }
        }
        Track shown = current();
        if (shown != null && state() != State.EMPTY) {
            requestCover(shown);
        }
        if (state == State.PLAYING) {
            if (mc.isPaused()) {
                // Game paused (singleplayer): the sound engine pauses sources, so pause the clock too.
                pausedTotal += 50;
            }
            if (sound != null) {
                boolean playing = mc.getSoundManager().isPlaying(sound);
                if (playing) {
                    sawPlaying = true;
                } else if (sawPlaying || ++startWaitTicks > 100) {
                    Track t = localCurrent();
                    boolean finished = t != null && (t.durationMs() <= 0 || positionMs() > t.durationMs() - 1500);
                    sound = null;
                    if (finished || !sawPlaying) {
                        if (!sawPlaying) {
                            lastError = "Playback could not start";
                        }
                        MusicModule m = Aqua.modules().get(MusicModule.class);
                        if (m != null && m.repeatOne()) {
                            play(index);
                        } else if (m == null || m.autoAdvance()) {
                            next();
                        } else {
                            state = State.STOPPED;
                        }
                    } else if (System.currentTimeMillis() - resumedAt > 3000) {
                        // The game stops every sound when you change worlds or packs: carry on where it was.
                        resumedAt = System.currentTimeMillis();
                        play(index, positionMs());
                    } else {
                        state = State.STOPPED;
                    }
                }
            }
        }
        if (state == State.EMPTY && !library.isEmpty()) {
            state = State.STOPPED;
            index = Math.max(index, 0);
        }
    }

    public void applyVolume() {
        if (sound != null) {
            sound.setVolume(volume());
        }
    }

    /** Cover image for a track: its own file (or embedded / Spotify art), else one found online. */
    @Nullable
    private Path coverPath(@Nullable Track t) {
        if (t == null) {
            return null;
        }
        return t.cover() != null ? t.cover() : onlineCovers.get(t.file());
    }

    private void requestCover(Track t) {
        Path p = coverPath(t);
        if (p == null) {
            MusicModule m = Aqua.modules().get(MusicModule.class);
            String from = isExternalTrack(t) ? ExternalMedia.get().appName() : "the file";
            if (m != null && m.fetchCovers() && coverRequested.add(t.file())) {
                coverStatus = "No cover from " + from + "; looking one up online…";
                CoverFetcher.fetch(t).thenAccept(found -> {
                    if (found != null) {
                        onlineCovers.put(t.file(), found);
                    } else {
                        coverStatus = "No cover from " + from + " and none found online";
                    }
                });
            } else if (!coverRequested.contains(t.file())) {
                coverStatus = "No cover from " + from;
            }
            return;
        }
        if (coverTextures.containsKey(p)) {
            coverStatus = "Cover loaded" + (isExternalTrack(t) ? " (from " + ExternalMedia.get().appName() + ")" : "");
            return;
        }
        if (!coverLoading.add(p)) {
            return;
        }
        coverStatus = "Loading cover…";
        IO.execute(() -> {
            try {
                if (Files.size(p) > 8L * 1024 * 1024) {
                    throw new java.io.IOException("the image is larger than 8 MB");
                }
                decodedCovers.add(new DecodedCover(p, decodeCover(p)));
            } catch (Exception e) {
                coverStatus = "Cover could not be read: " + e.getMessage();
                AquaClient.LOGGER.warn("Could not load cover art {}: {}", p, e.toString());
                // Leave it marked as loading so a broken file is not decoded again every tick.
            }
        });
    }

    /**
     * Decodes a cover (JPEG, PNG, BMP, GIF ...) into a texture image of at most 256 pixels. Spotify's
     * covers are JPEG, which Minecraft's own image loader refuses ("Bad PNG Signature"), so they are
     * decoded with the STB decoder that ships with Minecraft, or Java's image reader if that fails.
     * Pixels go into the NativeImage as ARGB; setColorArgb stores them in the texture's own order.
     */
    static NativeImage decodeCover(Path p) throws java.io.IOException {
        byte[] bytes = Files.readAllBytes(p);
        int[] argb;
        int w, h;
        java.nio.ByteBuffer buf = org.lwjgl.system.MemoryUtil.memAlloc(bytes.length);
        try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
            buf.put(bytes).flip();
            java.nio.IntBuffer pw = stack.mallocInt(1), ph = stack.mallocInt(1), pc = stack.mallocInt(1);
            java.nio.ByteBuffer px = org.lwjgl.stb.STBImage.stbi_load_from_memory(buf, pw, ph, pc, 4);
            if (px != null) {
                w = pw.get(0);
                h = ph.get(0);
                argb = new int[w * h];
                for (int i = 0; i < argb.length; i++) {
                    int r = px.get(i * 4) & 0xFF, g = px.get(i * 4 + 1) & 0xFF, b = px.get(i * 4 + 2) & 0xFF, a = px.get(i * 4 + 3) & 0xFF;
                    argb[i] = a << 24 | r << 16 | g << 8 | b;
                }
                org.lwjgl.stb.STBImage.stbi_image_free(px);
            } else {
                java.awt.image.BufferedImage src = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
                if (src == null) {
                    throw new java.io.IOException("unsupported image format (" + org.lwjgl.stb.STBImage.stbi_failure_reason() + ")");
                }
                w = src.getWidth();
                h = src.getHeight();
                argb = src.getRGB(0, 0, w, h, null, 0, w);
            }
        } finally {
            org.lwjgl.system.MemoryUtil.memFree(buf);
        }
        if (w <= 0 || h <= 0) {
            throw new java.io.IOException("empty image");
        }
        // Scale down to at most 256 pixels (box filter), fully opaque.
        float k = Math.min(1f, 256f / Math.max(w, h));
        int ow = Math.max(1, Math.round(w * k)), oh = Math.max(1, Math.round(h * k));
        NativeImage out = new NativeImage(ow, oh, false);
        for (int y = 0; y < oh; y++) {
            int y0 = y * h / oh, y1 = Math.max(y0 + 1, (y + 1) * h / oh);
            for (int x = 0; x < ow; x++) {
                int x0 = x * w / ow, x1 = Math.max(x0 + 1, (x + 1) * w / ow);
                long r = 0, g = 0, b = 0, n = 0;
                for (int yy = y0; yy < y1; yy++) {
                    for (int xx = x0; xx < x1; xx++) {
                        int c = argb[yy * w + xx];
                        r += (c >> 16) & 0xFF;
                        g += (c >> 8) & 0xFF;
                        b += c & 0xFF;
                        n++;
                    }
                }
                out.setColorArgb(x, y, 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n));
            }
        }
        return out;
    }

    /** The current song's cover texture, or null while it loads or when there is none (a placeholder is drawn then). */
    @Nullable
    public Identifier cover() {
        Path p = coverPath(current());
        return p == null ? null : coverTextures.get(p);
    }

    /** Opens the stream for a sound token (called by the SoundLoader mixin on the loader thread). */
    @Nullable
    public static net.minecraft.client.sound.AudioStream openStream(int token) throws java.io.IOException {
        Pending p = TOKENS.remove(token);
        if (p == null) {
            return null;
        }
        net.minecraft.client.sound.OggAudioStream ogg =
                new net.minecraft.client.sound.OggAudioStream(new java.io.BufferedInputStream(Files.newInputStream(p.path())));
        return p.offsetMs() > 0 ? new SkippingAudioStream(ogg, p.offsetMs()) : ogg;
    }
}
