package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.ConfigManager;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;

/**
 * The Configs tab: the config in use, then the library as cards. Clicking a card selects it and
 * shows what can be done with it (load, rename, duplicate, copy its code, save it as a file,
 * delete). New config and Import sit in the header; Ctrl+V on the page imports a config code.
 */
final class ConfigsPage implements Page {
    private final MenuScreen menu;
    @Nullable private String selected;
    private boolean creating;
    private boolean importing;
    @Nullable private String renaming;
    private long deleteConfirm;

    ConfigsPage(MenuScreen menu) {
        this.menu = menu;
    }

    @Override
    public String hint() {
        return "Click a config to pick it  ·  Ctrl+V to import a code  ·  Esc for the orbit";
    }

    @Override
    public boolean back() {
        if (renaming != null || creating || importing) {
            renaming = null;
            creating = false;
            importing = false;
            return true;
        }
        if (selected != null) {
            selected = null;
            return true;
        }
        return false;
    }

    @Override
    public void header(Gui g, float right, float cy) {
        float nw = Controls.buttonWidth("New config", Icon.PLUS);
        if (Controls.button(g, "cfg.new", right - nw, cy - 19, nw, 38, "New config", Icon.PLUS, Controls.Style.ACCENT)) {
            creating = !creating;
            importing = false;
            if (creating) {
                g.setText("cfg.newname", "");
                g.focus("cfg.newname");
            }
        }
        // In the narrow column the title needs the room: Import shrinks to its icon.
        boolean narrow = dev.aqua.client.design.Logical.narrow();
        float iw = narrow ? 38 : Controls.buttonWidth("Import", Icon.IMPORT);
        boolean imp = narrow ? Controls.iconButton(g, "cfg.import", right - nw - 10 - iw, cy - 19, 38, Icon.IMPORT, "Import a config")
                : Controls.button(g, "cfg.import", right - nw - 10 - iw, cy - 19, iw, 38, "Import", Icon.IMPORT, Controls.Style.GLASS);
        if (imp) {
            importing = !importing;
            creating = false;
        }
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        float a = g.alpha;
        ConfigManager cfg = Aqua.config();
        float y0 = y;
        // Ctrl+V anywhere on the page (no field focused) imports a config code.
        if (g.focus == null) {
            for (KeyInput k : g.keys) {
                if (k.isPaste()) {
                    importCode(MinecraftClient.getInstance().keyboard.getClipboard());
                }
            }
        }
        if (creating) {
            y = createBar(g, x, y, w, a) + 14;
        }
        if (importing) {
            y = importBar(g, x, y, w, a) + 14;
        }
        String active = cfg.activeProfile();
        String focus = selected != null && cfg.profiles().contains(selected) ? selected : active;
        y = currentBar(g, cfg, focus, focus.equals(active), x, y, w, a) + 18;

        // Library.
        List<String> profiles = cfg.profiles();
        int cols = w >= 900 ? 4 : w >= 560 ? 3 : 2;
        float gap = 14;
        float cw = (w - gap * (cols - 1)) / cols;
        float ch = Math.min(220, cw * 0.82f);
        for (int i = 0; i < profiles.size(); i++) {
            String p = profiles.get(i);
            float cx = x + (i % cols) * (cw + gap);
            float cy = y + (i / cols) * (ch + gap);
            card(g, p, p.equals(active), p.equals(focus), cx, cy, cw, ch, a);
        }
        int rows = (profiles.size() + cols - 1) / cols;
        y += rows * (ch + gap);
        return y - y0;
    }

    private float createBar(Gui g, float x, float y, float w, float a) {
        float h = 64;
        Page.panel(g.ctx, x, y, w, h, a);
        float bw = Controls.buttonWidth("Create", null);
        boolean[] go = {false};
        Controls.textBox(g, "cfg.newname", x + 14, y + 14, w - 28 - bw - 10, 36, "", "Name your new config", 32, Icon.LAYERS, null, v -> go[0] = true);
        if (Controls.button(g, "cfg.create", x + w - 14 - bw, y + 14, bw, 36, "Create", null, Controls.Style.ACCENT)) {
            go[0] = true;
        }
        if (go[0]) {
            String name = Aqua.config().create(g.text("cfg.newname"));
            if (name == null) {
                Aqua.notifications().warn("Could not create it", "Use 1–32 letters, numbers, spaces, - or _, and a name not taken");
            } else {
                Aqua.notifications().success("Config created", name);
                creating = false;
                selected = name;
            }
        }
        return y + h;
    }

