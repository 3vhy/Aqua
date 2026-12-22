package dev.aqua.client.donut.money.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.Money;
import dev.aqua.client.donut.money.Payment;
import dev.aqua.client.donut.money.Payments;
import dev.aqua.client.donut.money.PaymentsModule;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The payment log: search, a range for the amount, totals. */
final class PaymentsPage implements MoneyScreen.Page {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.UK), DAY = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.UK);
    private static final String[] KINDS = {"All", "Received", "Sent"};
    private static final String[] PERIODS = {"Session", "Today", "All time"};
    private String search = "";
    private int kind, period;
    private boolean sure;
    private List<Payment> shown = List.of();
    private String builtFor = "";
    private long total;

    /** The payments that match the search, the kind and the range, newest first. */
    private void build(PaymentsModule m) {
        long since = period == 0 ? Payments.sessionStart() : period == 1 ? Payments.todayStart() : 0;
        String key = Payments.revision() + "|" + search + "|" + kind + "|" + since + "|" + m.min.get() + "|" + m.max.get();
        if (key.equals(builtFor)) {
            return;
        }
        builtFor = key;
        String q = search.strip().toLowerCase(Locale.ROOT);
        List<Payment> out = new ArrayList<>();
        total = 0;
        List<Payment> all = Payments.all();
        for (int i = all.size() - 1; i >= 0; i--) {
            Payment p = all.get(i);
            if (p.time() < since) {
                break;
            }
            if (kind == 1 && !p.incoming() || kind == 2 && p.incoming() || !m.inRange(p.amount())
                    || !q.isEmpty() && !p.player().toLowerCase(Locale.ROOT).contains(q) && !Money.brief(p.amount()).toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            out.add(p);
            total += p.signed();
        }
        shown = out;
    }

    int count() {
        return shown.size();
    }

    static String when(long time) {
        ZonedDateTime z = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault());
        return (z.toLocalDate().equals(LocalDate.now()) ? TIME : DAY).format(z);
    }

    private static void tile(Kit k, String label, String value, String note, float x, float y, float w) {
        k.group(x, y, w, 74);
        k.fit(label, x + 16, y + 20, w - 28, 13, Weight.MEDIUM, Kit.SOFT);
        k.fit(value, x + 16, y + 45, w - 28, 22, Weight.BOLD, Kit.TEXT);
        if (!note.isEmpty()) {
            k.textRight(note, x + w - 14, y + 20, 12.5f, Weight.REGULAR, Kit.FAINT);
        }
    }

    @Override
    public void draw(Kit k, float x, float y, float w, float h) {
        PaymentsModule m = Aqua.module(PaymentsModule.class);
        if (m == null) {
            return;
        }
        long[] t = Payments.totals(period == 0 ? Payments.sessionStart() : period == 1 ? Payments.todayStart() : 0);
        period = k.segments("log.period", PERIODS, period, x, y, Math.min(330, w * 0.5f), 36);
        if (sure) {
            if (k.button("log.clear.yes", "Clear the whole log", Icon.TRASH, x + w - 200, y, 200, 36, Kit.Style.DANGER, true)) {
                Payments.clear();
                sure = false;
            }
            if (k.button("log.clear.no", "Keep it", null, x + w - 290, y, 82, 36, Kit.Style.PLAIN, true)) {
                sure = false;
            }
        } else if (k.button("log.clear", "Clear", Icon.TRASH, x + w - 100, y, 100, 36, Kit.Style.QUIET, !Payments.all().isEmpty())) {
            sure = true;
        }
        float tw = (w - 24) / 3f, cy = y + 48;
        tile(k, "Received", Money.brief(t[0]), "", x, cy, tw);
        tile(k, "Sent", Money.brief(t[1]), "", x + tw + 12, cy, tw);
        tile(k, "Balance", Money.signed(t[0] - t[1]), "", x + (tw + 12) * 2, cy, tw);
        cy += 88;

        float fw = Math.max(110, (w - 24 - 270) / 3.4f);
        search = k.field("log.search", search, "Search", 24, x, cy, w - fw * 2 - 24 - 270, 38, 14.5f);
        kind = k.segments("log.kind", KINDS, kind, x + w - fw * 2 - 16 - 262, cy, 258, 38);
        range(k, "log.min", m.min, "Minimum", x + w - fw * 2 - 8, cy, fw);
        range(k, "log.max", m.max, "Maximum", x + w - fw, cy, fw);
        cy += 48;
        build(m);
        float lh = y + h - cy - 26;
        k.group(x, cy, w, lh);
        if (shown.isEmpty()) {
            k.textCentre(Payments.all().isEmpty() ? "No payments yet" : "Nothing matches", x + w / 2f, cy + lh / 2f - 12, 16, Weight.SEMIBOLD, Kit.SOFT);
            k.textCentre(Payments.all().isEmpty() ? "They appear when the server says you were paid" : "Try another search, period or range", x + w / 2f, cy + lh / 2f + 12, 13.5f,
                    Weight.REGULAR, Kit.FAINT);
        } else {
            float row = 44, ry = k.beginScroll("log.list", x + 4, cy + 4, w - 8, lh - 8, shown.size() * row);
            int first = Math.max(0, (int) ((cy - ry) / row)), last = Math.min(shown.size(), first + (int) (lh / row) + 2);
            for (int i = first; i < last; i++) {
                Payment p = shown.get(i);
                float mid = ry + row * (i + 0.5f);
                if (i > first) {
                    k.rule(x + 58, ry + row * i, w - 80);
                }
                Heads.draw(k.ctx, p.player(), x + 32, mid, 28, 1f);
                k.fit(p.player(), x + 58, mid, w * 0.30f, 15, Weight.SEMIBOLD, Kit.TEXT);
                k.text(p.incoming() ? "paid you" : "was paid by you", x + 58 + w * 0.32f, mid, 14, Weight.REGULAR, Kit.SOFT);
                k.textRight(when(p.time()), x + w - 190, mid, 13.5f, Weight.REGULAR, Kit.FAINT);
                k.textRight((p.incoming() ? "+" : "-") + Money.brief(p.amount()), x + w - 24, mid, 16, Weight.BOLD, p.incoming() ? 0xFF86E8B8 : Kit.TEXT);
            }
            k.endScroll();
        }
        String note = shown.size() + (shown.size() == 1 ? " payment" : " payments") + " shown, " + Money.signed(total)
                + (m.limited() ? ". Payments outside your range are hidden" : "") + (m.isEnabled() ? "" : ". Payments is off, so nothing new is read");
        k.fit(note, x + 2, y + h - 9, w, 13, Weight.REGULAR, Kit.FAINT);
    }

    /** An optional amount: 0 or empty is "no limit". */
    static void range(Kit k, String id, dev.aqua.client.setting.StringSetting s, String hint, float x, float y, float w) {
        String now = s.get().equals("0") ? "" : s.get();
        String next = k.field(id, now, hint, 16, x, y, w, 38, 14.5f);
        if (!next.equals(now)) {
            s.set(next.isBlank() ? "0" : next);
        }
        if (!now.isBlank() && Money.parse(now) < 0) {
            k.text("Not an amount", x + 2, y + 45, 11.5f, Weight.MEDIUM, 0xFFFFB4A8);
        }
    }
}
