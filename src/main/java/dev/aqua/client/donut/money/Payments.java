package dev.aqua.client.donut.money;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aqua.client.Aqua;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * The payment log. Listens to the server's system messages (never to player chat), keeps every
 * payment the reader accepts and tells the auction, the gambling tracker and the effects about it.
 */
public final class Payments {
    private Payments() {}

    /** Payments kept on disk; the oldest go first. */
    public static final int LIMIT = 5000;

    private static final List<Payment> LOG = new ArrayList<>();
    private static final List<BiConsumer<Payment, PayCommand.Sent>> LISTENERS = new ArrayList<>();
    private static final List<java.util.function.BooleanSupplier> WANTED = new ArrayList<>();
    private static final List<java.util.function.Consumer<String>> LINES = new ArrayList<>();
    private static final PaymentReader IN = new PaymentReader();
    private static final PaymentReader OUT = new PaymentReader();
    private static long sessionStart = System.currentTimeMillis();
    private static boolean dirty;
    private static long lastSave;
    private static boolean ready;
    private static String lastText = "";
    private static long lastTextAt;
    private static boolean lastOverlay;
    private static int revision;

    /** Registers the listeners; called once when the modules are made. */
    public static void init() {
        if (ready) {
            return;
        }
        ready = true;
        // Before other mods get to change or hide the line (chat timestamps, filters).
        Identifier early = Identifier.of("aqua", "payments");
        ClientReceiveMessageEvents.ALLOW_GAME.addPhaseOrdering(early, Event.DEFAULT_PHASE);
        ClientReceiveMessageEvents.ALLOW_GAME.register(early, (message, overlay) -> {
            try {
                onSystemMessage(message, overlay);
            } catch (RuntimeException e) {
                Problems.report("Payments could not read a server message", e);
            }
            return true;
        });
        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> sessionStart = System.currentTimeMillis());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (dirty && System.currentTimeMillis() - lastSave > 3000) {
                save();
            }
        });
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> MoneyStore.read("payments").thenAccept(e -> mc.execute(() -> load(e))));
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            if (dirty) {
                save();
            }
            MoneyStore.flush();
        });
    }

    /** Hears every accepted payment, with the click it confirms when it is one of yours. */
    public static void listen(BiConsumer<Payment, PayCommand.Sent> listener) {
        LISTENERS.add(listener);
    }

    /** Something other than a money module that needs payments while it says so. */
    public static void wantedWhile(java.util.function.BooleanSupplier b) {
        WANTED.add(b);
    }

    /** Hears system lines that are not payments (for chat bids on servers that send chat that way). */
    public static void listenLines(java.util.function.Consumer<String> l) {
        LINES.add(l);
    }

    static void patterns(List<String> in, List<String> out) {
        IN.compile(in);
        OUT.compile(out);
    }

    /** Whether any money feature is on; with all of them off no message is looked at. */
    private static boolean wanted() {
        for (MoneyModule m : MoneyModule.ALL) {
            if (m.isEnabled()) {
                return true;
            }
        }
        for (java.util.function.BooleanSupplier b : WANTED) {
            if (b.getAsBoolean()) {
                return true;
            }
        }
        return false;
    }

    static void onSystemMessage(Text message, boolean overlay) {
        if (!wanted()) {
            return;
        }
        PaymentsModule settings = Aqua.module(PaymentsModule.class);
        if (overlay && (settings == null || !settings.actionBar.on())) {
            return;
        }
        String line = Formatting.strip(message.getString());
        if (line == null || line.isBlank()) {
            return;
        }
        boolean incoming = true;
        PaymentReader.Hit hit = IN.read(line);
        if (hit == null) {
            hit = OUT.read(line);
            incoming = false;
        }
        long now = System.currentTimeMillis();
        if (hit == null) {
            for (java.util.function.Consumer<String> l : LINES) {
                l.accept(line.strip());
            }
            return;
        }
        // The same line in chat and in the action bar is one payment.
        if (overlay != lastOverlay && line.strip().equals(lastText) && now - lastTextAt < 1500) {
            return;
        }
        lastText = line.strip();
        lastTextAt = now;
        lastOverlay = overlay;
        if (settings != null && settings.knownOnly.on() && entry(hit.player()) == null) {
            return;
        }
        accept(new Payment(now, properName(hit.player()), hit.amount(), incoming, server()));
    }

    private static void accept(Payment p) {
        LOG.add(p);
        if (LOG.size() > LIMIT) {
            LOG.subList(0, LOG.size() - LIMIT).clear();
        }
        changed();
        PayCommand.Sent click = p.incoming() ? null : PayCommand.confirm(p.player(), p.amount());
        for (BiConsumer<Payment, PayCommand.Sent> l : LISTENERS) {
            try {
                l.accept(p, click);
            } catch (RuntimeException e) {
                Problems.report("A payment could not be passed on", e);
            }
        }
    }

    // ------------------------------------------------------------------ reading the log

    /** Oldest first. */
    public static List<Payment> all() {
        return Collections.unmodifiableList(LOG);
    }

    /** Changes whenever the log does, so views can cache what they show. */
    public static int revision() {
        return revision;
    }

    public static long sessionStart() {
        return sessionStart;
    }

    public static long todayStart() {
        return LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /** {received, sent} since a moment. */
    public static long[] totals(long since) {
        long in = 0, out = 0;
        for (int i = LOG.size() - 1; i >= 0; i--) {
            Payment p = LOG.get(i);
            if (p.time() < since) {
                break;
            }
            if (p.incoming()) {
                in += p.amount();
            } else {
                out += p.amount();
            }
        }
        return new long[]{in, out};
    }

    public static void clear() {
        LOG.clear();
        changed();
    }

    private static void changed() {
        dirty = true;
        revision++;
    }

    // ------------------------------------------------------------------ players and servers

    public static String server() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address.toLowerCase(java.util.Locale.ROOT) : "singleplayer";
    }

    @Nullable
    public static PlayerListEntry entry(String name) {
        var h = MinecraftClient.getInstance().getNetworkHandler();
        if (h == null) {
            return null;
        }
        for (PlayerListEntry e : h.getPlayerList()) {
            if (e.getProfile().name().equalsIgnoreCase(name)) {
                return e;
            }
        }
        return null;
    }

    private static String properName(String name) {
        PlayerListEntry e = entry(name);
        return e != null ? e.getProfile().name() : name;
    }

    // ------------------------------------------------------------------ disk

    private static void load(@Nullable JsonElement e) {
        if (e == null || !e.isJsonArray()) {
            return;
        }
        List<Payment> old = new ArrayList<>();
        for (JsonElement x : e.getAsJsonArray()) {
            try {
                JsonObject o = x.getAsJsonObject();
                long amount = o.get("amount").getAsLong();
                String player = o.get("player").getAsString();
                if (amount > 0 && PayCommand.validName(player)) {
                    old.add(new Payment(o.get("time").getAsLong(), player, amount, o.get("in").getAsBoolean(), o.get("server").getAsString()));
                }
            } catch (RuntimeException ignored) {
                // A line that is not a payment is left out.
            }
        }
        LOG.addAll(0, old);
        revision++;
    }

    private static void save() {
        dirty = false;
        lastSave = System.currentTimeMillis();
        JsonArray a = new JsonArray();
        for (Payment p : LOG) {
            JsonObject o = new JsonObject();
            o.addProperty("time", p.time());
            o.addProperty("player", p.player());
            o.addProperty("amount", p.amount());
            o.addProperty("in", p.incoming());
            o.addProperty("server", p.server());
            a.add(o);
        }
        MoneyStore.write("payments", a);
    }
}
