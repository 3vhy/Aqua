package dev.aqua.client.donut.market;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Category;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Your balance this session, read from the server's own sidebar: start, now, gained, lost and per
 * hour, with a small graph. The sidebar rounds large amounts ("1.23M"), so changes smaller than its
 * last digit do not show.
 */
public final class MoneyTracker extends HudWidget {
    public record Change(long at, double by, double after) {}

    public record Sample(long at, double money) {}

    private final StringSetting words = add(new StringSetting("words", "Sidebar words", "money, balance, coins", 120));
    private final BoolSetting graph = add(new BoolSetting("graph", "Graph", true));
    private final BoolSetting perHour = add(new BoolSetting("per_hour", "Per hour", true));

    private double start = Double.NaN;
    private double now = Double.NaN;
    private long startedAt;
    private double gained;
    private double lost;
    private final List<Sample> samples = new ArrayList<>();
    private final List<Change> changes = new ArrayList<>();
    private int ticks;
    private Object world;
    private String server = "";

    public MoneyTracker() {
        super("money_tracker", "Money Tracker", "Your money this session, read from the server's sidebar (which rounds large amounts).",
                Icon.PULSE, false, Anchor.TOP_RIGHT, -10, 120, "money", "balance", "profit", "session", "donut");
        words.describe("The sidebar line that starts with one of these words, or with a $, is your money");
        add(new ActionSetting("reset", "Session", "Start again", this::reset).describe("Counts from your balance now"));
        hide(align);
    }

    @Override
    public Category category() {
        return Category.DONUT;
    }

    public void reset() {
        start = now;
        startedAt = System.currentTimeMillis();
        gained = lost = 0;
        samples.clear();
        changes.clear();
        if (!Double.isNaN(now)) {
            samples.add(new Sample(startedAt, now));
        }
    }

    @Override
    public void onDisable() {
        now = start = Double.NaN;
        samples.clear();
        changes.clear();
        gained = lost = 0;
    }

