package dev.aqua.client.donut.money.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.GamblingProfit;
import dev.aqua.client.donut.money.Money;
import dev.aqua.client.donut.money.PayCommand;
import dev.aqua.client.donut.money.Payments;
import dev.aqua.client.donut.money.gamble.Ledger;
import dev.aqua.client.donut.money.gamble.Table;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;

import java.util.ArrayList;
import java.util.List;

/** Gambling results: figures, a line, the bets behind them, and what counts as a bet. */
final class ProfitPage implements MoneyScreen.Page {
    private static final String[] PERIODS = {"Session", "Today", "All time"};
    private int period;
    private String tag = "", amount = "";
    private boolean sure;
    private int seen = -1, seenPeriod = -1;
    private long seenSince;
    private Ledger.Stats stats;
    private long[] line = {0};

    private static void tile(Kit k, String label, String value, String note, float x, float y, float w) {
        k.group(x, y, w, 74);
        k.fit(label, x + 15, y + 21, w - 26, 13, Weight.MEDIUM, Kit.SOFT);
        float vw = Math.min(w - 26, Kit.width(value, 22, Weight.BOLD));
        k.fit(value, x + 15, y + 47, w - 26, 22, Weight.BOLD, Kit.TEXT);
        if (!note.isEmpty() && w - vw - 40 > 30) {
            k.fit(note, x + 23 + vw, y + 49, w - vw - 34, 12.5f, Weight.REGULAR, Kit.FAINT);
        }
    }

    @Override
    public void draw(Kit k, float x, float y, float w, float h) {
        GamblingProfit m = Aqua.module(GamblingProfit.class);
        if (m == null) {
            return;
        }
        Ledger led = Table.LEDGER;
        long since = period == 0 ? m.session() : period == 1 ? Payments.todayStart() : 0;
        if (seen != led.revision() || seenPeriod != period || seenSince != since) {
            seen = led.revision();
            seenPeriod = period;
            seenSince = since;
            stats = led.stats(since);
            line = led.line(since);
        }
        period = k.segments("pr.period", PERIODS, period, x, y, Math.min(330, w * 0.5f), 36);
        if (sure) {
            String what = period == 0 ? "Reset this session" : period == 1 ? "Reset today" : "Reset everything";
            if (k.button("pr.reset.yes", what, Icon.TRASH, x + w - 190, y, 190, 36, Kit.Style.DANGER, true)) {
                led.reset(since);
                Table.changed();
                sure = false;
            }
            if (k.button("pr.reset.no", "Keep it", null, x + w - 280, y, 82, 36, Kit.Style.PLAIN, true)) {
                sure = false;
            }
        } else if (k.button("pr.reset", "Reset", Icon.RESET, x + w - 100, y, 100, 36, Kit.Style.QUIET, true)) {
            sure = true;
        }
        float tw = (w - 36) / 4f, cy = y + 48;
        tile(k, "Profit", Money.signed(stats.profit()), "", x, cy, tw);
        tile(k, "Win rate", stats.bets() == 0 ? "None" : stats.winRate() + "%", stats.bets() == 0 ? "" : stats.wins() + " of " + stats.bets(), x + tw + 12, cy, tw);
        tile(k, "Biggest win", stats.bestWin() == 0 ? "None" : Money.signed(stats.bestWin()), "", x + (tw + 12) * 2, cy, tw);
        tile(k, "Biggest loss", stats.worstLoss() == 0 ? "None" : Money.signed(stats.worstLoss()), "", x + (tw + 12) * 3, cy, tw);
        cy += 86;
        float foot = 118, mid = y + h - foot - cy - 12, lw = w * 0.60f;
        ProfitChart.draw(k, line, x, cy, lw, mid);
        list(k, led, since, x + lw + 12, cy, w - lw - 12, mid);

        // What counts as a bet.
        float fy = y + h - foot, half = (w - 12) / 2f;
        k.group(x, fy, half, foot - 24);
        k.text("Players you bet with", x + 16, fy + 20, 13.5f, Weight.SEMIBOLD, Kit.TEXT);
        tag = k.field("pr.tag", tag, "Name", 17, x + 14, fy + 42, 128, 38, 14);
        if (k.button("pr.tag.add", "Tag", Icon.PLUS, x + 150, fy + 42, 76, 38, Kit.Style.PLAIN, PayCommand.validName(tag.strip()) && !m.tagged(tag.strip()))) {
            List<String> l = new ArrayList<>(m.players.get());
            l.add(tag.strip());
            m.players.set(l);
            tag = "";
        }
        float px = x + 236, end = x + half - 12;
        int hidden = 0;
        for (String p : List.copyOf(m.players.get())) {
            float cw = Kit.width(p, 13, Weight.SEMIBOLD) + 44;
            if (px + cw > end - 24) {
                hidden++;
                continue;
            }
            if (k.button("pr.untag." + p, p, Icon.CLOSE, px, fy + 45, cw, 29, Kit.Style.PLAIN, true)) {
                List<String> l = new ArrayList<>(m.players.get());
                l.remove(p);
                m.players.set(l);
            }
            px += cw + 6;
        }
        if (hidden > 0) {
            k.text("+" + hidden, px + 2, fy + 60, 13, Weight.SEMIBOLD, Kit.SOFT);
        } else if (m.players.get().isEmpty()) {
            k.fit("Their payments count as bets", px, fy + 61, end - px, 13, Weight.REGULAR, Kit.FAINT);
        }
        float hx = x + half + 12;
        k.group(hx, fy, half, foot - 24);
        k.text("Add a result yourself", hx + 16, fy + 20, 13.5f, Weight.SEMIBOLD, Kit.TEXT);
        float bw = 84;
        amount = k.field("pr.amount", amount, "Amount won or lost", 16, hx + 14, fy + 42, half - 28 - bw * 2 - 16, 38, 14);
        long v = Money.parse(amount);
        if (k.button("pr.won", "Won", null, hx + half - 14 - bw * 2 - 8, fy + 42, bw, 38, Kit.Style.PLAIN, v > 0)) {
            manual(m, v);
        }
        if (k.button("pr.lost", "Lost", null, hx + half - 14 - bw, fy + 42, bw, 38, Kit.Style.PLAIN, v > 0)) {
            manual(m, -v);
        }
        k.fit("Many servers have rules about gambling. Check yours, and only bet what you are happy to lose." + (m.isEnabled() ? "" : " Gambling Profit is off, so payments are not counted."),
                x + 2, y + h - 8, w, 13, Weight.REGULAR, Kit.FAINT);
    }

