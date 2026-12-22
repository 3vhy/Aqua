package dev.aqua.client.donut.market;

import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Tiles that each send one command: the Quick Commands pad, and the shop's categories. Every tile can be changed. */
final class TilesPage extends Page {
    private final boolean pad;
    private boolean editing;
    @Nullable private MarketStore.Tile chosen;

    TilesPage(MarketScreen s, boolean pad) {
        super(s, pad ? "Quick Commands" : "Shop");
        this.pad = pad;
    }

    private List<MarketStore.Tile> tiles() {
        return pad ? MarketStore.pad() : MarketStore.shop();
    }

    @Override
    String tagline() {
        return editing ? "Click a tile to change it" : pad ? "One click sends one command. Keys 1 to 9 work too." : "Opens the shop and marks the category for you";
    }

    @Override
    float tools(Kit k, float right, float cy) {
        float w = Kit.buttonWidth(editing ? "Done" : "Edit", editing ? Icon.CHECK : Icon.EDIT);
        if (k.button("tiles.edit", right - w, cy - 17, w, 34, editing ? "Done" : "Edit", editing ? Icon.CHECK : Icon.EDIT, editing ? Kit.Style.ACCENT : Kit.Style.GLASS)) {
            editing = !editing;
            chosen = null;
            MarketStore.save();
        }
        right -= w + 10;
        if (!pad && !editing) {
            float ow = Kit.buttonWidth("Open shop", Icon.HANGER);
            command(k, "tiles.shop", right - ow, cy - 17, ow, "Open shop", Icon.HANGER, Kit.Style.ACCENT, DonutHub.get().shop.get());
            right -= ow + 10;
        }
        return right;
    }

    private void run(MarketStore.Tile t) {
        if (!t.find.isBlank()) {
            ServerMenus.find(t.find);
        }
        send(t.command);
    }

    @Override
    boolean key(KeyInput in) {
        int i = in.key() - GLFW.GLFW_KEY_1;
        if (pad && !editing && in.modifiers() == 0 && i >= 0 && i < 9 && i < tiles().size()) {
            run(tiles().get(i));
            return true;
        }
        return false;
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        List<MarketStore.Tile> tiles = tiles();
        float editor = editing && chosen != null ? 258 : 0;
        float gw = w - editor - (editor > 0 ? 14 : 0) - 8;
        int cols = Math.max(2, (int) (gw / 170));
        float gap = 12;
        float cw = (gw - gap * (cols - 1)) / cols;
        float ch = 104;
        int n = tiles.size() + (editing && tiles.size() < 40 ? 1 : 0);
        if (n == 0) {
            k.message(x, y, w, h, Icon.COMMAND, "No tiles", "Press Edit to add one.");
            return;
        }
        k.beginScroll("tiles.grid", x, y, gw, h);
        for (int i = 0; i < n; i++) {
            float cx = i % cols * (cw + gap);
            float cy = (i / cols) * (ch + gap);
            if (i == tiles.size()) {
                if (k.card("tiles.add", cx, cy, cw, ch, 17, false)) {
                    MarketStore.Tile t = new MarketStore.Tile("New tile", pad ? "" : DonutHub.get().shop.get(), "minecraft:paper", "");
                    tiles.add(t);
                    chosen = t;
                    MarketStore.save();
                }
                R2D.icon(k.ctx, Icon.PLUS, cx + cw / 2f - 9, cy + 30, 18, k.soft());
                k.middle("Add a tile", cx + cw / 2f, cy + 66, 12.5f, Weight.MEDIUM, k.soft());
                break;
            }
            MarketStore.Tile t = tiles.get(i);
            DonutLink.Refusal no = editing ? null : DonutLink.refusal(t.command);
            boolean ok = no == null || no == DonutLink.Refusal.DOUBLE;
            if (k.card("tiles." + (pad ? "pad." : "shop.") + i, cx, cy, cw, ch, 17, editing && chosen == t)) {
                if (editing) {
                    chosen = t;
                } else {
                    run(t);
                }
            }
            if (!editing && k.g.hover(cx, cy, cw, ch)) {
                k.g.tooltip(ok ? "Sends /" + DonutLink.clean(t.command) + " once" : no.text);
            }
            float a = ok ? 1f : 0.5f;
            k.item(Items.icon(t.icon), cx + 14, cy + 13, 32, false);
            k.faded(a, () -> {
                k.label(t.label, cx + 15, cy + 63, 13.5f, Weight.SEMIBOLD, k.text(), cw - 28);
                String sub = "/" + DonutLink.clean(t.command) + (t.find.isBlank() ? "" : ", marks \"" + t.find + "\"");
                k.label(sub, cx + 15, cy + 82, 11.5f, Weight.REGULAR, k.soft(), cw - 28);
            });
            if (pad && i < 9 && !editing) {
                R2D.round(k.ctx, cx + cw - 34, cy + 13, 20, 20, 7, k.white(0.09f));
                k.middle(String.valueOf(i + 1), cx + cw - 24, cy + 23, 11, Weight.SEMIBOLD, k.soft());
            }
        }
        k.endScroll((n + cols - 1) / cols * (ch + gap) - gap);
        if (editor > 0) {
            edit(k, x + w - editor, y, editor, Math.min(h, 408), tiles);
        }
    }

