package dev.aqua.client.donut.money.gamble;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.AuctionHost;
import dev.aqua.client.donut.money.GamblingProfit;
import dev.aqua.client.donut.money.GamblingTable;
import dev.aqua.client.donut.money.MoneyStore;
import dev.aqua.client.donut.money.PayCommand;
import dev.aqua.client.donut.money.Payment;
import dev.aqua.client.donut.money.Payments;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything the games and the profit tracker remember: wagers waiting, payouts still owed, the fair
 * seeds, rounds, practice chips and the ledger. Nothing here sends a command except {@link #pay} and
 * {@link #giveBack}, which are only called by a button.
 */
public final class Table {
    private Table() {}

    /** Money a player paid you while the table was open (or a wager you typed in, with {@code paid} false). */
    public static final class Bet {
        public final long time;
        public final String player;
        public final long amount;
        public final boolean paid;
        /** A payment that was clicked for it: a payout or money given back. */
        @Nullable public PayCommand.Sent sent;
        /** Clicked at some point, even before a restart. */
        public boolean asked;
        /** What the player is owed; 0 while the wager has not been played. */
        public long owed;

        Bet(long time, String player, long amount, boolean paid) {
            this.time = time;
            this.player = player;
            this.amount = amount;
            this.paid = paid;
        }
    }

    /** One finished round, with everything needed to work it out again. */
    public record Round(long time, Game game, int pick, int result, String player, long stake, long payout, boolean practice, String fingerprint, String seed, int number) {
        public boolean won() {
            return payout > 0;
        }
    }

    public static final long CHIPS = 10_000;
    private static final int BETS = 60, ROUNDS = 300;
    public static final Ledger LEDGER = new Ledger();
    public static final List<Bet> WAITING = new ArrayList<>(), OWED = new ArrayList<>();
    public static final List<Round> HISTORY = new ArrayList<>();
    private static Fair fair = Fair.fresh();
    private static String seed = Fair.random(4);
    /** The last secret that was revealed. */
    @Nullable private static Fair revealed;
    private static long chips = CHIPS;
    private static boolean dirty;
    private static long savedAt;
    private static boolean ready;

    public static void init() {
        if (ready) {
            return;
        }
        ready = true;
        Payments.listen(Table::onPayment);
        // A payout on its way is still confirmed if the table is switched off meanwhile.
        Payments.wantedWhile(() -> !OWED.isEmpty());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            long now = System.currentTimeMillis();
            if (!LEDGER.open().isEmpty() && LEDGER.settle(now)) {
                dirty = true;
            }
            if (dirty && now - savedAt > 2000) {
                save();
            }
        });
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> MoneyStore.read("gambling").thenAccept(e -> mc.execute(() -> load(e))));
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            if (dirty) {
                save();
            }
            MoneyStore.flush();
        });
    }

    public static Fair fair() {
        return fair;
    }

    @Nullable
    public static Fair revealed() {
        return revealed;
    }

    public static String seed() {
        return seed;
    }

    public static void seed(String s) {
        seed = s;
        dirty = true;
    }

    public static long chips() {
        return chips;
    }

    public static void refill() {
        chips = CHIPS;
        dirty = true;
    }

    public static void changed() {
        dirty = true;
    }

    // ------------------------------------------------------------------ payments

    private static void onPayment(Payment p, @Nullable PayCommand.Sent click) {
        PayCommand.Purpose purpose = click == null ? PayCommand.Purpose.GENERAL : click.purpose;
        GamblingTable t = Aqua.module(GamblingTable.class);
        if (!p.incoming() && click != null) {
            for (Bet b : List.copyOf(OWED)) {
                if (b.sent == click) {
                    OWED.remove(b);
                    // Only now is the payout real: the wager came in, the payout went out.
                    LEDGER.add(p.time(), b.player, b.amount - b.owed, "Table");
                    dirty = true;
                    return;
                }
            }
            if (WAITING.removeIf(b -> b.sent == click)) {
                dirty = true;
                return;
            }
        }
        if (p.incoming() && t != null && t.isEnabled() && !t.practice.on() && !AuctionHost.live()) {
            WAITING.add(new Bet(p.time(), p.player(), p.amount(), true));
            if (WAITING.size() > BETS) {
                WAITING.removeFirst();
            }
            dirty = true;
            return;
        }
        GamblingProfit g = Aqua.module(GamblingProfit.class);
        if (g != null && g.isEnabled() && g.tagged(p.player())) {
            LEDGER.payment(p, purpose);
            g.check();
            dirty = true;
        }
    }

    /** Adds a wager by hand, for one that was handed over another way. */
    public static Bet manual(String player, long amount) {
        Bet b = new Bet(System.currentTimeMillis(), player, amount, false);
        WAITING.add(b);
        dirty = true;
        return b;
    }

    // ------------------------------------------------------------------ playing

    private static Round play(Game game, int pick, String player, long stake, double edge, boolean practice) {
        int number = ++fair.rounds, result = game.play(fair.secret, seed, number);
        long payout = game.wins(pick, result) ? payout(stake, game.pays(pick, edge)) : 0;
        Round r = new Round(System.currentTimeMillis(), game, pick, result, player, stake, payout, practice, fair.fingerprint, seed, number);
        HISTORY.add(r);
        if (HISTORY.size() > ROUNDS) {
            HISTORY.removeFirst();
        }
        dirty = true;
        return r;
    }

    public static long payout(long stake, int hundredths) {
        return stake > Long.MAX_VALUE / Math.max(1, hundredths) ? stake : stake * hundredths / 100;
    }

    /** A round with play chips. Null without enough of them. */
    @Nullable
    public static Round practice(Game game, int pick, long stake, double edge) {
        if (stake <= 0 || stake > chips) {
            return null;
        }
        Round r = play(game, pick, "You", stake, edge, true);
        chips += r.payout - stake;
        return r;
    }

    /** Plays a waiting wager. A win is only noted as owed; paying it is your click. */
    @Nullable
    public static Round real(Bet b, Game game, int pick, double edge) {
        if (b.asked || !WAITING.remove(b)) {
            return null;
        }
        Round r = play(game, pick, b.player, b.amount, edge, false);
        if (r.won()) {
            b.owed = r.payout;
            OWED.add(b);
        } else {
            LEDGER.add(r.time, b.player, b.amount, "Table");
        }
        return r;
    }

    /** One press, one /pay: the payout of a round. */
    public static void pay(Bet b) {
        PayCommand.Sent s = PayCommand.send(b.player, b.owed, PayCommand.Purpose.TABLE);
        if (s != null) {
            b.sent = s;
            b.asked = true;
            dirty = true;
        }
    }

    /** One press, one /pay: a wager that is not played after all. */
    public static void giveBack(Bet b) {
        PayCommand.Sent s = PayCommand.send(b.player, b.amount, PayCommand.Purpose.REFUND);
        if (s != null) {
            b.sent = s;
            b.asked = true;
            dirty = true;
        }
    }

    /** Takes a wager off the list without paying anything. */
    public static void forget(Bet b) {
        WAITING.remove(b);
        dirty = true;
    }

    /** A payout you made some other way: it counts, but nothing is sent. */
    public static void settled(Bet b) {
        if (OWED.remove(b)) {
            LEDGER.add(System.currentTimeMillis(), b.player, b.amount - b.owed, "Table");
            dirty = true;
        }
    }

    // ------------------------------------------------------------------ fairness

    /** Shows the secret and starts a new one. */
    public static void reveal() {
        revealed = fair;
        fair = Fair.fresh();
        dirty = true;
    }

    /** Works out every remembered round of a revealed secret again; {rounds, how many match}. */
    public static int[] recheck(Fair f) {
        int n = 0, ok = 0;
        for (Round r : HISTORY) {
            if (r.fingerprint.equals(Fair.sha256(f.secret))) {
                n++;
                if (r.game.play(f.secret, r.seed, r.number) == r.result && r.game.wins(r.pick, r.result) == r.won()) {
                    ok++;
                }
            }
        }
        return new int[]{n, ok};
    }

    // ------------------------------------------------------------------ saving

    private static JsonArray bets(List<Bet> list) {
        JsonArray a = new JsonArray();
        for (Bet b : list) {
            JsonObject o = new JsonObject();
            o.addProperty("time", b.time);
            o.addProperty("player", b.player);
            o.addProperty("amount", b.amount);
            o.addProperty("paid", b.paid);
            o.addProperty("asked", b.asked);
            o.addProperty("owed", b.owed);
            a.add(o);
        }
        return a;
    }

    private static void bets(JsonArray a, List<Bet> out) {
        out.clear();
        for (JsonElement e : a) {
            JsonObject o = e.getAsJsonObject();
            Bet b = new Bet(o.get("time").getAsLong(), o.get("player").getAsString(), o.get("amount").getAsLong(), o.get("paid").getAsBoolean());
            b.asked = o.get("asked").getAsBoolean();
            b.owed = o.get("owed").getAsLong();
            out.add(b);
        }
    }

    public static JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.add("ledger", LEDGER.toJson());
        o.add("waiting", bets(WAITING));
        o.add("owed", bets(OWED));
        o.addProperty("chips", chips);
        o.addProperty("secret", fair.secret);
        o.addProperty("rounds", fair.rounds);
        o.addProperty("seed", seed);
        JsonArray a = new JsonArray();
        for (Round r : HISTORY) {
            JsonObject j = new JsonObject();
            j.addProperty("time", r.time);
            j.addProperty("game", r.game.name());
            j.addProperty("pick", r.pick);
            j.addProperty("result", r.result);
            j.addProperty("player", r.player);
            j.addProperty("stake", r.stake);
            j.addProperty("payout", r.payout);
            j.addProperty("practice", r.practice);
            j.addProperty("fingerprint", r.fingerprint);
            j.addProperty("seed", r.seed);
            j.addProperty("number", r.number);
            a.add(j);
        }
        o.add("history", a);
        return o;
    }

    private static void save() {
        dirty = false;
        savedAt = System.currentTimeMillis();
        MoneyStore.write("gambling", toJson());
    }

    public static void load(@Nullable JsonElement e) {
        if (e == null || !e.isJsonObject()) {
            return;
        }
        try {
            JsonObject o = e.getAsJsonObject();
            LEDGER.fromJson(o.getAsJsonObject("ledger"));
            bets(o.getAsJsonArray("waiting"), WAITING);
            bets(o.getAsJsonArray("owed"), OWED);
            chips = Math.max(0, o.get("chips").getAsLong());
            fair = new Fair(o.get("secret").getAsString(), o.get("rounds").getAsInt());
            seed = o.get("seed").getAsString();
            HISTORY.clear();
            for (JsonElement x : o.getAsJsonArray("history")) {
                JsonObject j = x.getAsJsonObject();
                HISTORY.add(new Round(j.get("time").getAsLong(), Game.valueOf(j.get("game").getAsString()), j.get("pick").getAsInt(), j.get("result").getAsInt(),
                        j.get("player").getAsString(), j.get("stake").getAsLong(), j.get("payout").getAsLong(), j.get("practice").getAsBoolean(),
                        j.get("fingerprint").getAsString(), j.get("seed").getAsString(), j.get("number").getAsInt()));
            }
        } catch (RuntimeException ex) {
            Problems.report("The saved gambling log could not be read", ex);
        }
    }

    /** Starts over (used by the in-game tests). */
    public static void clear() {
        LEDGER.reset(0);
        WAITING.clear();
        OWED.clear();
        HISTORY.clear();
        chips = CHIPS;
        fair = Fair.fresh();
        revealed = null;
    }
}
