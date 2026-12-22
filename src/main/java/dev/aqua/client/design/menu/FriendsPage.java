package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.social.Friends;
import dev.aqua.client.social.Social;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Two kinds of friends. People on Aqua: your number, requests, who is online and where, with Join,
 * Message and Call. And green names: Minecraft names kept on this computer, coloured in the tab list.
 */
final class FriendsPage implements Page {
    private final Groups groups = new Groups();
    private boolean local;
    private boolean picked;
    /** Id of the friend whose Join (or Remove) waits for a yes. */
    @Nullable private String asking;
    private boolean askRemove;
    @Nullable private String open;

    FriendsPage(MenuScreen menu) {}

    @Override
    public String title() {
        return "Friends";
    }

    @Override
    public boolean back() {
        if (asking != null || open != null) {
            asking = null;
            open = null;
            return true;
        }
        return false;
    }

    @Override
    public float toolbar(Gui g, float right, float cy) {
        if (!picked && Social.state() == Social.State.OFF && Social.friends().isEmpty() && !Friends.all().isEmpty()) {
            // Nobody on the network yet but green names in use: start where the names are.
            local = true;
        }
        picked = true;
        String[] labels = {"Aqua", "Green names"};
        float w = Skin.segmentedWidth(labels);
        local = Skin.segmented(g, "friends.seg", right - w, cy, w, labels, local ? 1 : 0) == 1;
        return right - w;
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        float cw = Math.min(w, 720);
        x += (w - cw) / 2f;
        return local ? names(g, x, y, cw) : network(g, x, y, cw);
    }

    // ------------------------------------------------------------------ the Aqua network