    private void edit(Kit k, float x, float y, float w, float h, List<MarketStore.Tile> tiles) {
        MarketStore.Tile t = chosen;
        k.pane(x, y, w, h, 16);
        float px = x + 14;
        float pw = w - 28;
        String id = "tile." + System.identityHashCode(t);
        float cy = y + 20;
        k.section("Name", px, cy);
        k.spot("tiles.name", px, cy + 10, pw, 32);
        t.label = k.field(id + ".name", px, cy + 10, pw, 32, t.label, "Name", 30, null, v -> t.label = v, null);
        cy += 60;
        k.section("Command, without the slash", px, cy);
        k.spot("tiles.command", px, cy + 10, pw, 32);
        t.command = k.field(id + ".command", px, cy + 10, pw, 32, t.command, "spawn", 160, null, v -> t.command = v, null);
        cy += 60;
        k.section("Mark in the menu it opens", px, cy);
        k.spot("tiles.find", px, cy + 10, pw, 32);
        t.find = k.field(id + ".find", px, cy + 10, pw, 32, t.find, "Nothing", 40, null, v -> t.find = v, null);
        cy += 60;
        k.section("Icon item", px, cy);
        k.spot("tiles.icon", px, cy + 10, pw - 42, 32);
        t.icon = k.field(id + ".icon", px, cy + 10, pw - 42, 32, t.icon.replace("minecraft:", ""), "ender_pearl", 60, null, v -> t.icon = v.strip().replace(' ', '_'), null);
        k.item(Items.icon(t.icon.toLowerCase(java.util.Locale.ROOT)), px + pw - 32, cy + 10, 32, false);
        int i = tiles.indexOf(t);
        float by = y + h - 90;
        if (k.button("tiles.left", px, by, pw / 2f - 4, 32, "Earlier", Icon.CHEVRON_LEFT, Kit.Style.GLASS, i > 0, null)) {
            java.util.Collections.swap(tiles, i, i - 1);
        }
        if (k.button("tiles.right", px + pw / 2f + 4, by, pw / 2f - 4, 32, "Later", Icon.CHEVRON_RIGHT, Kit.Style.GLASS, i < tiles.size() - 1, null)) {
            java.util.Collections.swap(tiles, i, i + 1);
        }
        if (k.button("tiles.delete", px, by + 42, pw, 32, "Delete tile", Icon.TRASH, Kit.Style.DANGER)) {
            tiles.remove(t);
            chosen = null;
            MarketStore.save();
        }
    }
}