    /** Small capitals and other look-alike letters servers use in sidebars and menus, as plain ones, without colour codes. */
    static String clean(String s) {
        String small = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            int i = small.indexOf(c);
            b.append(i >= 0 ? (char) ('a' + i) : c);
        }
        return b.toString().replaceAll("§.", "");
    }

    /** {@link #clean} in lower case. */
    static String plain(String s) {
        return clean(s).toLowerCase(Locale.ROOT);
    }

    /** The balance in one sidebar line, or NaN. */
    public double read(String line) {
        String s = plain(line).strip();
        boolean named = false;
        for (String w : words.get().toLowerCase(Locale.ROOT).split(",")) {
            named |= !w.isBlank() && s.matches(".*\\b" + java.util.regex.Pattern.quote(w.strip()) + "\\b.*");
        }
        if (!named && !s.matches("^[^\\p{L}\\p{N}$]*\\$\\s*[0-9.].*")) {
            return Double.NaN;
        }
        double v = Amount.findPrice(s);
        return Double.isNaN(v) ? Amount.find(s) : v;
    }

    /** The lines of the sidebar in no particular order; empty without one. */
    static java.util.List<String> lines() {
        java.util.List<String> out = new java.util.ArrayList<>();
        ScoreboardObjective o = mc.world == null ? null : mc.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (o == null) {
            return out;
        }
        Scoreboard sb = mc.world.getScoreboard();
        for (ScoreboardEntry e : sb.getScoreboardEntries(o)) {
            if (!e.hidden()) {
                String name = Team.decorateName(sb.getScoreHolderTeam(e.owner()), e.name()).getString();
                out.add(clean(e.numberFormatOverride() == null ? name : name + " " + e.formatted(e.numberFormatOverride()).getString()));
            }
        }
        return out;
    }

    /** The balance the sidebar shows now, or NaN when it has none. */
    public double sidebar() {
        for (String line : lines()) {
            double v = read(line);
            if (!Double.isNaN(v)) {
                return v;
            }
        }
        return Double.NaN;
    }

    @Override
    public void onTick() {
        if (mc.world == null || ++ticks % 10 != 0) {
            return;
        }
        String here = mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : "local";
        if (!here.equals(server)) {
            server = here;
            onDisable();
        }
        double v = DonutLink.here() ? sidebar() : Double.NaN;
        // Changing lobby or world empties the sidebar for a moment: the last balance is kept until it is back.
        if (!Double.isNaN(v)) {
            update(v, System.currentTimeMillis());
        }
    }

    void update(double v, long t) {
        if (Double.isNaN(now)) {
            now = v;
            reset();
            return;
        }
        if (v == now) {
            return;
        }
        double by = v - now;
        now = v;
        if (by > 0) {
            gained += by;
        } else {
            lost -= by;
        }
        samples.add(new Sample(t, v));
        if (samples.size() > 600) {
            // Halve the older part so long sessions keep their shape.
            for (int i = 298; i > 0; i -= 2) {
                samples.remove(i);
            }
        }
        changes.add(0, new Change(t, by, v));
        if (changes.size() > 60) {
            changes.remove(changes.size() - 1);
        }
    }

    public boolean known() {
        return !Double.isNaN(now);
    }

    public double now() {
        return now;
    }

    public double start() {
        return start;
    }

    public double profit() {
        return known() ? now - start : 0;
    }

    public double gained() {
        return gained;
    }

    public double lost() {
        return lost;
    }

    public long since() {
        return startedAt;
    }

    public double hourly() {
        double h = (System.currentTimeMillis() - startedAt) / 3_600_000.0;
        // The first minutes would give silly numbers.
        return h < 1 / 30.0 ? Double.NaN : profit() / h;
    }

    public List<Sample> samples() {
        return samples;
    }

    public List<Change> changes() {
        return changes;
    }

    // ------------------------------------------------------------------ widget

    @Override
    public boolean hasContent() {
        return known();
    }

    @Override
    public float width(boolean preview) {
        return 188;
    }

    @Override
    public float height(boolean preview) {
        return 56 + (graph.on() ? 34 : 0) + (perHour.on() ? 16 : 0);
    }

    private static final int UP = 0xFF46D39A;
    private static final int DOWN = 0xFFFF6B81;

    static int tone(double v) {
        return v > 0 ? UP : v < 0 ? DOWN : dev.aqua.client.design.Tokens.textSecondary();
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        boolean sample = !known();
        double money = sample ? 1_250_000 : now;
        double by = sample ? 84_500 : profit();
        float w = width(preview);
        HudKit.surface(ctx, this, 0, 0, w, height(preview), HudKit.CARD_R, alpha);
        int text = Colors.withAlpha(dev.aqua.client.design.Tokens.textPrimary(), alpha);
        int muted = Colors.withAlpha(dev.aqua.client.design.Tokens.textSecondary(), alpha);
        HudKit.text(ctx, this, sample ? "Money (preview)" : "Money", 12, 15, 10.5f, Weight.MEDIUM, muted);
        HudKit.text(ctx, this, Amount.money(money), 12, 36, 21f, Weight.BOLD, text);
        String d = by == 0 ? "no change" : Amount.signed(by);
        float dw = HudKit.width(d, 11.5f, Weight.SEMIBOLD);
        HudKit.text(ctx, this, d, w - 12 - dw, 37, 11.5f, Weight.SEMIBOLD, Colors.withAlpha(tone(by), alpha));
        float y = 52;
        if (graph.on()) {
            float[] v;
            if (sample) {
                v = new float[]{0.1f, 0.2f, 0.18f, 0.4f, 0.35f, 0.5f, 0.7f, 0.66f, 0.9f};
            } else {
                int n = Math.min(40, samples.size());
                v = new float[Math.max(2, n)];
                double lo = samples.stream().mapToDouble(Sample::money).min().orElse(0);
                double hi = samples.stream().mapToDouble(Sample::money).max().orElse(1);
                for (int i = 0; i < v.length; i++) {
                    double m = n == 0 ? now : samples.get(Math.min(n - 1, i) + samples.size() - n).money();
                    v[i] = hi > lo ? (float) ((m - lo) / (hi - lo)) : 0.5f;
                }
            }
            float step = (w - 24) / (v.length - 1);
            for (int i = 1; i < v.length; i++) {
                dev.aqua.client.render.R2D.line(ctx, 12 + (i - 1) * step, y + 26 - v[i - 1] * 22, 12 + i * step, y + 26 - v[i] * 22, 1.6f,
                        Colors.withAlpha(accentColor(), alpha));
            }
            y += 34;
        }
        if (perHour.on()) {
            double h = sample ? 312_000 : hourly();
            HudKit.text(ctx, this, "Per hour", 12, y + 6, 10.5f, Weight.MEDIUM, muted);
            HudKit.textRight(ctx, this, Double.isNaN(h) ? "after 2 min" : Amount.signed(h), w - 12, y + 6, 11f, Weight.SEMIBOLD, text);
        }
    }
}
