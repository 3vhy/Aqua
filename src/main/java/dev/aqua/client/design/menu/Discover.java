package dev.aqua.client.design.menu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.config.ConfigManager;
import dev.aqua.client.config.Look;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.social.Social;
import dev.aqua.client.social.SocialClient;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Configs to try: looks that come with Aqua, and those players on the same relay chose to share. Only the look of a
 * config is shared or taken over ({@link Look}); trying one adds a config, so the one in use before is never changed.
 */
final class Discover {
    /** {@code id} is empty for the looks that come with Aqua. */
    private static final class Entry {
        String id = "";
        String name = "";
        String line = "";
        boolean mine;
        @Nullable JsonObject look;
        @Nullable ConfigCard card;
        /** A picture for looks that have no sky of their own. */
        @Nullable net.minecraft.util.Identifier picture;
        boolean asked;
    }

    @Nullable private static List<Entry> ours;
    private final List<Entry> shared = new ArrayList<>();
    private boolean top;
    private boolean more;
    private boolean loading;
    private boolean asked;
    private int page;
    private int serial;
    private String query = "";
    private final Consumer<String> used;

    Discover(Consumer<String> used) {
        this.used = used;
    }

    private static List<Entry> ours() {
        if (ours == null) {
            ours = new ArrayList<>();
            try (var in = Discover.class.getResourceAsStream("/assets/aqua/looks/aqua.json"); var r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                for (JsonElement e : JsonParser.parseReader(r).getAsJsonArray()) {
                    Entry x = new Entry();
                    x.name = e.getAsJsonObject().get("name").getAsString();
                    x.line = e.getAsJsonObject().get("about").getAsString();
                    fill(x, e.getAsJsonObject().getAsJsonObject("look"));
                    if (e.getAsJsonObject().has("picture")) {
                        x.picture = net.minecraft.util.Identifier.of("aqua", "textures/looks/" + e.getAsJsonObject().get("picture").getAsString() + ".png");
                    }
                    ours.add(x);
                }
            } catch (Exception e) {
                Problems.report("Aqua's own looks could not be read", e);
            }
        }
        return ours;
    }

    private static void fill(Entry x, JsonObject o) {
        x.look = Look.of(o);
        x.card = ConfigCard.read(x.look, List.copyOf(Aqua.modules().all()), 0);
    }

    // ------------------------------------------------------------------ the relay

    private static JsonObject ask(String what) {
        JsonObject o = new JsonObject();
        o.addProperty("do", what);
        return o;
    }

    private static void board(JsonObject what, Consumer<JsonObject> then) {
        var core = SocialClient.core();
        if (core == null) {
            then.accept(null);
            return;
        }
        core.board(what).thenAccept(a -> MinecraftClient.getInstance().execute(() -> then.accept(a)));
    }

    private void load(int p) {
        if (loading && p > 0) {
            return;
        }
        loading = true;
        asked = true;
        int mine = ++serial;
        JsonObject o = ask("list");
        o.addProperty("q", query);
        o.addProperty("s", top ? "top" : "new");
        o.addProperty("p", p);
        board(o, a -> {
            if (mine != serial) {
                return;
            }
            loading = false;
            if (p == 0) {
                shared.clear();
            }
            page = p;
            more = false;
            if (a == null || !a.has("l")) {
                return;
            }
            try {
                more = a.get("more").getAsBoolean();
                JsonArray l = a.getAsJsonArray("l");
                for (int i = 0; i < Math.min(l.size(), 24); i++) {
                    JsonObject e = l.get(i).getAsJsonObject();
                    Entry x = new Entry();
                    x.id = e.get("id").getAsString();
                    x.name = clean(e.get("name").getAsString(), 32);
                    int uses = e.get("uses").getAsInt();
                    x.mine = e.get("mine").getAsBoolean();
                    x.line = (x.mine ? "Shared by you" : "by " + clean(e.get("by").getAsString(), 16)) + "  ·  " + e.get("on").getAsInt() + " modules"
                            + (uses > 0 ? "  ·  used " + uses + (uses == 1 ? " time" : " times") : "");
                    shared.add(x);
                }
            } catch (RuntimeException e) {
                more = false;
            }
        });
    }

