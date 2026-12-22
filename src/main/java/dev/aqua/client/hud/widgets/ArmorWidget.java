package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Your own armour pieces (and optionally what you hold) with their durability. */
public final class ArmorWidget extends HudWidget {
    public enum Layout implements EnumSetting.Displayable {
        COLUMN("Column"), ROW("Row");
        final String l;

        Layout(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Durability implements EnumSetting.Displayable {
        PERCENT("Percent"), VALUE("Remaining"), BAR("Bar only"), NONE("Hidden");
        final String l;

        Durability(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Layout> layout = add(new EnumSetting<>("layout", "Layout", Layout.COLUMN));
    private final EnumSetting<Durability> durability = add(new EnumSetting<>("durability", "Durability", Durability.PERCENT));
    private final BoolSetting held = add(new BoolSetting("held", "Held item", false));
    private final BoolSetting offhand = add(new BoolSetting("offhand", "Off-hand", false));
    private final BoolSetting hideEmpty = add(new BoolSetting("hide_empty", "Hide empty slots", true));

    static final float ITEM = 22f;
    private static final float SLOT = 30f;
    private static final float PAD = 8f;

    public ArmorWidget() {
        super("armor", "Armour Status", "Your armour and how worn it is.", Icon.SHIELD, false, Anchor.MIDDLE_LEFT, 10, 0,
                "armour", "armor", "durability", "equipment");
        hide(align);
    }

    private List<ItemStack> items(boolean preview) {
        List<ItemStack> out = new ArrayList<>();
        if (mc.player == null) {
            if (preview) {
                out.add(new ItemStack(Items.DIAMOND_HELMET));
                out.add(new ItemStack(Items.DIAMOND_CHESTPLATE));
                out.add(new ItemStack(Items.DIAMOND_LEGGINGS));
                out.add(new ItemStack(Items.DIAMOND_BOOTS));
            }
            return out;
        }
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (EquipmentSlot s : slots) {
            ItemStack st = mc.player.getEquippedStack(s);
            if (!(hideEmpty.on() && st.isEmpty())) {
                out.add(st);
            }
        }
        if (held.on()) {
            ItemStack st = mc.player.getMainHandStack();
            if (!(hideEmpty.on() && st.isEmpty())) {
                out.add(st);
            }
        }
        if (offhand.on()) {
            ItemStack st = mc.player.getOffHandStack();
            if (!(hideEmpty.on() && st.isEmpty())) {
                out.add(st);
            }
        }
        if (out.isEmpty() && preview) {
            out.add(new ItemStack(Items.DIAMOND_HELMET));
            out.add(new ItemStack(Items.DIAMOND_CHESTPLATE));
        }
        return out;
    }

    @Override
    public boolean hasContent() {
        return mc.player != null && !items(false).isEmpty();
    }

    private boolean textShown() {
        return durability.is(Durability.PERCENT) || durability.is(Durability.VALUE);
    }

    private float textW() {
        return textShown() ? 40 : 0;
    }

    @Override
    public float width(boolean preview) {
        int n = Math.max(1, items(preview).size());
        if (layout.is(Layout.ROW)) {
            return PAD * 2 + n * (ITEM + textW() * 0f) + (n - 1) * 8;
        }
        return PAD * 2 + ITEM + (textShown() ? 8 + textW() : 0);
    }

    @Override
    public float height(boolean preview) {
        int n = Math.max(1, items(preview).size());
        if (layout.is(Layout.ROW)) {
            return PAD * 2 + ITEM + 6 + (textShown() ? 14 : 0);
        }
        return PAD * 2 + n * SLOT - (SLOT - ITEM - 6);
    }

    static String durText(ItemStack st, boolean percent) {
        if (!st.isDamageable()) {
            return st.getCount() > 1 ? String.valueOf(st.getCount()) : "";
        }
        int max = st.getMaxDamage();
        int left = max - st.getDamage();
        return percent ? Math.round(left * 100f / max) + "%" : String.valueOf(left);
    }

    /** Draws an item {@link #ITEM} pixels square with its top-left at (x, y). */
    static void item(DrawContext ctx, ItemStack st, float x, float y, float size) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(size / 16f, size / 16f);
        ctx.drawItem(st, 0, 0);
        ctx.getMatrices().popMatrix();
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        List<ItemStack> list = items(preview);
        float w = width(preview);
        float h = height(preview);
        HudKit.surface(ctx, this, 0, 0, w, h, HudKit.CARD_R, alpha);
        boolean row = layout.is(Layout.ROW);
        for (int i = 0; i < list.size(); i++) {
            ItemStack st = list.get(i);
            float x = row ? PAD + i * (ITEM + 8) : PAD;
            float y = row ? PAD : PAD + i * SLOT;
            if (st.isEmpty()) {
                continue;
            }
            item(ctx, st, x, y, ITEM);
            if (st.isDamageable() && !durability.is(Durability.NONE)) {
                float frac = 1f - st.getDamage() / (float) st.getMaxDamage();
                int col = HudKit.durabilityColor(frac);
                HudKit.bar(ctx, x + 2, y + ITEM + 2, ITEM - 4, 2.5f, frac, col, alpha);
                if (textShown()) {
                    String t = durText(st, durability.is(Durability.PERCENT));
                    if (row) {
                        HudKit.textCentered(ctx, this, t, x + ITEM / 2f, y + ITEM + 14, 11f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), alpha));
                    } else {
                        HudKit.text(ctx, this, t, x + ITEM + 8, y + ITEM / 2f + 1, 13f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), alpha));
                    }
                }
            } else if (st.getCount() > 1 && textShown()) {
                String t = String.valueOf(st.getCount());
                if (row) {
                    HudKit.textCentered(ctx, this, t, x + ITEM / 2f, y + ITEM + 14, 11f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), alpha));
                } else {
                    HudKit.text(ctx, this, t, x + ITEM + 8, y + ITEM / 2f + 1, 13f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), alpha));
                }
            }
        }
    }
}
