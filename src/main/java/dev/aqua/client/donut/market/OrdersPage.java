package dev.aqua.client.donut.market;

import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A way straight into the server's orders for one item. The API has no list of orders, so they open in the server's own menu. */
final class OrdersPage extends Page {
    private static final List<String> COMMON = List.of("bone", "gunpowder", "string", "rotten_flesh", "spider_eye", "arrow", "ender_pearl", "blaze_rod",
            "iron_ingot", "gold_ingot", "diamond", "netherite_ingot", "emerald", "redstone", "obsidian", "oak_log", "kelp", "cactus", "bamboo", "sugar_cane",
            "melon_slice", "pumpkin", "carrot", "golden_apple", "tnt", "end_crystal", "experience_bottle", "totem_of_undying", "shulker_shell", "elytra");
    private String search = "";
    private List<String> found = List.of();
    private String foundFor = "";

    OrdersPage(MarketScreen s) {
        super(s, "Orders");
    }

    @Override
    String tagline() {
        return "Pick an item: its orders open in the server's menu";
    }

    @Override
    float tools(Kit k, float right, float cy) {
        float w = Kit.buttonWidth("All orders", Icon.LIST);
        command(k, "orders.open", right - w, cy - 17, w, "All orders", Icon.LIST, Kit.Style.ACCENT, DonutHub.get().order.get());
        return right - w;
    }

    private void open(String text) {
        String t = text.strip();
        if (t.isEmpty()) {
            return;
        }
        MarketStore.recent(MarketStore.orders(), t);
        ServerMenus.find(t);
        send(DonutLink.fill(DonutHub.get().orderSearch.get(), t));
    }

    /** Item ids whose name contains the typed words. */
    private List<String> matches() {
        String q = search.strip().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return COMMON;
        }
        if (!q.equals(foundFor)) {
            foundFor = q;
            List<String> out = new ArrayList<>();
            String id = q.replace(' ', '_');
            for (var i : Registries.ITEM.getIds()) {
                if (i.getPath().contains(id)) {
                    out.add(i.getPath());
                }
            }
            out.sort(java.util.Comparator.comparingInt((String s) -> s.equals(id) ? 0 : s.startsWith(id) ? 1 : 2).thenComparing(String::length));
            found = out.subList(0, Math.min(60, out.size()));
        }
        return found;
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        // First the field: what is typed in this frame counts for the button beside it.
        search = k.field("orders.search", x, y, w - 122, 34, search, "Item people are buying", 60, Icon.SEARCH, t -> search = t, this::open);
        String line = DonutLink.fill(DonutHub.get().orderSearch.get(), search);
        DonutLink.Refusal no = DonutLink.refusal(line);
        boolean ok = !search.isBlank() && (no == null || no == DonutLink.Refusal.DOUBLE);
        if (k.button("orders.find", x + w - 112, y, 112, 34, "Find", Icon.SEARCH, Kit.Style.GLASS, ok, search.isBlank() ? "Type an item first" : ok ? "Sends /" + line + " once" : no.text)) {
            open(search);
        }
        float cy = y + 46;
        if (!MarketStore.orders().isEmpty()) {
            float cx = x;
            for (String r : List.copyOf(MarketStore.orders())) {
                float cw = Kit.chipWidth(r);
                if (cx + cw > x + w) {
                    break;
                }
                if (k.chip("orders.recent." + r, cx, cy, r, false)) {
                    open(r);
                }
                cx += cw + 6;
            }
            cy += 36;
        }
        List<String> ids = matches();
        float lh = h - (cy - y);
        if (ids.isEmpty()) {
            k.message(x, cy, w, lh, Icon.SEARCH, "No item has that name", "You can still press Find to search the server for it.");
            return;
        }
        int cols = Math.max(4, (int) (w / 122));
        float gap = 10;
        float cw = (w - 8 - gap * (cols - 1)) / cols;
        float ch = 84;
        k.beginScroll("orders.grid", x, cy, w - 8, lh);
        for (int i = 0; i < ids.size(); i++) {
            float gx = i % cols * (cw + gap);
            float gy = (i / cols) * (ch + gap);
            if (!k.visible(gy, ch)) {
                continue;
            }
            ItemStack st = Items.icon(ids.get(i));
            if (k.card("orders.item." + ids.get(i), gx, gy, cw, ch, 15, false)) {
                open(st.getName().getString());
            }
            k.item(st, gx + cw / 2f - 16, gy + 13, 32, false);
            String name = dev.aqua.client.render.font.AquaFont.ellipsize(st.getName().getString(), cw - 12, 11.5f, Weight.MEDIUM);
            k.middle(name, gx + cw / 2f, gy + 64, 11.5f, Weight.MEDIUM, k.text());
        }
        k.endScroll((ids.size() + cols - 1) / cols * (ch + gap) - gap);
    }
}
