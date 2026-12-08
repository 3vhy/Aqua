package dev.aqua.client.design;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * A living style guide of the design system (milestone 1): tokens, type, every surface and
 * control state, the orbit ring and the motion presets, on the real menu backdrop. Opened with
 * Ctrl + the menu key. Wide windows show two columns of sections, narrow ones a single scrolling
 * column, as the menus will.
 */
public final class StyleGuideScreen extends Screen {
    private static final Identifier EMBLEM = Identifier.of("aqua", "textures/gui/emblem.png");

    private record Tab(String label, Icon icon) {}

    private static final Tab[] TABS = {
            new Tab("Profile", Icon.SMILE), new Tab("Render", Icon.EYE), new Tab("Player", Icon.USER),
            new Tab("Utility", Icon.WRENCH), new Tab("HUD", Icon.GRID), new Tab("Cosmetics", Icon.SPARKLES),
            new Tab("Settings", Icon.GEAR), new Tab("Configs", Icon.LAYERS)
    };

    private record Sample(String name, String desc, Icon icon, String key) {}

    private static final Sample[] CARDS = {
            new Sample("Sky", "Eight living skies, from starlight to snow", Icon.ORBIT, "R"),
            new Sample("Ambience", "Glowing motes that drift through the world", Icon.SPARKLES, null),
            new Sample("Mist", "A soft mist that settles low over the land", Icon.MIST, null),
            new Sample("Afterglow", "The fallen fade into drifting light", Icon.GHOST, null),
    };

    @Nullable private final Screen parent;
    private final Spring open = new Spring(0f, Motion.STANDARD);
    private boolean closing;
    private final Spring[] tabMorph = new Spring[TABS.length];
    private final Spring[] tabHover = new Spring[TABS.length];
    private int activeTab = 1;
    private final Spring[] cardOn = new Spring[CARDS.length];
    private final Spring[] cardHover = new Spring[CARDS.length];
    private final Spring toggleA = new Spring(0f, Motion.SNAPPY);
    private final Spring toggleB = new Spring(1f, Motion.SNAPPY);
    private final Spring orbit = new Spring(0f, Motion.BOUNCY);
    private int orbitTarget;
    private final Spring scroll = new Spring(0f, Motion.GLIDE);
    private float scrollTarget;
    private float contentH;
    private float viewTop;
    private float viewH;
    private final Spring searchHover = new Spring(0f, Motion.FADE);

    // Hit areas from the last frame (logical px, content space for scrolled ones).
    private final List<Hit> hits = new ArrayList<>();

    private record Hit(float x, float y, float w, float h, boolean scrolled, Runnable action) {
        boolean contains(float mx, float my, float scrollY) {
            float yy = scrolled ? y - scrollY : y;
            return mx >= x && mx <= x + w && my >= yy && my <= yy + h;
        }
    }

    private static float[][] curves;

    public StyleGuideScreen(@Nullable Screen parent) {
        super(Text.literal("Aqua design system"));
        this.parent = parent;
        open.target(1f);
        for (int i = 0; i < TABS.length; i++) {
            tabMorph[i] = new Spring(i == activeTab ? 1f : 0f, Motion.BOUNCY);
            tabHover[i] = new Spring(0f, Motion.FADE);
        }
        for (int i = 0; i < CARDS.length; i++) {
            cardOn[i] = new Spring(i < 2 ? 1f : 0f, Motion.SNAPPY);
            cardHover[i] = new Spring(0f, Motion.FADE);
        }
    }

    /** For the in-game tests: forces a hover state on a card so screenshots show it. */
    private int forcedHover = -1;