    private void manual(GamblingProfit m, long profit) {
        Table.LEDGER.add(System.currentTimeMillis(), "", profit, "By hand");
        Table.changed();
        m.check();
        amount = "";
    }

    private static void list(Kit k, Ledger led, long since, float x, float y, float w, float h) {
        k.group(x, y, w, h);
        k.text("Bets", x + 16, y + 22, 14, Weight.SEMIBOLD, Kit.TEXT);
        List<Ledger.Entry> all = led.entries();
        int first = all.size();
        while (first > 0 && all.get(first - 1).time() >= since) {
            first--;
        }
        int n = all.size() - first, open = led.open().size();
        if (n + open == 0) {
            k.textCentre("No bets in this period", x + w / 2f, y + h / 2f, 14, Weight.REGULAR, Kit.FAINT);
            return;
        }
        float row = 38, top = y + 40, room = h - 46, ry = k.beginScroll("pr.list", x + 4, top, w - 8, room, (n + open) * row);
        for (Ledger.Open o : List.copyOf(led.open())) {
            k.fit(o.who(), x + 16, ry + 19, w - 190, 14, Weight.SEMIBOLD, Kit.TEXT);
            k.textRight(Money.brief(o.amount()) + " open", x + w - 72, ry + 19, 13.5f, Weight.SEMIBOLD, Kit.SOFT);
            if (k.button("pr.open." + o.time(), "Lost", null, x + w - 66, ry + 5, 50, 28, Kit.Style.PLAIN, true)) {
                led.lost(o, System.currentTimeMillis());
                Table.changed();
            }
            ry += row;
        }
        for (int i = all.size() - 1; i >= first; i--) {
            if (ry + row > top && ry < top + room && i < all.size()) {
                Ledger.Entry e = all.get(i);
                k.fit(e.who().isEmpty() ? e.how() : e.who(), x + 16, ry + 19, w - 206, 14, Weight.SEMIBOLD, Kit.TEXT);
                k.textRight(PaymentsPage.when(e.time()), x + w - 128, ry + 19, 12, Weight.REGULAR, Kit.FAINT);
                k.textRight(Money.signed(e.profit()), x + w - 46, ry + 19, 14.5f, Weight.BOLD, e.profit() > 0 ? 0xFF86E8B8 : Kit.TEXT);
                if (k.button("pr.del." + i, "", Icon.CLOSE, x + w - 40, ry + 6, 26, 26, Kit.Style.QUIET, true)) {
                    led.remove(e);
                    Table.changed();
                }
            }
            ry += row;
        }
        k.endScroll();
    }
}
