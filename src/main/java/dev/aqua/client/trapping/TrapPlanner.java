package dev.aqua.client.trapping;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.menu.Catalog;
import dev.aqua.client.donut.kit.GlassScreen;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.screen.Screen;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** One window for a trap: the zone, the countdown with its checklist, the tools that show in the game, and who died. */
public final class TrapPlanner extends GlassScreen {
    private String place;

    public TrapPlanner(String place, @Nullable Screen parent) {
        super("Trapping", parent);
        this.place = place;
    }

    @Override
    protected List<Place> places() {
        return List.of(new Place("plan", "Plan", Icon.CROSSHAIR), new Place("tools", "On Screen", Icon.LAYOUT), new Place("deaths", "Deaths", Icon.SKULL));
    }

    @Override
    protected String place() {
        return place;
    }

    @Override
    protected void go(String to) {
        place = to;
    }

    @Override
    protected String heading() {
        return switch (place) {
            case "tools" -> "On Screen";
            case "deaths" -> "Deaths";
            default -> "Trap Planner";
        };
    }

    @Override
    protected String tagline() {
        return switch (place) {
            case "tools" -> "What Aqua shows while you play";
            case "deaths" -> "From the server's messages, this session";
            default -> "Shows what you can see. You do the rest.";
        };
    }

    @Override
    protected GlassScreen copy() {
        return new TrapPlanner(place, null);
    }

    @Override
    protected void body(Kit k, float x, float y, float w, float h) {
        switch (place) {
            case "tools" -> tools(k, x, y, w, h);
            case "deaths" -> deaths(k, x, y, w, h);
            default -> plan(k, x, y, w, h);
        }
    }

    private void plan(Kit k, float x, float y, float w, float h) {
        float half = (w - 14) / 2f;
        TrapZone z = TrapZone.get();
        k.pane(x, y, half, h, 18);
        float px = x + 18;
        float pw = half - 36;
        k.label("Zone", px, y + 28, 16, Weight.SEMIBOLD, k.text());
        toggle(k, "trap.zone.on", px + pw - 40, y + 16, z);
        boolean set = z.box() != null;
        k.label(set ? z.describe() : "Not set in this world", px, y + 56, 13, Weight.MEDIUM, set ? k.text() : k.soft(), pw);
        String state = !set ? "Look at a spot and set it, or mark two corners." : !z.isEnabled() ? "Switch it on to get the cue." : z.inside().isEmpty() ? "Nobody you can see is in it." : String.join(", ", z.inside()) + " in the zone";
        k.paragraph(state, px, y + 70, pw, 12, Weight.REGULAR, z.inside().isEmpty() ? k.soft() : k.fade(Kit.GOOD));
        float by = y + 118;
        boolean can = mc().player != null;
        if (k.button("trap.here", px, by, pw, 34, "Zone where I look", Icon.CROSSHAIR, Kit.Style.ACCENT, can, null)) {
            z.here();
            z.setEnabled(true, false);
        }
        float bw = (pw - 10) / 2f;
        if (k.button("trap.a", px, by + 44, bw, 34, "First corner", null, Kit.Style.GLASS, can, null)) {
            z.corner(true);
            z.setEnabled(true, false);
        }
        if (k.button("trap.b", px + bw + 10, by + 44, bw, 34, "Second corner", null, Kit.Style.GLASS, can, null)) {
            z.corner(false);
            z.setEnabled(true, false);
        }
        if (set && k.button("trap.clear", px, by + 88, pw, 34, "Remove zone", Icon.TRASH, Kit.Style.QUIET)) {
            z.clear();
        }
        if (h > 330) {
            k.paragraph("The cue comes only for players in front of you with nothing solid in between.", px, by + 142, pw, 11.5f, Weight.REGULAR, k.faint());
        }

        RailTimer t = RailTimer.get();
        float rx = x + half + 14;
        k.pane(rx, y, half, 176, 18);
        px = rx + 18;
        k.label("Countdown", px, y + 28, 16, Weight.SEMIBOLD, k.text());
        toggle(k, "trap.timer.on", px + pw - 40, y + 16, t);
        String big = t.running() ? String.format(Locale.ROOT, "%.1f", t.left()) : t.now() ? "Now" : String.format(Locale.ROOT, "%.1f", t.seconds.d());
        float cx = px + pw / 2f;
        k.middle(big, cx, y + 78, 38, Weight.BOLD, t.now() ? k.fade(Kit.GOOD) : k.text());
        if (k.round("trap.less", cx - 100, y + 62, 32, Icon.CHEVRON_LEFT, "Half a second less")) {
            t.seconds.set(Math.max(1, t.seconds.d() - 0.5));
        }
        if (k.round("trap.more", cx + 68, y + 62, 32, Icon.CHEVRON_RIGHT, "Half a second more")) {
            t.seconds.set(Math.min(120, t.seconds.d() + 0.5));
        }
        if (k.button("trap.start", px, y + 124, pw, 34, t.running() ? "Stop" : "Start", t.running() ? Icon.CLOSE : Icon.PLAY, t.running() ? Kit.Style.GLASS : Kit.Style.ACCENT)) {
            t.setEnabled(true, false);
            t.press();
        }
        float cy = y + 190;
        float ch = h - 190;
        k.pane(rx, cy, half, ch, 18);
        k.label("Checklist", px, cy + 26, 16, Weight.SEMIBOLD, k.text());
        List<String> steps = t.steps();
        long done = steps.stream().filter(t::done).count();
        k.right(done + " of " + steps.size(), px + pw - (done > 0 ? 38 : 0), cy + 26, 12, Weight.MEDIUM, done == steps.size() && done > 0 ? k.fade(Kit.GOOD) : k.soft());
        if (done > 0 && k.round("trap.steps.clear", px + pw - 28, cy + 12, 28, Icon.RESET, "Clear the ticks")) {
            t.clearSteps();
        }
        k.beginScroll("trap.steps", px, cy + 46, pw, ch - 58);
        float ry = 0;
        for (int i = 0; i < steps.size(); i++, ry += 38) {
            String s = steps.get(i);
            boolean on = t.done(s);
            if (k.card("trap.step." + i, 0, ry, pw, 33, 11, false)) {
                t.tick(s, !on);
            }
            R2D.round(k.ctx, 10, ry + 8, 17, 17, 6, on ? k.fade(Kit.GOOD) : k.white(0.10f));
            if (on) {
                R2D.icon(k.ctx, Icon.CHECK, 12.5f, ry + 10.5f, 12, k.black(0.75f));
            } else {
                R2D.outline(k.ctx, 10, ry + 8, 17, 17, 6, 0.8f, k.white(0.3f));
            }
            k.label(s, 38, ry + 16.5f, 12.5f, Weight.MEDIUM, on ? k.soft() : k.text(), pw - 48);
        }
        k.endScroll(ry - 5);
    }

