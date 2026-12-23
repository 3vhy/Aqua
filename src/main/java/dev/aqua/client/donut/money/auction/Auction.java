package dev.aqua.client.donut.money.auction;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aqua.client.donut.money.PayCommand;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One auction: its rules, the clock and every bid. Knows nothing about the game or the screen. */
public final class Auction {
    public enum State { RUNNING, PAUSED, SOLD, UNSOLD, CANCELLED }

    public enum Status {
        LEADING("Leading"), OUTBID("Outbid"), RAISED("Raised"), UNDER("Too low"), OVER("Over the maximum"), LATE("Not running");

        public final String label;

        Status(String label) {
            this.label = label;
        }
    }

    public enum Source { PAYMENT, CHAT, MANUAL }

    public static final class Bid {
        public final long time;
        public final String player;
        public final long amount;
        public final Source source;
        public Status status;
        /** Money of this player that is held for this bid; 0 for chat and manual bids. */
        public long held;
        /** The refund that was clicked for it, if any. */
        @Nullable public PayCommand.Sent refund;
        public boolean refunded;
        /** A refund was clicked at some point, even before a restart. */
        public boolean asked;

        Bid(long time, String player, long amount, Source source, Status status, long held) {
            this.time = time;
            this.player = player;
            this.amount = amount;
            this.source = source;
            this.status = status;
            this.held = held;
        }
    }

    /** What one player can be given back, with one click. */
    public record Refund(String player, long amount, String why, List<Bid> bids) {}

    /** More bids than this are not kept; the oldest settled ones go first. */
    private static final int LIMIT = 400;

    public final String title;
    public final long min, max, step;
    public final boolean buyOut, addUp;
    /** Seconds the clock is set back to when a bid comes in later than that; 0 is off. */
    public final int antiSnipe;
    /** The item, saved in the game's own format. */
    @Nullable public JsonElement item;
    /** Where the display stands: {x, y, z}, and the world it stands in. */
    public double[] place = {0, 0, 0};
    public String world = "", server = "";
    public State state = State.RUNNING;
    /** Paused because you left, not because you pressed Pause: carries on when you are back. */
    public boolean away;
    public long endsAt, left, endedAt;
    public int extended;
    public final List<Bid> bids = new ArrayList<>();
    private int revision;

    public Auction(String title, long min, long max, long step, boolean buyOut, boolean addUp, int antiSnipe, long millis, long now) {
        this.title = title;
        this.min = Math.max(1, min);
        this.max = max > 0 ? Math.max(this.min, max) : 0;
        this.step = Math.max(1, step);
        this.buyOut = buyOut && this.max > 0;
        this.addUp = addUp;
        this.antiSnipe = antiSnipe;
        this.endsAt = now + millis;
    }

    /** Running or paused: the clock still matters. */
    public boolean open() {
        return state == State.RUNNING || state == State.PAUSED;
    }

    public long remaining(long now) {
        return state == State.RUNNING ? Math.max(0, endsAt - now) : state == State.PAUSED ? left : 0;
    }

    @Nullable
    public Bid leader() {
        for (int i = bids.size() - 1; i >= 0; i--) {
            if (bids.get(i).status == Status.LEADING) {
                return bids.get(i);
            }
        }
        return null;
    }

    /** The smallest bid that would lead now. */
    public long next() {
        Bid l = leader();
        if (l == null) {
            return min;
        }
        long n = l.amount + step;
        return max > 0 && l.amount < max ? Math.min(n, max) : n;
    }

    public int revision() {
        return revision;
    }

    /** Takes a bid; the result says what became of it. */
    public Bid bid(String player, long amount, Source source, long now) {
        long held = source == Source.PAYMENT ? amount : 0, total = amount;
        List<Bid> before = new ArrayList<>();
        if (addUp && source == Source.PAYMENT) {
            for (Bid b : bids) {
                if (b.held > 0 && !b.asked && !b.refunded && b.player.equalsIgnoreCase(player) && b.status != Status.LATE) {
                    before.add(b);
                    total += b.held;
                }
            }
        }
        Status s;
        Bid lead = leader();
        if (state != State.RUNNING || now >= endsAt) {
            s = Status.LATE;
        } else if (max > 0 && total > max) {
            s = Status.OVER;
        } else if (total < next()) {
            s = Status.UNDER;
        } else {
            s = Status.LEADING;
        }
        if (s == Status.LATE || s == Status.OVER) {
            // Not part of the bid: this payment stands on its own and can go straight back.
            total = amount;
            before.clear();
        }
        for (Bid b : before) {
            held += b.held;
            b.held = 0;
            b.status = Status.RAISED;
        }
        Bid bid = new Bid(now, player, total, source, s, held);
        if (s == Status.LEADING) {
            if (lead != null && lead.status == Status.LEADING) {
                lead.status = lead.player.equalsIgnoreCase(player) ? Status.RAISED : Status.OUTBID;
            }
            if (antiSnipe > 0 && endsAt - now < antiSnipe * 1000L) {
                endsAt = now + antiSnipe * 1000L;
                extended++;
            }
        }
        bids.add(bid);
        for (int i = 0; bids.size() > LIMIT && i < bids.size(); ) {
            Bid b = bids.get(i);
            if (b.status != Status.LEADING && (b.held == 0 || b.refunded)) {
                bids.remove(i);
            } else {
                i++;
            }
        }
        if (s == Status.LEADING && buyOut && total >= max) {
            finish(State.SOLD, now);
        }
        revision++;
        return bid;
    }

    /** Ends the auction when its time is up; true at that moment. */
    public boolean tick(long now) {
        if (state == State.RUNNING && now >= endsAt) {
            finish(leader() != null ? State.SOLD : State.UNSOLD, now);
            return true;
        }
        return false;
    }

