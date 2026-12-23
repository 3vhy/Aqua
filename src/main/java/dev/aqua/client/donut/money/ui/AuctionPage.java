package dev.aqua.client.donut.money.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.donut.money.AuctionHost;
import dev.aqua.client.donut.money.Money;
import dev.aqua.client.donut.money.PayCommand;
import dev.aqua.client.donut.money.auction.Auction;
import dev.aqua.client.donut.money.auction.AuctionDisplay;
import dev.aqua.client.donut.money.fx.Banner;
import dev.aqua.client.donut.money.fx.MeshView;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

import java.util.List;

/** Sets an auction up, then runs it. */
final class AuctionPage implements MoneyScreen.Page {
    private static final int[] TIMES = {60, 120, 300, 600, 1800, 3600};
    private static final String[] TIME_NAMES = {"1 min", "2 min", "5 min", "10 min", "30 min", "1 hour"};
    /** Inventory slot of the chosen item; -1 is whatever you hold. */
    private int slot = -1;
    private String title = "", name = "", amount = "";
    private String sure = "";

    @Override
    public void draw(Kit k, float x, float y, float w, float h) {
        AuctionHost m = Aqua.module(AuctionHost.class);
        if (m == null) {
            return;
        }
        if (m.auction() == null) {
            setup(k, m, x, y, w, h);
        } else {
            running(k, m, m.auction(), x, y, w, h);
        }
    }

    private static float turn() {
        return Aqua.ui().reducedMotion.on() ? 0.4f : (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f;
    }

    private static void show(Kit k, ItemStack s, float cx, float cy, float size) {
        Paint.radial(k.ctx, cx, cy, size * 0.95f, 0x2EBFE0FF);
        MeshView.item(k.ctx, s, cx, cy, size, ms -> ms.multiply(new org.joml.Quaternionf().rotateX(0.12f).rotateY(Banner.spin(turn() * 0.9f))));
    }

    // ------------------------------------------------------------------ setting up

    private void amountField(Kit k, String id, StringSetting s, String label, String hint, float x, float y, float w) {
        k.text(label, x + 2, y + 8, 13, Weight.MEDIUM, Kit.SOFT);
        String now = s.get().equals("0") ? "" : s.get(), next = k.field(id, now, hint, 16, x, y + 19, w, 38, 15);
        if (!next.equals(now)) {
            s.set(next.isBlank() ? "0" : next);
        }
    }

    private static void option(Kit k, String id, BoolSetting s, String label, float x, float y, float w) {
        if (k.toggle(id, x, y, s.on())) {
            s.set(!s.on());
        }
        k.fit(label, x + 56, y + 13, w - 58, 14, Weight.MEDIUM, Kit.TEXT);
    }

    private void setup(Kit k, AuctionHost m, float x, float y, float w, float h) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            k.textCentre("Join a server to host an auction", x + w / 2f, y + h / 2f, 16, Weight.MEDIUM, Kit.SOFT);
            return;
        }
        var inv = mc.player.getInventory();
        ItemStack item = slot < 0 ? mc.player.getMainHandStack() : inv.getStack(slot);
        float lw = 318, rx = x + lw + 20, rw = w - lw - 20;
        k.group(x, y, lw, 168);
        if (item.isEmpty()) {
            k.textCentre("Hold an item, or choose one below", x + lw / 2f, y + 84, 14.5f, Weight.MEDIUM, Kit.SOFT);
        } else {
            show(k, item, x + lw / 2f, y + 74, 92);
            k.textCentre(dev.aqua.client.render.font.AquaFont.ellipsize((item.getCount() > 1 ? item.getCount() + " x " : "") + item.getName().getString(), lw - 30, 15, Weight.SEMIBOLD),
                    x + lw / 2f, y + 147, 15, Weight.SEMIBOLD, Kit.TEXT);
        }
        float cell = (lw - 16) / 9f, gy = y + 178;
        k.group(x, gy, lw, cell * 4 + 22);
        for (int i = 0; i < 36; i++) {
            // The bag first, the hotbar under it, as in the inventory.
            int s = i < 27 ? i + 9 : i - 27;
            float cx = x + 8 + (i % 9) * cell, cy = gy + 8 + (i / 9) * cell + (i >= 27 ? 6 : 0);
            boolean on = s == slot || slot < 0 && s == inv.getSelectedSlot();
            ItemStack st = inv.getStack(s);
            float hov = k.spring("au.slot" + s, k.over(cx, cy, cell, cell) && !st.isEmpty() ? 1 : 0);
            Paint.fill(k.ctx, cx + 1.5f, cy + 1.5f, cell - 3, cell - 3, 7, on ? Colors.withAlpha(Tokens.accent(), 0.50f) : Colors.withAlpha(0xFFFFFFFF, 0.05f + 0.08f * hov));
            if (!st.isEmpty()) {
                var ms = k.ctx.getMatrices();
                ms.pushMatrix();
                float f = (cell - 9) / 16f;
                ms.translate(cx + 4.5f, cy + 4.5f);
                ms.scale(f, f);
                k.ctx.drawItem(st, 0, 0);
                ms.popMatrix();
                if (k.take("au.slot." + s, cx, cy, cell, cell)) {
                    slot = s;
                }
            }
        }
        float ny = gy + cell * 4 + 34;
        float left = y + h - ny;
        if (left > 40) {
            k.wrap("Only you see the floating display. Other players see your chat messages and trade with you as usual.", x + 2, ny, lw - 4, 13, Kit.FAINT);
        }

