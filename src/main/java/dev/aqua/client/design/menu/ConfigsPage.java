package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.ConfigManager;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;

/** Whole set-ups saved side by side: each shows its own sky, colours and HUD; share one as a code or a file. */
final class ConfigsPage implements Page {
    private enum Sheet { NONE, CREATE, IMPORT, RENAME }

    private final MenuScreen menu;
    private final Groups groups = new Groups();
    @Nullable private String selected;
    private Sheet sheet = Sheet.NONE;
    private long deleteConfirm;
    private List<String> profiles = List.of();
    private int age;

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
        if (selected != null) {
            selected = null;
            return true;
        }
        return false;
    }

    @Override
    public float toolbar(Gui g, float right, float cy) {
        float nw = Controls.buttonWidth("New", Icon.PLUS);
        right -= nw;
        if (Controls.button(g, "cfg.new", right, cy - 16, nw, 32, "New", Icon.PLUS, Controls.Style.ACCENT)) {
            sheet = sheet == Sheet.CREATE ? Sheet.NONE : Sheet.CREATE;
            if (sheet == Sheet.CREATE) {
                g.setText("cfg.newname", "");
                g.focus("cfg.newname");
            }
        }
        right -= 40;
        if (Skin.toolButton(g, "cfg.import", right, cy, Icon.IMPORT, "Import a config", sheet == Sheet.IMPORT)) {
            sheet = sheet == Sheet.IMPORT ? Sheet.NONE : Sheet.IMPORT;
        }
        return right;
    }

    private void changed() {
        age = 0;
    }

    /** When to scroll up to the config that was clicked; a moment later, so a double click still lands on its card. */
    private long showAt;

    @Override
    public float takeScroll() {
        if (showAt != 0 && System.currentTimeMillis() > showAt) {
            showAt = 0;
            return 0;
        }
        return -1;
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        float a = g.alpha;
        ConfigManager cfg = Aqua.config();
        if (age++ % 40 == 0) {
            profiles = cfg.profiles();
            ConfigCard.refresh(profiles);
        }
        // Ctrl+V anywhere on the page (no field focused) imports a config code.
        MenuWindow front = menu.front();
        if (g.focus == null && front != null && front.tab() == Tab.CONFIGS) {
            for (KeyInput k : g.keys) {
                if (k.isPaste()) {
                    importCode(MinecraftClient.getInstance().keyboard.getClipboard());
                }
            }
        }
        String active = cfg.activeProfile();
        String focus = selected != null && profiles.contains(selected) ? selected : active;
        if (sheet == Sheet.CREATE) {
            y = groups.draw(g, "create", "New config", x, y, w, 14, this::create) + Groups.GAP;
        } else if (sheet == Sheet.IMPORT) {
            y = groups.draw(g, "import", "Import", x, y, w, 14, this::importer) + Groups.GAP;
        }
        y = hero(g, cfg, focus, focus.equals(active), x, y, w, a) + Groups.GAP;
        Skin.heading(g.ctx, "Library", x + 4, y, a);
        Type.BODY.drawRight(g.ctx, w > 420 ? "Double-click to use one" : profiles.size() + " saved", x + w - 4, y + 8, Colors.withAlpha(Tokens.textMuted(), a));
        y += 26;
        int cols = Math.max(2, Math.min(4, (int) ((w + 14) / 214)));
        float gap = 14;
        float cw = (w - gap * (cols - 1)) / cols;
        float ch = cw * 0.56f + 58;
        for (int i = 0; i < profiles.size(); i++) {
            String p = profiles.get(i);
            card(g, p, p.equals(active), p.equals(focus), x + (i % cols) * (cw + gap), y + (i / cols) * (ch + gap), cw, ch, a);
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
                selected = name;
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
            selected = name;
            sheet = Sheet.NONE;
            changed();
            return true;
        }
        Aqua.notifications().warn("Nothing to import", "That is not an Aqua config code");
        return false;
    }

    // ------------------------------------------------------------------ the config in use, or the picked one

    private float hero(Gui g, ConfigManager cfg, String name, boolean inUse, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        boolean wide = w >= 560;
        ConfigCard c = ConfigCard.of(name);
        float pw = wide ? Math.min(320, w * 0.42f) : w - 24;
        float ph = wide ? 176 : Math.min(190, pw * 0.5f);
        float h = wide ? ph + 24 : ph + 24 + 150;
        Skin.card(ctx, x, y, w, h, 18, 0, inUse ? 0.9f : 0, c != null ? c.theme().accent() : Tokens.accent(), a);
        ConfigCard.draw(ctx, c, x + 12, y + 12, pw, ph, 12, a);
        float tx = wide ? x + pw + 32 : x + 16;
        float ty = wide ? y + 20 : y + ph + 24;
        float tw = wide ? w - pw - 50 : w - 32;
        String chip = inUse ? "In use" : "Saved";
        float cw = Type.CHIP.width(chip) + 20;
        Paint.fill(ctx, tx, ty, cw, 20, 10, inUse ? Colors.withAlpha(0xFF2BB673, 0.9f * a) : Colors.withAlpha(0xFFFFFFFF, 0.14f * a));
        Type.CHIP.drawCentered(ctx, chip, tx + cw / 2f, ty + 10, Colors.withAlpha(0xFFFFFFFF, a));
        if (sheet == Sheet.RENAME) {
            boolean[] go = {false};
            Controls.textBox(g, "cfg.rename", tx, ty + 26, Math.min(tw, 260), 34, name, "Name", 32, null, null, v -> go[0] = true);
            if (go[0]) {
                String to = g.text("cfg.rename");
                if (cfg.rename(name, to)) {
                    Aqua.notifications().success("Renamed", to);
                    if (name.equals(selected)) {
                        selected = to;
                    }
                    changed();
                } else {
                    Aqua.notifications().warn("Could not rename it", "Use 1–32 letters, numbers, spaces, - or _, and a name not taken");
                }
                sheet = Sheet.NONE;
            }
        } else {
            Type.PAGE_TITLE.draw(ctx, Type.PAGE_TITLE.fit(name, tw), tx, ty + 22, Colors.withAlpha(Tokens.textPrimary(), a));
        }
        int on = inUse ? enabledCount() : c != null ? c.on() : -1;
        Type.BODY.draw(ctx, on < 0 ? "Saved config" : on + " modules on  ·  " + (c != null ? c.theme().name() : "") + " theme", tx, ty + 64, Colors.withAlpha(Tokens.textSecondary(), a));
        if (c != null && wide) {
            float ix = tx;
            for (Module m : c.modules()) {
                Tab t = Tab.of(m.category());
                if (t != null && ix + 28 <= tx + tw) {
                    Skin.tile(ctx, Catalog.icon(m), ix, ty + 86, 26, t.top, t.bottom, a);
                    if (g.hover(ix, ty + 86, 26, 26)) {
                        g.tooltip(m.name());
                    }
                    ix += 32;
                }
            }
        }
        float by = wide ? y + h - 12 - 40 : ty + 92;
        float bx = tx;
        if (!inUse) {
            float lw = Controls.buttonWidth("Use this", null);
            if (Controls.button(g, "cfg.load", bx, by, lw, 36, "Use this", null, Controls.Style.ACCENT)) {
                use(cfg, name);
            }
            bx += lw + 8;
        }
        float s = 36;
        if (Controls.iconButton(g, "cfg.code.copy", bx, by, s, Icon.COPY, "Copy config code")) {
            String code = cfg.exportCode(name);
            if (code != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(code);
                Aqua.notifications().success("Config code copied", name + " · " + code.length() + " characters");
            }
        }
        bx += s + 6;
        if (Controls.iconButton(g, "cfg.file", bx, by, s, Icon.EXPORT, "Save as a file")) {
            Path f = cfg.exportFile(name);
            if (f != null) {
                Aqua.notifications().success("Saved", "config/aqua/exports/" + f.getFileName());
            }
        }
        bx += s + 6;
        if (Controls.iconButton(g, "cfg.dup", bx, by, s, Icon.LAYERS, "Duplicate")) {
            String n = cfg.duplicate(name, cfg.uniqueName(name + " copy"));
            if (n != null) {
                Aqua.notifications().success("Duplicated", n);
                selected = n;
                changed();
            }
        }
        bx += s + 6;
        if (Controls.iconButton(g, "cfg.ren", bx, by, s, Icon.EDIT, "Rename")) {
            sheet = Sheet.RENAME;
            g.setText("cfg.rename", name);
            g.focus("cfg.rename");
        }
        bx += s + 6;
        if (!inUse) {
            boolean confirming = System.currentTimeMillis() < deleteConfirm;
            if (Controls.iconButton(g, "cfg.del", bx, by, s, Icon.TRASH, confirming ? "Click again to delete" : "Delete")) {
                if (confirming) {
                    if (cfg.delete(name)) {
                        Aqua.notifications().info("Deleted", name);
                    }
                    selected = null;
                    deleteConfirm = 0;
                    changed();
                } else {
                    deleteConfirm = System.currentTimeMillis() + 3000;
                }
            }
            if (confirming) {
                Paint.border(ctx, bx, by, s, s, s / 2f, 1.8f, Colors.withAlpha(Tokens.DANGER, a));
            }
        }
        return y + h;
    }

    private void use(ConfigManager cfg, String name) {
        cfg.switchTo(name);
        Aqua.notifications().success("\"" + name + "\" is now in use", "Your modules switched to it");
        selected = null;
        changed();
    }

    private void card(Gui g, String name, boolean inUse, boolean picked, float x, float y, float w, float h, float a) {
        String id = "cfg.card." + name;
        g.place(id, x, y, w, h);
        if (!g.visible(x, y, w, h)) {
            return;
        }
        DrawContext ctx = g.ctx;
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        float sel = g.spring(id + "#sel", picked ? 1f : 0f, Motion.SNAPPY).target(picked).get01();
        ConfigCard c = ConfigCard.of(name);
        Skin.card(ctx, x, y, w, h, 15, hov, sel, Tokens.accent(), a);
        float ih = h - 58;
        ConfigCard.draw(ctx, c, x + 6, y + 6, w - 12, ih, 10, a);
        Type.ROW.draw(ctx, Type.ROW.fit(name, w - (inUse ? 44 : 24)), x + 12, y + ih + 14, Colors.withAlpha(Tokens.textPrimary(), a));
        int on = inUse ? enabledCount() : c != null ? c.on() : -1;
        Type.BODY.draw(ctx, on < 0 ? "Saved config" : on + " modules on", x + 12, y + ih + 34, Colors.withAlpha(Tokens.textSecondary(), a));
        if (inUse) {
            Paint.circle(ctx, x + w - 22, y + ih + 32, 9, Colors.withAlpha(0xFF2BB673, a));
            Paint.icon(ctx, Icon.CHECK, x + w - 27, y + ih + 27, 10, Colors.withAlpha(0xFFFFFFFF, a));
        }
        if (sel > 0.01f) {
            Paint.border(ctx, x, y, w, h, 15, 2f, Colors.withAlpha(Tokens.accent(), sel * a));
        }
        boolean twice = g.doubled;
        if (g.click(x, y, w, h) || g.rightClick(x, y, w, h)) {
            UiSounds.click(1.05f);
            selected = name;
            showAt = System.currentTimeMillis() + 400;
            if (sheet == Sheet.RENAME) {
                sheet = Sheet.NONE;
            }
            if (twice && !inUse) {
                use(Aqua.config(), name);
            }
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
