package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.notify.Notification;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.sound.SoundEvents;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Compares the auctions you look at on the server with your watch list, and tells you when one is cheap. It never buys. */
public final class PriceWatch extends Module {
    private final BoolSetting sound = add(new BoolSetting("sound", "Sound", true));

    /** Auctions already told about. */
    private final Set<String> told = new HashSet<>();

    public PriceWatch() {
        super("price_watch", "Price Watch", "Tells you when an item on your watch list turns up under your price on an auction page you open. It never buys and never opens a page by itself.",
                Category.DONUT, false, "alert", "auction", "watch", "cheap", "deal");
    }

    @Override
    protected void onDisable() {
        told.clear();
    }

    /** New auctions were seen, or the list changed. */
    void seen() {
        if (isEnabled()) {
            for (MarketStore.Watch w : MarketStore.watches()) {
                if (w.on && !w.search.isBlank()) {
                    look(w, Seen.listings(w.search, Market.Sort.LOWEST));
                }
            }
        }
    }

    private void look(MarketStore.Watch w, List<Market.Listing> found) {
        w.checked = found.stream().mapToLong(Market.Listing::seenAt).max().orElse(w.checked);
        w.lowest = 0;
        w.hits = 0;
        Market.Listing best = null;
        int fresh = 0;
        for (Market.Listing l : found) {
            w.lowest = w.lowest == 0 ? l.each() : Math.min(w.lowest, l.each());
            if (l.each() <= w.under) {
                w.hits++;
                if (told.add(l.key())) {
                    fresh++;
                    if (best == null || l.each() < best.each()) {
                        best = l;
                    }
                }
            }
        }
        if (told.size() > 2000) {
            told.clear();
        }
        if (best != null) {
            String more = fresh > 1 ? ", and " + (fresh - 1) + " more" : "";
            Aqua.notifications().push(new Notification(best.goods().label() + " for " + Amount.money(best.each()) + (best.goods().count() > 1 ? " each" : ""),
                    (best.seller().isEmpty() ? "On the auction house" : "Listed by " + best.seller()) + more, Icon.BELL, Notification.Kind.SUCCESS, 9000, null, 1f));
            if (sound.on() && mc.player != null) {
                mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 0.7f, 1.4f);
            }
        }
    }
}
