package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.social.Friends;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Profile tab: an Overview with your face in a little orbit, your name and what you have
 * switched on; and Friends, where names can be added, removed, or picked from the players online.
 */
final class ProfilePage implements Page {
    private final MenuScreen menu;
    private boolean friends;

    void showFriends(boolean on) {
        friends = on;
    }

    ProfilePage(MenuScreen menu) {
        this.menu = menu;
    }

    @Override
    public String hint() {
        return friends ? "Friends get a green name in the tab list  ·  Esc for the orbit" : "Esc for the orbit";
    }

    @Override
    public void header(Gui g, float right, float cy) {
        // Segmented Overview | Friends.
        String[] labels = {"Overview", "Friends"};
        float pad = 4;
        float w0 = Type.BUTTON.width(labels[0]) + 32;
        float w1 = Type.BUTTON.width(labels[1]) + 32;
        float h = 38;
        float x = right - w0 - w1 - pad * 2;
        float y = cy - h / 2f;
        Paint.glassButton(g.ctx, x, y, w0 + w1 + pad * 2, h, 0, g.alpha);
        float sel = g.spring("profile.seg", friends ? 1f : 0f, Motion.SNAPPY).target(friends).get();
        float px = x + pad + sel * w0;
        float pw = w0 + (w1 - w0) * sel;
        Paint.accentPill(g.ctx, px, y + pad, pw, h - pad * 2, 0.5f, g.alpha);
        for (int i = 0; i < 2; i++) {
            float lx = x + pad + (i == 0 ? 0 : w0);
            float lw = i == 0 ? w0 : w1;
            boolean on = (i == 1) == friends;
            Type.BUTTON.drawCentered(g.ctx, labels[i], lx + lw / 2f, cy, Colors.withAlpha(on ? 0xFFFFFFFF : Tokens.textSecondary(), g.alpha));
            if (g.click(lx, y, lw, h)) {
                UiSounds.click(1.05f);
                friends = i == 1;
            }
        }
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        return friends ? friends(g, x, y, w) : overview(g, x, y, w);
    }

    // ------------------------------------------------------------------ overview