    private static String clean(String s, int max) {
        String t = s.replaceAll("[\\p{C}\u00a7]", "").strip();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static void fetch(Entry x) {
        if (x.asked || x.look != null) {
            return;
        }
        x.asked = true;
        JsonObject o = ask("get");
        o.addProperty("id", x.id);
        board(o, a -> {
            try {
                String json = a != null && a.has("code") ? ConfigManager.unpack(a.get("code").getAsString()) : null;
                if (json != null) {
                    fill(x, JsonParser.parseString(json).getAsJsonObject());
                }
            } catch (RuntimeException e) {
                // A damaged config stays without a picture and cannot be tried.
                x.look = null;
            }
        });
    }

    /** Shows the look of one of your configs to everyone on your relay. */
    static void share(String name) {
        if (Social.state() != Social.State.ONLINE) {
            Aqua.notifications().warn("Not connected", "Connect to a relay first: Friends, Turn on");
            return;
        }
        try {
            JsonObject look = Aqua.config().look(name);
            JsonObject o = ask("put");
            o.addProperty("name", name);
            o.addProperty("by", MinecraftClient.getInstance().getSession().getUsername());
            o.addProperty("on", Look.modulesOn(look));
            o.addProperty("code", ConfigManager.pack(look));
            board(o, a -> {
                if (a != null && a.has("id")) {
                    Aqua.notifications().success("Shared on Discover", name);
                } else {
                    Aqua.notifications().warn("Could not share it", a != null && a.has("busy") ? "That was a lot at once, try again later" : "The relay did not take it");
                }
            });
        } catch (Exception e) {
            Problems.report("Aqua could not share a config", e);
        }
    }

    // ------------------------------------------------------------------ the page

    /** For tests: what is on the page. */
    List<String> names() {
        List<String> l = new ArrayList<>();
        ours().forEach(e -> l.add(e.name));
        shared.forEach(e -> l.add(e.name));
        return l;
    }

    float render(Gui g, float x, float y, float w) {
        float a = g.alpha;
        y = head(g, "Made by Aqua", x, y);
        y = cards(g, "own", ours(), x, y, w) + 10;
        boolean on = Social.state() == Social.State.ONLINE;
        float ty = y;
        y = head(g, "From players", x, y);
        if (!on) {
            asked = false;
            shared.clear();
            Paint.card(g.ctx, x, y, w, 76, 0, 0, a);
            Type.CARD_TITLE.draw(g.ctx, Type.CARD_TITLE.fit("Configs from other players", w - 170), x + 20, y + 16, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.BODY.draw(g.ctx, Type.BODY.fit("Connect to an Aqua relay to see what others share, and to share yours", w - 170), x + 20, y + 42, Colors.withAlpha(Tokens.textSecondary(), a));
            float bw = Controls.buttonWidth("Connect", null);
            if (Controls.button(g, "disc.connect", x + w - bw - 18, y + 21, bw, 34, "Connect", null, Controls.Style.ACCENT)) {
                Social.openSetup();
            }
            return y + 76;
        }
        if (!asked) {
            load(0);
        }
        float bw = Controls.buttonWidth(top ? "Most used" : "Newest", Icon.SLIDERS);
        if (Controls.button(g, "disc.sort", x + w - bw, ty - 7, bw, 30, top ? "Most used" : "Newest", Icon.SLIDERS, Controls.Style.GLASS)) {
            top = !top;
            load(0);
        }
        float sw = Math.min(230, w - bw - 160);
        if (sw > 100) {
            Controls.textBox(g, "disc.search", x + w - bw - 10 - sw, ty - 7, sw, 30, query, "Name or player", 32, Icon.SEARCH, v -> {
                query = v;
                load(0);
            }, null);
        }
        if (shared.isEmpty()) {
            Paint.card(g.ctx, x, y, w, 60, 0, 0, a);
            Type.BODY.drawCentered(g.ctx, Type.BODY.fit(loading ? "Looking…" : query.isEmpty() ? "Nothing here yet. Right-click one of your configs to share it." : "Nothing with that name", w - 30),
                    x + w / 2, y + 30, Colors.withAlpha(Tokens.textSecondary(), a));
            return y + 60;
        }
        y = cards(g, "sh", shared, x, y, w);
        if (more) {
            float mw = Controls.buttonWidth("Show more", null);
            if (Controls.button(g, "disc.more", x + (w - mw) / 2, y, mw, 34, "Show more", null, Controls.Style.GLASS)) {
                load(page + 1);
            }
            y += 34;
        }
        return y;
    }

    private static float head(Gui g, String s, float x, float y) {
        Type.CARD_TITLE.draw(g.ctx, s, x + 2, y, Colors.withAlpha(Tokens.textPrimary(), g.alpha));
        return y + 32;
    }

    private float cards(Gui g, String key, List<Entry> list, float x, float y, float w) {
        int cols = Lens.columns(w);
        float gap = 17, cw = (w - gap * (cols - 1)) / cols, ch = Math.min(210, cw * 0.5f);
        for (int i = 0; i < list.size(); i++) {
            card(g, "disc." + key + "." + i, list.get(i), x + (i % cols) * (cw + gap), y + (i / cols) * (ch + gap), cw, ch);
        }
        return y + (list.size() + cols - 1) / cols * (ch + gap);
    }

    private void card(Gui g, String id, Entry e, float x, float y, float w, float h) {
        g.place(id, x, y, w, h);
        if (!g.visible(x, y, w, h)) {
            return;
        }
        fetch(e);
        DrawContext ctx = g.ctx;
        float a = g.alpha, hov = g.hoverFade(id, g.hover(x, y, w, h)), r = 20, ph = h * 0.64f;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, -2.6f * hov);
        Paint.card(ctx, x, y, w, h, hov, 0, a);
        int ground = Colors.lerp(Tokens.bgPanel(), Tokens.bgBase(), 0.35f);
        if (e.picture != null) {
            dev.aqua.client.social.ui.Picture.cover(ctx, e.picture, 16 / 9f, false, x, y, w, ph + r, r, a);
        } else {
            ConfigCard.draw(ctx, e.card, x, y, w, ph + r, r, a);
        }
        Paint.gradientV(ctx, x, y + ph * 0.42f, w, ph * 0.58f + r, 0, Colors.withAlpha(ground, 0f), Colors.withAlpha(ground, 0.97f * a));
        R2D.roundGradientVCorners(ctx, x, y + ph + r, w, h - ph - r, r, R2D.BOTTOM, Colors.withAlpha(ground, 0.97f * a), Colors.withAlpha(ground, 0.97f * a));
        Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(0xFFFFFFFF, (0.20f + 0.14f * hov) * a), Colors.withAlpha(0xFFFFFFFF, 0.07f * a));
        // The effects it brings, as little icons over the picture.
        if (e.card != null) {
            float ix = x + 14;
            for (Module m : e.card.modules().stream().filter(m -> m.category() != dev.aqua.client.module.Category.HUD).limit(7).toList()) {
                Paint.circle(ctx, ix + 11, y + 25, 11, Colors.withAlpha(0xFF000000, 0.42f * a));
                Paint.icon(ctx, Catalog.icon(m), ix + 5, y + 19, 12, Colors.withAlpha(0xFFFFFFFF, 0.92f * a));
                ix += 26;
            }
        }
        float ty = y + h - 47;
        Type.CARD_TITLE.draw(ctx, Type.CARD_TITLE.fit(e.name, w - 100), x + 16, ty, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.draw(ctx, Type.BODY.fit(e.line, w - 32 - 66 * hov), x + 16, ty + 23, Colors.withAlpha(Tokens.textSecondary(), a));
        boolean go = false, away = false;
        if (hov > 0.01f && e.look != null) {
            g.alpha = a * hov;
            go = Controls.button(g, id + ".try", x + w - 16 - 58, y + h - 44, 58, 30, "Try", null, Controls.Style.ACCENT);
            if (!e.id.isEmpty()) {
                away = Controls.iconButton(g, id + ".away", x + w - 44, y + 14, 28, e.mine ? Icon.TRASH : Icon.BELL,
                        e.mine ? "Take it off Discover" : "Report: rude or broken");
            }
            g.alpha = a;
        }
        ctx.getMatrices().popMatrix();
        if (go) {
            tryIt(e);
        } else if (away) {
            JsonObject o = ask(e.mine ? "drop" : "report");
            o.addProperty("id", e.id);
            boolean mine = e.mine;
            board(o, b -> {
                Aqua.notifications().info(mine ? "Taken off Discover" : "Reported", e.name);
                load(0);
            });
        }
    }

    private void tryIt(Entry e) {
        UiSounds.click(1.05f);
        String base = ConfigManager.sanitizeName(e.name);
        String name = Aqua.config().adopt(e.look, base == null || base.isEmpty() ? "Shared" : base);
        if (!e.id.isEmpty() && !e.mine) {
            JsonObject o = ask("use");
            o.addProperty("id", e.id);
            var core = SocialClient.core();
            if (core != null) {
                core.board(o);
            }
        }
        used.accept(name);
    }
}
