package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.ConfigManager;
import dev.aqua.client.design.Logical;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.social.ui.Picture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Whole set-ups saved side by side, each with a photo of the world as it looked; share one as a code or a file. */
final class ConfigsPage implements Page {
    private enum Sheet { NONE, CREATE, IMPORT }

    private final MenuScreen menu;
    private final Groups groups = new Groups();
    private Sheet sheet = Sheet.NONE;
    private List<String> profiles = List.of();
    private int age;
    private boolean discover;
    final Discover others = new Discover(this::use);

    ConfigsPage(MenuScreen menu) {
        this.menu = menu;
    }

    @Override
    public String title() {
        return "Configs";
    }

    @Override
    public boolean back() {
        if (sheet != Sheet.NONE) {
            sheet = Sheet.NONE;
            return true;
        }
        if (discover) {
            discover = false;
            return true;
        }
        return false;
    }

    /** Yours or Discover. */
    private float tabs(Gui g, float x, float y, float w) {
        String[] names = {"Yours", "Discover"};
        float tw = Math.min(150, (w - 6) / 2), t = g.spring("cfg.tab", discover ? 1f : 0f, Motion.SNAPPY).target(discover).get01();
        Paint.fill(g.ctx, x, y, tw * 2 + 6, 38, 19, Colors.withAlpha(0xFF000000, 0.24f * g.alpha));
        Paint.border(g.ctx, x, y, tw * 2 + 6, 38, 19, 1f, Colors.withAlpha(0xFFFFFFFF, 0.12f * g.alpha));
        R2D.roundGradientH(g.ctx, x + 3 + tw * t, y + 3, tw, 32, 16, Colors.withAlpha(Tokens.gradientStart(), g.alpha), Colors.withAlpha(Tokens.gradientEnd(), g.alpha));
        for (int i = 0; i < 2; i++) {
            float bx = x + 3 + tw * i;
            g.place("cfg.tab." + i, bx, y + 3, tw, 32);
            Type.BODY_MEDIUM.drawCentered(g.ctx, names[i], bx + tw / 2, y + 19, Colors.withAlpha(Tokens.textPrimary(), g.alpha));
            if (g.click(bx, y + 3, tw, 32) && discover != (i == 1)) {
                discover = i == 1;
                sheet = Sheet.NONE;
                UiSounds.click(1.05f);
            }
        }
        return y + 38;
    }

    @Override
    public String hint() {
        return "Click a config to look inside  ·  Right-click for more  ·  Ctrl+V to import  ·  Esc for the orbit";
    }

    @Override
    public float toolbar(Gui g, float right, float cy) {
        float nw = Controls.buttonWidth("New config", Icon.PLUS);
        right -= nw;
        g.place("cfg.new", right, cy - 18, nw, 36);
        if (Controls.button(g, "cfg.new", right, cy - 18, nw, 36, "New config", Icon.PLUS, Controls.Style.ACCENT)) {
            sheet = sheet == Sheet.CREATE ? Sheet.NONE : Sheet.CREATE;
            if (sheet == Sheet.CREATE) {
                g.setText("cfg.newname", "");
                g.focus("cfg.newname");
            }
        }
        float iw = Controls.buttonWidth("Import", Icon.IMPORT);
        right -= iw + 10;
        if (Controls.button(g, "cfg.import", right, cy - 18, iw, 36, "Import", Icon.IMPORT, Controls.Style.GLASS)) {
            sheet = sheet == Sheet.IMPORT ? Sheet.NONE : Sheet.IMPORT;
        }
        return right;
    }

