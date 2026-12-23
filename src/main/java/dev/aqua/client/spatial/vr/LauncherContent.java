package dev.aqua.client.spatial.vr;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.spatial.AirPainter;
import dev.aqua.client.spatial.AirWindow;
import dev.aqua.client.spatial.SpatialStyle;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

/** The launcher of the home: apps, open windows and surroundings. */
final class LauncherContent extends UiContent {
    static final int APPS = 0, OPEN = 1, PLACES = 2;
    private static final String[] TABS = {"Apps", "Open windows", "Surroundings"};
    private static final Icon[] TAB_ICONS = {Icon.GRID, Icon.LAYERS, Icon.SUN};

    int tab;
    private int page;
    private final boolean clear = glassLook();
    private final IconSheet sheet = new IconSheet();
    private List<VrApp> apps = VrApps.list();
    /** Where each icon of the page is: centre x, y, size, lit 0-1; read again when it is drawn in the world. */
    private float[][] spots = new float[0][];
    private int first;

    @Override
    public String title() {
        return "Home";
    }

    @Override
    public int[] size() {
        return clear ? new int[]{760, 430} : new int[]{700, 420};
    }

    @Override
    public float metres() {
        return clear ? 2.35f : 2.1f;
    }

    @Override
    public float radius() {
        return 26;
    }

    @Override
    public boolean glass() {
        return !clear || tab != APPS;
    }

    @Override
    public int tint() {
        return clear ? 0x80434B57 : 0xE61B2027;
    }

    @Override
    public float pointerLift() {
        return tab == APPS ? 0.075f : 0;
    }

    @Override
    public float idleRate() {
        return 2;
    }

    @Override
    public void tick() {
        apps = VrApps.list();
        sheet.update(apps, clear);
    }

    @Override
    public void resized(int w, int h) {
        sheet.update(apps, clear);
    }

    @Override
    public void closed() {
        sheet.close();
    }

    @Override
    protected void draw(DrawContext ctx, float w, float h, float delta) {
        if (clear) {
            drawClear(ctx, w, h);
        } else {
            drawPanels(ctx, w, h);
        }
        if (tab != APPS) {
            spots = new float[0][];
        }
    }

    // ------------------------------------------------------------------ the two looks

    private void drawPanels(DrawContext ctx, float w, float h) {
        float rail = 172;
        R2D.roundCorners(ctx, 0, 0, rail, h, 26, R2D.LEFT, 0x33000000);
        R2D.textMid(ctx, "Home", 24, 36, 19, SEMI, INK);
        for (int i = 0; i < 3; i++) {
            int t = i;
            float y = 64 + i * 44;
            float v = zone("tab" + i, 12, y, rail - 24, 38, () -> tab = t);
            float on = ease("on" + i, tab == i ? 1 : 0);
            R2D.round(ctx, 12, y, rail - 24, 38, 12, Colors.lerp(Colors.withAlpha(0xFFFFFF, 0.09f * v), 0xFFF2F4F7, on));
            int ink = Colors.lerp(INK, 0xFF171B21, on);
            R2D.icon(ctx, TAB_ICONS[i], 24, y + 11, 16, ink);
            R2D.textMid(ctx, TABS[i], 50, y + 19, 12, MEDIUM, ink);
            int n = VrHome.windows().size();
            if (i == OPEN && n > 0) {
                R2D.textRight(ctx, String.valueOf(n), rail - 24, y + 19, 11, MEDIUM, Colors.withAlpha(ink, 0.7f));
            }
        }
        R2D.textMid(ctx, "Look at something and click.", 24, h - 44, 9.5f, REGULAR, FAINT);
        R2D.textMid(ctx, "Drag the bar under a window", 24, h - 31, 9.5f, REGULAR, FAINT);
        R2D.textMid(ctx, "to move it. It stays there.", 24, h - 18, 9.5f, REGULAR, FAINT);
        float x = rail + 24, iw = w - rail - 48;
        header(ctx, TABS[tab], x, 36);
        if (tab == APPS) {
            int cols = 4, rows = 3, per = cols * rows;
            paging(ctx, per, x + iw / 2, h - 16);
            float cw = (iw - 3 * 12) / cols, ch = 100;
            int n = Math.min(per, apps.size() - first);
            float[][] s = new float[n][];
            for (int i = 0; i < n; i++) {
                VrApp a = apps.get(first + i);
                float cx = x + i % cols * (cw + 12), cy = 62 + i / cols * (ch + 11);
                float v = zone("app." + a.id(), cx, cy, cw, ch, () -> VrHome.launch(a));
                R2D.round(ctx, cx, cy, cw, ch, 16, Colors.withAlpha(0xFFFFFF, 0.055f + 0.10f * v));
                R2D.outlineGradientV(ctx, cx, cy, cw, ch, 16, 0.8f, R2D.ALL, Colors.withAlpha(0xFFFFFF, 0.10f + 0.35f * v), Colors.withAlpha(0xFFFFFF, 0.03f + 0.1f * v));
                label(ctx, a.name(), cx + cw / 2, cy + ch - 16, 11.5f, cw - 12);
                s[i] = new float[]{cx + cw / 2, cy + 42, 52, v};
            }
            spots = s;
        } else if (tab == OPEN) {
            windows(ctx, x, 62, iw, h - 62 - 20);
        } else {
            places(ctx, x, 62, iw, h - 62 - 24);
        }
    }

