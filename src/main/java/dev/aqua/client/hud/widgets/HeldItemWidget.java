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
 * how many you carry of it), like {@code ⚔ 2031}.
 */
public final class HeldItemWidget extends HudWidget {
    private final BoolSetting percent = add(new BoolSetting("percent", "Durability as percent", false));
    private final BoolSetting total = add(new BoolSetting("total", "Count across inventory", true)
            .describe("For stackable items: how many you carry in all, not just this stack"));

    private static final float PAD = 8f;
    private static final float ITEM = 20f;

    public HeldItemWidget() {
        super("held_item", "Held Item", "What you hold and how much is left.", Icon.SWORD, true, Anchor.MIDDLE_RIGHT, -12, 200,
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
        ItemStack st = new ItemStack(Items.NETHERITE_SWORD);
        st.setDamage(0);
        return preview ? st : ItemStack.EMPTY;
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

    @Override
    public boolean hasContent() {
        return mc.player != null && !mc.player.getMainHandStack().isEmpty();
    }

    @Override
    public float width(boolean preview) {
        ItemStack st = stack(preview);
        return PAD + ITEM + 10 + HudKit.width(st.isEmpty() ? "0" : value(st), 14f, Weight.SEMIBOLD) + PAD + 2;
    }

    @Override
    public float height(boolean preview) {
        return PAD * 2 + ITEM + 2;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        ItemStack st = stack(preview);
        float w = width(preview);
        float h = height(preview);
        HudKit.surface(ctx, this, 0, 0, w, h, HudKit.CARD_R, alpha);
        if (st.isEmpty()) {
            return;
        }
        float y = PAD - 1;
        ArmorWidget.item(ctx, st, PAD, y, ITEM);
        if (st.isDamageable()) {
            float frac = 1f - st.getDamage() / (float) st.getMaxDamage();
            HudKit.bar(ctx, PAD + 1, y + ITEM + 2.5f, ITEM - 2, 2.5f, frac, HudKit.durabilityColor(frac), alpha);
        }
        HudKit.text(ctx, this, value(st), PAD + ITEM + 10, h / 2f, 14f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), alpha));
    }
}