    private float importBar(Gui g, float x, float y, float w, float a) {
        float h = 118;
        Page.panel(g.ctx, x, y, w, h, a);
        float bw = Controls.buttonWidth("Add", null);
        boolean[] go = {false};
        Controls.textBox(g, "cfg.code", x + 14, y + 14, w - 28 - bw - 10, 36, "", "Paste a config code (" + ConfigManager.SHARE_PREFIX + "…)",
                20000, Icon.IMPORT, null, v -> go[0] = true);
        if (Controls.button(g, "cfg.code.add", x + w - 14 - bw, y + 14, bw, 36, "Add", null, Controls.Style.ACCENT)) {
            go[0] = true;
        }
        if (go[0]) {
            if (importCode(g.text("cfg.code"))) {
                g.setText("cfg.code", "");
            }
        }
        float fy = y + 66;
        Type.CARD_DESC.drawMid(g.ctx, Type.CARD_DESC.fit("Or put exported .json files in config/aqua/import", w * 0.5f), x + 16, fy + 18,
                Colors.withAlpha(Tokens.textSecondary(), a));
        float ow = Controls.buttonWidth("Open folder", Icon.FOLDER);
        float iw = Controls.buttonWidth("Import files", null);
        if (Controls.button(g, "cfg.files", x + w - 14 - iw, fy, iw, 36, "Import files", null, Controls.Style.GLASS)) {
            List<String> n = Aqua.config().importFromFolder();
            if (n.isEmpty()) {
                Aqua.notifications().info("Import", "No config files found there");
            } else {
                Aqua.notifications().success("Added to your library", String.join(", ", n));
            }
        }
        if (Controls.button(g, "cfg.folder", x + w - 14 - iw - 10 - ow, fy, ow, 36, "Open folder", Icon.FOLDER, Controls.Style.GLASS)) {
            Util.getOperatingSystem().open(Aqua.config().importDir());
        }
        return y + h;
    }

    private boolean importCode(String code) {
        String name = Aqua.config().importCode(code == null ? "" : code.strip(), null);
        if (name != null) {
            Aqua.notifications().success("Added to your library", name);
            selected = name;
            importing = false;
            return true;
        }
        Aqua.notifications().warn("Nothing to import", "That is not an Aqua config code");
        return false;
    }

    /** The bar for the config in use, or the one picked in the library, with everything it can do. */
    private float currentBar(Gui g, ConfigManager cfg, String name, boolean inUse, float x, float y, float w, float a) {
        boolean narrow = w < 640;
        float h = narrow ? 124 : 76;
        Page.panel(g.ctx, x, y, w, h, a);
        float th = 48;
        thumb(g, name, x + 14, y + 14, th * 1.1f, th, a, 10);
        float tx = x + 14 + th * 1.1f + 14;
        if (name.equals(renaming)) {
            boolean[] go = {false};
            Controls.textBox(g, "cfg.rename", tx, y + 16, Math.min(240, w - (tx - x) - 20), 34, name, "Name", 32, null, null, v -> go[0] = true);
            if (go[0]) {
                String to = g.text("cfg.rename");
                if (cfg.rename(name, to)) {
                    Aqua.notifications().success("Renamed", to);
                    if (name.equals(selected)) {
                        selected = to;
                    }
                } else {
                    Aqua.notifications().warn("Could not rename it", "Use 1–32 letters, numbers, spaces, - or _, and a name not taken");
                }
                renaming = null;
            }
        } else {
            Type.CARD_TITLE.draw(g.ctx, Type.CARD_TITLE.fit(name, w * 0.35f), tx, y + 18, Colors.withAlpha(Tokens.textPrimary(), a));
            String status = inUse ? "In use  ·  " + enabledCount() + " modules on" : "In your library";
            Paint.dot(g.ctx, tx + 3, y + 46, 2.6f, inUse ? Tokens.SUCCESS : Tokens.textMuted(), a);
            Type.CARD_DESC.drawMid(g.ctx, status, tx + 12, y + 46, Colors.withAlpha(Tokens.textSecondary(), a));
        }
        // Actions, right to left.
        float bx = x + w - 14;
        float by = narrow ? y + h - 14 - 34 : y + (h - 34) / 2f;
        if (narrow) {
            bx = x + w - 14;
        }
        if (!inUse) {
            float lw = Controls.buttonWidth("Load", null);
            bx -= lw;
            if (Controls.button(g, "cfg.load", bx, by, lw, 34, "Load", null, Controls.Style.ACCENT)) {
                cfg.switchTo(name);
                Aqua.notifications().success("\"" + name + "\" is now in use", "Your modules switched to it");
                selected = null;
            }
            bx -= 8;
        }
        float s = 34;
        bx -= s;
        boolean confirming = name.equals(selected) && System.currentTimeMillis() < deleteConfirm;
        if (!inUse && Controls.iconButton(g, "cfg.del", bx, by, s, Icon.TRASH, confirming ? "Click again to delete" : "Delete")) {
            if (confirming) {
                if (cfg.delete(name)) {
                    Aqua.notifications().info("Deleted", name);
                }
                selected = null;
                deleteConfirm = 0;
            } else {
                selected = name;
                deleteConfirm = System.currentTimeMillis() + 3000;
            }
        }
        if (confirming) {
            Paint.border(g.ctx, bx, by, s, s, s / 2f, 1.5f, Colors.withAlpha(Tokens.DANGER, a));
        }
        if (!inUse) {
            bx -= s + 8;
        }
        if (Controls.iconButton(g, "cfg.file", bx, by, s, Icon.EXPORT, "Save as a file")) {
            Path f = cfg.exportFile(name);
            if (f != null) {
                Aqua.notifications().success("Saved", "config/aqua/exports/" + f.getFileName());
            }
        }
        bx -= s + 8;
        if (Controls.iconButton(g, "cfg.code.copy", bx, by, s, Icon.COPY, "Copy config code")) {
            String code = cfg.exportCode(name);
            if (code != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(code);
                Aqua.notifications().success("Config code copied", name + " · " + code.length() + " characters");
            }
        }
        bx -= s + 8;
        if (Controls.iconButton(g, "cfg.dup", bx, by, s, Icon.LAYERS, "Duplicate")) {
            String n = cfg.duplicate(name, cfg.uniqueName(name + " copy"));
            if (n != null) {
                Aqua.notifications().success("Duplicated", n);
                selected = n;
            }
        }
        bx -= s + 8;
        if (Controls.iconButton(g, "cfg.ren", bx, by, s, Icon.EDIT, "Rename")) {
            renaming = name;
            g.setText("cfg.rename", name);
            g.focus("cfg.rename");
        }
        return y + h;
    }

