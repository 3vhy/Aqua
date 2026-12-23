package dev.aqua.client.social.ui;

import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.social.Social;
import dev.aqua.client.social.SocialClient;
import dev.aqua.client.social.core.AquaNumber;
import dev.aqua.client.social.core.Calls;
import dev.aqua.client.social.core.Friend;
import dev.aqua.client.social.core.SocialCore;

import java.util.List;

/** The Phone app: recent calls, contacts and a keypad. */
public final class CallsApp extends SocialApp {
    private enum Tab {
        RECENTS("Recents", Icon.CLOCK), CONTACTS("Contacts", Icon.USER), KEYPAD("Keypad", Icon.KEYPAD);
        final String label;
        final Icon icon;

        Tab(String label, Icon icon) {
            this.label = label;
            this.icon = icon;
        }
    }

    private final CallView call = new CallView();
    private Tab tab = Tab.RECENTS;
    private String digits = "";

    public CallsApp() {
        super("phone", "Phone", Icon.HANDSET, 0xFF6BE37F, 0xFF17B33C);
    }

    @Override
    public int badge() {
        return SocialClient.snapshot().missed();
    }

    @Override
    protected boolean covered() {
        return call.shown();
    }

    @Override
    protected void drawOver(Kit k) {
        call.draw(k, top, bottom);
    }

    @Override
    public boolean lightBackground() {
        return !covered() && super.lightBackground();
    }

    @Override
    public boolean wide() {
        return false;
    }

    @Override
    protected int tint() {
        return 0x2A1FA34A;
    }

    @Override
    protected void drawMain(Kit k) {
        float y = title(k, tab.label);
        float bar = 58 + bottom;
        SocialCore core = SocialClient.core();
        Friend.Snapshot s = SocialClient.snapshot();
        boolean narrowList = tab != Tab.KEYPAD;
        if (narrowList) {
            if (tab == Tab.RECENTS && !s.recents().isEmpty()) {
                boolean down = k.tap("clear", k.w - 76, top + 8, 66, 36, () -> k.ask("Clear recent calls?", "", "Clear", true, core::clearRecents));
                k.right("Clear", k.w - 20, top + 26, 16, Kit.R, Colors.fade(k.accent, down ? 0.4f : 1));
            }
            Kit.Scroll sc = k.beginScroll("calls" + tab, 0, y, k.w, k.h - y - bar);
            y = 6;
            if (s.state() != Friend.State.ONLINE) {
                y = connection(k, y, Social::openSetup);
            }
            y = tab == Tab.RECENTS ? recents(k, s, y) : contacts(k, s, y);
            k.endScroll(sc, y + 14);
            if (tab == Tab.RECENTS && core != null) {
                core.seenMissedCalls();
            }
        } else {
            keypad(k, s, y, k.h - bar);
        }
        R2D.rect(k.ctx, 0, k.h - bar, k.w, bar, k.dark ? 0xFF10131A : 0xFFF9F9FB);
        k.line(0, k.h - bar, k.w);
        float tw = Math.min(130, k.w / 3), x0 = k.w / 2 - tw * 1.5f;
        for (Tab t : Tab.values()) {
            float cx = x0 + tw * (t.ordinal() + 0.5f), a = k.to("tab" + t, tab == t);
            k.tap("tab:" + t.name(), cx - tw / 2, k.h - bar, tw, 58, () -> {
                dev.aqua.client.gui.UiSounds.click(1.3f);
                tab = t;
            });
            int c = Colors.lerp(k.text3, k.accent, a);
            k.icon(t.icon, cx, k.h - bar + 22, 22, c);
            k.center(t.label, cx, k.h - bar + 45, tw, 11.5f, Kit.M, c);
            if (t == Tab.RECENTS && s.missed() > 0) {
                R2D.circle(k.ctx, cx + 14, k.h - bar + 14, 4.5f, Kit.RED);
            }
        }
    }