    private void changed() {
        age = 0;
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        float a = g.alpha;
        ConfigManager cfg = Aqua.config();
        boolean look = age++ % 40 == 0;
        if (look) {
            profiles = cfg.profiles();
            ConfigCard.refresh(profiles);
            profiles.forEach(p -> ConfigPhoto.of(p, true));
        }
        // Ctrl+V anywhere on the page (no field focused) imports a config code.
        if (g.focus == null && menu.showing(Tab.CONFIGS)) {
            for (KeyInput k : g.keys) {
                if (k.isPaste()) {
                    importCode(MinecraftClient.getInstance().keyboard.getClipboard());
                }
            }
        }
        String active = cfg.activeProfile();
        if (sheet == Sheet.CREATE) {
            y = groups.draw(g, "create", null, x, y, w, 14, this::create) + ModulesPage.GAP;
        } else if (sheet == Sheet.IMPORT) {
            y = groups.draw(g, "import", null, x, y, w, 14, this::importer) + ModulesPage.GAP;
        }
        y = tabs(g, x, y, w) + ModulesPage.GAP;
        if (discover) {
            return others.render(g, x, y + 4, w);
        }
        y = bar(g, active, x, y, w, a) + ModulesPage.GAP;
        int cols = Lens.columns(w);
        float gap = 17;
        float cw = (w - gap * (cols - 1)) / cols;
        float ch = Math.min(230, cw * 0.513f);
        for (int i = 0; i < profiles.size(); i++) {
            String p = profiles.get(i);
            card(g, p, p.equals(active), x + (i % cols) * (cw + gap), y + (i / cols) * (ch + gap), cw, ch, a);
        }
        return y + (profiles.size() + cols - 1) / cols * (ch + gap);
    }

    // ------------------------------------------------------------------ new and import

    private float create(Gui g, float x, float y, float w) {
        float bw = Controls.buttonWidth("Create", null);
        boolean[] go = {false};
        Controls.textBox(g, "cfg.newname", x, y, w - bw - 10, 36, g.text("cfg.newname"), "Name your new config", 32, Icon.LAYERS, null, v -> go[0] = true);
        if (Controls.button(g, "cfg.create", x + w - bw, y, bw, 36, "Create", null, Controls.Style.ACCENT)) {
            go[0] = true;
        }
        if (go[0]) {
            String name = Aqua.config().create(g.text("cfg.newname"));
            if (name == null) {
                Aqua.notifications().warn("Could not create it", "Use 1–32 letters, numbers, spaces, - or _, and a name not taken");
            } else {
                Aqua.notifications().success("Config created", name);
                sheet = Sheet.NONE;
                ConfigPhoto.want(name, true);
                changed();
            }
        }
        return y + 36;
    }

    private float importer(Gui g, float x, float y, float w) {
        float bw = Controls.buttonWidth("Add", null);
        boolean[] go = {false};
        Controls.textBox(g, "cfg.code", x, y, w - bw - 10, 36, g.text("cfg.code"), "Paste a config code (" + ConfigManager.SHARE_PREFIX + "…)", 20000, Icon.IMPORT, null,
                v -> go[0] = true);
        if (Controls.button(g, "cfg.code.add", x + w - bw, y, bw, 36, "Add", null, Controls.Style.ACCENT)) {
            go[0] = true;
        }
        if (go[0] && importCode(g.text("cfg.code"))) {
            g.setText("cfg.code", "");
        }
        float fy = y + 48;
        float ow = Controls.buttonWidth("Open folder", Icon.FOLDER);
        float iw = Controls.buttonWidth("Import files", null);
        boolean room = w - ow - iw > 190;
        if (room) {
            Type.BODY.drawMid(g.ctx, Type.BODY.fit("Or put exported files in config/aqua/import", w - ow - iw - 24), x + 2, fy + 17, Colors.withAlpha(Tokens.textSecondary(), g.alpha));
        }
        if (Controls.button(g, "cfg.files", x + w - iw, fy, iw, 34, "Import files", null, Controls.Style.GLASS)) {
            List<String> n = Aqua.config().importFromFolder();
            if (n.isEmpty()) {
                Aqua.notifications().info("Import", "No config files found there");
            } else {
                Aqua.notifications().success("Added to your library", String.join(", ", n));
                changed();
            }
        }
        if (Controls.button(g, "cfg.folder", x + w - iw - 10 - ow, fy, ow, 34, "Open folder", Icon.FOLDER, Controls.Style.GLASS)) {
            Util.getOperatingSystem().open(Aqua.config().importDir());
        }
        return fy + 34;
    }

    private boolean importCode(String code) {
        String name = Aqua.config().importCode(code == null ? "" : code.strip(), null);
        if (name != null) {
            Aqua.notifications().success("Added to your library", name);
                        sheet = Sheet.NONE;
            changed();
            return true;
        }
        Aqua.notifications().warn("Nothing to import", "That is not an Aqua config code");
        return false;
    }

