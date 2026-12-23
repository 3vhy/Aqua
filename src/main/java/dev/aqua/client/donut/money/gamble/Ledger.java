package dev.aqua.client.donut.money.gamble;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aqua.client.donut.money.PayCommand;
import dev.aqua.client.donut.money.Payment;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Wins and losses with real in-game money. Practice chips never get in here. */
public final class Ledger {
    /** @param profit what you gained (positive) or lost (negative) */
    public record Entry(long time, String who, long profit, String how) {}

    /** Money sent to a tagged player that has not been answered by a payout yet. */
    public record Open(long time, String who, long amount) {}

    public record Stats(long profit, int wins, int losses, long bestWin, long worstLoss) {
        public int bets() {
            return wins + losses;
        }

        /** Percent of bets that made money, 0 without bets. */
        public int winRate() {
            return bets() == 0 ? 0 : (int) Math.round(100.0 * wins / bets());
        }
    }

    public static final int LIMIT = 3000;
    /** A bet without a payout for this long is taken as lost. */
    public static final long STALE = 10 * 60_000;

    private final List<Entry> entries = new ArrayList<>();
    private final List<Open> open = new ArrayList<>();
    /** What the oldest entries added up to, once they no longer fit. */
    private long oldProfit, oldBest, oldWorst;
    private int oldWins, oldLosses;
    private int revision;

    public List<Entry> entries() {
        return entries;
    }

    public List<Open> open() {
        return open;
    }

    public int revision() {
        return revision;
    }

    public void add(long time, String who, long profit, String how) {
        entries.add(new Entry(time, who, profit, how));
        while (entries.size() > LIMIT) {
            Entry e = entries.removeFirst();
            oldProfit += e.profit;
            oldBest = Math.max(oldBest, e.profit);
            oldWorst = Math.min(oldWorst, e.profit);
            if (e.profit > 0) {
                oldWins++;
            } else if (e.profit < 0) {
                oldLosses++;
            }
        }
        revision++;
    }

    public void remove(Entry e) {
        entries.remove(e);
        revision++;
    }

    /** Reads a payment with a tagged player: money out opens a bet, money in answers it. */
    public void payment(Payment p, PayCommand.Purpose purpose) {
        if (purpose != PayCommand.Purpose.GENERAL) {
            return;
        }
        Open bet = null;
        for (Open o : open) {
            if (o.who.equalsIgnoreCase(p.player())) {
                bet = o;
            }
        }
        if (bet != null) {
            open.remove(bet);
        }
        if (p.incoming()) {
            add(p.time(), p.player(), p.amount() - (bet == null ? 0 : bet.amount), bet == null ? "Payout" : "Bet");
        } else {
            if (bet != null) {
                // A new bet before any payout: the one before was lost.
                add(p.time(), bet.who, -bet.amount, "Bet");
            }
            open.add(new Open(p.time(), p.player(), p.amount()));
            revision++;
        }
    }

    /** Bets that were never answered become losses. True if anything changed. */
    public boolean settle(long now) {
        boolean any = false;
        for (Open o : List.copyOf(open)) {
            if (now - o.time > STALE) {
                open.remove(o);
                add(o.time, o.who, -o.amount, "Bet");
                any = true;
            }
        }
        return any;
    }

    /** Settles one open bet by hand as lost. */
    public void lost(Open o, long now) {
        if (open.remove(o)) {
            add(now, o.who, -o.amount, "Bet");
        }
    }

    /** Results since a moment; 0 is everything, including entries that no longer fit in the list. */
    public Stats stats(long since) {
        long profit = 0, best = 0, worst = 0;
        int wins = 0, losses = 0;
        if (since <= 0) {
            profit = oldProfit;
            best = oldBest;
            worst = oldWorst;
            wins = oldWins;
            losses = oldLosses;
        }
        for (Entry e : entries) {
            if (e.time < since) {
                continue;
            }
            profit += e.profit;
            best = Math.max(best, e.profit);
            worst = Math.min(worst, e.profit);
            if (e.profit > 0) {
                wins++;
            } else if (e.profit < 0) {
                losses++;
            }
        }
        return new Stats(profit, wins, losses, best, worst);
    }

    /** The running total after each bet since a moment, starting at the total before it (0 for a period). */
    public long[] line(long since) {
        long sum = since <= 0 ? oldProfit : 0;
        List<Long> out = new ArrayList<>();
        out.add(sum);
        for (Entry e : entries) {
            if (e.time >= since) {
                sum += e.profit;
                out.add(sum);
            }
        }
        return out.stream().mapToLong(Long::longValue).toArray();
    }

    /** Forgets everything since a moment (0: everything). */
    public void reset(long since) {
        entries.removeIf(e -> e.time >= since);
        open.removeIf(o -> o.time >= since);
        if (since <= 0) {
            oldProfit = oldBest = oldWorst = 0;
            oldWins = oldLosses = 0;
        }
        revision++;
    }

    JsonObject toJson() {
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray();
        for (Entry e : entries) {
            JsonObject j = new JsonObject();
            j.addProperty("time", e.time);
            j.addProperty("who", e.who);
            j.addProperty("profit", e.profit);
            j.addProperty("how", e.how);
            a.add(j);
        }
        o.add("entries", a);
        JsonArray b = new JsonArray();
        for (Open x : open) {
            JsonObject j = new JsonObject();
            j.addProperty("time", x.time);
            j.addProperty("who", x.who);
            j.addProperty("amount", x.amount);
            b.add(j);
        }
        o.add("open", b);
        for (String[] s : new String[][]{{"profit", Long.toString(oldProfit)}, {"best", Long.toString(oldBest)}, {"worst", Long.toString(oldWorst)},
                {"wins", Integer.toString(oldWins)}, {"losses", Integer.toString(oldLosses)}}) {
            o.addProperty("old_" + s[0], Long.parseLong(s[1]));
        }
        return o;
    }

    void fromJson(@Nullable JsonObject o) {
        entries.clear();
        open.clear();
        oldProfit = oldBest = oldWorst = 0;
        oldWins = oldLosses = 0;
        revision++;
        if (o == null) {
            return;
        }
        for (JsonElement e : o.getAsJsonArray("entries")) {
            JsonObject j = e.getAsJsonObject();
            entries.add(new Entry(j.get("time").getAsLong(), j.get("who").getAsString(), j.get("profit").getAsLong(), j.get("how").getAsString()));
        }
        for (JsonElement e : o.getAsJsonArray("open")) {
            JsonObject j = e.getAsJsonObject();
            open.add(new Open(j.get("time").getAsLong(), j.get("who").getAsString(), j.get("amount").getAsLong()));
        }
        oldProfit = o.get("old_profit").getAsLong();
        oldBest = o.get("old_best").getAsLong();
        oldWorst = o.get("old_worst").getAsLong();
        oldWins = o.get("old_wins").getAsInt();
        oldLosses = o.get("old_losses").getAsInt();
    }
}
