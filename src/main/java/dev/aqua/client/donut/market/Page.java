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

    /** True for pages that show what the server's menu told: they open again when that menu is closed. */
    boolean returns() {
        return false;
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
            if (returns()) {
                MenuReader.comeBackTo(screen.place());
            }
            mc.setScreen(null);
        }
    }

    /** Says why there is nothing to show yet, with the one button that changes it. */
    protected void nothing(Kit k, float x, float y, float w, float h, Icon icon, String title, String help, String label, String line) {
        k.message(x, y, w, h - 30, icon, title, help);
        float bw = Kit.buttonWidth(label, Icon.SERVER) + 12;
        command(k, "nothing.open", x + (w - bw) / 2f, y + h / 2f + 50, bw, label, Icon.SERVER, Kit.Style.ACCENT, line);
    }

    /** "Seen 4m ago". */
    protected static String seen(long at) {
        return "Seen " + Amount.ago(System.currentTimeMillis() - at);
    }
}
