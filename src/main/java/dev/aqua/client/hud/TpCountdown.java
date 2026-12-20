package dev.aqua.client.hud;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.module.qol.TpMacro;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * TP Macro's on-screen countdown: a small pill above the hotbar with the next command and the
 * seconds left, and a thin bar filling up to it. Fades in and out with the macro.
 */
public final class TpCountdown {
    private TpCountdown() {}

    private static final Spring SHOW = new Spring(0f, Motion.FADE);
    private static final Spring WIDTH = new Spring(0f, Motion.SNAPPY);
    private static final Spring LIFT = new Spring(0f, Motion.SNAPPY);
    private static String text = "";

    /** Whether the pill is wanted right now. */
    public static boolean wanted(TpMacro m) {
        return label(m) != null;
    }

    /**
     * What the pill says: the exact command and player and the seconds left ("/tpahere Steve · 4s"),
     * or who the macro is waiting on when nothing is due. Null when there is nothing to show.
     */
    @org.jetbrains.annotations.Nullable
    public static String label(TpMacro m) {
        if (m == null || !m.isEnabled() || !m.countdown().on() || m.msUntilNext() < 0 || m.allDone() || m.activeNames().isEmpty()) {
            return null;
        }
        String who = m.nextName();
        if (who != null) {
            return m.command().get().displayName() + " " + who + "  ·  " + (m.msUntilNext() + 999) / 1000 + "s";
        }
        String w = m.waitingFor();
        return w != null ? "Waiting for " + w + " to answer" : null;
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        TpMacro m = Aqua.modules().get(TpMacro.class);
        if (m == null || mc.options.hudHidden || mc.currentScreen instanceof dev.aqua.client.hud.editor.HudEditorScreen) {
            SHOW.snap(0f);
            return;
        }
        String now = label(m);
        boolean want = now != null;
        boolean counting = want && m.nextName() != null;
        if (want) {
            text = now;
        }
        float a = SHOW.target(want).get01();
        if (a < 0.01f) {
            return;
        }
        HudManager.push(ctx);
        float sw = HudManager.screenW();
        float sh = HudManager.screenH();
        float h = 30;
        float tw = Type.BODY_MEDIUM.width(text);
        float targetW = tw + 46;
        if (WIDTH.target() == 0f) {
            WIDTH.snap(targetW);
        }
        float w = WIDTH.target(targetW).get();
        float x = sw / 2f - w / 2f;
        float base = sh - Aqua.hud().hotbarClearance() - 46 - h;
        // Step above the notification cards when they sit in the same place.
        float lift = 0f;
        if (Aqua.modules().byId("notifications") instanceof HudWidget nw && nw.isEnabled() && nw.hasContent() && nw.sh > 1
                && nw.sx < x + w && nw.sx + nw.sw > x && nw.sy < base + h && nw.sy + nw.sh > base) {
            lift = base + h + 8 - nw.sy;
        }
        float y = base - LIFT.target(lift).get() + (1f - a) * 8f;
        Paint.shadow(ctx, x, y, w, h, h / 2f, 14, 4, 0.45f * a);
        Paint.fill(ctx, x, y, w, h, h / 2f, Colors.withAlpha(0xFF0D0B14, 0.86f * a));
        Paint.border(ctx, x, y, w, h, h / 2f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.09f * a));
        Paint.icon(ctx, Icon.COMMAND, x + 12, y + h / 2f - 7, 14, Colors.withAlpha(Tokens.accent(), a));
        Type.BODY_MEDIUM.drawMid(ctx, Type.BODY_MEDIUM.fit(text, w - 40), x + 32, y + h / 2f, Colors.withAlpha(Tokens.textPrimary(), a));
        float p = counting ? m.progress() : 0f;
        float bw = (w - 28) * p;
        if (bw > 1) {
            Paint.gradientH(ctx, x + 14, y + h - 4, bw, 2, 1, Colors.withAlpha(Tokens.gradientStart(), a),
                    Colors.withAlpha(Tokens.gradientEnd(), a));
        }
        HudManager.pop(ctx);
    }
}
