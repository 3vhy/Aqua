package dev.aqua.gametest.sections;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.Money;
import dev.aqua.client.donut.money.PayCommand;
import dev.aqua.client.donut.money.PayEffects;
import dev.aqua.client.donut.money.PaymentReader;
import dev.aqua.client.donut.money.Payments;
import dev.aqua.client.donut.money.PaymentsModule;
import dev.aqua.client.donut.money.fx.MoneySound;
import dev.aqua.client.donut.money.fx.Shows;
import dev.aqua.client.donut.money.fx.Tier;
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
        });
        fakeServer();
        reader();
        payPage();
        tiers();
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
}
