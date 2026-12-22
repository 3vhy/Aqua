package dev.aqua.client.trapping;

import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Category;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Shared look of the Trapping panels: a title and tidy rows of icon, words and a value. */
abstract class TrapHud extends HudWidget {
    static final int GOOD = 0xFF5FE3A1;
    static final int WARN = 0xFFFFC04D;
    static final int BAD = 0xFFFF6B81;

    /** @param frac a thin bar under the row, 0 to 1, or -1 for none */
    record Row(@Nullable ItemStack item, @Nullable Icon icon, String label, String value, int tone, float frac) {
        static Row of(ItemStack item, String label, String value) {
            return new Row(item, null, label, value, 0, -1);
        }

        static Row of(Icon icon, String label, String value, int tone) {
            return new Row(null, icon, label, value, tone, -1);
        }
    }

    private static final float ROW = 21;
    private final String title;
    private final float wide;

    TrapHud(String id, String name, String title, String description, Icon icon, Anchor anchor, float x, float y, float wide, String... keywords) {
        super(id, name, description, icon, false, anchor, x, y, keywords);
        this.title = title;
        this.wide = wide;
        hide(align);
    }

    @Override
    public Category category() {
        return Category.TRAPPING;
    }

    /** The rows to show; with {@code sample} and nothing to show, examples. */
    abstract List<Row> rows(boolean sample);

    /** The rows of this frame, worked out once a tick. */
    private List<Row> cached = List.of();
    private int cachedAt = -1;

    final List<Row> live() {
        if (mc.player == null) {
            return List.of();
        }
        if (cachedAt != mc.player.age) {
            cachedAt = mc.player.age;
            cached = rows(false);
        }
        return cached;
    }

    private List<Row> shown(boolean preview) {
        List<Row> r = live();
        return r.isEmpty() && preview ? rows(true) : r;
    }

    @Override
    public boolean hasContent() {
        return !live().isEmpty();
    }

    @Override
    public float width(boolean preview) {
        return wide;
    }

    @Override
    public float height(boolean preview) {
        float h = 33;
        for (Row r : shown(preview)) {
            h += ROW + (r.frac >= 0 ? 5 : 0);
        }
        return h + 3;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        float w = width(preview);
        HudKit.surface(ctx, this, 0, 0, w, height(preview), HudKit.CARD_R, alpha);
        int text = Colors.withAlpha(Tokens.textPrimary(), alpha);
        int soft = Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), 0.35f), alpha);
        boolean sample = live().isEmpty();
        HudKit.text(ctx, this, sample ? title + " (preview)" : title, 12, 16, 11f, Weight.SEMIBOLD, soft);
        float y = 29;
        for (Row r : shown(preview)) {
            float cy = y + ROW / 2f;
            if (r.item != null) {
                item(ctx, r.item, 11, cy - 8, 16, false);
            } else if (r.icon != null) {
                HudKit.icon(ctx, this, r.icon, 12, cy - 7, 14, r.tone != 0 ? Colors.withAlpha(r.tone, alpha) : text);
            }
            float vw = HudKit.width(r.value, 12.5f, Weight.SEMIBOLD);
            HudKit.text(ctx, this, AquaFont.ellipsize(r.label, w - 34 - 20 - vw, 11.5f, Weight.MEDIUM), 34, cy, 11.5f, Weight.MEDIUM, text);
            HudKit.textRight(ctx, this, r.value, w - 12, cy, 12.5f, Weight.SEMIBOLD, r.tone != 0 ? Colors.withAlpha(Colors.lerp(r.tone, 0xFFFFFFFF, 0.15f), alpha) : text);
            y += ROW;
            if (r.frac >= 0) {
                HudKit.bar(ctx, 34, y - 1, w - 46, 3, Math.min(1f, r.frac), r.tone != 0 ? r.tone : accentColor(), alpha);
                y += 5;
            }
        }
    }

    static void item(DrawContext ctx, ItemStack st, float x, float y, float size, boolean overlay) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(size / 16f, size / 16f);
        ctx.drawItem(st, 0, 0);
        if (overlay) {
            ctx.drawStackOverlay(mc.textRenderer, st, 0, 0);
        }
        ctx.getMatrices().popMatrix();
    }
}
