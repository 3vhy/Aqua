package dev.aqua.client.social.video;

import dev.aqua.client.social.SocialClient;
import dev.aqua.client.social.core.Call;
import dev.aqua.client.social.core.SocialCore;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The picture side of a call. Nothing is shown until the player chooses what: their avatar, their
 * game, or another registered source. The choice ends with the call.
 */
public final class Video implements SocialClient.Media {
    private static final Video INSTANCE = new Video();

    private final Map<String, VideoSource> sources = new LinkedHashMap<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Aqua Video");
        t.setDaemon(true);
        return t;
    });
    private final Avatar friendAvatar = new Avatar("friend");
    private final Avatar myAvatar = new Avatar("me");
    private final LiveTexture friendPicture = new LiveTexture("friend");
    private final LiveTexture myPicture = new LiveTexture("me");
    private final AtomicBoolean decoding = new AtomicBoolean();
    private String mine = "off";
    private String callId = "";
    @Nullable private VideoSource source;
    private float lastYaw;
    private int ticks;
    private volatile boolean encoding;
    private long lastFrame;
    private volatile int pause = 90;
    private volatile float quality = 0.55f;
    private boolean sentMuted;
    private String sentMine = "";
    private volatile int received;

    private Video() {
        register(new GameView());
    }

    public static Video get() {
        return INSTANCE;
    }

    /** Adds a way to make pictures, for example a webcam. */
    public void register(VideoSource s) {
        sources.put(s.id(), s);
    }

    public boolean has(String id) {
        return sources.containsKey(id);
    }

    public String mine() {
        return mine;
    }

    /** Pictures of the friend shown so far (used by the in-game tests). */
    public int received() {
        return received;
    }

    /** Chooses what the friend sees: "off", "avatar", "game" or another source. */
    public void show(String what) {
        Call c = SocialClient.call();
        if (c == null || !c.active() && !what.equals("off")) {
            return;
        }
        if (source != null) {
            source.stop();
            source = null;
        }
        myPicture.clear();
        mine = what;
        source = sources.get(what);
        if (source != null) {
            source.start(this::made);
        }
        encoding = false;
    }

    /** Client thread, every tick. */
    public void update(@Nullable Call c, boolean muted) {
        if (c == null || !c.live() || !c.id().equals(callId)) {
            if (!mine.equals("off")) {
                if (source != null) {
                    source.stop();
                    source = null;
                }
                mine = "off";
                myPicture.clear();
            }
            friendPicture.clear();
            friendAvatar.pose(Avatar.Pose.IDLE);
            sentMine = "";
            callId = c == null || !c.live() ? "" : c.id();
        }
        SocialCore core = SocialClient.core();
        if (c == null || !c.active() || core == null) {
            return;
        }
        if (!mine.equals(sentMine) || muted != sentMuted) {
            sentMine = mine;
            sentMuted = muted;
            core.calls().setMine(mine, muted);
        }
        if (!c.source().equals("game") && !c.source().equals("cam")) {
            friendPicture.clear();
        }
        ticks++;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mine.equals("avatar") && ticks % 2 == 0) {
            Avatar.Pose p = mc.player == null ? Avatar.Pose.IDLE : Avatar.Pose.of(mc.player, lastYaw);
            lastYaw = mc.player == null ? 0 : mc.player.getHeadYaw();
            myAvatar.pose(p);
            core.calls().sendPose(p.bytes());
        }
        long now = System.currentTimeMillis();
        if (source != null && !encoding && now - lastFrame >= pause) {
            lastFrame = now;
            source.next();
        }
    }

    /** A new picture of our own. */
    private void made(Frame f) {
        if (encoding) {
            return;
        }
        encoding = true;
        worker.execute(() -> {
            try {
                byte[] b = Jpeg.encode(f, quality);
                SocialCore core = SocialClient.core();
                boolean sent = core != null && core.calls().sendPicture(b);
                // Slower and coarser while the line is full, back up again when it is not.
                pause = sent ? Math.max(90, pause - 4) : Math.min(500, pause + 60);
                quality = Math.max(0.3f, Math.min(0.6f, quality + (sent ? 0.004f : -0.05f)));
                MinecraftClient.getInstance().execute(() -> {
                    if (source != null) {
                        myPicture.show(f);
                    }
                });
            } catch (Exception e) {
                Problems.report("A picture for the call could not be made", e);
            } finally {
                encoding = false;
            }
        });
    }

    @Override
    public void pose(byte[] pose) {
        Avatar.Pose p = Avatar.Pose.read(pose);
        if (p != null) {
            MinecraftClient.getInstance().execute(() -> friendAvatar.pose(p));
        }
    }

    @Override
    public void picture(byte[] jpeg) {
        if (!decoding.compareAndSet(false, true)) {
            // Still busy with the one before: skip.
            return;
        }
        worker.execute(() -> {
            Frame f = Jpeg.decode(jpeg, 640, 480);
            decoding.set(false);
            if (f != null) {
                MinecraftClient.getInstance().execute(() -> {
                    Call c = SocialClient.call();
                    if (c != null && c.active() && (c.source().equals("game") || c.source().equals("cam"))) {
                        friendPicture.show(f);
                        received++;
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------ drawing

    /** True if there is something to see of the friend. */
    public boolean seesFriend(Call c) {
        return c.active() && (c.source().equals("avatar") || !c.source().equals("off") && friendPicture.ready());
    }

    /** Width / height that suits what the friend shows. */
    public float friendAspect(Call c) {
        return c.source().equals("avatar") || !friendPicture.ready() ? 0.75f : friendPicture.aspect();
    }

    public void drawFriend(DrawContext ctx, Call c, @Nullable UUID id, float level, float x, float y, float w, float h, float r, float alpha) {
        if (c.source().equals("avatar")) {
            friendAvatar.draw(ctx, id, level, x, y, w, h, r, alpha);
        } else if (friendPicture.ready()) {
            dev.aqua.client.social.ui.Picture.cover(ctx, friendPicture.id(), friendPicture.aspect(), false, x, y, w, h, r, alpha);
        }
    }

    /** Width / height of what this player shows. */
    public float myAspect() {
        return mine.equals("avatar") || !myPicture.ready() ? 0.75f : myPicture.aspect();
    }

    public void drawMine(DrawContext ctx, float level, float x, float y, float w, float h, float r) {
        if (mine.equals("avatar")) {
            myAvatar.draw(ctx, MinecraftClient.getInstance().getSession().getUuidOrNull(), level, x, y, w, h, r, 1);
        } else if (myPicture.ready()) {
            dev.aqua.client.social.ui.Picture.cover(ctx, myPicture.id(), myPicture.aspect(), false, x, y, w, h, r, 1);
        }
    }

    /** What the player can choose from, in order. */
    public List<String> choices() {
        return sources.containsKey("cam") ? List.of("off", "avatar", "game", "cam") : List.of("off", "avatar", "game");
    }
}
