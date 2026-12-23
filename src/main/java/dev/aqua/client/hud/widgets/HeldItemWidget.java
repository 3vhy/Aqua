package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * What you're holding: its icon with a thin durability bar under it and the durability left (or
 * how many you carry of it), like {@code 2031}.
 */
public final class HeldItemWidget extends HudWidget {
    private final BoolSetting percent = add(new BoolSetting("percent", "Durability as percent", false));
    private final BoolSetting total = add(new BoolSetting("total", "Count across inventory", true)
            .describe("For stackable items: how many you carry in all, not just this stack"));
    private final BoolSetting itemName = add(new BoolSetting("item_name", "Item name", false).describe("The item's name above the number"));

    private static final float ITEM = 26f;
    private static final float H = 46f;
    private static final float SIZE = 17f;

    public HeldItemWidget() {
        super("held_item", "Held Item", "What you hold and how much is left.", Icon.SWORD, true, Anchor.MIDDLE_RIGHT, -10, 200,
                "held", "item", "durability", "hand", "count");
        hide(align);
    }

    private ItemStack stack(boolean preview) {
        if (mc.player != null) {
            ItemStack st = mc.player.getMainHandStack();
            if (!st.isEmpty() || !preview) {
                return st;
            }
        }
        return preview ? new ItemStack(Items.NETHERITE_SWORD) : ItemStack.EMPTY;
    }

    private String value(ItemStack st) {
        if (st.isDamageable()) {
            int max = st.getMaxDamage();
            int left = max - st.getDamage();
            return percent.on() ? Math.round(left * 100f / max) + "%" : String.valueOf(left);
        }
        if (total.on() && mc.player != null && st.isStackable()) {
            int n = 0;
            var inv = mc.player.getInventory();
            for (int i = 0; i < inv.size(); i++) {
                ItemStack s = inv.getStack(i);
                if (ItemStack.areItemsAndComponentsEqual(s, st)) {
                    n += s.getCount();
                }
            }
            return String.valueOf(Math.max(n, st.getCount()));
        }
        return String.valueOf(st.getCount());
    }

    private String label(ItemStack st) {
        return itemName.on() ? HudKit.fit(st.getName().getString(), 170, HudKit.CAPTION, Weight.MEDIUM) : "";
    }

    @Override
    public boolean hasContent() {
        return mc.player != null && !mc.player.getMainHandStack().isEmpty();
    }

    @Override
    public float width(boolean preview) {
        ItemStack st = stack(preview);
        float w = HudKit.width(st.isEmpty() ? "0" : value(st), SIZE, Weight.SEMIBOLD);
        if (itemName.on()) {
            w = Math.max(w, HudKit.width(label(st), HudKit.CAPTION, Weight.MEDIUM));
        }
        return 11 + ITEM + 10 + w + 14;
    }

    @Override
    public float height(boolean preview) {
        return H;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        ItemStack st = stack(preview);
        HudKit.surface(ctx, this, 0, 0, width(preview), H, HudKit.CARD_R, alpha);
        if (st.isEmpty()) {
            return;
        }
        float y = (H - ITEM) / 2f - (st.isDamageable() ? 2f : 0f);
        HudKit.item(ctx, st, 11, y, ITEM);
        if (st.isDamageable()) {
            float frac = 1f - st.getDamage() / (float) st.getMaxDamage();
            HudKit.bar(ctx, 12, y + ITEM + 3f, ITEM - 2, 3f, frac, HudKit.durabilityColor(frac), alpha);
        }
        float tx = 11 + ITEM + 10;
        if (itemName.on()) {
            HudKit.text(ctx, this, label(st), tx, 14, HudKit.CAPTION, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
        }
        HudKit.text(ctx, this, value(st), tx, itemName.on() ? 30 : H / 2f, SIZE, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), alpha));
    }
}