    private void drawClear(DrawContext ctx, float w, float h) {
        // The tabs hang in their own capsule at the left.
        float ry = h / 2 - 78;
        if (tab == APPS) {
            R2D.shadow(ctx, 8, ry + 6, 52, 156, 26, 18, 0x40000000);
            R2D.round(ctx, 8, ry, 52, 156, 26, 0x9E3A424D);
            R2D.outlineGradientV(ctx, 8, ry, 52, 156, 26, 1, R2D.ALL, 0x80FFFFFF, 0x1FFFFFFF);
        } else {
            R2D.round(ctx, 14, ry, 52, 156, 26, 0x1FFFFFFF);
        }
        float rx = tab == APPS ? 34 : 40;
        for (int i = 0; i < 3; i++) {
            int t = i;
            round(ctx, "tab" + i, TAB_ICONS[i], rx, ry + 28 + i * 50, 19, tab == i, () -> tab = t);
        }
        float x = 92, iw = w - x - 32;
        if (tab == APPS) {
            // Rows of 4, 5 and 4 round icons, like a honeycomb.
            int per = 13;
            paging(ctx, per, w / 2, h - 12);
            int n = Math.min(per, apps.size() - first);
            int[] rows = n <= 5 ? new int[]{n} : n <= 9 ? new int[]{n / 2, n - n / 2} : n == 10 ? new int[]{3, 4, 3} : n == 11 ? new int[]{4, 3, 4}
                    : n == 12 ? new int[]{4, 4, 4} : new int[]{4, 5, 4};
            float step = 122, tall = 124;
            float top = (h - 16 - rows.length * tall) / 2;
            float[][] s = new float[n][];
            int i = 0;
            for (int r = 0; r < rows.length; r++) {
                float sx = w / 2 + 14 - (rows[r] - 1) * step / 2;
                for (int c = 0; c < rows[r]; c++, i++) {
                    VrApp a = apps.get(first + i);
                    float cx = sx + c * step, cy = top + r * tall + 44;
                    float v = zone("app." + a.id(), cx - 42, cy - 42, 84, 104, () -> VrHome.launch(a));
                    float tw = R2D.width(a.name(), 12.5f, MEDIUM);
                    R2D.shadow(ctx, cx - tw / 2, cy + 50, tw, 11, 5, 9, 0x73000000);
                    label(ctx, a.name(), cx, cy + 56, 12.5f, step - 6);
                    s[i] = new float[]{cx, cy, 74, v};
                }
            }
            spots = s;
        } else {
            header(ctx, TABS[tab], x, 38);
            if (tab == OPEN) {
                windows(ctx, x, 66, iw, h - 66 - 20);
            } else {
                places(ctx, x, 66, iw, h - 66 - 24);
            }
        }
    }

    private static void label(DrawContext ctx, String s, float cx, float cy, float size, float max) {
        R2D.textCentered(ctx, dev.aqua.client.render.font.AquaFont.ellipsize(s, max, size, MEDIUM), cx, cy, size, MEDIUM, INK);
    }

    private void paging(DrawContext ctx, int per, float cx, float y) {
        int pages = Math.max(1, (apps.size() + per - 1) / per);
        page = Math.max(0, Math.min(pages - 1, page));
        first = page * per;
        if (pages > 1) {
            for (int i = 0; i < pages; i++) {
                int t = i;
                float px = cx + (i - (pages - 1) / 2f) * 18;
                float v = zone("page" + i, px - 9, y - 10, 18, 20, () -> page = t);
                R2D.circle(ctx, px, y, 3 + v, Colors.withAlpha(0xFFFFFF, i == page ? 0.95f : 0.35f + 0.3f * v));
            }
        }
    }

