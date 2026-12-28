package dev.aqua.client.season;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Category;
import dev.aqua.client.music.RadioStream;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

/** Live Christmas stations with a small card: the song, the station and three buttons. */
public final class ChristmasRadio extends HudWidget {
    /** Public streams; the names are the stations' own. */
    public enum Station implements EnumSetting.Displayable {
        LOUNGE("Christmas Lounge", "SomaFM", "https://ice2.somafm.com/christmas-128-mp3"),
        ROCKS("Christmas Rocks", "SomaFM", "https://ice2.somafm.com/xmasrocks-128-mp3"),
        SOUL("Jolly Ol' Soul", "SomaFM", "https://ice2.somafm.com/jollysoul-128-mp3"),
        FRISKO("Xmas in Frisko", "SomaFM", "https://ice2.somafm.com/xmasinfrisko-128-mp3"),
        STORE("Department Store Christmas", "SomaFM", "https://ice2.somafm.com/deptstore-128-mp3"),
        CLASSICS("Christmas Classics", "181.FM", "https://listen.181fm.com/181-xtraditional_128k.mp3"),
        OLDIES("Christmas Oldies", "181.FM", "https://listen.181fm.com/181-xoldies_128k.mp3"),
        MIX("Christmas Mix", "181.FM", "https://listen.181fm.com/181-xmix_128k.mp3"),
        SMOOTH("Christmas Smooth Jazz", "181.FM", "https://listen.181fm.com/181-xsmooth_128k.mp3"),
        CHRISTMAS_FM("Christmas FM", "Ireland", "https://christmasfm.cdnstream1.com/2547_128.mp3"),
        CLASSICAL("Classical Christmas", "Christmas FM", "https://christmasfm.cdnstream1.com/2550_128.mp3"),
        ON_RADIO("Christmas on Radio", "0nlineradio", "https://0n-christmas.radionetz.de/0n-christmas.mp3"),
        SKY("Sky Radio Christmas", "Netherlands", "https://29043.live.streamtheworld.com/SRGSTR08.mp3"),
        JAZZ("Ella Christmas Jazz", "Ella Radio", "https://stream.ella-radio.de/ella-christmas-jazz/mp3-192"),
        HITS("Christmas Hits", "Radio Regenbogen", "https://stream.regenbogen.de/christmas/mp3-128"),
        CHOIRS("Christmas Choirs", "weihnachtsmusik.fm", "https://streams.weihnachtsmusik.fm/choere/mp3-192");
        final String label, from, url;