    private float recents(Kit k, Friend.Snapshot s, float y) {
        List<Friend.Recent> l = s.recents();
        if (l.isEmpty()) {
            return nothing(k, y, Icon.CLOCK, "No calls yet", "Calls you make and get are listed here, on this computer only.");
        }
        float x = 16, w = k.w - 32;
        k.group(x, y, w, l.size() * 62);
        for (int i = 0; i < l.size(); i++) {
            Friend.Recent r = l.get(i);
            Friend f = s.friend(r.number());
            float yy = y;
            if (f != null) {
                boolean down = k.tap("recent" + i, x, y, w, 62, () -> Social.startCall(r.number(), r.video()));
                k.glowRow("recent" + i, down, x, yy, w, 62);
            }
            Faces.draw(k.ctx, f == null ? null : f.uuid(), x + 32, y + 31, 18, 1);
            k.fit(r.name(), x + 62, y + 22, w - 150, 16.5f, Kit.S, r.missed() ? Kit.RED : k.text);
            k.icon(r.video() ? Icon.VIDEO_CAM : Icon.HANDSET, x + 68, y + 42, 12, k.text3);
            k.fit(r.missed() ? "Missed" : (r.outgoing() ? "Outgoing" : "Incoming") + (r.seconds() > 0 ? ", " + Calls.length(r.seconds()) : ""),
                    x + 80, y + 42, w - 160, 13, Kit.R, k.text2);
            k.right(FriendsApp.ago(r.time()), x + w - 14, y + 31, 13, Kit.R, k.text2);
            y += 62;
            if (i + 1 < l.size()) {
                k.line(x + 62, y - 0.6f, w - 62);
            }
        }
        return y;
    }

    private float contacts(Kit k, Friend.Snapshot s, float y) {
        if (s.friends().isEmpty()) {
            y = nothing(k, y, Icon.PERSON_ADD, "No contacts yet", "Your Aqua friends are your contacts.");
            k.button("addfriend", "Open Friends", k.w / 2 - 80, y + 12, 160, 44, k.accent, 0xFFFFFFFF, true, () -> SocialClient.open("friends"));
            return y + 60;
        }
        float x = 16, w = k.w - 32;
        List<Friend> l = s.friends();
        k.group(x, y, w, l.size() * 64);
        for (int i = 0; i < l.size(); i++) {
            Friend f = l.get(i);
            face(k, f, x + 33, y + 32, 20);
            boolean down = k.tap("contact" + f.number(), x, y, w - 104, 64, () -> {
                if (PhoneApps.byId("friends") instanceof FriendsApp a) {
                    a.showFriend(f.number());
                    SocialClient.opener.accept(a);
                }
            });
            k.glowRow("contact" + f.number(), down, x, y, w - 104, 64);
            name(k, f, x + 66, y + 22, w - 174, 16.5f, Kit.S);
            k.fit(FriendsApp.where(f), x + 66, y + 43, w - 174, 13, Kit.R, k.text2);
            k.round("cvideo" + f.number(), Icon.VIDEO_CAM, "", x + w - 74, y + 32, 17, k.fill, Kit.GREEN, () -> Social.startCall(f.number(), true));
            k.round("cvoice" + f.number(), Icon.HANDSET, "", x + w - 30, y + 32, 17, k.fill, Kit.GREEN, () -> Social.startCall(f.number(), false));
            y += 64;
            if (i + 1 < l.size()) {
                k.line(x + 66, y - 0.6f, w - 66);
            }
        }
        return y;
    }

    static float nothing(Kit k, float y, Icon i, String title, String text) {
        k.icon(i, k.w / 2, y + 74, 40, k.text3);
        k.center(title, k.w / 2, y + 116, k.w - 40, 18, Kit.S, k.text);
        return y + 132 + k.paragraph(text, 50, y + 131, k.w - 100, 14.5f, Kit.R, k.text2, true);
    }

