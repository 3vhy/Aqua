package dev.aqua.gametest.sections;

import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.social.Social;
import dev.aqua.client.social.SocialClient;
import dev.aqua.client.social.audio.JitterBuffer;
import dev.aqua.client.social.audio.Voice;
import dev.aqua.client.social.audio.VoiceCodec;
import dev.aqua.client.social.audio.VoiceGate;
import dev.aqua.client.social.core.Call;
import dev.aqua.client.social.ui.AppScreen;
import dev.aqua.client.social.ui.SocialApp;
import dev.aqua.client.social.video.Video;
import dev.aqua.gametest.social.SocialCoreCheck;
import dev.aqua.gametest.social.SocialPeer;
import dev.aqua.relay.RelayServer;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** The Aqua network: the game talks to whole clients without a game through a relay on this computer. */
@SuppressWarnings("UnstableApiUsage")
public final class SocialSection extends Section {
    private String relay;

    @Override
    protected void run() {
        int before = problems();
        try {
            Path dir = Files.createTempDirectory("aqua-social-test");
            SocialCoreCheck.crypto(this::check);
            RelayServer.Options o = new RelayServer.Options();
            o.bind = "127.0.0.1";
            o.port = 0;
            try (RelayServer r = new RelayServer(o).start()) {
                relay = "ws://localhost:" + r.port();
                SocialCoreCheck.clients(this::check, relay, dir);
                try (SocialPeer bo = new SocialPeer(dir.resolve("bo"), "Bo_99"); SocialPeer kim = new SocialPeer(dir.resolve("kim"), "Kim")) {
                    friends(bo, kim);
                    messages(bo, dir);
                    sound();
                    voice(bo);
                    video(bo);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        context.runOnClient(mc -> mc.setScreen(null));
        noProblemsSince(before, "Aqua network");
    }

    // ------------------------------------------------------------------ helpers

    private SocialApp app(String id) {
        return (SocialApp) PhoneApps.byId(id);
    }

    private void open(String id) {
        context.runOnClient(mc -> SocialClient.open(id));
        ticks(12);
    }

    private String current() {
        return context.computeOnClient(mc -> mc.currentScreen instanceof AppScreen a ? a.app().id() : "");
    }

    /** Clicks a named button of the app on the screen with the real mouse, scrolling to it if needed. */
    private void click(String button) {
        float[] at = null;
        for (int i = 0; i < 40 && at == null; i++) {
            at = context.computeOnClient(mc -> mc.currentScreen instanceof AppScreen s && s.app() instanceof SocialApp a && a.find(button) != null
                    ? s.toScreen(a.find(button)[0], a.find(button)[1]) : null);
            if (at == null) {
                int turn = i;
                double[] mid = context.computeOnClient(mc -> new double[]{mc.getWindow().getWidth() / 2.0 + (mc.getWindow().getWidth() > 1500 ? 200 : 40), mc.getWindow().getHeight() * 0.6});
                context.getInput().setCursorPos(mid[0], mid[1]);
                context.getInput().scroll(turn < 20 ? -1.5 : 1.5);
                ticks(2);
            }
        }
        check(at != null, "Button '" + button + "' is there");
        float[] p = at;
        int scale = context.computeOnClient(mc -> mc.getWindow().getScaleFactor());
        context.getInput().setCursorPos(p[0] * scale, p[1] * scale);
        ticks(1);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(8);
    }

    private void aside() {
        context.getInput().setCursorPos(4, 4);
        ticks(4);
    }

    private boolean until(BooleanSupplier done, int ticks) {
        for (int i = 0; i < ticks; i += 2) {
            if (done.getAsBoolean()) {
                return true;
            }
            ticks(2);
        }
        return done.getAsBoolean();
    }

    // ------------------------------------------------------------------ friends

    private void friends(SocialPeer bo, SocialPeer kim) {
        check(Social.state() == Social.State.OFF && SocialClient.core() == null, "Nothing of the network runs before it is used");
        open("friends");
        check(until(() -> SocialClient.core() != null, 100), "Opening Friends makes the keys");
        ticks(10);
        aside();
        shot("social_friends_empty");
        click("connection");
        shot("social_network_setup");
        click("how");
        shot("social_how");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(8);
        click("field:relay");
        context.getInput().typeChars("ws://relay.example.com");
        click("connect");
        check(Social.state() == Social.State.OFF, "An unsafe relay address is not taken");
        context.getInput().holdControl();
        context.getInput().pressKey(GLFW.GLFW_KEY_A);
        context.getInput().releaseControl();
        ticks(2);
        context.runOnClient(mc -> app("friends").side().focused().set(""));
        context.getInput().typeChars(relay);
        click("connect");
        check(until(() -> Social.state() == Social.State.ONLINE, 120), "Typing an address and Connect goes online: " + Social.stateText());
        check(!SocialClient.core().prefs().sharePresence && !SocialClient.core().prefs().findable, "Nothing is shared by default");
        click("p3");
        check(until(() -> SocialClient.core().prefs().allowJoin && SocialClient.core().prefs().sharePresence, 20), "Letting friends join also shows being online");
        aside();
        shot("social_network");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(10);

        // ---- a request from someone, and one to someone
        bo.connect(relay);
        kim.connect(relay);
        check(SocialPeer.waitFor(() -> bo.online() && kim.online(), 8000), "Two other players are on the relay");
        bo.core.setPresence("On a server", "play.example.net", "play.example.net");
        long me = SocialClient.core().number();
        bo.core.add(me).join();
        check(until(() -> SocialClient.snapshot().requests().size() == 1, 60), "A friend request arrives in the game");
        ticks(4);
        aside();
        shot("social_request");
        click("yes" + bo.core.number());
        check(until(() -> SocialClient.friend(bo.core.number()) != null && bo.core.snapshot().friend(me) != null, 60), "Accept makes both friends");
        click("add");
        click("field:number");
        context.getInput().typeChars(dev.aqua.client.social.core.AquaNumber.code(kim.core.number()));
        ticks(4);
        shot("social_add");
        click("send");
        check(until(() -> kim.requests.size() == 1, 60), "Sending a request by short code reaches the player");
        kim.core.accept(me);
        check(until(() -> SocialClient.friend(kim.core.number()) != null, 60), "They accept and are in the list");
        check(until(() -> SocialClient.friend(bo.core.number()).online() && "play.example.net".equals(SocialClient.friend(bo.core.number()).server()), 80), "A friend's server shows");
        check(until(() -> bo.core.snapshot().friend(me).status().equals("In a singleplayer world") && bo.core.snapshot().friend(me).address() == null, 80), "They see this player in a world without an address");
        ticks(6);
        aside();
        shot("social_friends");
        check(Social.friends().size() == 2 && Social.friends().get(0).canJoin() && Social.myNumber().length() == 19, "The menu's list has both friends");

        // ---- a friend's page, Join Friend asks first
        click("friend" + bo.core.number());
        aside();
        shot("social_friend");
        click("join");
        shot("social_join");
        check(context.computeOnClient(mc -> mc.world != null && app("friends").side().asking()), "Join asks and shows the address before leaving");
        click("dialog:no");
        check(context.computeOnClient(mc -> mc.world != null && mc.currentScreen instanceof AppScreen), "Cancel stays");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(10);
        click("mycard");
        ticks(6);
        aside();
        shot("social_card");
        context.runOnClient(mc -> AppScreen.large = true);
        ticks(12);
        shot("social_friends_wide");
        context.runOnClient(mc -> AppScreen.large = false);
        ticks(4);
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(10);
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(6);
        check(context.computeOnClient(mc -> mc.currentScreen) == null, "Escape leaves the app");
    }

    // ------------------------------------------------------------------ messages

    private void type(String s) {
        context.getInput().typeChars(s);
        ticks(2);
    }

    private void messages(SocialPeer bo, Path dir) throws Exception {
        long me = SocialClient.core().number(), b = bo.core.number();
        context.runOnClient(mc -> mc.player.setPitch(12));
        bo.core.sendText(me, "Are you coming to the raid tonight?");
        check(until(() -> dev.aqua.client.phone.PhoneNotifications.recent().stream().anyMatch(n -> n.title().equals("Bo_99") && n.text().contains("raid")), 60), "A message makes a notification");
        open("messages");
        aside();
        shot("social_messages");
        check(app("messages").badge() == 1, "The badge counts it");
        click("chat" + b);
        check(until(() -> bo.core.chat(me).getLast().state() == dev.aqua.client.social.core.ChatMessage.State.READ, 40), "Opening the conversation tells that it was read");
        click("field:text");
        type("Yes! Give me five minutes, I still have to brew a few potions and repair my pickaxe");
        check(until(() -> bo.core.snapshot().friend(me).typing(), 40), "They see typing");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        check(until(() -> bo.messages.size() == 1, 60) && bo.messages.get(0).text().startsWith("Yes! Give me"), "Enter sends the message");
        click("keep:emoji");
        click("keep:emoji2");
        click("keep:emoji18");
        click("keep:send");
        check(until(() -> bo.messages.size() == 2, 60) && dev.aqua.client.social.ui.Emoji.only(bo.messages.get(1).text()), "Emoji from the panel arrive");
        aside();
        shot("social_emoji");
        click("keep:tab2");
        click("keep:sticker:omw");
        check(until(() -> bo.messages.size() == 3, 60) && bo.messages.get(2).text().equals("omw"), "A sticker arrives");
        aside();
        shot("social_stickers");
        click("keep:emoji");
        bo.core.sendSticker(me, "gg");
        bo.core.sendText(me, "Nice " + dev.aqua.client.social.ui.Emoji.character(16) + " here is the base");
        click("keep:shot");
        ticks(6);
        shot("social_picture_preview");
        click("sendpic");
        check(until(() -> bo.messages.size() == 4, 100), "A picture of the game arrives");
        byte[] jpeg = bo.core.picture(bo.messages.get(3).id());
        var f = dev.aqua.client.social.video.Jpeg.decode(jpeg, 1280, 1280);
        check(f != null && jpeg.length <= 240 * 1024 && f.width() == bo.messages.get(3).width() && colours(f.rgb()) > 20, "It is a real picture of " + (f == null ? "nothing" : f.width() + " x " + f.height()) + ", " + jpeg.length / 1024 + " KB");
        bo.core.markRead(me);
        bo.core.typing(me);
        ticks(24);
        aside();
        shot("social_chat");
        context.runOnClient(mc -> AppScreen.large = true);
        ticks(14);
        shot("social_messages_wide");
        context.runOnClient(mc -> AppScreen.large = false);
        ticks(4);
        click("clear");
        click("dialog:yes");
        check(until(() -> SocialClient.core().chat(b).isEmpty(), 40), "Clear deletes the conversation");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(10);
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(4);
        check(current().isEmpty(), "Escape leaves Messages");
    }

    private static int colours(int[] rgb) {
        return (int) java.util.Arrays.stream(rgb).map(c -> c & 0xF0F0F0).distinct().count();
    }

    // ------------------------------------------------------------------ sound

    /** How much of a sound is the tone {@code hz}: 1 for a pure tone. */
    private static double tone(short[] pcm, double hz) {
        double c = 0, s = 0, all = 0;
        for (int i = 0; i < pcm.length; i++) {
            double a = 2 * Math.PI * hz * i / 48000;
            c += pcm[i] * Math.cos(a);
            s += pcm[i] * Math.sin(a);
            all += (double) pcm[i] * pcm[i];
        }
        return all < 1 ? 0 : 2 * (c * c + s * s) / pcm.length / all;
    }

    private static short[] sine(double hz, int frame) {
        short[] out = new short[960];
        for (int i = 0; i < 960; i++) {
            out[i] = (short) (9000 * Math.sin(2 * Math.PI * hz * (frame * 960L + i) / 48000));
        }
        return out;
    }

    private static short[] join(List<short[]> l) {
        short[] all = new short[l.size() * 960];
        for (int i = 0; i < l.size(); i++) {
            System.arraycopy(l.get(i), 0, all, i * 960, 960);
        }
        return all;
    }

    private void sound() {
        VoiceCodec.Encoder e = new VoiceCodec.Encoder();
        VoiceCodec.Decoder d = new VoiceCodec.Decoder();
        List<short[]> out = new ArrayList<>();
        int bytes = 0;
        JitterBuffer j = new JitterBuffer();
        List<byte[]> frames = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            frames.add(e.encode(sine(440, i)));
            bytes += frames.get(i).length;
        }
        check(bytes < 8500, "Two seconds of speech take " + bytes + " bytes");
        // Frames arrive in pairs, swapped, and five are lost.
        int lost = 0, played = 0;
        for (int t = 0; t < 120; t++) {
            if (t < 100) {
                int i = t ^ 1;
                if (i % 20 != 7) {
                    j.put(i, 0, frames.get(i), t * 20L);
                }
            }
            switch (j.pull(t * 20L)) {
                case FRAME -> {
                    out.add(d.decode(j.frame()));
                    played++;
                }
                case LOST -> {
                    out.add(d.decode(null));
                    lost++;
                }
                default -> {
                }
            }
        }
        check(played == 95 && lost >= 5 && lost <= 11, "Frames out of order are sorted and lost ones bridged (" + played + " played, " + lost + " guessed)");
        double clean = tone(join(out.subList(10, 60)), 440);
        check(clean > 0.5, "The tone survives Opus and the jitter buffer (" + Math.round(clean * 100) + "%)");
        VoiceGate g = new VoiceGate();
        java.util.Random r = new java.util.Random(1);
        int noise = 0, speech = 0;
        for (int i = 0; i < 300; i++) {
            short[] f = new short[960];
            for (int k = 0; k < 960; k++) {
                f[k] = (short) (r.nextGaussian() * 60);
            }
            noise += i > 60 && g.open(f) ? 1 : 0;
        }
        for (int i = 0; i < 20; i++) {
            speech += g.open(sine(200, i)) ? 1 : 0;
        }
        check(noise == 0 && speech == 20, "Background noise is not sent, speech is");
    }

    // ------------------------------------------------------------------ calls

    private final java.util.concurrent.atomic.AtomicInteger opened = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger closed = new java.util.concurrent.atomic.AtomicInteger();

    private void voice(SocialPeer bo) throws Exception {
        long me = SocialClient.core().number(), b = bo.core.number();
        Voice.microphones = name -> {
            opened.incrementAndGet();
            long start = System.nanoTime();
            return new dev.aqua.client.social.audio.AudioInput() {
                int n;

                @Override
                public boolean read(short[] frame) {
                    if (System.nanoTime() - start < n * 20_000_000L) {
                        return false;
                    }
                    System.arraycopy(sine(440, n++), 0, frame, 0, 960);
                    return true;
                }

                @Override
                public void close() {
                    closed.incrementAndGet();
                }
            };
        };
        List<short[]> heard = new java.util.concurrent.CopyOnWriteArrayList<>();
        Voice.tap = heard::add;

        // ---- they call: ring, card in the corner, answer with the key
        bo.core.calls().start(me, false);
        check(until(() -> SocialClient.call() != null && SocialClient.call().phase() == Call.Phase.INCOMING, 80), "An incoming call rings");
        ticks(16);
        shot("social_incoming_hud");
        check(heard.stream().anyMatch(f -> Math.abs(f[100]) + Math.abs(f[500]) > 100), "The ringtone plays");
        check(opened.get() == 0, "The microphone stays closed while it rings");
        open("phone");
        aside();
        shot("social_incoming");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(4);
        check(current().isEmpty() && SocialClient.call() != null, "Leaving the app does not end the call");
        context.getInput().pressKey(GLFW.GLFW_KEY_J);
        check(until(() -> SocialClient.call().active() && bo.phase(Call.Phase.ACTIVE), 60), "The answer key takes the call");
        check(until(() -> bo.frames.size() > 60, 120) && opened.get() == 1, "This player's voice reaches the friend");
        VoiceCodec.Decoder d = new VoiceCodec.Decoder();
        List<short[]> pcm = new ArrayList<>();
        for (byte[] f : bo.frames.subList(0, 60)) {
            pcm.add(d.decode(f));
        }
        check(tone(join(pcm.subList(10, 60)), 440) > 0.6, "... with the right sound");

        // ---- the friend talks
        heard.clear();
        Thread talk = new Thread(() -> {
            VoiceCodec.Encoder e = new VoiceCodec.Encoder();
            long start = System.nanoTime();
            for (int i = 0; i < 400 && !Thread.interrupted(); i++) {
                bo.core.calls().sendSound(i, 0, e.encode(sine(660, i)));
                long wait = start + (i + 1) * 20_000_000L - System.nanoTime();
                if (wait > 0) {
                    try {
                        Thread.sleep(wait / 1_000_000);
                    } catch (InterruptedException x) {
                        return;
                    }
                }
            }
        });
        talk.start();
        check(until(() -> Voice.get().theirs() > 0.2f && heard.size() > 90, 160), "The friend's voice plays");
        double best = 0;
        for (int i = 0; i + 20 < heard.size(); i += 5) {
            best = Math.max(best, tone(join(heard.subList(i, i + 20)), 660));
        }
        check(best > 0.6, "... with the right sound (" + Math.round(best * 100) + "%)");
        check(Voice.get().trouble().isEmpty(), "The speaker works beside Minecraft's own sound" + Voice.get().trouble());
        open("phone");
        aside();
        shot("social_call");
        click("mute");
        check(until(() -> bo.core.call().theyAreMuted() && closed.get() == 1, 60), "Mute closes the microphone and tells the friend");
        int had = bo.frames.size();
        ticks(10);
        check(bo.frames.size() <= had + 1, "Nothing is sent while muted");
        click("volume");
        click("end");
        check(until(() -> bo.phase(Call.Phase.ENDED), 60), "Hang up ends the call for both");
        talk.interrupt();
        ticks(50);
        click("tab:RECENTS");
        aside();
        shot("social_recents");
        click("tab:KEYPAD");
        for (char c : "123".toCharArray()) {
            click("key" + c);
        }
        String digits = String.format("%015d", b);
        for (int i = 0; i < 3; i++) {
            click("keyback");
        }
        type(digits);
        aside();
        shot("social_keypad");
        click("dial");
        check(until(() -> bo.phase(Call.Phase.INCOMING), 80), "Dialling a friend's number calls them");
        click("end");
        check(until(() -> !Voice.get().running(), 80), "No sound thread is left after the call");
        ticks(40);
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(4);
        check(opened.get() == closed.get(), "The microphone is closed");
        Voice.tap = null;
    }

    // ------------------------------------------------------------------ video

    private void video(SocialPeer bo) throws Exception {
        long b = bo.core.number();
        open("facetime");
        aside();
        shot("social_video");
        click("video" + b);
        check(until(() -> bo.phase(Call.Phase.INCOMING), 80) && bo.core.call().video(), "A video call rings");
        bo.core.calls().answer();
        check(until(() -> SocialClient.call() != null && SocialClient.call().active(), 60), "They answer");
        ticks(10);
        check(Video.get().mine().equals("off") && bo.poses.isEmpty() && bo.pictures.isEmpty(), "Nothing is shown before it is chosen");
        aside();
        shot("social_choose");
        click("show:avatar");
        check(until(() -> bo.poses.size() > 5 && bo.core.call().source().equals("avatar"), 60), "The avatar's movements reach the friend");
        check(bo.poses.stream().allMatch(p -> p.length == 12), "... 12 bytes at a time");

        // ---- the friend shows an avatar
        bo.core.calls().setMine("avatar", false);
        Thread act = new Thread(() -> {
            VoiceCodec.Encoder e = new VoiceCodec.Encoder();
            for (int i = 0; i < 1000 && !Thread.interrupted(); i++) {
                bo.core.calls().sendPose(java.nio.ByteBuffer.allocate(12).putShort((short) (Math.sin(i / 14.0) * 4000)).putShort((short) 500).putShort((short) 0)
                        .putShort((short) 0).put((byte) 0).put((byte) 0).putShort((short) 0).array());
                bo.core.calls().sendSound(i, 0, e.encode(sine(300, i)));
                try {
                    Thread.sleep(20);
                } catch (InterruptedException x) {
                    return;
                }
            }
        });
        act.start();
        ticks(30);
        shot("social_avatar");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(8);
        shot("social_pip_avatar");

        // ---- both show their game
        bo.core.calls().setMine("game", false);
        var pic = new dev.aqua.client.social.video.Frame(384, 216, new int[384 * 216]);
        for (int i = 0; i < pic.rgb().length; i++) {
            int x = i % 384, y = i / 384;
            pic.rgb()[i] = y < 120 ? 0x6FB4F0 - y * 0x10100 / 2 : (x / 24 + y / 24) % 2 == 0 ? 0x5E9C3C : 0x4F8A32;
        }
        byte[] jpeg = dev.aqua.client.social.video.Jpeg.encode(pic, 0.7f);
        for (int i = 0; i < 5; i++) {
            bo.core.calls().sendPicture(jpeg);
            ticks(3);
        }
        check(until(() -> Video.get().received() > 0, 60), "The friend's game picture shows");
        bo.core.calls().sendPicture(new byte[]{(byte) 0xFF, (byte) 0xD8, 1, 2, 3, 4, 5, 6});
        ticks(6);
        shot("social_pip_game");
        context.getInput().pressKey(GLFW.GLFW_KEY_J);
        ticks(10);
        check(current().equals("facetime"), "The key opens the call again");
        click("show");
        click("show:game");
        check(until(() -> bo.pictures.size() > 8, 160), "This player's game reaches the friend");
        var f = dev.aqua.client.social.video.Jpeg.decode(bo.pictures.getLast(), 640, 480);
        check(f != null && f.width() <= 384 && colours(f.rgb()) > 12, "... as pictures of " + (f == null ? "nothing" : f.width() + " x " + f.height()) + ", " + bo.pictures.getLast().length / 1024 + " KB");
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(f.width(), f.height(), java.awt.image.BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, f.width(), f.height(), f.rgb(), 0, f.width());
        javax.imageio.ImageIO.write(img, "png", new java.io.File("screenshots/social_sent_game.png"));
        aside();
        shot("social_game");
        act.interrupt();
        bo.core.calls().hangUp();
        check(until(() -> SocialClient.call() == null, 60) && Video.get().mine().equals("off"), "Hanging up ends it and stops showing the game");
        ticks(40);
        int n = bo.pictures.size();
        ticks(10);
        check(bo.pictures.size() == n, "No picture leaves after the call");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(4);
        enable("calls", false);
        check(until(() -> Social.state() == Social.State.OFF, 40), "Switching the module off disconnects");
        enable("calls", true);
    }
}