    private float network(Gui g, float x, float y, float w) {
        DrawContext ctx = g.ctx;
        float a = g.alpha;
        Social.State st = Social.state();
        boolean on = st != Social.State.OFF;
        // You: name, number, and the network's switch.
        float h = 92;
        Skin.card(ctx, x, y, w, h, 18, 0, on ? 0.8f : 0, Tab.FRIENDS.top, a);
        Avatar.draw(ctx, x + 46, y + h / 2f, 56, a);
        int dot = switch (st) {
            case ONLINE -> Friends.COLOR;
            case CONNECTING -> 0xFFFFB547;
            case ERROR -> Tokens.DANGER;
            case OFF -> Tokens.textMuted();
        };
        Paint.circle(ctx, x + 66, y + h / 2f + 20, 7, Colors.withAlpha(Tokens.bgPanel(), a));
        Paint.circle(ctx, x + 66, y + h / 2f + 20, 5, Colors.withAlpha(dot, a));
        float tx = x + 88;
        float room = w - 88 - Tokens.TOGGLE_W - 40;
        String number = Social.myNumber();
        Type.SECTION_TITLE.draw(ctx, Type.SECTION_TITLE.fit(MinecraftClient.getInstance().getSession().getUsername(), room), tx, y + 14,
                Colors.withAlpha(Tokens.textPrimary(), a));
        if (number.isEmpty()) {
            List<String> lines = Rows.wrap(Type.BODY, on ? Social.stateText() : "Turn on the Aqua network to add friends, see where they play and join them", room);
            float ly = y + 42;
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                Type.BODY.draw(ctx, lines.get(i), tx, ly, Colors.withAlpha(Tokens.textSecondary(), a));
                ly += 16;
            }
        } else {
            float nw = Type.ROW.width(number) + 46;
            float hov = g.hoverFade("friends.number", g.hover(tx, y + 44, nw, 30));
            g.place("friends.number", tx, y + 44, nw, 30);
            Paint.fill(ctx, tx, y + 44, nw, 30, 10, Colors.withAlpha(0xFFFFFFFF, (0.09f + 0.06f * hov) * a));
            Type.ROW.drawMid(ctx, number, tx + 12, y + 59, Colors.withAlpha(Tokens.textPrimary(), a));
            Paint.icon(ctx, Icon.COPY, tx + nw - 24, y + 52, 13, Colors.withAlpha(Tokens.textSecondary(), a));
            if (g.click(tx, y + 44, nw, 30)) {
                UiSounds.click(1.1f);
                MinecraftClient.getInstance().keyboard.setClipboard(number);
                Aqua.notifications().success("Your Aqua number is copied", "Give it to a friend so they can add you");
            }
            if (g.hover(tx, y + 44, nw, 30)) {
                g.tooltip("Your Aqua number · click to copy");
            }
            if (st != Social.State.ONLINE && room - nw > 60) {
                Type.BODY.drawMid(ctx, Type.BODY.fit(Social.stateText(), room - nw - 12), tx + nw + 12, y + 59, Colors.withAlpha(Tokens.textSecondary(), a));
            }
        }
        boolean want = Controls.toggle(g, "friends.net", x + w - 18 - Tokens.TOGGLE_W, y + 20, on);
        if (want != on) {
            Social.setOnline(want);
        }
        y += h + Groups.GAP;
        if (!on) {
            return about(g, x, y, w);
        }
        y = groups.draw(g, "add", "Add a friend", x, y, w, 14, (gg, px, py, pw) -> adder(gg, "social.add", px, py, pw, "Aqua number, or a name from the tab list", 40, v -> {
            String err = Social.add(v);
            if (err == null) {
                Aqua.notifications().success("Request sent", v);
            } else {
                Aqua.notifications().warn("Friends", err);
            }
            return err == null;
        })) + Groups.GAP;
        List<Social.Request> req = Social.requests();
        if (!req.isEmpty()) {
            y = groups.draw(g, "requests", "Requests · " + req.size(), x, y, w, 4, (gg, px, py, pw) -> {
                for (Social.Request r : req) {
                    face(gg, r.name(), px, py, false, false);
                    float bw = Controls.buttonWidth("Accept", null);
                    float dw = Controls.buttonWidth("Decline", null);
                    name(gg, r.name(), r.verified(), "Wants to be your friend", px + 52, py, pw - 60 - bw - dw);
                    if (Controls.button(gg, "req.no." + r.id(), px + pw - dw, py + 13, dw, 32, "Decline", null, Controls.Style.GLASS)) {
                        Social.decline(r.id());
                    }
                    if (Controls.button(gg, "req.yes." + r.id(), px + pw - dw - 8 - bw, py + 13, bw, 32, "Accept", null, Controls.Style.ACCENT)) {
                        Social.accept(r.id());
                    }
                    py += 58;
                }
                return py;
            }) + Groups.GAP;
        }
        List<Social.Friend> list = new ArrayList<>(Social.friends());
        list.sort((p, q) -> p.online() != q.online() ? (p.online() ? -1 : 1) : p.name().compareToIgnoreCase(q.name()));
        int here = 0;
        for (Social.Friend f : list) {
            here += f.online() ? 1 : 0;
        }
        String title = list.isEmpty() ? "Your friends" : "Your friends · " + here + " of " + list.size() + " online";
        return groups.draw(g, "list", title, x, y, w, 4, (gg, px, py, pw) -> {
            if (list.isEmpty()) {
                Type.BODY.drawMid(gg.ctx, Type.BODY.fit("Nobody yet. Share your number, or type a friend's above.", pw), px, py + 26, Colors.withAlpha(Tokens.textSecondary(), gg.alpha));
                return py + 52;
            }
            for (Social.Friend f : list) {
                py = friend(gg, f, px, py, pw);
            }
            return py;
        });
    }

    private float friend(Gui g, Social.Friend f, float x, float y, float w) {
        float a = g.alpha;
        boolean expanded = f.id().equals(open);
        boolean ask = f.id().equals(asking);
        face(g, f.name(), x, y, true, f.online());
        String line = f.online() ? (f.server() != null ? "Playing on " + f.server() : f.status().isBlank() ? "Online" : f.status())
                : f.status().isBlank() ? "Offline" : f.status();
        float right = x + w;
        // Quick actions, as on a contact card.
        right -= 30;
        if (Controls.iconButton(g, "fr.more." + f.id(), right, y + 14, 30, expanded ? Icon.CLOSE : Icon.LIST, expanded ? "Less" : "More")) {
            open = expanded ? null : f.id();
            asking = null;
        }
        right -= 36;
        if (Controls.iconButton(g, "fr.msg." + f.id(), right, y + 14, 30, Icon.CHAT, "Message " + f.name())) {
            Social.message(f);
        }
        if (f.online()) {
            right -= 36;
            if (Controls.iconButton(g, "fr.call." + f.id(), right, y + 14, 30, Icon.CALL, "Call " + f.name())) {
                Social.call(f, false);
            }
        }
        if (f.canJoin() && f.online()) {
            float jw = Controls.buttonWidth("Join", null);
            right -= jw + 8;
            if (Controls.button(g, "fr.join." + f.id(), right, y + 13, jw, 32, "Join", null, Controls.Style.ACCENT)) {
                asking = f.id();
                askRemove = false;
                open = f.id();
            }
        }
        name(g, f.name(), f.verified(), line, x + 52, y, right - x - 60);
        y += 58;
        if (expanded) {
            Paint.fill(g.ctx, x, y - 2, w, 48, 11, Colors.withAlpha(0xFF000000, 0.16f * a));
            float bx = x + w - 8;
            if (ask) {
                String yes = askRemove ? "Remove" : "Join now";
                float yw = Controls.buttonWidth(yes, null);
                float nw = Controls.buttonWidth("Cancel", null);
                if (Controls.button(g, "fr.yes." + f.id(), bx - yw, y + 6, yw, 32, yes, null, askRemove ? Controls.Style.DANGER : Controls.Style.ACCENT)) {
                    if (askRemove) {
                        Social.remove(f.id());
                    } else {
                        Social.join(f);
                    }
                    asking = null;
                    open = null;
                }
                if (Controls.button(g, "fr.no." + f.id(), bx - yw - 8 - nw, y + 6, nw, 32, "Cancel", null, Controls.Style.GLASS)) {
                    asking = null;
                    open = null;
                }
                String q = askRemove ? "Remove " + f.name() + "?" : "Leave this world and join " + (f.server() != null ? f.server() : f.name()) + "?";
                Type.BODY_MEDIUM.drawMid(g.ctx, Type.BODY_MEDIUM.fit(q, w - yw - nw - 40), x + 14, y + 22, Colors.withAlpha(Tokens.textPrimary(), a));
            } else {
                float rw = Controls.buttonWidth("Remove", Icon.TRASH);
                float vw = Controls.buttonWidth("Video call", Icon.CAMERA);
                if (Controls.button(g, "fr.rm." + f.id(), bx - rw, y + 6, rw, 32, "Remove", Icon.TRASH, Controls.Style.GLASS)) {
                    asking = f.id();
                    askRemove = true;
                }
                if (f.online() && Controls.button(g, "fr.video." + f.id(), bx - rw - 8 - vw, y + 6, vw, 32, "Video call", Icon.CAMERA, Controls.Style.GLASS)) {
                    Social.call(f, true);
                }
                Type.BODY.drawMid(g.ctx, Type.BODY.fit("Aqua number " + f.id(), w - rw - (f.online() ? vw : 0) - 40), x + 14, y + 22, Colors.withAlpha(Tokens.textSecondary(), a));
            }
            y += 52;
        }
        Paint.hairline(g.ctx, x + 52, y, w - 52, a);
        return y;
    }

    private float about(Gui g, float x, float y, float w) {
        String[][] lines = {{"See who is online", "And which server they play on, if they share it"}, {"Join in one click", "Aqua asks first, then connects you to their server"},
                {"Message and call", "From here or from the phone"}};
        Icon[] icons = {Icon.GLOBE, Icon.SERVER, Icon.CHAT};
        return groups.draw(g, "about", "What it gives you", x, y, w, 6, (gg, px, py, pw) -> {
            for (int i = 0; i < lines.length; i++) {
                Skin.tile(gg.ctx, icons[i], px, py + 9, 34, Tab.FRIENDS.top, Tab.FRIENDS.bottom, gg.alpha);
                Type.ROW.draw(gg.ctx, Type.ROW.fit(lines[i][0], pw - 50), px + 48, py + 8, Colors.withAlpha(Tokens.textPrimary(), gg.alpha));
                Type.BODY.draw(gg.ctx, Type.BODY.fit(lines[i][1], pw - 50), px + 48, py + 28, Colors.withAlpha(Tokens.textSecondary(), gg.alpha));
                py += 52;
            }
            return py;
        });
    }

    // ------------------------------------------------------------------ green names

    private float names(Gui g, float x, float y, float w) {
        y = groups.draw(g, "nadd", "Add a name", x, y, w, 14, (gg, px, py, pw) -> {
            float b = adder(gg, "friends.add", px, py, pw, "Minecraft name", 16, v -> {
                boolean ok = Friends.add(v);
                if (ok) {
                    Aqua.notifications().success("Friends", "Added " + v);
                } else {
                    Aqua.notifications().warn("Friends", Friends.isFriend(v) ? v + " is already a friend" : "That is not a Minecraft name");
                }
                return ok;
            });
            Type.BODY.draw(gg.ctx, Type.BODY.fit("Kept on this computer. They get a green name in the tab list and above their head.", pw), px, b + 10,
                    Colors.withAlpha(Tokens.textSecondary(), gg.alpha));
            return b + 26;
        }) + Groups.GAP;
        List<String> online = online();
        List<String> others = new ArrayList<>();
        MinecraftClient mc = MinecraftClient.getInstance();
        for (String n : online) {
            if (!Friends.isFriend(n) && (mc.player == null || !n.equals(mc.player.getGameProfile().name()))) {
                others.add(n);
            }
        }
        List<String> list = Friends.all();
        String[] removed = {null};
        y = groups.draw(g, "names", list.isEmpty() ? "Your names" : "Your names · " + list.size(), x, y, w, 4, (gg, px, py, pw) -> {
            if (list.isEmpty()) {
                Type.BODY.drawMid(gg.ctx, Type.BODY.fit("Nobody yet. Add a name above to start.", pw), px, py + 26, Colors.withAlpha(Tokens.textSecondary(), gg.alpha));
                return py + 52;
            }
            for (String n : list) {
                boolean here = online.stream().anyMatch(n::equalsIgnoreCase);
                face(gg, n, px, py, true, here);
                name(gg, n, false, here ? "On this server" : "Not on this server", px + 52, py, pw - 100);
                if (Controls.iconButton(gg, "friends.rm." + n, px + pw - 30, py + 14, 30, Icon.TRASH, "Remove " + n)) {
                    removed[0] = n;
                }
                py += 58;
                Paint.hairline(gg.ctx, px + 52, py, pw - 52, gg.alpha);
            }
            return py;
        });
        if (removed[0] != null) {
            Friends.remove(removed[0]);
        }
        if (!others.isEmpty()) {
            y = groups.draw(g, "here", "On this server · click to add", x, y + Groups.GAP, w, 14, (gg, px, py, pw) -> {
                float cx = px;
                for (int i = 0; i < Math.min(60, others.size()); i++) {
                    String n = others.get(i);
                    float bw = Controls.buttonWidth(n, Icon.PLUS) - 10;
                    if (cx + bw > px + pw) {
                        cx = px;
                        py += 42;
                    }
                    if (Controls.button(gg, "friends.q." + n, cx, py, bw, 34, n, Icon.PLUS, Controls.Style.GLASS)) {
                        Friends.add(n);
                    }
                    cx += bw + 8;
                }
                return py + 34;
            });
        }
        return y;
    }

    // ------------------------------------------------------------------ parts

    private interface Adder {
        boolean add(String text);
    }

    private static float adder(Gui g, String id, float x, float y, float w, String hint, int max, Adder adder) {
        float bw = Controls.buttonWidth("Add", Icon.PLUS);
        boolean[] go = {false};
        Controls.textBox(g, id, x, y, w - bw - 10, 36, g.text(id), hint, max, Icon.USER, null, v -> go[0] = true);
        if (Controls.button(g, id + ".btn", x + w - bw, y, bw, 36, "Add", Icon.PLUS, Controls.Style.ACCENT)) {
            go[0] = true;
        }
        if (go[0]) {
            String s = g.text(id).strip();
            if (!s.isEmpty() && adder.add(s)) {
                g.setText(id, "");
            }
        }
        return y + 36;
    }

    /** A round tile with the name's first letter in a colour of its own, and an online dot. */
    private static void face(Gui g, String name, float x, float y, boolean dot, boolean online) {
        float a = g.alpha;
        int c = Colors.hsv(((name.toLowerCase(Locale.ROOT).hashCode() >>> 5) & 0xFF) / 255f, 0.42f, 0.86f, 255);
        Paint.gradientV(g.ctx, x, y + 10, 38, 38, 19, Colors.withAlpha(c, a), Colors.withAlpha(Colors.lerp(c, 0xFF000000, 0.32f), a));
        Paint.borderV(g.ctx, x, y + 10, 38, 38, 19, 1f, Colors.withAlpha(0xFFFFFFFF, 0.4f * a), Colors.withAlpha(0xFFFFFFFF, 0.06f * a));
        Type.CARD_TITLE.drawCentered(g.ctx, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT), x + 19, y + 29, Colors.withAlpha(0xFFFFFFFF, a));
        if (dot) {
            Paint.circle(g.ctx, x + 33, y + 43, 6, Colors.withAlpha(Tokens.bgPanel(), a));
            Paint.circle(g.ctx, x + 33, y + 43, 4.2f, Colors.withAlpha(online ? Friends.COLOR : Tokens.textMuted(), a));
        }
    }

    private static void name(Gui g, String name, boolean verified, String line, float x, float y, float w) {
        float a = g.alpha;
        Type.ROW.draw(g.ctx, Type.ROW.fit(name, w - 20), x, y + 11, Colors.withAlpha(Tokens.textPrimary(), a));
        if (verified) {
            float nx = x + Type.ROW.width(Type.ROW.fit(name, w - 20)) + 7;
            Paint.circle(g.ctx, nx + 6, y + 19, 6.5f, Colors.withAlpha(Tokens.accent(), a));
            Paint.icon(g.ctx, Icon.CHECK, nx + 2, y + 15, 8, Colors.withAlpha(Tokens.onAccent(), a));
            if (g.hover(nx, y + 12, 14, 14)) {
                g.tooltip("Minecraft confirmed this account");
            }
        }
        Type.BODY.draw(g.ctx, Type.BODY.fit(line, w), x, y + 31, Colors.withAlpha(Tokens.textSecondary(), a));
    }

    private static List<String> online() {
        List<String> l = new ArrayList<>();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() != null) {
            for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
                l.add(e.getProfile().name());
            }
        }
        return l;
    }
}
