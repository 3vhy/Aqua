package dev.aqua.client.donut.money.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.Money;
import dev.aqua.client.donut.money.PayCommand;
import dev.aqua.client.donut.money.PayModule;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;

import java.util.ArrayList;
import java.util.List;

/** Pick a player, pick an amount, confirm: the confirm click sends one command. */
final class PayPage implements MoneyScreen.Page {
    private final PlayerPicker picker = new PlayerPicker("pay");
    private String amount = "";
    /** What is being confirmed; null while still choosing. */
    private String askedPlayer;
    private long askedAmount;
    private final List<PayCommand.Sent> sent = new ArrayList<>();

    @Override
    public void draw(Kit k, float x, float y, float w, float h) {
        float lw = Math.min(330, w * 0.42f), rx = x + lw + 20, rw = w - lw - 20;
        picker.draw(k, x, y, lw, h);
        PayModule mod = Aqua.module(PayModule.class);
        long value = Money.parse(amount);
        boolean named = PayCommand.validName(picker.chosen);

        k.group(rx, y, rw, 84);
        if (named) {
            Heads.draw(k.ctx, picker.chosen, rx + 46, y + 42, 54, 1f);
            k.text("Pay to", rx + 86, y + 29, 14, Weight.MEDIUM, Kit.SOFT);
            k.fit(picker.chosen, rx + 86, y + 53, rw - 100, 22, Weight.BOLD, Kit.TEXT);
        } else {
            k.textCentre("Choose a player on the left", rx + rw / 2f, y + 42, 16, Weight.MEDIUM, Kit.SOFT);
        }

        float cy = y + 98;
        amount = k.field("pay.amount", amount, "Amount, such as 500K or 2.5M", 24, rx, cy, rw, 54, 22);
        cy += 64;
        List<String> chips = mod == null ? List.of() : mod.chips.get();
        int cols = 4, i = 0;
        float cw = (rw - (cols - 1) * 8) / cols;
        for (String c : chips) {
            if (k.chip("pay.chip." + c, "$" + c, rx + (i % cols) * (cw + 8), cy + (i / cols) * 42, cw, 34, Money.parse(c) == value && value > 0)) {
                amount = c;
            }
            i++;
        }
        cy += ((chips.size() + cols - 1) / cols) * 42 + 8;
        if (askedPlayer != null && (!askedPlayer.equals(picker.chosen) || askedAmount != value)) {
            // Anything changed after asking: ask again.
            askedPlayer = null;
        }
        if (askedPlayer == null) {
            String label = value > 0 ? "Pay " + Money.full(value) : "Pay";
            if (k.button("pay.ask", label, Icon.EXPORT, rx, cy, rw, 48, Kit.Style.MAIN, named && value > 0)) {
                askedPlayer = picker.chosen;
                askedAmount = value;
            }
        } else {
            float half = (rw - 10) * 0.36f;
            if (k.button("pay.cancel", "Cancel", null, rx, cy, half, 48, Kit.Style.PLAIN, true)) {
                askedPlayer = null;
            }
            if (k.button("pay.confirm", "Confirm: " + Money.full(value) + " to " + picker.chosen, Icon.CHECK, rx + half + 10, cy, rw - half - 10, 48, Kit.Style.MAIN, true)) {
                PayCommand.Sent s = PayCommand.send(picker.chosen, value, PayCommand.Purpose.GENERAL);
                if (s != null) {
                    sent.add(0, s);
                    if (sent.size() > 20) {
                        sent.remove(20);
                    }
                    amount = "";
                }
                askedPlayer = null;
            }
        }
        cy += 60;
        k.fit(named && value > 0 ? "One click sends one command: /" + PayCommand.line(picker.chosen, value) : amount.isBlank() || value > 0
                ? "One confirm click sends one command. Nothing is paid by itself." : "That is not an amount. Try 500K, 2.5M or 1,250,000.",
                rx, cy, rw, 13.5f, Weight.REGULAR, amount.isBlank() || value > 0 ? Kit.FAINT : 0xFFFFB4A8);
        cy += 20;
        float left = y + h - cy;
        if (left > 60) {
            k.group(rx, cy, rw, left);
            if (sent.isEmpty()) {
                k.textCentre("Payments you send from here appear in this list", rx + rw / 2f, cy + left / 2f, 14, Weight.REGULAR, Kit.FAINT);
                return;
            }
            float ry = k.beginScroll("pay.sent", rx + 4, cy + 4, rw - 8, left - 8, sent.size() * 40);
            for (PayCommand.Sent s : sent) {
                Heads.draw(k.ctx, s.player, rx + 28, ry + 20, 26, 1f);
                k.fit(s.player, rx + 50, ry + 20, rw * 0.32f, 14.5f, Weight.SEMIBOLD, Kit.TEXT);
                k.text(Money.brief(s.amount), rx + rw * 0.46f, ry + 20, 14.5f, Weight.SEMIBOLD, Kit.TEXT);
                k.textRight(s.confirmed() ? "Paid" : s.unanswered() ? "No answer from the server" : "Waiting", rx + rw - 18, ry + 20, 13.5f, Weight.MEDIUM,
                        s.confirmed() ? 0xFF7FE3B0 : s.unanswered() ? 0xFFFFC58A : Kit.SOFT);
                ry += 40;
            }
            k.endScroll();
        }
    }
}
