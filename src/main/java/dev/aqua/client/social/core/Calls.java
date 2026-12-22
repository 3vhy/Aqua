package dev.aqua.client.social.core;

import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * One call at a time: ringing, answering, reconnecting and hanging up, and the live media that goes
 * with it. Public methods can be called from any thread; the rest runs on the network thread.
 */
public final class Calls {
    /** How long a call rings before it counts as missed. */
    private static final long RING_MS = 45_000;
    private static final long LOST_MS = 20_000;
    private static final int PICTURE_PART = 48 * 1024;
    private static final int MAX_PICTURE = 4 * PICTURE_PART;

    private final SocialCore core;
    private final SocialCore.Listener listener;
    @Nullable private volatile Call view;

    private String id = "";
    private long number;
    private String name = "";
    private boolean outgoing;
    private boolean video;
    private Call.Phase phase = Call.Phase.ENDED;
    private long started;
    private long answered;
    private long heard;
    private long lastTry;
    private long lastBeat;
    private String source = "off";
    private boolean theyAreMuted;
    private boolean weak;
    private String mySource = "off";
    private boolean muted;
    private String lastMissed = "";
    // ---- picture being put together
    private int pictureId = -1;
    private byte[][] parts = new byte[0][];
    private int nextPicture;

    Calls(SocialCore core, SocialCore.Listener listener) {
        this.core = core;
        this.listener = listener;
    }

    @Nullable
    Call view() {
        return view;
    }

    private boolean live() {
        return phase != Call.Phase.ENDED;
    }

    private void publish(String reason) {
        view = new Call(id, number, name, outgoing, video, phase, phase == Call.Phase.ACTIVE || phase == Call.Phase.ENDED && answered > 0 ? answered : started,
                reason, source, theyAreMuted, weak);
        listener.changed();
    }

    // ------------------------------------------------------------------ the player's side

    public void start(long to, boolean withVideo) {
        core.run(() -> {
            SocialStore.Entry f = core.store().friends.get(to);
            if (f == null || live()) {
                return;
            }
            if (!core.ready()) {
                listener.notice("Calls", "Connect to a relay first");
                return;
            }
            begin(Crypto.hex(Crypto.random(8)), f, true, withVideo, Call.Phase.CALLING);
            lastTry = started;
            if (f.current == null) {
                core.hello(f, "c");
            } else {
                invite(f);
            }
            publish("");
        });
    }

    private void begin(String callId, SocialStore.Entry f, boolean out, boolean withVideo, Call.Phase p) {
        id = callId;
        number = f.number;
        name = f.name;
        outgoing = out;
        video = withVideo;
        phase = p;
        started = heard = System.currentTimeMillis();
        answered = 0;
        source = mySource = "off";
        theyAreMuted = weak = false;
        pictureId = -1;
    }

    public void answer() {
        core.run(() -> {
            SocialStore.Entry f = core.store().friends.get(number);
            if (phase == Call.Phase.INCOMING && f != null) {
                phase = Call.Phase.ACTIVE;
                answered = heard = System.currentTimeMillis();
                send(f, "ans");
                publish("");
            }
        });
    }

    /** Hangs up, cancels or declines. */
    public void hangUp() {
        core.run(() -> {
            if (live()) {
                SocialStore.Entry f = core.store().friends.get(number);
                boolean never = phase == Call.Phase.CALLING || phase == Call.Phase.RINGING;
                if (f != null) {
                    JsonObject o = message("end");
                    o.addProperty("r", phase == Call.Phase.INCOMING ? "declined" : "ended");
                    core.live(f, o);
                    if (never) {
                        tellMissed(f);
                    }
                }
                end(phase == Call.Phase.INCOMING ? "Declined" : never ? "Cancelled" : "Call ended", false);
            }
        });
    }

    /** What this player shows ("off", "avatar", "game", "cam") and whether their microphone is muted. */
    public void setMine(String show, boolean isMuted) {
        core.run(() -> {
            mySource = show;
            muted = isMuted;
            SocialStore.Entry f = core.store().friends.get(number);
            if (phase == Call.Phase.ACTIVE && f != null) {
                state(f);
            }
        });
    }

    /** One encoded frame of the microphone. */
    public void sendSound(int sequence, int flags, byte[] frame) {
        core.run(() -> media(SocialCore.SOUND, ByteBuffer.allocate(5 + frame.length).putInt(sequence).put((byte) flags).put(frame).array()));
    }

    public void sendPose(byte[] pose) {
        core.run(() -> media(SocialCore.POSE, pose));
    }