    // ------------------------------------------------------------------ the config in use

    private float bar(Gui g, String name, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        float h = 68;
        Paint.card(ctx, x, y, w, h, 0, 0, a);
        picture(ctx, name, x + 12, y + 12, 44, 44, 13, a);
        Type.CARD_TITLE.draw(ctx, Type.CARD_TITLE.fit(name, w - 260), x + 71, y + 13, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.CARD_DESC.draw(ctx, "In use  ·  " + enabledCount() + " modules", x + 71, y + 37, Colors.withAlpha(Tokens.textSecondary(), a));
        String saved = "Everything saved";
        float sw = Type.CARD_DESC.width(saved);
        if (w > 420) {
            Type.CARD_DESC.drawMid(ctx, saved, x + w - 16 - sw, y + h / 2f, Colors.withAlpha(Tokens.textPrimary(), 0.9f * a));
            Paint.icon(ctx, Icon.CHECK_ROUND, x + w - 16 - sw - 24, y + h / 2f - 8, 16, Colors.withAlpha(Tokens.textSecondary(), a));
        }
        return y + h;
    }

    /** The config's photo, or its sky and colours until there is one. */
    static void picture(DrawContext ctx, String name, float x, float y, float w, float h, float r, float a) {
        Identifier photo = ConfigPhoto.of(name, false);
        if (photo == null) {
            ConfigCard.draw(ctx, ConfigCard.of(name), x, y, w, h, r, a);
            return;
        }
        Picture.cover(ctx, photo, ConfigPhoto.W / (float) ConfigPhoto.H, false, x, y, w, h, r, a);
        Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(0xFFFFFFFF, 0.22f * a), Colors.withAlpha(0xFFFFFFFF, 0.06f * a));
    }

    // ------------------------------------------------------------------ cards