    private void keypad(Kit k, Friend.Snapshot s, float y0, float y1) {
        float cx = k.w / 2, space = y1 - y0;
        float r = Math.min(37, (space - 110) / 11.5f), step = r * 2 + Math.min(20, r * 0.55f);
        float y = y0 + Math.max(24, (space - 80 - step * 5) / 2);
        String shown = digits.isEmpty() ? "" : AquaNumber.partial(digits);
        k.center(shown.isEmpty() ? "Aqua number" : shown, cx, y, k.w - 40, 27, Kit.M, shown.isEmpty() ? k.text3 : k.text);
        long n = AquaNumber.parse(digits);
        Friend f = n == 0 ? null : s.friend(n);
        k.center(digits.length() < 15 ? digits.isEmpty() ? "" : 15 - digits.length() + " digits to go" : n == 0 ? "This number does not exist"
                : f != null ? f.name() : "Not a friend yet: send a request first", cx, y + 28, k.w - 40, 14, Kit.M, digits.length() == 15 && n == 0 ? Kit.RED : k.text2);
        y += 28 + 26 + r;
        String keys = "123456789 0<";
        for (int i = 0; i < 12; i++) {
            char c = keys.charAt(i);
            float kx = cx + (i % 3 - 1) * (step + 8), ky = y + i / 3 * step;
            if (c == ' ') {
                continue;
            }
            String id = "key" + (c == '<' ? "back" : String.valueOf(c));
            boolean down = k.tap(id, kx - r, ky - r, r * 2, r * 2, () -> press(c));
            float a = k.to("k" + c, down);
            if (c == '<') {
                if (!digits.isEmpty()) {
                    k.icon(Icon.CHEVRON_LEFT, kx, ky, r * 0.8f, Colors.lerp(k.text2, k.text, a));
                }
                continue;
            }
            R2D.circle(k.ctx, kx, ky, r * (1 - 0.04f * a), Colors.lerp(k.fill, k.text3, a * 0.6f + 0.15f * k.to("kh" + c, k.over(kx - r, ky - r, r * 2, r * 2))));
            k.center(String.valueOf(c), kx, ky, r * 2, r * 0.86f, Kit.M, k.text);
        }
        float by = y + 4 * step;
        if (f != null || n == 0) {
            boolean ok = f != null;
            k.round("dial", Icon.HANDSET, "", cx, by, r, ok ? Kit.GREEN : Colors.withAlpha(Kit.GREEN, 0.35f), 0xFFFFFFFF, () -> {
                if (ok) {
                    Social.startCall(n, false);
                }
            });
        } else {
            k.button("request", "Send friend request", cx - 100, by - 22, 200, 44, k.accent, 0xFFFFFFFF, true, () -> {
                String error = Social.add(digits);
                k.toast(error == null ? "Request sent" : error);
                if (error == null) {
                    digits = "";
                }
            });
        }
    }

    private void press(char c) {
        if (c == '<') {
            digits = digits.isEmpty() ? "" : digits.substring(0, digits.length() - 1);
        } else if (digits.length() < 15) {
            digits += c;
        }
        dev.aqua.client.gui.UiSounds.click(c == '<' ? 1f : 1.2f + (c - '0') * 0.05f);
    }

    @Override
    public boolean character(net.minecraft.client.input.CharInput input) {
        if (!covered() && tab == Tab.KEYPAD && input.isValidChar() && input.asString().matches("[0-9]")) {
            press(input.asString().charAt(0));
            return true;
        }
        return super.character(input);
    }

    @Override
    public boolean key(net.minecraft.client.input.KeyInput input) {
        if (!covered() && tab == Tab.KEYPAD) {
            if (input.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE) {
                press('<');
                return true;
            }
            if (input.isPaste()) {
                String d = net.minecraft.client.MinecraftClient.getInstance().keyboard.getClipboard().replaceAll("[^0-9]", "");
                digits = d.substring(0, Math.min(15, d.length()));
                return true;
            }
        }
        return super.key(input);
    }
}
