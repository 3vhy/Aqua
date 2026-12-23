package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/** Everything listed on the auction house, with what each item usually sells for. */
final class AuctionPage extends Page {
    private static String query = "";
    private static Market.Sort sort = Market.Sort.RECENT;
    private static Items.Group group = Items.Group.ALL;
    private static String under = "";

    private String typed = query;
    private long typedAt;
    private List<Market.Listing> found = List.of();
    private String foundFor = "";
    private long foundAt;
    @Nullable private Market.Listing chosen;
    private String watchPrice = "";

    AuctionPage(MarketScreen s) {
        super(s, "Auction House");
    }

    void search(String q) {
        typed = query = q.strip();
        group = Items.Group.ALL;
        under = "";
        chosen = null;
    }

    @Override
    String tagline() {
        return "The auctions you have looked at. You buy in the server's own menu.";
    }

    @Override
    boolean returns() {
        return true;
    }

    private static String line() {
        return query.isBlank() ? DonutHub.get().auction.get() : DonutLink.fill(DonutHub.get().auctionSearch.get(), query);
    }

    /** What was seen for this search; looked up again when something changes, and once a second. */
    private List<Market.Listing> rows() {
        String now = query + "\n" + sort + "\n" + group + "\n" + under + "\n" + Prices.version();
        if (!now.equals(foundFor) || System.currentTimeMillis() - foundAt > 1000) {
            foundFor = now;
            foundAt = System.currentTimeMillis();
            double max = Amount.parse(under);
            List<Market.Listing> out = Seen.listings(query, sort);
            out.removeIf(l -> !group.has(l.goods()) || !Double.isNaN(max) && l.each() > max);
            found = out;
        }
        return found;
    }

    @Override
    float tools(Kit k, float right, float cy) {
        String label = query.isBlank() ? "Open on server" : "Search on server";
        float w = Kit.buttonWidth(label, Icon.SERVER);
        command(k, "auction.open", right - w, cy - 17, w, label, Icon.SERVER, Kit.Style.ACCENT, line());
        return right - w;
    }

    @Override
    boolean key(KeyInput in) {
        if (in.key() == GLFW.GLFW_KEY_F && in.hasCtrlOrCmd()) {
            screen.focusField("auction.search");
            return true;
        }
        return false;
    }

    private void submit(String q) {
        String s = q.strip();
        if (!s.equalsIgnoreCase(query)) {
            query = s;
            chosen = null;
        }
        MarketStore.recent(MarketStore.searches(), s);
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        boolean wide = w >= 690;
        if (chosen != null && !wide) {
            detail(k, x, y, w, h, true);
            return;
        }
        float seg = Math.min(320, w * 0.44f);
        typed = k.field("auction.search", x, y, w - seg - 10, 34, typed, "Search items, such as diamond", 60, Icon.SEARCH, t -> {
            typed = t;
            typedAt = System.currentTimeMillis();
        }, this::submit);
        if (typedAt != 0 && System.currentTimeMillis() - typedAt > 700) {
            typedAt = 0;
            query = typed.strip();
        }
        Market.Sort[] all = Market.Sort.values();
        String[] names = new String[all.length];
        for (int i = 0; i < all.length; i++) {
            names[i] = all[i].label;
        }
        int now = k.segments("auction.sort", x + w - seg, y, seg, 34, names, sort.ordinal());
        if (now != sort.ordinal()) {
            sort = all[now];
            k.scrollTop("auction.list");
        }
        float cx = x;
        float cy = y + 44;
        for (Items.Group g : Items.Group.values()) {
            float cw = Kit.chipWidth(g.label);
            if (cx + cw > x + w - 134) {
                break;
            }
            if (k.chip("auction.group." + g.name().toLowerCase(java.util.Locale.ROOT), cx, cy, g.label, group == g)) {
                group = g;
                k.scrollTop("auction.list");
            }
            cx += cw + 6;
        }
        under = k.field("auction.under", x + w - 128, cy, 128, 26, under, "Max each, 1.5m", 12, null, t -> under = t, null);

        float ly = cy + 36;
        float lh = h - (ly - y);
        float lw = chosen != null ? w - 306 : w;
        List<Market.Listing> rows = rows();
        float foot = 30;
        if (rows.isEmpty()) {
            boolean any = !Seen.all().isEmpty();
            boolean words = !query.isBlank();
            nothing(k, x, ly, lw, lh, words ? Icon.SEARCH : Icon.BOX, words ? "Not seen yet" : any ? "Nothing here" : "Open the auction house once",
                    any && !words ? "The filters hide everything you have seen." : "Every page you look at on the server is remembered here, with its prices.",
                    words ? "Search on server" : "Open on server", line());
        } else {
            list(k, x, ly, lw - 8, lh - foot, rows, lw);
            k.label(rows.size() == 1 ? "1 auction seen" : Amount.full(rows.size()) + " auctions seen. Some may be sold by now.", x + 4, y + h - 12, 11.5f, Weight.MEDIUM, k.soft(), lw - 8);
        }
        if (chosen != null) {
            detail(k, x + w - 294, ly, 294, lh, false);
        }
    }

