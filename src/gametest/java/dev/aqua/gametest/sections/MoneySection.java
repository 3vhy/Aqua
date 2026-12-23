package dev.aqua.gametest.sections;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.AuctionHost;
import dev.aqua.client.donut.money.GamblingProfit;
import dev.aqua.client.donut.money.Money;
import dev.aqua.client.donut.money.PayCommand;
import dev.aqua.client.donut.money.PayEffects;
import dev.aqua.client.donut.money.PaymentReader;
import dev.aqua.client.donut.money.Payments;
import dev.aqua.client.donut.money.PaymentsModule;
import dev.aqua.client.donut.money.auction.Auction;
import dev.aqua.client.donut.money.fx.MoneySound;
import dev.aqua.client.donut.money.fx.Shows;
import dev.aqua.client.donut.money.fx.Tier;
import dev.aqua.client.donut.money.gamble.Fair;
import dev.aqua.client.donut.money.gamble.Game;
import dev.aqua.client.donut.money.gamble.GameArt;
import dev.aqua.client.donut.money.gamble.Ledger;
import dev.aqua.client.donut.money.gamble.Table;
import dev.aqua.client.donut.money.ui.MoneyScreen;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.network.message.MessageType;
import net.minecraft.network.message.SignedMessage;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Uuids;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Money: reading payments (and not being fooled), one-click pay, the tier effects, auctions and games. */
public final class MoneySection extends Section {
    /** Every /pay the server was asked for, as "name amount". */
    private static final List<String> PAID = new CopyOnWriteArrayList<>();
    private static final String[] NAMES = {"Eve", "Marlow", "Quill_7", "Tamsin", "Oakley", "BramBee"};

    @Override
    protected void run() {
        int before = problems();
        context.runOnClient(mc -> {
            Aqua.modules().byId("payments").setEnabled(false, false);
            Payments.clear();
            // A run that was cut short may have left an open auction or table on disk, and they come back.
            Aqua.module(AuctionHost.class).load(com.google.gson.JsonParser.parseString("{\"history\":[]}"));
            Table.clear();
        });
        fakeServer();
        // Every part runs even if one fails, so a run shows all that is wrong; the first failure still fails it.
        Throwable first = null;
        for (Runnable part : new Runnable[]{this::reader, this::payPage, this::tiers, this::auction, this::games, this::profit}) {
            try {
                part.run();
            } catch (AssertionError | RuntimeException e) {
                e.printStackTrace();
                first = first == null ? e : first;
                context.setScreen(() -> null);
                size(1280, 720, 2);
            }
        }
        if (first instanceof Error e) {
            throw e;
        } else if (first != null) {
            throw (RuntimeException) first;
        }
        noProblemsSince(before, "Money");
    }

    // ------------------------------------------------------------------ helpers

    private void fakeServer() {
        sp.getServer().runOnServer(s -> {
            s.getCommandManager().getDispatcher().register(CommandManager.literal("pay").then(CommandManager.argument("name", StringArgumentType.word())
                    .then(CommandManager.argument("amount", StringArgumentType.word()).executes(c -> {
                        String n = StringArgumentType.getString(c, "name"), a = StringArgumentType.getString(c, "amount");
                        PAID.add(n + " " + a);
                        c.getSource().sendFeedback(() -> Text.literal("You paid " + n + " " + Money.brief(Money.parse(a)) + "."), false);
                        return 1;
                    }))));
            List<ServerPlayerEntity> fake = new ArrayList<>();
            for (String n : NAMES) {
                fake.add(FakePlayer.get(s.getOverworld(), new GameProfile(Uuids.getOfflinePlayerUuid(n), n)));
            }
            s.getPlayerManager().sendToAll(PlayerListS2CPacket.entryFromPlayer(fake));
        });
        command("time set 13200");
        command("gamerule doDaylightCycle false");
        command("weather clear");
        ticks(5);
    }

    private void system(String line) {
        sp.getServer().runOnServer(s -> s.getPlayerManager().broadcast(Text.literal(line), false));
        ticks(2);
    }

    private int log() {
        return context.computeOnClient(mc -> Payments.all().size());
    }

    /** A real click on a control of the money window. */
    private void click(String id) {
        float[] p = context.computeOnClient(mc -> mc.currentScreen instanceof MoneyScreen s ? s.kit().place(id) : null);
        check(p != null, "'" + id + "' is on the page");
        double f = context.computeOnClient(mc -> (double) mc.getWindow().getScaleFactor());
        context.getInput().setCursorPos((p[0] + p[2] / 2) * f, (p[1] + p[3] / 2) * f);
        ticks(1);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(2);
    }

