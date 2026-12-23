package dev.aqua.client.stream.ui;

import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.hud.StreamPaint;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Finished giveaways and their winners. */
final class HistoryPage extends StudioPage {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.UK);
    private static final float ROW = 92, GAP = 8;

    HistoryPage(StudioScreen s) {
        super(s);
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        Giveaway g = Giveaway.get();
        List<Giveaway.Record> all = g.history();
        title(k, x, "History", all.isEmpty() ? "" : "The code of a draw is made from the list of names and the place that was picked, so it shows the list was not changed later.", w);
        float top = 86, lh = h - top - 24;
        if (all.isEmpty()) {
            R2D.icon(k.ctx, Icon.CLOCK, x + w / 2 - 20, h / 2 - 50, 40, k.a(0x66FFFFFF));
            k.centre("Finished giveaways are kept here.", x + w / 2, h / 2 + 12, 14, Weight.MEDIUM, Kit.DIM);
            return;
        }
        float off = k.scrollArea("history", x, top, w, lh, all.size() * (ROW + GAP) - GAP);
        for (int i = Math.max(0, (int) (off / (ROW + GAP))); i < all.size() && i * (ROW + GAP) - off < lh; i++) {
            Giveaway.Record r = all.get(i);
            float ry = top + i * (ROW + GAP) - off, rw = w - 10;
            card(k, x, ry, rw, ROW);
            k.cut(r.title() + (r.prize().isEmpty() ? "" : " · " + r.prize()), x + 16, ry + 20, 14.5f, Weight.SEMIBOLD, Kit.TEXT, rw - 270);
            k.right(WHEN.format(Instant.ofEpochMilli(r.time()).atZone(ZoneId.systemDefault())) + " · " + Giveaway.number(r.entries()) + (r.entries() == 1 ? " person" : " people"),
                    x + rw - 52, ry + 20, 12, Weight.MEDIUM, Kit.DIM);
            k.button("forget." + i, x + rw - 42, ry + 6, 28, 28, "", Icon.TRASH, Kit.Look.PLAIN, true, () -> g.deleteHistory(r));
            float cx = x + 16;
            int left = r.draws().size();
            for (Giveaway.Draw d : r.draws()) {
                String n = dev.aqua.client.render.font.AquaFont.ellipsize(d.winner().name(), 130, 13.5f, Weight.SEMIBOLD);
                String sub = d.replaced() ? "did not turn up" : d.odds().replaceAll(" \\(.*", "") + " · " + d.receipt();
                float cw = 50 + Math.max(R2D.width(n, 13.5f, Weight.SEMIBOLD), R2D.width(sub, 11, Weight.MEDIUM)) + 14;
                if (cx + cw > x + rw - (left > 1 ? 60 : 10)) {
                    k.text("+" + left, cx + 6, ry + 60, 13, Weight.SEMIBOLD, Kit.DIM);
                    break;
                }
                R2D.round(k.ctx, cx, ry + 38, cw, 44, 13, k.a(0x14FFFFFF));
                float was = k.alpha;
                k.alpha *= d.replaced() ? 0.5f : 1;
                StreamPaint.avatar(k.ctx, cx + 7, ry + 44, 32, d.winner().name(), d.winner().platform(), k.alpha);
                k.text(n, cx + 48, ry + 52, 13.5f, Weight.SEMIBOLD, Kit.TEXT);
                k.text(sub, cx + 48, ry + 68, 11, Weight.MEDIUM, Kit.DIM);
                k.alpha = was;
                cx += cw + 8;
                left--;
            }
        }
        k.endScroll();
    }
}
