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
    private DonutApi.Board board = DonutApi.Board.MONEY;
    private int page = 1;
    private String find = "";

    BoardsPage(MarketScreen s, boolean richest) {
        super(s, richest ? "Baltop" : "Leaderboards");
        this.richest = richest;
    }

    @Override
    String tagline() {
        DonutApi.Slot<?> s = ApiKey.present() ? DonutApi.get().board(board, page) : null;
        return s == null || s.value() == null ? richest ? "The richest players" : "Who leads, in ten things" : freshness(s);
    }

    @Override
    float tools(Kit k, float right, float cy) {
        if (!richest) {
            find = k.field("boards.find", right - 180, cy - 17, 180, 34, find, "Find on this page", 17, Icon.SEARCH, t -> find = t, null);
            return right - 180;
        }
        float w = Kit.buttonWidth("Open on server", Icon.SERVER);
        command(k, "baltop.open", right - w, cy - 17, w, "Open on server", Icon.SERVER, Kit.Style.ACCENT, DonutHub.get().baltop.get());
        return right - w;
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        float cy = y;
        if (!richest) {
            float cx = x;
            for (DonutApi.Board b : DonutApi.Board.values()) {
                float cw = Kit.chipWidth(b.label);
                if (cx + cw > x + w) {
                    cx = x;
                    cy += 32;
                }
                if (k.chip("boards." + b.path, cx, cy, b.label, board == b)) {
                    board = b;
                    page = 1;
                    k.scrollTop("boards.list");
                }
                cx += cw + 6;
            }
            cy += 38;
        }
        float lh = h - (cy - y);
        DonutApi.Slot<List<Market.Leader>> s = DonutApi.get().board(board, page);
        if (waiting(k, s, x, cy, w, lh)) {
            return;
        }
        List<Market.Leader> l = s.value();
        int per = 0;
        if (page > 1) {
            DonutApi.Slot<List<Market.Leader>> first = DonutApi.get().board(board, 1);
            per = first.value() == null ? l.size() : first.value().size();
        }
        int from = (page - 1) * per;
        float ly = cy;
        int skip = 0;
        if (page == 1 && l.size() >= 3 && lh > 330 && find.isBlank()) {
            podium(k, x, cy, w, 138, l);
            ly += 150;
            skip = 3;
        }
        float foot = 40;
        k.beginScroll("boards.list", x, ly, w - 8, y + h - foot - ly);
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
                k.right(String.valueOf(from + i + 1), 38, ry + 19, 12.5f, Weight.SEMIBOLD, k.soft());
                k.head(p.uuid(), p.name(), 52, ry + 8, 22);
                k.label(p.name(), 84, ry + 19, 13, Weight.SEMIBOLD, k.text(), rw - 230);
                k.right(board.format(p.value()), rw - 14, ry + 19, 13.5f, Weight.SEMIBOLD, k.text());
            }
            ry += 43;
        }
        k.endScroll(Math.max(0, ry - 5));
        if (ry == 0 && skip == 0) {
            k.message(x, ly, w, y + h - foot - ly, Icon.SEARCH, "Nobody here", l.isEmpty() ? "This page is empty." : "No player on this page has that name.");
        }
        float fy = y + h - 30;
        String t = "Page " + page;
        float tw = Kit.width(t, 12, Weight.SEMIBOLD);
        float mid = x + w / 2f;
        k.middle(t, mid, fy + 15, 12, Weight.SEMIBOLD, k.text());
        if (page > 1 && k.round("boards.prev", mid - tw / 2f - 40, fy, 30, Icon.CHEVRON_LEFT, "Previous page")) {
            page--;
            k.scrollTop("boards.list");
        }
        if (!l.isEmpty() && k.round("boards.next", mid + tw / 2f + 10, fy, 30, Icon.CHEVRON_RIGHT, "Next page")) {
            page++;
            k.scrollTop("boards.list");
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
            k.head(p.uuid(), p.name(), mid - hs / 2f, y + top + 16, hs);
            R2D.circle(k.ctx, mid + hs / 2f, y + top + 16, 10, k.fade(tone[i]));
            k.middle(String.valueOf(i + 1), mid + hs / 2f, y + top + 16, 11.5f, Weight.BOLD, k.black(0.8f));
            k.middle(dev.aqua.client.render.font.AquaFont.ellipsize(p.name(), cw - 20, 13.5f, Weight.SEMIBOLD), mid, y + h - 44, 13.5f, Weight.SEMIBOLD, k.text());
            k.middle(board.format(p.value()), mid, y + h - 22, 15, Weight.BOLD, k.text());
        }
    }
}
