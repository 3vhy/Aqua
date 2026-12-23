package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.util.Identifier;

/** The drop and the letter-spaced AQUA wordmark on a glass capsule (top left). */
public final class WatermarkWidget extends RowWidget {
    public static final Identifier EMBLEM = Identifier.of("aqua", "textures/gui/emblem_small.png");
    public static final float HEIGHT = 34f;

    private final BoolSetting showVersion = add(new BoolSetting("version", "Show version", false));
    private final BoolSetting showFps = add(new BoolSetting("fps", "Show FPS", false));

    public WatermarkWidget() {
        super("watermark", "Watermark", "Aqua's drop and wordmark.", Icon.DROP, true, Anchor.TOP_LEFT, 10, 10, "brand", "logo");
    }

    @Override
    protected String caption() {
        return "Version " + Aqua.VERSION;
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
