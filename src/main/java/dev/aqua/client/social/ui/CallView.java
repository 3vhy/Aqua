package dev.aqua.client.social.ui;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.social.SocialClient;
import dev.aqua.client.social.audio.Voice;
import dev.aqua.client.social.core.Call;
import dev.aqua.client.social.core.Calls;
import dev.aqua.client.social.core.Friend;
import dev.aqua.client.social.core.SocialCore;
import dev.aqua.client.social.video.Video;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** The screen of a call, from ringing to hanging up. The Phone and the Video app both show it. */
public final class CallView {
    private static final long GOODBYE_MS = 1600;

    private boolean choosing;
    private String chosenFor = "";
    private String endedId = "";
    private long endedAt;
    private static long drawnAt;
    private final Spring picture = new Spring(0f, Motion.STANDARD);

    /** True while there is a call, and for a moment after it ended. */
    boolean shown() {
        SocialCore core = SocialClient.core();
        Call c = core == null ? null : core.call();
        if (c == null) {
            return false;
        }
        if (c.live()) {
            endedId = "";
            return true;
        }
        if (!chosenFor.equals(c.id())) {
            return false;
        }
        if (!endedId.equals(c.id())) {
            endedId = c.id();
            endedAt = System.currentTimeMillis();
        }
        return System.currentTimeMillis() - endedAt < GOODBYE_MS;
    }

    /** True while a call is on screen in one of the apps, so nothing else has to show it too. */
    public static boolean onScreen() {
        return System.currentTimeMillis() - drawnAt < 250;
    }

    static String line(Call c) {
        return switch (c.phase()) {
            case CALLING -> "Calling";
            case RINGING -> "Ringing";
            case INCOMING -> c.video() ? "Incoming video call" : "Incoming call";
            case ACTIVE -> c.weak() ? "Reconnecting" : Calls.length((int) ((System.currentTimeMillis() - c.since()) / 1000));
            case ENDED -> c.reason();
        };
    }

