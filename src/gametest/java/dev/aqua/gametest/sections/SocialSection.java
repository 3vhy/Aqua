package dev.aqua.gametest.sections;

import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.social.Social;
import dev.aqua.client.social.SocialClient;
import dev.aqua.client.social.core.Friend;
import dev.aqua.client.social.ui.AppScreen;
import dev.aqua.client.social.ui.SocialApp;
import dev.aqua.gametest.social.SocialCoreCheck;
import dev.aqua.gametest.social.SocialPeer;
import dev.aqua.relay.RelayServer;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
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
}
