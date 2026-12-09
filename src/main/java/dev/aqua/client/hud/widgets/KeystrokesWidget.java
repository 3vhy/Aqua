package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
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
 * Your movement keys and mouse buttons as you press them. Minimal: just the letters, W above
 * A S D, then LMB and RMB with their clicks per second, and a thin line for Space; a pressed key
 * turns the accent colour and grows a little. Boxes: the same keys on small glass tiles.
 */
public final class KeystrokesWidget extends HudWidget {
    public enum Style implements EnumSetting.Displayable {
        MINIMAL("Minimal"), BOXES("Boxes");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Style", Style.MINIMAL));
    private final BoolSetting mouse = add(new BoolSetting("mouse", "Mouse buttons", true));
    private final BoolSetting cps = add(new BoolSetting("cps", "Clicks per second", true).describe("Under LMB and RMB").visibleWhen(mouse::on));
    private final BoolSetting space = add(new BoolSetting("space", "Space bar", true));

    /** Distance between key centres. */
    private static final float K = 44f;
    private static final float KEY = 38f;
    private static final float LETTER = 17f;
    private final Anim[] press = new Anim[7];
    /** A key lights up the moment it goes down and lets go quickly, so fast clicking stays readable. */
    private static final float RELEASE_MS = 60f;

    public KeystrokesWidget() {
        super("keystrokes", "Keystrokes", "Shows your movement keys and mouse buttons.", Icon.KEYBOARD, false, Anchor.BOTTOM_RIGHT, -16, -16,
                "keys", "wasd", "cps");
        shadow.withDefault(true);
        background.withDefault(false);
        hide(align);
        for (int i = 0; i < press.length; i++) {
            press[i] = new Anim(0f, RELEASE_MS);
        }
    }

    /** Keys are read at a glance from the corner of your eye: drawn half as large again as the rest. */
    @Override
    public float unitScale() {
        return 1.5f;
    }

    private boolean boxes() {
        return style.is(Style.BOXES);
    }

    @Override
    public float width(boolean preview) {
        return K * 2 + KEY;
    }

    private float mouseRowH() {
        return cps.on() ? 42 : 30;
    }

    @Override
    public float height(boolean preview) {
        float h = K + KEY;
        if (mouse.on()) {
            h += 8 + mouseRowH();
        }
        if (space.on()) {
            h += boxes() ? 6 + 12 : 14;
        }
        return h;
    }

    private static String keyName(KeyBinding kb, String fallback) {
        String s = kb.getBoundKeyLocalizedText().getString();
        if (s.isEmpty()) {
            return fallback;
        }
        return s.length() > 3 ? fallback : s.toUpperCase();
    }

    /** How lit a key is: full at once while held, fading over {@link #RELEASE_MS} after. */
    private static float level(Anim anim, boolean down) {
        if (down) {
            anim.snap(1f);
        }
        return anim.target(down).get();
    }

    /** One key centred at (cx, cy): its tile (Boxes) and its label, which grows a little while held. */
    private void key(DrawContext ctx, float cx, float cy, float w, float h, String label, String sub, Anim anim, boolean down, float alpha) {
        float p = level(anim, down);
        int acc = accentColor();
        if (boxes()) {
            HudKit.surface(ctx, this, cx - w / 2f, cy - h / 2f, w, h, 8, alpha);
            if (p > 0.01f) {
                Paint.fill(ctx, cx - w / 2f, cy - h / 2f, w, h, 8, Colors.withAlpha(acc, 0.25f * p * alpha));
                Paint.border(ctx, cx - w / 2f, cy - h / 2f, w, h, 8, 1f, Colors.withAlpha(acc, p * alpha));
            }
        }
        int c = Colors.lerp(Tokens.textPrimary(), acc, p);
        float grow = 1f + 0.12f * p;
        float size = (label.length() > 1 ? 15f : LETTER) * grow;
        float ly = sub == null ? cy : cy - 7;
        HudKit.textCentered(ctx, this, label, cx, ly, size, Weight.SEMIBOLD, Colors.withAlpha(c, alpha));
        if (sub != null) {
            HudKit.textCentered(ctx, this, sub, cx, cy + 10, 11f, Weight.MEDIUM, Colors.withAlpha(Tokens.textSecondary(), alpha * 0.9f));
        }
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        var o = mc.options;
        float c0 = KEY / 2f;
        key(ctx, c0 + K, c0, KEY, KEY, keyName(o.forwardKey, "W"), null, press[0], o.forwardKey.isPressed(), alpha);
        key(ctx, c0, c0 + K, KEY, KEY, keyName(o.leftKey, "A"), null, press[1], o.leftKey.isPressed(), alpha);
        key(ctx, c0 + K, c0 + K, KEY, KEY, keyName(o.backKey, "S"), null, press[2], o.backKey.isPressed(), alpha);
        key(ctx, c0 + K * 2, c0 + K, KEY, KEY, keyName(o.rightKey, "D"), null, press[3], o.rightKey.isPressed(), alpha);
        float y = K + KEY;
        float full = K * 2 + KEY;
        if (mouse.on()) {
            y += 8;
            float mh = mouseRowH();
            float mw = (full - 6) / 2f;
            key(ctx, mw / 2f, y + mh / 2f, mw, mh, "LMB", cps.on() ? CpsTracker.left() + " CPS" : null, press[4], o.attackKey.isPressed(), alpha);
            key(ctx, full - mw / 2f, y + mh / 2f, mw, mh, "RMB", cps.on() ? CpsTracker.right() + " CPS" : null, press[5], o.useKey.isPressed(), alpha);
            y += mh;
        }
        if (space.on()) {
            float p = level(press[6], o.jumpKey.isPressed());
            int acc = accentColor();
            if (boxes()) {
                y += 6;
                HudKit.surface(ctx, this, 0, y, full, 12, 6, alpha);
                Paint.fill(ctx, full / 2f - 16, y + 5, 32, 2, 1, Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), acc, p), alpha));
            } else {
                float lw = 40 + 10 * p;
                if (textShadow()) {
                    Paint.fill(ctx, full / 2f - lw / 2f + 0.6f, y + 9, lw, 2.5f, 1.25f, Colors.withAlpha(0xFF000000, 0.4f * alpha));
                }
                Paint.fill(ctx, full / 2f - lw / 2f, y + 8, lw, 2.5f, 1.25f,
                        Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), acc, p), alpha * (0.7f + 0.3f * p)));
            }
        }
    }
}
