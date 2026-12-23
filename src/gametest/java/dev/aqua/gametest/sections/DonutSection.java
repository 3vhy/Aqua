package dev.aqua.gametest.sections;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.aqua.client.Aqua;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.donut.market.Amount;
import dev.aqua.client.donut.market.ApiKey;
import dev.aqua.client.donut.market.DonutApi;
import dev.aqua.client.donut.market.DonutLink;
import dev.aqua.client.donut.market.GlassMenuScreen;
import dev.aqua.client.donut.market.MarketScreen;
import dev.aqua.client.donut.market.MarketStore;
import dev.aqua.client.donut.market.MoneyTracker;
import dev.aqua.client.donut.market.Prices;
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

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/** Donut SMP tools against a stand-in API on this computer and server menus of the test world. */
@SuppressWarnings("UnstableApiUsage")
public final class DonutSection extends Section {
    private static final String KEY = "test0123456789abcdefKEYzz9k";
    private static final List<String> COMMANDS = new CopyOnWriteArrayList<>();
    private static final List<String> SLOT_CLICKS = new CopyOnWriteArrayList<>();
    private static final List<String> REQUESTS = new CopyOnWriteArrayList<>();
    private static volatile String mood = "ok";

    @Override
    protected void run() {
        int before = problems();
        HttpServer api = null;
        int[] size = context.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.getGuiScale().getValue()});
        try {
            api = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            api.createContext("/", DonutSection::answer);
            api.start();
            int port = api.getAddress().getPort();
            context.runOnClient(mc -> {
                DonutApi.useLocal("http://127.0.0.1:" + port);
                ApiKey.remove();
                MarketStore.fresh();
                Prices.clear();
            });
            commands();
            size(1600, 900, 2);
            command("time set 1000");
            amounts();
            home();
            connect();
            auction();
            watch();
            orders();
            pad();
            shopMenu();
            sell();
            players();
            boards();
            money();
            limits();
            sizes();
        } catch (IOException e) {
            check(false, "The stand-in API starts: " + e);
        } finally {
            context.runOnClient(mc -> {
                mc.setScreen(null);
                DonutApi.useLocal(null);
                ApiKey.remove();
                Prices.clear();
                MarketStore.fresh();
                for (String id : List.of("price_watch", "money_tracker")) {
                    Aqua.modules().byId(id).setEnabled(false, false);
                }
            });
            set("donut_hub", "any_server", "false");
            size(size[0], size[1], size[2]);
            if (api != null) {
                api.stop(0);
            }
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
            for (String c : new String[]{"ah", "order", "shop", "sell", "spawn", "home", "rtp", "bal", "baltop", "stats", "api"}) {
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
        if (line.equals("api")) {
            p.sendMessage(Text.literal("Your API key: " + KEY));
        } else if (line.startsWith("shop") || line.startsWith("ah") && !line.startsWith("ah sell")) {
            menu(p, line.startsWith("shop") ? "ꜱʜᴏᴘ" : "Auction House");
        }
        return 1;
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

    // ------------------------------------------------------------------ the stand-in API

    private static final String[] NAMES = {"Alex", "Steve", "Mumbo", "Grian", "Pearl", "Etho", "Bdubs", "Impulse", "Scar", "Cleo", "Joel", "Gem"};

    private static void answer(HttpExchange x) throws IOException {
        String path = x.getRequestURI().getPath();
        String body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        REQUESTS.add(path + " " + body);
        int code = 200;
        String out;
        String auth = x.getRequestHeaders().getFirst("Authorization");
        if (!("Bearer " + KEY).equals(auth)) {
            code = 401;
            out = "{\"status\":401,\"reason\":\"Unauthorized\",\"message\":\"Please generate an API Key in game with /api\"}";
        } else if (mood.equals("busy")) {
            code = 429;
            x.getResponseHeaders().add("Retry-After", "20");
            out = "{}";
        } else if (mood.equals("broken")) {
            out = "not json";
        } else if (path.startsWith("/v1/auction/list/")) {
            out = auctions(body);
        } else if (path.startsWith("/v1/auction/transactions/")) {
            out = sales(Integer.parseInt(path.substring(path.lastIndexOf('/') + 1)));
        } else if (path.startsWith("/v1/leaderboards/")) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 40; i++) {
                b.append(i > 0 ? "," : "").append("{\"username\":\"").append(NAMES[i % NAMES.length]).append(i < 12 ? "" : i).append("\",\"uuid\":\"\",\"value\":\"")
                        .append(9_800_000_000L / (i + 1)).append("\"}");
            }
            out = "{\"status\":200,\"result\":[" + b + "]}";
        } else if (path.startsWith("/v1/stats/") && !path.endsWith("Nobody")) {
            boolean a = path.endsWith("Alex");
            out = "{\"status\":200,\"result\":{\"money\":\"" + (a ? 12_450_000 : 8_100_000) + "\",\"shards\":\"812\",\"kills\":\"" + (a ? 341 : 512)
                    + "\",\"deaths\":\"120\",\"playtime\":\"931000000\",\"placed_blocks\":\"48211\",\"broken_blocks\":\"190233\",\"mobs_killed\":\"9120\",\"money_spent_on_shop\":\"2300000\",\"money_made_from_sell\":\"6100000\"}}";
        } else if (path.startsWith("/v1/lookup/") && !path.endsWith("Nobody")) {
            out = "{\"status\":200,\"result\":{\"location\":\"Overworld\",\"rank\":\"Media\",\"username\":\"" + path.substring(path.lastIndexOf('/') + 1) + "\"}}";
        } else {
            code = 500;
            out = "{\"status\":500,\"message\":\"Could not handle your request. This may be because the specified user/page/item does not exist.\"}";
        }
        byte[] b = out.getBytes(StandardCharsets.UTF_8);
        x.sendResponseHeaders(code, b.length);
        x.getResponseBody().write(b);
        x.close();
    }

    private record Fake(String id, String name, int count, long price, String ench) {}

    private static final Fake[] FAKES = {
            new Fake("diamond_sword", "", 1, 180_000, "\"minecraft:sharpness\":5,\"minecraft:unbreaking\":3,\"minecraft:looting\":3"),
            new Fake("netherite_ingot", "", 4, 1_400_000, ""), new Fake("elytra", "", 1, 3_900_000, "\"minecraft:mending\":1,\"minecraft:unbreaking\":3"),
            new Fake("totem_of_undying", "", 1, 9_500, ""), new Fake("golden_apple", "", 64, 128_000, ""),
            new Fake("diamond_chestplate", "Wall of Alex", 1, 260_000, "\"minecraft:protection\":4,\"minecraft:mending\":1"),
            new Fake("shulker_box", "", 1, 750_000, ""), new Fake("enchanted_book", "", 1, 95_000, "\"minecraft:mending\":1"),
            new Fake("tnt", "", 64, 64_000, ""), new Fake("diamond_pickaxe", "", 1, 210_000, "\"minecraft:efficiency\":5,\"minecraft:silk_touch\":1"),
            new Fake("diamond", "", 32, 48_000, ""), new Fake("made_up_item", "Odd Thing", 1, 5, "")};

    private static String item(Fake f) {
        return "{\"id\":\"minecraft:" + f.id + "\",\"count\":" + f.count + ",\"display_name\":\"" + f.name + "\",\"lore\":[],\"enchants\":{\"enchantments\":{\"levels\":{"
                + f.ench + "}},\"trim\":{\"material\":\"\",\"pattern\":\"\"}}" + (f.id.equals("shulker_box") ? ",\"contents\":[{\"id\":\"minecraft:diamond\",\"count\":64,\"display_name\":\"\"}]" : "") + "}";
    }

    private static String auctions(String body) {
        StringBuilder b = new StringBuilder();
        String search = body.contains("\"search\":\"") ? body.replaceAll(".*\"search\":\"([^\"]*)\".*", "$1").toLowerCase().replace(' ', '_') : "";
        int n = 0;
        for (int i = 0; i < 36; i++) {
            Fake f = FAKES[i % FAKES.length];
            if (!f.id.contains(search)) {
                continue;
            }
            long price = f.id.equals("diamond") && i < 12 ? 30_000 : f.price + f.price / 40 * (i / FAKES.length);
            b.append(n++ > 0 ? "," : "").append("{\"item\":").append(item(f)).append(",\"price\":").append(price).append(",\"seller\":{\"name\":\"").append(NAMES[i % NAMES.length])
                    .append("\",\"uuid\":\"\"},\"time_left\":").append(3_600_000L * (i + 2)).append("}");
        }
        return "{\"status\":200,\"result\":[" + b + "]}";
    }

    private static String sales(int page) {
        StringBuilder b = new StringBuilder();
        long now = System.currentTimeMillis();
        for (int i = 0; i < 100; i++) {
            Fake f = FAKES[i % FAKES.length];
            int k = (page - 1) * 100 + i;
            double wave = 1 + 0.12 * Math.sin(k / 17.0) + 0.05 * Math.cos(k * 1.7);
            b.append(i > 0 ? "," : "").append("{\"item\":").append(item(f)).append(",\"price\":").append((long) (f.price * wave)).append(",\"seller\":{\"name\":\"Alex\",\"uuid\":\"\"},\"unixMillisDateSold\":")
                    .append(now - k * 61_000L).append("}");
        }
        return "{\"status\":200,\"result\":[" + b + "]}";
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

    private void connect() {
        open("auction_house");
        check(REQUESTS.isEmpty(), "Without a key nothing is requested");
        press("problem.fix");
        settled();
        check(context.computeOnClient(mc -> ((MarketScreen) mc.currentScreen).place().equals("connect")), "The missing key leads to Connect");
        type("connect.key", "short");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        ticks(3);
        check(!context.computeOnClient(mc -> ApiKey.present()), "Something that is no key is refused");
        COMMANDS.clear();
        press("connect.get");
        ticks(12);
        check(COMMANDS.equals(List.of("api")), "Get key sends /api once: " + COMMANDS);
        check(!context.computeOnClient(mc -> ApiKey.present()), "A key in chat is only offered, never used by itself");
        away();
        shot("donut_connect");
        press("connect.use");
        ticks(12);
        check(context.computeOnClient(mc -> ApiKey.present()), "Use this key saves it");
        String masked = context.computeOnClient(mc -> ApiKey.masked());
        check(!masked.contains(KEY.substring(0, 12)) && masked.endsWith(KEY.substring(KEY.length() - 4)), "The key is masked");
        boolean leaked = context.computeOnClient(mc -> {
            for (var m : Aqua.modules().all()) {
                if (m.exportConfig().contains(KEY)) {
                    return true;
                }
            }
            return false;
        });
        check(!leaked, "The key is in no module's exported config");
        boolean[] alone = context.computeOnClient(mc -> {
            try (var f = Files.walk(Aqua.config().dir())) {
                int n = 0;
                for (var p : f.filter(Files::isRegularFile).filter(q -> q.toString().endsWith(".json") || q.toString().endsWith(".txt")).toList()) {
                    n += Files.readString(p).contains(KEY) && !p.equals(ApiKey.file()) ? 1 : 0;
                }
                return new boolean[]{n == 0, Files.exists(ApiKey.file())};
            } catch (IOException e) {
                return new boolean[]{false, false};
            }
        });
        check(alone[0] && alone[1], "The key is only in its own file");
    }

    private void auction() {
        open("auction_house");
        settled();
        away();
        shot("donut_auction");
        check(REQUESTS.stream().anyMatch(r -> r.startsWith("/v1/auction/list/1") && r.contains("recently_listed")), "The auction list is asked for with its order");
        int n = REQUESTS.size();
        ticks(20);
        check(REQUESTS.size() == n, "The same page is not asked for again and again");
        type("auction.search", "diamond");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        settled();
        check(REQUESTS.stream().anyMatch(r -> r.contains("\"search\":\"diamond\"")), "Searching asks the API for the words");
        press("auction.sort.0");
        settled();
        check(REQUESTS.stream().anyMatch(r -> r.contains("lowest_price")), "Cheapest first is asked of the API");
        press("auction.row.3");
        settled();
        press("auction.older");
        settled();
        check(REQUESTS.stream().anyMatch(r -> r.startsWith("/v1/auction/transactions/2")), "Older sales come from the next page of sales");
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
    }

    private void watch() {
        context.runOnClient(mc -> mc.setScreen(null));
        ticks(3);
        context.runOnClient(mc -> {
            MarketStore.watches().clear();
            Aqua.modules().byId("price_watch").setEnabled(false, false);
        });
        int sent = context.computeOnClient(mc -> DonutLink.log().size());
        open("donut_hub");
        press("side.watch");
        settled();
        type("watch.search", "diamond");
        type("watch.price", "1k");
        press("watch.add");
        ticks(30);
        shot("donut_watch");
        check(context.computeOnClient(mc -> MarketStore.watches().get(0).lowest > 0 && MarketStore.watches().get(0).hits > 0), "Price Watch sees the cheap diamond");
        check(context.computeOnClient(mc -> DonutLink.log().size()) == sent, "Price Watch sends no command");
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
        type("players.search", "Alex");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        settled();
        shot("donut_player");
        type("players.compare", "Steve");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        settled();
        shot("donut_compare");
        check(REQUESTS.stream().anyMatch(r -> r.startsWith("/v1/stats/Alex")) && REQUESTS.stream().anyMatch(r -> r.startsWith("/v1/stats/Steve")), "Both players are looked up");
    }

    private void boards() {
        open("baltop");
        settled();
        away();
        shot("donut_baltop");
        press("side.boards");
        settled();
        press("boards.kills");
        settled();
        check(REQUESTS.stream().anyMatch(r -> r.startsWith("/v1/leaderboards/kills/1")), "Each leaderboard has its own page");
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
        shot("donut_money_hud");
        open("donut_hub");
        press("side.money");
        settled();
        away();
        shot("donut_money");
        context.runOnClient(mc -> mc.setScreen(null));
        command("scoreboard objectives remove side");
    }

    private void limits() {
        Function<String, DonutApi.Problem> ask = who -> {
            context.runOnClient(mc -> DonutApi.get().stats(who));
            ticks(12);
            return context.computeOnClient(mc -> DonutApi.get().stats(who).problem());
        };
        check(ask.apply("Nobody") == DonutApi.Problem.NOT_FOUND, "An unknown player is said to be unknown");
        mood = "broken";
        check(ask.apply("Broken") == DonutApi.Problem.BAD_ANSWER, "A broken answer is caught");
        mood = "busy";
        check(ask.apply("Busy") == DonutApi.Problem.BUSY, "The server's limit is respected");
        int n = REQUESTS.size();
        ask.apply("Busy2");
        check(REQUESTS.size() == n, "While it is busy nothing more is asked");
        mood = "ok";
        context.runOnClient(mc -> {
            DonutApi.get().forgetAll();
            int start = DonutApi.get().requests();
            for (int i = 0; i < 400; i++) {
                DonutApi.get().stats("p" + i);
            }
            int asked = DonutApi.get().requests() - start;
            if (asked > DonutApi.PER_MINUTE) {
                throw new AssertionError("Too many requests: " + asked);
            }
        });
        ticks(20);
        pass("No more than " + DonutApi.PER_MINUTE + " requests leave in a minute");
        context.runOnClient(mc -> ApiKey.set("wrongwrongwrong1234"));
        // The limit counts across keys; what matters is that no answer from the old key is kept.
        check(context.computeOnClient(mc -> DonutApi.get().stats("Alex").value() == null), "A new key starts clean");
        context.runOnClient(mc -> ApiKey.set(KEY));
    }

    private void sizes() {
        int[][] all = {{854, 480, 1}, {854, 480, 2}, {1920, 1080, 4}, {1280, 720, 3}};
        for (int[] s : all) {
            size(s[0], s[1], s[2]);
            open("quick_commands");
            away();
            boolean fits = context.computeOnClient(mc -> {
                double[] c = Kit.center("side.connect");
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
