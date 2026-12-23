package dev.aqua.client.donut.kit;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.design.menu.Gui;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.texture.PlayerSkinCache;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Controls of the glass windows (Donut SMP and Trapping): buttons, fields, segments, chips, scroll
 * areas, player heads, items and small charts, on clear glass with one accent. Drawn in the points
 * of {@link GlassScreen}, with {@link Gui} for input. Every control has an id, so the in-game tests
 * can click it where it really is.
 */
public final class Kit {
    public static final int WHITE = 0xFFFFFFFF;
    public static final int GOOD = 0xFF46D39A;
    public static final int WARN = 0xFFFFC04D;
    public static final int BAD = 0xFFFF6B81;

    public enum Style { ACCENT, GLASS, QUIET, DANGER }

    public final Gui g;
    public DrawContext ctx;
    public float a = 1f;
    /** An item whose tooltip the screen shows after everything else. */
    @Nullable ItemStack itemTip;

    private static final Map<String, float[]> AREAS = new HashMap<>();
    private static long frame;
    private static float pixelsPerPoint = 1f;

    public Kit(Gui g) {
        this.g = g;
    }

    public void begin(DrawContext c, float alpha, float pixels) {
        ctx = c;
        a = alpha;
        g.alpha = alpha;
        itemTip = null;
        frame++;
        pixelsPerPoint = pixels;
    }

    // ------------------------------------------------------------------ places, for the tests

    private boolean area(String id, float x, float y, float w, float h) {
        float[] r = AREAS.computeIfAbsent(id, k -> new float[5]);
        r[0] = g.absX(x);
        r[1] = g.absY(y);
        r[2] = w;
        r[3] = h;
        r[4] = frame;
        return g.hover(x, y, w, h);
    }

    /** The middle of a control in window pixels, or null when it was not drawn in the last frame. */
    @Nullable
    public static double[] center(String id) {
        float[] r = AREAS.get(id);
        return r == null || r[4] < frame - 1 ? null : new double[]{(r[0] + r[2] / 2f) * pixelsPerPoint, (r[1] + r[3] / 2f) * pixelsPerPoint};
    }

    // ------------------------------------------------------------------ colours and text

    public int text() {
        return Colors.withAlpha(Tokens.textPrimary(), a);
    }

