package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.R2D;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.client.gui.DrawContext;

/**
 * Attack Indicator (R8): your attack cooldown as a smooth ring or bar under the crosshair. It shows the
 * same cooldown as the vanilla indicator, just restyled.
 */
public final class AttackIndicator extends Module {
    public enum Style implements EnumSetting.Displayable {
        RING("Ring"), BAR("Bar");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Style", Style.RING));
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFF52E4F2, false, true));

    public AttackIndicator() {
        super("attack_indicator", "Attack Indicator", "Your attack cooldown as a smooth ring or bar at the crosshair.", Category.RENDER, false,
                "attack indicator", "cooldown", "attack cooldown");
    }

    /** True while this module draws the cooldown at the crosshair instead of Minecraft. */
    public boolean replacesCrosshairBar() {
        return isEnabled();
    }

    public void draw(DrawContext ctx) {
        if (!isEnabled() || mc.player == null || mc.interactionManager == null || mc.options.hudHidden || !mc.options.getPerspective().isFirstPerson()
                || mc.interactionManager.getCurrentGameMode() == net.minecraft.world.GameMode.SPECTATOR) {
            return;
        }
        float p = mc.player.getAttackCooldownProgress(mc.getRenderTickCounter().getTickProgress(true));
        if (p >= 1f) {
            return;
        }
        float cx = ctx.getScaledWindowWidth() / 2f, cy = ctx.getScaledWindowHeight() / 2f;
        int c = color.color();
        if (style.is(Style.BAR)) {
            bar(ctx, cx, cy + 9, 16, p, c);
            return;
        }
        float r = 7.5f;
        R2D.ring(ctx, cx, cy, r + 0.7f, 1.4f, 0x59000000);
        // One smooth arc: the last piece is as long as it needs to be, so it grows without steps.
        double end = Math.PI * 2 * p, step = Math.PI / 16;
        for (double a = 0; a < end; a += step) {
            double b = Math.min(end, a + step);
            R2D.line(ctx, cx + (float) Math.sin(a) * r, cy - (float) Math.cos(a) * r, cx + (float) Math.sin(b) * r, cy - (float) Math.cos(b) * r, 1.4f, c);
        }
    }

    static void bar(DrawContext ctx, float cx, float y, float w, float p, int c) {
        R2D.round(ctx, cx - w / 2 - 0.5f, y - 0.5f, w + 1, 3f, 1.5f, 0x73000000);
        R2D.round(ctx, cx - w / 2, y, Math.max(2f, w * p), 2f, 1f, c);
    }
}
