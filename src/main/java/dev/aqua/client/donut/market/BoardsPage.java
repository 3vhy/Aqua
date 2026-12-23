package dev.aqua.client.donut.market;

import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;

import java.util.List;
import java.util.Locale;

/** The server's leaderboards; as Baltop, the richest players. */
final class BoardsPage extends Page {
    private final boolean richest;
    private static Market.Board picked = Market.Board.MONEY;
    private Market.Board board;
    private String find = "";

    BoardsPage(MarketScreen s, boolean richest) {
        super(s, richest ? "Baltop" : "Leaderboards");
        this.richest = richest;
        board = richest ? Market.Board.MONEY : picked;
    }

    @Override
    String tagline() {
        Seen.Ranking r = Seen.board(board);
        return r == null ? richest ? "The richest players" : "Who leads, in ten things" : seen(r.at());
    }

    @Override
    boolean returns() {
        MenuReader.about(board);
        return true;
    }

    private String line() {
        return board == Market.Board.MONEY ? DonutHub.get().baltop.get() : DonutHub.get().boards();
    }

    @Override
    float tools(Kit k, float right, float cy) {
        float w = Kit.buttonWidth("Open on server", Icon.SERVER);
        command(k, "baltop.open", right - w, cy - 17, w, "Open on server", Icon.SERVER, Kit.Style.ACCENT, line());
        if (!richest) {
            find = k.field("boards.find", right - w - 160, cy - 17, 150, 34, find, "Find a player", 17, Icon.SEARCH, t -> find = t, null);
            return right - w - 160;
        }
        return right - w;
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        float cy = y;
        if (!richest) {
            float cx = x;
            for (Market.Board b : Market.Board.values()) {
                float cw = Kit.chipWidth(b.label);
                if (cx + cw > x + w) {
                    cx = x;
                    cy += 32;
                }
                if (k.chip("boards." + b.path, cx, cy, b.label, board == b)) {
                    board = picked = b;
                    k.scrollTop("boards.list");
                }
                cx += cw + 6;
            }
            cy += 38;
        }
        float lh = h - (cy - y);
        Seen.Ranking r = Seen.board(board);
        if (r == null) {
            nothing(k, x, cy, w, lh, Icon.STAR, "Not seen yet", "Open " + (richest ? "it" : "this leaderboard") + " on the server once: its places are kept here.", "Open on server", line());
            return;
        }
        List<Integer> places = List.copyOf(r.rows().keySet());
        List<Market.Leader> l = List.copyOf(r.rows().values());
        float ly = cy;
        int skip = 0;
        if (l.size() >= 3 && places.get(2) == 3 && lh > 330 && find.isBlank()) {
            podium(k, x, cy, w, 138, l);
            ly += 150;
            skip = 3;
        }
        k.beginScroll("boards.list", x, ly, w - 8, y + h - ly);
        String me = mc.getSession().getUsername();
        String q = find.strip().toLowerCase(Locale.ROOT);
        float ry = 0;
        for (int i = skip; i < l.size(); i++) {
            Market.Leader p = l.get(i);
            if (!q.isEmpty() && !p.name().toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            if (k.visible(ry, 38)) {
                float rw = w - 8;
                if (k.card("boards.row." + i, 0, ry, rw, 38, 12, p.name().equalsIgnoreCase(me))) {
                    screen.showPlayer(p.name());
                }
                k.right(String.valueOf(places.get(i)), 38, ry + 19, 12.5f, Weight.SEMIBOLD, k.soft());
                k.head(null, p.name(), 52, ry + 8, 22);
                k.label(p.name(), 84, ry + 19, 13, Weight.SEMIBOLD, k.text(), rw - 230);
                k.right(board.format(p.value()), rw - 14, ry + 19, 13.5f, Weight.SEMIBOLD, k.text());
            }
            ry += 43;
        }
        k.endScroll(Math.max(0, ry - 5));
        if (ry == 0 && skip == 0) {
            k.message(x, ly, w, y + h - ly, Icon.SEARCH, "Nobody here", "No player seen here has that name.");
        }
    }

    private void podium(Kit k, float x, float y, float w, float h, List<Market.Leader> l) {
        int[] order = {1, 0, 2};
        int[] tone = {0xFFFFD25E, 0xFFD5DCE6, 0xFFE3A06B};
        float cw = (w - 24) / 3f;
        for (int c = 0; c < 3; c++) {
            int i = order[c];
            Market.Leader p = l.get(i);
            float top = i == 0 ? 0 : 14;
            float cx = x + c * (cw + 12);
            if (k.card("boards.top." + i, cx, y + top, cw, h - top, 18, false)) {
                screen.showPlayer(p.name());
            }
            float mid = cx + cw / 2f;
            float hs = i == 0 ? 48 : 40;
            k.head(null, p.name(), mid - hs / 2f, y + top + 16, hs);
            R2D.circle(k.ctx, mid + hs / 2f, y + top + 16, 10, k.fade(tone[i]));
            k.middle(String.valueOf(i + 1), mid + hs / 2f, y + top + 16, 11.5f, Weight.BOLD, k.black(0.8f));
            k.middle(dev.aqua.client.render.font.AquaFont.ellipsize(p.name(), cw - 20, 13.5f, Weight.SEMIBOLD), mid, y + h - 44, 13.5f, Weight.SEMIBOLD, k.text());
            k.middle(board.format(p.value()), mid, y + h - 22, 15, Weight.BOLD, k.text());
        }
    }
}
