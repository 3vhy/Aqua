package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What just came into your inventory: {@code +12 Cobblestone 76}, newest first, gathered into one
 * line while more of it comes in. Read from your own inventory, so it is right on every server.
 * Moving things about in a chest or crafting table is not logged.
 */
public final class PickupLogWidget extends HudWidget {
    private final NumberSetting seconds = add(new NumberSetting("seconds", "Shown for", 4, 1, 15, 1).unit("s"));
    private final NumberSetting lines = add(new NumberSetting("lines", "Lines", 5, 1, 10, 1));
    private final BoolSetting losses = add(new BoolSetting("losses", "Items used or dropped", false).describe("Also show what leaves your inventory"));
    private final BoolSetting totals = add(new BoolSetting("totals", "Total carried", true).describe("How many you have now, at the end of the line"));

    private static final float ROW = 32f;
    private static final float GAP = 5f;
    private static final float ICON = 22f;

    private record Key(net.minecraft.item.Item item, String name) {}

    private static final class Line {
        final Key key;
        final ItemStack icon;
        final Anim shown = new Anim(0f, 200f);
        int change;
        int total;
        long at = System.currentTimeMillis();

        Line(Key key, ItemStack icon, int change, int total) {
            this.key = key;
            this.icon = icon;
            this.change = change;
            this.total = total;
        }
    }

    private Map<Key, Integer> before;
    private final Map<Key, ItemStack> icons = new HashMap<>();
    private int worldTicks;
    private Object world;
    private final List<Line> log = new ArrayList<>();
    private static final List<Line> SAMPLE = List.of(new Line(new Key(Items.COBBLESTONE, "Cobblestone"), new ItemStack(Items.COBBLESTONE), 12, 76),
            new Line(new Key(Items.OAK_LOG, "Oak Log"), new ItemStack(Items.OAK_LOG), 3, 19));

    public PickupLogWidget() {
        super("pickup_log", "Pickup Log", "Lists the items you pick up.", Icon.IMPORT, false, Anchor.MIDDLE_RIGHT, -10, 90,
                "items", "loot", "pick up", "item log", "collected");
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.world == null) {
            before = null;
            return;
        }
        if (world != mc.world) {
            world = mc.world;
            before = null;
            worldTicks = 0;
        }
        long now = System.currentTimeMillis();
        log.removeIf(l -> now - l.at > seconds.f() * 1000 + 400);
        Map<Key, Integer> have = new HashMap<>();
        icons.clear();
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            count(have, inv.getStack(i));
        }
        count(have, mc.player.currentScreenHandler.getCursorStack());
        // The server fills the inventory just after you join: that is not a pickup.
        boolean quiet = before == null || worldTicks++ < 20 || mc.currentScreen instanceof HandledScreen<?> || mc.player.isCreative();
        if (!quiet && !have.equals(before)) {
            for (var e : have.entrySet()) {
                change(e.getKey(), e.getValue() - before.getOrDefault(e.getKey(), 0), e.getValue());
            }
            if (losses.on()) {
                for (var e : before.entrySet()) {
                    if (!have.containsKey(e.getKey())) {
                        change(e.getKey(), -e.getValue(), 0);
                    }
                }
            }
        }
        before = have;
    }

    private void count(Map<Key, Integer> have, ItemStack st) {
        if (!st.isEmpty()) {
            Key k = new Key(st.getItem(), st.getName().getString());
            have.merge(k, st.getCount(), Integer::sum);
            icons.putIfAbsent(k, st);
        }
    }

    private void change(Key k, int by, int total) {
        if (by == 0 || by < 0 && !losses.on()) {
            return;
        }
        for (int i = 0; i < log.size(); i++) {
            Line l = log.get(i);
            if (l.key.equals(k) && l.change > 0 == by > 0 && System.currentTimeMillis() - l.at < seconds.f() * 1000) {
                l.change += by;
                l.total = total;
                l.at = System.currentTimeMillis();
                return;
            }
        }
        ItemStack icon = icons.containsKey(k) ? icons.get(k).copyWithCount(1) : new ItemStack(k.item);
        log.add(0, new Line(k, icon, by, total));
        while (log.size() > 12) {
            log.remove(log.size() - 1);
        }
    }

    /** "Cobblestone +12" for each line, newest first (for the tests). */
    public List<String> entries() {
        return log.stream().map(l -> l.key.name + " " + (l.change > 0 ? "+" : "") + l.change).toList();
    }

    private List<Line> shown(boolean preview) {
        return log.isEmpty() && preview ? SAMPLE : log;
    }

    private static String name(Line l) {
        return HudKit.fit(l.key.name, 190, HudKit.BODY, Weight.MEDIUM);
    }

    private static String amount(Line l) {
        return (l.change > 0 ? "+" : "") + l.change;
    }

    private float rowWidth(Line l) {
        return 9 + ICON + 9 + HudKit.width(amount(l), 15.5f, Weight.SEMIBOLD) + 7 + HudKit.width(name(l), HudKit.BODY, Weight.MEDIUM)
                + (totals.on() ? 11 + HudKit.width(String.valueOf(l.total), HudKit.SMALL, Weight.MEDIUM) : 0) + 13;
    }

    @Override
    public boolean hasContent() {
        return !log.isEmpty();
    }

    @Override
    public float width(boolean preview) {
        float w = 80;
        List<Line> l = shown(preview);
        for (int i = 0; i < Math.min(l.size(), lines.i()); i++) {
            w = Math.max(w, rowWidth(l.get(i)));
        }
        return w;
    }

    @Override
    public float height(boolean preview) {
        int n = Math.max(1, Math.min(shown(preview).size(), lines.i()));
        return n * ROW + (n - 1) * GAP;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        List<Line> list = shown(preview);
        float w = width(preview);
        long now = System.currentTimeMillis();
        for (int i = 0; i < Math.min(list.size(), lines.i()); i++) {
            Line l = list.get(i);
            boolean live = list != SAMPLE;
            float a = live ? l.shown.target(now - l.at < seconds.f() * 1000).get() : 1f;
            if (a <= 0.01f) {
                continue;
            }
            float rw = rowWidth(l);
            float x = alignX(rw, w) + (alignment() == Align.RIGHT ? 1 : alignment() == Align.LEFT ? -1 : 0) * (1f - a) * 24f;
            float y = i * (ROW + GAP);
            float cy = y + ROW / 2f;
            a *= alpha;
            HudKit.surface(ctx, this, x, y, rw, ROW, HudKit.PILL_R, a);
            HudKit.item(ctx, l.icon, x + 9, cy - ICON / 2f, ICON);
            float tx = x + 9 + ICON + 9;
            int c = l.change > 0 ? accentColor() : 0xFFFF8A80;
            tx += HudKit.text(ctx, this, amount(l), tx, cy, 15.5f, Weight.SEMIBOLD, Colors.withAlpha(c, a)) + 7;
            HudKit.text(ctx, this, name(l), tx, cy, HudKit.BODY, Weight.MEDIUM, Colors.withAlpha(Tokens.textPrimary(), a));
            if (totals.on()) {
                HudKit.textRight(ctx, this, String.valueOf(l.total), x + rw - 13, cy + 0.5f, HudKit.SMALL, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), a));
            }
        }
    }
}