    void draw(Kit k, float top, float bottom) {
        SocialCore core = SocialClient.core();
        Call c = core == null ? null : core.call();
        if (c == null) {
            return;
        }
        drawnAt = System.currentTimeMillis();
        if (!chosenFor.equals(c.id())) {
            chosenFor = c.id();
            choosing = false;
        }
        if (c.active() && c.video()) {
            // A video call: ask at once what to show. Until then the camera is off.
            choosing = Video.get().mine().equals("off") && System.currentTimeMillis() - c.since() < 1500 || choosing;
        }
        Friend f = SocialClient.friend(c.number());
        UUID id = f == null ? null : f.uuid();
        float w = k.w, h = k.h, cx = w / 2;
        float level = Voice.get().theirs();
        boolean sees = Video.get().seesFriend(c);
        float see = Math.max(0, Math.min(1, picture.target(sees ? 1 : 0).get()));

        R2D.roundGradientV(k.ctx, 0, 0, w, h, 0, 0xFF1A3B6E, 0xFF070B16);
        if (sees) {
            float a = Video.get().friendAspect(c), box = w / h;
            if (c.source().equals("avatar") || a < box * 1.25f && a > box * 0.8f) {
                Video.get().drawFriend(k.ctx, c, id, level, 0, 0, w, h, 0, see);
            } else {
                // A wide picture on a tall screen is shown whole, above the buttons.
                float pw = w - 20, ph = pw / a;
                float room = h - top - 90 - 250;
                if (ph > room) {
                    ph = Math.max(80, room);
                    pw = Math.min(w - 20, ph * a);
                }
                Video.get().drawFriend(k.ctx, c, id, level, cx - pw / 2, top + 84 + Math.max(0, (room - ph) / 2), pw, ph, 22, see);
            }
            R2D.roundGradientV(k.ctx, 0, 0, w, 150, 0, 0xA0000000, 0x00000000);
            R2D.roundGradientV(k.ctx, 0, h - 230, w, 230, 0, 0x00000000, 0xB8000000);
            name(k, f, c, cx, top + 24, 21);
            k.center(line(c), cx, top + 50, w - 40, 15, Kit.M, 0xD8FFFFFF);
        } else {
            float r = Math.min(62, h * 0.09f), y = h * 0.29f;
            boolean ringing = c.live() && !c.active();
            for (int i = 0; i < 3; i++) {
                float t = ringing ? (System.currentTimeMillis() % 2400 / 2400f + i / 3f) % 1 : 0;
                float grow = ringing ? t * 62 : (i + 1) * 20 * k.to("ring", Math.min(1, level * 2));
                float a = ringing ? (1 - t) * 0.22f : 0.13f;
                if (grow > 1) {
                    R2D.circle(k.ctx, cx, y, r + grow, Colors.withAlpha(0xFF6FC0FF, a));
                }
            }
            Faces.draw(k.ctx, id, cx, y, r, 1);
            name(k, f, c, cx, y + r + 42, 28);
            k.center(line(c), cx, y + r + 72, w - 40, 17, Kit.M, 0xC8FFFFFF);
            if (c.active() && c.theyAreMuted()) {
                k.center("Their microphone is off", cx, y + r + 98, w - 40, 14, Kit.R, 0x90FFFFFF);
            }
        }
        if (sees && c.theyAreMuted()) {
            R2D.circle(k.ctx, 34, top + 34, 16, 0x70000000);
            k.icon(Icon.MIC_OFF, 34, top + 34, 16, 0xFFFFFFFF);
        }
        if (!Voice.get().trouble().isEmpty() && c.live()) {
            float ty = sees ? top + 74 : h * 0.29f + Math.min(62, h * 0.09f) + 116;
            k.paragraph(Voice.get().trouble(), 30, ty, w - 60, 14, Kit.M, 0xFFFFC56B, true);
        }

        if (c.phase() == Call.Phase.INCOMING) {
            float y = h - bottom - 92, dx = Math.min(100, w * 0.26f);
            k.round("decline", Icon.CLOSE, "Decline", cx - dx, y, 36, Kit.RED, 0xFFFFFFFF, () -> core.calls().hangUp());
            float pulse = 1 + 0.05f * (float) Math.sin(System.currentTimeMillis() / 160.0);
            k.round("answer", c.video() ? Icon.VIDEO_CAM : Icon.HANDSET, "Answer", cx + dx, y, 36 * pulse, Kit.GREEN, 0xFFFFFFFF, () -> core.calls().answer());
            return;
        }
        if (!c.live()) {
            return;
        }
        if (!Video.get().mine().equals("off")) {
            float mh = Math.min(150, h * 0.2f), mw = mh * Math.max(0.6f, Math.min(1.6f, Video.get().myAspect()));
            float mx = w - mw - 14, my = top + 76;
            R2D.shadow(k.ctx, mx, my + 4, mw, mh, 16, 16, 0x80000000);
            R2D.round(k.ctx, mx, my, mw, mh, 16, 0xFF10213F);
            Video.get().drawMine(k.ctx, Voice.get().mine(), mx, my, mw, mh, 16);
            R2D.outline(k.ctx, mx, my, mw, mh, 16, 1, 0x50FFFFFF);
        }
        float open = k.to("choose", choosing && c.active());
        controls(k, core, c, h - bottom - 74, open);
        if (open > 0.02f) {
            choices(k, h - bottom - 74 - 62, open);
        } else {
            k.center("Close this to keep playing. The call stays in a corner.", cx, h - bottom - 8, w - 30, 12.5f, Kit.R, 0x80FFFFFF);
        }
    }

    private static void name(Kit k, @Nullable Friend f, Call c, float cx, float cy, float size) {
        boolean ok = f != null && f.verified();
        String n = c.name();
        float w = Kit.width(n, size, Kit.B);
        k.center(n, cx - (ok ? size * 0.5f : 0), cy, k.w - 40, size, Kit.B, 0xFFFFFFFF);
        if (ok) {
            SocialApp.tick(k, cx - size * 0.5f + w / 2 + size * 0.6f, cy, size * 0.4f);
        }
    }

