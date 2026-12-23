package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;

/** The player's API key: get it, paste it, check it, remove it. */
final class ConnectPage extends Page {
    private String typed = "";
    private boolean checked;

    ConnectPage(MarketScreen s) {
        super(s, "Connect");
    }

    @Override
    String tagline() {
        return "Your own key opens auctions, stats and leaderboards";
    }

    private void use(String key) {
        if (ApiKey.set(key)) {
            typed = "";
            KeyFinder.forget();
            checked = true;
            Aqua.notifications().success("Donut SMP", "Your API key is saved on this computer");
        } else {
            Aqua.notifications().warn("Donut SMP", "That does not look like an API key");
        }
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        boolean have = ApiKey.present();
        k.pane(x, y, w, 128, 18);
        R2D.icon(k.ctx, have ? Icon.CHECK : Icon.LOCK, x + 20, y + 20, 20, have ? k.fade(Kit.GOOD) : k.text());
        k.label(have ? "Your key" : "Paste your key", x + 52, y + 30, 15, Weight.SEMIBOLD, k.text());
        if (have) {
            k.label(ApiKey.masked(), x + 20, y + 62, 14, Weight.MEDIUM, k.soft());
            String state = "Saved on this computer only";
            int tone = k.soft();
            if (checked) {
                DonutApi.Slot<Market.Stats> s = DonutApi.get().stats(mc.getSession().getUsername());
                // "Not found" also means the key was accepted.
                boolean good = s.value() != null || s.problem() == DonutApi.Problem.NOT_FOUND;
                state = s.loading() ? "Checking" : good ? "The server accepts it" : s.problem() == null ? "Checking" : s.problem().title;
                tone = s.loading() || s.problem() == null && !good ? k.soft() : k.fade(good ? Kit.GOOD : Kit.WARN);
            }
            k.label(state, x + 20, y + 96, 12.5f, Weight.MEDIUM, tone);
            if (k.button("connect.remove", x + w - 116, y + 78, 96, 34, "Remove", Icon.TRASH, Kit.Style.DANGER)) {
                ApiKey.remove();
                checked = false;
            }
            if (k.button("connect.check", x + w - 220, y + 78, 96, 34, "Check", null, Kit.Style.GLASS)) {
                checked = true;
                DonutApi.get().stats(mc.getSession().getUsername()).refresh();
            }
        } else {
            typed = k.secret("connect.key", x + 20, y + 72, w - 40 - 106, 36, typed, "API key", 512, this::use);
            if (k.button("connect.save", x + w - 20 - 96, y + 73, 96, 34, "Save", null, Kit.Style.ACCENT, !typed.isBlank(), "Paste your key first")) {
                use(typed);
            }
        }
        float cy = y + 142;
        k.pane(x, cy, w, 116, 18);
        k.label("Get a key from the server", x + 20, cy + 28, 15, Weight.SEMIBOLD, k.text());
        String found = KeyFinder.found();
        String line = found != null ? "The server sent a key: " + ApiKey.mask(found) : KeyFinder.listening() ? "Waiting for the server's reply" : "Sends one /" + DonutHub.get().api.get() + " and looks for the key in the reply.";
        k.label(line, x + 20, cy + 50, 12.5f, Weight.REGULAR, k.soft(), w - 40);
        String cmd = DonutHub.get().api.get();
        DonutLink.Refusal no = DonutLink.refusal(cmd);
        boolean ok = no == null || no == DonutLink.Refusal.DOUBLE;
        if (k.button("connect.get", x + 20, cy + 68, 110, 34, "Get key", Icon.SERVER, found != null ? Kit.Style.GLASS : Kit.Style.ACCENT, ok, ok ? "Sends /" + DonutLink.clean(cmd) + " once" : no.text)
                && DonutLink.send(cmd)) {
            KeyFinder.listen();
        }
        if (found != null && k.button("connect.use", x + 140, cy + 68, 130, 34, "Use this key", Icon.CHECK, Kit.Style.ACCENT)) {
            use(found);
        }
        cy += 130;
        k.pane(x, cy, w, 74, 18);
        k.label("Privacy", x + 20, cy + 24, 13, Weight.SEMIBOLD, k.text());
        k.label("The key stays in its own file, goes only to api.donutsmp.net, and is never part of an export or a log.", x + 20, cy + 47, 12, Weight.REGULAR, k.soft(), w - 40);
        cy += 88;
        if (cy + 58 <= y + h) {
            k.pane(x, cy, w, 56, 18);
            k.label("Also on other servers", x + 20, cy + 20, 13, Weight.SEMIBOLD, k.text());
            k.label("Commands normally work only on donutsmp.net", x + 20, cy + 38, 11.5f, Weight.REGULAR, k.soft(), w - 110);
            var any = DonutHub.get().anyServer;
            boolean on = k.toggle("connect.any", x + w - 60, cy + 16, any.on());
            if (on != any.on()) {
                any.set(on);
            }
        }
    }
}
