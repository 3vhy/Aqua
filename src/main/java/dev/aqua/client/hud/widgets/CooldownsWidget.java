package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.hud.hotbar.SweepState;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Everything you carry that is on cooldown: pearls, shields, wind charges... each in a ring that runs out, with the seconds left. */
public final class CooldownsWidget extends HudWidget {
    private static final float RING = 46f;
    private static final float GAP = 8f;

    private static final class Cooling {
        final Identifier group;
        final ItemStack icon;
        float left;
        float last;
        /** Length of the whole cooldown in ticks, from how fast it runs; 0 until known. */
        float length;
        boolean seen;

        Cooling(Identifier group, ItemStack icon, float left) {
            this.group = group;
            this.icon = icon;
            this.left = left;
            this.last = left;
        }
    }

    private final List<Cooling> list = new ArrayList<>();
    private static final List<Cooling> SAMPLE = List.of(sample(new ItemStack(Items.ENDER_PEARL), 0.6f, 20), sample(new ItemStack(Items.SHIELD), 0.3f, 100));

    private static Cooling sample(ItemStack st, float left, float length) {
        Cooling c = new Cooling(null, st, left);
        c.length = length;
        return c;
    }

    public CooldownsWidget() {
        super("cooldowns", "Cooldowns", "Items on cooldown, with the seconds left.", Icon.TIMER, false, Anchor.BOTTOM_CENTER, 0, -84,
                "cooldown", "pearl", "shield", "wind charge", "timer");
        hide(align);
    }

    @Override
    public void onTick() {
        if (mc.player == null) {
            list.clear();
            return;
        }
        ItemCooldownManager m = mc.player.getItemCooldownManager();
        for (Cooling c : list) {
            c.seen = false;
        }
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i);
            if (st.isEmpty() || !m.isCoolingDown(st)) {
                continue;
            }
            Identifier g = m.getGroup(st);
            float p = m.getCooldownProgress(st, 0f);
            Cooling c = null;
            for (Cooling o : list) {
                if (o.group.equals(g)) {
                    c = o;
                }
            }
            if (c == null) {
                c = new Cooling(g, new ItemStack(st.getItem()), p);
                list.add(c);
            }
            if (c.seen) {
                continue;
            }
            c.seen = true;
            c.last = c.left;
            c.left = p;
            if (c.last > c.left + 1e-5f) {
                c.length = 1f / (c.last - c.left);
            }
        }
        list.removeIf(c -> !c.seen);
    }

    /** How many items are cooling down (for the tests). */
    public int cooling() {
        return list.size();
    }

    @Override
    public boolean hasContent() {
        return !list.isEmpty();
    }

    private List<Cooling> shown(boolean preview) {
        return list.isEmpty() && preview ? SAMPLE : list;
    }

    @Override
    public float width(boolean preview) {
        int n = Math.max(1, shown(preview).size());
        return n * RING + (n - 1) * GAP;
    }

    @Override
    public float height(boolean preview) {
        return RING + 20f;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        List<Cooling> l = shown(preview);
        float t = mc.getRenderTickCounter().getTickProgress(false);
        for (int i = 0; i < l.size(); i++) {
            Cooling c = l.get(i);
            float left = c.length > 0 && c.group != null ? Math.max(0f, c.left - t / c.length) : c.left;
            float cx = i * (RING + GAP) + RING / 2f;
            HudKit.surface(ctx, this, cx - RING / 2f, 0, RING, RING, RING / 2f, alpha);
            HudKit.item(ctx, c.icon, cx - 12, RING / 2f - 12, 24);
            SweepState.ring(ctx, cx, RING / 2f, RING / 2f - 1.5f, 3f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.10f * alpha));
            SweepState.ring(ctx, cx, RING / 2f, RING / 2f - 1.5f, 3f, left, Colors.withAlpha(accentColor(), alpha));
            if (c.length > 0) {
                HudKit.textCentered(ctx, this, String.format(Locale.ROOT, "%.1f", left * c.length / 20f), cx, RING + 10.5f, HudKit.BODY, Weight.SEMIBOLD,
                        Colors.withAlpha(Tokens.textPrimary(), alpha));
            }
        }
    }
}