    private static void toggle(Kit k, String id, float x, float y, Module m) {
        boolean on = k.toggle(id, x, y, m.isEnabled());
        if (on != m.isEnabled()) {
            m.setEnabled(on, false);
        }
    }

    private void tools(Kit k, float x, float y, float w, float h) {
        k.beginScroll("trap.tools", x, y, w - 8, h);
        int cols = w > 560 ? 2 : 1;
        float cw = (w - 8 - (cols - 1) * 12) / cols;
        int n = 0;
        for (Module m : Aqua.modules().inCategory(Category.TRAPPING)) {
            if (m.id().equals("trap_planner")) {
                continue;
            }
            float cx = n % cols * (cw + 12);
            float cy = n / cols * 78f;
            k.pane(cx, cy, cw, 68, 16);
            R2D.round(k.ctx, cx + 13, cy + 15, 38, 38, 12, k.white(0.08f));
            R2D.icon(k.ctx, Catalog.icon(m), cx + 23, cy + 25, 18, k.text());
            k.label(m.name(), cx + 64, cy + 25, 13.5f, Weight.SEMIBOLD, k.text(), cw - 130);
            k.label(Catalog.line(m), cx + 64, cy + 44, 11.5f, Weight.REGULAR, k.soft(), cw - 130);
            toggle(k, "trap.tool." + m.id(), cx + cw - 56, cy + 22, m);
            n++;
        }
        k.endScroll((n + cols - 1) / cols * 78f - 10);
    }

    private void deaths(Kit k, float x, float y, float w, float h) {
        List<DeathAlerts.Death> l = DeathAlerts.deaths();
        if (l.isEmpty()) {
            boolean on = Aqua.modules().byId("death_alerts").isEnabled();
            k.message(x, y, w, h - 40, Icon.SKULL, on ? "Nobody has died yet" : "Death Alerts is off", on ? "Deaths the server announces are listed here." : "Switch it on to be told when a player dies.");
            if (!on && k.button("trap.deaths.on", x + w / 2f - 60, y + h / 2f + 46, 120, 34, "Switch on", null, Kit.Style.ACCENT)) {
                Aqua.modules().byId("death_alerts").setEnabled(true, false);
            }
            return;
        }
        k.beginScroll("trap.deaths", x, y, w - 8, h);
        float ry = 0;
        for (DeathAlerts.Death d : l) {
            if (k.visible(ry, 46)) {
                k.pane(0, ry, w - 8, 46, 13);
                k.head(null, d.who(), 11, ry + 11, 24);
                k.label(d.who(), 48, ry + 16, 13, Weight.SEMIBOLD, k.text(), w - 160);
                k.label(d.line(), 48, ry + 32, 11.5f, Weight.REGULAR, k.soft(), w - 160);
                k.right(dev.aqua.client.donut.market.Amount.ago(System.currentTimeMillis() - d.at()), w - 24, ry + 23, 12, Weight.MEDIUM, k.soft());
            }
            ry += 52;
        }
        k.endScroll(ry - 6);
    }
}