    /** One JPEG picture; it is skipped while earlier ones are still leaving. Returns false if skipped. */
    public boolean sendPicture(byte[] jpeg) {
        if (jpeg.length > MAX_PICTURE || core.queued() > 160 * 1024) {
            return false;
        }
        core.run(() -> {
            int n = (jpeg.length + PICTURE_PART - 1) / PICTURE_PART;
            int pic = nextPicture++;
            for (int i = 0; i < n; i++) {
                byte[] part = Arrays.copyOfRange(jpeg, i * PICTURE_PART, Math.min(jpeg.length, (i + 1) * PICTURE_PART));
                media(SocialCore.PICTURE, ByteBuffer.allocate(6 + part.length).putInt(pic).put((byte) i).put((byte) n).put(part).array());
            }
        });
        return true;
    }

    private void media(byte kind, byte[] data) {
        SocialStore.Entry f = core.store().friends.get(number);
        if (phase == Call.Phase.ACTIVE && f != null) {
            core.live(f, kind, data);
        }
    }

    // ------------------------------------------------------------------ the friend's side

    private JsonObject message(String kind) {
        JsonObject o = SocialCore.json(kind);
        o.addProperty("id", id);
        return o;
    }

    private void send(SocialStore.Entry f, String kind) {
        core.live(f, message(kind));
    }

    private void invite(SocialStore.Entry f) {
        JsonObject o = message("call");
        o.addProperty("v", video);
        core.live(f, o);
    }

    private void state(SocialStore.Entry f) {
        JsonObject o = message("src");
        o.addProperty("s", mySource);
        o.addProperty("m", muted);
        core.live(f, o);
    }

    void sessionOpen(SocialStore.Entry f) {
        if (f.number != number || !live()) {
            return;
        }
        if (phase == Call.Phase.CALLING) {
            invite(f);
        } else if (phase == Call.Phase.ACTIVE) {
            weak = false;
            state(f);
            publish("");
        }
    }

    void control(SocialStore.Entry f, String kind, JsonObject o) {
        String cid = Clean.id(o, "id");
        if (cid.isEmpty()) {
            return;
        }
        if (kind.equals("call")) {
            if (cid.equals(id)) {
                return;
            }
            if (live() && f.number == number && outgoing && phase != Call.Phase.ACTIVE) {
                // Both called each other at the same moment: the smaller id wins and is answered at once.
                if (cid.compareTo(id) < 0) {
                    begin(cid, f, false, Clean.flag(o, "v"), Call.Phase.ACTIVE);
                    answered = started;
                    send(f, "ans");
                    publish("");
                }
                return;
            }
            if (live()) {
                JsonObject b = SocialCore.json("end");
                b.addProperty("id", cid);
                b.addProperty("r", "busy");
                core.live(f, b);
                missed(f, cid, Clean.flag(o, "v"), core.now());
                return;
            }
            if (core.store().prefs.doNotDisturb) {
                // It rings for them and nobody answers; it is listed as missed here.
                missed(f, cid, Clean.flag(o, "v"), core.now());
                return;
            }
            begin(cid, f, false, Clean.flag(o, "v"), Call.Phase.INCOMING);
            send(f, "ring");
            publish("");
            return;
        }
        if (f.number != number || !cid.equals(id) || !live()) {
            if (kind.equals("beat")) {
                JsonObject e = SocialCore.json("end");
                e.addProperty("id", cid);
                e.addProperty("r", "ended");
                core.live(f, e);
            }
            return;
        }
        heard = System.currentTimeMillis();
        switch (kind) {
            case "ring" -> {
                if (phase == Call.Phase.CALLING) {
                    phase = Call.Phase.RINGING;
                    publish("");
                }
            }
            case "ans" -> {
                if (outgoing && phase != Call.Phase.ACTIVE) {
                    phase = Call.Phase.ACTIVE;
                    answered = heard;
                    state(f);
                    publish("");
                }
            }
            case "src" -> {
                String s = Clean.line(o, "s", 8);
                source = s.matches("avatar|game|cam") ? s : "off";
                theyAreMuted = Clean.flag(o, "m");
                publish("");
            }
            case "end" -> {
                String r = Clean.line(o, "r", 10);
                boolean ringing = phase == Call.Phase.INCOMING;
                end(r.equals("busy") ? name + " is on another call" : r.equals("declined") ? "Declined" : ringing ? "Missed call" : "Call ended", ringing);
            }
            default -> {
            }
        }
    }

