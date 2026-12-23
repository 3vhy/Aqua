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

/** Your own main inventory: the 27 slots behind the hotbar. */
public final class InventoryWidget extends HudWidget {
    private final BoolSetting slotBackgrounds = add(new BoolSetting("slots", "Slot backgrounds", true));
    private final BoolSetting header = add(new BoolSetting("header", "Heading", false).describe("A title with the number of free slots"));
    private static final float S = 34f;
    private static final float GAP = 3f;
    private static final float PAD = 9f;
    private static final float ITEM = 26f;

    public InventoryWidget() {
        super("inventory", "Inventory", "A preview of your inventory.", Icon.BOX, false, Anchor.MIDDLE_LEFT, 10, 150,
                "items", "storage", "backpack");
        hide(align);
    }

    @Override
    public boolean hasContent() {
        return mc.player != null;
    }

    @Override
    public float width(boolean preview) {
        return PAD * 2 + 9 * S + 8 * GAP;
    }

    @Override
    public float height(boolean preview) {
        return PAD * 2 + 3 * S + 2 * GAP + (header.on() ? HudKit.HEAD : 0);
    }

    private ItemStack stack(int i, boolean preview) {
        if (mc.player != null) {
            return mc.player.getInventory().getStack(9 + i);
        }
        return preview && i % 4 == 0 ? new ItemStack(Items.OAK_LOG, 32) : ItemStack.EMPTY;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        float w = width(preview);
        HudKit.surface(ctx, this, 0, 0, w, height(preview), HudKit.CARD_R, alpha);
        float top = PAD;
        if (header.on()) {
            int free = 0;
            for (int i = 0; i < 27; i++) {
                free += stack(i, preview).isEmpty() ? 1 : 0;
            }
            HudKit.header(ctx, this, Icon.BOX, "Inventory", free + " free", w, alpha);
            top += HudKit.HEAD;
        }
        for (int i = 0; i < 27; i++) {
            float x = PAD + (i % 9) * (S + GAP);
            float y = top + (i / 9) * (S + GAP);
            if (slotBackgrounds.on()) {
                HudKit.well(ctx, x, y, S, S, 7, alpha);
            }
            ItemStack st = stack(i, preview);
            if (!st.isEmpty()) {
                float in = (S - ITEM) / 2f;
                HudKit.item(ctx, st, x + in, y + in, ITEM);
                HudKit.itemOverlay(ctx, st, x + in, y + in, ITEM, alpha);
            }
        }
    }
}