    public void setForcedHover(int card) {
        forcedHover = card;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        if (closing) {
            return;
        }
        closing = true;
        open.target(0f);
        if (Motion.reduced()) {
            client.setScreen(parent);
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Backdrop.draw(ctx, width, height, open.get01());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (closing && open.get() < 0.02f) {
            client.setScreen(parent);
            return;
        }
        float a = open.get01();
        float mx = Logical.fromGui(mouseX);
        float my = Logical.fromGui(mouseY);
        hits.clear();
        Logical.push(ctx);
        float w = Logical.width();
        float h = Logical.height();
        // Open: fade + scale from 0.96 about the centre.
        float s = Motion.OPEN_SCALE + (1f - Motion.OPEN_SCALE) * open.get();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(w / 2f, h / 2f);
        ctx.getMatrices().scale(s, s);
        ctx.getMatrices().translate(-w / 2f, -h / 2f);

        boolean narrow = Logical.narrow();
        float pad = narrow ? 20 : 48;
        topBar(ctx, w, pad, mx, my, a, narrow);
        float headerY = narrow ? 74 : 112;
        Type.PAGE_TITLE.draw(ctx, "Design system", pad, headerY, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.draw(ctx, "Tokens, type and surfaces of the new menus", pad, headerY + 38,
                Colors.withAlpha(Tokens.textSecondary(), a));
        int active = 0;
        for (Spring sp : cardOn) {
            if (sp.target() > 0.5f) {
                active++;
            }
        }
        String count = active + " of " + CARDS.length + " active";
        float cw = Type.BODY_MEDIUM.width(count);
        Paint.dot(ctx, w - pad - cw - 12, headerY + 17, 3f, Tokens.accent(), a);
        Type.BODY_MEDIUM.drawMid(ctx, count, w - pad - cw, headerY + 17, Colors.withAlpha(Tokens.textSecondary(), a));

        viewTop = headerY + 74;
        viewH = h - viewTop - 52;
        float maxScroll = Math.max(0, contentH - viewH);
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        scroll.target(scrollTarget);
        float sy = scroll.get();
        R2D.pushClip(ctx, 0, viewTop - 12, w, viewH + 24);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, -sy);
        float cmy = my + sy;
        float y;
        if (narrow) {
            float colW = w - pad * 2;
            y = viewTop;
            y = cards(ctx, pad, y, colW, mx, cmy, a) + 28;
            y = controls(ctx, pad, y, colW, mx, cmy, a) + 28;
            y = orbit(ctx, pad, y, colW, a) + 28;
            y = colours(ctx, pad, y, colW, a) + 28;
            y = type(ctx, pad, y, colW, a) + 28;
            y = motion(ctx, pad, y, colW, a);
        } else {
            float gap = 40;
            float leftW = Math.min(4 * Tokens.CARD_W + 3 * Tokens.GAP, (w - pad * 2 - gap) * 0.54f);
            float rightX = pad + leftW + gap;
            float rightW = w - pad - rightX;
            float ly = cards(ctx, pad, viewTop, leftW, mx, cmy, a) + 28;
            ly = controls(ctx, pad, ly, leftW, mx, cmy, a) + 28;
            ly = type(ctx, pad, ly, leftW, a);
            float ry = orbit(ctx, rightX, viewTop, rightW, a) + 28;
            ry = colours(ctx, rightX, ry, rightW, a) + 28;
            ry = motion(ctx, rightX, ry, rightW, a);
            y = Math.max(ly, ry);
        }
        contentH = y - viewTop + 8;
        ctx.getMatrices().popMatrix();
        R2D.popClip(ctx);
        if (maxScroll > 1) {
            scrollbar(ctx, w - 10, viewTop, viewH, sy, maxScroll, a);
        }
        String hint = narrow ? "Click a swatch for the accent  ·  Scroll the orbit  ·  Esc to close"
                : "Click a swatch to change the accent  ·  Click cards and toggles  ·  Scroll the orbit  ·  Esc to close";
        Type.HINT.drawCentered(ctx, Type.HINT.fit(hint, w - pad * 2), w / 2f, h - 26, Colors.withAlpha(Tokens.textMuted(), a));
        ctx.getMatrices().popMatrix();
        Logical.pop(ctx);
    }

    // ------------------------------------------------------------------ top bar

    private void topBar(DrawContext ctx, float w, float pad, float mx, float my, float a, boolean narrow) {
        float cy = narrow ? 34 : 44;
        // Logo mark + wordmark
        Paint.glow(ctx, pad, cy - 13, 26, 26, 13, 12, Tokens.glow(0.25f * a));
        R2D.texture(ctx, EMBLEM, pad, cy - 13, 26, 26, Colors.withAlpha(0xFFFFFF, a));
        if (!narrow) {
            Type.WORDMARK.drawMid(ctx, "Aqua", pad + 38, cy, Colors.withAlpha(Tokens.textPrimary(), a));
        }
        // Tab strip. In the narrow layout it shares the logo's row and its tabs shrink to fit.
        float ts = Tokens.TAB_SIZE;
        float gap = 8;
        float stripX = pad + 26 + 12;
        if (narrow) {
            gap = 6;
            float label = 8 + Type.BUTTON.width(TABS[activeTab].label()) + 16;
            float avail = w - pad - stripX;
            ts = Math.max(24f, Math.min(Tokens.TAB_SIZE, (avail - label - gap * (TABS.length - 1)) / TABS.length));
        }
        float total = 0;
        float[] widths = new float[TABS.length];
        for (int i = 0; i < TABS.length; i++) {
            tabMorph[i].target(i == activeTab);
            float full = ts + 8 + Type.BUTTON.width(TABS[i].label()) + 16;
            widths[i] = ts + (full - ts) * Math.max(0f, tabMorph[i].get());
            total += widths[i] + (i > 0 ? gap : 0);
        }
        float x = narrow ? stripX + Math.max(0f, (w - pad - stripX - total) / 2f) : (w - total) / 2f;
        float tcy = cy;
        float half = ts / 2f;
        for (int i = 0; i < TABS.length; i++) {
            float tw = widths[i];
            float tx = x;
            float ty = tcy - half;
            boolean over = mx >= tx && mx <= tx + tw && my >= ty && my <= ty + ts;
            tabHover[i].target(over);
            float m = Math.max(0f, Math.min(1f, tabMorph[i].get()));
            float hov = tabHover[i].get01();
            if (m < 0.999f) {
                Paint.glassButton(ctx, tx, ty, tw, ts, hov, (1f - m) * a);
            }
            if (m > 0.001f) {
                Paint.accentPill(ctx, tx, ty, tw, ts, m, m * a);
            }
            float is = 17f * ts / Tokens.TAB_SIZE;
            float iconX = tx + (ts - is) / 2f + (14 * ts / Tokens.TAB_SIZE - (ts - is) / 2f) * m;
            int iconColor = Colors.lerp(Colors.lerp(Tokens.ICON_OFF, Tokens.textPrimary(), hov * 0.6f), 0xFFFFFFFF, m);
            Paint.icon(ctx, TABS[i].icon(), iconX, tcy - is / 2f, is, Colors.withAlpha(iconColor, a));
            if (m > 0.02f) {
                R2D.pushClip(ctx, tx, ty, tw, ts);
                Type.BUTTON.drawMid(ctx, TABS[i].label(), iconX + is + 8, tcy, Colors.withAlpha(0xFFFFFF, m * a));
                R2D.popClip(ctx);
            }
            final int idx = i;
            hits.add(new Hit(tx, ty, tw, ts, false, () -> activeTab = idx));
            x += tw + gap;
        }
        // Search pill
        if (!narrow) {
            float sw = 128;
            float sx = w - pad - sw;
            boolean over = mx >= sx && mx <= sx + sw && my >= cy - 18 && my <= cy + 18;
            searchHover.target(over);
            Paint.glassButton(ctx, sx, cy - 18, sw, 36, searchHover.get01(), a);
            Paint.icon(ctx, Icon.SEARCH, sx + 14, cy - 7, 14, Colors.withAlpha(Tokens.textSecondary(), a));
            Type.BODY_MEDIUM.drawMid(ctx, "Search", sx + 36, cy, Colors.withAlpha(Tokens.textSecondary(), a));
            Paint.keycap(ctx, "/", null, sx + sw - 30, cy, 0, a);
        }
    }

    // ------------------------------------------------------------------ sections

    private float cards(DrawContext ctx, float x, float y, float w, float mx, float my, float a) {
        Paint.sectionLabel(ctx, "Cards", x, y + 6, a);
        y += 24;
        int cols = Math.max(2, Math.min(4, (int) ((w + Tokens.GAP) / (Tokens.CARD_W + Tokens.GAP))));
        float cw = (w - Tokens.GAP * (cols - 1)) / cols;
        float ch = Tokens.CARD_H;
        for (int i = 0; i < CARDS.length; i++) {
            float cx = x + (i % cols) * (cw + Tokens.GAP);
            float cy = y + (i / cols) * (ch + Tokens.GAP);
            boolean over = (mx >= cx && mx <= cx + cw && my >= cy && my <= cy + ch) || i == forcedHover;
            cardHover[i].target(over);
            card(ctx, CARDS[i], cx, cy, cw, ch, cardHover[i].get01(), cardOn[i].get(), a);
            final int idx = i;
            hits.add(new Hit(cx, cy, cw, ch, true, () -> cardOn[idx].target(cardOn[idx].target() < 0.5f)));
        }
        int rows = (CARDS.length + cols - 1) / cols;
        return y + rows * ch + (rows - 1) * Tokens.GAP;
    }

    /** A module card exactly as the category page will draw it. */
    private static void card(DrawContext ctx, Sample s, float x, float y, float w, float h, float hover, float on, float a) {
        float on01 = Math.max(0f, Math.min(1f, on));
        Paint.card(ctx, x, y, w, h, hover, on01, a);
        float tile = Tokens.ICON_TILE;
        float p = Tokens.CARD_PAD;
        Paint.iconTile(ctx, s.icon(), x + p, y + p, tile, on01, a);
        float tx = x + w - p - Tokens.TOGGLE_W;
        // The toggle and the settings glyph sit on the tile's upper half, as in the reference cards.
        float rowY = y + p + 13;
        Paint.toggle(ctx, tx, rowY - Tokens.TOGGLE_H / 2f, on, hover, a);
        Paint.icon(ctx, Icon.SLIDERS, tx - 27, rowY - 7, 14,
                Colors.withAlpha(Colors.lerp(Tokens.ICON_OFF, Tokens.textPrimary(), hover * 0.5f), 0.75f * a));
        Type.CARD_TITLE.draw(ctx, s.name(), x + p, y + 58, Colors.withAlpha(Tokens.textPrimary(), a));
        float descMax = w - p * 2 - (s.key() != null ? 26 : 0);
        Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(s.desc(), descMax), x + p, y + 75, Colors.withAlpha(Tokens.textSecondary(), a));
        if (s.key() != null) {
            float kw = Type.CHIP.width(s.key()) + 12;
            Paint.keycap(ctx, s.key(), null, x + w - 12 - Math.max(18, kw), y + h - 20, 0, 0.9f * a);
        }
    }

