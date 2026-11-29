package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.hud.Panel;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ListSetting;
import dev.aqua.client.setting.StringSetting;
import dev.aqua.client.theme.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Staff List (R2 0:01, R7 "HUD ... staff list"): online players whose rank in the tab list is a staff
 * rank. It reads only what the tab list already shows everyone (display names and team prefixes); it
 * cannot see staff who are hidden or vanished.
 */
public final class StaffListWidget extends HudWidget {
    /** Rank words, most senior first: the order the list is sorted by. */
    public static final List<String> DEFAULT_RANKS = List.of("owner", "co owner", "manager", "admin", "sr admin", "developer", "dev",
            "sr mod", "moderator", "mod", "jr mod", "trial mod", "helper", "trial", "builder", "staff");

    private final ListSetting rankWords = add(new ListSetting("rank_words", "Staff ranks", DEFAULT_RANKS, 40, 24)
            .normalizer(StaffListWidget::normalizeKeyword).placeholder("rank word, e.g. mod")
            .describe("Players whose tab-list rank contains one of these words are listed, sorted in this order (most senior first)"));
    /** The old comma-separated setting; read once from older configs and moved into the list. */
    private final StringSetting legacyRanks = add(new StringSetting("ranks", "Staff ranks (old)", "", 400)
            .visibleWhen(() -> false).onChange(this::migrateRanks));
    private final BoolSetting showRank = add(new BoolSetting("show_rank", "Show rank", true));
    private final BoolSetting hideEmpty = add(new BoolSetting("hide_empty", "Hide when no staff are online", false));

    /** @param priority position of the matched rank word in the list (lower = more senior) */
    public record Staff(String name, String rank, int priority, int color) {}

    /** Built on the game thread every half second; drawing only reads this (never the live tab list). */
    private volatile List<Staff> snapshot = List.of();
    private int ticks;

    public StaffListWidget() {
        super("staff_list", "Staff List", "Staff online on this server, read from the tab list.", Icon.SHIELD, false, Anchor.MIDDLE_RIGHT, -6, 30,
                "staff", "staff list", "mods", "admins", "moderators");
    }

    /** What the old setting held unless someone changed it: then the new, ordered default list is kept. */
    private static final String OLD_DEFAULT = "owner, admin, manager, developer, dev, mod, moderator, helper, staff, builder, sr mod, jr mod, trial";

    private void migrateRanks(String old) {
        if (old == null || old.isBlank()) {
            return;
        }
        if (old.replace(" ", "").equalsIgnoreCase(OLD_DEFAULT.replace(" ", ""))) {
            legacyRanks.set("");
            return;
        }
        List<String> l = new ArrayList<>();
        for (String w : old.split(",")) {
            String k = normalizeKeyword(w);
            if (k != null && !l.contains(k)) {
                l.add(k);
            }
        }
        if (!l.isEmpty()) {
            rankWords.set(l);
        }
        legacyRanks.set("");
    }

    @org.jetbrains.annotations.Nullable
    static String normalizeKeyword(String raw) {
        String k = plain(raw).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").strip();
        return k.isEmpty() ? null : k;
    }

    private static final String SMALL_CAPS = "\u1d00\u0299\u1d04\u1d05\u1d07\ua730\u0262\u029c\u026a\u1d0a\u1d0b\u029f\u1d0d\u0274\u1d0f\u1d18\u01eb\u0280\ua731\u1d1b\u1d1c\u1d20\u1d21x\u028f\u1d22";

    /** Text without colour codes, with small capitals ("\u1d0d\u1d0f\u1d05") read as letters ("mod"). */
    static String plain(String s) {
        String t = net.minecraft.util.Formatting.strip(s);
        if (t == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            int sc = SMALL_CAPS.indexOf(c);
            sb.append(sc >= 0 && c != 'x' ? (char) ('a' + sc) : c);
        }
        return sb.toString();
    }

    /** A rank word found in a prefix: what to show and how senior it is. */
    record Match(String shown, int priority) {}

    /**
     * Finds the rank in the text in front of a name ("[Mod] ", "ADMIN | ", "\u1d0d\u1d0f\u1d05 "). The longest
     * matching rank word wins ("Sr Mod" over "Mod"); text after the name (ping, level, clan) is ignored.
     */
    @org.jetbrains.annotations.Nullable
    static Match findRank(String prefix, List<String> words) {
        String original = net.minecraft.util.Formatting.strip(prefix);
        String p = plain(prefix);
        if (original == null || p.isBlank()) {
            return null;
        }
        // Words of the prefix, in shown form and in matching form, index for index.
        List<String> shown = new ArrayList<>();
        List<String> norm = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[\\p{L}\\p{N}]+").matcher(p);
        while (m.find()) {
            norm.add(m.group().toLowerCase(Locale.ROOT));
            shown.add(original.length() == p.length() ? original.substring(m.start(), m.end()) : m.group());
        }
        Match best = null;
        int bestLen = 0;
        for (int wi = 0; wi < words.size(); wi++) {
            String[] parts = words.get(wi).split(" ");
            for (int i = 0; i + parts.length <= norm.size(); i++) {
                boolean ok = true;
                for (int j = 0; j < parts.length && ok; j++) {
                    ok = norm.get(i + j).equals(parts[j]);
                }
                if (ok && parts.length > bestLen) {
                    bestLen = parts.length;
                    best = new Match(String.join(" ", shown.subList(i, i + parts.length)), wi);
                }
            }
        }
        return best;
    }

