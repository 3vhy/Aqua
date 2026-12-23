package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;

import java.util.List;

/** Items to be told about when someone lists one for less than your price. */
final class WatchPage extends Page {
    private String search = "";
    private String price = "";

    WatchPage(MarketScreen s) {
        super(s, "Watch List");
    }

    static void add(String search, String icon, double under) {
        List<MarketStore.Watch> l = MarketStore.watches();
        if (l.size() >= 20) {
            Aqua.notifications().warn("Watch List", "20 items is the most it can watch");
            return;
        }
        l.removeIf(w -> w.search.equalsIgnoreCase(search));
        MarketStore.Watch w = new MarketStore.Watch();
        w.search = search;
        w.icon = icon;
        w.under = under;
        l.add(0, w);
        MarketStore.save();
        Aqua.modules().byId("price_watch").setEnabled(true, false);
        Aqua.modules().get(PriceWatch.class).seen();
        Aqua.notifications().success("Watching " + search, "You are told when you come across one under " + Amount.money(under));
    }

    @Override
    boolean returns() {
        return true;
    }

    @Override
    String tagline() {
        return "Checks every auction page you open; nothing is ever bought for you";
    }

    @Override
    float tools(Kit k, float right, float cy) {
        Module m = Aqua.modules().byId("price_watch");
        boolean on = k.toggle("watch.enabled", right - 40, cy - 12, m.isEnabled());
        if (on != m.isEnabled()) {
            m.setEnabled(on, false);
        }
        String s = on ? "Watching" : "Paused";
        float w = Kit.width(s, 12.5f, Weight.MEDIUM);
        k.label(s, right - 50 - w, cy, 12.5f, Weight.MEDIUM, k.text());
        return right - 60 - w;
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        search = k.field("watch.search", x, y, w - 270, 34, search, "Item, such as netherite ingot", 60, Icon.SEARCH, t -> search = t, null);
        price = k.field("watch.price", x + w - 260, y, 150, 34, price, "Under, each: 250k", 14, null, t -> price = t, null);
        double limit = Amount.parse(price);
        boolean ok = !search.isBlank() && limit > 0;
        if (k.button("watch.add", x + w - 100, y, 100, 34, "Add", Icon.PLUS, Kit.Style.ACCENT, ok, ok ? null : "Type an item and a price")) {
            String id = search.strip().toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
            add(search.strip(), Items.icon(id).isOf(net.minecraft.item.Items.PAPER) ? "minecraft:paper" : "minecraft:" + id, limit);
            search = price = "";
        }
        List<MarketStore.Watch> l = MarketStore.watches();
        float ly = y + 48;
        float lh = h - 48;
        if (l.isEmpty()) {
            k.message(x, ly, w, lh, Icon.BELL, "Nothing watched yet", "Add an item and the price you would pay for one.");
            return;
        }
        k.beginScroll("watch.list", x, ly, w - 8, lh);
        float ry = 0;
        MarketStore.Watch gone = null;
        for (int i = 0; i < l.size(); i++, ry += 62) {
            MarketStore.Watch it = l.get(i);
            float rw = w - 8;
            k.pane(0, ry, rw, 56, 14);
            k.item(Items.icon(it.icon), 14, ry + 12, 32, false);
            k.label(it.search, 60, ry + 21, 13.5f, Weight.SEMIBOLD, k.text(), rw - 60 - 370);
            k.label("Under " + Amount.money(it.under) + " each", 60, ry + 38, 11.5f, Weight.MEDIUM, k.soft(), rw - 60 - 370);
            String state = it.checked == 0 ? "Not seen yet" : it.lowest <= 0 ? "None now" : "Cheapest " + Amount.money(it.lowest);
            k.right(state, rw - 218, ry + 21, 12.5f, Weight.SEMIBOLD, it.lowest > 0 && it.lowest <= it.under ? k.fade(Kit.GOOD) : k.text());
            if (it.checked != 0) {
                k.right(Amount.ago(System.currentTimeMillis() - it.checked), rw - 218, ry + 38, 11, Weight.MEDIUM, k.faint());
            }
            if (k.round("watch.show." + i, rw - 164, ry + 12, 32, Icon.LIST, "Auctions seen")) {
                screen.showAuctions(it.search);
            }
            String line = DonutLink.fill(DonutHub.get().auctionSearch.get(), it.search);
            DonutLink.Refusal no = DonutLink.refusal(line);
            if (k.round("watch.server." + i, rw - 204, ry + 12, 32, Icon.SERVER, no == null || no.text.isEmpty() ? "Check now: sends /" + line + " once" : no.text)) {
                send(line);
            }
            boolean on = k.toggle("watch.on." + i, rw - 116, ry + 16, it.on);
            if (on != it.on) {
                it.on = on;
                MarketStore.save();
            }
            if (k.round("watch.remove." + i, rw - 48, ry + 12, 32, Icon.TRASH, "Remove")) {
                gone = it;
            }
        }
        k.endScroll(ry);
        if (gone != null) {
            l.remove(gone);
            MarketStore.save();
        }
    }
}
