package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.StringSetting;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;

import java.util.Locale;

/**
 * Presents Donut SMP's own chest menus (auctions, orders, shop) as a larger glass window with search.
 * It is the same menu: every slot is the server's, and a click on it is exactly one slot click.
 */
public final class ServerMenus extends Module {
    public final BoolSetting prices = add(new BoolSetting("prices", "Prices under items", true));
    public final BoolSetting cheap = add(new BoolSetting("cheap", "Mark prices under usual", true));
    private final StringSetting words = add(new StringSetting("words", "Menu titles", "auction, order, shop, sell, listing, bid, confirm, purchase, stats, leaderboard, baltop", 200));

    static String query = "";
    private static long queryUntil;
    /** The player asked for the original look; kept until the menus are closed. */
    static boolean original;
    private static int closedTicks;

    public ServerMenus() {
        super("server_menus", "Glass Menus", "Shows Donut SMP's auction, order and shop menus bigger, on glass, with search. One click is still exactly one click.",
                Category.DONUT, true, "auction", "shop", "order", "chest", "menu", "gui", "search");
        words.describe("Menus whose title contains one of these words get the glass look");
        hideFromModuleList();
    }

    /** Marks items with this text in the next menu the server opens. */
    static void find(String text) {
        query = text.strip();
        queryUntil = System.currentTimeMillis() + 15_000;
    }

    public boolean wants(String title) {
        String t = MoneyTracker.plain(title);
        for (String w : words.get().toLowerCase(Locale.ROOT).split(",")) {
            if (!w.isBlank() && t.contains(w.strip())) {
                return true;
            }
        }
        return false;
    }

    public static Screen swap(Screen screen) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (screen == null || screen.getClass() != GenericContainerScreen.class || Aqua.modules() == null || mc.player == null || original) {
            return screen;
        }
        try {
            ServerMenus m = Aqua.modules().get(ServerMenus.class);
            GenericContainerScreen s = (GenericContainerScreen) screen;
            if (m != null && m.isEnabled() && DonutLink.here() && m.wants(s.getTitle().getString())) {
                return new GlassMenuScreen(s.getScreenHandler(), mc.player.getInventory(), s.getTitle(), m);
            }
        } catch (RuntimeException e) {
            Problems.report("Glass Menus could not open", e);
        }
        return screen;
    }

    @Override
    public void onTick() {
        if (mc.currentScreen != null) {
            closedTicks = 0;
        } else if (++closedTicks > 20) {
            original = false;
            if (System.currentTimeMillis() > queryUntil) {
                query = "";
            }
        }
    }
}