    private float overview(Gui g, float x, float y, float w) {
        float a = g.alpha;
        MinecraftClient mc = MinecraftClient.getInstance();
        float cw = Math.min(w, 560);
        float cx = x + (w - cw) / 2f;
        float ch = 330;
        Page.panel(g.ctx, cx, y, cw, ch, a);
        Type.LABEL.draw(g.ctx, "Aqua ID", cx + 24, y + 22, Colors.withAlpha(Tokens.textSecondary(), a));
        // Face in an orbit ring.
        float fx = cx + cw / 2f;
        float fy = y + 120;
        float size = 116;
        float t = (System.currentTimeMillis() % 20000L) / 20000f;
        g.ctx.getMatrices().pushMatrix();
        g.ctx.getMatrices().translate(fx, fy);
        g.ctx.getMatrices().rotate((float) Math.toRadians(-8));
        Paint.ringGlow(g.ctx, 0, 0, size * 0.86f, size * 0.30f, 1.4f, 8, 0.3f, Colors.withAlpha(Tokens.gradientStart(), 0.3f * a),
                Colors.withAlpha(Tokens.gradientEnd(), 0.3f * a));
        g.ctx.getMatrices().popMatrix();
        Paint.glow(g.ctx, fx - size / 2f, fy - size / 2f, size, size, size / 2f, 26, Tokens.glow(0.35f * a));
        Avatar.draw(g.ctx, fx, fy, size, a);
        g.ctx.getMatrices().pushMatrix();
        g.ctx.getMatrices().translate(fx, fy);
        g.ctx.getMatrices().rotate((float) Math.toRadians(-8));
        Paint.ring(g.ctx, 0, 0, size * 0.86f, size * 0.30f, 1.4f, 0.55f, Colors.withAlpha(Tokens.gradientStart(), 0.9f * a),
                Colors.withAlpha(Tokens.gradientEnd(), 0.9f * a));
        double th = t * Math.PI * 2;
        Paint.circle(g.ctx, (float) Math.cos(th) * size * 0.86f, (float) Math.sin(th) * size * 0.30f, 3.2f, Colors.withAlpha(0xFFFFFFFF, a));
        g.ctx.getMatrices().popMatrix();
        String name = mc.getSession().getUsername();
        Type.SECTION_TITLE.drawCentered(g.ctx, name, fx, fy + size / 2f + 30, Colors.withAlpha(Tokens.textPrimary(), a));
        String title = titleFor();
        float tw = Type.CHIP.width(title) + 24;
        Paint.fill(g.ctx, fx - tw / 2f, fy + size / 2f + 50, tw, 24, 12, Colors.withAlpha(Tokens.accent(), 0.2f * a));
        Paint.border(g.ctx, fx - tw / 2f, fy + size / 2f + 50, tw, 24, 12, 1f, Colors.withAlpha(Tokens.accent(), 0.5f * a));
        Type.CHIP.drawCentered(g.ctx, title, fx, fy + size / 2f + 62, Colors.withAlpha(Tokens.textPrimary(), a));
        // Three small stats from this computer.
        int on = 0;
        for (Module m : Aqua.modules().all()) {
            if (m.isEnabled()) {
                on++;
            }
        }
        String[][] stats = {{String.valueOf(on), "Modules on"}, {String.valueOf(Friends.all().size()), "Friends"},
                {String.valueOf(Aqua.config().profiles().size()), "Configs"}};
        float sy = y + ch - 40;
        float sw = (cw - 48) / 3f;
        for (int i = 0; i < 3; i++) {
            float sx = cx + 24 + i * sw + sw / 2f;
            Type.CARD_TITLE.drawCentered(g.ctx, stats[i][0], sx, sy - 6, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.HINT.drawCentered(g.ctx, stats[i][1], sx, sy + 12, Colors.withAlpha(Tokens.textMuted(), a));
        }
        Paint.hairline(g.ctx, cx + 24, sy - 28, cw - 48, a);
        float by = y + ch + 16;
        float bw = Controls.buttonWidth("Edit your look", Icon.HANGER);
        if (Controls.button(g, "profile.look", x + w / 2f - bw / 2f, by, bw, 36, "Edit your look", Icon.HANGER, Controls.Style.GLASS)) {
            menu.openTab(Tab.COSMETICS);
        }
        return by + 36 - y;
    }

    private static String titleFor() {
        int cosmetics = 0;
        for (Module m : Aqua.modules().all()) {
            if (m.isEnabled() && m.category() == dev.aqua.client.module.Category.COSMETICS) {
                cosmetics++;
            }
        }
        return cosmetics >= 4 ? "The Stargazer" : cosmetics >= 1 ? "The Dreamer" : "The Explorer";
    }

    // ------------------------------------------------------------------ friends

    private float friends(Gui g, float x, float y, float w) {
        float a = g.alpha;
        float y0 = y;
        float cw = Math.min(w, 620);
        float cx = x + (w - cw) / 2f;
        Page.panel(g.ctx, cx, y, cw, 112, a);
        Type.CARD_TITLE.draw(g.ctx, "Add a friend", cx + 20, y + 18, Colors.withAlpha(Tokens.textPrimary(), a));
        float bw = Controls.buttonWidth("Add", Icon.PLUS);
        boolean[] go = {false};
        Controls.textBox(g, "friends.add", cx + 20, y + 44, cw - 40 - bw - 10, 36, "", "Minecraft name", 16, Icon.USER, null, v -> go[0] = true);
        if (Controls.button(g, "friends.add.btn", cx + cw - 20 - bw, y + 44, bw, 36, "Add", Icon.PLUS, Controls.Style.ACCENT)) {
            go[0] = true;
        }
        if (go[0]) {
            String s = g.text("friends.add").strip();
            if (Friends.add(s)) {
                g.setText("friends.add", "");
                Aqua.notifications().success("Friends", "Added " + s);
            } else if (!s.isBlank()) {
                Aqua.notifications().warn("Friends", Friends.isFriend(s) ? s + " is already a friend" : "That is not a Minecraft name");
            }
        }
        Type.HINT.draw(g.ctx, "Friends stay on this computer and get a green name in the tab list", cx + 20, y + 88,
                Colors.withAlpha(Tokens.textMuted(), a));
        y += 128;
        List<String> online = online();
        List<String> list = Friends.all();
        Paint.sectionLabel(g.ctx, "Your friends · " + list.size(), cx, y + 8, a);
        y += 24;
        if (list.isEmpty()) {
            Type.CARD_DESC.draw(g.ctx, "No friends yet. Add a name above, or pick someone online below.", cx, y, Colors.withAlpha(Tokens.textMuted(), a));
            y += 26;
        }
        String removed = null;
        for (String name : list) {
            boolean isOnline = online.contains(name.toLowerCase(Locale.ROOT));
            float rh = 52;
            boolean over = g.hover(cx, y, cw, rh);
            float hov = g.hoverFade("friends.row." + name, over);
            Paint.fill(g.ctx, cx, y, cw, rh, 14, Colors.withAlpha(0xFFFFFFFF, (0.04f + 0.03f * hov) * a));
            Paint.border(g.ctx, cx, y, cw, rh, 14, 1f, Colors.withAlpha(0xFFFFFFFF, 0.06f * a));
            Paint.circle(g.ctx, cx + 30, y + rh / 2f, 16, Colors.withAlpha(Colors.lerp(Tokens.bgPanel(), Tokens.accent(), 0.25f), a));
            Type.CARD_TITLE.drawCentered(g.ctx, name.substring(0, 1).toUpperCase(Locale.ROOT), cx + 30, y + rh / 2f, Colors.withAlpha(0xFFFFFFFF, a));
            Paint.dot(g.ctx, cx + 42, y + rh / 2f + 11, 3.5f, isOnline ? Friends.COLOR : Tokens.textMuted(), a);
            Type.BODY_MEDIUM.draw(g.ctx, name, cx + 58, y + 10, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.CARD_DESC.draw(g.ctx, isOnline ? "Online here" : "Not here right now", cx + 58, y + 28,
                    Colors.withAlpha(isOnline ? Friends.COLOR : Tokens.textMuted(), a));
            if (Controls.iconButton(g, "friends.rm." + name, cx + cw - 12 - 30, y + rh / 2f - 15, 30, Icon.TRASH, "Remove")) {
                removed = name;
            }
            y += rh + 8;
        }
        if (removed != null) {
            Friends.remove(removed);
        }
        // Players here who are not friends yet.
        List<String> others = new ArrayList<>();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() != null) {
            for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
                String n = e.getProfile().name();
                if (mc.player != null && n.equals(mc.player.getGameProfile().name())) {
                    continue;
                }
                if (!Friends.isFriend(n)) {
                    others.add(n);
                }
            }
        }
        if (!others.isEmpty()) {
            y += 14;
            Paint.sectionLabel(g.ctx, "Online now · click to add", cx, y + 8, a);
            y += 26;
            float px = cx;
            for (String n : others) {
                float pw = Controls.buttonWidth(n, Icon.PLUS) - 10;
                if (px + pw > cx + cw) {
                    px = cx;
                    y += 42;
                }
                if (Controls.button(g, "friends.q." + n, px, y, pw, 34, n, Icon.PLUS, Controls.Style.GLASS)) {
                    Friends.add(n);
                }
                px += pw + 8;
            }
            y += 42;
        }
        return y - y0;
    }

    private static List<String> online() {
        List<String> l = new ArrayList<>();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() != null) {
            for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
                l.add(e.getProfile().name().toLowerCase(Locale.ROOT));
            }
        }
        return l;
    }
}