    private float controls(DrawContext ctx, float x, float y, float w, float mx, float my, float a) {
        Paint.sectionLabel(ctx, "Controls", x, y + 6, a);
        y += 30;
        float rowH = 46;
        List<float[]> placed = new ArrayList<>();
        float cx = x;
        float cy = y;
        // Each control is (width, draw); placed left to right, wrapping.
        float[] widths = {Tokens.TOGGLE_W, Tokens.TOGGLE_W, 190, 190, 146, 128, 128, 200};
        for (int i = 0; i < widths.length; i++) {
            if (cx + widths[i] > x + w + 0.5f) {
                cx = x;
                cy += rowH;
            }
            placed.add(new float[]{cx, cy + rowH / 2f - 10});
            cx += widths[i] + 22;
        }
        float mid;
        // 0, 1: toggles off and on
        float[] p0 = placed.get(0);
        mid = p0[1] + 10;
        Paint.toggle(ctx, p0[0], mid - Tokens.TOGGLE_H / 2f, toggleA.get(), 0, a);
        hits.add(new Hit(p0[0], mid - 10, Tokens.TOGGLE_W, 20, true, () -> toggleA.target(toggleA.target() < 0.5f)));
        float[] p1 = placed.get(1);
        mid = p1[1] + 10;
        Paint.toggle(ctx, p1[0], mid - Tokens.TOGGLE_H / 2f, toggleB.get(), 0, a);
        hits.add(new Hit(p1[0], mid - 10, Tokens.TOGGLE_W, 20, true, () -> toggleB.target(toggleB.target() < 0.5f)));
        // 2, 3: sliders with values
        float[] p2 = placed.get(2);
        mid = p2[1] + 10;
        Paint.slider(ctx, p2[0], mid, 130, 0.33f, 0, a);
        Type.BODY_MEDIUM.drawRight(ctx, "1.00×", p2[0] + 190, mid, Colors.withAlpha(Tokens.textPrimary(), a));
        float[] p3 = placed.get(3);
        mid = p3[1] + 10;
        Paint.slider(ctx, p3[0], mid, 130, 0.6f, 1, a);
        Type.BODY_MEDIUM.drawRight(ctx, "60%", p3[0] + 190, mid, Colors.withAlpha(Tokens.textPrimary(), a));
        // 4: stepper pill
        float[] p4 = placed.get(4);
        mid = p4[1] + 10;
        stepper(ctx, p4[0], mid, 146, "Nebula", 0, 4, a);
        // 5: key cap
        float[] p5 = placed.get(5);
        mid = p5[1] + 10;
        Paint.keycap(ctx, "Right Shift", Icon.SHIFT, p5[0], mid, 0, a);
        // 6: primary button
        float[] p6 = placed.get(6);
        mid = p6[1] + 10;
        primaryButton(ctx, p6[0], mid, "Click GUI", a);
        // 7: count pill
        float[] p7 = placed.get(7);
        mid = p7[1] + 10;
        countPill(ctx, p7[0], mid, "25 modules  ·  4 active", a);
        return cy + rowH;
    }

