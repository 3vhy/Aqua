package dev.aqua.client.donut.money;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.aqua.client.Aqua;
import dev.aqua.client.donut.money.auction.Auction;
import dev.aqua.client.donut.money.auction.AuctionDisplay;
import dev.aqua.client.donut.money.fx.MoneySound;
import dev.aqua.client.donut.money.ui.MoneyScreen;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryOps;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hosts an auction for one of your items: a clock, bids read from incoming payments, a floating
 * display and a list of refunds. It never takes, gives or pays anything by itself; handing over the
 * item and pressing Refund are yours to do.
 */
public final class AuctionHost extends MoneyModule {
    public final StringSetting min = add(new StringSetting("min", "Minimum bid", "1M", 16));
    public final StringSetting max = add(new StringSetting("max", "Maximum bid", "0", 16)).describe("Bids over this are not accepted. 0 is no maximum");
    public final StringSetting step = add(new StringSetting("step", "Bid step", "100K", 16)).describe("How much a new bid has to add to the last one");
    public final NumberSetting seconds = add(new NumberSetting("seconds", "Duration", 300, 10, 86400, 5).unit("s"));
    public final NumberSetting antiSnipe = add(new NumberSetting("anti_snipe", "Late bid extension", 15, 0, 120, 5).unit("s"))
            .describe("A bid in the last moments sets the clock back to this many seconds. 0 is off");
    public final BoolSetting buyOut = add(new BoolSetting("buy_out", "Sell at the maximum", true)).describe("A bid of exactly the maximum wins at once");
    public final BoolSetting addUp = add(new BoolSetting("add_up", "Payments add up", false))
            .describe("Several payments from one player count together as one bid");
    public final BoolSetting chatBids = add(new BoolSetting("chat_bids", "Bids in chat", false))
            .describe("Also accept \"bid 5m\" written in chat. These are marked as not paid");
    public final StringSetting announcement = add(new StringSetting("announcement", "Announcement", "Auction: {item}! Starts at {min}, steps of {step}, {time} left. Bid with /pay {me} <amount>", 200))
            .describe("Sent once each time you press Announce. {item} {min} {max} {step} {bid} {leader} {time} {me} are filled in");
    public final BoolSetting announceStart = add(new BoolSetting("announce_start", "Announce when I press Start", false));
    public final BoolSetting display = add(new BoolSetting("display", "Floating display", true)).describe("The item, the countdown and the boards in the world. Only you see it");
    public final NumberSetting size = add(new NumberSetting("size", "Display size", 1.0, 0.5, 2.0, 0.1).unit("x")).visibleWhen(display::on);
    public final BoolSetting sound = add(new BoolSetting("sound", "Sound", true));

    private static final Pattern CHAT_BID = Pattern.compile("!?bid\\s+(" + Money.AMOUNT + ")", Pattern.CASE_INSENSITIVE);
    /** A chat line relayed as a system message: optional [ranks], a name, a separator, the bid. */
    private static final Pattern RELAYED = Pattern.compile("(?:\\[[^\\]]{1,20}]\\s*)*<?([.*]?[A-Za-z0-9_]{1,16})>?\\s*[:\u00bb>\u203a]?\\s+!?bid\\s+(" + Money.AMOUNT + ")", Pattern.CASE_INSENSITIVE);

    @Nullable private Auction auction;
    @Nullable private ItemStack stack;
    private JsonArray history = new JsonArray();
    private int savedRevision = -1;
    private long savedAt;
    private int lastTick = -1;
    private long finaleAt = -1;

