package dev.aqua.client.registry;

import dev.aqua.client.donut.kit.ScreenModule;
import dev.aqua.client.donut.market.DonutHub;
import dev.aqua.client.donut.market.MarketScreen;
import dev.aqua.client.donut.market.MoneyTracker;
import dev.aqua.client.donut.market.PriceWatch;
import dev.aqua.client.donut.market.ServerMenus;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;

import java.util.List;

/** Modules for Donut SMP tools. */
public final class DonutModules {
    private DonutModules() {}

    public static void add(List<Module> m) {
        m.add(new DonutHub());
        m.add(page("auction_house", "Auction House", "The auctions you have looked at on Donut SMP, searchable, with usual prices and a price history. No key needed.", "auction",
                "ah", "auction", "price", "buy", "listing"));
        m.add(page("donut_orders", "Orders", "Pick an item and open its orders in the server's menu: one click, one command.", "orders", "order", "buyers"));
        m.add(page("donut_shop", "Shop", "Straight to the shop category you want: one click, one command.", "shop", "shop", "buy"));
        m.add(page("donut_sell", "Sell", "What your inventory usually sells for, and a quick way to auction what you hold.", "sell", "sell", "worth", "value"));
        m.add(page("player_stats", "Player Stats", "Look up any player's money, kills, playtime and more, or compare two. Reads the server's /stats; no key needed.", "players", "stats", "lookup", "compare"));
        m.add(page("leaderboards", "Leaderboards", "Donut SMP's leaderboards, kept from the server's own menus. No key needed.", "boards", "top", "leaderboard"));
        m.add(page("baltop", "Baltop", "The richest players on Donut SMP, from the server's /baltop. No key needed.", "baltop", "rich", "balance", "money"));
        m.add(page("quick_commands", "Quick Commands", "Your own pad of commands: one click sends one command.", "pad", "command", "macro", "pad"));
        m.add(new MoneyTracker());
        m.add(new PriceWatch());
        m.add(new ServerMenus());
        m.add(new dev.aqua.client.donut.money.PaymentsModule());
        m.add(new dev.aqua.client.donut.money.PayModule());
        m.add(new dev.aqua.client.donut.money.PayEffects());
        m.add(new dev.aqua.client.donut.money.AuctionHost());
        m.add(new dev.aqua.client.donut.money.AuctionHud());
        m.add(new dev.aqua.client.donut.money.GamblingTable());
        m.add(new dev.aqua.client.donut.money.GamblingProfit());
    }

    private static Module page(String id, String name, String line, String place, String... keywords) {
        return new ScreenModule(id, name, line, Category.DONUT, p -> new MarketScreen(place, p), keywords);
    }
}
