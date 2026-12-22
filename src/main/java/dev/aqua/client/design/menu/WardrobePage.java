package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Look;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;

import java.util.List;

/** Try things on: a big turntable with you on it, and everything you can wear beside it. */
final class WardrobePage implements Page {
    /** @param module the module with the styles; null for the page of extras */
    private record Rack(String name, String module, float face) {}

    private static final Rack[] RACKS = {new Rack("Characters", "character_skin", 20), new Rack("Wings", "wings", 150), new Rack("Capes", "cape", 160),
            new Rack("Hats", "hats", 20), new Rack("Blades", "knives", 20), new Rack("Extras", null, 20)};
    /** Things worn that are switches, not styles to pick from. */
    private static final List<String> EXTRAS = List.of("halo", "pharaoh_headdress", "orbit", "pet", "floating_relics", "particles", "player_trail", "dash_trail",
            "jump_circles", "jump_effects", "swing_trails", "three_d_hand");

    private final MenuScreen menu;
    private final Turntable table = new Turntable(20);
    private int rack;

    WardrobePage(MenuScreen menu) {
        this.menu = menu;
    }

    @Override
    public String title() {
        return "Wardrobe";
    }

    private float scrollTo = -1;

    @Override
    public float takeScroll() {
        float s = scrollTo;
        scrollTo = -1;
        return s;
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        float a = g.alpha;
        boolean wide = w >= 560;
        float tw = wide ? Math.min(300, w * 0.40f) : w;
        float th = wide ? 430 : 270;
        // Beside a long rack the table stays in view.
        float ty = y;
        if (wide) {
            ty = Math.max(y, g.clipTop() + 8);
        }
        table.draw(g, Look.current(), x, ty, tw, th - 58, "Drag to turn", a);
        actions(g, x, ty + th - 46, tw, a);
        float rx = wide ? x + tw + 20 : x;
        float rw = wide ? w - tw - 20 : w;
        float ry = wide ? y : y + th + 12;
        float start = ry;
        float cx = rx;
        for (int i = 0; i < RACKS.length; i++) {
            float cw = Skin.chipWidth(RACKS[i].name);
            if (cx + cw > rx + rw) {
                cx = rx;
                ry += 40;
            }
            if (Skin.chip(g, "wear.rack." + i, cx, ry + 16, cw, RACKS[i].name, i == rack)) {
                if (rack != i) {
                    table.face(RACKS[i].face);
                    scrollTo = 0;
                }
                rack = i;
            }
            cx += cw + 8;
        }
        ry += 48;
        Rack r = RACKS[rack];
        Module m = r.module != null ? Aqua.modules().byId(r.module) : null;
        List<Looks.Thumb> thumbs = m != null ? Looks.thumbs(m) : List.of();
        if (m != null) {
            ry = header(g, m, rx, ry, rw, a) + 12;
        }
        if (!thumbs.isEmpty()) {
            ry = ModulePage.thumbs(g, "wear." + r.module + ".", thumbs, rx, ry, rw, a);
        } else {
            for (String id : r.module != null ? List.of(r.module) : EXTRAS) {
                Module e = Aqua.modules().byId(id);
                if (e != null && m == null) {
                    ry = header(g, e, rx, ry, rw, a) + 8;
                }
            }
            if (m != null) {
                Type.BODY.draw(g.ctx, Type.BODY.fit("Its styles are in its settings", rw), rx + 4, ry, Colors.withAlpha(Tokens.textSecondary(), a));
                ry += 20;
            }
        }
        return Math.max(ry, wide ? ty + th : start);
    }

    private void actions(Gui g, float x, float y, float w, float a) {
        float bw = (w - 8) / 2f;
        if (Controls.button(g, "wear.bare", x, y, bw, 34, "Take it off", null, Controls.Style.GLASS)) {
            for (String id : new String[]{"character_skin", "wings", "cape", "hats", "halo", "pharaoh_headdress"}) {
                Module m = Aqua.modules().byId(id);
                if (m != null && m.isEnabled()) {
                    m.setEnabled(false, false);
                }
            }
        }
        if (Controls.button(g, "wear.random", x + bw + 8, y, bw, 34, "Surprise me", null, Controls.Style.GLASS)) {
            for (String id : new String[]{"wings", "cape", "hats"}) {
                Module m = Aqua.modules().byId(id);
                List<Looks.Thumb> t = m != null ? Looks.thumbs(m) : List.of();
                if (!t.isEmpty()) {
                    t.get((int) (Math.random() * t.size())).select().run();
                }
            }
            Aqua.config().markDirty();
        }
    }

    /** A module as a row: its switch, and a way to its settings. */
    private float header(Gui g, Module m, float x, float y, float w, float a) {
        float h = 58;
        Tab t = Tab.of(m.category());
        String id = "wear.mod." + m.id();
        float hov = g.hoverFade(id, g.hover(x, y, w, h));
        float on = Math.max(0f, Math.min(1f, g.onSpring(id, m.isEnabled())));
        int top = t != null ? t.top : Tokens.accent();
        Skin.card(g.ctx, x, y, w, h, 14, hov, on * 0.6f, top, a);
        Skin.moduleTile(g.ctx, Catalog.icon(m), x + 12, y + 12, 34, top, t != null ? t.bottom : Tokens.accent(), on, a);
        float tx = x + 58;
        float room = w - 58 - 96;
        Type.ROW.draw(g.ctx, Type.ROW.fit(m.name(), room), tx, y + 11, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.draw(g.ctx, Type.BODY.fit(Catalog.line(m), room), tx, y + 31, Colors.withAlpha(Tokens.textSecondary(), a));
        if (Controls.toggle(g, id + ".t", x + w - 14 - Tokens.TOGGLE_W, y + h / 2f - Tokens.TOGGLE_H / 2f, m.isEnabled()) != m.isEnabled()) {
            ModulesPage.toggle(m);
        }
        if (Controls.iconButton(g, id + ".s", x + w - 14 - Tokens.TOGGLE_W - 36, y + h / 2f - 14, 28, Icon.SLIDERS, "Settings")) {
            menu.openSettings(m);
        }
        return y + h;
    }
}
