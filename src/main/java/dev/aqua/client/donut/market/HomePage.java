package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.menu.Catalog;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.donut.kit.ScreenModule;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;

import java.util.List;
import java.util.Set;

/** The front page: a big way into each place, your money, and switches for the Donut modules that run in the game. */
final class HomePage extends Page {
    private record Go(String place, String title, String line, String item) {}

    private static final List<Go> GO = List.of(
            new Go("auction", "Auction House", "Search, prices, history", "minecraft:gold_ingot"),
            new Go("orders", "Orders", "Find who is buying", "minecraft:writable_book"),
            new Go("shop", "Shop", "Straight to a category", "minecraft:emerald"),
            new Go("sell", "Sell", "What your items are worth", "minecraft:hopper"),
            new Go("players", "Player Stats", "Look anyone up", "minecraft:player_head"),
            new Go("boards", "Leaderboards", "The top of everything", "minecraft:nether_star"),
            new Go("pad", "Quick Commands", "One click, one command", "minecraft:command_block"),
            new Go("watch", "Watch List", "Told when it is cheap", "minecraft:bell"));

    HomePage(MarketScreen s) {
        super(s, "Donut SMP");
    }

    @Override
    String tagline() {
        return DonutLink.here() ? "Everything here sends one command for one click" : "Browse prices anywhere; commands work once you are on Donut SMP";
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        k.beginScroll("home", x, y, w, h);
        // The clip must not cut the cards' right edge.
        w -= 2;
        int cols = w > 700 ? 4 : 3;
        float cw = (w - (cols - 1) * 12) / cols;
        float ch = 118;
        float cy = 0;
        for (int i = 0; i < GO.size(); i++) {
            Go g = GO.get(i);
            float cx = i % cols * (cw + 12);
            cy = (i / cols) * (ch + 12f);
            if (k.card("home." + g.place(), cx, cy, cw, ch, 18, false)) {
                screen.show(g.place());
            }
            k.item(Items.icon(g.item()), cx + 14, cy + 14, 34, false);
            k.label(g.title(), cx + 15, cy + 73, 14, Weight.SEMIBOLD, k.text(), cw - 26);
            k.label(g.line(), cx + 15, cy + 93, 11.5f, Weight.REGULAR, k.soft(), cw - 26);
        }
        cy += ch + 12;
        MoneyTracker t = Aqua.modules().get(MoneyTracker.class);
        if (t.isEnabled() && t.known()) {
            if (k.card("home.money", 0, cy, w - 4, 64, 18, false)) {
                screen.show("money");
            }
            k.stat(18, cy + 11, 150, "Money", Amount.money(t.now()), k.text());
            k.stat(190, cy + 11, 150, "This session", t.profit() == 0 ? "No change" : Amount.signed(t.profit()), k.fade(MoneyTracker.tone(t.profit())));
            R2D.icon(k.ctx, Icon.CHEVRON_RIGHT, w - 34, cy + 25, 14, k.soft());
            cy += 76;
        }
        k.section("While you play", 2, cy + 10);
        cy += 26;
        Set<String> pages = Set.of("donut_hub", "money_tracker");
        int n = 0;
        int mc2 = w > 560 ? 2 : 1;
        float mw = (w - (mc2 - 1) * 12) / mc2;
        java.util.List<Module> tools = new java.util.ArrayList<>(Aqua.modules().inCategory(Category.DONUT));
        tools.add(0, Aqua.modules().byId("region_map"));
        for (Module m : tools) {
            if (m instanceof ScreenModule || pages.contains(m.id()) && !m.id().equals("money_tracker")) {
                continue;
            }
            float mx = n % mc2 * (mw + 12);
            float my = cy + (n / mc2) * 62f;
            k.pane(mx, my, mw, 54, 15);
            R2D.icon(k.ctx, Catalog.icon(m), mx + 16, my + 18, 18, k.text());
            k.label(m.name(), mx + 46, my + 19, 13, Weight.SEMIBOLD, k.text(), mw - 110);
            k.label(Catalog.line(m), mx + 46, my + 36, 11, Weight.REGULAR, k.soft(), mw - 110);
            boolean on = k.toggle("home.on." + m.id(), mx + mw - 54, my + 15, m.isEnabled());
            if (on != m.isEnabled()) {
                m.setEnabled(on, false);
            }
            n++;
        }
        cy += (n + mc2 - 1) / mc2 * 62f;
        k.endScroll(cy);
    }
}
