package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.notify.Notification;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.sound.SoundEvents;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Looks up the watched items on the API, one at a time, and tells you when one is cheap. It never buys. */
public final class PriceWatch extends Module {
    private final NumberSetting every = add(new NumberSetting("every", "Check each item every", 60, 30, 600, 10));
    private final BoolSetting sound = add(new BoolSetting("sound", "Sound", true));
    private final BoolSetting onlyDonut = add(new BoolSetting("only_donut", "Only on Donut SMP", true));

    /** Auctions already told about. */
    private final Set<String> told = new HashSet<>();
    private int next;
    private long nextAt;
    private long freshAt;
    private MarketStore.Watch asking;

    public PriceWatch() {
        super("price_watch", "Price Watch", "Tells you when an item on your watch list is auctioned under your price. Asks api.donutsmp.net with your key; never buys.",
                Category.DONUT, false, "alert", "auction", "watch", "cheap", "deal");
        every.unit("s");
        onlyDonut.describe("Off: also checks while you play elsewhere");
    }

    @Override
    protected void onDisable() {
        told.clear();
        asking = null;
    }

    @Override
    public void onTick() {
        long now = System.currentTimeMillis();
        List<MarketStore.Watch> all = MarketStore.watches().stream().filter(w -> w.on && !w.search.isBlank()).toList();
        if (all.isEmpty() || !ApiKey.present() || mc.world == null || onlyDonut.on() && !DonutLink.here()) {
            return;
        }
        if (asking != null) {
            DonutApi.Slot<List<Market.Listing>> s = DonutApi.get().auctions(asking.search, DonutApi.Sort.LOWEST, 1);
            if (s.loading()) {
                return;
            }
            if (s.value() != null && s.problem() == null) {
                look(asking, s.value(), s.at());
            }
            asking = null;
            return;
        }
        // A new item is looked up straight away, the others in turn.
        MarketStore.Watch fresh = all.stream().filter(w -> w.checked == 0).findFirst().orElse(null);
        if (now >= nextAt || fresh != null && now >= freshAt) {
            asking = fresh != null ? fresh : all.get(next++ % all.size());
            freshAt = now + 3000;
            nextAt = now + Math.max(3000, (long) (every.d() * 1000 / all.size()));
            DonutApi.get().auctions(asking.search, DonutApi.Sort.LOWEST, 1);
        }
    }

    private void look(MarketStore.Watch w, List<Market.Listing> found, long at) {
        w.checked = at;
        w.lowest = 0;
        w.hits = 0;
        Market.Listing best = null;
        int fresh = 0;
        for (Market.Listing l : found) {
            if (!l.goods().matches(w.search)) {
                continue;
            }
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
                    "Listed by " + best.seller() + more, Icon.BELL, Notification.Kind.SUCCESS, 9000, null, 1f));
            if (sound.on() && mc.player != null) {
                mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 0.7f, 1.4f);
            }
        }
    }
}