    public AuctionHost() {
        super("auction_host", "Auction Host", "Auction an item: it floats and spins with a big countdown, and payments become bids.", MoneyScreen.Tab.AUCTION, false,
                "auction", "bid", "sell", "donut", "countdown", "timer");
        Payments.wantedWhile(() -> auction != null);
        Payments.listen(this::onPayment);
        Payments.listenLines(line -> {
            Matcher m = RELAYED.matcher(line);
            if (chatBids.on() && m.matches()) {
                chatBid(m.group(1), m.group(2));
            }
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> {
            if (chatBids.on() && sender != null && signed != null) {
                Matcher m = CHAT_BID.matcher(signed.getSignedContent().strip());
                if (m.matches()) {
                    chatBid(sender.name(), m.group(1));
                }
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> clock());
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(this::leave));
        ClientLifecycleEvents.CLIENT_STARTED.register(c -> MoneyStore.read("auction").thenAccept(e -> c.execute(() -> load(e))));
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> {
            leave();
            MoneyStore.flush();
        });
        AuctionDisplay.init(this);
    }

    @Nullable
    public Auction auction() {
        return auction;
    }

    /** Whether an auction is taking bids here, so payments are bids and nothing else. */
    public static boolean live() {
        AuctionHost h = Aqua.module(AuctionHost.class);
        return h != null && h.here() && h.auction.open();
    }

    /** The item being auctioned; empty until the world it was saved in is loaded. */
    public ItemStack stack() {
        if (stack == null && auction != null && auction.item != null && mc.world != null) {
            stack = ItemStack.CODEC.parse(RegistryOps.of(JsonOps.INSTANCE, mc.world.getRegistryManager()), auction.item).result().orElse(ItemStack.EMPTY);
        }
        return stack == null ? ItemStack.EMPTY : stack;
    }

    /** Finished auctions, oldest first: {title, winner, amount, bids, time}. */
    public JsonArray history() {
        return history;
    }

    /** Seconds since the auction ended, for the finale; -1 while there is none. */
    public float finale() {
        return finaleAt < 0 ? -1 : (System.currentTimeMillis() - finaleAt) / 1000f;
    }

    /** Whether the auction belongs to the place you are in now. */
    public boolean here() {
        return auction != null && mc.world != null && auction.server.equals(Payments.server());
    }

    // ------------------------------------------------------------------ what you press

    /** Why the auction cannot start, or null. */
    @Nullable
    public String problem(ItemStack item) {
        long lo = Money.parse(min.get()), hi = Money.orZero(max.get());
        if (item.isEmpty()) {
            return "Choose an item first";
        }
        if (lo <= 0) {
            return "The minimum bid is not an amount";
        }
        if (Money.parse(step.get()) <= 0) {
            return "The bid step is not an amount";
        }
        if (Money.parse(max.get()) < 0 && !max.get().isBlank()) {
            return "The maximum bid is not an amount";
        }
        return hi > 0 && hi < lo ? "The maximum is under the minimum" : null;
    }

    public void start(ItemStack item, String title) {
        if (mc.world == null || mc.player == null || problem(item) != null || auction != null && auction.open()) {
            return;
        }
        long now = System.currentTimeMillis();
        String name = title.isBlank() ? item.getName().getString() : title.strip();
        auction = new Auction(name, Money.parse(min.get()), Money.orZero(max.get()), Money.parse(step.get()), buyOut.on(), addUp.on(), antiSnipe.i(), seconds.i() * 1000L, now);
        stack = item.copy();
        auction.item = ItemStack.CODEC.encodeStart(RegistryOps.of(JsonOps.INSTANCE, mc.world.getRegistryManager()), stack).result().orElse(null);
        auction.server = Payments.server();
        finaleAt = -1;
        lastTick = -1;
        moveHere();
        if (!isEnabled()) {
            super.setEnabled(true, false);
        }
        if (announceStart.on()) {
            announce();
        }
    }

    /** Puts the display on the ground a few steps in front of you. */
    public void moveHere() {
        if (auction == null || mc.world == null || mc.player == null) {
            return;
        }
        Vec3d eye = mc.player.getEyePos();
        double yaw = Math.toRadians(mc.player.getYaw());
        Vec3d dir = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        double want = 5.2 * size.d();
        HitResult wall = mc.world.raycast(new RaycastContext(eye, eye.add(dir.multiply(want)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        double d = wall.getType() == HitResult.Type.MISS ? want : Math.max(1.6, wall.getPos().distanceTo(eye) - 1);
        Vec3d p = eye.add(dir.multiply(d));
        HitResult floor = mc.world.raycast(new RaycastContext(p, p.add(0, -12, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, mc.player));
        double y = floor.getType() == HitResult.Type.MISS ? mc.player.getY() : floor.getPos().y;
        auction.place = new double[]{p.x, y, p.z};
        auction.world = mc.world.getRegistryKey().getValue().toString();
        save();
    }

    /** The message one press of Announce sends. */
    public String announcementText() {
        Auction a = auction;
        if (a == null) {
            return "";
        }
        Auction.Bid l = a.leader();
        String s = announcement.get().replace("{item}", a.title).replace("{min}", Money.brief(a.min)).replace("{max}", a.max > 0 ? Money.brief(a.max) : "no maximum")
                .replace("{step}", Money.brief(a.step)).replace("{bid}", l == null ? "none" : Money.brief(l.amount)).replace("{leader}", l == null ? "nobody" : l.player)
                .replace("{time}", Auction.clock(a.remaining(System.currentTimeMillis()))).replace("{me}", mc.getSession().getUsername());
        s = s.replaceAll("[\\p{Cntrl}\u00a7]", " ").strip();
        while (s.startsWith("/")) {
            s = s.substring(1);
        }
        return s.length() > 256 ? s.substring(0, 256) : s;
    }

    /** Sends one chat message. */
    public void announce() {
        String s = announcementText();
        if (mc.getNetworkHandler() != null && !s.isBlank()) {
            mc.getNetworkHandler().sendChatMessage(s);
        }
    }

    public void pause() {
        if (auction != null) {
            if (auction.state == Auction.State.PAUSED) {
                auction.resume(System.currentTimeMillis());
            } else {
                auction.pause(false, System.currentTimeMillis());
            }
            save();
        }
    }

    public void addTime(int s) {
        if (auction != null && auction.open()) {
            auction.addTime(s * 1000L);
            save();
        }
    }

    /** Ends it now: sold to whoever leads. */
    public void endNow() {
        if (auction != null && auction.open()) {
            auction.finish(auction.leader() != null ? Auction.State.SOLD : Auction.State.UNSOLD, System.currentTimeMillis());
            ended();
        }
    }

    public void cancel() {
        if (auction != null && auction.open()) {
            auction.finish(Auction.State.CANCELLED, System.currentTimeMillis());
            save();
        }
    }

    /** Puts a finished auction away. Refunds still open would be lost from view, so the page asks first. */
    public void done() {
        if (auction != null && !auction.open()) {
            auction = null;
            stack = null;
            finaleAt = -1;
            save();
        }
    }

    public Auction.Bid manual(String player, long amount) {
        Auction.Bid b = auction.bid(player, amount, Auction.Source.MANUAL, System.currentTimeMillis());
        after(b);
        return b;
    }

    /** One press, one /pay. */
    public void refund(Auction.Refund r) {
        PayCommand.Sent s = PayCommand.send(r.player(), r.amount(), PayCommand.Purpose.REFUND);
        if (s != null && auction != null) {
            auction.refundClicked(r, s);
            save();
        }
    }

    // ------------------------------------------------------------------ what happens

    private void onPayment(Payment p, @Nullable PayCommand.Sent click) {
        Auction a = auction;
        if (a == null || !here()) {
            return;
        }
        if (!p.incoming()) {
            if (click != null && a.confirmed(click)) {
                save();
            }
            return;
        }
        long now = System.currentTimeMillis();
        // For a moment after the end a payment is most likely a bid that came too late.
        if (a.open() || now - a.endedAt < 20_000) {
            after(a.bid(p.player(), p.amount(), Auction.Source.PAYMENT, now));
        }
    }

    private void chatBid(String player, String amount) {
        long v = Money.parse(amount);
        if (auction != null && here() && auction.state == Auction.State.RUNNING && v > 0) {
            after(auction.bid(player, v, Auction.Source.CHAT, System.currentTimeMillis()));
        }
    }

    private void after(Auction.Bid b) {
        if (b.status == Auction.Status.LEADING) {
            play(MoneySound.BID);
        }
        if (auction.state == Auction.State.SOLD && finaleAt < 0) {
            ended();
        } else {
            save();
        }
    }

    private void play(MoneySound s) {
        if (sound.on()) {
            s.ui(1f);
        }
    }

    private void ended() {
        finaleAt = System.currentTimeMillis();
        Auction.Bid w = auction.state == Auction.State.SOLD ? auction.leader() : null;
        JsonObject o = new JsonObject();
        o.addProperty("title", auction.title);
        o.addProperty("winner", w == null ? "" : w.player);
        o.addProperty("amount", w == null ? 0 : w.amount);
        o.addProperty("bids", auction.bids.size());
        o.addProperty("time", finaleAt);
        history.add(o);
        while (history.size() > 100) {
            history.remove(0);
        }
        MoneySound.GAVEL.samples();
        save();
    }

    private boolean struck;

    private void clock() {
        Auction a = auction;
        if (a == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (mc.world != null && a.away && here() && a.state == Auction.State.PAUSED) {
            a.resume(now);
            save();
            if (Aqua.notifications() != null) {
                Aqua.notifications().info("Auction carries on", a.title + ", " + Auction.clock(a.remaining(now)) + " left");
            }
        }
        if (a.tick(now)) {
            ended();
        }
        float f = finale();
        if (f >= AuctionDisplay.STRIKE && f < 3 && !struck && a.state == Auction.State.SOLD) {
            play(MoneySound.GAVEL);
            struck = true;
        } else if (f < 0) {
            struck = false;
        }
        int s = a.state == Auction.State.RUNNING ? (int) ((a.remaining(now) + 999) / 1000) : -1;
        if (s != lastTick) {
            lastTick = s;
            if (s > 0 && s <= 10) {
                play(MoneySound.TICK);
            }
        }
        // Bids are saved at once; the clock every few seconds, so a crash loses almost nothing.
        if (a.revision() != savedRevision || a.state == Auction.State.RUNNING && now - savedAt > 5000) {
            save();
        }
    }

    private void leave() {
        if (auction != null) {
            auction.pause(true, System.currentTimeMillis());
            save();
        }
    }

    // ------------------------------------------------------------------ saving

    private void save() {
        savedAt = System.currentTimeMillis();
        savedRevision = auction == null ? -1 : auction.revision();
        MoneyStore.write("auction", toJson());
    }

    JsonObject toJson() {
        JsonObject o = new JsonObject();
        if (auction != null) {
            o.add("auction", auction.toJson(System.currentTimeMillis()));
        }
        o.add("history", history);
        return o;
    }

    /** Takes over a saved state (at the start of the game, and in the tests). */
    public void load(@Nullable JsonElement e) {
        if (e == null || !e.isJsonObject()) {
            return;
        }
        try {
            JsonObject o = e.getAsJsonObject();
            if (o.has("history")) {
                history = o.getAsJsonArray("history");
            }
            auction = o.has("auction") ? Auction.fromJson(o.getAsJsonObject("auction")) : null;
            stack = null;
            finaleAt = -1;
        } catch (RuntimeException ex) {
            Problems.report("The saved auction could not be read", ex);
        }
    }

    /** What would be on disk now (used by the tests to restart from it). */
    public JsonObject saved() {
        return toJson().deepCopy();
    }
}