    private void list(Kit k, float x, float y, float w, float h, List<Market.Listing> rows, float full) {
        boolean roomy = full > 620;
        k.beginScroll("auction.list", x, y, w, h);
        long now = System.currentTimeMillis();
        float ry = 0;
        for (int i = 0; i < rows.size(); i++, ry += 56) {
            if (!k.visible(ry, 52)) {
                continue;
            }
            Market.Listing l = rows.get(i);
            Market.Goods g = l.goods();
            boolean on = chosen != null && chosen.key().equals(l.key());
            if (k.card("auction.row." + i, 0, ry, w, 50, 13, on)) {
                chosen = on ? null : l;
                watchPrice = "";
            }
            ItemStack st = Items.stack(g);
            k.item(st, 10, ry + 9, 32, true);
            k.itemTip(st, 6, ry + 5, 40, 40);
            float priceW = roomy ? 150 : 112;
            float name = roomy ? w - 54 - priceW - 210 : w - 54 - priceW - 6;
            k.label(Items.name(g), 54, ry + 18, 13, Weight.SEMIBOLD, k.text(), name);
            String sub = enchants(g);
            if (roomy) {
                k.label(sub.isEmpty() ? g.count() > 1 ? g.count() + " pieces" : "Single" : sub, 54, ry + 34, 11, Weight.REGULAR, k.soft(), name);
                float hx = w - priceW - 200;
                k.head(null, l.seller(), hx, ry + 15, 20);
                k.label(l.seller(), hx + 28, ry + 18, 11.5f, Weight.MEDIUM, k.soft(), 150);
                k.label(l.endsAt() == 0 ? seen(l.seenAt()) : Amount.duration(l.endsAt() - now) + " left", hx + 28, ry + 34, 11, Weight.REGULAR, k.faint(), 150);
            } else {
                k.label(sub.isEmpty() ? l.seller() : sub, 54, ry + 34, 11, Weight.REGULAR, k.soft(), name);
            }
            k.right(Amount.money(l.price()), w - 14, ry + 18, 14, Weight.BOLD, k.text());
            Prices.Typical t = Prices.typical(g);
            String each = g.count() > 1 ? Amount.money(l.each()) + " each" : "";
            if (t != null && l.each() < t.each() * 0.93) {
                String off = Math.round((1 - l.each() / t.each()) * 100) + "% under usual";
                k.right(off, w - 14, ry + 34, 11, Weight.SEMIBOLD, k.fade(Kit.GOOD));
            } else {
                k.right(each.isEmpty() ? t != null && l.each() > t.each() * 1.15 ? "above usual" : "" : each, w - 14, ry + 34, 11, Weight.MEDIUM, k.soft());
            }
        }
        k.endScroll(ry - 6);
    }

    static String enchants(Market.Goods g) {
        if (g.enchants().isEmpty()) {
            return g.contents().isEmpty() ? "" : g.contents().size() + (g.contents().size() == 1 ? " stack inside" : " stacks inside");
        }
        StringJoiner j = new StringJoiner(", ");
        g.enchants().forEach((id, lvl) -> j.add(Market.pretty(id) + (lvl > 1 ? " " + roman(lvl) : "")));
        return j.toString();
    }