    public int soft() {
        return Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), 0.35f), a);
    }

    public int faint() {
        return Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.textMuted(), 0.35f), a);
    }

    public int accent() {
        return Colors.withAlpha(Colors.lerp(Tokens.accent(), WHITE, 0.18f), a);
    }

    public int fade(int c) {
        return Colors.fade(c, a);
    }

    public int white(float alpha) {
        return Colors.withAlpha(WHITE, alpha * a);
    }

    public int black(float alpha) {
        return Colors.withAlpha(0xFF000000, alpha * a);
    }

    public float label(String s, float x, float cy, float size, Weight w, int color) {
        return R2D.textMid(ctx, s, x, cy, size, w, color);
    }

    public float label(String s, float x, float cy, float size, Weight w, int color, float max) {
        return R2D.textMid(ctx, AquaFont.ellipsize(s, max, size, w), x, cy, size, w, color);
    }

    public void right(String s, float right, float cy, float size, Weight w, int color) {
        R2D.textRight(ctx, s, right, cy, size, w, color);
    }

    public void middle(String s, float cx, float cy, float size, Weight w, int color) {
        R2D.textCentered(ctx, s, cx, cy, size, w, color);
    }

    public static float width(String s, float size, Weight w) {
        return AquaFont.width(s, size, w);
    }

    /** Text broken into lines at spaces; returns the height used. */
    public float paragraph(String s, float x, float y, float max, float size, Weight w, int color) {
        float lh = size * 1.45f;
        float cy = y + lh / 2f;
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (width(next, size, w) > max && !line.isEmpty()) {
                label(line.toString(), x, cy, size, w, color);
                cy += lh;
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(next);
            }
        }
        label(line.toString(), x, cy, size, w, color);
        return cy + lh / 2f - y;
    }

    public void section(String s, float x, float cy) {
        label(s, x, cy, 11.5f, Weight.SEMIBOLD, soft());
    }

    // ------------------------------------------------------------------ surfaces

    /** A sheet of lighter glass lying on the window. */
    public void pane(float x, float y, float w, float h, float r) {
        R2D.round(ctx, x, y, w, h, r, white(0.055f));
        R2D.outlineGradientV(ctx, x, y, w, h, r, 0.8f, R2D.ALL, white(0.17f), white(0.045f));
    }

    /** Notes where something clickable is; true while the mouse is over it. */
    public boolean spot(String id, float x, float y, float w, float h) {
        return area(id, x, y, w, h);
    }

    /** A pane that reacts to the mouse; {@code on} marks it as chosen. Returns true when clicked. */
    public boolean card(String id, float x, float y, float w, float h, float r, boolean on) {
        boolean over = area(id, x, y, w, h);
        float hov = g.hoverFade(id, over);
        float sel = g.spring(id + "#sel", on ? 1f : 0f, Motion.SNAPPY).target(on).get01();
        R2D.round(ctx, x, y, w, h, r, white(0.05f + 0.045f * hov));
        if (sel > 0.004f) {
            R2D.round(ctx, x, y, w, h, r, Colors.withAlpha(Tokens.accent(), 0.20f * sel * a));
        }
        R2D.outlineGradientV(ctx, x, y, w, h, r, 0.8f + sel * 0.6f, R2D.ALL,
                Colors.lerp(white(0.16f + 0.14f * hov), Colors.withAlpha(Colors.lerp(Tokens.accent(), WHITE, 0.3f), 0.95f * a), sel),
                Colors.lerp(white(0.045f + 0.05f * hov), Colors.withAlpha(Tokens.accent(), 0.6f * a), sel));
        if (g.click(x, y, w, h)) {
            UiSounds.click(1.05f);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ buttons

    public static float buttonWidth(String label, @Nullable Icon icon) {
        return width(label, 12.5f, Weight.SEMIBOLD) + (icon != null ? 20 : 0) + 28;
    }

    public boolean button(String id, float x, float y, float w, float h, String label, @Nullable Icon icon, Style style) {
        return button(id, x, y, w, h, label, icon, style, true, null);
    }

    /** A pill button. When it cannot be used it is dim and {@code why} is its tooltip. */
    public boolean button(String id, float x, float y, float w, float h, String label, @Nullable Icon icon, Style style, boolean enabled,
                          @Nullable String why) {
        boolean over = area(id, x, y, w, h);
        float hov = g.hoverFade(id, over && enabled);
        float press = g.spring(id + "#press", 0f, Motion.SNAPPY).target(over && enabled && g.down).get01();
        float r = h / 2f;
        float k = enabled ? 1f : 0.45f;
        int ink = Colors.fade(text(), k);
        ctx.getMatrices().pushMatrix();
        if (press > 0.002f) {
            float s = 1f - 0.03f * press;
            ctx.getMatrices().translate(x + w / 2f, y + h / 2f);
            ctx.getMatrices().scale(s, s);
            ctx.getMatrices().translate(-x - w / 2f, -y - h / 2f);
        }
        switch (style) {
            case ACCENT -> {
                int c = Tokens.accent();
                R2D.roundGradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(c, WHITE, 0.16f + 0.10f * hov), a * k),
                        Colors.withAlpha(Colors.lerp(c, WHITE, 0.08f * hov), a * k));
                R2D.outlineGradientV(ctx, x, y, w, h, r, 0.8f, R2D.ALL, white(0.45f * k), white(0.08f * k));
                ink = Colors.withAlpha(Tokens.onAccent(), a * k);
            }
            case DANGER -> {
                R2D.round(ctx, x, y, w, h, r, Colors.withAlpha(BAD, (0.16f + 0.12f * hov) * a * k));
                R2D.outline(ctx, x, y, w, h, r, 0.8f, Colors.withAlpha(BAD, (0.45f + 0.2f * hov) * a * k));
                ink = Colors.withAlpha(Colors.lerp(BAD, WHITE, 0.45f), a * k);
            }
            case QUIET -> R2D.round(ctx, x, y, w, h, r, white(0.09f * hov));
            default -> {
                R2D.roundGradientV(ctx, x, y, w, h, r, white((0.13f + 0.07f * hov) * k), white((0.07f + 0.05f * hov) * k));
                R2D.outlineGradientV(ctx, x, y, w, h, r, 0.8f, R2D.ALL, white((0.28f + 0.12f * hov) * k), white(0.07f * k));
            }
        }
        String s = AquaFont.ellipsize(label, w - (icon != null ? 20 : 0) - 14, 12.5f, Weight.SEMIBOLD);
        float lw = width(s, 12.5f, Weight.SEMIBOLD) + (icon != null ? 20 : 0);
        float lx = x + (w - lw) / 2f;
        if (icon != null) {
            R2D.icon(ctx, icon, lx, y + h / 2f - 7, 14, ink);
            lx += 20;
        }
        label(s, lx, y + h / 2f, 12.5f, Weight.SEMIBOLD, ink);
        ctx.getMatrices().popMatrix();
        if (over && why != null) {
            g.tooltip(why);
        }
        if (g.click(x, y, w, h)) {
            UiSounds.click(enabled ? 1f : 0.7f);
            return enabled;
        }
        return false;
    }

    /** A small round button with an icon. */
    public boolean round(String id, float x, float y, float size, Icon icon, @Nullable String tip) {
        return round(id, x, y, size, icon, tip, false);
    }

    public boolean round(String id, float x, float y, float size, Icon icon, @Nullable String tip, boolean on) {
        boolean over = area(id, x, y, size, size);
        float hov = g.hoverFade(id, over);
        R2D.round(ctx, x, y, size, size, size / 2f, on ? Colors.withAlpha(Tokens.accent(), 0.85f * a) : white(0.08f + 0.09f * hov));
        R2D.outlineGradientV(ctx, x, y, size, size, size / 2f, 0.8f, R2D.ALL, white(0.24f + 0.1f * hov), white(0.06f));
        float s = size * 0.48f;
        R2D.icon(ctx, icon, x + (size - s) / 2f, y + (size - s) / 2f, s, on ? Colors.withAlpha(Tokens.onAccent(), a) : Colors.lerp(soft(), text(), hov));
        if (over && tip != null) {
            g.tooltip(tip);
        }
        if (g.click(x, y, size, size)) {
            UiSounds.click(1f);
            return true;
        }
        return false;
    }

    /** A filter chip. Returns true when clicked; {@code x + chipWidth(label)} is where the next one goes. */
    public boolean chip(String id, float x, float y, String label, boolean on) {
        float w = chipWidth(label);
        float h = 26;
        boolean over = area(id, x, y, w, h);
        float hov = g.hoverFade(id, over);
        float sel = g.spring(id + "#sel", on ? 1f : 0f, Motion.SNAPPY).target(on).get01();
        R2D.round(ctx, x, y, w, h, h / 2f, white(0.06f + 0.06f * hov));
        R2D.round(ctx, x, y, w, h, h / 2f, Colors.withAlpha(Tokens.accent(), 0.9f * sel * a));
        R2D.outlineGradientV(ctx, x, y, w, h, h / 2f, 0.8f, R2D.ALL, white(0.18f + 0.14f * Math.max(hov, sel)), white(0.05f));
        middle(label, x + w / 2f, y + h / 2f, 12f, Weight.MEDIUM, Colors.lerp(soft(), Colors.withAlpha(Tokens.onAccent(), a), sel));
        if (g.click(x, y, w, h)) {
            UiSounds.click(1.05f);
            return true;
        }
        return false;
    }

    public static float chipWidth(String label) {
        return width(label, 12f, Weight.MEDIUM) + 24;
    }

    /** A row of choices with a sliding highlight. Returns the chosen index. */
    public int segments(String id, float x, float y, float w, float h, String[] labels, int chosen) {
        R2D.round(ctx, x, y, w, h, h / 2f, black(0.22f));
        R2D.outlineGradientV(ctx, x, y, w, h, h / 2f, 0.8f, R2D.ALL, black(0.25f), white(0.12f));
        float sw = (w - 6) / labels.length;
        float px = x + 3 + sw * g.spring(id + "#x", chosen, Motion.STANDARD).target(chosen).get();
        R2D.roundGradientV(ctx, px, y + 3, sw, h - 6, h / 2f - 3, white(0.26f), white(0.16f));
        R2D.outlineGradientV(ctx, px, y + 3, sw, h - 6, h / 2f - 3, 0.8f, R2D.ALL, white(0.38f), white(0.08f));
        int out = chosen;
        for (int i = 0; i < labels.length; i++) {
            float sx = x + 3 + sw * i;
            boolean over = area(id + "." + i, sx, y, sw, h);
            middle(AquaFont.ellipsize(labels[i], sw - 8, 12f, Weight.SEMIBOLD), sx + sw / 2f, y + h / 2f, 12f, Weight.SEMIBOLD, i == chosen ? text() : over ? text() : soft());
            if (g.click(sx, y, sw, h) && i != chosen) {
                UiSounds.click(1.05f);
                out = i;
            }
        }
        return out;
    }

    public boolean toggle(String id, float x, float y, boolean on) {
        float w = 40;
        float h = 24;
        area(id, x, y, w, h);
        float t = g.onSpring(id, on);
        float t1 = Math.max(0f, Math.min(1f, t));
        R2D.round(ctx, x, y, w, h, h / 2f, white(0.14f));
        R2D.round(ctx, x, y, w, h, h / 2f, Colors.withAlpha(Tokens.accent(), t1 * a));
        R2D.outlineGradientV(ctx, x, y, w, h, h / 2f, 0.8f, R2D.ALL, black(0.18f), white(0.14f));
        float kx = x + 2 + (w - h) * Math.max(-0.03f, Math.min(1.03f, t));
        R2D.shadow(ctx, kx, y + 3, h - 4, h - 4, h / 2f - 2, 4, black(0.35f));
        R2D.round(ctx, kx, y + 2, h - 4, h - 4, h / 2f - 2, Colors.withAlpha(WHITE, a));
        if (g.click(x, y, w, h)) {
            UiSounds.toggle(!on);
            return !on;
        }
        return on;
    }

    // ------------------------------------------------------------------ text fields

    /** A text field in a recessed well. Returns its text. */
    public String field(String id, float x, float y, float w, float h, String value, String hint, int max, @Nullable Icon icon,
                        @Nullable Consumer<String> change, @Nullable Consumer<String> submit) {
        boolean over = area(id, x, y, w, h);
        float hov = g.hoverFade(id, over);
        float f = g.spring(id + "#focus", 0f, Motion.FADE).target(g.focused(id)).get01();
        float r = Math.min(h / 2f, 16);
        R2D.round(ctx, x, y, w, h, r, black(0.24f - 0.04f * hov));
        R2D.outlineGradientV(ctx, x, y, w, h, r, 0.8f + 0.7f * f, R2D.ALL, Colors.lerp(black(0.3f), accent(), f), Colors.lerp(white(0.16f + 0.08f * hov), accent(), f));
        float fx = x + 13;
        if (icon != null) {
            R2D.icon(ctx, icon, x + 11, y + h / 2f - 7, 14, soft());
            fx = x + 32;
        }
        return g.field(id, fx, y, x + w - 12 - fx, h, value, hint, max, Type.BUTTON, change, submit);
    }

    /** A field for a secret: it shows dots, never the text. */
    public String secret(String id, float x, float y, float w, float h, String value, String hint, int max, Consumer<String> submit) {
        float was = g.alpha;
        String[] out = {value};
        // The text itself is drawn fully transparent; dots stand in for it.
        String shown = value.isEmpty() ? hint : "";
        g.alpha = 0f;
        out[0] = field(id, x, y, w, h, value, "", max, Icon.LOCK, null, submit);
        g.alpha = was;
        float tx = x + 32;
        if (out[0].isEmpty()) {
            label(shown, tx, y + h / 2f, 13, Weight.MEDIUM, faint());
        } else {
            label("•".repeat(Math.min(out[0].length(), (int) ((w - 110) / 8))), tx, y + h / 2f, 13, Weight.MEDIUM, text());
            right(String.valueOf(out[0].length()), x + w - 13, y + h / 2f, 11.5f, Weight.MEDIUM, faint());
        }
        return out[0];
    }

    // ------------------------------------------------------------------ scrolling

    private final Map<String, float[]> scrolls = new HashMap<>();
    private String scrollId;
    private float[] view;

    /** Starts a scrolling area; draw from y = 0 and finish with {@link #endScroll}. */
    public void beginScroll(String id, float x, float y, float w, float h) {
        scrollId = id;
        float[] s = scrolls.computeIfAbsent(id, k -> new float[2]);
        float limit = Math.max(0, s[1] - h);
        float by = g.scrollIn(x, y, w, h);
        s[0] = Math.max(0, Math.min(limit, s[0] - by * 64));
        Spring sp = g.spring(id + "#scroll", 0f, Motion.GLIDE).target(s[0]);
        view = new float[]{x, y, w, h};
        g.pushClip(x, y, w, h);
        g.translate(x, y - sp.get());
    }

    /** First and last y inside a scroll area that can be seen (skip what is outside). */
    public boolean visible(float y, float h) {
        float off = g.spring(scrollId + "#scroll", 0f, Motion.GLIDE).peek();
        return y + h > off - 4 && y < off + view[3] + 4;
    }

    public void endScroll(float contentHeight) {
        g.untranslate();
        g.popClip();
        float[] s = scrolls.get(scrollId);
        s[1] = contentHeight;
        float x = view[0];
        float y = view[1];
        float w = view[2];
        float h = view[3];
        float limit = contentHeight - h;
        if (limit <= 1) {
            return;
        }
        String id = scrollId + "#bar";
        float th = Math.max(28, h * h / contentHeight);
        float pos = Math.max(0, Math.min(1, g.spring(scrollId + "#scroll", 0f, Motion.GLIDE).peek() / limit));
        float bx = x + w + 3;
        boolean over = g.hover(bx - 4, y, 12, h);
        boolean drag = g.drag(id, bx - 4, y, 12, h);
        float hov = g.hoverFade(id, over || drag);
        if (drag) {
            s[0] = Math.max(0, Math.min(limit, (g.my - y - th / 2f) / (h - th) * limit));
        }
        R2D.round(ctx, bx, y + pos * (h - th), 4, th, 2, white(0.16f + 0.2f * hov));
    }

    public void scrollTop(String id) {
        float[] s = scrolls.get(id);
        if (s != null) {
            s[0] = 0;
        }
    }

    // ------------------------------------------------------------------ pictures

    /** An item icon {@code size} points wide, with its count. */
    public void item(ItemStack st, float x, float y, float size, boolean count) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(size / 16f, size / 16f);
        ctx.drawItem(st, 0, 0);
        ctx.getMatrices().popMatrix();
        if (count && st.getCount() > 1) {
            String n = String.valueOf(st.getCount());
            float s = Math.max(10.5f, size * 0.34f);
            float r = x + size + 3;
            float cy = y + size - s * 0.35f;
            right(n, r + 0.8f, cy + 0.9f, s, Weight.BOLD, black(0.75f));
            right(n, r, cy, s, Weight.BOLD, Colors.withAlpha(WHITE, a));
        }
    }

    /** Shows an item's real tooltip when the mouse is over the area. */
    public void itemTip(ItemStack st, float x, float y, float w, float h) {
        if (g.hover(x, y, w, h)) {
            itemTip = st;
        }
    }

    private static final Map<String, Supplier<PlayerSkinCache.Entry>> SKINS = new HashMap<>();

    /**
     * A player's face. Players on this server come from the tab list; others are asked for once by
     * Minecraft's own skin service, as for a player head block.
     */
    public void head(@Nullable String uuid, String name, float x, float y, float size) {
        Identifier skin = skin(uuid, name);
        float r = size * 0.24f;
        if (skin == null) {
            R2D.round(ctx, x, y, size, size, r, white(0.12f));
            middle(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT), x + size / 2f, y + size / 2f, size * 0.5f, Weight.BOLD, soft());
            return;
        }
        int c = Colors.withAlpha(WHITE, a);
        R2D.textureRegionNearest(ctx, skin, x, y, size, size, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, c);
        R2D.textureRegionNearest(ctx, skin, x, y, size, size, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, c);
        R2D.outline(ctx, x - 0.5f, y - 0.5f, size + 1, size + 1, 2, 0.8f, white(0.25f));
    }

    @Nullable
    private static Identifier skin(@Nullable String uuid, String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() != null && !name.isEmpty()) {
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(name);
            if (e != null) {
                return e.getSkinTextures().body().texturePath();
            }
        }
        if (uuid == null || uuid.length() < 32) {
            return null;
        }
        if (SKINS.size() > 400) {
            SKINS.clear();
        }
        Supplier<PlayerSkinCache.Entry> s = SKINS.computeIfAbsent(uuid, k -> {
            try {
                String u = k.replace("-", "");
                UUID id = UUID.fromString(u.substring(0, 8) + "-" + u.substring(8, 12) + "-" + u.substring(12, 16) + "-" + u.substring(16, 20) + "-" + u.substring(20, 32));
                return mc.getPlayerSkinCache().getSupplier(ProfileComponent.ofDynamic(id));
            } catch (RuntimeException e) {
                return () -> null;
            }
        });
        PlayerSkinCache.Entry e = s.get();
        return e == null ? null : e.getTextures().body().texturePath();
    }

    // ------------------------------------------------------------------ messages

    /** A turning arc while something loads. */
    public void spinner(float cx, float cy, float r) {
        float t = (System.currentTimeMillis() % 1000) / 1000f;
        for (int i = 0; i < 10; i++) {
            double an = Math.PI * 2 * (i / 10f + (Motion.reduced() ? 0 : t));
            R2D.circle(ctx, cx + (float) Math.cos(an) * r, cy + (float) Math.sin(an) * r, r * 0.17f, white(0.10f + 0.07f * i));
        }
    }

    /** A centred message with an icon (nothing found, no key, offline). */
    public void message(float x, float y, float w, float h, Icon icon, String title, String help) {
        float cx = x + w / 2f;
        float cy = y + h / 2f - 26;
        R2D.round(ctx, cx - 26, cy - 26, 52, 52, 17, white(0.08f));
        R2D.outlineGradientV(ctx, cx - 26, cy - 26, 52, 52, 17, 0.8f, R2D.ALL, white(0.24f), white(0.05f));
        R2D.icon(ctx, icon, cx - 12, cy - 12, 24, text());
        middle(title, cx, cy + 46, 15, Weight.SEMIBOLD, text());
        float max = Math.min(w - 40, 380);
        if (width(help, 12.5f, Weight.REGULAR) <= max) {
            middle(help, cx, cy + 68, 12.5f, Weight.REGULAR, soft());
        } else {
            // Two lines of about the same length, in the middle.
            String[] words = help.split(" ");
            int cut = 1;
            float best = Float.MAX_VALUE;
            for (int i = 1; i < words.length; i++) {
                float a = width(String.join(" ", java.util.Arrays.copyOfRange(words, 0, i)), 12.5f, Weight.REGULAR);
                float b = width(String.join(" ", java.util.Arrays.copyOfRange(words, i, words.length)), 12.5f, Weight.REGULAR);
                if (Math.max(a, b) < best) {
                    best = Math.max(a, b);
                    cut = i;
                }
            }
            if (best <= w - 20) {
                middle(String.join(" ", java.util.Arrays.copyOfRange(words, 0, cut)), cx, cy + 68, 12.5f, Weight.REGULAR, soft());
                middle(String.join(" ", java.util.Arrays.copyOfRange(words, cut, words.length)), cx, cy + 86, 12.5f, Weight.REGULAR, soft());
            } else {
                paragraph(help, cx - max / 2f, cy + 59, max, 12.5f, Weight.REGULAR, soft());
            }
        }
    }

    /** A number with a small label above it. */
    public void stat(float x, float y, float w, String label, String value, int color) {
        label(label, x, y + 7, 11.5f, Weight.MEDIUM, soft(), w);
        label(value, x, y + 26, 18, Weight.SEMIBOLD, color, w);
    }

    /** Runs {@code draw} at a lower opacity. */
    public void faded(float f, Runnable draw) {
        float was = a;
        a *= f;
        g.alpha = a;
        draw.run();
        a = was;
        g.alpha = was;
    }

    public void shadow(float x, float y, float w, float h, float r, float spread, float alpha) {
        Paint.shadow(ctx, x, y, w, h, r, spread, 4, alpha * a);
    }
}
