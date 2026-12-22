package dev.aqua.client.stream.hud;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudManager;
import dev.aqua.client.hud.HudWidget;

/** Finds the free space under whatever is already at the top centre of the screen. */
public final class TopSpace {
    private static final float GAP = 8f;
    private static float bossBottom;

    private TopSpace() {}

    /** From the game's boss bar renderer: bars are 19 GUI pixels apart, starting 12 down, up to a third of the screen. */
    public static void bossBars(int count, int guiHeight) {
        int shown = 0;
        for (int y = 12; shown < count; y += 19) {
            shown++;
            if (y + 19 >= guiHeight / 3) {
                break;
            }
        }
        bossBottom = shown == 0 ? 0 : 12 + 19 * (shown - 1) + 7;
    }

    /** Moves a top-centre element down until it covers neither the boss bars nor another element. */
    static void settle(HudWidget me, float screenW, float screenH) {
        if (me.anchor() != Anchor.TOP_CENTER) {
            return;
        }
        if (bossBottom > 0) {
            me.sy = Math.max(me.sy, HudManager.fromGui(bossBottom) + GAP);
        }
        for (int pass = 0; pass < 4; pass++) {
            boolean moved = false;
            for (HudWidget w : Aqua.hud().widgets()) {
                if (w == me || !w.isEnabled() || w.sw <= 0 || w.anchor() != Anchor.TOP_CENTER || !w.hasContent()) {
                    continue;
                }
                // The feed lines up under the island, never the other way round.
                if (me instanceof IslandCountdown && w instanceof JoinFeed) {
                    continue;
                }
                boolean overlap = me.sx < w.sx + w.sw + GAP && w.sx < me.sx + me.sw + GAP && me.sy < w.sy + w.sh + GAP && w.sy < me.sy + me.sh + GAP;
                if (overlap && w.sy + w.sh + GAP > me.sy) {
                    me.sy = w.sy + w.sh + GAP;
                    moved = true;
                }
            }
            if (!moved) {
                break;
            }
        }
        me.sy = Math.min(me.sy, Math.max(0, screenH - me.sh));
    }
}
