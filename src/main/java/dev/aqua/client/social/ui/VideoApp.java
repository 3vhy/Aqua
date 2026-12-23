package dev.aqua.client.social.ui;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.social.Social;
import dev.aqua.client.social.SocialClient;
import dev.aqua.client.social.core.Friend;

import java.util.List;

/** The Video app: big faces to call with a picture. */
public final class VideoApp extends SocialApp {
    private final CallView call = new CallView();

    public VideoApp() {
        super("facetime", "Video", Icon.VIDEO_CAM, 0xFF5FE3B0, 0xFF0F9E7A);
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
        return 0x3012A57E;
    }

    @Override
    protected void drawMain(Kit k) {
        float y = title(k, "Video");
        Friend.Snapshot s = SocialClient.snapshot();
        Kit.Scroll sc = k.beginScroll("video", 0, y, k.w, k.h - y);
        y = 6;
        if (s.state() != Friend.State.ONLINE) {
            y = connection(k, y, Social::openSetup);
        }
        float x = 16, w = k.w - 32;
        y += k.paragraph("Show your avatar or your game. Nothing is shown until you choose it in the call.", x + 4, y, w - 8, 14.5f, Kit.R, k.text2, false) + 16;
        List<Friend> l = s.friends();
        if (l.isEmpty()) {
            y = CallsApp.nothing(k, y, Icon.PERSON_ADD, "Nobody to call yet", "Add a friend with their Aqua number.");
            k.button("addfriend", "Open Friends", k.w / 2 - 80, y + 12, 160, 44, k.accent, 0xFFFFFFFF, true, () -> SocialClient.open("friends"));
            y += 60;
        }
        int cols = Math.max(2, (int) (w / 210));
        float gap = 12, cw = (w - gap * (cols - 1)) / cols, ch = 178;
        for (int i = 0; i < l.size(); i++) {
            Friend f = l.get(i);
            float cx = x + i % cols * (cw + gap), cy = y + i / cols * (ch + gap);
            boolean down = k.tap("video" + f.number(), cx, cy, cw, ch, () -> Social.startCall(f.number(), true));
            k.group(cx, cy, cw, ch);
            k.glowRow("video" + f.number(), down, cx, cy, cw, ch);
            face(k, f, cx + cw / 2, cy + 52, 34);
            float nw = Math.min(cw - 20, Kit.width(f.name(), 16.5f, Kit.S) + (f.verified() ? 20 : 0));
            name(k, f, cx + cw / 2 - nw / 2, cy + 103, cw - 20, 16.5f, Kit.S);
            k.center(FriendsApp.where(f), cx + cw / 2, cy + 123, cw - 16, 12.5f, Kit.R, k.text2);
            R2D.round(k.ctx, cx + 12, cy + ch - 40, cw - 24, 30, 15, Colors.withAlpha(Kit.GREEN, 0.18f));
            k.icon(Icon.VIDEO_CAM, cx + cw / 2 - 22, cy + ch - 25, 15, Kit.GREEN);
            k.text("Call", cx + cw / 2 - 8, cy + ch - 25, 14, Kit.S, Kit.GREEN);
        }
        k.endScroll(sc, y + (l.size() + cols - 1) / cols * (ch + gap) + bottom + 10);
    }
}
