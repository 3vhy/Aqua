package dev.aqua.client.stream.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.StreamHub;
import dev.aqua.client.stream.chat.ChatHub;
import dev.aqua.client.stream.chat.ChatText;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.module.GiveawayModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Title, prize, words and time on the left; the running giveaway on the right. */
final class SetupPage extends StudioPage {
    private static final int[] TIMES = {30, 60, 120, 300, 600, 0};
    private static final String[] TIME_NAMES = {"30 s", "1 min", "2 min", "5 min", "10 min", "No limit"};
    private boolean picking;
    private boolean sure;

    SetupPage(StudioScreen s) {
        super(s);
    }

    @Override
    boolean back() {
        boolean was = picking;
        picking = false;
        return was;
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        Giveaway g = Giveaway.get();
        GiveawayModule m = StreamHub.giveaway();
        title(k, x, "Giveaway", "Viewers type a word in chat to join. Everyone has the same chance.", w);
        float lw = 424, top = 86;
        card(k, x, top, lw, 172);
        label(k, "Title", x + 16, top + 30);
        k.field("title", x + 92, top + 14, lw - 108, 32, g.title, "Giveaway", 40, v -> {
            g.title = ChatText.clean(v, 40);
            g.edited();
        });
        label(k, "Prize", x + 16, top + 70);
        k.field("prize", x + 92, top + 54, lw - 108, 32, g.prize.text, g.prize.item.isEmpty() ? "What can they win?" : g.prize.label(), 48, v -> {
            g.prize.text = ChatText.clean(v, 48);
            g.edited();
        });
        label(k, "Item", x + 16, top + 126);
        Glass.well(k.ctx, x + 92, top + 98, 58, 58, 14, k.alpha, 0, 0);
        if (g.prize.item.isEmpty()) {
            R2D.icon(k.ctx, Icon.GIFT, x + 109, top + 115, 24, k.a(0x66FFFFFF));
        } else {
            PrizeView.draw(k.ctx, g.prize.item, x + 92, top + 98, 58, k.alpha);
        }
        boolean world = MinecraftClient.getInstance().player != null;
        float bx = x + 162;
        bx += k.button("pick", bx, top + 111, 32, g.prize.item.isEmpty() ? "Choose from inventory" : "Change", Icon.BOX, Kit.Look.NORMAL, world, () -> picking = !picking) + 8;
        if (!g.prize.item.isEmpty()) {
            k.button("noitem", bx, top + 111, 32, "Remove", null, Kit.Look.PLAIN, true, () -> g.setPrizeItem(ItemStack.EMPTY));
        }

        float t2 = top + 184;
        card(k, x, t2, lw, 134);
        label(k, "Words that join", x + 16, t2 + 22);
        chips(k, m, x + 16, t2 + 38, lw - 32);
        label(k, "Time to join", x + 16, t2 + 84 - 2);
        int sel = -1;
        for (int i = 0; i < TIMES.length; i++) {
            if (TIMES[i] == m.duration.i()) {
                sel = i;
            }
        }
        k.segments("time", x + 16, t2 + 94, lw - 32, 30, TIME_NAMES, Math.max(0, sel), i -> m.duration.set((double) TIMES[i]));

        float t3 = t2 + 146;
        card(k, x, t3, lw, 128);
        row(k, "skip_host", x + 16, t3 + 25, lw - 32, "Leave out the channel owner", m.skipHost.on(), () -> m.skipHost.set(!m.skipHost.on()));
        row(k, "skip_mods", x + 16, t3 + 64, lw - 32, "Leave out moderators", m.skipMods.on(), () -> m.skipMods.set(!m.skipMods.on()));
        row(k, "skip_winners", x + 16, t3 + 103, lw - 32, "Leave out earlier winners", m.skipWinners.on(), () -> m.skipWinners.set(!m.skipWinners.on()));

        live(k, g, m, x + lw + 14, top, w - lw - 14, t3 + 128 - top);
        k.cut("Names that can never join (chat helpers and anyone you add) are in Aqua's menu under Giveaway.", x, h - 32, 12, Weight.MEDIUM, Kit.DIM, w);
        if (picking) {
            inventory(k, g, x + 92, top + 164);
        }
    }

    private void chips(Kit k, GiveawayModule m, float x, float y, float w) {
        float cx = x;
        List<String> words = m.keywords.get();
        for (String s : words) {
            float cw = R2D.width(s, 13, Weight.SEMIBOLD) + 38;
            if (cx + cw > x + w - 92) {
                float n = R2D.width("+" + (words.size() - words.indexOf(s)), 13, Weight.SEMIBOLD);
                k.text("+" + (words.size() - words.indexOf(s)), cx + 2, y + 14, 13, Weight.SEMIBOLD, Kit.DIM);
                cx += n + 10;
                break;
            }
            Glass.chip(k.ctx, cx, y, cw, 28, 14, k.alpha, 0);
            k.text(s, cx + 12, y + 14, 13, Weight.SEMIBOLD, Kit.TEXT);
            boolean hv = k.hover(cx + cw - 24, y, 22, 28);
            R2D.icon(k.ctx, Icon.CLOSE, cx + cw - 20, y + 9, 10, k.a(hv ? Kit.RED : Kit.DIM));
            if (words.size() > 1) {
                k.zone(cx + cw - 24, y, 22, 28, () -> {
                    List<String> l = new ArrayList<>(m.keywords.get());
                    l.remove(s);
                    m.keywords.set(l);
                });
            }
            cx += cw + 6;
        }
        k.field("word", cx, y, Math.min(120, x + w - cx), 28, "", "Add a word", 32, v -> {
            String c = ChatText.clean(v, 32).toLowerCase(Locale.ROOT);
            if (!c.isEmpty() && !m.keywords.get().contains(c) && m.keywords.get().size() < 8) {
                List<String> l = new ArrayList<>(m.keywords.get());
                l.add(c);
                m.keywords.set(l);
            }
        });
    }