    void media(SocialStore.Entry f, byte kind, byte[] d) {
        if (phase != Call.Phase.ACTIVE || f.number != number) {
            return;
        }
        heard = System.currentTimeMillis();
        ByteBuffer b = ByteBuffer.wrap(d);
        switch (kind) {
            case SocialCore.SOUND -> {
                if (d.length > 5 && d.length < 1500) {
                    listener.sound(b.getInt(), b.get(), Arrays.copyOfRange(d, 5, d.length));
                }
            }
            case SocialCore.POSE -> {
                if (source.equals("avatar") && d.length < 200) {
                    listener.pose(d);
                }
            }
            case SocialCore.PICTURE -> {
                if (d.length < 7 || !source.equals("game") && !source.equals("cam")) {
                    return;
                }
                int pic = b.getInt();
                int i = b.get();
                int n = b.get();
                if (n < 1 || n > 4 || i < 0 || i >= n) {
                    return;
                }
                if (pic != pictureId) {
                    pictureId = pic;
                    parts = new byte[n][];
                }
                if (parts.length != n) {
                    return;
                }
                parts[i] = Arrays.copyOfRange(d, 6, d.length);
                for (byte[] p : parts) {
                    if (p == null) {
                        return;
                    }
                }
                pictureId = -1;
                listener.picture(Crypto.concat(parts));
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ time and trouble

    void tick() {
        if (!live()) {
            return;
        }
        long now = System.currentTimeMillis();
        SocialStore.Entry f = core.store().friends.get(number);
        if (f == null) {
            end("Call ended", false);
            return;
        }
        switch (phase) {
            case CALLING -> {
                if (f.current == null && now - lastTry > 4000) {
                    lastTry = now;
                    core.hello(f, "c");
                }
                if (now - started > RING_MS) {
                    tellMissed(f);
                    end("No answer", false);
                }
            }
            case RINGING -> {
                if (now - started > RING_MS) {
                    send(f, "end");
                    tellMissed(f);
                    end("No answer", false);
                }
            }
            case INCOMING -> {
                if (now - started > RING_MS + 5000) {
                    end("Missed call", true);
                }
            }
            case ACTIVE -> {
                if (now - lastBeat > 2000) {
                    lastBeat = now;
                    send(f, "beat");
                }
                boolean w = now - heard > 6000;
                if (w != weak) {
                    weak = w;
                    publish("");
                }
                if (w && core.ready() && now - lastTry > 4000) {
                    lastTry = now;
                    core.hello(f, "c");
                }
                if (now - heard > LOST_MS) {
                    end("Connection lost", false);
                }
            }
            default -> {
            }
        }
    }

    /** The relay is back: the friend needs a new session. */
    void reconnected() {
        SocialStore.Entry f = core.store().friends.get(number);
        if (live() && f != null && phase != Call.Phase.INCOMING) {
            lastTry = System.currentTimeMillis();
            core.hello(f, "c");
        }
    }

    void lost(long who, String reason) {
        if (live() && who == number) {
            SocialStore.Entry f = core.store().friends.get(number);
            if (f != null) {
                send(f, "end");
            }
            end(reason, false);
        }
    }

    private void tellMissed(SocialStore.Entry f) {
        JsonObject o = message("missed");
        o.addProperty("v", video);
        core.reliable(f.number, f.keys.x(), o);
    }

    private void end(String reason, boolean missedIt) {
        long now = System.currentTimeMillis();
        int seconds = answered > 0 ? (int) ((now - answered) / 1000) : 0;
        phase = Call.Phase.ENDED;
        SocialStore.Entry f = core.store().friends.get(number);
        if (f != null) {
            if (missedIt) {
                missed(f, id, video, core.now());
            } else {
                recent(f, outgoing, false, seconds);
                core.callNote(f, outgoing, (video ? "Video call" : "Voice call") + (answered > 0 ? ", " + length(seconds) : ": " + reason.toLowerCase(java.util.Locale.ROOT)));
            }
        }
        publish(reason);
        core.publish();
    }

    public static String length(int seconds) {
        return seconds >= 3600 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    /** Lists a missed call once, whether it was seen ringing or told about later. */
    void missed(SocialStore.Entry f, String callId, boolean withVideo, long time) {
        if (callId.isEmpty() || callId.equals(lastMissed) || callId.equals(id) && answered > 0) {
            return;
        }
        if (callId.equals(id) && live()) {
            // Told that the caller gave up while it still rings here.
            lastMissed = "";
            end("Missed call", true);
            return;
        }
        lastMissed = callId;
        core.store().missed++;
        recent(f, false, true, 0, withVideo, time);
        core.callNote(f, false, withVideo ? "Missed video call" : "Missed voice call");
        core.publish();
        if (!f.muted) {
            listener.notice(f.name, withVideo ? "Missed video call" : "Missed call");
        }
    }

    private void recent(SocialStore.Entry f, boolean out, boolean missedIt, int seconds) {
        recent(f, out, missedIt, seconds, video, core.now());
    }

    private void recent(SocialStore.Entry f, boolean out, boolean missedIt, int seconds, boolean withVideo, long time) {
        core.store().recents.addFirst(new Friend.Recent(f.number, f.name, out, withVideo, missedIt, time, seconds));
        while (core.store().recents.size() > 60) {
            core.store().recents.removeLast();
        }
        core.store().changed();
    }
}
