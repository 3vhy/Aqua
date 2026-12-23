package dev.aqua.client.stream.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.chat.Platform;
import dev.aqua.client.stream.giveaway.Entry;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.hud.StreamPaint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Everyone in the giveaway: search, add, remove, export. */
final class PeoplePage extends StudioPage {
    private static final float ROW = 46;
    private String search = "";
    private String adding = "";
    private List<Entry> shown = List.of();
    private long version = -1;
    private String searched;

    PeoplePage(StudioScreen s) {
        super(s);
    }

    private void refresh() {
        Giveaway g = Giveaway.get();
        if (version == g.version() && search.equals(searched)) {
            return;
        }
        version = g.version();
        searched = search;
        String q = search.toLowerCase(Locale.ROOT);
        List<Entry> l = new ArrayList<>();
        for (Entry e : g.entries()) {
            if (q.isEmpty() || e.name().toLowerCase(Locale.ROOT).contains(q)) {
                l.add(e);
            }
        }
        Collections.reverse(l);
        shown = l;
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        Giveaway g = Giveaway.get();
        refresh();
        title(k, x, "People", g.count() == 0 ? "Nobody has joined yet" : Giveaway.number(g.count()) + " in the draw. Each has a chance of " + Giveaway.odds(g.pool().size()), w - 130);
        float bw = k.buttonWidth("Export list", Icon.EXPORT);
        k.button("export", x + w - bw, 32, bw, 34, "Export list", Icon.EXPORT, Kit.Look.NORMAL, g.count() > 0, () -> {
            var file = g.export(() -> Aqua.notifications().success("Giveaway", "The list was saved"));
            net.minecraft.util.Util.getOperatingSystem().open(file.getParent());
        });
        float top = 86;
        k.field("search", x, top, 250, 34, search, "Search", 32, false, v -> search = v.strip(), v -> search = v.strip());
        k.field("add", x + w - 300, top, 214, 34, adding, "Add a name yourself", 32, false, v -> adding = v, v -> adding = v);
        k.button("addgo", x + w - 78, top, 78, 34, "Add", Icon.PLUS, Kit.Look.PRIMARY, true, () -> {
            if (g.addByHand(adding)) {
                adding = "";
            } else if (!adding.isBlank()) {
                Aqua.notifications().warn("Giveaway", "That name is in the list already");
            }
        });
        // How many from where.
        float cx = x, cy = top + 54;
        for (Platform p : Platform.values()) {
            int n = g.count(p);
            if (n > 0) {
                R2D.circle(k.ctx, cx + 5, cy, 4.5f, k.a(p.color));
                cx += 16 + k.text(p.label + "  " + Giveaway.number(n), cx + 16, cy, 12.5f, Weight.MEDIUM, Kit.SOFT) + 20;
            }
        }
        float ly = top + 72, lh = h - ly - 24;
        card(k, x, ly, w, lh);
        if (shown.isEmpty()) {
            k.centre(g.count() == 0 ? "People appear here as they join from chat." : "No name like that.", x + w / 2, ly + lh / 2, 14, Weight.MEDIUM, Kit.DIM);
            return;
        }
        // Two columns; only the rows in view are drawn, however long the list is.
        float each = (w - 24) / 2;
        int rows = (shown.size() + 1) / 2;
        float off = k.scrollArea("people", x + 6, ly + 6, w - 12, lh - 12, rows * ROW);
        int first = Math.max(0, (int) (off / ROW)), last = Math.min(rows - 1, (int) ((off + lh) / ROW));
        for (int r = first; r <= last; r++) {
            for (int c = 0; c < 2; c++) {
                int i = r * 2 + c;
                if (i >= shown.size()) {
                    break;
                }
                Entry e = shown.get(i);
                float ex = x + 10 + c * each, ey = ly + 6 + r * ROW - off;
                boolean hv = k.hover(ex, ey, each - 4, ROW);
                if (hv) {
                    R2D.round(k.ctx, ex, ey + 2, each - 4, ROW - 4, 11, k.a(0x14FFFFFF));
                }
                StreamPaint.avatar(k.ctx, ex + 8, ey + 7, 32, e.name(), e.platform(), k.alpha);
                k.cut(e.name(), ex + 50, ey + 16, 14, Weight.SEMIBOLD, Kit.TEXT, each - 100);
                k.text((e.platform() == Platform.MANUAL ? "Added by you" : e.platform().label) + " · " + StreamPaint.ago(e.joinedAt()), ex + 50, ey + 32, 11.5f, Weight.MEDIUM, Kit.DIM);
                k.button("remove." + e.name(), ex + each - 38, ey + 9, 28, 28, "", Icon.CLOSE, hv ? Kit.Look.DANGER : Kit.Look.PLAIN, true, () -> g.remove(e.key()));
            }
        }
        k.endScroll();
    }
}
