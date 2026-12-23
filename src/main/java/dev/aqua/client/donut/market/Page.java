package dev.aqua.client.donut.market;

import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;

/** One page of the Donut SMP window. */
abstract class Page {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();
    protected final MarketScreen screen;
    final String title;

    Page(MarketScreen screen, String title) {
        this.screen = screen;
        this.title = title;
    }

    abstract String tagline();

    abstract void draw(Kit k, float x, float y, float w, float h);

    /** Controls at the right of the title; returns where they start. */
    float tools(Kit k, float right, float cy) {
        return right;
    }

    boolean key(KeyInput in) {
        return false;
    }

    /** A button that sends one command and hands over to the server's own menu. */
    protected void command(Kit k, String id, float x, float y, float w, String label, Icon icon, Kit.Style style, String line) {
        DonutLink.Refusal no = DonutLink.refusal(line);
        boolean ok = no == null || no == DonutLink.Refusal.DOUBLE;
        if (k.button(id, x, y, w, 34, label, icon, style, ok, ok ? "Sends /" + DonutLink.clean(line) + " once" : no.text)) {
            send(line);
        }
    }

    protected void send(String line) {
        if (DonutLink.send(line) && mc.currentScreen == screen) {
            mc.setScreen(null);
        }
    }

    /** Draws why there is nothing to show. True when the page should stop there. */
    protected boolean waiting(Kit k, DonutApi.Slot<?> s, float x, float y, float w, float h) {
        if (s.value() != null) {
            return false;
        }
        if (s.problem() != null && !s.loading()) {
            DonutApi.Problem p = s.problem();
            boolean key = p == DonutApi.Problem.NO_KEY || p == DonutApi.Problem.BAD_KEY;
            k.message(x, y, w, h - 30, key ? Icon.LOCK : p == DonutApi.Problem.NOT_FOUND ? Icon.SEARCH : p == DonutApi.Problem.BUSY ? Icon.TIMER : Icon.CLOUD, p.title, p.help);
            String label = key ? "Connect" : "Try again";
            float bw = Kit.buttonWidth(label, null) + 16;
            if (p != DonutApi.Problem.BUSY && k.button("problem.fix", x + (w - bw) / 2f, y + h / 2f + 50, bw, 34, label, null, Kit.Style.ACCENT)) {
                if (key) {
                    screen.show("connect");
                } else {
                    s.refresh();
                }
            }
        } else {
            k.spinner(x + w / 2f, y + h / 2f, 13);
        }
        return true;
    }

    /** "Updated 12 s ago", or what is wrong with the newest try. */
    protected static String freshness(DonutApi.Slot<?> s) {
        if (s.value() == null) {
            return "";
        }
        if (s.problem() != null) {
            return s.problem().title + ", shown from " + Amount.ago(System.currentTimeMillis() - s.at());
        }
        return s.loading() ? "Updating" : "Updated " + Amount.ago(System.currentTimeMillis() - s.at());
    }
}