    @Override
    public void scroll(float x, float y, double horizontal, double vertical) {
        if (tab == APPS) {
            page += vertical < 0 ? 1 : -1;
        } else {
            super.scroll(x, y, horizontal, vertical);
        }
    }

    // ------------------------------------------------------------------ open windows

    private void windows(DrawContext ctx, float x, float y, float w, float h) {
        List<AirWindow> open = VrHome.windows();
        if (open.isEmpty()) {
            empty(ctx, Icon.LAYERS, "Nothing is open", "Apps you open appear here, so you can find a window again or close it.", x + w / 2, y + h / 2);
            return;
        }
        float row = 52, off = scrolled(open.size() * row - h);
        R2D.pushClip(ctx, x - 4, y, w + 8, h);
        for (int i = 0; i < open.size(); i++) {
            AirWindow o = open.get(i);
            float ry = y + i * row - off;
            if (ry < y - row || ry > y + h) {
                continue;
            }
            String id = "w" + System.identityHashCode(o);
            boolean seen = ry >= y - 4 && ry + 44 <= y + h + 4;
            float v = seen ? zone(id, x, ry, w, 44, () -> VrHome.show(o)) : 0;
            R2D.round(ctx, x, ry, w, 44, 13, Colors.withAlpha(0xFFFFFF, 0.06f + 0.09f * v));
            VrApp a = o.app == null ? null : VrApps.byId(o.app);
            if (a != null) {
                IconSheet.plate(ctx, a, x + 9, ry + 8, 28, clear);
            } else {
                R2D.round(ctx, x + 9, ry + 8, 28, 28, clear ? 14 : 8, 0xFF66717F);
                R2D.icon(ctx, o.content.icon(), x + 15, ry + 14, 16, INK);
            }
            R2D.textMid(ctx, dev.aqua.client.render.font.AquaFont.ellipsize(o.content.title(), w - 210, 12.5f, MEDIUM), x + 48, ry + 16, 12.5f, MEDIUM, INK);
            R2D.textMid(ctx, o.minimised() ? "Put away" : o.pinned() ? "Pinned in the world" : "Open", x + 48, ry + 31, 9.5f, REGULAR, SOFT);
            if (seen) {
                round(ctx, id + "x", Icon.CLOSE, x + w - 24, ry + 22, 13, false, o::close);
                round(ctx, id + "m", o.minimised() ? Icon.EYE : Icon.CHEVRON_DOWN, x + w - 58, ry + 22, 13, false, () -> {
                    if (o.minimised()) {
                        VrHome.show(o);
                    } else {
                        o.minimise(true);
                    }
                });
                round(ctx, id + "p", Icon.PIN, x + w - 92, ry + 22, 13, o.pinned(), () -> o.pin(!o.pinned()));
            }
        }
        R2D.popClip(ctx);
    }

    // ------------------------------------------------------------------ surroundings

    private void places(DrawContext ctx, float x, float y, float w, float h) {
        VrMode m = VrMode.get();
        VrMode.Place[] all = VrMode.Place.values();
        float cw = (w - 2 * 14) / 3, ch = Math.min(190, h - 80);
        for (int i = 0; i < all.length; i++) {
            VrMode.Place p = all[i];
            float cx = x + i * (cw + 14);
            float v = zone("place" + i, cx, y, cw, ch, () -> {
                m.place.set(p);
                Surroundings.reset();
            });
            boolean on = m.place.is(p);
            float r = 18;
            preview(ctx, p, cx, y, cw, ch, r);
            R2D.roundGradientVCorners(ctx, cx, y + ch - 46, cw, 46, r, R2D.BOTTOM, 0x00000000, 0xA6000000);
            R2D.textCentered(ctx, p.displayName(), cx + cw / 2, y + ch - 17, 12, MEDIUM, 0xFFFFFFFF);
            R2D.outline(ctx, cx, y, cw, ch, r, on ? 2.4f : 1f, on ? SpatialStyle.accent() : Colors.withAlpha(0xFFFFFF, 0.16f + 0.5f * v));
            if (on) {
                R2D.circle(ctx, cx + cw - 18, y + 18, 9, SpatialStyle.accent());
                R2D.icon(ctx, Icon.CHECK, cx + cw - 23.5f, y + 12.5f, 11, 0xFFFFFFFF);
            }
        }
        float ty = y + ch + 22;
        String text = Surroundings.dismissed() ? "Your world came back by itself. Choose a place again to return to it."
                : "Lake and stars hide the game around you. Your world comes back when you take damage, when a monster is in view or when you walk away from the middle.";
        for (String line : wrap(text, w, 11)) {
            R2D.textMid(ctx, line, x, ty, 11, REGULAR, SOFT);
            ty += 15;
        }
    }

