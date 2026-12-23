package dev.aqua.gametest.sections;

import com.sun.net.httpserver.HttpServer;
import dev.aqua.client.Aqua;
import dev.aqua.client.stream.StreamFiles;
import dev.aqua.client.stream.StreamHub;
import dev.aqua.client.stream.StreamSecrets;
import dev.aqua.client.stream.chat.ChatHub;
import dev.aqua.client.stream.chat.ChatSource;
import dev.aqua.client.stream.chat.ChatText;
import dev.aqua.client.stream.chat.MinecraftChatSource;
import dev.aqua.client.stream.chat.Platform;
import dev.aqua.client.stream.chat.TwitchSource;
import dev.aqua.client.stream.chat.YouTubeSource;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.hud.IslandCountdown;
import dev.aqua.client.stream.hud.JoinFeed;
import dev.aqua.client.stream.module.GiveawayModule;
import dev.aqua.client.stream.module.LiveChat;
import dev.aqua.client.stream.show.ShowMode;
import dev.aqua.client.stream.show.ShowPlace;
import dev.aqua.client.stream.show.ShowRunner;
import dev.aqua.client.stream.show.Synth;
import dev.aqua.client.stream.ui.DrawScreen;
import dev.aqua.client.stream.ui.Kit;
import dev.aqua.client.stream.ui.StudioScreen;
import net.minecraft.client.MinecraftClient;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class GiveawaySection extends Section {
    private MockIrc irc;
    /** Everything that failed: the section goes on to the end first, then fails with the whole list. */
    private final List<String> failed = new ArrayList<>();

    private void is(boolean ok, String what) {
        if (ok) {
            pass(what);
        } else {
            failed.add(what);
            System.out.println("[Aqua] FAIL " + what);
        }
    }

    @Override
    protected void run() {
        int before = problems();
        plainChecks();
        try {
            irc = new MockIrc();
            TwitchSource.endpoint = irc.url();
            context.runOnClient(mc -> {
                StreamHub.giveaway().volume.set(20.0);
                Giveaway.get().reset();
            });
            chatPage();
            joins();
            youtube();
            pages();
            minecraft();
            drawing();
            shows();
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            TwitchSource.endpoint = "wss://irc-ws.chat.twitch.tv:443";
            YouTubeSource.endpoint = "https://www.googleapis.com/youtube/v3";
            context.runOnClient(mc -> {
                ShowRunner.get().stop();
                Aqua.module(LiveChat.class).setEnabled(false, false);
                mc.setScreen(null);
            });
            failed.forEach(f -> System.out.println("[Aqua] FAIL " + f));
            if (irc != null) {
                irc.close();
            }
        }
        noProblemsSince(before, "giveaway");
        check(failed.isEmpty(), "no giveaway check failed " + failed);
    }

    // ------------------------------------------------------------------ helpers

    private Kit kit() {
        return context.computeOnClient(mc -> mc.currentScreen instanceof StudioScreen s ? s.kit() : mc.currentScreen instanceof DrawScreen d ? d.kit() : null);
    }

    /** Clicks a control of the giveaway windows with the real mouse. */
    private void click(String id) {
        double[] at = context.computeOnClient(mc -> {
            double f = mc.getWindow().getScaleFactor();
            if (mc.currentScreen instanceof StudioScreen s) {
                double[] p = s.where(id);
                return p == null ? null : new double[]{p[0] * f, p[1] * f};
            }
            if (mc.currentScreen instanceof DrawScreen d) {
                float[] p = d.kit().place(id);
                double u = Math.min(d.height / 720.0, d.width / 900.0);
                return p == null ? null : new double[]{p[0] * u * f, p[1] * u * f};
            }
            return null;
        });
        is(at != null, "control " + id + " is on screen");
        context.getInput().setCursorPos(at[0], at[1]);
        ticks(1);
        context.getInput().pressMouse(0);
        ticks(3);
    }

    private void type(String id, String text) {
        click(id);
        context.getInput().typeChars(text);
        ticks(1);
        context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER);
        ticks(2);
    }

    private int count() {
        return context.computeOnClient(mc -> Giveaway.get().count());
    }

    private Giveaway.State state() {
        return context.computeOnClient(mc -> Giveaway.get().state());
    }

    private ChatSource.Status status(Platform p) {
        return context.computeOnClient(mc -> {
            ChatSource s = ChatHub.get().source(p);
            return s == null ? ChatSource.Status.OFF : s.status();
        });
    }

    private void waitUntil(String what, java.util.function.BooleanSupplier done) {
        // Real time, not only ticks: a browser may have to start first.
        long end = System.nanoTime() + 45_000_000_000L;
        for (int i = 0; i < 240 || System.nanoTime() < end; i++) {
            if (context.computeOnClient(mc -> done.getAsBoolean())) {
                pass(what);
                return;
            }
            ticks(1);
        }
        is(false, what);
    }

    // ------------------------------------------------------------------ checks

    private void plainChecks() {
        is(ChatText.clean("\u00A7chi\u202E \u0000there\n  you\uFE0F", 50).equals("hi there you"), "chat text is cleaned");
        is(ChatText.clean("x".repeat(9000), 32).length() == 32, "chat text is cut");
        is(ChatText.isCommand("!JOIN please", "!join") && !ChatText.isCommand("!joined", "!join") && ChatText.isCommand("!giveaway join", "!giveaway join"), "join words are matched whole");
        is(TwitchSource.channelName("https://www.twitch.tv/Some_One?x=1").equals("some_one") && TwitchSource.channelName("two words!").isEmpty(), "Twitch channel names");
        is("dQw4w9WgXcQ".equals(YouTubeSource.videoId("https://youtu.be/dQw4w9WgXcQ?t=1")) && YouTubeSource.videoId("@someone") == null, "YouTube links");
        is("!join".equals(MinecraftChatSource.parse("[VIP] Steve \u00BB !join", "Steve"::equals)), "a server's chat format is read");
        is(MinecraftChatSource.parse("Alex: I am Steve: !join", "Steve"::equals) == null, "nobody can enter somebody else");
        for (Synth.Sfx s : Synth.Sfx.values()) {
            short[] pcm = Synth.render(s);
            int peak = 0;
            for (short v : pcm) {
                peak = Math.max(peak, Math.abs(v));
            }
            is(peak > 8000 && peak < 32700, "sound " + s + " is audible and does not clip");
        }
    }

    private void chatPage() {
        context.runOnClient(mc -> StreamHub.giveaway().openStudio());
        ticks(12);
        shot("giveaway_studio_setup");
        click("page.chat");
        ticks(6);
        type("twitch", "https://twitch.tv/Aqua_Test");
        is(status(Platform.TWITCH) == ChatSource.Status.OFF && irc.connections.get() == 0, "nothing connects before it is switched on");
        click("chat.twitch");
        waitUntil("Twitch chat connects without an account", () -> ChatHub.get().source(Platform.TWITCH) != null && ChatHub.get().source(Platform.TWITCH).status() == ChatSource.Status.LIVE);
        is(irc.heard("NICK justinfan") && irc.heard("JOIN #aqua_test"), "anonymous login and the right channel");
        irc.say("7", "Maya", "hello everyone");
        irc.say("8", "Leo", "is it starting \u00A7ksoon?");
        irc.raw("PING :keepalive");
        waitUntil("messages arrive", () -> ChatHub.get().recent().size() >= 2);
        waitUntil("PING is answered", () -> irc.heard("PONG :keepalive"));
        ticks(4);
        shot("giveaway_studio_chats");
        irc.drop();
        waitUntil("a lost connection is noticed", () -> ChatHub.get().source(Platform.TWITCH).status() != ChatSource.Status.LIVE);
        waitUntil("and made again", () -> ChatHub.get().source(Platform.TWITCH).status() == ChatSource.Status.LIVE);
    }

    private void joins() {
        click("page.giveaway");
        ticks(5);
        type("title", "Friday drop");
        click("time.2");
        irc.say("7", "Maya", "!join");
        ticks(10);
        is(count() == 0, "joining does nothing before the start");
        click("start");
        is(state() == Giveaway.State.OPEN, "Start opens the giveaway");
        is(context.computeOnClient(mc -> Aqua.module(IslandCountdown.class).isEnabled() && Aqua.module(JoinFeed.class).isEnabled()), "the countdown and the list appear");
        context.runOnClient(mc -> mc.setScreen(null));
        irc.say("7", "Maya", "!join");
        irc.say("7", "Maya", "!join");
        irc.say("8", "Leo", "hello");
        waitUntil("a viewer joins", () -> Giveaway.get().count() == 1);
        ticks(12);
        is(context.computeOnClient(mc -> Aqua.module(IslandCountdown.class).expanded()), "the island opens up");
        shot("giveaway_island_join");
        irc.say("9", "Nightbot", "!join");
        irc.owner("10", "Aqua_Test", "!join");
        irc.say("8", "Leo", "!giveaway join please");
        waitUntil("second viewer", () -> Giveaway.get().count() == 2);
        ticks(8);
        is(count() == 2, "helpers, the owner and doubles stay out");
        long t0 = System.nanoTime();
        for (int i = 0; i < 500; i++) {
            irc.say("b" + i, "Viewer_" + i, "!join");
            if (i % 5 == 0) {
                irc.say("b" + i, "Viewer_" + i, "!join");
            }
        }
        waitUntil("500 people join at once", () -> Giveaway.get().count() == 502);
        ticks(34);
        shot("giveaway_island_burst");
        waitUntil("the island catches up", () -> Aqua.module(IslandCountdown.class).waiting() == 0);
        is(context.computeOnClient(mc -> Aqua.module(IslandCountdown.class).joinedShown()) == 502, "everyone was announced");
        context.runOnClient(mc -> Giveaway.get().pause());
        irc.say("late", "Late", "!join");
        ticks(12);
        is(count() == 502, "nobody joins while paused");
        context.runOnClient(mc -> {
            Giveaway.get().resume();
            Giveaway.get().addTime(-112);
        });
        waitUntil("last seconds", () -> Giveaway.get().remainingMs() < 6500);
        ticks(30);
        shot("giveaway_island_last_seconds");
    }

    private void youtube() throws Exception {
        AtomicInteger polls = new AtomicInteger();
        List<String> keys = new ArrayList<>();
        HttpServer web = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        web.createContext("/", ex -> {
            String q = ex.getRequestURI().toString(), body;
            keys.add(String.valueOf(ex.getRequestHeaders().getFirst("X-Goog-Api-Key")) + (q.contains("test-key") ? " LEAK" : ""));
            if (q.contains("/videos")) {
                body = "{\"items\":[{\"snippet\":{\"title\":\"My stream\"},\"liveStreamingDetails\":{\"activeLiveChatId\":\"chat1\"}}]}";
            } else {
                int n = polls.incrementAndGet();
                body = "{\"pollingIntervalMillis\":300,\"nextPageToken\":\"p" + n + "\",\"items\":[" + (n == 1 ? yt("m1", "UCold", "@early", "!join") : yt("m" + n, "UCnew", "@Tubey", "!join")) + "]}";
            }
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        web.start();
        try {
            YouTubeSource.endpoint = "http://127.0.0.1:" + web.getAddress().getPort();
            context.runOnClient(mc -> {
                StreamSecrets.set(StreamSecrets.YOUTUBE_KEY, "test-key-1234567890");
                LiveChat c = StreamHub.liveChat();
                c.youtube.set("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
                c.youtubeEvery.set(2.0);
                c.set(Platform.YOUTUBE, true);
                Giveaway.get().start(600);
            });
            waitUntil("a YouTube viewer joins", () -> Giveaway.get().count(Platform.YOUTUBE) == 1);
            is(context.computeOnClient(mc -> Giveaway.get().entries().stream().noneMatch(e -> e.name().equals("early"))), "messages from before connecting do not count");
            is(keys.stream().allMatch("test-key-1234567890"::equals), "the key goes in a header, never in an address");
            String export = context.computeOnClient(mc -> StreamHub.liveChat().exportConfig() + StreamHub.giveaway().exportConfig());
            is(!export.contains("test-key"), "the key is not in an exported config");
            is(context.computeOnClient(mc -> StreamSecrets.masked(StreamSecrets.YOUTUBE_KEY)).endsWith("7890") , "the key is shown masked");
        } finally {
            context.runOnClient(mc -> {
                StreamHub.liveChat().set(Platform.YOUTUBE, false);
                StreamSecrets.set(StreamSecrets.YOUTUBE_KEY, "");
            });
            web.stop(0);
        }
    }

    /** New rows arrive once Aqua has looked at the page; what was there before counts as old. */
    private static final String READING = "var once=setInterval(function(){if(!window.__aqc||window.__aqc.f)return;clearInterval(once);";

    /** YouTube's and TikTok's public chat pages, stood in for by local pages with the same structure. */
    private void pages() throws Exception {
        if (!context.computeOnClient(mc -> dev.aqua.client.web.WebEngine.available())) {
            context.runOnClient(mc -> StreamHub.liveChat().set(Platform.TIKTOK, true));
            context.runOnClient(mc -> StreamHub.liveChat().tiktok.set("someone"));
            waitUntil("without a browser the window says so", () -> ChatHub.get().source(Platform.TIKTOK) != null && ChatHub.get().source(Platform.TIKTOK).status() == ChatSource.Status.FAILED
                    && ChatHub.get().source(Platform.TIKTOK).detail().contains("in-game browser"));
            context.runOnClient(mc -> StreamHub.liveChat().set(Platform.TIKTOK, false));
            return;
        }
        HttpServer web = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        web.createContext("/yt", ex -> html(ex, "<yt-live-chat-item-list-renderer><div id=items></div></yt-live-chat-item-list-renderer><script>var n=0;"
                + "function add(a,m,t){var r=document.createElement('yt-live-chat-text-message-renderer');r.id='row'+n++;r.setAttribute('author-type',t);"
                + "r.innerHTML='<span id=author-name></span><span id=message></span>';r.children[0].textContent=a;r.children[1].textContent=m;document.getElementById('items').appendChild(r);}"
                + "add('Before','!join','');"
                + READING + "for(var i=0;i<150;i++)add('Page_'+i,'!join','');add('Boss','!join','owner');},200);</script>"));
        web.createContext("/tt", ex -> html(ex, "<div data-e2e=chat-room id=room></div><script>" + READING + "var r=document.createElement('div');r.setAttribute('data-e2e','chat-message');"
                + "r.innerHTML='<span data-e2e=message-owner-name>tok_fan</span><div>!join</div>';document.getElementById('room').appendChild(r);},200);</script>"));
        web.start();
        try {
            String base = "http://127.0.0.1:" + web.getAddress().getPort();
            // The browser refuses pages on this computer, except the port the test names.
            dev.aqua.client.web.WebAddress.allowLoopback(web.getAddress().getPort());
            dev.aqua.client.stream.chat.WebChatSource.youtubePage = base + "/yt?v=";
            dev.aqua.client.stream.chat.WebChatSource.tiktokPage = base + "/tt?u=%s";
            int before = context.computeOnClient(mc -> Giveaway.get().count(Platform.YOUTUBE));
            context.runOnClient(mc -> {
                LiveChat c = StreamHub.liveChat();
                c.youtubeVia.set(LiveChat.Via.PAGE);
                c.tiktok.set("@someone");
                c.set(Platform.YOUTUBE, true);
                c.set(Platform.TIKTOK, true);
            });
            waitUntil("viewers join through YouTube's chat page", () -> Giveaway.get().count(Platform.YOUTUBE) == before + 150);
            context.runOnClient(mc -> System.out.println("[Aqua] YouTube entries: " + (Giveaway.get().count(Platform.YOUTUBE) - before) + " of 150"));
            is(context.computeOnClient(mc -> Giveaway.get().entries().stream().noneMatch(e -> e.name().equals("Before") || e.name().equals("Boss"))), "older rows and the owner do not count on the page either");
            waitUntil("a viewer joins through a TikTok page", () -> Giveaway.get().count(Platform.TIKTOK) == 1);
        } finally {
            context.runOnClient(mc -> {
                StreamHub.liveChat().set(Platform.YOUTUBE, false);
                StreamHub.liveChat().set(Platform.TIKTOK, false);
                StreamHub.liveChat().youtubeVia.set(LiveChat.Via.API);
            });
            dev.aqua.client.stream.chat.WebChatSource.youtubePage = "https://www.youtube.com/live_chat?is_popout=1&v=";
            dev.aqua.client.stream.chat.WebChatSource.tiktokPage = "https://www.tiktok.com/@%s/live";
            dev.aqua.client.web.WebAddress.forgetLoopback(web.getAddress().getPort());
            web.stop(0);
        }
    }

    private static void html(com.sun.net.httpserver.HttpExchange ex, String body) throws java.io.IOException {
        byte[] b = ("<!doctype html><meta charset=utf-8><title>chat</title>" + body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html");
        ex.sendResponseHeaders(200, b.length);
        ex.getResponseBody().write(b);
        ex.close();
    }

    private static String yt(String id, String user, String name, String text) {
        return "{\"id\":\"" + id + "\",\"snippet\":{\"displayMessage\":\"" + text + "\"},\"authorDetails\":{\"channelId\":\"" + user + "\",\"displayName\":\"" + name + "\"}}";
    }

    private void minecraft() {
        context.runOnClient(mc -> {
            StreamHub.giveaway().skipHost.set(false);
            StreamHub.liveChat().set(Platform.MINECRAFT, true);
        });
        ticks(20);
        context.runOnClient(mc -> mc.getNetworkHandler().sendChatMessage("!join"));
        waitUntil("a player joins from game chat", () -> Giveaway.get().count(Platform.MINECRAFT) == 1);
        context.runOnClient(mc -> {
            StreamHub.giveaway().skipHost.set(true);
            StreamHub.liveChat().set(Platform.MINECRAFT, false);
        });
    }

    private void drawing() throws Exception {
        command("give @a minecraft:diamond_sword");
        ticks(5);
        context.runOnClient(mc -> StreamHub.giveaway().openStudio());
        ticks(10);
        click("pick");
        ticks(4);
        shot("giveaway_pick_item");
        click("slot.0");
        is(context.computeOnClient(mc -> !Giveaway.get().prize.item.isEmpty() && !mc.player.getInventory().getStack(0).isEmpty()), "the prize is a copy of the item");
        ticks(10);
        shot("giveaway_studio_running");
        click("page.people");
        ticks(4);
        type("add", "Typed Name");
        click("addgo");
        is(context.computeOnClient(mc -> Giveaway.get().count(Platform.MANUAL)) == 1, "a name can be added by hand");
        type("search", "maya");
        int n = count();
        click("remove.Maya");
        is(count() == n - 1, "and taken out");
        irc.say("7", "Maya", "!join");
        ticks(12);
        is(count() == n - 1, "someone removed cannot come back from chat");
        type("search", "viewer_1");
        ticks(4);
        shot("giveaway_studio_people");
        click("page.draw");
        ticks(30);
        shot("giveaway_studio_draw");
        click("page.giveaway");
        ticks(5);
        click("end");
        is(state() == Giveaway.State.CLOSED, "End closes entries");
        ticks(3);
        click("draw");
        is(context.computeOnClient(mc -> mc.currentScreen instanceof DrawScreen && ShowRunner.get().active()), "the draw plays on the glass screen");
        Giveaway.Draw first = context.computeOnClient(mc -> Giveaway.get().lastDraw());
        is(first != null && first.count() == n - 1, "drawn from everyone in the list");
        click("skip");
        ticks(60);
        shot("giveaway_winner_card");
        click("redraw");
        Giveaway.Draw second = context.computeOnClient(mc -> Giveaway.get().lastDraw());
        is(!second.winner().key().equals(first.winner().key()) && second.count() == n - 2, "a redraw picks someone else");
        is(context.computeOnClient(mc -> Giveaway.get().draws().get(0).replaced()), "the first winner is marked as replaced");
        click("skip");
        ticks(50);
        click("done");
        ticks(12);
        click("new");
        is(state() == Giveaway.State.SETUP && count() == 0, "a new giveaway starts empty");
        click("page.history");
        ticks(6);
        shot("giveaway_studio_history");
        is(context.computeOnClient(mc -> Giveaway.get().history().get(0).draws().size()) == 2, "the history has both draws");
        StreamFiles.flush();
        is(Files.size(StreamFiles.dir().resolve("giveaway_history.json")) > 100, "the history is saved");
        fairness();
        context.runOnClient(mc -> mc.setScreen(null));
    }

    /** 6,000 draws among 6 people: each should win close to 1,000 times. */
    private void fairness() {
        Map<String, Integer> wins = context.computeOnClient(mc -> {
            Giveaway g = Giveaway.get();
            Map<String, Integer> w = new HashMap<>();
            for (int i = 0; i < 6; i++) {
                g.addByHand("P" + i);
            }
            for (int i = 0; i < 6000; i++) {
                w.merge(Giveaway.pick(g.pool()).winner().name(), 1, Integer::sum);
            }
            g.clearEntries();
            return w;
        });
        is(wins.size() == 6 && wins.values().stream().allMatch(v -> v > 850 && v < 1150), "the draw is even: " + wins);
    }

    // ------------------------------------------------------------------ the animations

    private void people(int n) {
        context.runOnClient(mc -> {
            Giveaway g = Giveaway.get();
            g.reset();
            String[] names = {"Maya", "Leo", "PixelPia", "Tomás", "Noor", "Finn", "Ava_9", "Kenji", "Zoe", "Otto", "Lina", "MrBricks", "Sofia", "Jonas", "Iris", "Theo", "Mango", "Ella"};
            Platform[] p = {Platform.TWITCH, Platform.YOUTUBE, Platform.TIKTOK, Platform.MINECRAFT};
            for (int i = 0; i < n; i++) {
                String s = names[i % names.length] + (i < names.length ? "" : "_" + i);
                g.add(new dev.aqua.client.stream.giveaway.Entry(p[i % 4], s.toLowerCase(Locale.ROOT), s, System.currentTimeMillis()));
            }
        });
    }

    private void play(ShowMode mode, ShowPlace place) {
        context.runOnClient(mc -> {
            StreamHub.giveaway().mode.set(mode);
            ShowRunner.get().stop();
            if (!StreamHub.giveaway().drawWinner(false, place)) {
                throw new IllegalStateException("nobody to draw");
            }
        });
    }

    private void at(float seconds, String name) {
        context.runOnClient(mc -> {
            ShowRunner.get().seek(seconds);
            ShowRunner.get().freeze(true);
        });
        ticks(8);
        shot(name);
        context.runOnClient(mc -> ShowRunner.get().freeze(false));
    }

    private static final Map<ShowMode, float[]> MOMENTS = new HashMap<>();

    static {
        MOMENTS.put(ShowMode.WHEEL, new float[]{3f, 7.6f, 10.6f});
        MOMENTS.put(ShowMode.CARDS, new float[]{1.7f, 4.4f, 8.2f, 13f});
        MOMENTS.put(ShowMode.CASSEROLE, new float[]{2f, 4f, 5.9f, 9.4f, 12f, 13.5f});
        MOMENTS.put(ShowMode.REEL, new float[]{4f, 10.5f});
        MOMENTS.put(ShowMode.MARBLES, new float[]{1.2f, 6.2f, 14.5f});
        MOMENTS.put(ShowMode.BATTLE, new float[]{3.2f, 13f});
        MOMENTS.put(ShowMode.CHEST, new float[]{2.5f, 7f, 11.8f});
        MOMENTS.put(ShowMode.FISHING, new float[]{2.2f, 4.7f, 12f});
    }

    private void shows() {
        String only = System.getenv("AQUA_SHOWS");
        for (ShowMode m : ShowMode.values()) {
            if (only != null && !only.isBlank() && !only.contains(m.name())) {
                continue;
            }
            people(18);
            play(m, ShowPlace.GLASS);
            int i = 0;
            for (float t : MOMENTS.get(m)) {
                at(t, "giveaway_" + m.name().toLowerCase(Locale.ROOT) + "_" + ++i);
            }
            is(context.computeOnClient(mc -> ShowRunner.get().revealed() && ShowRunner.get().draw().winner().equals(Giveaway.get().lastDraw().winner())),
                    m + " ends on the winner that was drawn");
        }
        context.runOnClient(mc -> mc.setScreen(null));
        ticks(3);
        is(!context.computeOnClient(mc -> ShowRunner.get().active()), "closing the screen ends the show");
        if (only != null && !only.isBlank()) {
            return;
        }
        people(5000);
        play(ShowMode.WHEEL, ShowPlace.OVERLAY);
        at(4f, "giveaway_overlay_5000");
        is(context.computeOnClient(mc -> mc.currentScreen == null), "the overlay leaves the game in the player's hands");
        play(ShowMode.CASSEROLE, ShowPlace.WORLD);
        at(12f, "giveaway_world");
        context.runOnClient(mc -> ShowRunner.get().stop());
        context.getInput().resizeWindow(854, 480);
        ticks(5);
        for (ShowMode m : ShowMode.values()) {
            people(40);
            play(m, ShowPlace.GLASS);
            float[] t = MOMENTS.get(m);
            at(t[t.length - 2], "giveaway_small_" + m.name().toLowerCase(Locale.ROOT));
        }
        context.runOnClient(mc -> StreamHub.giveaway().openStudio());
        ticks(12);
        shot("giveaway_small_studio");
        context.runOnClient(mc -> mc.setScreen(null));
        context.getInput().resizeWindow(1280, 720);
        ticks(5);
    }
}
