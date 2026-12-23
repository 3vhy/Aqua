package dev.aqua.client.social;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.social.audio.Voice;
import dev.aqua.client.social.core.Call;
import dev.aqua.client.social.core.Calls;
import dev.aqua.client.social.core.Friend;
import dev.aqua.client.social.ui.Faces;
import dev.aqua.client.social.video.Video;
import net.minecraft.client.gui.DrawContext;

import java.util.UUID;

/** The call in a corner of the screen while you play: who is calling, their picture, and the keys. */
public final class CallWidget extends HudWidget {
    private final BoolSetting picture = add(new BoolSetting("picture", "Show their video", true).describe("Off keeps the small card, even in a video call"));
    private final BoolSetting keys = add(new BoolSetting("keys", "Show the keys", true));

    public CallWidget() {
        super("call_window", "Call", "A running or incoming call, with your friend's picture. Shown only during calls.", Icon.VIDEO_CAM, true,
                Anchor.TOP_RIGHT, -20, 120, "call", "phone", "video", "voice", "picture in picture", "pip");
        hide(accent, shadow, align);
    }

    private boolean video(Call c) {
        return c != null && picture.on() && Video.get().seesFriend(c);
    }

    @Override
    public float width(boolean preview) {
        Call c = SocialClient.call();
        return video(c) ? Video.get().friendAspect(c) > 1.1f ? 340 : 220 : 330;
    }

    private float pictureHeight(Call c) {
        return width(false) / Math.max(0.6f, Math.min(2, Video.get().friendAspect(c)));
    }

    @Override
    public float height(boolean preview) {
        Call c = SocialClient.call();
        boolean k = hint(c, preview).length() > 0;
        return (video(c) ? pictureHeight(c) : 0) + 72 + (k ? 28 : 0);
    }

    @Override
    public boolean hasContent() {
        return SocialClient.call() != null && !dev.aqua.client.social.ui.CallView.onScreen();
    }

    private String hint(Call c, boolean preview) {
        CallsModule m = Aqua.modules() == null ? null : Aqua.modules().get(CallsModule.class);
        if (!keys.on() || m == null) {
            return "";
        }
        boolean in = c == null || c.phase() == Call.Phase.INCOMING;
        StringBuilder b = new StringBuilder();
        add(b, m.answerKey(), in ? "Answer" : "Open");
        if (!in && c.active()) {
            add(b, m.muteKey(), Voice.get().muted() ? "Unmute" : "Mute");
        }
        add(b, m.hangUpKey(), in ? "Decline" : "Hang up");
        return b.toString();
    }

    private static void add(StringBuilder b, String key, String what) {
        if (!key.isEmpty()) {
            b.append(b.isEmpty() ? "" : "   ").append(key).append(' ').append(what);
        }
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        Call c = SocialClient.call();
        if (c == null && !preview) {
            return;
        }
        float w = width(preview), h = height(preview), y = 0;
        if (background.on()) {
            Glass.hud(ctx, 0, 0, w, h, 22, Colors.withAlpha(0xFF0B0F18, (float) (bgOpacity.d() * alpha)));
        }
        Friend f = c == null ? null : SocialClient.friend(c.number());
        UUID id = f == null ? null : f.uuid();
        float level = Voice.get().theirs();
        if (video(c)) {
            float ph = pictureHeight(c);
            Video.get().drawFriend(ctx, c, id, level, 5, 5, w - 10, ph - 5, 18, alpha);
            y = ph;
        }
        boolean in = c != null && c.phase() == Call.Phase.INCOMING;
        if (in || level > 0.03f) {
            float grow = in ? 3 + 3 * (float) Math.sin(System.currentTimeMillis() / 170.0) : 8 * level;
            R2D.circle(ctx, 40, y + 36, 24 + grow, Colors.withAlpha(0xFF30D158, 0.35f * alpha));
        }
        Faces.draw(ctx, id, 40, y + 36, 23, alpha);
        String name = c == null ? "Friend" : c.name();
        String line = c == null ? "Preview" : switch (c.phase()) {
            case CALLING -> "Calling";
            case RINGING -> "Ringing";
            case INCOMING -> c.video() ? "Incoming video call" : "Incoming call";
            case ACTIVE -> c.weak() ? "Reconnecting" : Calls.length((int) ((System.currentTimeMillis() - c.since()) / 1000));
            default -> "";
        };
        boolean muted = c != null && c.active() && Voice.get().muted();
        float room = w - 78 - (muted ? 44 : 14);
        R2D.textMid(ctx, AquaFont.ellipsize(name, room, 20, Weight.SEMIBOLD), 76, y + 26, 20, Weight.SEMIBOLD, Colors.withAlpha(0xFFFFFFFF, alpha));
        R2D.textMid(ctx, AquaFont.ellipsize(line, room, 16, Weight.MEDIUM), 76, y + 49, 16, Weight.MEDIUM, Colors.withAlpha(in ? 0xFF7DE89A : 0xFFC4CCDA, alpha));
        if (muted) {
            R2D.circle(ctx, w - 30, y + 36, 16, Colors.withAlpha(0xFFFF453A, alpha));
            R2D.icon(ctx, Icon.MIC_OFF, w - 39, y + 27, 18, Colors.withAlpha(0xFFFFFFFF, alpha));
        }
        String hint = hint(c, preview);
        if (!hint.isEmpty()) {
            R2D.textCentered(ctx, AquaFont.ellipsize(hint, w - 16, 14, Weight.MEDIUM), w / 2, y + 82, 14, Weight.MEDIUM, Colors.withAlpha(0xFFAEB8C9, alpha));
        }
    }
}
