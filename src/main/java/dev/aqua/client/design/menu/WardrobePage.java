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
    /** The picture under the pressed mouse button, and whether it is being carried by now. */
    @org.jetbrains.annotations.Nullable private Looks.Thumb held;
    private float heldX, heldY;
    private boolean carried;

    WardrobePage(MenuScreen menu) {
        this.menu = menu;
    }

    @Override
    public String title() {
        return "Closet";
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
        boolean over = carried && g.hover(x, ty, tw, th - 96);
        // What you hold over yourself is tried on at once.
        table.draw(g, over && held.look() != null ? held.look() : Look.current(), x, ty, tw, th - 96, carried ? "Let go to put it on" : "Drag to turn", a);
        if (carried) {
            dev.aqua.client.design.Paint.border(g.ctx, x, ty, tw, th - 96, 18, over ? 2f : 1f, Colors.withAlpha(Tokens.accent(), (over ? 0.95f : 0.45f) * a));
        }
        actions(g, x, ty + th - 84, tw, a);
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
            ry = ModulePage.thumbs(g, "wear." + r.module + ".", thumbs, rx, ry, rw, a, this::grab);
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
        carry(g, x, ty, tw, th - 96, a);
        return Math.max(ry, wide ? ty + th : start);
    }

    private void grab(Looks.Thumb t) {
        held = t;
        carried = false;
        heldX = Float.NaN;
    }

    /** A pressed picture follows the mouse; let go over yourself to put it on. A plain click picks it, as ever. */
    private void carry(Gui g, float x, float y, float w, float h, float a) {
        if (held == null) {
            return;
        }
        if (Float.isNaN(heldX)) {
            heldX = g.mx;
            heldY = g.my;
        }
        carried |= Math.hypot(g.mx - heldX, g.my - heldY) > 7;
        if (g.down) {
            if (carried && !g.hover(x, y, w, h)) {
                float cw = 92, ch = 104, cx = g.mx - cw / 2f, cy = g.my - ch / 2f;
                dev.aqua.client.design.Paint.shadow(g.ctx, cx, cy, cw, ch, 14, 18, 8, 0.45f * a);
                Looks.thumb(g, "wear.held", cx, cy, cw, ch, held, 0.92f * a);
            }
            return;
        }
        if (!carried || g.hover(x, y, w, h)) {
            held.select().run();
            Aqua.config().markDirty();
        }
        if (carried) {
            dev.aqua.client.gui.UiSounds.click(1.2f);
        }
        held = null;
        carried = false;
    }

    /** The looks you kept: click one to wear it. */
    private void looks(Gui g, float x, float y, float w, float a) {
        List<dev.aqua.client.cosmetic.SavedLooks.Saved> all = dev.aqua.client.cosmetic.SavedLooks.all();
        if (all.isEmpty()) {
            Type.HINT.drawCentered(g.ctx, Type.HINT.fit("Save a look to wear it again with one click", w), x + w / 2f, y + 15, Colors.withAlpha(Tokens.textMuted(), a));
            return;
        }
        float cx = x - scroll;
        g.pushClip(x, y - 2, w, 34);
        dev.aqua.client.cosmetic.SavedLooks.Saved gone = null;
        for (int i = 0; i < all.size(); i++) {
            var s = all.get(i);
            float cw = Type.BODY_MEDIUM.width(s.name()) + 46;
            if (Controls.iconButton(g, "wear.look." + i + ".x", cx + cw - 26, y + 4, 22, Icon.CLOSE, "Forget this look")) {
                gone = s;
            }
            if (Controls.button(g, "wear.look." + i, cx, y, cw, 30, s.name() + "     ", null, Controls.Style.GLASS) && gone == null) {
                dev.aqua.client.cosmetic.SavedLooks.wear(s);
            }
            cx += cw + 6;
        }
        g.popClip();
        float over = Math.max(0, cx + scroll - 6 - x - w);
        scroll = Math.max(0, Math.min(over, scroll - g.scrollIn(x, y, w, 32) * 40));
        if (gone != null) {
            dev.aqua.client.cosmetic.SavedLooks.remove(gone);
        }
    }

    private float scroll;

    /** A photo of you on the plate, saved with your screenshots. */
    private static void photo(Gui g, float x, float y, float w, float h) {
        var m = new org.joml.Matrix3x2f(g.ctx.getMatrices());
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        float k = mc.getWindow().getScaleFactor();
        var p0 = m.transformPosition(new org.joml.Vector2f(x, y)).mul(k);
        var p1 = m.transformPosition(new org.joml.Vector2f(x + w, y + h)).mul(k);
        // The picture of this frame is still there when the next one begins (execute would run now, before it is drawn).
        mc.send(() -> net.minecraft.client.util.ScreenshotRecorder.takeScreenshot(mc.getFramebuffer(), img -> net.minecraft.util.Util.getIoWorkerExecutor().execute(() -> {
            int x0 = Math.max(0, Math.round(p0.x)), y0 = Math.max(0, Math.round(p0.y));
            int pw = Math.min(img.getWidth() - x0, Math.round(p1.x - p0.x)), ph = Math.min(img.getHeight() - y0, Math.round(p1.y - p0.y));
            try (img; var out = new net.minecraft.client.texture.NativeImage(Math.max(1, pw), Math.max(1, ph), false)) {
                for (int py = 0; py < ph; py++) {
                    for (int px = 0; px < pw; px++) {
                        out.setColorArgb(px, py, img.getColorArgb(x0 + px, y0 + py) | 0xFF000000);
                    }
                }
                java.nio.file.Path dir = mc.runDirectory.toPath().resolve("screenshots");
                java.nio.file.Files.createDirectories(dir);
                String name = "look_" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss")) + ".png";
                out.writeTo(dir.resolve(name));
                mc.execute(() -> Aqua.notifications().success("Photo taken", "screenshots/" + name));
            } catch (Exception e) {
                dev.aqua.client.util.Problems.report("Aqua could not save the photo", e);
            }
        })));
    }

    private void actions(Gui g, float x, float y, float w, float a) {
        looks(g, x, y + 42, w, a);
        if (Controls.iconButton(g, "wear.photo", x + w - 34, y, 34, Icon.CAMERA, "Take a photo")) {
            photo(g, x, y - 12 - 334, w, 334);
        }
        if (Controls.iconButton(g, "wear.save", x + w - 74, y, 34, Icon.PLUS, "Save this look")) {
            if (dev.aqua.client.cosmetic.SavedLooks.all().size() < dev.aqua.client.cosmetic.SavedLooks.MOST) {
                Aqua.notifications().success("Look saved", dev.aqua.client.cosmetic.SavedLooks.keep().name());
            } else {
                Aqua.notifications().warn("Closet", "Forget a look first: " + dev.aqua.client.cosmetic.SavedLooks.MOST + " fit");
            }
        }
        w -= 80;
        float bw = (w - 8) / 2f;
        if (Controls.button(g, "wear.bare", x, y, bw, 34, "Take off", null, Controls.Style.GLASS)) {
            for (String id : new String[]{"character_skin", "wings", "cape", "hats", "halo", "pharaoh_headdress"}) {
                Module m = Aqua.modules().byId(id);
                if (m != null && m.isEnabled()) {
                    m.setEnabled(false, false);
                }
            }
        }
        if (Controls.button(g, "wear.random", x + bw + 8, y, bw, 34, "Surprise", null, Controls.Style.GLASS)) {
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
        int top = Tokens.accent();
        Skin.card(g.ctx, x, y, w, h, 14, hov, on * 0.6f, top, a);
        Skin.moduleTile(g.ctx, Catalog.icon(m), x + 12, y + 12, 34, on, a);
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
