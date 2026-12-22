package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** The drop and the letter-spaced AQUA wordmark on a glass capsule (top left). */
public final class WatermarkWidget extends HudWidget {
    public static final Identifier EMBLEM = Identifier.of("aqua", "textures/gui/emblem_small.png");
    public static final float HEIGHT = 32f;
    private final BoolSetting showVersion = add(new BoolSetting("version", "Show version", false));
    private final BoolSetting showFps = add(new BoolSetting("fps", "Show FPS", false));

    public WatermarkWidget() {
        super("watermark", "Watermark", "Aqua's drop and wordmark.", Icon.DROP, true, Anchor.TOP_LEFT, 10, 10, "brand", "logo");
        hide(align);
    }

    private HudKit.Row row() {
        HudKit.Row r = HudKit.row(this).height(HEIGHT).pad(9);
        // The drop follows the accent; with Accent off it keeps its own blue.
        if (accent.on()) {
            r.icon(Icon.DROP);
        } else {
            r.logo(EMBLEM);
        }
        r.wordmark(Aqua.NAME.toUpperCase(java.util.Locale.ROOT));
        if (showVersion.on()) {
            r.dot().muted(Aqua.VERSION);
        }
        if (showFps.on()) {
            r.dot().value(String.valueOf(mc.getCurrentFps())).unit("FPS");
        }
        return r;
    }

    @Override
    public float width(boolean preview) {
        return row().width();
    }

    @Override
    public float height(boolean preview) {
        return HEIGHT;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        row().draw(ctx, 0, 0, true, alpha);
    }
}
