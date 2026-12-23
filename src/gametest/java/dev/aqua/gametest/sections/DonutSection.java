package dev.aqua.gametest.sections;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.aqua.client.Aqua;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.donut.market.Amount;
import dev.aqua.client.donut.market.DonutLink;
import dev.aqua.client.donut.market.GlassMenuScreen;
import dev.aqua.client.donut.market.Market;
import dev.aqua.client.donut.market.MarketScreen;
import dev.aqua.client.donut.market.MarketStore;
import dev.aqua.client.donut.market.MoneyTracker;
import dev.aqua.client.donut.market.Prices;
import dev.aqua.client.donut.market.Seen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Donut SMP tools with the server menus, chat replies and sidebar of a stand-in server: the test world. */
@SuppressWarnings("UnstableApiUsage")
public final class DonutSection extends Section {
    private static final List<String> COMMANDS = new CopyOnWriteArrayList<>();
    private static final List<String> SLOT_CLICKS = new CopyOnWriteArrayList<>();

    @Override
    protected void run() {
        int before = problems();
        int[] size = context.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.getGuiScale().getValue()});
        try {
            context.runOnClient(mc -> {
                Seen.clear();
                MarketStore.fresh();
                Prices.clear();
            });
            commands();
            size(1600, 900, 2);
            command("time set 1000");
            amounts();
            home();
            empty();
            auction();
            watch();
            orders();
            pad();
            shopMenu();
            sell();
            players();
            boards();
            money();
            files();
            sizes();
        } finally {
            context.runOnClient(mc -> {
                mc.setScreen(null);
                Seen.clear();
                Prices.clear();
                MarketStore.fresh();
                for (String id : List.of("price_watch", "money_tracker")) {
                    Aqua.modules().byId(id).setEnabled(false, false);
                }
            });
            set("donut_hub", "any_server", "false");
            size(size[0], size[1], size[2]);
        }
        noProblemsSince(before, "Donut SMP");
    }

    // ------------------------------------------------------------------ helpers

    private void size(int w, int h, int scale) {
        context.getInput().resizeWindow(w, h);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(scale);
            mc.onResolutionChanged();
        });
        ticks(5);
    }

    private void point(String id) {
        double[] p = context.computeOnClient(mc -> Kit.center(id));
        if (p == null) {
            check(false, "'" + id + "' is on screen");
            return;
        }
        context.getInput().setCursorPos(p[0], p[1]);
        ticks(2);
    }

    private void press(String id) {
        point(id);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(3);
    }

    private void type(String id, String text) {
        press(id);
        context.getInput().typeChars(text);
        ticks(2);
    }

    private void away() {
        context.getInput().setCursorPos(3, 3);
        ticks(2);
    }

    private void open(String module) {
        context.runOnClient(mc -> {
            mc.setScreen(null);
            Aqua.modules().byId(module).setEnabled(true, false);
        });
        ticks(14);
        check(context.computeOnClient(mc -> mc.currentScreen instanceof MarketScreen && Aqua.modules().byId(module).isEnabled()), "'" + module + "' opens its window");
    }

    private void settled() {
        ticks(12);
    }

    private void waitCommand() {
        ticks(10);
        COMMANDS.clear();
    }

    private void commands() {
        sp.getServer().runOnServer(s -> {
            var d = s.getCommandManager().getDispatcher();
            for (String c : new String[]{"ah", "order", "shop", "sell", "spawn", "home", "rtp", "bal", "baltop", "stats", "leaderboards"}) {
                if (d.getRoot().getChild(c) != null) {
                    continue;
                }
                d.register(CommandManager.literal(c).executes(x -> run(x.getSource().getPlayer(), c))
                        .then(CommandManager.argument("rest", StringArgumentType.greedyString())
                                .executes(x -> run(x.getSource().getPlayer(), c + " " + StringArgumentType.getString(x, "rest")))));
            }
            for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
                s.getCommandManager().sendCommandTree(p);
            }
        });
        ticks(10);
    }

    private static int run(ServerPlayerEntity p, String line) {
        COMMANDS.add(line);
        String rest = line.contains(" ") ? line.substring(line.indexOf(' ') + 1) : "";
        if (line.startsWith("shop")) {
            menu(p, "ꜱʜᴏᴘ");
        } else if (line.startsWith("ah") && !line.startsWith("ah sell")) {
            show(p, "ᴀᴜᴄᴛɪᴏɴ (Page 1)", auctions(rest));
        } else if (line.equals("stats Steve")) {
            // This server answers in chat for one player, and with a menu for the others.
            for (String l : new String[]{"Steve's stats", "§aᴍᴏɴᴇʏ: §f$8.1M", "Shards: 95", "Kills: 512", "Deaths: 120", "Playtime: 10d 18h"}) {
                p.sendMessage(Text.literal(l));
            }
        } else if (line.startsWith("stats")) {
            show(p, "ꜱᴛᴀᴛꜱ", List.of(info(Items.EMERALD, "§aᴍᴏɴᴇʏ", "$12.45M"), info(Items.AMETHYST_SHARD, "Shards", "812"), info(Items.DIAMOND_SWORD, "Kills: 341", "Kill streak: 9"),
                    info(Items.SKELETON_SKULL, "Deaths", "120"), info(Items.CLOCK, "ᴘʟᴀʏᴛɪᴍᴇ", "§710d 18h 36m"), info(Items.ZOMBIE_HEAD, "Mobs Killed", "9,120"),
                    info(Items.IRON_PICKAXE, "Blocks Broken", "190,233"), info(Items.BRICKS, "Blocks Placed", "48,211"), info(Items.HOPPER, "Made from /sell", "$6.1M"),
                    info(Items.GOLD_INGOT, "Spent in /shop", "$2.3M")));
        } else if (line.equals("baltop")) {
            List<ItemStack> l = new java.util.ArrayList<>();
            for (int i = 0; i < 40; i++) {
                l.add(info(Items.PLAYER_HEAD, "#" + (i + 1) + " " + NAMES[i % NAMES.length] + (i < 12 ? "" : i), "ʙᴀʟᴀɴᴄᴇ: $" + String.format(java.util.Locale.ROOT, "%.2f", 9800.0 / (i + 1)) + "M"));
            }
            show(p, "Baltop", l);
        } else if (line.equals("leaderboards")) {
            List<ItemStack> l = new java.util.ArrayList<>();
            for (String b : new String[]{"Kills", "Playtime"}) {
                String[] rows = new String[10];
                for (int i = 0; i < 10; i++) {
                    rows[i] = "§e" + (i + 1) + ". §f" + NAMES[i] + " §7- §a" + (b.equals("Kills") ? String.valueOf(5000 - i * 311) : 200 - i * 7 + "d 4h");
                }
                l.add(info(Items.PAPER, b, rows));
            }
            show(p, "Leaderboards", l);
        }
        return 1;
    }

    private static final String[] NAMES = {"Alex", "Steve", "Mumbo", "Grian", "Pearl", "Etho", "Bdubs", "Impulse", "Scar", "Cleo", "Joel", "Gem"};

    private static ItemStack info(Item item, String name, String... lore) {
        ItemStack st = new ItemStack(item);
        st.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name));
        st.set(DataComponentTypes.LORE, new LoreComponent(java.util.Arrays.stream(lore).map(l -> (Text) Text.literal(l)).toList()));
        return st;
    }

    private record Fake(Item item, int count, double price) {}

    private static final Fake[] FAKES = {new Fake(Items.DIAMOND_SWORD, 1, 180), new Fake(Items.NETHERITE_INGOT, 4, 1400), new Fake(Items.ELYTRA, 1, 3900), new Fake(Items.TOTEM_OF_UNDYING, 1, 9.5),
            new Fake(Items.GOLDEN_APPLE, 64, 128), new Fake(Items.TNT, 64, 64), new Fake(Items.DIAMOND, 32, 48), new Fake(Items.SHULKER_BOX, 1, 750)};

    /** A page of auctions, some of them cheap. */
    private static List<ItemStack> auctions(String search) {
        List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; out.size() < 45 && i < 200; i++) {
            Fake f = FAKES[i % FAKES.length];
            if (!f.item.getName().getString().toLowerCase(java.util.Locale.ROOT).contains(search.toLowerCase(java.util.Locale.ROOT))) {
                continue;
            }
            ItemStack st = new ItemStack(f.item, f.count);
            double price = f.price * (i % 11 == 6 ? 0.6 : 1 + (i % 7) * 0.03);
            st.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.literal("§7ᴘʀɪᴄᴇ: §a$" + String.format(java.util.Locale.ROOT, "%.2fK", price)),
                    Text.literal("§7ꜱᴇʟʟᴇʀ: §f" + NAMES[i % NAMES.length]), Text.literal("§7ᴛɪᴍᴇ ʟᴇꜰᴛ: §f" + (i % 40 + 2) + "h 12m"), Text.literal("§eClick to buy"))));
            out.add(st);
        }
        return out;
    }

    private static void show(ServerPlayerEntity p, String title, List<ItemStack> items) {
        SimpleInventory inv = new SimpleInventory(54);
        for (int i = 0; i < Math.min(45, items.size()); i++) {
            inv.setStack(i, items.get(i));
        }
        inv.setStack(53, info(Items.ARROW, "Next page"));
        p.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, pi, pl) -> new Menu(id, pi, inv), Text.literal(title)));
    }

    private static ItemStack goods(Item item, String price) {
        ItemStack st = new ItemStack(item);
        st.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.literal("Seller: Notch"), Text.literal("ᴘʀɪᴄᴇ: $" + price))));
        return st;
    }

    private static void menu(ServerPlayerEntity p, String title) {
        SimpleInventory inv = new SimpleInventory(54);
        Item[] items = {Items.END_STONE, Items.ENDER_PEARL, Items.NETHERRACK, Items.TOTEM_OF_UNDYING, Items.COOKED_BEEF, Items.DIAMOND_SWORD, Items.ELYTRA,
                Items.SHULKER_BOX, Items.GOLDEN_APPLE, Items.TNT, Items.NETHERITE_INGOT, Items.EXPERIENCE_BOTTLE, Items.OBSIDIAN, Items.DIAMOND_CHESTPLATE};
        for (int i = 0; i < 45; i++) {
            inv.setStack(i, goods(items[i % items.length], (i + 1) * 12 + ".5K"));
        }
        ItemStack pane = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
        pane.set(DataComponentTypes.CUSTOM_NAME, Text.literal(" "));
        for (int i = 45; i < 54; i++) {
            inv.setStack(i, i == 53 ? new ItemStack(Items.ARROW) : pane.copy());
        }
        p.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, pi, pl) -> new Menu(id, pi, inv), Text.literal(title)));
    }

    /** A server menu: it writes down every click and moves nothing. */
    private static final class Menu extends GenericContainerScreenHandler {
        Menu(int id, PlayerInventory pi, SimpleInventory inv) {
            super(ScreenHandlerType.GENERIC_9X6, id, pi, inv, 6);
        }

        @Override
        public void onSlotClick(int slot, int button, SlotActionType type, PlayerEntity player) {
            if (player instanceof ServerPlayerEntity) {
                SLOT_CLICKS.add(slot + " " + button + " " + type);
                syncState();
            }
        }
    }

    // ------------------------------------------------------------------ parts

    private void amounts() {
        check(Amount.parse("1.5m") == 1_500_000 && Amount.parse("$250,000") == 250_000 && Double.isNaN(Amount.parse("abc")), "Typed prices are understood");
        check(Amount.money(1_250_000).equals("$1.25M") && Amount.money(999).equals("$999") && Amount.compact(12_345).equals("12.34K"), "Money is written short");
        check(DonutLink.isDonut("donutsmp.net") && DonutLink.isDonut("play.DonutSMP.net:25565") && !DonutLink.isDonut("donutsmp.net.evil.com") && !DonutLink.isDonut("notdonutsmp.net"),
                "Only Donut SMP's own addresses count as Donut SMP");
    }

    private void home() {
        context.runOnClient(mc -> mc.setScreen(null));
        ticks(2);
        context.getInput().pressKey(GLFW.GLFW_KEY_I);
        ticks(16);
        check(context.computeOnClient(mc -> mc.currentScreen instanceof MarketScreen m && m.place().equals("home")), "J opens the Donut SMP window");
        away();
        shot("donut_home");
        // Not on Donut SMP: nothing may be sent.
        press("side.pad");
        settled();
        int sent = context.computeOnClient(mc -> DonutLink.log().size());
        press("tiles.pad.0");
        ticks(5);
        check(context.computeOnClient(mc -> DonutLink.log().size()) == sent && COMMANDS.isEmpty(), "No command leaves on another server");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(4);
        check(context.computeOnClient(mc -> mc.currentScreen == null && !Aqua.modules().byId("donut_hub").isEnabled()), "Escape closes it and the module is off again");
        set("donut_hub", "any_server", "true");
    }

    /** Closes the server's menu; Aqua's window comes back by itself. */
    private void back(String place) {
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(24);
        String at = context.computeOnClient(mc -> mc.currentScreen instanceof MarketScreen m ? m.place() : String.valueOf(mc.currentScreen));
        check(at.equals(place), "Closing the server's menu leads back to '" + place + "': " + at);
    }

    /** Nothing has to be set up: every page says what to do instead of asking for a key. */
    private void empty() {
        open("auction_house");
        settled();
        away();
        shot("donut_auction_empty");
        press("side.players");
        settled();
        press("side.boards");
        settled();
        away();
        shot("donut_boards_empty");
        press("side.about");
        settled();
        away();
        shot("donut_about");
        String text = context.computeOnClient(mc -> {
            StringBuilder b = new StringBuilder();
            for (var m : Aqua.modules().inCategory(dev.aqua.client.module.Category.DONUT)) {
                b.append(m.description()).append(m.exportConfig());
            }
            return b.toString().toLowerCase();
        });
        check(!text.contains("your key") && !text.contains("api.donutsmp") && !text.contains("cmd_api"), "No Donut SMP module speaks of an API key");
    }

    private void auction() {
        open("auction_house");
        settled();
        waitCommand();
        press("nothing.open");
        ticks(16);
        check(COMMANDS.equals(List.of("ah")), "Open on server sends one /ah: " + COMMANDS);
        check(context.computeOnClient(mc -> mc.currentScreen instanceof GlassMenuScreen), "The auction house opens on glass");
        away();
        shot("donut_auction_menu");
        List<Market.Listing> seen = context.computeOnClient(mc -> List.copyOf(Seen.all()));
        check(seen.size() == 45, "Every auction on the page is remembered: " + seen.size());
        Market.Listing d = seen.stream().filter(l -> l.goods().id().equals("minecraft:diamond")).findFirst().orElse(null);
        check(d != null && Math.abs(d.price() - 28_800) < 1 && d.goods().count() == 32 && d.seller().equals("Bdubs") && Math.abs(d.endsAt() - d.seenAt() - 8 * 3_600_000L - 12 * 60_000L) < 1000,
                "Price, count, seller and time left are read: " + d);
        check(SLOT_CLICKS.isEmpty(), "Reading the menu clicks nothing: " + SLOT_CLICKS);
        int n = context.computeOnClient(mc -> Prices.size());
        back("auction");
        away();
        shot("donut_auction");
        type("auction.search", "diamond");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        settled();
        press("auction.sort.0");
        settled();
        waitCommand();
        press("auction.open");
        ticks(16);
        check(COMMANDS.equals(List.of("ah diamond")), "Search on server sends one /ah search: " + COMMANDS);
        back("auction");
        check(context.computeOnClient(mc -> Prices.size()) > n && context.computeOnClient(mc -> Seen.listings("diamond", Market.Sort.LOWEST)).size() > 12, "A second page adds to what is known");
        List<Market.Listing> cheap = context.computeOnClient(mc -> Seen.listings("diamond", Market.Sort.LOWEST));
        check(cheap.get(0).each() <= cheap.get(1).each() && cheap.stream().allMatch(l -> l.goods().id().contains("diamond")), "Search and Cheapest work on what was seen");
        press("auction.row.3");
        settled();
        double[] row = context.computeOnClient(mc -> Kit.center("auction.watch"));
        context.getInput().setCursorPos(row[0], row[1] - context.computeOnClient(mc -> mc.getWindow().getHeight()) * 0.25);
        ticks(4);
        shot("donut_auction_detail");
        press("auction.watch");
        check(context.computeOnClient(mc -> MarketStore.watches().size() == 1 && Aqua.modules().byId("price_watch").isEnabled()), "Watch adds the item and starts watching");
        waitCommand();
        press("auction.server");
        ticks(12);
        check(COMMANDS.size() == 1 && COMMANDS.get(0).startsWith("ah "), "Find on server sends one /ah search: " + COMMANDS);
        back("auction");
    }

    private void watch() {
        context.runOnClient(mc -> mc.setScreen(null));
        ticks(3);
        context.runOnClient(mc -> {
            MarketStore.watches().clear();
            Aqua.modules().byId("price_watch").setEnabled(false, false);
            Seen.clear();
        });
        open("donut_hub");
        press("side.watch");
        settled();
        type("watch.search", "diamond");
        type("watch.price", "1k");
        press("watch.add");
        settled();
        int sent = context.computeOnClient(mc -> DonutLink.log().size());
        ticks(40);
        check(context.computeOnClient(mc -> DonutLink.log().size()) == sent, "Price Watch sends no command by itself");
        waitCommand();
        press("watch.server.0");
        ticks(16);
        check(COMMANDS.equals(List.of("ah diamond")), "Check now sends one /ah search: " + COMMANDS);
        shot("donut_watch_told");
        back("watch");
        away();
        shot("donut_watch");
        check(context.computeOnClient(mc -> MarketStore.watches().get(0).lowest > 0 && MarketStore.watches().get(0).hits > 0), "Price Watch sees the cheap diamond on the page you opened");
        context.runOnClient(mc -> Aqua.modules().byId("price_watch").setEnabled(false, false));
    }

    private void orders() {
        open("donut_orders");
        away();
        shot("donut_orders");
        type("orders.search", "blaze rod");
        waitCommand();
        press("orders.item.blaze_rod");
        ticks(10);
        check(COMMANDS.equals(List.of("order Blaze Rod")), "Clicking an item sends one /order: " + COMMANDS);
        check(context.computeOnClient(mc -> mc.currentScreen == null), "The window makes room for the server's menu");
    }

    private void pad() {
        open("quick_commands");
        away();
        shot("donut_pad");
        waitCommand();
        press("tiles.pad.4");
        ticks(10);
        check(COMMANDS.equals(List.of("spawn")), "One click on a tile sends its command once: " + COMMANDS);
        open("quick_commands");
        waitCommand();
        context.getInput().pressKey(GLFW.GLFW_KEY_6);
        ticks(10);
        check(COMMANDS.equals(List.of("home")), "Key 6 sends the sixth tile's command once: " + COMMANDS);
        open("quick_commands");
        waitCommand();
        press("tiles.pad.9");
        ticks(6);
        check(COMMANDS.isEmpty(), "A command the server does not have is not sent");
        press("tiles.edit");
        settled();
        press("tiles.pad.9");
        settled();
        press("tiles.command");
        context.getInput().holdKeyFor(GLFW.GLFW_KEY_BACKSPACE, 1);
        for (int i = 0; i < 4; i++) {
            context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
        }
        context.getInput().typeChars("bal Alex");
        ticks(3);
        shot("donut_pad_edit");
        press("tiles.edit");
        ticks(4);
        waitCommand();
        press("tiles.pad.9");
        ticks(10);
        check(COMMANDS.equals(List.of("bal Alex")), "An edited tile sends its new command: " + COMMANDS);
    }

    private void shopMenu() {
        SLOT_CLICKS.clear();
        open("donut_shop");
        away();
        shot("donut_shop");
        waitCommand();
        press("tiles.shop.0");
        ticks(16);
        check(COMMANDS.equals(List.of("shop")), "A shop tile sends /shop once: " + COMMANDS);
        check(context.computeOnClient(mc -> mc.currentScreen instanceof GlassMenuScreen), "The server's shop opens on glass");
        double[] p = slot(1);
        context.getInput().setCursorPos(p[0], p[1]);
        ticks(4);
        shot("donut_menu");
        check(SLOT_CLICKS.isEmpty(), "Looking at the menu clicks nothing");
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(6);
        check(SLOT_CLICKS.equals(List.of("1 0 PICKUP")), "One click is one slot click: " + SLOT_CLICKS);
        context.getInput().holdKey(GLFW.GLFW_KEY_LEFT_SHIFT);
        double[] q = slot(20);
        context.getInput().setCursorPos(q[0], q[1]);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(4);
        context.getInput().releaseKey(GLFW.GLFW_KEY_LEFT_SHIFT);
        check(SLOT_CLICKS.size() == 2 && SLOT_CLICKS.get(1).equals("20 0 QUICK_MOVE"), "Shift-click stays one shift-click: " + SLOT_CLICKS);
        context.getInput().setCursorPos(5, 5);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(3);
        check(SLOT_CLICKS.size() == 2, "A click beside the menu does nothing");
        press("menu.original");
        ticks(4);
        check(context.computeOnClient(mc -> mc.currentScreen != null && mc.currentScreen.getClass() == GenericContainerScreen.class), "Original look shows the usual menu");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(30);
        sp.getServer().runOnServer(s -> menu(s.getPlayerManager().getPlayerList().get(0), "Storage"));
        ticks(8);
        check(context.computeOnClient(mc -> mc.currentScreen.getClass() == GenericContainerScreen.class), "An ordinary chest keeps its own look");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        set("donut_hub", "any_server", "false");
        ticks(4);
        sp.getServer().runOnServer(s -> menu(s.getPlayerManager().getPlayerList().get(0), "Auction House"));
        ticks(8);
        check(context.computeOnClient(mc -> mc.currentScreen.getClass() == GenericContainerScreen.class), "Elsewhere even an auction menu keeps its own look");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        set("donut_hub", "any_server", "true");
        ticks(3);
    }

    private double[] slot(int id) {
        return context.computeOnClient(mc -> ((GlassMenuScreen) mc.currentScreen).slotCenter(id));
    }

    private void sell() {
        command("give @a diamond 32");
        command("give @a golden_apple 5");
        command("give @a tnt 64");
        ticks(5);
        open("donut_sell");
        settled();
        waitCommand();
        type("sell.price", "1.5m");
        away();
        shot("donut_sell");
        press("sell.list");
        ticks(8);
        check(COMMANDS.equals(List.of("ah sell 1500000")), "Listing sends one /ah sell with the whole number: " + COMMANDS);
    }

    private void players() {
        open("player_stats");
        waitCommand();
        type("players.search", "Alex");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        ticks(16);
        check(COMMANDS.equals(List.of("stats Alex")), "Looking someone up sends one /stats: " + COMMANDS);
        shot("donut_stats_menu");
        back("players");
        Seen.Player a = context.computeOnClient(mc -> Seen.player("Alex"));
        check(a != null && a.get("money") == 12_450_000 && a.get("kills") == 341 && a.get("deaths") == 120 && a.get("shards") == 812 && a.get("mobs_killed") == 9120
                && a.get("broken_blocks") == 190_233 && a.get("placed_blocks") == 48_211 && a.get("money_made_from_sell") == 6_100_000 && a.get("money_spent_on_shop") == 2_300_000
                && a.get("playtime") == (10 * 24 + 18) * 3_600_000.0 + 36 * 60_000.0, "All ten numbers are read from the server's menu: " + a);
        away();
        shot("donut_player");
        waitCommand();
        type("players.compare", "Steve");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        ticks(45);
        check(COMMANDS.equals(List.of("stats Steve")), "Comparing sends one /stats: " + COMMANDS);
        Seen.Player b = context.computeOnClient(mc -> Seen.player("Steve"));
        check(b != null && b.get("money") == 8_100_000 && b.get("kills") == 512 && b.get("playtime") == 258 * 3_600_000.0, "A reply in chat is read too: " + b);
        check(context.computeOnClient(mc -> mc.currentScreen instanceof MarketScreen m && m.place().equals("players")), "After a reply in chat the page is back");
        shot("donut_compare");
    }

    private void boards() {
        open("baltop");
        settled();
        waitCommand();
        press("nothing.open");
        ticks(16);
        check(COMMANDS.equals(List.of("baltop")), "Baltop sends one /baltop: " + COMMANDS);
        back("baltop");
        Seen.Ranking r = context.computeOnClient(mc -> Seen.board(Market.Board.MONEY));
        check(r != null && r.rows().size() == 40 && r.rows().get(1).name().equals("Alex") && r.rows().get(1).value() == 9.8e9 && r.rows().get(2).name().equals("Steve"), "The richest players are read: " + (r == null ? null : r.rows().size()));
        away();
        shot("donut_baltop");
        press("side.boards");
        settled();
        press("boards.kills");
        settled();
        waitCommand();
        press("nothing.open");
        ticks(16);
        check(COMMANDS.equals(List.of("leaderboards")), "A leaderboard sends one /leaderboards: " + COMMANDS);
        back("boards");
        Seen.Ranking k = context.computeOnClient(mc -> Seen.board(Market.Board.KILLS));
        Seen.Ranking t = context.computeOnClient(mc -> Seen.board(Market.Board.PLAYTIME));
        check(k != null && k.rows().size() == 10 && k.rows().get(3).name().equals("Mumbo") && k.rows().get(3).value() == 4378, "The kills list is read: " + k);
        check(t != null && t.rows().get(1).value() == (200 * 24 + 4) * 3_600_000.0, "Playtime is read as time: " + t);
        away();
        shot("donut_boards");
        press("boards.row.5");
        settled();
        check(context.computeOnClient(mc -> ((MarketScreen) mc.currentScreen).place().equals("players")), "A name on a leaderboard opens that player");
    }

    private void money() {
        context.runOnClient(mc -> mc.setScreen(null));
        command("scoreboard objectives add side dummy \"DonutSMP\"");
        command("scoreboard objectives setdisplay sidebar side");
        command("scoreboard players set line side 5");
        command("scoreboard players display name line side \"$ ᴍᴏɴᴇʏ 1.20M\"");
        enable("money_tracker", true);
        ticks(25);
        double a = context.computeOnClient(mc -> Aqua.modules().get(MoneyTracker.class).now());
        check(a == 1_200_000, "The balance is read from the sidebar: " + a);
        String[] next = {"1.24M", "1.19M", "1.31M", "1.42M"};
        for (String s : next) {
            command("scoreboard players display name line side \"$ ᴍᴏɴᴇʏ " + s + "\"");
            ticks(12);
        }
        double by = context.computeOnClient(mc -> Aqua.modules().get(MoneyTracker.class).profit());
        check(Math.abs(by - 220_000) < 1, "The session's profit follows: " + by);
        ticks(40);
        String me = context.computeOnClient(mc -> mc.getSession().getUsername());
        check(context.computeOnClient(mc -> Seen.player(me) != null && Seen.player(me).get("money") == 1_420_000), "Your own numbers come from the sidebar");
        shot("donut_money_hud");
        open("donut_hub");
        press("side.money");
        settled();
        away();
        shot("donut_money");
        context.runOnClient(mc -> mc.setScreen(null));
        command("scoreboard objectives remove side");
    }

    /** What was seen is still there after a restart, and "come back" can be switched off. */
    private void files() {
        int n = context.computeOnClient(mc -> Seen.all().size());
        context.runOnClient(mc -> Seen.save());
        ticks(20);
        boolean same = context.computeOnClient(mc -> {
            Seen.reload();
            return Seen.all().size() == n && Seen.player("Alex") != null && Seen.board(Market.Board.KILLS) != null && Seen.board(Market.Board.KILLS).rows().get(3).name().equals("Mumbo");
        });
        check(n > 0 && same, "What was seen is kept in a file: " + n);
        set("donut_hub", "come_back", "false");
        open("auction_house");
        settled();
        press("auction.open");
        ticks(16);
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(24);
        check(context.computeOnClient(mc -> mc.currentScreen == null), "Coming back can be switched off");
        set("donut_hub", "come_back", "true");
    }

    private void sizes() {
        int[][] all = {{854, 480, 1}, {854, 480, 2}, {1920, 1080, 4}, {1280, 720, 3}};
        for (int[] s : all) {
            size(s[0], s[1], s[2]);
            open("quick_commands");
            away();
            boolean fits = context.computeOnClient(mc -> {
                double[] c = Kit.center("side.about");
                double[] d = Kit.center("window.close");
                return c != null && d != null && c[1] < mc.getWindow().getHeight() && d[0] > 0 && d[1] > 0;
            });
            check(fits, "The window fits at " + s[0] + "x" + s[1] + ", interface scale " + s[2]);
            if (s[0] == 854 && s[2] == 2) {
                shot("donut_small");
            }
        }
        context.runOnClient(mc -> mc.setScreen(null));
        size(1600, 900, 2);
    }
}
