package dev.aqua.client.module.cosmetic;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.music.LyricLine;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.music.Track;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.SkyText;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * The words of the song (or your own), in one of three places: in front of you, one word at a time;
 * large in the sky, coming round to the side you look at; or at one spot of the world that never moves.
 */
public final class SkyLyrics extends Module implements WorldEffect {
    public enum Source implements EnumSetting.Displayable {
        LYRICS("Synced lyrics"), CUSTOM("Custom text");
        final String l;

        Source(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Where implements EnumSetting.Displayable {
        SKY("In the sky, where I look"), FRONT("In front of me, word by word"), FIXED("At a place I choose");
        final String l;

        Where(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Stay implements EnumSetting.Displayable {
        WORLD("At one place in the world"), SKY("In the sky, like the moon");
        final String l;

        Stay(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Style implements EnumSetting.Displayable {
        GLOW("Glow"), NEON("Neon"), SOLID("Solid 3D"), AURORA("Aurora"), HOLOGRAM("Hologram");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Karaoke implements EnumSetting.Displayable {
        WORDS("Word by word"), LINES("Line by line");
        final String l;

        Karaoke(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Source> source = add(new EnumSetting<>("source", "Source", Source.LYRICS));
    private final StringSetting text = add(new StringSetting("text", "Custom text", "aqua", 48).visibleWhen(this::isCustom));
    private final EnumSetting<Where> where = add(new EnumSetting<>("where", "Where", Where.SKY)
            .describe("In the sky: large, and it comes round when you turn. In front: each word as it is sung, always before your eyes"));
    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Style", Style.GLOW));
    private final EnumSetting<Karaoke> karaoke = add(new EnumSetting<>("karaoke", "Progress", Karaoke.WORDS)
            .describe("Word by word follows the singer: exactly when the lyrics have word times, otherwise estimated from the length of the line")
            .visibleWhen(() -> !isCustom()));
    private final ColorSetting color = add(new ColorSetting("color", "Text colour", 0xFFFFFFFF, false, false));
    private final ColorSetting glow = add(new ColorSetting("glow", "Glow colour", 0xFF52E4F2, false, true));
    private final ActionSetting place = add(new ActionSetting("place", "Place it where I look", "Place here", this::placeHere).visibleWhen(this::isFixed));
    private final NumberSetting bearing = add(new NumberSetting("bearing", "Direction", 0, 0, 359, 1).unit("\u00b0")
            .describe("Compass direction of the text: 0 south, 90 west, 180 north, 270 east").visibleWhen(this::isFixed));
    // New ids: the old "distance", "size" and "height" were for small text that floated in front of the camera.
    private final NumberSetting height = add(new NumberSetting("sky_height", "Height", 24, 2, 70, 1).unit("\u00b0")
            .describe("How high above the horizon").visibleWhen(() -> !isFront()));
    private final NumberSetting distance = add(new NumberSetting("sky_distance", "Distance", 110, 30, 240, 5).unit(" blocks").visibleWhen(() -> !isFront()));
    private final NumberSetting size = add(new NumberSetting("sky_size", "Size", 9.0, 2.0, 24.0, 0.5).unit(" blocks").visibleWhen(() -> !isFront()));
    private final NumberSetting frontSize = add(new NumberSetting("front_size", "Word size", 1.0, 0.4, 2.0, 0.1).visibleWhen(this::isFront));
    private final NumberSetting frontHeight = add(new NumberSetting("front_height", "Above the crosshair", 11, -20, 25, 1).unit("\u00b0").visibleWhen(this::isFront));
    private final EnumSetting<Stay> stay = add(new EnumSetting<>("stay", "Stays", Stay.WORLD)
            .describe("At one place: you can walk towards it. Like the moon: same direction wherever you go").visibleWhen(this::isFixed));
    private final BoolSetting terrain = add(new BoolSetting("terrain", "Behind hills and buildings", true)
            .describe("Off: the text shows through everything").visibleWhen(() -> !isFront()));
    private final BoolSetting showNext = add(new BoolSetting("show_next", "Show next line", true)
            .describe("The coming line, smaller and dimmer, under the current one").visibleWhen(() -> !isCustom() && !isFront()));
    private final NumberSetting glowStrength = add(new NumberSetting("glow_strength", "Glow", 0.8, 0.0, 1.0, 0.05)
            .describe("How strongly the letters glow"));
    private final NumberSetting opacity = add(new NumberSetting("opacity", "Opacity", 1.0, 0.2, 1.0, 0.05));
    /** Whether a direction has been chosen; until then the text appears where you first look. */
    private final BoolSetting placed = add(new BoolSetting("placed", "Placed", false).visibleWhen(() -> false));

    /** What is on screen: the current line, the one it replaced (leaving) and the coming one. */
    private String shown = "";
    private String leaving = "";
    private String upcoming = "";
    /** Which song and line is shown ("" when nothing): a repeated line still counts as a new line. */
    private String shownKey = "";
    private boolean slide = true;
    /** The spot the text is arranged around (World). */
    private Vec3d centre;
    /** 0 -> 1 over a change of line (the old one slides up and fades, the new one rises from below). */
    private final Anim change = new Anim(1f, 420f);
    private final Anim presence = new Anim(0f, 300f);
    private final Anim pausedDim = new Anim(0f, 250f);
    /** 1 while the text is in place; goes to 0 and back when it moves to a new spot because you left the old one. */
    private final Anim settled = new Anim(1f, 700f);
    private int lastIndex = -2;
    private String lastTrack = "";

    public SkyLyrics() {
        super("sky_lyrics", "Sky Lyrics", "The words of your song, or your own, written large across the sky.", Category.RENDER, false,
                "lyrics text", "sky text", "3d text", "song lyrics", "karaoke");
    }

    private boolean isCustom() {
        return source.is(Source.CUSTOM);
    }

    private boolean isFront() {
        return where.is(Where.FRONT);
    }

    private boolean isFixed() {
        return where.is(Where.FIXED);
    }

    /** The highlighted line and the coming one (used by the in-game tests). */
    public String shownLine() {
        return shown;
    }

    public String upcomingLine() {
        return upcoming;
    }

    /** How much of the current line has been sung, in letters. */
    public float sung() {
        return sungNow;
    }

    /** The middle of the text in the world (null when nothing is shown); used by the in-game tests. */
    @org.jetbrains.annotations.Nullable
    public Vec3d anchor() {
        return shown.isEmpty() || centre == null ? null : isFront() ? SkyText.middle(centre, FRONT, turn, tilt)
                : SkyText.middle(centre, distance.f(), isFixed() ? bearing.f() : turn, height.f());
    }

    /** The word before your eyes ("In front of me"); used by the in-game tests. */
    public String word() {
        return word;
    }

    /** Puts the text exactly where the camera looks, and keeps it there. */
    public void placeHere() {
        if (mc.player == null) {
            return;
        }
        var cam = mc.gameRenderer.getCamera();
        // Behind the camera's own view, not a third-person one.
        float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
        bearing.set((double) Math.floorMod(Math.round(yaw), 360));
        height.set((double) Math.max(2, Math.min(70, Math.round(-pitch))));
        centre = mc.options.getPerspective().isFirstPerson() ? cam.getCameraPos() : mc.player.getEyePos();
        placed.set(true);
        where.set(Where.FIXED);
        settled.snap(1f);
    }

    /** The state of the music this frame. */
    private record Now(String track, int index, String line, String next, float sung, boolean paused, boolean stopped) {}

    private static final float ALL = 1e6f;

    private Now now() {
        if (isCustom()) {
            return new Now("custom", 0, text.get(), "", ALL, false, text.get().isEmpty());
        }
        MusicPlayer mp = MusicPlayer.get();
        Track t = mp == null ? null : mp.current();
        if (t == null) {
            return new Now("", -1, "", "", 0, false, true);
        }
        List<LyricLine> lines = mp.lyricsFor(t);
        int idx = mp.lyricIndex();
        LyricLine cur = idx >= 0 && idx < lines.size() ? lines.get(idx) : null;
        LyricLine nxt = idx + 1 >= 0 && idx + 1 < lines.size() ? lines.get(idx + 1) : null;
        String line = cur == null ? "" : cur.text().strip();
        float s = karaoke.is(Karaoke.LINES) || cur == null ? ALL
                : progress(cur, line, nxt != null ? nxt.timeMs() : cur.timeMs() + 5000, mp.positionMs());
        return new Now(t.file().toString(), idx, line, nxt == null ? "" : nxt.text().strip(), s, !mp.isPlaying(), false);
    }

    /** How many letters of the line have been sung by {@code pos}. */
    public static float progress(LyricLine line, String text, long until, long pos) {
        long[] w = line.words();
        if (w.length >= 2) {
            if (pos < w[1]) {
                return 0;
            }
            for (int i = w.length - 2; i >= 0; i -= 2) {
                if (pos >= w[i + 1]) {
                    float from = w[i], to = i + 2 < w.length ? w[i + 2] : text.length();
                    long end = i + 3 < w.length ? w[i + 3] : Math.min(until, w[i + 1] + 1200);
                    return from + (to - from) * Math.min(1f, (pos - w[i + 1]) / (float) Math.max(80, end - w[i + 1]));
                }
            }
        }
        // No word times: people sing roughly 14 letters a second at most and leave a breath at the end of a line.
        float span = Math.max(300, Math.min((until - line.timeMs()) * 0.88f, 900 + text.length() * 125f));
        float t = Math.max(0, Math.min(1, (pos - line.timeMs()) / span));
        // Whole words at a time, each taking time by its length: even pace over letters, spaces are free.
        float letters = 0, total = Math.max(1, text.chars().filter(c -> c != ' ').count());
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) != ' ') {
                letters++;
                if (letters / total >= t) {
                    return i + 1 - (letters - t * total);
                }
            }
        }
        return text.length();
    }

    @Override
    public void onTick() {
        // Prepare any new letters (accents, other scripts) outside of world rendering.
        if (mc.player != null) {
            Now n = now();
            for (String l : new String[]{n.line(), n.next()}) {
                if (!l.isEmpty()) {
                    SkyText.prepare(l);
                }
            }
        }
    }

    @Override
    protected void onDisable() {
        reset();
        centre = null;
    }

    private void reset() {
        shown = leaving = upcoming = shownKey = word = wordBefore = "";
        wordKey = -1;
        turn = Float.NaN;
        lastIndex = -2;
        presence.snap(0f);
        change.snap(1f);
    }

    /** Keeps {@link #centre}: it only moves when you have gone so far that the text would be behind you or overhead. */
    private Vec3d keepCentre(Fx fx) {
        if (!placed.on()) {
            // First use: ahead of you, at the usual height.
            bearing.set((double) Math.floorMod(Math.round(mc.player.getYaw()), 360));
            placed.set(true);
        }
        if (stay.is(Stay.SKY)) {
            settled.snap(1f);
            return centre = fx.cam;
        }
        if (centre == null) {
            centre = fx.cam;
            settled.snap(1f);
        }
        double r = distance.d();
        Vec3d mid = SkyText.middle(centre, distance.f(), bearing.f(), height.f());
        double away = Math.hypot(fx.cam.x - centre.x, fx.cam.z - centre.z);
        boolean lost = Math.hypot(mid.x - fx.cam.x, mid.z - fx.cam.z) < r * 0.3 || away > r * 1.6 || Math.abs(fx.cam.y - centre.y) > r;
        settled.target(lost ? 0f : 1f);
        if (lost && settled.get() < 0.03f) {
            centre = fx.cam;
        }
        return centre;
    }

    /** How far away the words in front of you are, in blocks. */
    private static final float FRONT = 7f;
    /** Where the text is now, in degrees, on its way to where you look; NaN before the first frame. */
    private float turn = Float.NaN, tilt;
    private boolean coming;
    private long lastFrame;
    private String word = "", wordBefore = "";
    private int wordKey = -1;
    private final Anim wordIn = new Anim(1f, 200f);

    /**
     * Brings the text to the side you look at. In front of you it trails your eyes by a moment. In the sky it
     * rests while you look around a little, and comes round when you turn further or a new line begins.
     */
    private void follow(Fx fx, boolean newLine) {
        var cam = mc.gameRenderer.getCamera();
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        centre = fx.cam;
        settled.snap(1f);
        float yaw = cam.getYaw(), up = -cam.getPitch() + frontHeight.f();
        if (Float.isNaN(turn)) {
            turn = yaw;
            tilt = up;
        }
        float off = MathHelper.wrapDegrees(yaw - turn);
        if (isFront()) {
            float k = 1f - (float) Math.exp(-dt * 14f);
            turn += off * k;
            tilt += (up - tilt) * k;
        } else {
            coming = (coming || newLine || Math.abs(off) > 28f) && Math.abs(off) > 0.5f;
            if (coming) {
                turn += off * (1f - (float) Math.exp(-dt * 5f));
            }
        }
        turn = MathHelper.wrapDegrees(turn);
    }

    /** The place of the word being sung in the line: its first letter and the one after its last; null before the first. */
    static int[] wordAt(String line, float sung) {
        int[] found = null;
        for (int i = 0; i < line.length(); i++) {
            if (line.charAt(i) != ' ' && (i == 0 || line.charAt(i - 1) == ' ') && i < sung) {
                int end = line.indexOf(' ', i);
                found = new int[]{i, end < 0 ? line.length() : end};
            }
        }
        return found;
    }

    /** One word at a time before your eyes: the new one springs up, the one before drifts away above it. */
    private void inFront(Fx fx, VertexConsumerProvider vcp, Now n) {
        boolean whole = n.sung() >= ALL;
        int[] at = whole ? new int[]{0, shown.length()} : wordAt(shown, n.sung());
        int key = at == null || shown.isEmpty() ? -1 : shownKey.hashCode() * 31 + at[0];
        if (key != wordKey) {
            wordBefore = word;
            word = key == -1 ? "" : shown.substring(at[0], at[1]);
            wordKey = key;
            wordIn.snap(0f).target(1f);
        }
        presence.target(1f);
        float alpha = presence.get() * opacity.f() * (1f - 0.45f * pausedDim.get()), t = wordIn.get();
        SkyText sky = new SkyText(fx, vcp, centre, FRONT, turn, tilt, true);
        float h = 0.95f * frontSize.f();
        if (!wordBefore.isEmpty() && t < 1f) {
            front(sky, wordBefore, h * 1.25f * Anim.easeInOutCubic(t), h * (1f - 0.35f * t), (1f - t) * (1f - t) * alpha, 0.5f * (1f - t), whole);
        }
        if (!word.isEmpty()) {
            float back = t - 1f, spring = 1f + 2.7f * back * back * back + 1.7f * back * back;
            front(sky, word, 0f, h * (0.55f + 0.45f * spring), Math.min(1f, t * 2.2f) * alpha, 1f, whole);
        }
    }

    private void front(SkyText sky, String s, float y, float h, float alpha, float lit, boolean line) {
        if (line) {
            // A whole line (line by line, or your own text) is smaller, in two rows if need be.
            h *= 0.62f;
        }
        String[] rows = line ? rows(s, h, FRONT * 0.75f) : new String[]{s};
        for (int i = 0; i < rows.length; i++) {
            float fit = Math.min(1f, FRONT * 1.05f / Math.max(0.01f, SkyText.width(rows[i], h)));
            styled(sky, rows[i], y + ((rows.length - 1) / 2f - i) * h * 1.35f, h * fit, ALL, alpha, lit);
        }
    }

    /** Splits a line that would wrap too far around the sky into two. */
    private static String[] rows(String line, float h, float radius) {
        if (SkyText.width(line, h) < radius * 1.45f) {
            return new String[]{line};
        }
        int best = -1;
        for (int i = 1; i < line.length() - 1; i++) {
            if (line.charAt(i) == ' ' && (best < 0 || Math.abs(i - line.length() / 2) < Math.abs(best - line.length() / 2))) {
                best = i;
            }
        }
        return best < 0 ? new String[]{line} : new String[]{line.substring(0, best), line.substring(best + 1)};
    }

    private float sungNow;

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (mc.player == null) {
            return;
        }
        Now n = now();
        if (n.stopped() || !n.track().equals(lastTrack)) {
            // Music stopped or a new song: the old words go at once.
            if (!shown.isEmpty() || !leaving.isEmpty()) {
                reset();
            }
            lastTrack = n.track();
            if (n.stopped()) {
                return;
            }
        }
        String key = n.track() + "#" + n.index();
        boolean newLine = !key.equals(shownKey);
        if (newLine || isCustom() && !shown.equals(n.line())) {
            boolean next = n.index() == lastIndex + 1;
            leaving = next ? shown : "";
            shown = n.line();
            shownKey = key;
            // One line on: slide. A seek or skip: just fade in the right line.
            slide = next;
            change.snap(0f).target(1f);
            lastIndex = n.index();
        }
        sungNow = n.sung();
        upcoming = showNext.on() ? n.next() : "";
        pausedDim.target(n.paused() ? 1f : 0f);
        presence.target(shown.isEmpty() && upcoming.isEmpty() ? 0f : 1f);
        if (!isFixed()) {
            follow(fx, newLine);
            if (isFront()) {
                inFront(fx, vcp, n);
                return;
            }
        }
        Vec3d c0 = isFixed() ? keepCentre(fx) : centre;
        float pres = presence.get() * opacity.f() * (1f - 0.45f * pausedDim.get()) * settled.get();
        if (pres < 0.01f) {
            return;
        }
        SkyText sky = new SkyText(fx, vcp, c0, distance.f(), isFixed() ? bearing.f() : turn, height.f(), !terrain.on());
        float c = Anim.easeInOutCubic(change.get());
        float h = size.f(), gap = h * 1.55f, small = 0.52f;
        if (slide && !leaving.isEmpty() && c < 1f) {
            write(sky, leaving, gap * 0.9f * c, h * (1f - 0.2f * c), ALL, (1f - c) * pres, 0.6f * (1f - c));
        }
        float below = 0;
        if (!shown.isEmpty()) {
            float scale = slide ? small + (1f - small) * c : 1f;
            float dim = slide ? 0.45f + 0.55f * c : c;
            below = write(sky, shown, slide ? -gap * 0.85f * (1f - c) : 0f, h * scale, n.sung(), dim * pres, c);
        }
        if (!upcoming.isEmpty()) {
            write(sky, upcoming, -below - h * 1.2f, h * small, 0f, 0.55f * c * pres, 0f);
        }
    }

    /** Writes one lyric line in the chosen style; returns how far it reaches below {@code y}. */
    private float write(SkyText sky, String line, float y, float h, float sung, float alpha, float lit) {
        String[] rows = rows(line, h, distance.f());
        float step = h * 1.3f;
        int from = 0;
        for (int r = 0; r < rows.length; r++) {
            float ry = y + (rows.length - 1) * step / 2f - r * step;
            styled(sky, rows[r], ry, h, sung >= ALL ? ALL : Math.max(0, Math.min(rows[r].length(), sung - from)), alpha, lit);
            from += rows[r].length() + 1;
        }
        return (rows.length - 1) * step / 2f;
    }

    private void styled(SkyText sky, String s, float y, float h, float sung, float a, float lit) {
        int base = color.color(), halo = glow.color();
        float g = glowStrength.f() * lit * a;
        float t = (System.currentTimeMillis() % 1_000_000L) / 1000f;
        float rise = sung < ALL && sung > 0 && sung < s.length() ? 0.07f : 0f;
        // Words still to come are there, but quiet.
        java.util.function.BiFunction<Integer, Float, Integer> voice = (c, done) -> Colors.fade(c, a * (0.38f + 0.62f * done));
        switch (style.get()) {
            case GLOW -> {
                if (g > 0.01f) {
                    sky.glow(s, y, h, sung, rise, 1f, (u, top, done) -> Colors.fade(halo, g * (0.25f + 0.75f * done)));
                }
                sky.line(s, y, h, 0, sung, rise, (u, top, done) -> voice.apply(top ? base : Colors.lerp(base, halo, 0.22f), done));
            }
            case NEON -> {
                float hum = 0.94f + 0.06f * (float) Math.sin(t * 31);
                sky.glow(s, y, h, sung, rise, 1.7f, (u, top, done) -> Colors.fade(halo, Math.min(1f, g * 1.5f) * hum * (0.2f + 0.8f * done)));
                sky.glow(s, y, h, sung, rise, 0.55f, (u, top, done) -> Colors.fade(halo, a * hum * (0.3f + 0.7f * done)));
                sky.line(s, y, h, 0, sung, rise, (u, top, done) -> voice.apply(Colors.lerp(halo, 0xFFFFFFFF, 0.25f + 0.6f * done), done));
            }
            case SOLID -> {
                int side = Colors.darken(Colors.lerp(base, halo, 0.6f), 0.35f);
                if (g > 0.01f) {
                    sky.glow(s, y, h, sung, rise, 1.3f, (u, top, done) -> Colors.fade(halo, g * 0.6f * done));
                }
                int layers = 10;
                for (int k = layers; k >= 1; k--) {
                    float d = k / (float) layers;
                    // Each layer a little smaller to the eye and lower, so the block shows its underside.
                    sky.line(s, y - h * 0.10f * d, h, -h * 0.30f * d, sung, rise, (u, top, done) -> Colors.withAlpha(Colors.darken(side, 0.45f * d), a));
                }
                sky.line(s, y, h, 0, sung, rise, (u, top, done) -> Colors.withAlpha(Colors.lerp(Colors.darken(base, 0.5f), top ? base : Colors.lerp(base, halo, 0.35f), done), a));
            }
            case AURORA -> {
                int[] sky3 = {0xFF5CF2B8, 0xFF4CC9FF, 0xFFB07CFF, 0xFFFF7AC8};
                SkyText.Ink ink = (u, top, done) -> {
                    float p = u * 2.2f + t * 0.16f + (top ? 0.35f : 0);
                    float f = (p % 1f) * 4;
                    int i = (int) f;
                    return Colors.lerp(sky3[i & 3], sky3[(i + 1) & 3], f - i);
                };
                if (g > 0.01f) {
                    sky.glow(s, y, h, sung, rise, 1.4f, (u, top, done) -> Colors.fade(ink.at(u, top, done), g * (0.3f + 0.7f * done)));
                }
                sky.line(s, y, h, 0, sung, rise, (u, top, done) -> voice.apply(Colors.lerp(ink.at(u, top, done), 0xFFFFFFFF, top ? 0.55f : 0.15f), done));
            }
            case HOLOGRAM -> {
                float jitter = Math.sin(t * 1.7) > 0.96 ? h * 0.05f : 0f;
                float split = h * 0.035f;
                sky.glow(s, y, h, sung, rise, 1.1f, (u, top, done) -> Colors.fade(halo, g * 0.6f * (0.3f + 0.7f * done)));
                sky.line(s, y + split, h, -0.4f, sung, rise, (u, top, done) -> Colors.fade(0xFFFF4F8B, a * 0.35f * (0.4f + 0.6f * done)));
                sky.line(s, y - split, h, -0.2f, sung, rise, (u, top, done) -> Colors.fade(0xFF3FF0FF, a * 0.35f * (0.4f + 0.6f * done)));
                sky.line(s, y + jitter, h, 0, sung, rise, (u, top, done) -> {
                    float beam = 0.72f + 0.28f * (float) Math.sin(u * 60 - t * 9);
                    return Colors.fade(Colors.lerp(halo, base, top ? 0.8f : 0.25f), a * beam * (0.35f + 0.65f * done));
                });
            }
        }
    }
}