    private static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n < r.length ? r[n] : String.valueOf(n);
    }

    private void detail(Kit k, float x, float y, float w, float h, boolean back) {
        Market.Listing l = chosen;
        Market.Goods g = l.goods();
        k.pane(x, y, w, h, 16);
        float px = x + 14;
        float pw = w - 28;
        ItemStack st = Items.stack(g);
        R2D.round(k.ctx, px, y + 14, 52, 52, 14, k.white(0.08f));
        k.item(st, px + 6, y + 20, 40, true);
        k.itemTip(st, px, y + 14, 52, 52);
        if (k.round("auction.close", x + w - 40, y + 12, 28, back ? Icon.CHEVRON_LEFT : Icon.CLOSE, back ? "Back to the list" : "Close")) {
            chosen = null;
            return;
        }
        k.label(Items.name(g), px + 64, y + 28, 14.5f, Weight.SEMIBOLD, k.text(), pw - 64 - 32);
        k.head(null, l.seller(), px + 64, y + 42, 16);
        k.label(l.seller() + (l.endsAt() == 0 ? "" : ", " + Amount.duration(l.endsAt() - System.currentTimeMillis()) + " left"), px + 86, y + 50, 11.5f, Weight.MEDIUM, k.soft(), pw - 90);

        Prices.Typical t = Prices.typical(g);
        float half = pw / 2f;
        k.stat(px, y + 80, half - 6, "Price", Amount.money(l.price()), k.text());
        k.stat(px + half, y + 80, half - 6, g.count() > 1 ? "Each, of " + g.count() : "Usual price", g.count() > 1 ? Amount.money(l.each()) : t == null ? "Unknown" : Amount.money(t.each()),
                k.text());
        List<Prices.Point> sold = Prices.history(g);
        float chartH = Math.max(110, h - 292);
        float ky = y + 126;
        if (sold.isEmpty()) {
            k.pane(px, ky, pw, chartH, 14);
            k.middle("No prices seen yet", px + pw / 2f, ky + chartH / 2f, 12.5f, Weight.MEDIUM, k.soft());
        } else {
            List<Chart.Dot> dots = new ArrayList<>();
            for (Prices.Point p : sold.subList(Math.max(0, sold.size() - 160), sold.size())) {
                dots.add(new Chart.Dot(p.at(), p.each(), p.count() > 1 ? "each, for " + p.count() : "each"));
            }
            Chart.draw(k, px, ky, pw, chartH, dots, false, t == null ? Double.NaN : t.each(), t == null ? null : "usual " + Amount.money(t.each()), Amount::money);
        }
        float ty = ky + chartH + 14;
        boolean exact = sold.size() >= 3 && sold.get(0).key().equals(g.key());
        String note = sold.isEmpty() ? "" : sold.size() + (sold.size() == 1 ? " price seen" : " prices seen") + (exact || g.enchants().isEmpty() ? "" : ", other enchantments too");
        k.label(note, px, ty, 11, Weight.MEDIUM, k.soft(), pw);
        float by = y + h - 122;
        k.section("Tell me when one is listed for less", px, by - 6 + 6);
        watchPrice = k.field("auction.watch.price", px, by + 12, pw - 96, 32, watchPrice, t != null ? Amount.compact(t.each() * 0.85) : "Price each", 14, null, v -> watchPrice = v, null);
        double limit = Amount.parse(watchPrice.isBlank() && t != null ? Amount.compact(t.each() * 0.85) : watchPrice);
        if (k.button("auction.watch", px + pw - 88, by + 12, 88, 32, "Watch", Icon.BELL, Kit.Style.GLASS, limit > 0, limit > 0 ? null : "Type a price first")) {
            WatchPage.add(searchFor(g), g.id(), limit);
            watchPrice = "";
        }
        String line = DonutLink.fill(DonutHub.get().auctionSearch.get(), searchFor(g));
        command(k, "auction.server", px, y + h - 48, pw, "Find on server", Icon.SERVER, Kit.Style.ACCENT, line);
    }

    /** What to type in the server's search to find this item. */
    static String searchFor(Market.Goods g) {
        String l = Items.name(g).replaceAll("[^\\p{L}\\p{N} '_-]", "").strip();
        return l.isEmpty() || l.length() > 40 ? Market.pretty(g.id()) : l;
    }
}
