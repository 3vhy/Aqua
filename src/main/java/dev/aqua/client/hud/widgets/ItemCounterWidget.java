package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.StringSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/** Counts the items you choose in your own inventory, on one card. */
public final class ItemCounterWidget extends HudWidget {
    private final StringSetting items = add(new StringSetting("items", "Items (comma separated ids)",
            "minecraft:totem_of_undying, minecraft:ender_pearl, minecraft:golden_apple, minecraft:arrow", 400));
    private final BoolSetting hideZero = add(new BoolSetting("hide_zero", "Hide items you have none of", false));
    private final BoolSetting horizontal = add(new BoolSetting("horizontal", "Horizontal", false));

    private static final float ITEM = 24f;
    private static final float ROW = 32f;
    private static final float PAD = 10f;
    private static final float SIZE = 16f;

    private record Line(ItemStack icon, int count) {}

    private String parsedFrom;
    private List<Item> parsed = new ArrayList<>();
    private final List<Line> rows = new ArrayList<>();
    private boolean rowsPreview;
    private int rowsAge = -1;

    public ItemCounterWidget() {
        super("item_counter", "Item Counter", "Counts chosen items in your inventory.", Icon.BOX, false, Anchor.BOTTOM_RIGHT, -12, -12,
                "count", "totems", "pearls", "arrows");
        hide(align);
    }

    private List<Item> itemList() {
        if (!items.get().equals(parsedFrom)) {
            parsedFrom = items.get();
            parsed = new ArrayList<>();
            for (String s : parsedFrom.split(",")) {
                Identifier id = Identifier.tryParse(s.trim());
                if (id != null && Registries.ITEM.containsId(id)) {
                    parsed.add(Registries.ITEM.get(id));
                }
            }
            rowsAge = -1;
        }
        return parsed;
    }

    private void collect(boolean preview) {
        List<Item> list = itemList();
        int age = mc.player != null ? mc.player.age : 0;
        if (age == rowsAge && preview == rowsPreview) {
            return;
        }
        rowsAge = age;
        rowsPreview = preview;
        rows.clear();
        for (Item it : list) {
            int n = mc.player != null ? mc.player.getInventory().count(it) : 12;
            if (!hideZero.on() || preview || n > 0) {
                rows.add(new Line(new ItemStack(it), n));
            }
        }
    }

    @Override
    protected void prepare(boolean preview) {
        collect(preview);
    }

    @Override
    public boolean hasContent() {
        collect(false);
        return mc.player != null && !rows.isEmpty();
    }

    /** Room for the widest count, three digits at least, so the card does not twitch. */
    private float numberWidth() {
        float w = HudKit.width("000", SIZE, Weight.SEMIBOLD);
        for (Line l : rows) {
            w = Math.max(w, HudKit.width(String.valueOf(l.count), SIZE, Weight.SEMIBOLD));
        }
        return w;
    }

    @Override
    public float width(boolean preview) {
        int n = Math.max(1, rows.size());
        float cell = ITEM + 8 + numberWidth();
        return PAD * 2 + 2 + (horizontal.on() ? n * cell + (n - 1) * 12 : cell);
    }

    @Override
    public float height(boolean preview) {
        int n = Math.max(1, rows.size());
        return horizontal.on() ? ITEM + 14 : n * ROW + 8;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        float w = width(preview);
        float h = height(preview);
        HudKit.surface(ctx, this, 0, 0, w, h, HudKit.CARD_R, alpha);
        float nw = numberWidth();
        for (int i = 0; i < rows.size(); i++) {
            Line l = rows.get(i);
            float x = PAD + (horizontal.on() ? i * (ITEM + 8 + nw + 12) : 0);
            float cy = horizontal.on() ? h / 2f : 4 + ROW * (i + 0.5f);
            HudKit.item(ctx, l.icon, x, cy - ITEM / 2f, ITEM);
            String t = String.valueOf(l.count);
            int c = l.count == 0 ? HudKit.muted() : Tokens.textPrimary();
            if (horizontal.on()) {
                HudKit.text(ctx, this, t, x + ITEM + 8, cy, SIZE, Weight.SEMIBOLD, Colors.withAlpha(c, alpha));
            } else {
                HudKit.textRight(ctx, this, t, x + ITEM + 8 + nw, cy, SIZE, Weight.SEMIBOLD, Colors.withAlpha(c, alpha));
            }
        }
    }
}