    private static void stepper(DrawContext ctx, float x, float cy, float w, String value, int index, int count, float a) {
        float h = 34;
        Paint.glassButton(ctx, x, cy - h / 2f, w, h, 0, a);
        float pw = Type.BODY_MEDIUM.width(value) + 30;
        float px = x + (w - pw) / 2f;
        Paint.accentPill(ctx, px, cy - 13, pw, 26, 0.6f, a);
        Type.BODY_MEDIUM.drawCentered(ctx, value, x + w / 2f, cy - 1.5f, Colors.withAlpha(0xFFFFFFFF, a));
        for (int i = 0; i < count; i++) {
            float dx = x + w / 2f + (i - (count - 1) / 2f) * 5f;
            Paint.circle(ctx, dx, cy + 9, i == index ? 1.6f : 1.1f, Colors.withAlpha(0xFFFFFFFF, (i == index ? 0.95f : 0.45f) * a));
        }
        Paint.icon(ctx, Icon.CHEVRON_LEFT, x + 9, cy - 6, 12, Colors.withAlpha(Tokens.textSecondary(), a));
        Paint.icon(ctx, Icon.CHEVRON_RIGHT, x + w - 21, cy - 6, 12, Colors.withAlpha(Tokens.textSecondary(), a));
    }

    private static void primaryButton(DrawContext ctx, float x, float cy, String label, float a) {
        float h = 38;
        float w = Type.BUTTON.width(label) + 48;
        Paint.shadow(ctx, x, cy - h / 2f, w, h, h / 2f, 12, 4, 0.4f * a);
        Paint.gradientV(ctx, x, cy - h / 2f, w, h, h / 2f, Colors.withAlpha(0xFF241446, 0.95f * a), Colors.withAlpha(0xFF160C2C, 0.95f * a));
        Paint.borderV(ctx, x, cy - h / 2f, w, h, h / 2f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.16f * a), Colors.withAlpha(0xFFFFFFFF, 0.04f * a));
        Paint.dot(ctx, x + 18, cy, 3f, Tokens.accent(), a);
        Type.BUTTON.drawMid(ctx, label, x + 28, cy, Colors.withAlpha(Tokens.textPrimary(), a));
    }

    private static void countPill(DrawContext ctx, float x, float cy, String text, float a) {
        float h = 28;
        float w = Type.BODY_MEDIUM.width(text) + 34;
        Paint.fill(ctx, x, cy - h / 2f, w, h, h / 2f, Colors.withAlpha(0xFFFFFFFF, 0.07f * a));
        Paint.border(ctx, x, cy - h / 2f, w, h, h / 2f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.10f * a));
        Paint.dot(ctx, x + 14, cy, 2.6f, Tokens.accent(), a);
        Type.BODY_MEDIUM.drawMid(ctx, text, x + 24, cy, Colors.withAlpha(Tokens.textSecondary(), a));
    }

    private float type(DrawContext ctx, float x, float y, float w, float a) {
        Paint.sectionLabel(ctx, "Type · Inter", x, y + 6, a);
        y += 26;
        Object[][] rows = {
                {Type.PAGE_TITLE, "Render", "Page title · 28 Bold"},
                {Type.SECTION_TITLE, "Sky style", "Section · 20 Bold"},
                {Type.CARD_TITLE, "Animation speed", "Card title · 13 SemiBold"},
                {Type.CARD_DESC, "How fast everything drifts", "Description · 11 Regular"},
                {Type.LABEL, "Look", "Label · 10 SemiBold, +1.5 spacing"},
                {Type.WORDMARK, "Aqua", "Wordmark · wide capitals"},
        };
        for (Object[] r : rows) {
            Type t = (Type) r[0];
            float lh = Math.max(t.lineHeight(), 18);
            int color = t == Type.CARD_DESC ? Tokens.textSecondary() : t == Type.LABEL ? Tokens.textSecondary() : Tokens.textPrimary();
            t.drawMid(ctx, (String) r[1], x, y + lh / 2f, Colors.withAlpha(color, a));
            Type.HINT.drawRight(ctx, (String) r[2], x + w, y + lh / 2f, Colors.withAlpha(Tokens.textMuted(), a));
            y += lh + 8;
            Paint.hairline(ctx, x, y - 4, w, a);
        }
        return y;
    }

    private float orbit(DrawContext ctx, float x, float y, float w, float a) {
        Paint.sectionLabel(ctx, "Orbit ring", x, y + 6, a);
        y += 24;
        float h = Math.min(380, w * 0.70f);
        float cx = x + w / 2f;
        float cy = y + h * 0.50f;
        float rx = Math.min(w * 0.42f, 340);
        float ry = rx * 0.34f;
        float tilt = (float) Math.toRadians(-6);
        orbit.target(orbitTarget);
        float rot = orbit.get();
        // Ring: glow, then the crisp line, tilted a little.
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(cx, cy);
        ctx.getMatrices().rotate(tilt);
        Paint.ringGlow(ctx, 0, 0, rx, ry, 1.4f, 10, 0.15f, Colors.withAlpha(Tokens.gradientStart(), 0.30f * a), Colors.withAlpha(Tokens.gradientEnd(), 0.30f * a));
        Paint.ring(ctx, 0, 0, rx, ry, 1.4f, 0.2f, Colors.withAlpha(Tokens.gradientStart(), 0.95f * a), Colors.withAlpha(Tokens.gradientEnd(), 0.95f * a));
        // Nodes sorted back to front; the emblem sits between back and front nodes.
        int n = TABS.length;
        Integer[] order = new Integer[n];
        float[] depth = new float[n];
        float[] px = new float[n];
        float[] py = new float[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
            double th = (i - rot) * 2 * Math.PI / n + Math.PI / 2;
            px[i] = (float) (Math.cos(th) * rx);
            py[i] = (float) (Math.sin(th) * ry);
            depth[i] = (float) ((Math.sin(th) + 1) / 2);
        }
        java.util.Arrays.sort(order, (p, q) -> Float.compare(depth[p], depth[q]));
        boolean emblemDrawn = false;
        int selected = Math.floorMod(Math.round(rot), n);
        for (int k = 0; k < n; k++) {
            int i = order[k];
            if (!emblemDrawn && depth[i] > 0.5f) {
                emblem(ctx, tilt, a);
                emblemDrawn = true;
            }
            node(ctx, TABS[i], px[i], py[i], depth[i], i == selected ? Math.max(0f, 1f - Math.abs(rot - Math.round(rot)) * 2f) : 0f, a);
        }
        if (!emblemDrawn) {
            emblem(ctx, tilt, a);
        }
        ctx.getMatrices().popMatrix();
        hits.add(new Hit(x, y, w, h, true, () -> orbitTarget++));
        Type.SECTION_TITLE.drawCentered(ctx, TABS[selected].label(), cx, y + h - 16, Colors.withAlpha(Tokens.textPrimary(), a));
        return y + h;
    }

    private static void emblem(DrawContext ctx, float tilt, float a) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().rotate(-tilt);
        Paint.radial(ctx, 0, -18, 120, Tokens.glow(0.30f * a));
        R2D.texture(ctx, EMBLEM, -48, -70, 96, 96, Colors.withAlpha(0xFFFFFF, a));
        ctx.getMatrices().popMatrix();
    }

    private static void node(DrawContext ctx, Tab t, float x, float y, float depth, float selected, float a) {
        float size = 28 + 28 * depth + 14 * selected;
        float alpha = (0.45f + 0.55f * depth) * a;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().rotate((float) Math.toRadians(6));
        float r = size / 2f;
        if (selected > 0.01f) {
            Paint.glow(ctx, -r, -r, size, size, r, 22, Tokens.glow(0.55f * selected * a));
            Paint.gradientV(ctx, -r, -r, size, size, r, Colors.withAlpha(Tokens.gradientEnd(), selected * a),
                    Colors.withAlpha(Tokens.gradientStart(), selected * a));
            Paint.borderV(ctx, -r, -r, size, size, r, 1f, Colors.withAlpha(0xFFFFFFFF, 0.3f * selected * a), 0);
        }
        if (selected < 0.99f) {
            Paint.glassButton(ctx, -r, -r, size, size, 0, alpha * (1f - selected));
            // Glass over a moving backdrop reads better with a little body.
            Paint.fill(ctx, -r, -r, size, size, r, Colors.withAlpha(Tokens.bgPanel(), 0.55f * alpha * (1f - selected)));
        }
        float is = size * 0.44f;
        int ic = Colors.lerp(Colors.lerp(Tokens.ICON_OFF, Tokens.textPrimary(), depth * 0.5f), 0xFFFFFFFF, selected);
        Paint.icon(ctx, t.icon(), -is / 2f, -is / 2f, is, Colors.withAlpha(ic, Math.max(alpha, selected * a)));
        if (depth > 0.62f && selected < 0.5f) {
            Type.HINT.drawCentered(ctx, t.label(), 0, r + 12, Colors.withAlpha(Tokens.textSecondary(), (depth - 0.62f) / 0.38f * alpha));
        }
        ctx.getMatrices().popMatrix();
    }

    private float colours(DrawContext ctx, float x, float y, float w, float a) {
        Paint.sectionLabel(ctx, "Colour", x, y + 6, a);
        y += 26;
        Object[][] sw = {
                {"bg.base", Tokens.bgBase(), null}, {"bg.panel", Tokens.bgPanel(), null},
                {"card", Tokens.cardTop(), Tokens.cardBottom()}, {"accent", Tokens.accent(), null},
                {"accent.gradient", Tokens.gradientStart(), Tokens.gradientEnd()}, {"text.primary", Tokens.textPrimary(), null},
                {"text.secondary", Tokens.textSecondary(), null}, {"text.muted", Tokens.textMuted(), null},
                {"toggle.off", Tokens.TOGGLE_OFF_TRACK, null}, {"icon.off", Tokens.ICON_OFF, null},
                {"danger", Tokens.DANGER, null}, {"success", Tokens.SUCCESS, null},
        };
        int cols = Math.max(2, (int) ((w + 10) / 150));
        float tw = (w - 10 * (cols - 1)) / cols;
        float th = 46;
        for (int i = 0; i < sw.length; i++) {
            float tx = x + (i % cols) * (tw + 10);
            float ty = y + (i / cols) * (th + 10);
            Paint.fill(ctx, tx, ty, tw, th, 12, Colors.withAlpha(0xFFFFFFFF, 0.04f * a));
            Paint.border(ctx, tx, ty, tw, th, 12, 1f, Colors.withAlpha(0xFFFFFFFF, 0.06f * a));
            int c1 = (Integer) sw[i][1];
            Integer c2 = (Integer) sw[i][2];
            if (c2 != null && sw[i][0].equals("accent.gradient")) {
                Paint.gradientH(ctx, tx + 8, ty + 8, 30, 30, 9, Colors.fade(c1, a), Colors.fade(c2, a));
            } else if (c2 != null) {
                Paint.gradientV(ctx, tx + 8, ty + 8, 30, 30, 9, Colors.fade(c1, a), Colors.fade(c2, a));
            } else {
                Paint.fill(ctx, tx + 8, ty + 8, 30, 30, 9, Colors.fade(c1, a));
            }
            Paint.border(ctx, tx + 8, ty + 8, 30, 30, 9, 1f, Colors.withAlpha(0xFFFFFFFF, 0.10f * a));
            Type.CARD_DESC.draw(ctx, (String) sw[i][0], tx + 46, ty + 8, Colors.withAlpha(Tokens.textPrimary(), a));
            String hex = Colors.hex(c1, false) + (c2 != null ? " → " + Colors.hex(c2, false) : "");
            Type.HINT.draw(ctx, Type.HINT.fit(hex, tw - 52), tx + 46, ty + 24, Colors.withAlpha(Tokens.textMuted(), a));
        }
        int rows = (sw.length + cols - 1) / cols;
        y += rows * (th + 10) + 6;
        // Accent presets: one colour drives every accent.
        Type.CARD_DESC.drawMid(ctx, "Accent", x, y + 14, Colors.withAlpha(Tokens.textSecondary(), a));
        float px = x + 58;
        for (int c : Tokens.ACCENT_PRESETS) {
            boolean sel = (Tokens.accent() & 0xFFFFFF) == (c & 0xFFFFFF);
            if (sel) {
                Paint.glow(ctx, px, y + 1, 26, 26, 13, 10, Colors.withAlpha(c, 0.5f * a));
                Paint.border(ctx, px - 3, y - 2, 32, 32, 16, 1.5f, Colors.withAlpha(0xFFFFFFFF, 0.9f * a));
            }
            Paint.circle(ctx, px + 13, y + 14, 13, Colors.withAlpha(c, a));
            final int color = c;
            hits.add(new Hit(px, y + 1, 26, 26, true, () -> Aqua.themes().setAccent(color)));
            px += 36;
        }
        return y + 30;
    }

    private float motion(DrawContext ctx, float x, float y, float w, float a) {
        Paint.sectionLabel(ctx, "Motion · springs", x, y + 6, a);
        y += 26;
        if (curves == null) {
            Motion[] ms = {Motion.SNAPPY, Motion.STANDARD, Motion.BOUNCY, Motion.GLIDE};
            curves = new float[ms.length][];
            for (int m = 0; m < ms.length; m++) {
                Spring s = new Spring(0f, ms[m]).target(1f);
                float[] c = new float[61];
                for (int i = 0; i <= 60; i++) {
                    c[i] = s.peek();
                    s.stepRaw(0.01f);
                }
                curves[m] = c;
            }
        }
        String[] names = {"Snappy 220 ms", "Standard 300 ms", "Bouncy 340 ms", "Glide 420 ms"};
        float gh = 120;
        float gw = w - 150;
        Paint.fill(ctx, x, y, gw, gh, 12, Colors.withAlpha(0xFFFFFFFF, 0.035f * a));
        Paint.border(ctx, x, y, gw, gh, 12, 1f, Colors.withAlpha(0xFFFFFFFF, 0.06f * a));
        float gx0 = x + 12;
        float gy0 = y + gh - 16;
        float gx1 = x + gw - 12;
        float gy1 = y + 22;
        Paint.fill(ctx, gx0, gy1, gx1 - gx0, Logical.hairline(), 0, Colors.withAlpha(0xFFFFFFFF, 0.10f * a));
        Paint.fill(ctx, gx0, gy0, gx1 - gx0, Logical.hairline(), 0, Colors.withAlpha(0xFFFFFFFF, 0.10f * a));
        for (int m = 0; m < curves.length; m++) {
            int c = Colors.lerp(Tokens.gradientStart(), Tokens.gradientEnd(), m / 3f);
            if (m == 3) {
                c = Tokens.textSecondary();
            }
            float[] cv = curves[m];
            for (int i = 1; i < cv.length; i++) {
                float ax = gx0 + (gx1 - gx0) * (i - 1) / 60f;
                float bx = gx0 + (gx1 - gx0) * i / 60f;
                float ay = gy0 + (gy1 - gy0) * cv[i - 1];
                float by = gy0 + (gy1 - gy0) * cv[i];
                R2D.line(ctx, ax, ay, bx, by, 1.6f, Colors.withAlpha(c, a));
            }
            Paint.circle(ctx, x + gw + 18, y + 18 + m * 26, 4, Colors.withAlpha(c, a));
            Type.CARD_DESC.drawMid(ctx, names[m], x + gw + 28, y + 18 + m * 26, Colors.withAlpha(Tokens.textSecondary(), a));
        }
        Type.HINT.draw(ctx, "0", gx0, gy0 + 3, Colors.withAlpha(Tokens.textMuted(), a));
        Type.HINT.drawRight(ctx, "600 ms", gx1, gy0 + 9, Colors.withAlpha(Tokens.textMuted(), a));
        return y + gh;
    }

    private static void scrollbar(DrawContext ctx, float x, float y, float h, float scroll, float max, float a) {
        float th = Math.max(36, h * h / (h + max));
        float ty = y + (h - th) * (scroll / max);
        Paint.fill(ctx, x, y, 3, h, 1.5f, Colors.withAlpha(0xFFFFFFFF, 0.05f * a));
        Paint.gradientV(ctx, x, ty, 3, th, 1.5f, Colors.withAlpha(Tokens.gradientEnd(), 0.9f * a), Colors.withAlpha(Tokens.gradientStart(), 0.9f * a));
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        float mx = Logical.fromGui(click.x());
        float my = Logical.fromGui(click.y());
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            for (Hit hit : hits) {
                boolean inView = !hit.scrolled() || (my >= viewTop - 12 && my <= viewTop + viewH + 12);
                if (inView && hit.contains(mx, my, scroll.get())) {
                    hit.action().run();
                    dev.aqua.client.gui.UiSounds.click(1f);
                    return true;
                }
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scrollTarget -= (float) vertical * 60f;
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_RIGHT) {
            orbitTarget++;
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_LEFT) {
            orbitTarget--;
            return true;
        }
        return super.keyPressed(input);
    }

    /** For tests: turns the orbit to a node index. */
    public void turnOrbit(int index) {
        orbitTarget = index;
    }
}