    private void live(Kit k, Giveaway g, GiveawayModule m, float x, float y, float w, float h) {
        card(k, x, y, w, h);
        Giveaway.State s = g.state();
        String now = switch (s) {
            case SETUP -> "Ready";
            case OPEN -> "Open";
            case PAUSED -> "Paused";
            case CLOSED -> "Entries closed";
            case DRAWN -> "Winner drawn";
        };
        int c = s == Giveaway.State.OPEN ? Kit.GREEN : s == Giveaway.State.PAUSED ? Kit.AMBER : s == Giveaway.State.DRAWN ? 0xFFFFD66B : Kit.DIM;
        float cx = x + w / 2, nw = R2D.width(now, 13, Weight.SEMIBOLD);
        R2D.circle(k.ctx, cx - nw / 2 - 9, y + 26, 4, k.a(c));
        k.centre(now, cx + 4, y + 26, 13, Weight.SEMIBOLD, Kit.SOFT);

        // The clock: a ring that empties.
        float cy = y + 134, r = 78;
        float left = g.running() && g.timed() ? g.remainingMs() / (float) Math.max(1, g.totalMs()) : s == Giveaway.State.SETUP || g.running() ? 1 : 0;
        R2D.ring(k.ctx, cx, cy, r, 8, k.a(0x22FFFFFF));
        arc(k, cx, cy, r, left, s == Giveaway.State.PAUSED ? Kit.AMBER : g.running() && g.timed() && g.remainingMs() < 10_000 ? Kit.RED : Aqua.theme().accent());
        Giveaway.Draw d = g.lastDraw();
        if (s == Giveaway.State.DRAWN && d != null) {
            dev.aqua.client.stream.hud.StreamPaint.avatar(k.ctx, cx - 26, cy - 46, 52, d.winner().name(), d.winner().platform(), k.alpha);
            String n = dev.aqua.client.render.font.AquaFont.ellipsize(d.winner().name(), 124, 17, Weight.BOLD);
            k.centre(n, cx, cy + 24, 17, Weight.BOLD, Kit.TEXT);
            k.centre(d.odds().replaceAll(" \\(.*", ""), cx, cy + 45, 12, Weight.MEDIUM, Kit.DIM);
        } else {
            String clock = g.running() ? g.timed() ? Giveaway.clock(g.remainingMs()) : "Open" : s == Giveaway.State.CLOSED ? "0:00" : m.duration.i() == 0 ? "No limit" : Giveaway.clock(m.duration.i() * 1000L);
            k.centre(clock, cx, cy - 6, clock.length() > 5 ? 26 : 38, Weight.BOLD, Kit.TEXT);
            k.centre(Giveaway.number(g.count()) + (g.count() == 1 ? " person" : " people"), cx, cy + 26, 13.5f, Weight.MEDIUM, Kit.SOFT);
        }
        String odds = g.count() == 0 ? s == Giveaway.State.OPEN ? "Waiting for the first " + m.keywords.get().get(0) : "Nobody has joined yet" : "Each has a chance of " + Giveaway.odds(g.pool().size());
        k.centre(odds, cx, y + 238, 12.5f, Weight.MEDIUM, Kit.DIM);

        float by = y + 260, bw = w - 32, half = (bw - 8) / 2;
        switch (s) {
            case SETUP -> k.button("start", x + 16, by, bw, 42, "Start", Icon.PLAY, Kit.Look.PRIMARY, true, m::startGiveaway);
            case OPEN, PAUSED -> {
                boolean p = s == Giveaway.State.PAUSED;
                k.button("pause", x + 16, by, half, 42, p ? "Carry on" : "Pause", p ? Icon.PLAY : Icon.PAUSE, Kit.Look.NORMAL, true, p ? g::resume : g::pause);
                k.button("end", x + 24 + half, by, half, 42, "End now", Icon.CHECK, Kit.Look.PRIMARY, true, g::end);
                if (g.timed()) {
                    k.button("more", x + 16, by + 50, half, 34, "+30 s", null, Kit.Look.NORMAL, true, () -> g.addTime(30));
                    k.button("less", x + 24 + half, by + 50, half, 34, "-30 s", null, Kit.Look.NORMAL, g.remainingMs() > 31_000, () -> g.addTime(-30));
                }
            }
            case CLOSED -> {
                k.button("draw", x + 16, by, bw, 42, "Draw the winner", Icon.SPARKLES, Kit.Look.PRIMARY, g.count() > 0, () -> m.drawWinner(false, m.place.get()));
                k.button("reopen", x + 16, by + 50, bw, 34, "Open again", Icon.RESET, Kit.Look.NORMAL, true, () -> g.start(m.duration.i()));
            }
            case DRAWN -> {
                boolean more = !g.pool().isEmpty();
                k.tip("This winner did not turn up: replace them", x + 16, by, half, 42);
                k.button("redraw", x + 16, by, half, 42, "Draw again", Icon.RESET, Kit.Look.NORMAL, more, () -> m.drawWinner(true, m.place.get()));
                k.tip("Keep this winner and draw one more", x + 24 + half, by, half, 42);
                k.button("another", x + 24 + half, by, half, 42, "One more", Icon.PLUS, Kit.Look.NORMAL, more, () -> m.drawWinner(false, m.place.get()));
                k.button("new", x + 16, by + 50, bw, 34, "Save and start fresh", Icon.CHECK, Kit.Look.PRIMARY, true, g::reset);
            }
        }
        if (s != Giveaway.State.DRAWN && g.count() > 0) {
            k.button("clear", x + 16, y + h - 78, bw, 30, sure ? "Press again to remove everyone" : "Remove everyone", null, sure ? Kit.Look.DANGER : Kit.Look.PLAIN, true, () -> {
                if (sure) {
                    g.clearEntries();
                }
                sure = !sure;
            });
        } else {
            sure = false;
        }
        int live = ChatHub.get().live();
        k.button("chats", x + 16, y + h - 42, bw, 30, live == 0 ? "Connect a chat" : live == 1 ? "1 chat connected" : live + " chats connected", Icon.CHAT, Kit.Look.PLAIN, true,
                () -> screen.page(StudioScreen.Page.CHAT));
    }

