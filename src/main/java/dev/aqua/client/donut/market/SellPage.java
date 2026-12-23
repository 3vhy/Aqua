package dev.aqua.client.donut.market;

import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the things in your inventory usually sell for, and a quick way to list the one in your hand. */
final class SellPage extends Page {
    private String price = "";
    private int salesPages = 3;

    private record Row(ItemStack icon, Market.Goods goods, int count, Prices.Typical typical) {}

    private List<Row> rows = List.of();
    private long rowsAt;

    SellPage(MarketScreen s) {
        super(s, "Sell");
    }

    @Override
    String tagline() {
        return "Usual auction prices, from " + Prices.size() + " sales seen";
    }

    @Override
    float tools(Kit k, float right, float cy) {
        float w = Kit.buttonWidth("Open /" + DonutHub.get().sell.get(), Icon.EXPORT);
        command(k, "sell.open", right - w, cy - 17, w, "Open /" + DonutHub.get().sell.get(), Icon.EXPORT, Kit.Style.ACCENT, DonutHub.get().sell.get());
        return right - w;
    }

    private void count() {
        if (System.currentTimeMillis() - rowsAt < 500 || mc.player == null) {
            return;
        }
        rowsAt = System.currentTimeMillis();
        Map<String, ItemStack> first = new LinkedHashMap<>();
        Map<String, Integer> n = new LinkedHashMap<>();
        for (int i = 0; i < 41; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (!st.isEmpty()) {
                String key = Items.goods(st).key();
                first.putIfAbsent(key, st);
                n.merge(key, st.getCount(), Integer::sum);
            }
        }
        List<Row> out = new ArrayList<>();
        first.forEach((key, st) -> {
            Market.Goods g = Items.goods(st);
            out.add(new Row(st.copyWithCount(1), g, n.get(key), Prices.typical(g)));
        });
        out.sort(java.util.Comparator.comparingDouble((Row r) -> r.typical == null ? 0 : -r.typical.each() * r.count));
        rows = out;
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        count();
        if (ApiKey.present()) {
            for (int i = 1; i <= salesPages; i++) {
                DonutApi.get().sales(i);
            }
        }
        float side = Math.min(270, w * 0.38f);
        float lw = w - side - 14;
        double total = rows.stream().filter(r -> r.typical != null).mapToDouble(r -> r.typical.each() * r.count).sum();
        if (rows.isEmpty()) {
            k.message(x, y, lw, h, Icon.BOX, "Your inventory is empty", "Items you carry are listed here with their usual price.");
        } else {
            k.beginScroll("sell.list", x, y, lw - 8, h);
            float ry = 0;
            for (int i = 0; i < rows.size(); i++, ry += 48) {
                if (!k.visible(ry, 42)) {
                    continue;
                }
                Row r = rows.get(i);
                float rw = lw - 8;
                if (k.card("sell.row." + i, 0, ry, rw, 42, 12, false)) {
                    screen.showAuctions(AuctionPage.searchFor(r.goods));
                }
                k.item(r.icon, 9, ry + 8, 26, false);
                k.itemTip(r.icon, 6, ry + 5, 32, 32);
                k.label(r.icon.getName().getString(), 46, ry + 15, 12.5f, Weight.SEMIBOLD, k.text(), rw - 170);
                k.label(r.count + (r.typical == null ? "" : " at " + Amount.money(r.typical.each())), 46, ry + 30, 11, Weight.REGULAR, k.soft(), rw - 170);
                k.right(r.typical == null ? "No sales seen" : Amount.money(r.typical.each() * r.count), rw - 12, ry + 21, r.typical == null ? 11.5f : 14, r.typical == null ? Weight.MEDIUM : Weight.BOLD,
                        r.typical == null ? k.faint() : k.text());
            }
            k.endScroll(ry - 6);
        }
        float sx = x + w - side;
        k.pane(sx, y, side, 74, 16);
        k.stat(sx + 16, y + 14, side - 32, "Your inventory, about", ApiKey.present() || total > 0 ? Amount.money(total) : "Needs your API key", k.text());
        float py = y + 86;
        ItemStack hand = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandStack();
        float ph = 232;
        k.pane(sx, py, side, ph, 16);
        k.section("Auction what you hold", sx + 16, py + 20);
        if (hand.isEmpty()) {
            R2D.icon(k.ctx, Icon.HAND, sx + side / 2f - 11, py + 80, 22, k.soft());
            k.middle("Hold an item first", sx + side / 2f, py + 122, 12.5f, Weight.MEDIUM, k.soft());
            return;
        }
        Prices.Typical t = Prices.typical(Items.goods(hand));
        k.item(hand, sx + 16, py + 38, 32, true);
        k.label(hand.getName().getString(), sx + 58, py + 47, 13, Weight.SEMIBOLD, k.text(), side - 72);
        k.label(t == null ? "No usual price known" : "Usually " + Amount.money(t.each() * hand.getCount()), sx + 58, py + 64, 11.5f, Weight.REGULAR, k.soft(), side - 72);
        price = k.field("sell.price", sx + 16, py + 88, side - 32, 34, price, "Price for the stack: 1.5m", 16, null, v -> price = v, null);
        double v = Amount.parse(price);
        boolean good = v >= 1 && v < 1e15;
        k.label(good ? "$" + Amount.full(Math.floor(v)) : "Your price, as 250k or 1.5m", sx + 18, py + 138, 11.5f, Weight.MEDIUM, good ? k.text() : k.faint());
        String line = DonutLink.fill(DonutHub.get().auctionSell.get(), good ? String.valueOf((long) Math.floor(v)) : "");
        DonutLink.Refusal no = DonutLink.refusal(line);
        boolean ok = good && (no == null || no == DonutLink.Refusal.DOUBLE);
        if (k.button("sell.list", sx + 16, py + 158, side - 32, 34, "List for sale", Icon.EXPORT, Kit.Style.ACCENT, ok, !good ? "Type a price first" : ok ? "Sends /" + line + " once" : no.text)) {
            send(line);
        }
        k.middle("The server may ask you to confirm", sx + side / 2f, py + 209, 11, Weight.REGULAR, k.faint());
    }
}
