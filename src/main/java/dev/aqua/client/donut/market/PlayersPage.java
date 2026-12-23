package dev.aqua.client.donut.market;

import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.DoubleFunction;

/** Any player's numbers, next to a second player's if you like. */
final class PlayersPage extends Page {
    private record Line(String key, String label, DoubleFunction<String> format) {}

    private static final List<Line> LINES = List.of(
            new Line("money", "Money", Amount::money), new Line("shards", "Shards", PlayersPage::count),
            new Line("kills", "Kills", PlayersPage::count), new Line("deaths", "Deaths", PlayersPage::count),
            new Line("playtime", "Playtime", DonutApi::playtime), new Line("mobs_killed", "Mobs killed", PlayersPage::count),
            new Line("broken_blocks", "Blocks broken", PlayersPage::count), new Line("placed_blocks", "Blocks placed", PlayersPage::count),
            new Line("money_made_from_sell", "Made on /sell", Amount::money), new Line("money_spent_on_shop", "Spent in /shop", Amount::money));

    private String typed = "";
    private String other = "";
    @Nullable private String name;
    @Nullable private String second;

    PlayersPage(MarketScreen s) {
        super(s, "Player Stats");
    }

    private static String count(double v) {
        return v >= 1_000_000 ? Amount.compact(v) : Amount.full(v);
    }

    static boolean valid(String s) {
        return s.matches("\\.?[A-Za-z0-9_]{2,17}");
    }

    void look(String who) {
        String s = who.strip();
        if (valid(s)) {
            name = typed = s;
            MarketStore.recent(MarketStore.players(), s);
        }
    }

    @Override
    String tagline() {
        return name == null ? "Money, kills, playtime and more for anyone" : freshness(DonutApi.get().stats(name));
    }

    @Override
    float tools(Kit k, float right, float cy) {
        if (name == null) {
            return right;
        }
        String line = DonutLink.fill(DonutHub.get().stats.get(), name);
        float w = Kit.buttonWidth("On server", Icon.SERVER);
        command(k, "players.server", right - w, cy - 17, w, "On server", Icon.SERVER, Kit.Style.GLASS, line);
        if (k.round("players.refresh", right - w - 44, cy - 17, 34, Icon.RESET, "Refresh")) {
            DonutApi.get().stats(name).refresh();
        }
        return right - w - 44;
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        boolean two = name != null;
        float fw = two ? (w - 122) / 2f : w - 112;
        typed = k.field("players.search", x, y, fw, 34, typed, "Player name", 17, Icon.PERSON, t -> typed = t, this::look);
        if (two) {
            other = k.field("players.compare", x + fw + 10, y, fw, 34, other, "Compare with", 17, Icon.PERSON, t -> {
                other = t;
                if (t.isBlank()) {
                    second = null;
                }
            }, t -> second = valid(t.strip()) ? t.strip() : null);
        }
        if (k.button("players.look", x + w - 102, y, 102, 34, "Look up", null, Kit.Style.ACCENT, valid(typed.strip()), "Type a player name")) {
            look(typed);
            second = valid(other.strip()) ? other.strip() : null;
        }
        float cy = y + 46;
        if (name == null) {
            float cx = x;
            List<String> names = new java.util.ArrayList<>(MarketStore.players());
            String me = mc.getSession().getUsername();
            names.removeIf(me::equalsIgnoreCase);
            names.add(0, me);
            for (String n : names) {
                String label = n.equals(me) ? "You" : n;
                float cw = Kit.chipWidth(label);
                if (cx + cw > x + w) {
                    break;
                }
                if (k.chip("players.recent." + n, cx, cy, label, false)) {
                    look(n);
                }
                cx += cw + 6;
            }
            k.message(x, cy + 30, w, h - 80, Icon.PERSON, "Who are you curious about?", "Numbers come from Donut SMP's public API.");
            return;
        }
        DonutApi.Slot<Market.Stats> s = DonutApi.get().stats(name);
        if (waiting(k, s, x, cy, w, h - 46)) {
            return;
        }
        DonutApi.Slot<Market.Stats> t = second == null ? null : DonutApi.get().stats(second);
        Market.Stats a = s.value();
        Market.Stats b = t == null ? null : t.value();
        k.pane(x, cy, w, 74, 17);
        float half = second == null ? w : w / 2f;
        who(k, x + 14, cy + 13, half - 24, name, a);
        if (second != null) {
            if (b != null) {
                who(k, x + half + 10, cy + 13, half - 24, second, b);
            } else if (t.problem() != null && !t.loading()) {
                k.label(t.problem().title, x + half + 10, cy + 37, 12.5f, Weight.MEDIUM, k.soft(), half - 24);
            } else {
                k.spinner(x + half + half / 2f, cy + 37, 10);
            }
        }
        cy += 86;
        int cols = b != null || w < 560 ? 2 : 5;
        float gap = 10;
        int rows = (LINES.size() + cols - 1) / cols;
        float cw = (w - gap * (cols - 1)) / cols;
        float ch = Math.min(b != null ? 58 : 92, (h - (cy - y) - gap * (rows - 1)) / rows);
        for (int i = 0; i < LINES.size(); i++) {
            Line l = LINES.get(i);
            float cx = x + i % cols * (cw + gap);
            float yy = cy + (i / cols) * (ch + gap);
            k.pane(cx, yy, cw, ch, 15);
            double av = a.get(l.key());
            if (b == null) {
                k.stat(cx + 15, yy + (ch - 38) / 2f, cw - 26, l.label(), l.format().apply(av), k.text());
            } else {
                double bv = b.get(l.key());
                k.label(l.label(), cx + 15, yy + 16, 11.5f, Weight.MEDIUM, k.soft(), cw - 24);
                boolean less = l.key().equals("deaths");
                k.label(l.format().apply(av), cx + 15, yy + ch - 20, 15, Weight.SEMIBOLD, av == bv || av > bv != less ? k.text() : k.faint());
                k.right(l.format().apply(bv), cx + cw - 15, yy + ch - 20, 15, Weight.SEMIBOLD, av == bv || bv > av != less ? k.text() : k.faint());
                double sum = av + bv;
                float part = sum <= 0 ? 0.5f : (float) (av / sum);
                float bw = cw * 0.34f;
                float bx = cx + cw - 15 - bw;
                dev.aqua.client.render.R2D.round(k.ctx, bx, yy + 14, bw, 4, 2, k.white(0.16f));
                dev.aqua.client.render.R2D.round(k.ctx, bx, yy + 14, Math.max(4, bw * part), 4, 2, k.accent());
            }
        }
    }

    private void who(Kit k, float x, float y, float w, String who, Market.Stats s) {
        DonutApi.Slot<Market.Lookup> l = DonutApi.get().lookup(who);
        k.head(null, who, x, y, 48);
        k.label(l.value() != null && !l.value().name().isBlank() ? l.value().name() : who, x + 62, y + 15, 17, Weight.BOLD, k.text(), w - 62);
        double kd = s.get("deaths") > 0 ? s.get("kills") / s.get("deaths") : s.get("kills");
        String where = l.value() == null ? l.loading() ? "" : "Offline" : l.value().location().isBlank() ? "Online" : "In " + l.value().location().toLowerCase(java.util.Locale.ROOT);
        String rank = l.value() == null ? "" : l.value().rank().replaceAll("§.", "");
        k.label(String.format(java.util.Locale.ROOT, "%.2f kills a death", kd) + (where.isEmpty() ? "" : ", " + where) + (rank.isBlank() ? "" : ", " + rank), x + 62, y + 36, 12, Weight.REGULAR, k.soft(), w - 62);
    }
}