    private static void arc(Kit k, float cx, float cy, float r, float frac, int color) {
        int seg = 90, n = Math.round(seg * Math.max(0, Math.min(1, frac)));
        if (frac >= 0.999f) {
            R2D.ring(k.ctx, cx, cy, r, 8, k.a(color));
            return;
        }
        for (int i = 0; i < n; i++) {
            double a0 = -Math.PI / 2 - Math.PI * 2 * i / seg, a1 = -Math.PI / 2 - Math.PI * 2 * (i + 1) / seg;
            float m = r - 4;
            R2D.line(k.ctx, cx + (float) Math.cos(a0) * m, cy + (float) Math.sin(a0) * m, cx + (float) Math.cos(a1) * m, cy + (float) Math.sin(a1) * m, 8, k.a(color));
        }
    }

    private void inventory(Kit k, Giveaway g, float x, float y) {
        PlayerInventory inv = MinecraftClient.getInstance().player == null ? null : MinecraftClient.getInstance().player.getInventory();
        if (inv == null) {
            picking = false;
            return;
        }
        float cell = 42, pw = 9 * cell + 24, ph = 4 * cell + 62;
        // Anywhere else closes it.
        k.zone(-2000, -2000, 5000, 5000, () -> picking = false);
        k.ctx.createNewRootLayer();
        Glass.popup(k.ctx, x, y, pw, ph, 18, k.alpha);
        k.zone(x, y, pw, ph, () -> {
        });
        k.text("Your inventory", x + 14, y + 22, 13.5f, Weight.SEMIBOLD, Kit.TEXT);
        k.right("Shows a copy. The item stays with you.", x + pw - 14, y + 22, 11.5f, Weight.MEDIUM, Kit.DIM);
        for (int i = 0; i < 36; i++) {
            // Backpack rows first, hotbar last, like the inventory screen.
            int slot = (i + 9) % 36, row = i / 9;
            float sx = x + 12 + (i % 9) * cell, sy = y + 40 + row * cell + (row == 3 ? 8 : 0);
            ItemStack st = inv.getStack(slot);
            boolean hv = !st.isEmpty() && k.hover(sx, sy, cell - 3, cell - 3);
            R2D.round(k.ctx, sx, sy, cell - 3, cell - 3, 9, k.a(hv ? 0x40FFFFFF : 0x16FFFFFF));
            if (st.isEmpty()) {
                continue;
            }
            k.ctx.getMatrices().pushMatrix();
            k.ctx.getMatrices().translate(sx + 3.5f, sy + 3.5f);
            k.ctx.getMatrices().scale(2, 2);
            k.ctx.drawItem(st, 0, 0);
            k.ctx.getMatrices().popMatrix();
            if (st.getCount() > 1) {
                R2D.textRight(k.ctx, Integer.toString(st.getCount()), sx + cell - 6, sy + cell - 11, 12, Weight.BOLD, k.a(Colors.rgb(0xFFFFFF)));
            }
            k.button("slot." + slot, sx, sy, cell - 3, cell - 3, "", null, Kit.Look.PLAIN, true, () -> {
                g.setPrizeItem(st);
                picking = false;
            });
        }
    }
}
