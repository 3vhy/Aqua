package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.kit.ScreenModule;
import dev.aqua.client.module.Category;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.StringSetting;
import org.lwjgl.glfw.GLFW;

/** The Donut SMP home screen, and the settings its other modules share: the command names. */
public final class DonutHub extends ScreenModule {
    public final BoolSetting anyServer = add(new BoolSetting("any_server", "Also on other servers", false));
    public final BoolSetting comeBack = add(new BoolSetting("come_back", "Come back to the window", true));
    public final StringSetting auction = command("cmd_ah", "Auction house", "ah");
    public final StringSetting auctionSearch = command("cmd_ah_search", "Auction search", "ah %s");
    public final StringSetting auctionSell = command("cmd_ah_sell", "List an item", "ah sell %s");
    public final StringSetting order = command("cmd_order", "Orders", "order");
    public final StringSetting orderSearch = command("cmd_order_search", "Order search", "order %s");
    public final StringSetting shop = command("cmd_shop", "Shop", "shop");
    public final StringSetting sell = command("cmd_sell", "Sell", "sell");
    public final StringSetting stats = command("cmd_stats", "Player stats", "stats %s");
    public final StringSetting baltop = command("cmd_baltop", "Richest players", "baltop");
    public final StringSetting boards = command("cmd_boards", "Leaderboards", "leaderboards");

    public DonutHub() {
        super("donut_hub", "Donut SMP", "Auctions, orders, prices, stats and quick commands in one window. Prices and stats come from the server menus you open; no key needed.",
                Category.DONUT, p -> new MarketScreen("home", p), "donut", "hub", "auction", "market", "donutsmp");
        anyServer.describe("Commands and glass menus normally work only on donutsmp.net");
        defaultKey(GLFW.GLFW_KEY_I);
        comeBack.describe("After you close a server menu that you opened from Aqua's Donut SMP window");
        MenuReader.register();
    }

    private StringSetting command(String id, String name, String def) {
        StringSetting s = add(new StringSetting(id, name, def, 80));
        s.describe("Command sent for one click, without the slash" + (def.contains("%s") ? "; %s is your text" : ""));
        return s;
    }

    /** The leaderboard command, in the spelling this server offers. */
    public String boards() {
        String set = boards.get();
        for (String c : new String[]{set, "leaderboards", "leaderboard", "lb", "top"}) {
            if (DonutLink.refusal(c) != DonutLink.Refusal.UNKNOWN) {
                return c;
            }
        }
        return set;
    }

    public static DonutHub get() {
        return Aqua.modules().get(DonutHub.class);
    }
}
