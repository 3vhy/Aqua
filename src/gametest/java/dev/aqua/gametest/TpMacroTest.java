package dev.aqua.gametest;

import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.aqua.client.Aqua;
import dev.aqua.client.design.menu.MenuScreen;
import dev.aqua.client.design.menu.Tab;
import dev.aqua.client.hud.TpCountdown;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.module.qol.TpMacro;
import dev.aqua.client.notify.Notification;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.client.util.InputUtil;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TP Macro, end to end (AQUA_TEST_ONLY=tp_macro). The integrated server gets stand-in /tpa and
 * /tpahere commands that answer the way teleport plugins do (request sent, a cooldown, a spam
 * warning, no permission); acceptances and refusals arrive later as server messages to the player.
 * Every setting is tried, the replies are read through the real chat pipeline, and the counts on the
 * server side are compared with what the macro says it sent. Results go to aqua-tp-macro.md.
 */
@SuppressWarnings("UnstableApiUsage")
final class TpMacroTest {
    private TpMacroTest() {}

    /** How the stand-in commands answer. */
    enum Mode { SENT, COOLDOWN, SPAM, PERM, SILENT, DISABLED }

    static volatile Mode mode = Mode.SENT;
    /** "tpa Name" → how many times the server ran it. */
    static final Map<String, Integer> calls = new ConcurrentHashMap<>();
    /** When the server last ran each command. */
    static final Map<String, Long> times = new ConcurrentHashMap<>();
    private static final List<String> results = Collections.synchronizedList(new ArrayList<>());
    private static Path out;
    private static boolean registered;