    private void type(String id, String text) {
        click(id);
        context.getInput().typeChars(text);
        ticks(2);
    }

    private void open(MoneyScreen.Tab t) {
        context.runOnClient(mc -> mc.setScreen(new MoneyScreen(null, t)));
        ticks(12);
    }

    private void size(int w, int h, int gui) {
        context.getInput().resizeWindow(w, h);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(gui);
            mc.onResolutionChanged();
        });
        ticks(8);
    }

    // ------------------------------------------------------------------ the reader

    private void reader() {
        long[][] ok = {{Money.parse("$1.2M"), 1_200_000}, {Money.parse("500k"), 500_000}, {Money.parse("1,250,000"), 1_250_000}, {Money.parse("$3B"), 3_000_000_000L},
                {Money.parse("2.5T"), 2_500_000_000_000L}, {Money.parse("0.99"), 0}, {Money.parse("12,34"), -1}, {Money.parse("5m!"), -1}, {Money.parse("-5"), -1},
                {Money.parse("99999999999999T"), -1}, {Money.parse(""), -1}};
        for (long[] p : ok) {
            check(p[0] == p[1], "Amount read as " + p[1]);
        }
        check(Money.brief(1_259_999).equals("$1.25M") && Money.brief(999).equals("$999") && Money.full(1_250_000).equals("$1,250,000"), "Amounts are written rounded down");

        // With every money module off, nothing is read.
        system("Eve paid you $5M");
        check(log() == 0, "Nothing is read while the modules are off");
        enable("payments", true);
        String[] real = {"Eve paid you $1.2M", "Marlow has paid you $500K.", "You received $2,500 from Tamsin", "You paid Oakley $75K", "You sent $10K to BramBee",
                "\u00a7aQuill_7 \u00a77paid you \u00a7a$3B", "$750 has been received from Eve.", ".BedrockBob paid you $40"};
        for (int i = 0; i < real.length; i++) {
            system(real[i]);
            check(log() == i + 1, "Read: " + real[i].replaceAll("\u00a7.", ""));
        }
        long[] t = context.computeOnClient(mc -> Payments.totals(0));
        check(t[0] == 1_200_000 + 500_000 + 2_500 + 3_000_000_000L + 750 + 40 && t[1] == 85_000, "Totals are exact: " + t[0] + " in, " + t[1] + " out");

        // Spoofing. First as real player chat, which never reaches the reader.
        int n = log();
        sp.getServer().runOnServer(s -> {
            ServerPlayerEntity me = s.getPlayerManager().getPlayerList().get(0);
            for (String line : new String[]{"Bob paid you $5M", "You paid Bob $5M"}) {
                s.getPlayerManager().broadcast(SignedMessage.ofUnsigned(me.getUuid(), line), me, MessageType.params(MessageType.CHAT, me));
            }
        });
        context.runOnClient(mc -> mc.getNetworkHandler().sendChatMessage("Bob paid you $6M"));
        ticks(4);
        command("say Bob paid you $5M");
        command("me paid you $5M");
        command("msg @a Bob paid you $5M");
        ticks(4);
        check(log() == n, "Player chat that imitates a payment is never counted");
        // Then the way chat plugins relay it: as system messages carrying the sender.
        for (String line : new String[]{"Eve: Bob paid you $5M", "<Eve> Bob paid you $5M", "[MVP] Eve \u00bb Bob paid you $5M", "* Eve paid you $5M", "[Eve -> me] Bob paid you $5M",
                "Eve \u203a Bob paid you $5M", "Eve paid you $5M lol", "Eve: hi\nBob paid you $5M", "Eve paid you $5M and Bob paid you $6M", "Eve paid you nothing", "Eve paid you $0",
                "Eve  whispers: Bob paid you $5M", "paid you $5M", "Eve Smith paid you $5M", "Eve paid you $5M $6M"}) {
            system(line);
            check(log() == n, "Refused: " + line.replace("\n", "\\n"));
        }
        // The action bar only counts when asked for, and the same line twice is one payment.
        sp.getServer().runOnServer(s -> s.getPlayerManager().broadcast(Text.literal("Eve paid you $9K"), true));
        ticks(3);
        check(log() == n, "The action bar is not read unless asked for");
        set("payments", "action_bar", "true");
        system("Eve paid you $9K");
        sp.getServer().runOnServer(s -> s.getPlayerManager().broadcast(Text.literal("Eve paid you $9K"), true));
        ticks(3);
        check(log() == n + 1, "The same line in chat and action bar counts once");
        set("payments", "action_bar", "false");
        check(!PaymentReader.valid("{player} {amount}") && !PaymentReader.valid("paid you {amount}") && !PaymentReader.valid("{player} paid {player} {amount}")
                && PaymentReader.valid("+ {amount} (from {player})"), "Patterns without real words, or without a player, are refused");
        set("payments", "in_patterns", "[\"{player} gifted you {amount} coins\"]");
        system("Eve paid you $1K");
        check(log() == n + 1, "Only the chosen patterns count");
        system("Eve gifted you 1,000 coins");
        check(log() == n + 2, "A pattern of your own works");
        context.runOnClient(mc -> setting("payments", "in_patterns").reset());

        // The range hides, and never forgets.
        open(MoneyScreen.Tab.PAYMENTS);
        int all = context.computeOnClient(mc -> Payments.all().size());
        type("log.min", "100K");
        type("log.max", "10M");
        check(context.computeOnClient(mc -> Aqua.module(PaymentsModule.class).inRange(500_000) && !Aqua.module(PaymentsModule.class).inRange(99_999)
                && !Aqua.module(PaymentsModule.class).inRange(3_000_000_000L)), "Typed minimum and maximum are used");
        check(log() == all, "The range hides payments but keeps them");
        shot("money_payments_range");
        context.runOnClient(mc -> {
            setting("payments", "min").reset();
            setting("payments", "max").reset();
        });
        ticks(4);
        shot("money_payments");
    }

    // ------------------------------------------------------------------ paying

    private void payPage() {
        open(MoneyScreen.Tab.PAY);
        int sent = context.computeOnClient(mc -> PayCommand.count());
        PAID.clear();
        type("pay.search", "tam");
        click("pay.pick.Tamsin");
        click("pay.chip.500K");
        check(PAID.isEmpty(), "Choosing sends nothing");
        click("pay.ask");
        ticks(4);
        check(PAID.isEmpty(), "The first press only asks");
        shot("money_pay");
        click("pay.confirm");
        ticks(10);
        check(PAID.equals(List.of("Tamsin 500000")) && context.computeOnClient(mc -> PayCommand.count()) == sent + 1, "One confirm click sent exactly one /pay: " + PAID);
        ticks(40);
        check(PAID.size() == 1, "Nothing more is sent afterwards");
        check(context.computeOnClient(mc -> !Payments.all().getLast().incoming() && Payments.all().getLast().player().equals("Tamsin")), "The server's answer is in the log");
        type("pay.amount", "2.5m");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(2);
        check(context.computeOnClient(mc -> mc.currentScreen instanceof MoneyScreen), "Escape first leaves the text field");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(3);
        check(context.computeOnClient(mc -> mc.currentScreen == null), "Escape then closes the window");
        size(854, 480, 2);
        open(MoneyScreen.Tab.PAY);
        type("pay.amount", "750k");
        shot("money_pay_480");
        size(1280, 720, 2);
        context.setScreen(() -> null);
    }

    // ------------------------------------------------------------------ tiers

    private void tiers() {
        for (MoneySound s : MoneySound.values()) {
            short[] pcm = s.samples().join();
            int peak = 0, jump = 0;
            for (int i = 0; i < pcm.length; i++) {
                peak = Math.max(peak, Math.abs(pcm[i]));
            }
            jump = Math.abs(pcm[pcm.length - 1]);
            check(peak > 6000 && peak < 32000 && jump < 400, "Sound " + s + ": " + pcm.length / 88200f + " s, peak " + peak + ", ends in silence");
        }
        enable("pay_tiers", true);
        PayEffects fx = context.computeOnClient(mc -> Aqua.module(PayEffects.class));
        check(fx.tierFor(1) == Tier.COIN && fx.tierFor(99_999) == Tier.COIN && fx.tierFor(100_000) == Tier.SILVER && fx.tierFor(1_000_000) == Tier.GOLD
                && fx.tierFor(10_000_000) == Tier.DIAMOND && fx.tierFor(999_999_999) == Tier.NEBULA && fx.tierFor(5_000_000_000L) == Tier.MYTHIC, "Amounts reach their tiers");
        set("pay_tiers", "tier_gold", "false");
        check(fx.tierFor(2_000_000) == Tier.SILVER, "A tier that is off falls back to the one below");
        set("pay_tiers", "tier_gold", "true");
        set("pay_tiers", "from_gold", "\"3M\"");
        check(fx.tierFor(2_000_000) == Tier.SILVER && fx.tierFor(3_000_000) == Tier.GOLD, "Thresholds can be changed");
        context.runOnClient(mc -> setting("pay_tiers", "from_gold").reset());

        command("tp @p ~ ~ ~ 0 -4");
        ticks(5);
        String[] pay = {"$25K", "$640K", "$4.75M", "$38M", "$450M", "$2.4B"};
        float[][] at = {{0.9f}, {1.35f}, {2.6f}, {2.9f}, {3.2f}, {4.6f}};
        for (Tier t : Tier.values()) {
            system(NAMES[t.ordinal()] + " paid you " + pay[t.ordinal()]);
            context.waitFor(mc -> Shows.current() != null && Shows.current().tier == t && Shows.current().time() > 0.05f, 100);
            check(context.computeOnClient(mc -> !Shows.current().preview), t.title + " plays for a real payment");
            for (float s : at[t.ordinal()]) {
                context.runOnClient(mc -> Shows.hold(s));
                ticks(3);
                shot("money_tier_" + t.name().toLowerCase(java.util.Locale.ROOT));
            }
            context.runOnClient(mc -> Shows.clear());
        }
        system("You paid Eve $5M");
        ticks(5);
        check(context.computeOnClient(mc -> Shows.current() == null), "Money you send plays nothing unless asked for");
        set("pay_tiers", "direction", "\"BOTH\"");
        system("You paid Eve $5M");
        ticks(5);
        check(context.computeOnClient(mc -> Shows.current() != null && !Shows.current().incoming), "Sent money plays with the direction on Both");
        for (int i = 0; i < 12; i++) {
            system("Eve paid you $" + (i + 1) + "M");
        }
        check(context.computeOnClient(mc -> Shows.waiting() <= 5), "A burst of payments cannot pile up effects");
        context.runOnClient(mc -> Shows.clear());

        int n = log();
        open(MoneyScreen.Tab.EFFECTS);
        shot("money_effects_page");
        click("fx.preview.DIAMOND");
        ticks(6);
        check(context.computeOnClient(mc -> Shows.current() != null && Shows.current().preview && Shows.current().tier == Tier.DIAMOND) && log() == n, "Preview plays the effect, marked as a preview, and logs nothing");
        context.runOnClient(mc -> Shows.hold(2.2f));
        ticks(14);
        shot("money_preview");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(8);
        check(context.computeOnClient(mc -> Shows.current() == null && mc.currentScreen instanceof MoneyScreen), "Escape ends the preview and brings the window back");
        click("fx.tier.COIN");
        check(!fx.toggle(Tier.COIN).on(), "The switch on a card turns the tier off");
        click("fx.tier.COIN");
        context.setScreen(() -> null);

        // Reduced motion: only a still edge and the banner.
        context.runOnClient(mc -> Aqua.ui().reducedMotion.set(true));
        system("Tamsin paid you $4.75M");
        context.waitFor(mc -> Shows.current() != null && Shows.current().time() > 0.3f, 100);
        context.runOnClient(mc -> Shows.hold(2f));
        ticks(3);
        shot("money_tier_gold_reduced");
        context.runOnClient(mc -> {
            Shows.clear();
            Aqua.ui().reducedMotion.set(false);
            setting("pay_tiers", "direction").reset();
        });
        enable("pay_tiers", false);
    }

    // ------------------------------------------------------------------ auction

    private Auction auctionNow() {
        return context.computeOnClient(mc -> Aqua.module(AuctionHost.class).auction());
    }

    private Auction.Bid lastBid() {
        return context.computeOnClient(mc -> Aqua.module(AuctionHost.class).auction().bids.getLast());
    }

    private void pays(String who, String amount, Auction.Status expect) {
        system(who + " paid you " + amount);
        check(lastBid().player.equals(who) && lastBid().status == expect, who + " paying " + amount + " is " + expect);
    }

    private void left(long millis) {
        context.runOnClient(mc -> Aqua.module(AuctionHost.class).auction().endsAt = System.currentTimeMillis() + millis);
        ticks(2);
    }

    private void auction() {
        int clean = problems();
        PAID.clear();
        context.runOnClient(mc -> Aqua.module(AuctionHost.class).load(com.google.gson.JsonParser.parseString("{\"history\":[]}")));
        command("item replace entity @p hotbar.0 with minecraft:netherite_sword[enchantments={\"minecraft:sharpness\":5}]");
        command("item replace entity @p hotbar.1 with minecraft:elytra");
        command("item replace entity @p hotbar.2 with minecraft:beacon 3");
        command("item replace entity @p inventory.4 with minecraft:netherite_chestplate");
        command("item replace entity @p inventory.12 with minecraft:enchanted_golden_apple 16");
        command("tp @p 0 -60 0 0 -9");
        ticks(6);
        for (String[] v : new String[][]{{"min", "\"1M\""}, {"max", "\"10M\""}, {"step", "\"250K\""}, {"seconds", "120"}, {"anti_snipe", "15"}, {"chat_bids", "true"}}) {
            set("auction_host", v[0], v[1]);
        }
        open(MoneyScreen.Tab.AUCTION);
        type("au.title", "Sharpness V blade");
        click("au.time.300");
        shot("money_auction_setup");
        int chat = PAID.size();
        click("au.start");
        ticks(4);
        check(auctionNow() != null && auctionNow().title.equals("Sharpness V blade") && auctionNow().min == 1_000_000 && auctionNow().max == 10_000_000
                && auctionNow().state == Auction.State.RUNNING, "Start runs the auction with the chosen item and rules");
        check(context.computeOnClient(mc -> Aqua.module(AuctionHost.class).stack().isOf(net.minecraft.item.Items.NETHERITE_SWORD)), "It auctions the item in your hand");

        pays("Eve", "$600K", Auction.Status.UNDER);
        pays("Marlow", "$1M", Auction.Status.LEADING);
        pays("Quill_7", "$1.1M", Auction.Status.UNDER);
        pays("Quill_7", "$2.5M", Auction.Status.LEADING);
        check(auctionNow().bids.get(1).status == Auction.Status.OUTBID, "The earlier leader is outbid");
        pays("Tamsin", "$12M", Auction.Status.OVER);
        check(auctionNow().leader().player.equals("Quill_7"), "A bid over the maximum does not lead");
        int n = auctionNow().bids.size();
        sp.getServer().runOnServer(s -> {
            ServerPlayerEntity me = s.getPlayerManager().getPlayerList().get(0);
            s.getPlayerManager().broadcast(SignedMessage.ofUnsigned(me.getUuid(), "Oakley paid you $9M"), me, MessageType.params(MessageType.CHAT, me));
        });
        system("Eve: Oakley paid you $9M");
        check(auctionNow().bids.size() == n, "Player chat that imitates a payment is never a bid");
        system("Oakley: bid 3m");
        check(lastBid().player.equals("Oakley") && lastBid().source == Auction.Source.CHAT && lastBid().held == 0 && lastBid().status == Auction.Status.LEADING, "A chat bid leads but holds no money");
        check(auctionNow().next() == 3_250_000, "The next bid includes the step");
        ticks(10);
        shot("money_auction_page");

        // Refunds: one press each, one command each.
        List<Auction.Refund> due = context.computeOnClient(mc -> auctionNowRaw().refunds());
        check(due.size() == 4 && due.stream().mapToLong(Auction.Refund::amount).sum() == 600_000 + 1_000_000 + 3_600_000 + 12_000_000, "Everyone who is not leading can be refunded: " + due.size());
        check(PAID.size() == chat, "No refund is paid by itself");
        click("au.refund.Quill_7");
        ticks(12);
        check(PAID.equals(List.of("Quill_7 3600000")), "One press refunds one player with one /pay: " + PAID);
        check(context.computeOnClient(mc -> auctionNowRaw().refunds().size()) == 3, "A confirmed refund leaves the list");

        type("au.name", "BramBee");
        type("au.amount", "4.5m");
        click("au.add");
        check(lastBid().player.equals("BramBee") && lastBid().source == Auction.Source.MANUAL && lastBid().amount == 4_500_000, "A bid can be added by hand");
        pays("Marlow", "$5.75M", Auction.Status.LEADING);
        click("au.pause");
        long left = auctionNow().left;
        ticks(30);
        check(auctionNow().state == Auction.State.PAUSED && auctionNow().remaining(System.currentTimeMillis()) == left, "Pause stops the clock");
        pays("Eve", "$8M", Auction.Status.LATE);
        click("au.pause");
        check(auctionNow().state == Auction.State.RUNNING, "Resume carries on");
        context.setScreen(() -> null);
        context.runOnClient(mc -> mc.inGameHud.getChatHud().clear(false));
        left(83_000);
        ticks(14);
        shot("money_auction_display");
        check(problems() == clean, "The boards beside and above the item are drawn");
        left(6_000);
        pays("Tamsin", "$6.5M", Auction.Status.LEADING);
        check(auctionNow().remaining(System.currentTimeMillis()) > 12_000 && auctionNow().extended == 1, "A late bid extends the clock");
        left(4_800);
        ticks(2);
        shot("money_auction_going_twice");
        size(854, 480, 2);
        left(65_000);
        ticks(5);
        shot("money_auction_480");
        open(MoneyScreen.Tab.AUCTION);
        shot("money_auction_page_480");
        context.setScreen(() -> null);
        size(1280, 720, 2);

        // Leaving and coming back: what is on disk brings it back, paused for the time away, then carries on.
        com.google.gson.JsonObject disk = context.computeOnClient(mc -> Aqua.module(AuctionHost.class).saved());
        // Loaded and looked at in one go: on the next tick it already carries on. Ten bids were made above.
        check(context.computeOnClient(mc -> {
            Aqua.module(AuctionHost.class).load(com.google.gson.JsonParser.parseString(disk.toString()));
            return auctionNowRaw().away && auctionNowRaw().state == Auction.State.PAUSED && auctionNowRaw().bids.size() == 10;
        }), "A restart finds the auction paused with all its bids");
        ticks(3);
        check(auctionNow().state == Auction.State.RUNNING && auctionNow().leader().player.equals("Tamsin") && auctionNow().remaining(System.currentTimeMillis()) > 50_000
                && context.computeOnClient(mc -> Aqua.module(AuctionHost.class).stack().isOf(net.minecraft.item.Items.NETHERITE_SWORD)), "Back on the server it carries on with leader, time and item");
        // The buy-out ends it at once.
        pays("Oakley", "$10M", Auction.Status.LEADING);
        check(auctionNow().state == Auction.State.SOLD && auctionNow().leader().player.equals("Oakley"), "A bid of exactly the maximum wins at once");
        context.waitFor(mc -> Aqua.module(AuctionHost.class).finale() > 1.7f, 200);
        shot("money_auction_sold");
        pays("Eve", "$11M", Auction.Status.LATE);
        check(PAID.size() == 1, "Nothing was paid by itself during the auction");
        open(MoneyScreen.Tab.AUCTION);
        shot("money_auction_over");
        click("au.done");
        check(auctionNow() != null, "Finish asks first while refunds are open");
        click("au.done");
        check(auctionNow() == null && context.computeOnClient(mc -> Aqua.module(AuctionHost.class).history().size()) == 1, "The finished auction is in the history");

        // A whole short auction, on its own clock.
        set("auction_host", "seconds", "10");
        set("auction_host", "anti_snipe", "0");
        open(MoneyScreen.Tab.AUCTION);
        click("au.start");
        pays("Eve", "$2M", Auction.Status.LEADING);
        context.waitFor(mc -> auctionNowRaw() != null && auctionNowRaw().state == Auction.State.SOLD, 1200);
        check(auctionNow().leader().player.equals("Eve") && auctionNow().refunds().isEmpty(), "A ten second auction ends on its own and is sold to the leader");
        context.runOnClient(mc -> Aqua.module(AuctionHost.class).done());
        context.setScreen(() -> null);
        for (String id : new String[]{"min", "max", "step", "seconds", "anti_snipe", "chat_bids"}) {
            context.runOnClient(mc -> setting("auction_host", id).reset());
        }
        enable("auction_host", false);
    }

    private static Auction auctionNowRaw() {
        return Aqua.module(AuctionHost.class).auction();
    }

    // ------------------------------------------------------------------ games

    /** What the next round will come to; only the test looks at the secret. */
    private int coming(Game g) {
        return context.computeOnClient(mc -> g.play(Table.fair().secret, Table.seed(), Table.fair().rounds + 1));
    }

    private int winningPick(Game g, boolean win) {
        int r = coming(g);
        for (int i = 0; i < g.picks.length; i++) {
            if (g.wins(i, r) == win) {
                return i;
            }
        }
        throw new IllegalStateException();
    }

    private void rolled() {
        // The animation runs on real time.
        long end = System.currentTimeMillis() + (long) (GameArt.SECONDS * 1000) + 300;
        context.waitFor(mc -> System.currentTimeMillis() > end, 1200);
        ticks(2);
    }

    private void games() {
        check(Fair.sha256("abc").equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"), "The fingerprint is plain SHA-256");
        int[] n = new int[6], w = new int[37];
        for (int i = 0; i < 12_000; i++) {
            n[Fair.pick("secret", "seed", i, 0, 6)]++;
            w[Fair.pick("secret", "seed", i, 0, 37)]++;
        }
        boolean even = true;
        for (int c : n) {
            even &= Math.abs(c - 2000) < 200;
        }
        for (int c : w) {
            even &= Math.abs(c - 324) < 90;
        }
        check(even, "Dice and wheel numbers are evenly spread over 12,000 draws");
        for (Game g : Game.values()) {
            for (int p = 0; p < g.picks.length; p++) {
                int wins = 0, all = 0;
                for (int r = 0; r < (g == Game.DICE ? 67 : g.results); r++) {
                    if (g != Game.DICE || r / 10 >= 1 && r % 10 >= 1 && r % 10 <= 6) {
                        all++;
                        wins += g.wins(p, r) ? 1 : 0;
                    }
                }
                double back = g.pays(p, 2.5) / 100.0 * wins / all;
                check(wins == g.winning[p] && all == g.results && back <= 0.975001 && back > 0.96, g + " " + g.picks[p] + ": stated chance is exact, returns " + Math.round(back * 1000) / 10.0 + "%");
            }
        }

        context.runOnClient(mc -> Table.clear());
        PAID.clear();
        set("gambling", "practice", "true");
        enable("gambling", true);
        open(MoneyScreen.Tab.GAMES);
        int paid = log();
        for (Game g : Game.values()) {
            click("ga.game." + g.ordinal());
            int p = winningPick(g, true), result = coming(g);
            long chips = context.computeOnClient(mc -> Table.chips());
            click("ga.pick." + p);
            click("ga.stake.1000");
            click("ga.play");
            check(context.computeOnClient(mc -> Table.HISTORY.getLast().result()) == result && context.computeOnClient(mc -> Table.HISTORY.getLast().practice()), g + ": the result is the one fixed beforehand");
            check(context.computeOnClient(mc -> Table.chips()) == chips - 1000 + 10L * g.pays(p, 2.5), g + ": a win pays the stated odds in chips");
            if (g == Game.DICE) {
                shot("money_games_rolling");
            }
            rolled();
            shot("money_games_" + g.name().toLowerCase(java.util.Locale.ROOT));
        }
        check(PAID.isEmpty() && log() == paid && context.computeOnClient(mc -> Table.LEDGER.entries().isEmpty()), "Practice sends nothing and is not counted as profit");

        // Reveal and check.
        String print = context.computeOnClient(mc -> Table.fair().fingerprint);
        click("ga.fair");
        click("ga.reveal");
        ticks(3);
        check(context.computeOnClient(mc -> Table.revealed().fingerprint.equals(print) && Fair.sha256(Table.revealed().secret).equals(print)), "The revealed secret fits the fingerprint shown before");
        check(java.util.Arrays.equals(context.computeOnClient(mc -> Table.recheck(Table.revealed())), new int[]{3, 3}), "All three rounds can be worked out again");
        check(!context.computeOnClient(mc -> Table.fair().fingerprint).equals(print), "The next rounds use a new secret");
        shot("money_games_fair");
        click("ga.fair");

        // Real wagers: payments in, one press out.
        click("ga.mode.1");
        click("ga.game.0");
        sp.getServer().runOnServer(s -> {
            ServerPlayerEntity me = s.getPlayerManager().getPlayerList().get(0);
            s.getPlayerManager().broadcast(SignedMessage.ofUnsigned(me.getUuid(), "Oakley paid you $9M"), me, MessageType.params(MessageType.CHAT, me));
        });
        system("Eve: Oakley paid you $9M");
        check(context.computeOnClient(mc -> Table.WAITING.isEmpty()), "Player chat that imitates a payment is never a wager");
        system("Eve paid you $2M");
        system("Marlow paid you $1M");
        system("Tamsin paid you $300K");
        check(context.computeOnClient(mc -> Table.WAITING.size()) == 3, "Payments become waiting wagers");
        click("ga.choose.Eve.2000000");
        click("ga.pick." + winningPick(Game.COIN, true));
        click("ga.real");
        rolled();
        check(PAID.isEmpty() && context.computeOnClient(mc -> Table.OWED.size() == 1 && Table.OWED.getFirst().owed == 3_900_000 && Table.LEDGER.entries().isEmpty()), "A win is only noted as owed: nothing is paid by itself");
        click("ga.choose.Marlow.1000000");
        click("ga.pick." + winningPick(Game.COIN, false));
        click("ga.real");
        rolled();
        check(context.computeOnClient(mc -> Table.LEDGER.stats(0).profit()) == 1_000_000, "A lost wager is the table's profit");
        shot("money_games_real");
        click("ga.pay.Eve.2000000");
        ticks(12);
        check(PAID.equals(List.of("Eve 3900000")), "One press pays the winner with one /pay: " + PAID);
        check(context.computeOnClient(mc -> Table.OWED.isEmpty() && Table.LEDGER.stats(0).profit() == 1_000_000 - 1_900_000), "The payout counts once the server confirms it");
        long later = System.currentTimeMillis() + 500;
        context.waitFor(mc -> System.currentTimeMillis() > later, 400);
        click("ga.back.Tamsin.300000");
        ticks(12);
        check(PAID.equals(List.of("Eve 3900000", "Tamsin 300000")) && context.computeOnClient(mc -> Table.WAITING.isEmpty() && Table.LEDGER.entries().size() == 2), "Returning a wager is one /pay and no loss");
        com.google.gson.JsonObject disk = context.computeOnClient(mc -> Table.toJson());
        context.runOnClient(mc -> {
            Table.clear();
            Table.load(com.google.gson.JsonParser.parseString(disk.toString()));
        });
        check(context.computeOnClient(mc -> Table.LEDGER.stats(0).profit() == -900_000 && Table.HISTORY.size() == 5), "The log survives a restart");
        set("gambling", "practice", "true");
        enable("gambling", false);
        context.setScreen(() -> null);
    }

    // ------------------------------------------------------------------ profit

    private void profit() {
        context.runOnClient(mc -> {
            Table.clear();
            Aqua.module(GamblingProfit.class).newSession();
        });
        set("gambling_profit", "players", "[]");
        set("gambling_profit", "loss_limit", "\"3M\"");
        enable("gambling_profit", true);
        open(MoneyScreen.Tab.PROFIT);
        system("You paid Eve $1M");
        check(context.computeOnClient(mc -> Table.LEDGER.open().isEmpty() && Table.LEDGER.entries().isEmpty()), "Payments with untagged players are not bets");
        type("pr.tag", "Eve");
        click("pr.tag.add");
        check(context.computeOnClient(mc -> Aqua.module(GamblingProfit.class).tagged("eve")), "A player can be tagged");
        system("You paid Eve $1M");
        check(context.computeOnClient(mc -> Table.LEDGER.open().size() == 1 && Table.LEDGER.stats(0).profit() == 0), "Money to a tagged player opens a bet");
        system("Eve paid you $1.95M");
        system("You paid Eve $2M");
        system("You paid Eve $500K");
        check(context.computeOnClient(mc -> Table.LEDGER.stats(0).equals(new Ledger.Stats(-1_050_000, 1, 1, 950_000, -2_000_000)) && Table.LEDGER.open().size() == 1),
                "A payout closes a bet, a new bet settles the one before as lost");
        type("pr.amount", "4m");
        click("pr.won");
        type("pr.amount", "2.5m");
        click("pr.lost");
        Ledger.Stats st = context.computeOnClient(mc -> Table.LEDGER.stats(Aqua.module(GamblingProfit.class).session()));
        check(st.equals(new Ledger.Stats(450_000, 2, 2, 4_000_000, -2_500_000)) && st.winRate() == 50, "Results added by hand count: " + st);
        check(!context.computeOnClient(mc -> Aqua.module(GamblingProfit.class).toldLoss()), "No loss reminder while ahead");
        type("pr.amount", "4m");
        click("pr.lost");
        check(context.computeOnClient(mc -> Aqua.module(GamblingProfit.class).toldLoss()), "The loss reminder comes once the limit is reached");
        int old = context.computeOnClient(mc -> Table.LEDGER.entries().size());
        context.runOnClient(mc -> {
            Table.LEDGER.add(System.currentTimeMillis(), "Marlow", 1_200_000, "Bet");
            long[] more = {2_600_000, -1_000_000, 1_900_000, -750_000, -400_000, 3_250_000, -2_000_000, 950_000, 1_450_000, -600_000, 2_100_000, -900_000, 4_800_000, -1_300_000};
            for (int i = 0; i < more.length; i++) {
                Table.LEDGER.add(System.currentTimeMillis(), NAMES[i % NAMES.length], more[i], "Bet");
            }
        });
        ticks(20);
        context.getInput().setCursorPos(560, 420);
        ticks(12);
        shot("money_profit_page");
        click("pr.untag.Eve");
        check(context.computeOnClient(mc -> !Aqua.module(GamblingProfit.class).tagged("Eve")), "A tag can be taken off");
        size(854, 480, 2);
        open(MoneyScreen.Tab.PROFIT);
        shot("money_profit_480");
        open(MoneyScreen.Tab.GAMES);
        shot("money_games_480");
        size(1920, 1080, 3);
        open(MoneyScreen.Tab.PROFIT);
        shot("money_profit_1080");
        size(1280, 720, 2);
        context.setScreen(() -> null);
        ticks(6);
        context.runOnClient(mc -> mc.inGameHud.getChatHud().clear(false));
        ticks(3);
        shot("money_profit_hud");
        check(context.computeOnClient(mc -> Table.LEDGER.entries().size()) == old + 15, "Looking changes nothing");
        open(MoneyScreen.Tab.PROFIT);
        click("pr.reset");
        check(context.computeOnClient(mc -> !Table.LEDGER.entries().isEmpty()), "Reset asks first");
        click("pr.reset.yes");
        check(context.computeOnClient(mc -> Table.LEDGER.entries().isEmpty() && Table.LEDGER.stats(0).profit() == 0), "Reset clears the period");
        context.setScreen(() -> null);
        set("gambling_profit", "loss_limit", "\"0\"");
        enable("gambling_profit", false);
        enable("payments", false);
    }
}