    private void controls(Kit k, SocialCore core, Call c, float y, float open) {
        float cx = k.w / 2, step = Math.min(92, (k.w - 40) / 4), r = Math.min(30, step * 0.34f);
        boolean muted = Voice.get().muted();
        int glass = 0x38FFFFFF, white = 0xFFFFFFFF;
        float mic = Voice.get().mine();
        if (!muted && mic > 0.03f) {
            R2D.circle(k.ctx, cx - 1.5f * step, y, r + 3 + 8 * mic, 0x3430D158);
        }
        lit(k, "mute", muted ? Icon.MIC_OFF : Icon.MIC, muted ? "Muted" : "Mute", cx - 1.5f * step, y, r, muted ? white : glass, muted ? 0xFF10131C : white,
                () -> Voice.get().setMuted(!muted));
        boolean shows = !Video.get().mine().equals("off");
        if (c.active()) {
            lit(k, "show", shows ? Icon.VIDEO_CAM : Icon.VIDEO_CAM_OFF, shows ? "Showing" : "Show", cx - 0.5f * step, y, r,
                    shows || choosing ? white : glass, shows || choosing ? 0xFF10131C : white, () -> choosing = !choosing);
        }
        float volume = (float) core.prefs().callVolume;
        lit(k, "volume", Icon.SPEAKER, Math.round(volume * 100) + "%", cx + 0.5f * step, y, r, glass, white, () -> {
            double next = volume < 0.4 ? 0.5 : volume < 0.9 ? 1 : volume < 1.4 ? 1.5 : volume < 1.9 ? 2 : 0.25;
            core.updatePrefs(p -> p.callVolume = next);
        });
        lit(k, "end", Icon.CLOSE, "End", cx + 1.5f * step, y, r, Kit.RED, white, () -> core.calls().hangUp());
    }

    /** A round button whose label is always light, on top of a picture. */
    private static void lit(Kit k, String id, Icon i, String label, float cx, float cy, float r, int color, int iconColor, Runnable run) {
        k.round(id, i, "", cx, cy, r, color, iconColor, run);
        k.center(label, cx, cy + r + 13, r * 2 + 30, 12.5f, Kit.M, 0xD8FFFFFF);
    }

    private void choices(Kit k, float bottomY, float open) {
        List<String> all = Video.get().choices();
        float w = Math.min(k.w - 28, 380), rh = 58, h = all.size() * rh + 42;
        float x = (k.w - w) / 2, y = bottomY - h + (1 - open) * 26;
        k.cover(x, y, w, h);
        R2D.shadow(k.ctx, x, y + 6, w, h, 24, 26, Colors.withAlpha(0, 0.5f * open));
        R2D.round(k.ctx, x, y, w, h, 24, Colors.withAlpha(0xFF171B26, 0.97f * open));
        R2D.outlineGradientV(k.ctx, x, y, w, h, 24, 0.8f, R2D.ALL, Colors.withAlpha(0xFFFFFFFF, 0.2f * open), Colors.withAlpha(0xFFFFFFFF, 0.05f * open));
        k.text("What your friend sees", x + 18, y + 22, 14, Kit.S, Colors.withAlpha(0xFFFFFFFF, 0.65f * open));
        y += 38;
        for (String s : all) {
            boolean on = Video.get().mine().equals(s);
            String title = switch (s) {
                case "avatar" -> "My avatar";
                case "game" -> "My game";
                case "cam" -> "My webcam";
                default -> "Nothing";
            };
            String sub = switch (s) {
                case "avatar" -> "Your skin, moving and talking as you do";
                case "game" -> "Your view of the world, without chat, HUD or menus";
                case "cam" -> "Your camera";
                default -> "Only your voice";
            };
            Icon i = switch (s) {
                case "avatar" -> Icon.USER;
                case "game" -> Icon.MONITOR;
                case "cam" -> Icon.VIDEO_CAM;
                default -> Icon.VIDEO_CAM_OFF;
            };
            boolean down = k.tap("show:" + s, x, y, w, rh, () -> {
                dev.aqua.client.gui.UiSounds.click(1.2f);
                Video.get().show(s);
                choosing = false;
            });
            float glow = Math.max(k.to("ps" + s, down), 0.5f * k.to("hs" + s, k.over(x, y, w, rh)));
            if (glow > 0.02f) {
                R2D.round(k.ctx, x + 6, y + 2, w - 12, rh - 4, 14, Colors.withAlpha(0xFFFFFFFF, 0.1f * glow * open));
            }
            R2D.circle(k.ctx, x + 36, y + rh / 2, 19, Colors.withAlpha(on ? Kit.BLUE : 0xFFFFFFFF, on ? open : 0.12f * open));
            k.icon(i, x + 36, y + rh / 2, 18, Colors.withAlpha(0xFFFFFFFF, open));
            k.text(title, x + 66, y + rh / 2 - 9, 16, Kit.S, Colors.withAlpha(0xFFFFFFFF, open));
            k.fit(sub, x + 66, y + rh / 2 + 11, w - 106, 12.5f, Kit.R, Colors.withAlpha(0xFFFFFFFF, 0.6f * open));
            if (on) {
                k.icon(Icon.CHECK, x + w - 26, y + rh / 2, 16, Colors.withAlpha(Kit.BLUE, open));
            }
            y += rh;
        }
    }
}