    @Override
    public void onTick() {
        if (ticks++ % 10 == 0) {
            snapshot = scan();
        }
    }

    /** Rebuilds the list from the tab list (game thread only). */
    List<Staff> scan() {
        ClientPlayNetworkHandler nh = mc.getNetworkHandler();
        if (nh == null) {
            return List.of();
        }
        List<String> words = rankWords.get();
        java.util.Map<java.util.UUID, Staff> byId = new java.util.LinkedHashMap<>();
        java.util.Set<String> names = new java.util.HashSet<>();
        for (PlayerListEntry e : new ArrayList<>(nh.getListedPlayerListEntries())) {
            if (e == null || e.getProfile() == null) {
                continue;
            }
            String name = e.getProfile().name();
            java.util.UUID id = e.getProfile().id();
            if (name == null || name.isBlank() || id == null || byId.containsKey(id)) {
                continue;
            }
            Team team = e.getScoreboardTeam();
            Text shownName = e.getDisplayName();
            Match rank = null;
            Text rankSource = null;
            if (shownName != null) {
                String raw = shownName.getString();
                int at = plain(raw).toLowerCase(Locale.ROOT).indexOf(name.toLowerCase(Locale.ROOT));
                if (at > 0) {
                    rank = findRank(plain(raw).substring(0, at), words);
                    rankSource = shownName;
                }
            }
            if (rank == null && team != null) {
                rank = findRank(team.getPrefix().getString(), words);
                rankSource = team.getPrefix();
            }
            if (rank == null || !names.add(name.toLowerCase(Locale.ROOT))) {
                continue;
            }
            byId.put(id, new Staff(name, rank.shown(), rank.priority(), colorOf(rankSource, rank.shown(), team)));
        }
        List<Staff> out = new ArrayList<>(byId.values());
        out.sort(java.util.Comparator.comparingInt(Staff::priority).thenComparing(Staff::name, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(out);
    }

    /** The colour of the part of the text that holds the rank word, else the team colour, else none (0). */
    private static int colorOf(@org.jetbrains.annotations.Nullable Text source, String rankWord, @org.jetbrains.annotations.Nullable Team team) {
        int[] found = {0};
        if (source != null) {
            String want = plain(rankWord).toLowerCase(Locale.ROOT);
            source.visit((style, str) -> {
                if (style.getColor() != null && plain(str).toLowerCase(Locale.ROOT).contains(want)) {
                    found[0] = 0xFF000000 | style.getColor().getRgb();
                    return java.util.Optional.of(Boolean.TRUE);
                }
                return java.util.Optional.empty();
            }, net.minecraft.text.Style.EMPTY);
        }
        if (found[0] == 0 && team != null && team.getColor().getColorValue() != null) {
            found[0] = 0xFF000000 | team.getColor().getColorValue();
        }
        return found[0];
    }

    /** The current list (used by drawing and by the in-game tests). */
    public List<Staff> staff() {
        return snapshot;
    }

    private List<Staff> rows(boolean preview) {
        List<Staff> s = snapshot;
        if (s.isEmpty() && preview) {
            return List.of(new Staff("SampleAdmin", "Admin", 3, 0xFFFF5555), new Staff("SampleMod", "Mod", 9, 0xFF55FF55));
        }
        return s;
    }

    @Override
    public boolean hasContent() {
        return !hideEmpty.on() || !snapshot.isEmpty();
    }

    @Override
    public float width(boolean preview) {
        float w = AquaFont.width("Staff", Panel.TITLE, AquaFont.Weight.SEMIBOLD) + 40;
        for (Staff s : rows(preview)) {
            float rw = showRank.on() ? AquaFont.width(s.rank, Panel.TEXT, AquaFont.Weight.MEDIUM) + 8 : 0;
            w = Math.max(w, AquaFont.width(s.name, Panel.TEXT, AquaFont.Weight.MEDIUM) + rw + Panel.PAD * 2 + 6);
        }
        return Math.max(92, w);
    }

    @Override
    public float height(boolean preview) {
        List<Staff> r = rows(preview);
        return Panel.height(r.isEmpty() ? 1 : r.size());
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        Theme t = Aqua.theme();
        List<Staff> r = rows(preview);
        boolean sample = preview && snapshot.isEmpty();
        float w = width(preview);
        Panel.header(ctx, w, sample ? "Staff  SAMPLE" : "Staff  " + r.size(), Icon.SHIELD, showBackground(), bg(alpha), alpha,
                r.isEmpty() ? 1 : r.size());
        if (r.isEmpty()) {
            R2D.textMid(ctx, "No staff online", Panel.PAD, Panel.rowY(0), Panel.TEXT, AquaFont.Weight.MEDIUM, Colors.fade(t.muted(), alpha));
            return;
        }
        for (int i = 0; i < r.size(); i++) {
            Staff s = r.get(i);
            float y = Panel.rowY(i);
            R2D.circle(ctx, Panel.PAD + 1.5f, y, 1.6f, Colors.fade(s.color != 0 ? s.color : t.accent(), alpha));
            R2D.textMid(ctx, s.name, Panel.PAD + 6, y, Panel.TEXT, AquaFont.Weight.MEDIUM, Colors.fade(t.text(), alpha));
            if (showRank.on()) {
                R2D.textRight(ctx, s.rank, w - Panel.PAD, y, Panel.TEXT, AquaFont.Weight.MEDIUM,
                        Colors.fade(s.color != 0 ? s.color : t.muted(), alpha * 0.95f));
            }
        }
    }
}