    public void finish(State s, long now) {
        if (open()) {
            state = s;
            endedAt = now;
            away = false;
            revision++;
        }
    }

    public void pause(boolean left, long now) {
        if (state == State.RUNNING) {
            this.left = Math.max(1000, endsAt - now);
            state = State.PAUSED;
            away = left;
            revision++;
        }
    }

    public void resume(long now) {
        if (state == State.PAUSED) {
            endsAt = now + left;
            state = State.RUNNING;
            away = false;
            revision++;
        }
    }

    public void addTime(long millis) {
        if (state == State.RUNNING) {
            endsAt += millis;
        } else if (state == State.PAUSED) {
            left += millis;
        }
        revision++;
    }

    /** Everyone who has money coming back: all paid bids except the one that leads or won. */
    public List<Refund> refunds() {
        Map<String, List<Bid>> by = new LinkedHashMap<>();
        for (Bid b : bids) {
            boolean keeps = b.status == Status.LEADING && state != State.UNSOLD && state != State.CANCELLED;
            if (b.held > 0 && !b.refunded && !keeps) {
                by.computeIfAbsent(b.player.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(b);
            }
        }
        List<Refund> out = new ArrayList<>();
        for (List<Bid> l : by.values()) {
            // A refund that was already clicked stays a row of its own, so it can never be paid twice by adding to it.
            for (int sent = 0; sent < 2; sent++) {
                long sum = 0;
                List<Bid> part = new ArrayList<>();
                for (Bid b : l) {
                    if (b.asked == (sent == 1)) {
                        part.add(b);
                        sum += b.held;
                    }
                }
                if (!part.isEmpty()) {
                    Status s = part.getLast().status;
                    out.add(new Refund(part.getFirst().player, sum, s == Status.LEADING ? "Auction cancelled" : s.label, part));
                }
            }
        }
        return out;
    }

    public void refundClicked(Refund r, PayCommand.Sent sent) {
        for (Bid b : r.bids) {
            b.refund = sent;
            b.asked = true;
        }
        revision++;
    }

    /** The server confirmed a payment: the refund it belongs to is done. */
    public boolean confirmed(PayCommand.Sent sent) {
        boolean any = false;
        for (Bid b : bids) {
            if (b.refund == sent && !b.refunded) {
                b.refunded = true;
                any = true;
            }
        }
        if (any) {
            revision++;
        }
        return any;
    }

    // ------------------------------------------------------------------ saving

    public JsonObject toJson(long now) {
        JsonObject o = new JsonObject();
        o.addProperty("title", title);
        o.addProperty("min", min);
        o.addProperty("max", max);
        o.addProperty("step", step);
        o.addProperty("buy_out", buyOut);
        o.addProperty("add_up", addUp);
        o.addProperty("anti_snipe", antiSnipe);
        o.addProperty("state", state.name());
        o.addProperty("away", away);
        o.addProperty("left", remaining(now));
        o.addProperty("ended", endedAt);
        o.addProperty("extended", extended);
        o.addProperty("world", world);
        o.addProperty("server", server);
        JsonArray p = new JsonArray();
        for (double d : place) {
            p.add(d);
        }
        o.add("place", p);
        if (item != null) {
            o.add("item", item);
        }
        JsonArray a = new JsonArray();
        for (Bid b : bids) {
            JsonObject j = new JsonObject();
            j.addProperty("time", b.time);
            j.addProperty("player", b.player);
            j.addProperty("amount", b.amount);
            j.addProperty("source", b.source.name());
            j.addProperty("status", b.status.name());
            j.addProperty("held", b.held);
            j.addProperty("refunded", b.refunded);
            j.addProperty("asked", b.asked);
            a.add(j);
        }
        o.add("bids", a);
        return o;
    }

    /** A saved auction. One that was running comes back paused, with the time it had left. */
    public static Auction fromJson(JsonObject o) {
        Auction a = new Auction(o.get("title").getAsString(), o.get("min").getAsLong(), o.get("max").getAsLong(), o.get("step").getAsLong(),
                o.get("buy_out").getAsBoolean(), o.get("add_up").getAsBoolean(), o.get("anti_snipe").getAsInt(), 0, 0);
        a.state = State.valueOf(o.get("state").getAsString());
        a.away = o.get("away").getAsBoolean();
        a.left = Math.max(1000, o.get("left").getAsLong());
        if (a.state == State.RUNNING) {
            a.state = State.PAUSED;
            a.away = true;
        }
        a.endedAt = o.get("ended").getAsLong();
        a.extended = o.get("extended").getAsInt();
        a.world = o.get("world").getAsString();
        a.server = o.get("server").getAsString();
        JsonArray p = o.getAsJsonArray("place");
        a.place = new double[]{p.get(0).getAsDouble(), p.get(1).getAsDouble(), p.get(2).getAsDouble()};
        a.item = o.get("item");
        for (JsonElement e : o.getAsJsonArray("bids")) {
            JsonObject j = e.getAsJsonObject();
            Bid b = new Bid(j.get("time").getAsLong(), j.get("player").getAsString(), j.get("amount").getAsLong(), Source.valueOf(j.get("source").getAsString()),
                    Status.valueOf(j.get("status").getAsString()), j.get("held").getAsLong());
            b.refunded = j.get("refunded").getAsBoolean();
            b.asked = j.get("asked").getAsBoolean();
            a.bids.add(b);
        }
        return a;
    }

    /** "4:59", "1:02:03". */
    public static String clock(long millis) {
        long s = (millis + 999) / 1000;
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
}
