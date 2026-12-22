package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;

import java.util.ArrayList;
import java.util.List;

/** Your money since you joined, from the server's sidebar. */
final class MoneyPage extends Page {
    MoneyPage(MarketScreen s) {
        super(s, "Money");
    }

    private static MoneyTracker tracker() {
        return Aqua.modules().get(MoneyTracker.class);
    }

    @Override
    String tagline() {
        return "This session, read from the sidebar, which rounds large amounts";
    }

    @Override
    float tools(Kit k, float right, float cy) {
        MoneyTracker t = tracker();
        boolean on = k.toggle("money.on", right - 40, cy - 12, t.isEnabled());
        if (on != t.isEnabled()) {
            t.setEnabled(on, false);
        }
        if (t.known() && k.round("money.reset", right - 88, cy - 17, 34, Icon.RESET, "Count from now")) {
            t.reset();
        }
        return right - 92;
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        MoneyTracker t = tracker();
        if (!t.isEnabled() || !t.known()) {
            k.message(x, y, w, h - 40, Icon.PULSE, t.isEnabled() ? "No balance in the sidebar" : "The tracker is off",
                    t.isEnabled() ? DonutLink.here() ? "It starts as soon as the sidebar shows your money." : "It starts when you join Donut SMP." : "Switch it on to follow your money while you play.");
            return;
        }
        float gap = 10;
        float cw = (w - gap * 3) / 4f;
        String[] label = {"Now", "This session", "Gained", "Lost"};
        String[] value = {Amount.money(t.now()), t.profit() == 0 ? "No change" : Amount.signed(t.profit()), Amount.money(t.gained()), Amount.money(t.lost())};
        for (int i = 0; i < 4; i++) {
            float cx = x + i * (cw + gap);
            k.pane(cx, y, cw, 66, 15);
            k.stat(cx + 14, y + 13, cw - 24, label[i], value[i], i == 1 ? k.fade(MoneyTracker.tone(t.profit())) : k.text());
        }
        float ch = Math.max(130, (h - 66) * 0.5f);
        List<Chart.Dot> dots = new ArrayList<>();
        for (MoneyTracker.Sample s : t.samples()) {
            dots.add(new Chart.Dot(s.at(), s.money(), ""));
        }
        dots.add(new Chart.Dot(System.currentTimeMillis(), t.now(), ""));
        Chart.draw(k, x, y + 78, w, ch, dots, true, t.start(), "started at " + Amount.money(t.start()), Amount::money);
        float ly = y + 78 + ch + 14;
        double hour = t.hourly();
        k.section("Changes", x + 2, ly + 6);
        k.right(Double.isNaN(hour) ? "Per hour: after 2 minutes" : Amount.signed(hour) + " an hour", x + w - 2, ly + 6, 11.5f, Weight.MEDIUM, k.soft());
        ly += 20;
        if (t.changes().isEmpty()) {
            k.middle("Nothing yet", x + w / 2f, ly + 24, 12.5f, Weight.MEDIUM, k.faint());
            return;
        }
        k.beginScroll("money.list", x, ly, w - 8, y + h - ly);
        float ry = 0;
        for (MoneyTracker.Change c : t.changes()) {
            if (k.visible(ry, 30)) {
                k.label(Amount.signed(c.by()), 4, ry + 15, 13, Weight.SEMIBOLD, k.fade(MoneyTracker.tone(c.by())));
                k.label("to " + Amount.money(c.after()), 130, ry + 15, 12, Weight.REGULAR, k.soft());
                k.right(Amount.ago(System.currentTimeMillis() - c.at()), w - 14, ry + 15, 11.5f, Weight.REGULAR, k.faint());
            }
            ry += 30;
        }
        k.endScroll(ry);
    }
}
