package dev.aqua.client.hud;

import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.client.gui.DrawContext;

/**
 * An element that is one line of icons and values. The line is put together once a frame (in the
 * layout pass) and drawn in one of three sizes: Compact, a slim capsule without the graph;
 * Standard; and Expanded, a card with an icon tile, a caption and a large value.
 */
public abstract class RowWidget extends HudWidget {
    public enum Size implements EnumSetting.Displayable {
        COMPACT("Compact"), STANDARD("Standard"), EXPANDED("Expanded");
        final String l;

        Size(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public final EnumSetting<Size> size = add(new EnumSetting<>("size", "Size", Size.STANDARD)
            .describe("Compact is a slim line; Expanded is a card with a large value"));
    private HudKit.Row row;
    private boolean rowPreview;

    protected RowWidget(String id, String name, String description, Icon icon, boolean enabledByDefault, Anchor anchor, float x, float y,
                        String... keywords) {
        super(id, name, description, icon, enabledByDefault, anchor, x, y, keywords);
        hide(align);
        stretches = true;
    }

    /** Adds the parts of the line; the first is normally the element's icon. */
    protected abstract void build(HudKit.Row row, boolean preview);

    /** The small caption above the value in the Expanded size. */
    protected String caption() {
        return name();
    }

    private HudKit.Row row(boolean preview) {
        if (row == null || rowPreview != preview) {
            rebuild(preview);
        }
        return row;
    }

    private void rebuild(boolean preview) {
        HudKit.Row r = HudKit.row(this).size(size.get());
        build(r, preview);
        r.done(caption());
        row = r;
        rowPreview = preview;
    }

    @Override
    protected void prepare(boolean preview) {
        rebuild(preview);
    }

    @Override
    public float width(boolean preview) {
        return row(preview).width();
    }

    @Override
    public float height(boolean preview) {
        return row(preview).height();
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        row(preview).draw(ctx, 0, 0, boxW(preview), true, alpha);
    }
}