    /** A small sketch of each place. */
    private static void preview(DrawContext ctx, VrMode.Place p, float x, float y, float w, float h, float r) {
        switch (p) {
            case WORLD -> {
                R2D.roundGradientV(ctx, x, y, w, h, r, 0xFF7DB7F2, 0xFFCDE6FA);
                R2D.roundGradientVCorners(ctx, x, y + h * 0.55f, w, h * 0.45f, r, R2D.BOTTOM, 0xFF79B457, 0xFF4F8237);
                float u = w / 12;
                R2D.rect(ctx, x + u * 2, y + h * 0.55f - u, u * 3, u, 0xFF6DA84D);
                R2D.rect(ctx, x + u * 8.4f, y + h * 0.55f - u * 2.1f, u * 0.8f, u * 2.1f, 0xFF7A5A38);
                R2D.rect(ctx, x + u * 7.3f, y + h * 0.55f - u * 4.2f, u * 3, u * 2.2f, 0xFF4C8A3A);
                R2D.rect(ctx, x + u * 8, y + h * 0.55f - u * 5f, u * 1.6f, u * 0.9f, 0xFF57994A);
            }
            case LAKE -> {
                R2D.roundGradientV(ctx, x, y, w, h, r, 0xFF2B3557, 0xFFF0A27A);
                R2D.pushClip(ctx, x, y, w, h - r);
                for (int i = 0; i < 3; i++) {
                    int c = new int[]{0xFF8C7C9C, 0xFF5A5C7E, 0xFF2B3550}[i];
                    float base = y + h * 0.66f;
                    for (int k = 0; k <= (int) w; k += 2) {
                        float t = k / w * 9 + i * 2.3f;
                        float up = (float) (Math.abs(Math.sin(t * 0.9 + i)) * 0.6 + Math.abs(Math.sin(t * 2.1)) * 0.25) * h * (0.34f - i * 0.08f) + 6;
                        R2D.rect(ctx, x + k + (k == 0 ? 1.4f : 0), base - up, 2, up, c);
                    }
                }
                R2D.popClip(ctx);
                R2D.roundGradientVCorners(ctx, x, y + h * 0.66f, w, h * 0.34f, r, R2D.BOTTOM, 0xFF8A6A7C, 0xFF1C2740);
            }
            case STARS -> {
                R2D.roundGradientV(ctx, x, y, w, h, r, 0xFF0A0F22, 0xFF1A2140);
                for (int i = 0; i < 46; i++) {
                    float sx = (i * 73 % 97) / 97f, sy = (i * 41 % 89) / 89f;
                    R2D.circle(ctx, x + 8 + sx * (w - 16), y + 8 + sy * (h - 16), 0.5f + (i % 5) * 0.16f, Colors.withAlpha(0xDCE8FF, 0.35f + (i % 4) * 0.2f));
                }
                float cx = x + w * 0.66f, cy = y + h * 0.36f, pr = w * 0.2f;
                R2D.shadow(ctx, cx - pr, cy - pr, pr * 2, pr * 2, pr, 14, 0x804A86E0);
                R2D.roundGradientV(ctx, cx - pr, cy - pr, pr * 2, pr * 2, pr, 0xFFB9DAF2, 0xFF12305C);
            }
        }
    }

    // ------------------------------------------------------------------ icons standing in front

    @Override
    public void renderWorld(AirPainter p, float opacity) {
        float[][] s = spots;
        if (s.length == 0) {
            return;
        }
        for (int i = 0; i < s.length; i++) {
            float v = s[i][3], size = s[i][2] * (1 + 0.13f * v), cx = s[i][0], cy = s[i][1];
            float lift = 0.02f + 0.045f * v;
            float r = clear ? size / 2 : size * 0.27f;
            p.glow(cx - size / 2, cy - size / 2 + 3 + 4 * v, size, size, r, 14 + 10 * v, p.hair() * 2, Colors.withAlpha(0, (0.34f + 0.12f * v) * opacity));
            if (v > 0.02f) {
                p.glow(cx - size / 2, cy - size / 2, size, size, r, 16, lift - 0.004f, Colors.withAlpha(0xFFFFFF, 0.22f * v * opacity));
            }
            p.flush();
            sheet.draw(p, first + i, cx, cy, size, lift, opacity);
            p.flush();
        }
    }
}
