package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Logo;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** Aqua's drop on a small round glass, or with the letter-spaced wordmark beside it (top left). */
public final class WatermarkWidget extends RowWidget {
    public static final Identifier EMBLEM = Identifier.of("aqua", "textures/gui/emblem_small.png");
    public static final float HEIGHT = 34f;

    public enum Style implements EnumSetting.Displayable {
        LOGO("Logo"), WORDMARK("Logo and name");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public final EnumSetting<Style> style = add(new EnumSetting<>("mark", "Style", Style.LOGO));
    private final BoolSetting showVersion = add(new BoolSetting("version", "Show version", false).visibleWhen(() -> style.is(Style.WORDMARK)));
    private final BoolSetting showFps = add(new BoolSetting("fps", "Show FPS", false).visibleWhen(() -> style.is(Style.WORDMARK)));

    public WatermarkWidget() {
        super("watermark", "Watermark", "Aqua's drop on a small round glass.", Icon.DROP, true, Anchor.TOP_LEFT, 10, 10, "brand", "logo", "wordmark");
    }

    @Override
    protected String caption() {
        return "Version " + Aqua.VERSION;
    }

    private boolean round() {
        return style.is(Style.LOGO) && !size.is(Size.EXPANDED);
    }

    @Override
    public float width(boolean preview) {
        return round() ? 46f : super.width(preview);
    }

    @Override
    public float height(boolean preview) {
        return round() ? size.is(Size.COMPACT) ? 26f : HEIGHT : super.height(preview);
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        if (!round()) {
            super.draw(ctx, preview, alpha);
            return;
        }
        float w = width(preview);
        float h = height(preview);
        HudKit.surface(ctx, this, 0, 0, w, h, h / 2f, alpha);
        Logo.draw(ctx, w / 2f, h / 2f, h * 0.82f, alpha);
    }

    @Override
    protected void build(HudKit.Row r, boolean preview) {
        if (size.is(Size.STANDARD)) {
            r.height(HEIGHT);
        }
        // The drop follows the accent; with Accent off it keeps its own blue.
        if (accent.on()) {
            r.icon(Icon.DROP);
        } else {
            r.logo(EMBLEM);
        }
        r.wordmark(Aqua.NAME.toUpperCase(java.util.Locale.ROOT));
        if (showVersion.on() && !size.is(Size.EXPANDED)) {
            r.dot().muted(Aqua.VERSION);
        }
        if (showFps.on()) {
            r.dot().value(String.valueOf(mc.getCurrentFps())).unit("FPS");
        }
    }
}
