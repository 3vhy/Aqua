package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads what Donut SMP shows you anyway: the auction, statistics and leaderboard menus you open, the
 * replies to /stats and /baltop in chat, and your own sidebar. It only looks. It never opens a menu,
 * turns a page, clicks or sends anything by itself, and there is no web service and no key behind it.
 */
public final class MenuReader {
    private MenuReader() {}

    private static final Pattern SELLER = Pattern.compile("(?i)\\b(?:seller|sold by|listed by|auctioned by|owner|by)\\b\\W*(\\.?[A-Za-z0-9_]{2,17})\\b");
    private static final Pattern ENDS = Pattern.compile("(?i)\\b(?:time left|time remaining|remaining|expires?(?: in)?|ends?(?: in)?)\\b");
    private static final Pattern PART = Pattern.compile("(\\d+)\\s*(d|h|m|s)(?:ays?|ours?|rs?|in(?:ute)?s?|ec(?:ond)?s?)?(?![a-z])");
    private static final Pattern RANK = Pattern.compile("^\\W*(\\d{1,4})\\W+(\\.?[A-Za-z0-9_]{2,17})\\W+(.*\\d.*)$");
    private static final Pattern PAGE = Pattern.compile("(?i)(?:page\\W*|\\()(\\d{1,3})\\b");
    /** How long an answer to a command is waited for. */
    private static final long WAIT_MS = 20_000;

    private static int ticks;
    private static int readHash;
    private static int readId = -1;

    /** The player asked about with /stats, and when. */
    private static String askedPlayer = "";
    private static long askedPlayerAt;
    private static long askedBoardAt;
    /** The leaderboard a click in Aqua's window was about. */
    private static Market.Board board = Market.Board.MONEY;