        Station(String l, String from, String url) {
            label = l;
            this.from = from;
            this.url = url;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    private static final float W = 262, H = 76;

    private final EnumSetting<Station> station = add(new EnumSetting<>("station", "Station", Station.LOUNGE));
    private final NumberSetting volume = add(new NumberSetting("volume", "Volume", 0.45, 0.0, 1.0, 0.05));
    private final BoolSetting card = add(new BoolSetting("card", "Card on the screen", true));
    private final KeySetting nextKey = add(new KeySetting("next_key", "Next station"));
    private final KeySetting stopKey = add(new KeySetting("stop_key", "Play or pause"));
    @Nullable private RadioStream stream;
    @Nullable private Station playing;
    private boolean paused;
    private int misses;
    private long retryAt;

    /** SomaFM has several servers that play the same; when one does not answer, the next try goes to another. */
    private String address() {
        String[] same = {"ice2.", "ice4.", "ice6.", "ice5."};
        return playing.url.replace("ice2.", same[misses % same.length]);
    }

    public ChristmasRadio() {
        super("christmas_radio", "Christmas Radio", "Christmas songs from sixteen live stations, with the song's name on a card.", Icon.BROADCAST, false,
                Anchor.BOTTOM_RIGHT, -10, -10, "christmas", "radio", "music", "songs", "carols", "live");
        add(new ActionSetting("go_next", "Stations", "Next station", () -> skip(1)));
        hide(align);
    }

    @Override
    public Category category() {
        return Category.CHRISTMAS;
    }

    @Override
    public void onKeySetting(KeySetting k) {
        if (k == nextKey) {
            skip(1);
        } else if (k == stopKey) {
            paused = !paused;
        }
    }

    private void skip(int by) {
        station.cycle(by);
        misses = 0;
        paused = false;
    }

    private void silence() {
        if (stream != null) {
            stream.close();
            stream = null;
        }
        playing = null;
    }

    @Override
    protected void onEnable() {
        paused = false;
        misses = 0;
    }

    @Override
    protected void onDisable() {
        silence();
    }

    /** Runs with every tick, in menus too. */
    public void tickRadio() {
        if (!isEnabled()) {
            return;
        }
        if (paused) {
            silence();
            return;
        }
        if (stream != null && stream.state() == RadioStream.State.FAILED && playing == station.get()) {
            silence();
            // Once more, then the next one; after a whole round without luck it waits.
            retryAt = System.currentTimeMillis() + (++misses > Station.values().length ? 60_000 : 1500);
            if (misses > (playing.url.contains("somafm") ? 3 : 1)) {
                station.cycle(1);
            }
        }
        if (stream != null && stream.state() == RadioStream.State.PLAYING && stream.heard() > 400_000) {
            misses = 0;
        }
        if (playing != station.get() && System.currentTimeMillis() >= retryAt) {
            silence();
            playing = station.get();
            stream = new RadioStream(address(), volume.f());
        }
        if (stream != null) {
            stream.volume(volume.f());
        }
    }

    // ------------------------------------------------------------------ the card

    @Override
    public boolean hasContent() {
        return card.on();
    }

    @Override
    public float width(boolean preview) {
        return W;
    }

    @Override
    public float height(boolean preview) {
        return H;
    }

    private String[] words() {
        RadioStream s = stream;
        String now = s == null ? "" : s.title();
        if (paused) {
            return new String[]{"Paused", station.get().label};
        }
        if (s == null || s.state() == RadioStream.State.CONNECTING) {
            return new String[]{station.get().label, misses > 0 ? "Trying again…" : "Tuning in…"};
        }
        int cut = now.indexOf(" - ");
        // Stations send "Artist - Title".
        return now.isEmpty() ? new String[]{station.get().label, station.get().from} : cut > 0 ? new String[]{now.substring(cut + 3).trim(), now.substring(0, cut).trim() + "  ·  " + station.get().label}
                : new String[]{now, station.get().label};
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        HudKit.surface(ctx, this, 0, 0, W, H, HudKit.CARD_R, alpha);
        // A small night with a tree in place of a cover.
        float ax = 9, ay = 9, as = H - 18, r = 11;
        Paint.gradientV(ctx, ax, ay, as, as, r, Colors.withAlpha(Colors.darken(Tokens.gradientStart(), 0.55f), alpha), Colors.withAlpha(Tokens.gradientEnd(), alpha));
        float t = Decor.seconds();
        for (int i = 0; i < 12; i++) {
            float y = Decor.wrap(Decor.rnd(i, 2) * as + t * (5 + 6 * Decor.rnd(i, 3)), as - 6) + 3;
            R2D.circle(ctx, ax + 5 + Decor.rnd(i, 1) * (as - 10) + (float) Math.sin(t + i), ay + y, 0.7f + 0.7f * Decor.rnd(i, 4), Colors.withAlpha(0xFFFFFFFF, 0.8f * alpha));
        }
        R2D.icon(ctx, Icon.TREE, ax + as * 0.22f, ay + as * 0.20f, as * 0.56f, Colors.withAlpha(0xFFFFFFFF, alpha));
        float x = ax + as + 11, room = W - x - 12;
        String[] s = words();
        HudKit.text(ctx, this, HudKit.fit(s[0], room, 13.5f, Weight.SEMIBOLD), x, 18, 13.5f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), alpha));
        HudKit.text(ctx, this, HudKit.fit(s[1], room, 11f, Weight.MEDIUM), x, 34, 11f, Weight.MEDIUM, Colors.withAlpha(Tokens.textSecondary(), alpha));
        boolean live = stream != null && stream.state() == RadioStream.State.PLAYING;
        float ly = 47, lw = 47;
        Paint.gradientH(ctx, x, ly, lw, 18, 9, Colors.withAlpha(Tokens.gradientEnd(), (live ? 0.95f : 0.35f) * alpha), Colors.withAlpha(Tokens.gradientStart(), (live ? 0.95f : 0.35f) * alpha));
        R2D.circle(ctx, x + 11, ly + 9, 2.6f, Colors.withAlpha(0xFFFFFFFF, (live ? 0.65f + 0.35f * (float) Math.sin(t * 4) : 0.4f) * alpha));
        R2D.textMid(ctx, "LIVE", x + 18, ly + 9, 9.5f, Weight.BOLD, Colors.withAlpha(0xFFFFFFFF, alpha));
        if (Float.isNaN(overX)) {
            float[] levels = stream != null ? stream.levels() : new float[24];
            float bx = x + lw + 10, bw = W - 12 - bx, step = bw / levels.length;
            for (int i = 0; i < levels.length; i++) {
                float h = 2.5f + 15f * levels[i];
                Paint.fill(ctx, bx + i * step, ly + 9 - h / 2f, step * 0.55f, h, 1f, Colors.withAlpha(Colors.lerp(Tokens.gradientEnd(), Tokens.gradientStart(), i / (float) levels.length), (0.45f + 0.55f * i / levels.length) * alpha));
            }
        } else {
            for (int i = 0; i < 3; i++) {
                float cx = buttonX(i), hv = Math.abs(overX - cx) < 12 && Math.abs(overY - ly - 9) < 12 ? 1f : 0f;
                Paint.fill(ctx, cx - 11, ly - 2, 22, 22, 11, Colors.withAlpha(0xFFFFFFFF, (0.10f + 0.14f * hv) * alpha));
                R2D.icon(ctx, i == 0 ? Icon.PREV : i == 2 ? Icon.NEXT : paused ? Icon.PLAY : Icon.PAUSE, cx - 6, ly + 3, 12, Colors.withAlpha(Tokens.textPrimary(), alpha));
            }
        }
    }

    private static float buttonX(int i) {
        return W - 78 + i * 28;
    }

    @Override
    @Nullable
    public String actionAt(float x, float y) {
        for (int i = 0; i < 3; i++) {
            if (Math.abs(x - buttonX(i)) < 13 && Math.abs(y - 56) < 13) {
                return i == 0 ? "Previous station" : i == 2 ? "Next station" : paused ? "Play" : "Pause";
            }
        }
        return null;
    }

    @Override
    public void act(float x, float y) {
        for (int i = 0; i < 3; i++) {
            if (Math.abs(x - buttonX(i)) < 13 && Math.abs(y - 56) < 13) {
                if (i == 1) {
                    paused = !paused;
                } else {
                    skip(i - 1);
                }
            }
        }
    }

    /** For the in-game tests. */
    @Nullable
    public RadioStream stream() {
        return stream;
    }
}
