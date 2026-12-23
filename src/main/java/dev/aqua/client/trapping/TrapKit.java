package dev.aqua.client.trapping;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What you carry for a trap or a fight, and which of it is still cooling down. */
public final class TrapKit extends TrapHud {
    private record Kind(Item item, String label, int low, BoolSetting show) {}

    private final List<Kind> kinds = new ArrayList<>();
    private final BoolSetting empty = add(new BoolSetting("empty", "Show what has run out", false));
    /** Longest cooldown seen per item, to turn the game's fraction into seconds. */
    private final float[] last = new float[16];
    private final double[] perTick = new double[16];
    private final int[] seenAge = new int[16];

    public TrapKit() {
        super("trap_kit", "Trap Kit", "Kit", "Totems, pearls with their cooldown, wind charges, crystals, TNT and more: how many you carry.",
                Icon.LAYERS, Anchor.MIDDLE_LEFT, 10, 0, 168, "totem", "pearl", "cooldown", "wind charge", "crystal", "kit", "count");
        kind("totems", Items.TOTEM_OF_UNDYING, "Totems", 1, true);
        kind("pearls", Items.ENDER_PEARL, "Pearls", 4, true);
        kind("wind", Items.WIND_CHARGE, "Wind charges", 8, true);
        kind("apples", Items.GOLDEN_APPLE, "Golden apples", 8, true);
        kind("crystals", Items.END_CRYSTAL, "Crystals", 8, true);
        kind("obsidian", Items.OBSIDIAN, "Obsidian", 16, false);
        kind("tnt", Items.TNT, "TNT", 8, true);
        kind("carts", Items.TNT_MINECART, "TNT minecarts", 2, true);
        kind("rails", Items.RAIL, "Rails", 8, true);
        kind("webs", Items.COBWEB, "Cobwebs", 4, true);
        kind("xp", Items.EXPERIENCE_BOTTLE, "XP bottles", 16, false);
    }

    private void kind(String id, Item item, String label, int low, boolean on) {
        kinds.add(new Kind(item, label, low, add(new BoolSetting(id, label, on))));
    }

    @Override
    List<Row> rows(boolean sample) {
        List<Row> out = new ArrayList<>();
        if (sample) {
            return List.of(Row.of(new ItemStack(Items.TOTEM_OF_UNDYING), "Totems", "3"), new Row(new ItemStack(Items.ENDER_PEARL), null, "Pearls", "14", WARN, 0.6f),
                    Row.of(new ItemStack(Items.WIND_CHARGE), "Wind charges", "48"));
        }
        for (int k = 0; k < kinds.size(); k++) {
            Kind it = kinds.get(k);
            if (!it.show.on()) {
                continue;
            }
            int n = 0;
            for (int i = 0; i < 41; i++) {
                ItemStack st = mc.player.getInventory().getStack(i);
                n += st.isOf(it.item) ? st.getCount() : 0;
            }
            if (n == 0 && !empty.on()) {
                continue;
            }
            ItemStack icon = new ItemStack(it.item);
            float left = mc.player.getItemCooldownManager().getCooldownProgress(icon, 0f);
            String value = String.valueOf(n);
            if (left > 0) {
                // The game knows only the fraction left; how fast it falls gives the seconds.
                int age = mc.player.age;
                if (last[k] > left && age > seenAge[k]) {
                    perTick[k] = (last[k] - left) / (age - seenAge[k]);
                }
                if (perTick[k] > 0) {
                    value = String.format(Locale.ROOT, "%.1f s  %d", left / perTick[k] / 20, n);
                }
                seenAge[k] = age;
            }
            last[k] = left;
            out.add(new Row(icon, null, it.label, value, left > 0 ? WARN : n == 0 ? BAD : n <= it.low ? WARN : 0, left > 0 ? 1f - left : -1));
        }
        return out;
    }
}