    /** The page of Aqua's window that sent a command, to come back to. */
    @Nullable private static String back;
    private static long backUntil;
    private static boolean menuSeen;
    private static int chatValues;
    private static int closed;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try {
                tick(mc);
            } catch (RuntimeException e) {
                Problems.report("Donut SMP's menu could not be read", e);
            }
        });
        ClientSendMessageEvents.COMMAND.register(MenuReader::sent);
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay && Aqua.modules() != null && DonutLink.here()) {
                chat(message.getString());
            }
        });
    }

    /** Aqua's window sent a command from this page: when the server's menu is closed, the page opens again. */
    static void comeBackTo(String place) {
        back = place;
        backUntil = System.currentTimeMillis() + 180_000;
        menuSeen = false;
        chatValues = 0;
        closed = 0;
    }

    static void about(Market.Board b) {
        board = b;
    }

    private static void sent(String command) {
        String[] p = command.strip().split("\\s+");
        long now = System.currentTimeMillis();
        DonutHub hub = DonutHub.get();
        if (p[0].equalsIgnoreCase(first(hub.stats.get()))) {
            askedPlayer = p.length > 1 && PlayersPage.valid(p[1]) ? p[1] : me();
            askedPlayerAt = now;
        } else if (p[0].equalsIgnoreCase(first(hub.baltop.get()))) {
            board = Market.Board.MONEY;
            askedBoardAt = now;
        } else if (p[0].equalsIgnoreCase(first(hub.boards()))) {
            askedBoardAt = now;
        }
    }

    private static String first(String command) {
        return DonutLink.clean(command).split(" ", 2)[0];
    }

    static String me() {
        return MinecraftClient.getInstance().getSession().getUsername();
    }

    private static void tick(MinecraftClient mc) {
        if (mc.world == null || mc.player == null || Aqua.modules() == null) {
            back = null;
            return;
        }
        ticks++;
        if (mc.currentScreen instanceof GenericContainerScreen s) {
            closed = 0;
            if (ticks % 4 == 0 && DonutLink.here()) {
                menuSeen = true;
                menu(s);
            }
            return;
        }
        if (ticks % 40 == 0 && DonutLink.here()) {
            Map<String, Double> own = new HashMap<>();
            for (String line : MoneyTracker.lines()) {
                stats(List.of(line), own);
            }
            Seen.player(me(), own);
        }
        if (back == null) {
            return;
        }
        if (mc.currentScreen != null || System.currentTimeMillis() > backUntil || mc.player.hurtTime > 0) {
            back = null;
        } else if ((menuSeen || chatValues >= 3) && ++closed > (menuSeen ? 6 : 14)) {
            String to = back;
            back = null;
            Seen.save();
            Prices.save();
            if (DonutHub.get().comeBack.on()) {
                mc.setScreen(new MarketScreen(to, null));
            }
        }
    }

    // ------------------------------------------------------------------ menus

    private static void menu(GenericContainerScreen s) {
        GenericContainerScreenHandler h = s.getScreenHandler();
        List<ItemStack> items = new ArrayList<>();
        int hash = 7;
        for (int i = 0; i < h.getRows() * 9; i++) {
            ItemStack st = h.slots.get(i).getStack();
            items.add(st);
            hash = hash * 31 + ItemStack.hashCode(st);
        }
        if (h.syncId == readId && hash == readHash) {
            return;
        }
        readId = h.syncId;
        readHash = hash;
        read(s.getTitle().getString(), items);
    }

    private static void read(String shownTitle, List<ItemStack> items) {
        String title = MoneyTracker.plain(shownTitle);
        long now = System.currentTimeMillis();
        if (title.contains("stat") || now - askedPlayerAt < WAIT_MS && title.contains(askedPlayer.toLowerCase(Locale.ROOT)) && !askedPlayer.isEmpty()) {
            String who = owner(MoneyTracker.clean(shownTitle));
            if (who != null) {
                Map<String, Double> v = new HashMap<>();
                items.forEach(st -> stats(lines(st), v));
                Seen.player(who, v);
            }
            return;
        }
        if (title.contains("leaderboard") || title.contains("baltop") || title.contains("top ") || title.contains("richest") || now - askedBoardAt < WAIT_MS && !title.contains("auction")) {
            boards(title, items);
            return;
        }
        if (title.contains("confirm") || title.contains("shop") || title.contains("order") || title.contains("sell")) {
            return;
        }
        boolean auctions = title.contains("auction") || title.matches(".*\\bah\\b.*");
        List<Market.Listing> page = new ArrayList<>();
        for (ItemStack st : items) {
            Market.Listing l = st.isEmpty() || GlassMenuScreen.filler(st) ? null : listing(st, now);
            if (l != null && (auctions || !l.seller().isEmpty())) {
                page.add(l);
            }
        }
        if (!page.isEmpty()) {
            List<Market.Listing> fresh = Seen.add(page);
            Prices.learn(fresh);
            Aqua.modules().get(PriceWatch.class).seen();
        }
    }

    /** An item's name and description, as plain text. */
    private static List<String> lines(ItemStack st) {
        List<String> out = new ArrayList<>();
        if (!st.isEmpty() && !GlassMenuScreen.filler(st)) {
            out.add(MoneyTracker.clean(st.getName().getString()));
            LoreComponent lore = st.get(DataComponentTypes.LORE);
            if (lore != null) {
                for (Text t : lore.lines()) {
                    out.add(MoneyTracker.clean(t.getString()));
                }
            }
        }
        return out;
    }

    /** An auction from an item with a price in its description, or null. */
    @Nullable
    static Market.Listing listing(ItemStack st, long now) {
        double price = Double.NaN;
        boolean named = false;
        String seller = "";
        long ends = 0;
        List<String> rest = new ArrayList<>();
        List<String> all = lines(st);
        for (String line : all.subList(Math.min(1, all.size()), all.size())) {
            String low = line.toLowerCase(Locale.ROOT);
            double v = Amount.findPrice(low);
            if (!Double.isNaN(v)) {
                boolean says = low.contains("price") || low.contains("cost") || low.contains("buy");
                if (Double.isNaN(price) || says && !named) {
                    price = low.contains("each") || low.contains("per item") ? v * st.getCount() : v;
                    named = says;
                }
                continue;
            }
            Matcher m = SELLER.matcher(line);
            if (seller.isEmpty() && m.find()) {
                seller = m.group(1);
                continue;
            }
            if (ends == 0 && ENDS.matcher(low).find()) {
                double left = duration(low);
                ends = Double.isNaN(left) ? 0 : now + (long) left;
                continue;
            }
            if (!line.isBlank() && !low.contains("click") && rest.size() < 20) {
                rest.add(line.strip());
            }
        }
        if (Double.isNaN(price) || price <= 0) {
            return null;
        }
        Market.Goods g = Items.goods(st);
        return new Market.Listing(new Market.Goods(g.id(), g.count(), g.name(), List.copyOf(rest), g.enchants(), null, null, g.contents()), price, seller, ends, now);
    }

    /** "2d 4h" in milliseconds, or NaN. */
    static double duration(String text) {
        Matcher m = PART.matcher(text.toLowerCase(Locale.ROOT));
        double sum = 0;
        boolean any = false;
        while (m.find()) {
            any = true;
            sum += Double.parseDouble(m.group(1)) * switch (m.group(2)) {
                case "d" -> 86_400_000.0;
                case "h" -> 3_600_000.0;
                case "m" -> 60_000.0;
                default -> 1000.0;
            };
        }
        return any ? sum : Double.NaN;
    }

    // ------------------------------------------------------------------ statistics

    /** Whose statistics a menu shows: the name in its title, or else whom you asked about. */
    @Nullable
    private static String owner(String title) {
        Matcher m = Pattern.compile("(?i)(\\.?[A-Za-z0-9_]{2,17})['’]s? (?:player )?stat").matcher(title);
        if (m.find()) {
            return m.group(1);
        }
        m = Pattern.compile("(?i)stat(?:istic)?s?\\W+(?:of |for )?(\\.?[A-Za-z0-9_]{3,17})").matcher(title);
        if (m.find()) {
            return m.group(1);
        }
        return System.currentTimeMillis() - askedPlayerAt < WAIT_MS && !askedPlayer.isEmpty() ? askedPlayer : null;
    }

    @Nullable
    private static String key(String s) {
        if (s.contains("streak") || s.contains("k/d") || s.contains("ratio")) {
            return null;
        }
        return s.contains("mob") ? "mobs_killed" : s.contains("kill") ? "kills" : s.contains("death") ? "deaths"
                : s.contains("playtime") || s.contains("time played") || s.contains("play time") ? "playtime"
                : s.contains("broken") || s.contains("mined") ? "broken_blocks" : s.contains("placed") ? "placed_blocks"
                : s.contains("shop") || s.contains("spent") ? "money_spent_on_shop" : s.contains("sell") || s.contains("made") ? "money_made_from_sell"
                : s.contains("shard") ? "shards" : s.contains("money") || s.contains("balance") || s.contains("$") ? "money" : null;
    }

    /** Reads "Kills: 341" and labels whose number is in the next line. */
    private static void stats(List<String> lines, Map<String, Double> into) {
        String waiting = null;
        for (String line : lines) {
            String low = line.toLowerCase(Locale.ROOT);
            String k = key(low);
            // A line that is only a price belongs to the label before it.
            if (waiting != null && (k == null || k.equals("money") && !low.matches(".*\\p{L}{3}.*"))) {
                k = waiting;
            }
            if (k == null) {
                continue;
            }
            double v = value(k, low);
            waiting = Double.isNaN(v) ? k : null;
            if (!Double.isNaN(v)) {
                into.putIfAbsent(k, v);
            }
        }
    }

    private static double value(String key, String low) {
        if (key.equals("playtime")) {
            return duration(low);
        }
        double v = Amount.findPrice(low);
        return Double.isNaN(v) ? Amount.find(low) : v;
    }

    // ------------------------------------------------------------------ leaderboards

    private static void boards(String title, List<ItemStack> items) {
        Market.Board of = Market.Board.named(title);
        if (of == null) {
            of = board;
        }
        Map<Integer, Market.Leader> heads = new TreeMap<>();
        int n = 0;
        for (ItemStack st : items) {
            List<String> l = lines(st);
            if (l.isEmpty()) {
                continue;
            }
            Market.Board own = Market.Board.named(l.get(0).toLowerCase(Locale.ROOT));
            Map<Integer, Market.Leader> rows = new TreeMap<>();
            for (String line : l) {
                rank(line, own == null ? of : own, rows);
            }
            if (rows.size() >= 2) {
                Seen.board(own == null ? of : own, rows);
                continue;
            }
            if (st.isOf(net.minecraft.item.Items.PLAYER_HEAD) && l.size() > 1) {
                Matcher m = Pattern.compile("^\\W*(?:(\\d{1,4})[^A-Za-z0-9_.]+)?(\\.?[A-Za-z0-9_]{2,17})\\b").matcher(l.get(0));
                double v = Double.NaN;
                for (int i = 1; i < l.size() && Double.isNaN(v); i++) {
                    v = value(of == Market.Board.PLAYTIME ? "playtime" : "", l.get(i).toLowerCase(Locale.ROOT).replaceAll("#\\d+", ""));
                }
                if (m.find() && !Double.isNaN(v)) {
                    n++;
                    heads.put(m.group(1) != null ? Integer.parseInt(m.group(1)) : n, new Market.Leader(m.group(2), v));
                }
            }
        }
        if (heads.size() >= 2) {
            Matcher p = PAGE.matcher(title);
            int page = p.find() ? Integer.parseInt(p.group(1)) : 1;
            if (page > 1 && heads.containsKey(1)) {
                Map<Integer, Market.Leader> moved = new TreeMap<>();
                int by = (page - 1) * heads.size();
                heads.forEach((r, x) -> moved.put(r + by, x));
                heads = moved;
            }
            Seen.board(of, heads);
        }
    }

    private static boolean rank(String line, Market.Board of, Map<Integer, Market.Leader> into) {
        Matcher m = RANK.matcher(line);
        if (!m.find()) {
            return false;
        }
        double v = value(of == Market.Board.PLAYTIME ? "playtime" : "", m.group(3).toLowerCase(Locale.ROOT));
        if (Double.isNaN(v)) {
            return false;
        }
        into.put(Integer.parseInt(m.group(1)), new Market.Leader(m.group(2), v));
        return true;
    }

    // ------------------------------------------------------------------ chat

    /** The server's reply to /stats or a leaderboard command, for a few seconds after you sent it. */
    private static void chat(String message) {
        long now = System.currentTimeMillis();
        for (String line : MoneyTracker.clean(message).split("\n")) {
            Map<Integer, Market.Leader> row = new TreeMap<>();
            if (now - askedBoardAt < WAIT_MS && rank(line, board, row)) {
                Seen.board(board, row);
                chatValues++;
            } else if (now - askedPlayerAt < WAIT_MS && !askedPlayer.isEmpty()) {
                Map<String, Double> v = new HashMap<>();
                stats(List.of(line), v);
                Seen.player(askedPlayer, v);
                chatValues += v.size();
            }
        }
    }
}