        title = k.field("au.title", title, item.isEmpty() ? "Title" : item.getName().getString(), 40, rx, y, rw, 40, 15);
        float fw = (rw - 20) / 3f, cy = y + 50;
        amountField(k, "au.min", m.min, "Minimum bid", "1M", rx, cy, fw);
        amountField(k, "au.max", m.max, "Maximum bid", "None", rx + fw + 10, cy, fw);
        amountField(k, "au.step", m.step, "Bid step", "100K", rx + (fw + 10) * 2, cy, fw);
        cy += 70;
        k.text("Duration", rx + 2, cy + 8, 13, Weight.MEDIUM, Kit.SOFT);
        k.textRight(Auction.clock(m.seconds.i() * 1000L), rx + rw - 2, cy + 8, 14, Weight.BOLD, Kit.TEXT);
        float tw = (rw - 5 * 7) / 6f;
        for (int i = 0; i < TIMES.length; i++) {
            if (k.chip("au.time." + TIMES[i], TIME_NAMES[i], rx + i * (tw + 7), cy + 20, tw, 34, m.seconds.i() == TIMES[i])) {
                m.seconds.set((double) TIMES[i]);
            }
        }
        cy += 68;
        k.text("Late bid extension", rx + 2, cy + 10, 13, Weight.MEDIUM, Kit.SOFT);
        k.textRight(m.antiSnipe.i() == 0 ? "Off" : m.antiSnipe.i() + " s", rx + rw - 2, cy + 10, 14, Weight.BOLD, Kit.TEXT);
        float s = k.slider("au.snipe", m.antiSnipe.f(), 0, 60, 5, rx + 150, cy + 10, rw - 210);
        if (Math.abs(s - m.antiSnipe.f()) > 0.01f) {
            m.antiSnipe.set((double) s);
        }
        cy += 32;
        k.group(rx, cy, rw, 116);
        float half = rw / 2f;
        option(k, "au.buyout", m.buyOut, "Sell at the maximum", rx + 14, cy + 10, half - 16);
        option(k, "au.addup", m.addUp, "Payments add up", rx + half + 6, cy + 10, half - 16);
        option(k, "au.chat", m.chatBids, "Bids in chat (\"bid 5m\")", rx + 14, cy + 45, half - 16);
        option(k, "au.display", m.display, "Floating display", rx + half + 6, cy + 45, half - 16);
        option(k, "au.announce", m.announceStart, "Announce at the start", rx + 14, cy + 80, half - 16);
        option(k, "au.sound", m.sound, "Sound", rx + half + 6, cy + 80, half - 16);
        cy += 128;
        String wrong = m.problem(item);
        if (k.button("au.start", m.announceStart.on() ? "Start and announce once" : "Start auction", Icon.PLAY, rx, cy, rw, 48, Kit.Style.MAIN, wrong == null)) {
            m.start(item, title);
            title = "";
            slot = -1;
            return;
        }
        cy += 58;
        k.fit(wrong != null ? wrong : "Bids are payments you receive while it runs. Nothing is paid back unless you press Refund.", rx, cy + 6, rw, 13, Weight.REGULAR,
                wrong != null ? 0xFFFFC58A : Kit.FAINT);
        cy += 22;
        past(k, m, rx, cy, rw, y + h - cy);
    }

    private void past(Kit k, AuctionHost m, float x, float y, float w, float h) {
        JsonArray a = m.history();
        if (h < 50 || a.isEmpty()) {
            return;
        }
        k.group(x, y, w, h);
        float ry = k.beginScroll("au.past", x + 4, y + 4, w - 8, h - 8, a.size() * 34);
        for (int i = a.size() - 1; i >= 0; i--) {
            JsonObject o = a.get(i).getAsJsonObject();
            String who = o.get("winner").getAsString();
            k.fit(o.get("title").getAsString(), x + 16, ry + 17, w * 0.36f, 14, Weight.SEMIBOLD, Kit.TEXT);
            k.fit(who.isEmpty() ? "No bids" : "Sold to " + who, x + w * 0.42f, ry + 17, w * 0.32f, 13.5f, Weight.REGULAR, Kit.SOFT);
            k.textRight(who.isEmpty() ? "" : Money.brief(o.get("amount").getAsLong()), x + w - 18, ry + 17, 14.5f, Weight.BOLD, Kit.TEXT);
            ry += 34;
        }
        k.endScroll();
    }

    // ------------------------------------------------------------------ running

    private boolean ask(Kit k, String id, String label, String again, float x, float y, float w, Kit.Style style) {
        boolean asked = sure.equals(id);
        if (k.button(id, asked ? again : label, null, x, y, w, 36, asked ? Kit.Style.DANGER : style, true)) {
            if (asked) {
                sure = "";
                return true;
            }
            sure = id;
        }
        return false;
    }

    private void running(Kit k, AuctionHost m, Auction a, float x, float y, float w, float h) {
        long now = System.currentTimeMillis();
        List<Auction.Refund> refunds = a.refunds();
        // The state of things.
        k.group(x, y, w, 118);
        show(k, m.stack(), x + 66, y + 59, 78);
        Auction.Bid l = a.leader();
        float tx = x + 132, mid = x + w * 0.60f;
        k.fit(a.title, tx, y + 32, mid - tx - 80, 20, Weight.BOLD, Kit.TEXT);
        k.fit("From " + Money.brief(a.min) + (a.max > 0 ? " to " + Money.brief(a.max) : "") + ", steps of " + Money.brief(a.step), tx, y + 59, mid - tx - 80, 14, Weight.MEDIUM, Kit.SOFT);
        k.fit(AuctionDisplay.stage(a, now) + (a.extended > 0 && a.open() ? ". Extended " + a.extended + (a.extended == 1 ? " time" : " times") : ""), tx, y + 85, mid - tx - 80, 14, Weight.SEMIBOLD, AuctionDisplay.clockColor(a, now));
        k.textCentre(a.open() ? Auction.clock(a.remaining(now)) : a.state == Auction.State.SOLD ? "Sold" : "Over", mid, y + 59, 46, Weight.BOLD, AuctionDisplay.clockColor(a, now));
        float right = x + w - 22;
        if (l != null) {
            k.textRight(Money.brief(l.amount), right, y + 43, 30, Weight.BOLD, 0xFF8FF0BF);
            float nw = Math.min(150, Kit.width(l.player, 15, Weight.SEMIBOLD));
            k.fit(l.player, right - nw, y + 81, nw + 1, 15, Weight.SEMIBOLD, Kit.TEXT);
            Heads.draw(k.ctx, l.player, right - nw - 20, y + 81, 26, 1f);
        } else {
            k.textRight("No bids yet", right, y + 59, 16, Weight.SEMIBOLD, Kit.SOFT);
        }
        float cy = y + 130, bw = (w - 5 * 8) / 6f;
        if (a.open()) {
            boolean paused = a.state == Auction.State.PAUSED;
            if (k.button("au.pause", paused ? "Resume" : "Pause", paused ? Icon.PLAY : Icon.PAUSE, x, cy, bw, 36, Kit.Style.PLAIN, true)) {
                m.pause();
            }
            if (k.button("au.more", "+1 minute", null, x + (bw + 8), cy, bw, 36, Kit.Style.PLAIN, true)) {
                m.addTime(60);
            }
            if (k.button("au.say", "Announce", Icon.BELL, x + (bw + 8) * 2, cy, bw, 36, Kit.Style.PLAIN, !m.announcementText().isBlank())) {
                m.announce();
            }
            if (k.button("au.move", "Move here", null, x + (bw + 8) * 3, cy, bw, 36, Kit.Style.PLAIN, true)) {
                m.moveHere();
            }
            if (ask(k, "au.end", l == null ? "End now" : "Sell now", l == null ? "End it?" : "Sell to leader?", x + (bw + 8) * 4, cy, bw, Kit.Style.PLAIN)) {
                m.endNow();
            }
            if (ask(k, "au.cancel", "Cancel", "Really cancel?", x + (bw + 8) * 5, cy, bw, Kit.Style.DANGER)) {
                m.cancel();
            }
        } else {
            String text = a.state == Auction.State.SOLD && l != null ? "Hand the item to " + l.player + (l.held > 0 ? ", who has paid " + Money.full(l.held) : ", who still has to pay " + Money.full(l.amount))
                    : a.state == Auction.State.CANCELLED ? "Cancelled. Everything that was paid can be refunded" : "It ended without a bid";
            k.fit(text, x + 4, cy + 18, w - 200, 15, Weight.SEMIBOLD, Kit.TEXT);
            boolean open = !refunds.isEmpty();
            if (open ? ask(k, "au.done", "Finish", "Leave refunds?", x + w - 180, cy, 180, Kit.Style.PLAIN) : k.button("au.done", "Finish", Icon.CHECK, x + w - 180, cy, 180, 36, Kit.Style.MAIN, true)) {
                m.done();
                return;
            }
        }
        cy += 50;
        float half = (w - 14) / 2f, lh = y + h - cy, foot = a.open() ? 48 : 0;
        // Every bid, newest first, with what became of it.
        k.group(x, cy, half, lh - foot);
        k.text("Bids", x + 18, cy + 21, 15, Weight.BOLD, Kit.TEXT);
        k.textRight(Integer.toString(a.bids.size()), x + half - 18, cy + 21, 14, Weight.SEMIBOLD, Kit.SOFT);
        float listH = lh - foot - 44, row = 40;
        if (a.bids.isEmpty()) {
            k.textCentre("Payments you receive show up here", x + half / 2f, cy + 40 + listH / 2f, 14, Weight.REGULAR, Kit.FAINT);
        } else {
            float ry = k.beginScroll("au.bids", x + 4, cy + 38, half - 8, listH, a.bids.size() * row);
            for (int i = a.bids.size() - 1; i >= 0; i--) {
                if (ry + row > cy && ry < cy + lh) {
                    Auction.Bid b = a.bids.get(i);
                    boolean lead = b.status == Auction.Status.LEADING;
                    Heads.draw(k.ctx, b.player, x + 32, ry + row / 2f, 26, 1f);
                    k.fit(b.player, x + 54, ry + row / 2f, half * 0.30f, 14, Weight.SEMIBOLD, Kit.TEXT);
                    k.fit(b.status.label + (b.source == Auction.Source.PAYMENT ? "" : ", not paid"), x + 60 + half * 0.31f, ry + row / 2f, half * 0.30f, 13, Weight.REGULAR,
                            lead ? 0xFF8FF0BF : b.status == Auction.Status.UNDER || b.status == Auction.Status.OVER || b.status == Auction.Status.LATE ? 0xFFFFC58A : Kit.SOFT);
                    k.textRight(Money.brief(b.amount), x + half - 20, ry + row / 2f, 15, Weight.BOLD, lead ? 0xFF8FF0BF : Kit.TEXT);
                }
                ry += row;
            }
            k.endScroll();
        }
        if (foot > 0) {
            float fy = y + h - 38, f = (half - 16 - 78) / 2f;
            name = k.field("au.name", name, "Player", 16, x, fy, f, 38, 14);
            amount = k.field("au.amount", amount, "Bid", 16, x + f + 8, fy, f, 38, 14);
            boolean ok = PayCommand.validName(name.strip()) && Money.parse(amount) > 0 && a.state == Auction.State.RUNNING;
            if (k.button("au.add", "Add", null, x + (f + 8) * 2, fy, 78, 38, Kit.Style.PLAIN, ok)) {
                m.manual(name.strip(), Money.parse(amount));
                amount = "";
            }
        }
        // Money to give back: one button per player, one command per press.
        float rx = x + half + 14;
        k.group(rx, cy, half, lh);
        k.text("To refund", rx + 18, cy + 21, 15, Weight.BOLD, Kit.TEXT);
        long sum = refunds.stream().mapToLong(Auction.Refund::amount).sum();
        k.textRight(refunds.isEmpty() ? "" : Money.brief(sum), rx + half - 18, cy + 21, 14, Weight.SEMIBOLD, Kit.SOFT);
        if (refunds.isEmpty()) {
            k.textCentre("Nothing to give back", rx + half / 2f, cy + 40 + (lh - 44) / 2f, 14, Weight.REGULAR, Kit.FAINT);
            return;
        }
        float ry = k.beginScroll("au.refunds", rx + 4, cy + 38, half - 8, lh - 44, refunds.size() * 52);
        for (Auction.Refund r : refunds) {
            PayCommand.Sent sent = r.bids().getFirst().refund;
            boolean asked = r.bids().getFirst().asked, unsure = asked && (sent == null || sent.unanswered()), wait = asked && !unsure;
            Heads.draw(k.ctx, r.player(), rx + 34, ry + 25, 30, 1f);
            k.fit(r.player(), rx + 58, ry + 16, half - 58 - 160, 14.5f, Weight.SEMIBOLD, Kit.TEXT);
            k.fit(!asked ? r.why() : unsure ? "No answer. Paid already?" : "Waiting for the server", rx + 58, ry + 35, half - 58 - 160, 12.5f, Weight.REGULAR,
                    unsure ? 0xFFFFC58A : Kit.SOFT);
            if (k.button("au.refund." + r.player() + (asked ? ".again" : ""), (!asked ? "Refund " : wait ? "Sent " : "Again ") + Money.brief(r.amount()), null,
                    rx + half - 152, ry + 8, 134, 34, !asked ? Kit.Style.MAIN : Kit.Style.PLAIN, !wait)) {
                m.refund(r);
            }
            ry += 52;
        }
        k.endScroll();
    }
}