    private void card(Gui g, String name, boolean inUse, float x, float y, float w, float h, float a) {
        String id = "cfg.card." + name;
        g.place(id, x, y, w, h);
        if (!g.visible(x, y, w, h)) {
            return;
        }
        DrawContext ctx = g.ctx;
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        float on = g.spring(id + "#on", inUse ? 1f : 0f, Motion.SNAPPY).target(inUse).get01();
        float r = 20;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, -2.6f * hov);
        Paint.card(ctx, x, y, w, h, hov, on, a);
        int ground = Colors.lerp(Colors.lerp(Tokens.bgPanel(), Tokens.bgBase(), 0.35f), Tokens.accent(), 0.05f * on);
        float ph = h * 0.66f;
        Identifier photo = ConfigPhoto.of(name, false);
        if (photo != null) {
            Picture.cover(ctx, photo, ConfigPhoto.W / (float) ConfigPhoto.H, false, x, y, w, ph + r, r, a);
        } else {
            ConfigCard.draw(ctx, ConfigCard.of(name), x, y, w, ph + r, r, a);
        }
        // The picture sinks into the glass below it.
        Paint.gradientV(ctx, x, y + ph * 0.42f, w, ph * 0.58f + r, 0, Colors.withAlpha(ground, 0f), Colors.withAlpha(ground, 0.97f * a));
        R2D.roundGradientVCorners(ctx, x, y + ph + r, w, h - ph - r, r, R2D.BOTTOM, Colors.withAlpha(ground, 0.97f * a), Colors.withAlpha(ground, 0.97f * a));
        Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(0xFFFFFFFF, (0.20f + 0.14f * hov) * a), Colors.withAlpha(on > 0.5f ? Tokens.accent() : 0xFFFFFFFF, (0.07f + 0.4f * on) * a));
        float ty = y + h - 49;
        float room = w - 32 - (inUse ? 92 : 78);
        Type.CARD_TITLE.draw(ctx, Type.CARD_TITLE.fit(name, room), x + 16, ty, Colors.withAlpha(Tokens.textPrimary(), a));
        ConfigCard c = ConfigCard.of(name);
        int n = inUse ? enabledCount() : c != null ? c.on() : -1;
        Type.BODY.draw(ctx, Type.BODY.fit((n < 0 ? "" : n + " modules  ·  ") + "saved " + when(c), room), x + 16, ty + 24, Colors.withAlpha(Tokens.textSecondary(), a));
        float bw = inUse ? 82 : 62;
        float bx = x + w - 16 - bw;
        float by = y + h - 46;
        boolean load = false;
        if (inUse) {
            Paint.fill(ctx, bx, by, bw, 30, 15, Colors.withAlpha(0xFF000000, 0.25f * a));
            Paint.border(ctx, bx, by, bw, 30, 15, 1f, Colors.withAlpha(0xFFFFFFFF, 0.24f * a));
            Paint.icon(ctx, Icon.CHECK, bx + 13, by + 9, 12, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.BODY_MEDIUM.drawMid(ctx, "In use", bx + 32, by + 15, Colors.withAlpha(Tokens.textPrimary(), a));
        } else if (hov > 0.01f) {
            g.alpha = a * hov;
            load = Controls.button(g, id + ".load", bx, by, bw, 30, "Load", null, Controls.Style.ACCENT);
            g.alpha = a;
        }
        boolean share = false;
        boolean more = false;
        if (hov > 0.01f) {
            g.alpha = a * hov;
            share = round(g, id + ".share", x + w - 78, y + 14, Icon.SHARE, "Copy its code");
            more = round(g, id + ".more", x + w - 44, y + 14, Icon.MORE, "More");
            g.alpha = a;
        }
        ctx.getMatrices().popMatrix();
        if (load) {
            use(name);
        } else if (share) {
            share(name);
        } else if (more || g.rightClick(x, y, w, h)) {
            UiSounds.click(1.05f);
            g.overlay = new Menu(name, inUse, g.absX(g.mx), g.absY(g.my));
        } else if (g.click(x, y, w, h)) {
            UiSounds.click(1.05f);
            menu.openPanel(new Panel(Icon.LAYERS, name, inUse ? "The config in use" : "Saved " + when(c), new Inside(name), "cfg.inside.", null));
        }
    }

    private static boolean round(Gui g, String id, float x, float y, Icon icon, String tip) {
        float s = 28;
        g.place(id, x, y, s, s);
        boolean over = g.hover(x, y, s, s);
        float hov = g.hoverFade(id, over);
        Paint.circle(g.ctx, x + s / 2, y + s / 2, s / 2, Colors.withAlpha(Colors.lerp(0xFF000000, Tokens.accent(), 0.5f * hov), 0.55f * g.alpha));
        Paint.icon(g.ctx, icon, x + 7, y + 7, 14, Colors.withAlpha(0xFFFFFFFF, 0.95f * g.alpha));
        if (over) {
            g.tooltip(tip);
        }
        return g.click(x, y, s, s);
    }

    /** "today", "yesterday" or a number of days. */
    private static String when(@Nullable ConfigCard c) {
        if (c == null || c.saved() <= 0) {
            return "earlier";
        }
        ZoneId z = ZoneId.systemDefault();
        long days = ChronoUnit.DAYS.between(Instant.ofEpochMilli(c.saved()).atZone(z).toLocalDate(), LocalDate.now(z));
        return days <= 0 ? "today" : days == 1 ? "yesterday" : days + " days ago";
    }

    // ------------------------------------------------------------------ what can be done with one

    private void use(String name) {
        Aqua.config().switchTo(name);
        Aqua.notifications().success("\"" + name + "\" is now in use", "Your modules switched to it");
        ConfigPhoto.want(name, false);
        changed();
    }

    private static void share(String name) {
        String code = Aqua.config().exportCode(name);
        if (code != null) {
            MinecraftClient.getInstance().keyboard.setClipboard(code);
            Aqua.notifications().success("Config code copied", name + " · " + code.length() + " characters");
        }
    }

    private static void file(String name) {
        Path f = Aqua.config().exportFile(name);
        if (f != null) {
            Aqua.notifications().success("Saved", "config/aqua/exports/" + f.getFileName());
        }
    }

    private void duplicate(String name) {
        String n = Aqua.config().duplicate(name, Aqua.config().uniqueName(name + " copy"));
        if (n != null) {
            ConfigPhoto.copied(name, n);
            Aqua.notifications().success("Duplicated", n);
            changed();
        }
    }

    private void delete(String name) {
        if (Aqua.config().delete(name)) {
            ConfigPhoto.deleted(name);
            Aqua.notifications().info("Deleted", name);
            changed();
        }
    }

    private void rename(String name, String to) {
        if (to.equals(name)) {
            return;
        }
        if (Aqua.config().rename(name, to)) {
            ConfigPhoto.moved(name, to);
            Aqua.notifications().success("Renamed", to);
            changed();
        } else {
            Aqua.notifications().warn("Could not rename it", "Use 1–32 letters, numbers, spaces, - or _, and a name not taken");
        }
    }

    /** The list that opens at the mouse on a right click. */
    private final class Menu implements Gui.Overlay {
        private static final float ROW = 34;
        private record Item(String id, String label, Icon icon) {}

        private final String name;
        private final List<Item> items = new ArrayList<>();
        private final float x;
        private final float y;
        private final Spring appear = new Spring(0f, Motion.SNAPPY).target(1f);
        private boolean sure;
        private boolean showing;

        Menu(String name, boolean inUse, float mx, float my) {
            this.name = name;
            if (!inUse) {
                items.add(new Item("load", "Load", Icon.CHECK));
            }
            items.add(new Item("inside", "Look inside", Icon.EYE));
            items.add(new Item("share", "Copy code", Icon.COPY));
            items.add(new Item("discover", "Share on Discover", Icon.GLOBE));
            items.add(new Item("file", "Save as a file", Icon.EXPORT));
            items.add(new Item("dup", "Duplicate", Icon.LAYERS));
            if (!inUse) {
                items.add(new Item("del", "Delete", Icon.TRASH));
            }
            x = Math.max(8, Math.min(Logical.width() - 208, mx));
            y = Math.max(8, Math.min(Logical.height() - items.size() * ROW - 20, my));
        }

        @Override
        public boolean contains(float px, float py) {
            return px >= x && py >= y && px < x + 200 && py < y + items.size() * ROW + 12;
        }

        @Override
        public void render(Gui g) {
            float a = appear.get01() * g.alpha;
            Skin.popup(g.ctx, x, y, 200, items.size() * ROW + 12, 16, a);
            for (int i = 0; i < items.size(); i++) {
                Item it = items.get(i);
                float ry = y + 6 + i * ROW;
                String id = "cfg.menu." + it.id;
                g.place(id, x + 6, ry, 188, ROW);
                float hov = g.hoverFade(id, g.hover(x + 6, ry, 188, ROW));
                boolean del = it.id.equals("del");
                Paint.fill(g.ctx, x + 6, ry + 1, 188, ROW - 2, 11, Colors.withAlpha(del ? Tokens.DANGER : Tokens.accent(), (del ? 0.28f : 0.34f) * hov * a));
                int ink = del ? Colors.lerp(Tokens.DANGER, 0xFFFFFFFF, 0.25f) : Tokens.textPrimary();
                Paint.icon(g.ctx, it.icon, x + 17, ry + ROW / 2f - 7, 14, Colors.withAlpha(ink, 0.9f * a));
                Type.BODY_MEDIUM.drawMid(g.ctx, sure && del && !showing ? "Click again to delete" : sure && showing && it.id.equals("discover") ? "Click: everyone sees it" : it.label, x + 42, ry + ROW / 2f, Colors.withAlpha(ink, a));
                if (g.click(x + 6, ry, 188, ROW)) {
                    UiSounds.click(1.05f);
                    if ((del || it.id.equals("discover")) && !(sure && showing == !del)) {
                        sure = true;
                        showing = !del;
                        continue;
                    }
                    g.overlay = null;
                    switch (it.id) {
                        case "load" -> use(name);
                        case "inside" -> menu.openPanel(new Panel(Icon.LAYERS, name, "Saved " + when(ConfigCard.of(name)), new Inside(name), "cfg.inside.", null));
                        case "share" -> share(name);
                        case "discover" -> Discover.share(name);
                        case "file" -> file(name);
                        case "dup" -> duplicate(name);
                        default -> delete(name);
                    }
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ inside one config

    /** A config opened in a panel: its photo, its name, what is on in it, and everything to do with it. */
    private final class Inside implements Page {
        private String name;
        private long deleteConfirm;

        Inside(String name) {
            this.name = name;
        }

        @Override
        public String title() {
            return name;
        }

        @Override
        public float render(Gui g, float x, float y, float w) {
            DrawContext ctx = g.ctx;
            float a = g.alpha;
            boolean inUse = name.equals(Aqua.config().activeProfile());
            float ph = Math.min(230, w * 0.38f);
            picture(ctx, name, x, y, w, ph, 18, a);
            y += ph + 16;
            float rw = inUse ? 0 : Controls.buttonWidth("Use this", null) + 10;
            boolean[] go = {false};
            Controls.textBox(g, "cfg.rename", x, y, w - rw, 38, name, "Name", 32, Icon.EDIT, null, v -> go[0] = true);
            if (go[0]) {
                String to = g.text("cfg.rename").strip();
                rename(name, to);
                if (Aqua.config().profiles().contains(to)) {
                    name = to;
                }
            }
            if (!inUse && Controls.button(g, "cfg.load", x + w - rw + 10, y, rw - 10, 38, "Use this", null, Controls.Style.ACCENT)) {
                use(name);
            }
            y += 54;
            ConfigCard c = ConfigCard.of(name);
            List<Module> on = inUse ? Aqua.modules().all().stream().filter(Module::isEnabled).sorted(Lens::compare).toList() : c != null ? c.modules() : List.of();
            Paint.sectionLabel(ctx, on.size() + " modules on", x, y + 7, a);
            y += 24;
            float cx = x;
            for (Module m : on) {
                float cw = Type.BODY_MEDIUM.width(m.name()) + 42;
                if (cx + cw > x + w && cx > x) {
                    cx = x;
                    y += 38;
                }
                Paint.fill(ctx, cx, y, cw, 30, 15, Colors.withAlpha(0xFFFFFFFF, 0.07f * a));
                Paint.border(ctx, cx, y, cw, 30, 15, 1f, Colors.withAlpha(0xFFFFFFFF, 0.08f * a));
                Paint.icon(ctx, Catalog.icon(m), cx + 11, y + 8, 14, Colors.withAlpha(Tokens.gradientEnd(), a));
                Type.BODY_MEDIUM.drawMid(ctx, m.name(), cx + 31, y + 15, Colors.withAlpha(Tokens.textPrimary(), a));
                cx += cw + 8;
            }
            y += on.isEmpty() ? 0 : 46;
            Paint.hairline(ctx, x, y, w, a);
            y += 16;
            String[] ids = {"cfg.code.copy", "cfg.file", "cfg.dup", "cfg.del"};
            String[] labels = {"Copy code", "Save file", "Duplicate", System.currentTimeMillis() < deleteConfirm ? "Sure?" : "Delete"};
            Icon[] icons = {Icon.COPY, Icon.EXPORT, Icon.LAYERS, Icon.TRASH};
            int n = inUse ? 3 : 4;
            int per = w < 460 ? 2 : n;
            float bw = (w - 10 * (per - 1)) / per;
            for (int i = 0; i < n; i++) {
                boolean del = i == 3;
                if (Controls.button(g, ids[i], x + i % per * (bw + 10), y + i / per * 46, bw, 36, labels[i], icons[i],
                        del && System.currentTimeMillis() < deleteConfirm ? Controls.Style.DANGER : Controls.Style.GLASS)) {
                    switch (i) {
                        case 0 -> share(name);
                        case 1 -> file(name);
                        case 2 -> duplicate(name);
                        default -> {
                            if (System.currentTimeMillis() < deleteConfirm) {
                                delete(name);
                                menu.closeSheet();
                            } else {
                                deleteConfirm = System.currentTimeMillis() + 3000;
                            }
                        }
                    }
                }
            }
            return y + (n + per - 1) / per * 46 - 6;
        }
    }

    private static int enabledCount() {
        int n = 0;
        for (Module m : Aqua.modules().all()) {
            if (m.isEnabled()) {
                n++;
            }
        }
        return n;
    }
}