    private void card(Gui g, String name, boolean inUse, boolean picked, float x, float y, float w, float h, float a) {
        String id = "cfg.card." + name;
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        Paint.card(g.ctx, x, y, w, h, hov, picked ? 1f : 0f, a);
        float ih = h - 64;
        thumb(g, name, x + 1, y + 1, w - 2, ih, a, 13);
        Type.CARD_TITLE.draw(g.ctx, Type.CARD_TITLE.fit(name, w - 30 - (inUse ? 80 : 0)), x + 16, y + ih + 12, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.CARD_DESC.draw(g.ctx, inUse ? enabledCount() + " modules on" : "Saved config", x + 16, y + ih + 32,
                Colors.withAlpha(Tokens.textSecondary(), a));
        if (inUse) {
            String t = "In use";
            float cw = Type.CHIP.width(t) + 34;
            float cx = x + w - 14 - cw;
            float cy = y + h - 22 - 12;
            Paint.fill(g.ctx, cx, cy, cw, 24, 12, Colors.withAlpha(0xFFFFFFFF, 0.06f * a));
            Paint.border(g.ctx, cx, cy, cw, 24, 12, 1f, Colors.withAlpha(0xFFFFFFFF, 0.14f * a));
            Paint.icon(g.ctx, Icon.CHECK, cx + 10, cy + 6, 12, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.CHIP.drawMid(g.ctx, t, cx + 26, cy + 12, Colors.withAlpha(Tokens.textPrimary(), a));
        }
        if (g.click(x, y, w, h)) {
            UiSounds.click(1.05f);
            selected = name;
            renaming = null;
        }
        if (g.rightClick(x, y, w, h)) {
            UiSounds.click(1.05f);
            selected = name;
        }
        if (g.doubled && over && !inUse) {
            Aqua.config().switchTo(name);
            Aqua.notifications().success("\"" + name + "\" is now in use", "Your modules switched to it");
        }
    }

    /** A config's picture: a soft gradient from its name, with the emblem, until photos exist. */
    private static void thumb(Gui g, String name, float x, float y, float w, float h, float a, float r) {
        int hash = name.hashCode();
        float hue = ((hash >>> 8) & 0xFF) / 255f;
        int top = Colors.hsv((0.72f + hue * 0.25f) % 1f, 0.55f, 0.32f, 255);
        int bottom = Colors.hsv((0.80f + hue * 0.2f) % 1f, 0.65f, 0.12f, 255);
        Paint.gradientV(g.ctx, x, y, w, h, r, Colors.withAlpha(top, a), Colors.withAlpha(bottom, a));
        Paint.stars(g.ctx, x + 4, y + 4, w - 8, h - 8, (hash & 0xFFF) / 40f, 0.6f * a);
        float es = Math.min(h * 0.5f, 64);
        Paint.radial(g.ctx, x + w / 2f, y + h / 2f, es * 1.2f, Tokens.glow(0.22f * a));
        R2D.texture(g.ctx, OrbitView.EMBLEM, x + w / 2f - es / 2f, y + h / 2f - es / 2f, es, es, Colors.withAlpha(0xFFFFFF, 0.85f * a));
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
