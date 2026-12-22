package dev.aqua.client.donut.money.ui;

import dev.aqua.client.donut.money.PayCommand;
import dev.aqua.client.donut.money.Payment;
import dev.aqua.client.donut.money.Payments;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.render.Colors;
import dev.aqua.client.social.Friends;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/** A searchable list of players: friends and people online, with their heads. */
final class PlayerPicker {
    private record Row(String name, boolean friend, boolean online) {}

    private final String id;
    String search = "";
    String chosen = "";
    private List<Row> rows = List.of();
    private String builtFor = "\0";
    private long builtAt;

    PlayerPicker(String id) {
        this.id = id;
    }

    private void build() {
        long now = System.currentTimeMillis();
        if (search.equals(builtFor) && now - builtAt < 700) {
            return;
        }
        builtFor = search;
        builtAt = now;
        String q = search.strip().toLowerCase(Locale.ROOT), me = MinecraftClient.getInstance().getSession().getUsername();
        TreeSet<String> seen = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        List<Row> out = new ArrayList<>();
        var net = MinecraftClient.getInstance().getNetworkHandler();
        if (net != null) {
            for (PlayerListEntry e : net.getPlayerList()) {
                String n = e.getProfile().name();
                if (PayCommand.validName(n) && !n.equalsIgnoreCase(me) && seen.add(n)) {
                    out.add(new Row(n, Friends.isFriend(n), true));
                }
            }
        }
        for (String n : Friends.all()) {
            if (PayCommand.validName(n) && seen.add(n)) {
                out.add(new Row(n, true, false));
            }
        }
        List<Payment> log = Payments.all();
        for (int i = log.size() - 1, k = 0; i >= 0 && k < 200; i--, k++) {
            String n = log.get(i).player();
            if (!n.equalsIgnoreCase(me) && seen.add(n)) {
                out.add(new Row(n, false, false));
            }
        }
        out.removeIf(r -> !r.name.toLowerCase(Locale.ROOT).contains(q));
        out.sort(Comparator.comparing((Row r) -> !r.friend).thenComparing(r -> !r.online).thenComparing(r -> r.name.toLowerCase(Locale.ROOT)));
        if (!q.isEmpty() && PayCommand.validName(search.strip()) && out.stream().noneMatch(r -> r.name.equalsIgnoreCase(search.strip()))) {
            out.add(new Row(search.strip(), false, false));
        }
        rows = out.size() > 300 ? out.subList(0, 300) : out;
    }

    void draw(Kit k, float x, float y, float w, float h) {
        search = k.field(id + ".search", search, "Find a player", 16, x, y, w, 40, 15);
        build();
        float top = y + 50, rowH = 46;
        k.group(x, top, w, h - 50);
        if (rows.isEmpty()) {
            k.textCentre("No players found", x + w / 2f, top + 40, 15, Weight.MEDIUM, Kit.SOFT);
            k.textCentre("Type a full name to use it", x + w / 2f, top + 62, 13, Weight.REGULAR, Kit.FAINT);
            return;
        }
        float cy = k.beginScroll(id + ".list", x + 5, top + 5, w - 10, h - 60, rows.size() * rowH);
        for (Row r : rows) {
            if (cy + rowH > top && cy < top + h) {
                boolean on = r.name.equalsIgnoreCase(chosen);
                float hov = k.spring(id + ".h." + r.name, k.over(x + 5, cy, w - 10, rowH - 2) ? 1 : 0);
                if (on || hov > 0.01f) {
                    Paint.fill(k.ctx, x + 5, cy, w - 14, rowH - 2, 10, on ? Colors.withAlpha(Tokens.accent(), 0.42f) : Colors.withAlpha(0xFFFFFFFF, 0.07f * hov));
                }
                Heads.draw(k.ctx, r.name, x + 28, cy + rowH / 2f - 1, 30, r.online ? 1f : 0.6f);
                k.fit(r.name, x + 52, cy + rowH / 2f - 1, w - 150, 15, Weight.SEMIBOLD, r.online ? Kit.TEXT : Kit.SOFT);
                if (r.friend) {
                    Paint.icon(k.ctx, Icon.STAR, x + w - 38, cy + rowH / 2f - 9, 16, 0xFFFFD36B);
                } else if (!r.online) {
                    k.textRight("Offline", x + w - 20, cy + rowH / 2f - 1, 12.5f, Weight.REGULAR, Kit.FAINT);
                }
                if (k.take(id + ".pick." + r.name, x + 5, cy, w - 14, rowH - 2)) {
                    chosen = r.name;
                }
            }
            cy += rowH;
        }
        k.endScroll();
    }
}
