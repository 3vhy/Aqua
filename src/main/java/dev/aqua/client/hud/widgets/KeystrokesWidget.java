package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudManager;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.util.CpsTracker;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;

/**
 * Your movement keys and mouse buttons as you press them. One card: every key on
 * one glass. Keys: glass caps that sink and fill with
 * the accent while held. Minimal: just the letters, with a soft shadow.
 */
public final class KeystrokesWidget extends HudWidget {
    public enum Style implements EnumSetting.Displayable {
        PANEL("One card"), MINIMAL("Minimal"), BOXES("Glass keys");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("look", "Style", Style.PANEL));
    private final BoolSetting mouse = add(new BoolSetting("mouse", "Mouse buttons", true));
    private final BoolSetting cps = add(new BoolSetting("cps", "Clicks per second", true).describe("Under LMB and RMB").visibleWhen(mouse::on));
    private final BoolSetting space = add(new BoolSetting("space", "Space bar", true));

    private static final float KEY = 52f;
    private static final float GAP = 6f;
    private static final float FULL = KEY * 3 + GAP * 2;
    private static final float SPACE = 26f;

    private final Anim[] press = new Anim[7];
    /** A key lights up the moment it goes down and lets go quickly, so fast clicking stays readable. */
    private static final float RELEASE_MS = 90f;

    public KeystrokesWidget() {
        super("keystrokes", "Keystrokes", "Shows your movement keys and mouse buttons.", Icon.KEYBOARD, false, Anchor.BOTTOM_RIGHT, -12, -12,
                "keys", "wasd", "cps");
        hide(align);
        for (int i = 0; i < press.length; i++) {
            press[i] = new Anim(0f, RELEASE_MS);
        }
    }

    private boolean boxes() {
        return !style.is(Style.MINIMAL);
    }

    private boolean panel() {
        return style.is(Style.PANEL);
    }

    private static final float PAD = 8f;
    /** The one card is the same picture a little smaller. */
    private static final float SMALL = 0.74f;

    /** The bare letters need their shadow. */
    @Override
    public boolean textShadow() {
        return super.textShadow() || !boxes();
    }

    @Override
    public float width(boolean preview) {
        return panel() ? FULL * SMALL + PAD * 2 : FULL;
    }

    private float mouseRow() {
        return cps.on() ? 50f : 38f;
    }

    @Override
    public float height(boolean preview) {
        float h = KEY * 2 + GAP + (mouse.on() ? GAP + mouseRow() : 0) + (space.on() ? GAP + SPACE : 0);
        return panel() ? h * SMALL + PAD * 2 : h;
    }

    private static String keyName(KeyBinding kb, String fallback) {
        String s = kb.getBoundKeyLocalizedText().getString();
        return s.isEmpty() || s.length() > 3 ? fallback : s.toUpperCase(java.util.Locale.ROOT);
    }

    /** How lit a key is: full at once while held, fading over {@link #RELEASE_MS} after. */
    private static float level(Anim anim, boolean down) {
        if (down) {
            anim.snap(1f);
        }
        return anim.target(down).get();
    }

    /** One key with its top-left at (x, y); {@code label} null draws the space bar's line. */
    private void key(DrawContext ctx, float x, float y, float w, float h, String label, String sub, int slot, boolean down, float alpha) {
        float p = level(press[slot], down);
        int acc = accentColor();
        float cx = x + w / 2f;
        float cy = y + h / 2f;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(cx, cy);
        float s = boxes() ? 1f - 0.05f * p : 1f + 0.10f * p;
        ctx.getMatrices().scale(s, s);
        ctx.getMatrices().translate(-cx, -cy);
        int text = Tokens.textPrimary();
        if (boxes()) {
            float r = Math.min(12f, h / 2f);
            if (panel()) {
                Paint.fill(ctx, x, y, w, h, r, Colors.withAlpha(0xFFFFFFFF, 0.045f * alpha));
            } else {
                HudKit.surface(ctx, this, x, y, w, h, r, alpha);
            }
            if (p > 0.01f) {
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(accented() ? Tokens.gradientEnd() : Colors.lerp(acc, 0xFFFFFFFF, 0.18f), 0.92f * p * alpha),
                        Colors.withAlpha(accented() ? Tokens.gradientStart() : acc, 0.88f * p * alpha));
                Paint.borderV(ctx, x, y, w, h, r, 1.2f, Colors.withAlpha(0xFFFFFFFF, 0.55f * p * alpha), Colors.withAlpha(0xFFFFFFFF, 0.12f * p * alpha));
            }
        } else {
            text = Colors.lerp(text, acc, p);
        }
        if (label == null) {
            float lw = boxes() ? 40f : 46f;
            int c = boxes() ? Colors.lerp(HudKit.muted(), 0xFFFFFFFF, p) : text;
            Paint.fill(ctx, cx - lw / 2f, cy - 1.5f, lw, 3f, 1.5f, Colors.withAlpha(c, alpha));
        } else {
            boolean word = label.length() > 1;
            HudKit.textCentered(ctx, this, label, cx, sub == null ? cy : cy - 8.5f, word ? 16f : 20f, Weight.SEMIBOLD, Colors.withAlpha(text, alpha));
            if (sub != null) {
                HudKit.textCentered(ctx, this, sub, cx, cy + 10.5f, HudKit.SMALL, Weight.MEDIUM,
                        Colors.withAlpha(Colors.lerp(HudKit.muted(), 0xFFFFFFFF, boxes() ? p : 0f), alpha));
            }
        }
        ctx.getMatrices().popMatrix();
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        if (panel()) {
            HudKit.surface(ctx, this, 0, 0, width(preview), height(preview), HudKit.CARD_R + 2, alpha);
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(PAD, PAD);
            ctx.getMatrices().scale(SMALL, SMALL);
            float unit = HudKit.measureIn(HudManager.unit() * drawScale() * SMALL);
            keys(ctx, alpha);
            HudKit.measureIn(unit);
            ctx.getMatrices().popMatrix();
        } else {
            keys(ctx, alpha);
        }
    }

    private void keys(DrawContext ctx, float alpha) {
        var o = mc.options;
        float step = KEY + GAP;
        key(ctx, step, 0, KEY, KEY, keyName(o.forwardKey, "W"), null, 0, o.forwardKey.isPressed(), alpha);
        key(ctx, 0, step, KEY, KEY, keyName(o.leftKey, "A"), null, 1, o.leftKey.isPressed(), alpha);
        key(ctx, step, step, KEY, KEY, keyName(o.backKey, "S"), null, 2, o.backKey.isPressed(), alpha);
        key(ctx, step * 2, step, KEY, KEY, keyName(o.rightKey, "D"), null, 3, o.rightKey.isPressed(), alpha);
        float y = step * 2;
        if (mouse.on()) {
            float mw = (FULL - GAP) / 2f;
            float mh = mouseRow();
            key(ctx, 0, y, mw, mh, "LMB", cps.on() ? CpsTracker.left() + " CPS" : null, 4, o.attackKey.isPressed(), alpha);
            key(ctx, mw + GAP, y, mw, mh, "RMB", cps.on() ? CpsTracker.right() + " CPS" : null, 5, o.useKey.isPressed(), alpha);
            y += mh + GAP;
        }
        if (space.on()) {
            key(ctx, 0, y, FULL, SPACE, null, null, 6, o.jumpKey.isPressed(), alpha);
        }
    }
}