    /** Adds the stand-in teleport commands; must run before the test world is created. */
    static void registerFakeCommands() {
        if (registered) {
            return;
        }
        registered = true;
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
            for (String c : new String[]{"tpa", "tpahere"}) {
                dispatcher.register(CommandManager.literal(c).then(CommandManager.argument("name", StringArgumentType.word()).executes(ctx -> {
                    String n = StringArgumentType.getString(ctx, "name");
                    times.put(c + " " + n, System.currentTimeMillis());
                    calls.merge(c + " " + n, 1, Integer::sum);
                    Text reply = switch (mode) {
                        case SENT -> Text.literal("Teleport request sent to " + n + ".");
                        case COOLDOWN -> Text.literal("Error: You must wait 7 seconds before using /" + c + " again.");
                        case SPAM -> Text.literal("Please do not spam commands.");
                        case PERM -> Text.literal("You do not have permission to use this command.");
                        case SILENT -> null;
                        // The exact wording from a player's server (reported with a screenshot).
                        case DISABLED -> Text.literal("User disabled " + c + " requests");
                    };
                    if (reply != null) {
                        ctx.getSource().sendFeedback(() -> reply, false);
                    }
                    return 1;
                })));
            }
        });
    }

    private static void check(boolean ok, String what) {
        results.add((ok ? "PASS  " : "FAIL  ") + what);
        System.out.println("[AquaTest] " + (ok ? "PASS " : "FAIL ") + what);
        flush();
    }

    private static void note(String what) {
        results.add("NOTE  " + what);
        System.out.println("[AquaTest] NOTE " + what);
        flush();
    }

    private static void flush() {
        if (out == null) {
            return;
        }
        try {
            StringBuilder sb = new StringBuilder("# TP Macro in-game test\n\n```\n");
            for (String r : results) {
                sb.append(r).append('\n');
            }
            sb.append("```\n");
            Files.writeString(out, sb.toString(), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static int count(String key) {
        return calls.getOrDefault(key, 0);
    }

    private static TpMacro tp() {
        return Aqua.modules().get(TpMacro.class);
    }

    /** Fires the next command now and waits for the server's answer to come back. */
    private static void fire(ClientGameTestContext context) {
        context.runOnClient(mc -> tp().fireNowForTest());
        context.waitTicks(8);
    }

    /** A system message from the server to the player, as a plugin's answer would arrive. */
    private static void serverSays(TestSingleplayerContext sp, String text) {
        sp.getServer().runOnServer(s -> {
            for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
                p.sendMessage(Text.literal(text));
            }
        });
    }

    /** A fresh module: defaults, off, nothing in the list, short delay for the test. */
    private static void fresh(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.setEnabled(false, false);
            m.resetToDefaults();
            m.setEnabled(false, false);
            // A long Delay: only fire() sends, unless a check tests the timer itself.
            m.delay().set(30.0);
            m.sentLog().clear();
        });
        calls.clear();
        mode = Mode.SENT;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext sp, Path stateDir) {
        out = stateDir.resolve("aqua-tp-macro.md");
        results.clear();
        int problemsBefore = context.computeOnClient(mc -> Problems.count());
        String me = context.computeOnClient(mc -> mc.player.getGameProfile().name());
        note("Player name in the test world: " + me);

        // ---------------------------------------------------------------- registration
        boolean joinedSeen = context.computeOnClient(mc -> tp() != null && tp().connected());
        check(context.computeOnClient(mc -> {
            Module m = Aqua.modules().byId("tp_macro");
            return m instanceof TpMacro && m.name().equals("TP Macro") && m.category() == Category.UTILITY;
        }), "TP Macro is registered under Utility with id tp_macro");
        check(joinedSeen, "Joining the world reached TP Macro (join hook wired)");
        check(context.computeOnClient(mc -> {
            int n = 0;
            for (Module m : Aqua.modules().all()) {
                if (m.category() == Category.UTILITY) {
                    n++;
                }
            }
            return n > 1 && Aqua.modules().byId("chat_macro") != null;
        }), "Other Utility modules are still there (Chat Macro and others)");

        // ---------------------------------------------------------------- defaults
        fresh(context);
        context.runOnClient(mc -> tp().resetToDefaults());
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            return m.command().get() == TpMacro.CommandType.TPA && !m.multi().on() && m.username().get().isEmpty()
                    && m.delay().d() == 10 && m.order().get() == TpMacro.Order.SEQUENTIAL && m.repeat().on()
                    && m.maxRequests().i() == 5 && m.notifications().on() && m.countdown().on() && m.onlineOnly().on()
                    && m.targetList().get().isEmpty() && !m.isEnabled();
        }), "Defaults: /tpa, single target, 10 s, sequential, repeat, max 5, notes and countdown on, off");
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            m.delay().set(0.5);
            boolean low = m.delay().d() >= TpMacro.MIN_DELAY_S;
            m.delay().set(10_000.0);
            boolean high = m.delay().d() <= 300;
            m.maxRequests().set(0.0);
            boolean lowMax = m.maxRequests().i() >= 1;
            m.resetToDefaults();
            return low && high && lowMax;
        }), "Delay cannot go under " + TpMacro.MIN_DELAY_S + " s or over 300 s; Maximum requests is at least 1");
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            List<String> names = new ArrayList<>();
            for (TpMacro.CommandType c : TpMacro.CommandType.values()) {
                names.add(c.displayName());
            }
            return names.equals(List.of("/tp", "/tpa", "/tpahere"));
        }), "Command type offers /tp, /tpa and /tpahere");
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            boolean single = m.username().isVisible() && !m.order().isVisible();
            m.multi().set(true);
            boolean multi = !m.username().isVisible() && m.order().isVisible();
            m.repeat().set(false);
            boolean noMax = !m.maxRequests().isVisible();
            m.resetToDefaults();
            return single && multi && noMax && !m.targetList().isVisible();
        }), "Rows show only when they apply (Username vs Target order, Maximum requests with Repeat)");

        // ---------------------------------------------------------------- server replies
        Object[][] cases = {
                {"Teleport request sent to Steve.", TpMacro.Reply.SENT},
                {"Steve accepted your teleport request.", TpMacro.Reply.ACCEPTED},
                {"Steve has accepted your teleport request", TpMacro.Reply.ACCEPTED},
                {"Teleported Player to Steve", TpMacro.Reply.ACCEPTED},
                {"Teleportation will commence in 3 seconds. Don't move.", TpMacro.Reply.ACCEPTED},
                {"Steve denied your teleport request.", TpMacro.Reply.DECLINED},
                {"Teleport request declined.", TpMacro.Reply.DECLINED},
                {"Time before next teleport: 5 seconds.", TpMacro.Reply.WAIT},
                {"Error: You must wait 1 minute 30 seconds before using this again.", TpMacro.Reply.WAIT},
                {"You're on cooldown for 12s", TpMacro.Reply.WAIT},
                {"Error: Player not found.", TpMacro.Reply.NOT_FOUND},
                {"No player was found", TpMacro.Reply.NOT_FOUND},
                {"Unknown or incomplete command, see below for error", TpMacro.Reply.NO_PERMISSION},
                {"You do not have permission to use this command.", TpMacro.Reply.NO_PERMISSION},
                {"Please do not spam commands.", TpMacro.Reply.SPAM},
                {"Steve has teleportation disabled.", TpMacro.Reply.BLOCKED},
                {"Your teleport request to Steve has timed out.", TpMacro.Reply.EXPIRED},
                {"<Steve> Alex accepted your teleport request", TpMacro.Reply.NONE},
                {"Welcome to the server!", TpMacro.Reply.NONE},
                {"This request will time out after 120 seconds.", TpMacro.Reply.NONE},
                {"User disabled tpahere requests", TpMacro.Reply.BLOCKED},
                {"User disabled tpa requests", TpMacro.Reply.BLOCKED},
                {"Steve has disabled teleport requests.", TpMacro.Reply.BLOCKED},
                {"Steve has tpa requests toggled off", TpMacro.Reply.BLOCKED},
                {"Steve is not accepting teleport requests right now", TpMacro.Reply.BLOCKED},
                {"You cannot send teleport requests to this player.", TpMacro.Reply.BLOCKED},
                {"Teleport requests are disabled for Steve", TpMacro.Reply.BLOCKED},
        };
        int ok = 0;
        List<String> wrong = new ArrayList<>();
        for (Object[] c : cases) {
            TpMacro.Parsed p = TpMacro.classify((String) c[0]);
            if (p.reply() == c[1]) {
                ok++;
            } else {
                wrong.add("\"" + c[0] + "\" → " + p.reply() + " (wanted " + c[1] + ")");
            }
        }
        check(wrong.isEmpty(), "Server replies understood: " + ok + "/" + cases.length + (wrong.isEmpty() ? "" : " " + wrong));
        long w1 = TpMacro.classify("Error: You must wait 1 minute 30 seconds before using this again.").waitMs();
        long w2 = TpMacro.classify("Time before next teleport: 5 seconds.").waitMs();
        check(w1 == 90_000 && w2 == 5_000, "Cooldown lengths read from replies (1 min 30 s = " + w1 + " ms, 5 s = " + w2 + " ms)");

        // ---------------------------------------------------------------- target list
        fresh(context);
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            return m.addTarget("Alice") && !m.addTarget("alice") && !m.addTarget("ALICE ") && !m.addTarget("bad name!")
                    && !m.addTarget("") && !m.addTarget("averyveryverylongname") && m.addTarget(".BedrockSteve") && m.addTarget("Bob")
                    && m.targetList().get().equals(List.of("Alice", ".BedrockSteve", "Bob"));
        }), "Add: names checked, duplicates refused in any letter case, Bedrock names (.Name) allowed");
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            return m.addProblem("alice") != null && m.addProblem("alice").contains("already")
                    && m.addProblem("no spaces") != null && m.addProblem("Carol") == null;
        }), "Add explains why a name was refused (already in the list, not a Minecraft name)");
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            return m.renameTarget("Alice", "Alicia") && !m.renameTarget("Alicia", "bob") && !m.renameTarget("Alicia", "x y")
                    && m.renameTarget("Alicia", "ALICIA") && m.targetList().get().get(0).equals("ALICIA");
        }), "Edit: renames in place, refuses a name already in the list or an invalid one");
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            m.multi().set(true);
            boolean off = m.setTargetEnabled("Bob", false) && m.targetList().get().contains("-Bob")
                    && !m.activeNames().contains("Bob") && m.activeNames().contains("ALICIA");
            boolean on = m.setTargetEnabled("bob", true) && m.activeNames().contains("Bob");
            return off && on;
        }), "Each name switches on and off on its own (an off name is skipped)");
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            return m.removeTarget(".bedrocksteve") && !m.removeTarget("Nobody") && m.targetList().get().equals(List.of("ALICIA", "Bob"));
        }), "Remove takes a name out; removing a name not in the list does nothing");
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            m.targetList().fromJson(JsonParser.parseString("[\"Zed\",\"zed\",\"-ZED\",\"bad name\",\"-Kim\"]"));
            return m.targetList().get().equals(List.of("Zed", "-Kim"));
        }), "A saved list with duplicates or bad names loads cleaned (Zed, Kim off)");
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            m.targetList().set(List.of());
            for (int i = 0; i < 40; i++) {
                m.addTarget("Player_" + i);
            }
            boolean full = m.targetList().get().size() == m.targetList().maxEntries() && m.addProblem("Another") != null;
            m.targetList().set(List.of());
            return full;
        }), "The list stops at " + 32 + " names and says it is full");

        // ---------------------------------------------------------------- saving
        boolean saved = context.computeOnClient(mc -> {
            TpMacro m = tp();
            m.targetList().set(List.of("Alice", "-Bob"));
            m.username().set("Steve");
            m.command().set(TpMacro.CommandType.TPAHERE);
            m.order().set(TpMacro.Order.ROUND_ROBIN);
            m.delay().set(7.0);
            m.maxRequests().set(4.0);
            Aqua.config().save();
            try {
                String json = Files.readString(Aqua.config().profileFile(Aqua.config().activeProfile()));
                return json.contains("tp_macro") && json.contains("\"-Bob\"") && json.contains("\"Alice\"") && json.contains("TPAHERE")
                        && json.contains("ROUND_ROBIN");
            } catch (Exception e) {
                return false;
            }
        });
        check(saved, "Names and settings are written to the profile file on save");
        check(context.computeOnClient(mc -> {
            TpMacro m = tp();
            String text = m.exportConfig();
            m.resetToDefaults();
            boolean cleared = m.targetList().get().isEmpty();
            boolean back = m.importConfig(text) && m.targetList().get().equals(List.of("Alice", "-Bob")) && m.delay().d() == 7
                    && m.username().get().equals("Steve") && m.command().get() == TpMacro.CommandType.TPAHERE && m.maxRequests().i() == 4;
            return cleared && back;
        }), "Settings copy and paste back exactly (names, on/off, delay, command, limit)");

        // ---------------------------------------------------------------- single target, accepted
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.delay().set(5.0);
            m.setEnabled(true, false);
        });
        for (int i = 0; i < 60 && count("tpa " + me) < 1; i++) {
            context.waitTicks(5);
        }
        long firstAt = times.getOrDefault("tpa " + me, 0L);
        check(count("tpa " + me) == 1 && ("/tpa " + me).equals(context.computeOnClient(mc -> tp().lastCommand())),
                "Turning it on sends /tpa " + me + " (server ran it " + count("tpa " + me) + " time)");
        Notification n1 = context.computeOnClient(mc -> Aqua.notifications().current());
        check(n1 != null && n1.title.equals("TP Macro") && n1.message.startsWith("Sent /tpa to " + me),
                "Notification for the request (\"" + (n1 == null ? "none" : n1.message) + "\")");
        check(context.computeOnClient(mc -> {
            TpMacro.Target t = tp().peekTarget(me);
            return t != null && t.status == TpMacro.Status.SENT && t.sent == 1;
        }), "The player is marked waiting for an answer, 1 request");
        check(context.computeOnClient(mc -> TpCountdown.wanted(tp()) && tp().msUntilNext() > 0 && tp().msUntilNext() <= 5000),
                "Countdown shows the time to the next command (" + context.computeOnClient(mc -> tp().msUntilNext()) + " ms)");
        context.setScreen(() -> null);
        context.waitTicks(4);
        context.takeScreenshot("tp_01_countdown");
        for (int i = 0; i < 120 && count("tpa " + me) < 2; i++) {
            context.waitTicks(5);
        }
        long gap = times.getOrDefault("tpa " + me, 0L) - firstAt;
        check(count("tpa " + me) == 2 && gap >= 4500, "Repeat asks again after the 5 s Delay while there is no answer ("
                + count("tpa " + me) + " sent, " + gap + " ms apart)");
        context.runOnClient(mc -> tp().delay().set(30.0));
        serverSays(sp, me + " accepted your teleport request.");
        context.waitTicks(10);
        check(context.computeOnClient(mc -> tp().peekTarget(me).status == TpMacro.Status.ACCEPTED),
                "\"" + me + " accepted your teleport request.\" marks them accepted");
        fire(context);
        fire(context);
        check(count("tpa " + me) == 2, "No more requests after they accepted (" + count("tpa " + me) + " in all)");
        check(context.computeOnClient(mc -> tp().statusLine().startsWith("Finished") && !TpCountdown.wanted(tp())),
                "Status says finished and the countdown hides (" + context.computeOnClient(mc -> tp().statusLine()) + ")");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- multi, declined, online only
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.multi().set(true);
            m.targetList().set(List.of(me, "Ghost"));
            m.maxRequests().set(3.0);
            m.setEnabled(true, false);
        });
        context.waitTicks(40);
        check(count("tpa " + me) == 1 && count("tpa Ghost") == 0,
                "Only players online: " + me + " asked, Ghost (not in the tab list) skipped");
        check(context.computeOnClient(mc -> tp().peekTarget("Ghost") != null && tp().peekTarget("Ghost").status == TpMacro.Status.OFFLINE),
                "Ghost is shown as not online");
        serverSays(sp, me + " denied your teleport request.");
        context.waitTicks(10);
        check(context.computeOnClient(mc -> tp().peekTarget(me).status == TpMacro.Status.DECLINED),
                "\"" + me + " denied your teleport request.\" marks them declined");
        fire(context);
        fire(context);
        check(count("tpa " + me) == 1 && count("tpa Ghost") == 0, "No more requests after a refusal (" + count("tpa " + me) + " in all)");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- target order
        String[] names = {"Ana", "Ben", "Cat"};
        for (TpMacro.Order o : TpMacro.Order.values()) {
            fresh(context);
            context.runOnClient(mc -> {
                TpMacro m = tp();
                m.multi().set(true);
                m.onlineOnly().set(false);
                m.targetList().set(List.of(names));
                m.order().set(o);
                m.maxRequests().set(2.0);
                m.setEnabled(true, false);
                m.sentLog().clear();
            });
            for (int i = 0; i < 7; i++) {
                fire(context);
            }
            List<String> log = context.computeOnClient(mc -> new ArrayList<>(tp().sentLog()));
            List<String> who = new ArrayList<>();
            for (String s : log) {
                who.add(s.substring(s.indexOf(' ') + 1));
            }
            int server = count("tpa Ana") + count("tpa Ben") + count("tpa Cat");
            boolean good = switch (o) {
                case SEQUENTIAL -> who.equals(List.of("Ana", "Ana", "Ben", "Ben", "Cat", "Cat"));
                case ROUND_ROBIN -> who.equals(List.of("Ana", "Ben", "Cat", "Ana", "Ben", "Cat"));
                case RANDOM -> who.size() == 6 && Collections.frequency(who, "Ana") == 2 && Collections.frequency(who, "Ben") == 2
                        && Collections.frequency(who, "Cat") == 2 && !who.get(0).equals(who.get(1));
            };
            check(good && server == 6, "Order " + o.displayName() + ": " + who + " (server ran " + server + ", limit 2 each, 7th try sent nothing)");
            context.runOnClient(mc -> tp().setEnabled(false, false));
        }

        // ---------------------------------------------------------------- repeat off
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.multi().set(true);
            m.onlineOnly().set(false);
            m.targetList().set(List.of("Ana", "Ben"));
            m.repeat().set(false);
            m.setEnabled(true, false);
        });
        for (int i = 0; i < 4; i++) {
            fire(context);
        }
        check(count("tpa Ana") == 1 && count("tpa Ben") == 1, "Repeat off: one request to each player (Ana " + count("tpa Ana")
                + ", Ben " + count("tpa Ben") + ")");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- max requests, single
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.maxRequests().set(3.0);
            m.setEnabled(true, false);
        });
        for (int i = 0; i < 6; i++) {
            fire(context);
        }
        check(count("tpa " + me) == 3, "Maximum requests 3: stops at 3 (" + count("tpa " + me) + " sent)");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- /tpahere
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.command().set(TpMacro.CommandType.TPAHERE);
            m.setEnabled(true, false);
        });
        fire(context);
        check(count("tpahere " + me) == 1 && count("tpa " + me) == 0, "Command type /tpahere sends /tpahere " + me);
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- vanilla /tp
        // Cheats off (the test world's setting): the server does not offer /tp, so nothing is sent.
        fresh(context);
        boolean offersTp = context.computeOnClient(mc -> tp().serverOffers("tp"));
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.command().set(TpMacro.CommandType.TP);
            m.setEnabled(true, false);
        });
        fire(context);
        context.waitTicks(6);
        if (!offersTp) {
            check(context.computeOnClient(mc -> tp().lastCommand() == null && tp().stopReason() != null && tp().sentLog().isEmpty()),
                    "Cheats off: /tp is not offered, so nothing is sent and the macro stops (" + context.computeOnClient(mc -> tp().stopReason()) + ")");
        } else {
            note("/tp was already offered with cheats off in this world");
        }
        context.runOnClient(mc -> tp().setEnabled(false, false));
        // Cheats on: /tp is offered and runs; the game's "Teleported" reply marks it done.
        sp.getServer().runOnServer(s -> {
            s.getPlayerManager().setCheatsAllowed(true);
            for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
                s.getPlayerManager().sendCommandTree(p);
            }
        });
        context.waitTicks(10);
        fresh(context);
        boolean offersNow = context.computeOnClient(mc -> tp().serverOffers("tp"));
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.command().set(TpMacro.CommandType.TP);
            m.setEnabled(true, false);
        });
        fire(context);
        context.waitTicks(6);
        check(offersNow && context.computeOnClient(mc -> ("/tp " + me).equals(tp().lastCommand()) && tp().stopReason() == null
                        && tp().peekTarget(me).status == TpMacro.Status.ACCEPTED),
                "Cheats on: /tp " + me + " runs and the game's \"Teleported\" reply marks it done ("
                        + context.computeOnClient(mc -> tp().peekTarget(me) == null ? "no state" : tp().peekTarget(me).status.label) + ")");
        fire(context);
        check(context.computeOnClient(mc -> tp().sentLog().size() == 1), "No second /tp once it went through");
        context.runOnClient(mc -> tp().setEnabled(false, false));
        sp.getServer().runOnServer(s -> {
            s.getPlayerManager().setCheatsAllowed(false);
            for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
                s.getPlayerManager().sendCommandTree(p);
            }
        });
        context.waitTicks(10);

        // ---------------------------------------------------------------- server cooldown
        fresh(context);
        mode = Mode.COOLDOWN;
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.delay().set(3.0);
            m.setEnabled(true, false);
        });
        long cdStart = System.currentTimeMillis();
        fire(context);
        long wait = context.computeOnClient(mc -> tp().msUntilNext());
        check(count("tpa " + me) == 1 && wait > 6000 && wait <= 8000,
                "\"You must wait 7 seconds\" pushes the next command back (" + wait + " ms left)");
        check(context.computeOnClient(mc -> tp().peekTarget(me).sent == 0 && tp().peekTarget(me).status == TpMacro.Status.QUEUED),
                "A request refused for cooldown does not count against the limit");
        context.waitTicks(60);
        long cdElapsed = System.currentTimeMillis() - cdStart;
        if (cdElapsed < 7500) {
            check(count("tpa " + me) == 1, "Nothing is sent before the server's cooldown is over (" + cdElapsed + " ms later, Delay 3 s)");
        } else {
            note("Cooldown hold not checked: the game ran too slowly (" + cdElapsed + " ms for 60 ticks)");
        }
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- spam warning
        fresh(context);
        mode = Mode.SPAM;
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.delay().set(3.0);
            m.setEnabled(true, false);
        });
        fire(context);
        float factor = context.computeOnClient(mc -> tp().spamFactor());
        long left = context.computeOnClient(mc -> tp().msUntilNext());
        check(factor == 2f && left > 4500 && left <= 6000, "A spam warning doubles the wait (×" + factor + ", " + left + " ms to the next command)");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- no permission
        fresh(context);
        mode = Mode.PERM;
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.setEnabled(true, false);
        });
        fire(context);
        fire(context);
        fire(context);
        check(count("tpa " + me) == 1 && context.computeOnClient(mc -> tp().stopReason() != null && tp().statusLine().startsWith("Stopped")),
                "\"No permission\" stops the macro after the first try (" + context.computeOnClient(mc -> tp().statusLine()) + ")");
        check(context.computeOnClient(mc -> tp().serverOffers("tpa") && !tp().serverOffers("aqua_no_such_command")),
                "Reads the server's command list: /tpa is offered, a missing command is not");
        context.runOnClient(mc -> tp().onJoin());
        check(context.computeOnClient(mc -> tp().stopReason() == null && tp().msUntilNext() > 0),
                "Joining a server again clears the last server's refusal and tries afresh");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- "User disabled tpahere requests"
        fresh(context);
        mode = Mode.DISABLED;
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.command().set(TpMacro.CommandType.TPAHERE);
            m.setEnabled(true, false);
        });
        fire(context);
        Notification nd = context.computeOnClient(mc -> Aqua.notifications().current());
        check(context.computeOnClient(mc -> tp().peekTarget(me).status == TpMacro.Status.BLOCKED),
                "\"User disabled tpahere requests\" marks the player as not accepting (" + context.computeOnClient(mc -> tp().peekTarget(me).status.label) + ")");
        check(nd != null && nd.message.contains("turned off"), "A note says why (\"" + (nd == null ? "none" : nd.message) + "\")");
        fire(context);
        fire(context);
        fire(context);
        check(count("tpahere " + me) == 1, "No more requests to a player who turned them off (" + count("tpahere " + me) + " sent in all)");
        check(context.computeOnClient(mc -> tp().statusLine().startsWith("Finished: " + me + " has requests turned off") && !TpCountdown.wanted(tp())),
                "Status says why it stopped and the countdown hides (" + context.computeOnClient(mc -> tp().statusLine()) + ")");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- the countdown names the player
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.command().set(TpMacro.CommandType.TPAHERE);
            m.maxRequests().set(1.0);
            m.setEnabled(true, false);
        });
        String before = context.computeOnClient(mc -> TpCountdown.label(tp()));
        check(before != null && before.startsWith("/tpahere " + me + "  ·  "), "The countdown names the command and the player (\"" + before + "\")");
        fire(context);
        String after = context.computeOnClient(mc -> TpCountdown.label(tp()));
        String line = context.computeOnClient(mc -> tp().statusLine());
        check(("Waiting for " + me + " to answer").equals(after) && line.equals("Waiting for " + me + " to answer"),
                "With nothing due it says who it is waiting on, never a bare command (\"" + after + "\")");
        serverSays(sp, "Your teleport request to " + me + " has timed out.");
        context.waitTicks(6);
        fire(context);
        Notification nl = context.computeOnClient(mc -> Aqua.notifications().current());
        check(count("tpahere " + me) == 1 && nl != null && nl.message.contains("no answer after 1 request"),
                "At the limit it stops and says so (\"" + (nl == null ? "none" : nl.message) + "\")");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- no limit
        fresh(context);
        mode = Mode.SILENT;
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.maxRequests().set(m.maxRequests().max());
            m.setEnabled(true, false);
        });
        for (int i = 0; i < 8; i++) {
            fire(context);
        }
        check(context.computeOnClient(mc -> tp().unlimited() && tp().maxRequests().format().equals("No limit")) && count("tpa " + me) == 8,
                "Maximum requests at the top is No limit: keeps asking (" + count("tpa " + me) + " of 8 tries sent)");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- random order names its pick
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.multi().set(true);
            m.onlineOnly().set(false);
            m.targetList().set(List.of(names));
            m.order().set(TpMacro.Order.RANDOM);
            m.maxRequests().set(10.0);
            m.setEnabled(true, false);
            m.sentLog().clear();
        });
        int same = 0;
        List<String> pairs = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String shown = context.computeOnClient(mc -> tp().nextName());
            fire(context);
            String sent = context.computeOnClient(mc -> tp().lastCommand());
            pairs.add(shown + "→" + sent);
            if (sent != null && sent.equals("/tpa " + shown)) {
                same++;
            }
        }
        check(same == 6, "Random order: the countdown shows the player who is then asked (" + pairs + ")");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- command buttons
        check(context.computeOnClient(mc -> !tp().command().isVisible()),
                "Command type is chosen with three buttons in the panel (no stepper row that one click moves)");

        // ---------------------------------------------------------------- disconnect pause
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.repeat().set(true);
            m.maxRequests().set(20.0);
            m.setEnabled(true, false);
            m.onDisconnect();
        });
        fire(context);
        fire(context);
        check(count("tpa " + me) == 0 && context.computeOnClient(mc -> tp().paused() && tp().statusLine().startsWith("Paused")),
                "While disconnected nothing is sent and the status says paused");
        context.runOnClient(mc -> tp().onJoin());
        long resume = context.computeOnClient(mc -> tp().msUntilNext());
        check(!context.computeOnClient(mc -> tp().paused()) && resume >= 5000,
                "On rejoining it resumes after the Delay plus a short grace (" + resume + " ms)");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- turning off stops at once
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.setEnabled(true, false);
            m.setEnabled(false, false);
        });
        boolean cleared = context.computeOnClient(mc -> tp().msUntilNext() == -1 && !TpCountdown.wanted(tp()));
        context.waitTicks(60);
        fire(context);
        check(cleared && count("tpa " + me) == 0, "Turning it off clears the schedule at once: nothing sent afterwards");

        // ---------------------------------------------------------------- notifications and countdown off
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.username().set(me);
            m.notifications().set(false);
            m.countdown().set(false);
            Aqua.notifications().info("Test", "marker");
            m.setEnabled(true, false);
        });
        fire(context);
        Notification n2 = context.computeOnClient(mc -> Aqua.notifications().current());
        check(count("tpa " + me) == 1 && n2 != null && "marker".equals(n2.message),
                "Notifications off: the request is sent without a note");
        check(!context.computeOnClient(mc -> TpCountdown.wanted(tp())), "Countdown off: no countdown on screen");
        context.runOnClient(mc -> tp().setEnabled(false, false));

        // ---------------------------------------------------------------- keybind
        fresh(context);
        int key = context.computeOnClient(mc -> {
            TpMacro m = tp();
            for (int k : new int[]{GLFW.GLFW_KEY_KP_7, GLFW.GLFW_KEY_KP_8, GLFW.GLFW_KEY_KP_9, GLFW.GLFW_KEY_F7, GLFW.GLFW_KEY_F8}) {
                m.bind().set(InputUtil.Type.KEYSYM, k);
                if (Aqua.keybinds().conflicts(m.bind(), m).isEmpty()) {
                    return k;
                }
            }
            return GLFW.GLFW_KEY_KP_7;
        });
        context.setScreen(() -> null);
        context.waitTicks(3);
        context.getInput().pressKey(key);
        context.waitTicks(3);
        boolean onByKey = context.computeOnClient(mc -> tp().isEnabled());
        context.getInput().pressKey(key);
        context.waitTicks(3);
        boolean offByKey = !context.computeOnClient(mc -> tp().isEnabled());
        check(onByKey && offByKey, "Its key turns TP Macro on and off in game");
        context.runOnClient(mc -> tp().bind().clear());

        // ---------------------------------------------------------------- the menu
        fresh(context);
        context.runOnClient(mc -> {
            TpMacro m = tp();
            m.multi().set(true);
            m.onlineOnly().set(false);
            m.targetList().set(List.of(me, "Ana", "-Ben", "Cat"));
            m.setEnabled(true, false);
        });
        fire(context);
        serverSays(sp, me + " accepted your teleport request.");
        context.waitTicks(4);
        fire(context);
        serverSays(sp, "Ana denied your teleport request.");
        context.waitTicks(4);
        fire(context);
        context.setScreen(() -> new MenuScreen(null));
        context.runOnClient(mc -> {
            MenuScreen ms = (MenuScreen) mc.currentScreen;
            ms.openTab(Tab.of(Category.UTILITY));
            ms.openSettings(tp());
        });
        context.waitTicks(30);
        context.takeScreenshot("tp_02_sheet_targets");
        context.runOnClient(mc -> tp().multi().set(false));
        context.waitTicks(15);
        context.takeScreenshot("tp_03_sheet_single");
        context.setScreen(() -> new MenuScreen(null));
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(Tab.of(Category.UTILITY)));
        context.waitTicks(20);
        context.takeScreenshot("tp_04_utility_grid");
        context.setScreen(() -> null);
        context.runOnClient(mc -> tp().setEnabled(false, false));

        int problems = context.computeOnClient(mc -> Problems.count()) - problemsBefore;
        check(problems == 0, "No errors reported while testing TP Macro (" + problems + ")");
        fresh(context);
        long failed = results.stream().filter(r -> r.startsWith("FAIL")).count();
        note(failed == 0 ? "All TP Macro checks passed" : failed + " TP Macro checks failed");
        if (failed > 0) {
            throw new AssertionError(failed + " TP Macro checks failed, see aqua-tp-macro.md");
        }
    }

    /** After the test world is closed: the disconnect really reached TP Macro. */
    static void afterWorldClosed(ClientGameTestContext context) {
        boolean paused = context.computeOnClient(mc -> {
            TpMacro m = tp();
            boolean left = !m.connected();
            m.setEnabled(true, false);
            boolean p = left && m.paused() && m.msUntilNext() == -1;
            m.setEnabled(false, false);
            return p;
        });
        check(paused, "Leaving the world reached TP Macro: it pauses while disconnected (disconnect hook wired)");
    }
}
