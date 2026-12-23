package dev.aqua.client.donut.market;

import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;

/** Where the numbers come from, and the two switches that matter for it. */
final class AboutPage extends Page {
    AboutPage(MarketScreen s) {
        super(s, "How it works");
    }

    @Override
    String tagline() {
        return "No key, no account, nothing to set up";
    }

    private static final String[][] ROWS = {
            {"Auctions and prices", "Every auction page you look at on the server is remembered. The more you look, the better the usual prices."},
            {"Player stats", "Look up sends /stats once. The numbers the server shows are kept here."},
            {"Leaderboards", "Open one on the server and its places are kept here."},
            {"You", "Your own numbers come from the server's sidebar, by themselves."}};
    private static final Icon[] ICONS = {Icon.BOX, Icon.PERSON, Icon.STAR, Icon.PULSE};

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        k.beginScroll("about", x, y, w - 8, h);
        w -= 8;
        float cy = 0;
        for (int i = 0; i < ROWS.length; i++) {
            k.pane(0, cy, w, 62, 16);
            R2D.icon(k.ctx, ICONS[i], 20, cy + 21, 20, k.text());
            k.label(ROWS[i][0], 58, cy + 22, 13.5f, Weight.SEMIBOLD, k.text(), w - 74);
            k.label(ROWS[i][1], 58, cy + 42, 11.5f, Weight.REGULAR, k.soft(), w - 74);
            cy += 70;
        }
        cy = toggle(k, "about.back", w, cy, "Come back to this window", "After you close a menu you opened from here", DonutHub.get().comeBack);
        cy = toggle(k, "about.any", w, cy, "Also on other servers", "Commands normally work only on donutsmp.net", DonutHub.get().anyServer);
        k.endScroll(cy - 8);
    }

    private static float toggle(Kit k, String id, float w, float cy, String name, String line, BoolSetting s) {
        k.pane(0, cy, w, 56, 16);
        k.label(name, 20, cy + 20, 13, Weight.SEMIBOLD, k.text(), w - 110);
        k.label(line, 20, cy + 38, 11.5f, Weight.REGULAR, k.soft(), w - 110);
        boolean on = k.toggle(id, w - 60, cy + 16, s.on());
        if (on != s.on()) {
            s.set(on);
        }
        return cy + 64;
    }
}
