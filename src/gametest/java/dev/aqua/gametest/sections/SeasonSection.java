package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.AquaTitleScreen;
import dev.aqua.client.season.ChristmasRadio;
import dev.aqua.client.season.Bells;
import dev.aqua.client.season.Christmas;
import dev.aqua.client.season.NewYear;
import dev.aqua.client.season.SeasonModule;
import dev.aqua.client.season.Seasons;
import net.minecraft.client.option.Perspective;
import org.lwjgl.glfw.GLFW;

import java.time.LocalDateTime;

/** The seasons: suggested when their time comes, decorating menus, the title screen, the HUD, the world and your player. */
@SuppressWarnings("UnstableApiUsage")
public final class SeasonSection extends Section {
    /** A day in no season, on which the other sections run. */
    public static final java.util.function.Supplier<LocalDateTime> QUIET = () -> LocalDateTime.of(2031, 11, 5, 12, 0);

    private boolean planetShown() {
        return context.computeOnClient(mc -> {
            var s = (dev.aqua.client.design.menu.MenuScreen) mc.currentScreen;
            return s.control("planet.CHRISTMAS") != null;
        });
    }

    /** What belongs to Christmas alone: its place in the menu, snow on the cards, hats and the radio. */
    private void planet() {
        date("2031-11-20T20:30:00");
        context.setScreen(() -> new dev.aqua.client.design.menu.MenuScreen(null));
        ticks(30);
        check(!planetShown(), "In November the menu has no Christmas planet");
        context.setScreen(() -> null);
        date("2031-12-14T20:30:00");
        context.setScreen(() -> new dev.aqua.client.design.menu.MenuScreen(null));
        ticks(30);
        check(planetShown(), "In December it has one");
        check(context.computeOnClient(mc -> Seasons.christmasCountdown()).equals("11 days until Christmas"), "It counts the days");
        context.runOnClient(mc -> ((dev.aqua.client.design.menu.MenuScreen) mc.currentScreen).openTab(dev.aqua.client.design.menu.Tab.CHRISTMAS));
        ticks(60);
        shot("xmas_page");
        context.runOnClient(mc -> ((dev.aqua.client.design.menu.MenuScreen) mc.currentScreen).showOrbit());
        ticks(200);
        shot("xmas_orbit");
        title(60);
        check(context.computeOnClient(mc -> dev.aqua.client.gui.home.TitleWorld.place().name()).equals("WINTER"), "The title screen's world is the winter one");
        ticks(160);
        shot("xmas_title");
        context.setScreen(() -> null);
        command("time set 6000");
        command("tp @a 0 -60 0 0 0");
        command("item replace entity @a armor.head with air");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
        enable("christmas_hat", true);
        long hats = context.computeOnClient(mc -> Seasons.hatsDrawn());
        for (String s : new String[]{"SANTA", "ELF", "FROST", "REINDEER", "BEANIE"}) {
            set("christmas_hat", "style", "\"" + s + "\"");
            ticks(8);
            shot("xmas_hat_" + s.toLowerCase(java.util.Locale.ROOT));
        }
        check(context.computeOnClient(mc -> Seasons.hatsDrawn()) > hats, "The Christmas hats are worn");
        enable("christmas_hat", false);
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        check(dev.aqua.client.music.RadioStream.title("StreamTitle='A - B's C';StreamUrl='';").equals("A - B's C"), "The radio reads the song's name");
        enable("christmas_radio", true);
        dev.aqua.client.music.RadioStream r = null;
        for (int i = 0; i < 60 && (r == null || r.heard() < 100_000); i++) {
            ticks(10);
            r = context.computeOnClient(mc -> Aqua.modules().get(ChristmasRadio.class).stream());
        }
        String name = r == null ? "" : r.title();
        check(r != null && r.heard() >= 100_000, "The radio plays (" + (r == null ? "no stream" : r.state() + ", " + r.heard() + " samples") + ")");
        check(!name.isEmpty(), "It knows the song: " + name);
        shot("xmas_radio");
        enable("christmas_radio", false);
        ticks(5);
        check(context.computeOnClient(mc -> Aqua.modules().get(ChristmasRadio.class).stream()) == null, "Switched off, it is silent");
    }

    private void date(String iso) {
        LocalDateTime t = LocalDateTime.parse(iso);
        long from = System.nanoTime();
        context.runOnClient(mc -> Seasons.setClock(() -> t.plusNanos(System.nanoTime() - from)));
    }

    private void title(int ticks) {
        context.setScreen(AquaTitleScreen::new);
        ticks(ticks);
    }

    private float[] control(String id) {
        return context.computeOnClient(mc -> mc.currentScreen instanceof AquaTitleScreen t ? t.controlCenter(id) : null);
    }

    private void press(String id) {
        float[] p = control(id);
        check(p != null, "The title screen shows '" + id + "'");
        double scale = context.computeOnClient(mc -> (double) mc.getWindow().getScaleFactor());
        context.getInput().setCursorPos(p[0] * scale, p[1] * scale);
        ticks(3);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(3);
    }

    private boolean on(String id) {
        return context.computeOnClient(mc -> Aqua.modules().byId(id).isEnabled());
    }

    private String countdown() {
        return context.computeOnClient(mc -> String.valueOf(Seasons.countdown()));
    }

    @Override
    protected void run() {
        int before = problems();
        context.getInput().resizeWindow(1280, 720);
        for (String id : new String[]{"christmas", "halloween", "new_year"}) {
            enable(id, false);
        }
        try {
            suggestions();
            planet();
            christmas();
            others();
        } finally {
            context.runOnClient(mc -> {
                Seasons.setClock(QUIET);
                Bells.stop();
                Seasons.all().forEach(s -> s.setEnabled(false, false));
                mc.options.setPerspective(Perspective.FIRST_PERSON);
                mc.setScreen(null);
            });
            ticks(3);
        }
        noProblemsSince(before, "Seasons");
    }

    private void suggestions() {
        date("2030-07-10T12:00:00");
        title(25);
        check(control("season_yes") == null, "No season is suggested in July");
        date("2030-12-09T12:00:00");
        ticks(5);
        shot("season_suggestion");
        press("season_no");
        check(!on("christmas") && control("season_yes") == null, "Not now hides the suggestion and leaves Christmas off");
        title(20);
        check(control("season_yes") == null, "It is not suggested twice in a year");
        date("2031-12-20T12:00:00");
        ticks(5);
        press("season_yes");
        check(on("christmas"), "Turn on switches Christmas on");
        check(countdown().equals("5 days until Christmas"), "Five days before: " + countdown());
        date("2031-12-24T23:59:00");
        check(countdown().equals("1 day until Christmas"), "The day before: " + countdown());
        date("2031-12-25T08:00:00");
        check(countdown().equals("It's Christmas today"), "On the day: " + countdown());
        date("2031-12-26T08:00:00");
        check(countdown().equals("Christmas time until 7 January"), "The day after: " + countdown());
        // Once made, a choice is not asked about again while the season is on.
        check(control("season_yes") == null, "Nothing is suggested while the season is on");
    }

    /** The tree stands on its trunk: above the snow, most of the column it fills is dark green. */
    private void treeStands() {
        try {
            var img = javax.imageio.ImageIO.read(context.takeScreenshot("season_tree").toFile());
            int w = img.getWidth(), h = img.getHeight(), band = w * 8 / 100;
            int[] column = new int[w];
            for (int y = h * 20 / 100; y < h * 40 / 100; y++) {
                for (int x = w / 2; x < w; x++) {
                    int c = img.getRGB(x, y), r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
                    column[x] += g > b + 2 && g > r - 14 ? 1 : 0;
                }
            }
            // The camera drifts, so the tree is looked for: other scenes reach 13% at most.
            float part = 0;
            for (int x = w / 2; x + band < w; x += 8) {
                part = Math.max(part, java.util.Arrays.stream(column, x, x + band).sum() / (h * 0.20f * band));
            }
            check(part > 0.35f, String.format("The Christmas tree stands upright (%.0f%% green)", part * 100));
        } catch (java.io.IOException e) {
            throw new AssertionError("Screenshot could not be read", e);
        }
    }

    private void christmas() {
        date("2031-12-20T20:30:00");
        set("christmas", "sound", "\"CHIME\"");
        long hats = context.computeOnClient(mc -> Seasons.hatsDrawn());
        title(40);
        check(context.computeOnClient(mc -> Seasons.hatsDrawn()) > hats, "The character on the title screen wears the Santa hat");
        shot("season_christmas_title");
        treeStands();
        double[] cost = TitleSection.cost(context);
        check(cost[1] < 170, String.format("Christmas title: build %.2f ms, %.0f elements, %.0f draws, frame %.1f ms", cost[0], cost[1], cost[2], cost[3]));
        for (int[] c : new int[][]{{1920, 1080}, {854, 480}, {800, 600}}) {
            context.getInput().resizeWindow(c[0], c[1]);
            ticks(12);
            shot("season_christmas_title_" + c[0] + "x" + c[1]);
        }
        context.getInput().resizeWindow(1280, 720);
        ticks(5);

        short[] pcm = context.computeOnClient(mc -> Bells.tune()).join();
        int peak = 0;
        long sum = 0;
        for (short v : pcm) {
            peak = Math.max(peak, Math.abs(v));
            sum += Math.abs(v);
        }
        check(peak > 6000 && peak < 27000 && sum / pcm.length > 300, "Jingle Bells is computed: " + pcm.length / 44100 + " s, peak " + peak + ", mean " + sum / pcm.length);
        context.runOnClient(mc -> Bells.jingle(0.3f));
        ticks(5);
        context.runOnClient(mc -> Bells.stop());

        // In the world: snow under the open sky only, lights, caps and the hat.
        command("time set 13000");
        command("tp @a 0 -60 0 0 0");
        command("fill -4 -60 -4 4 -50 4 air");
        context.setScreen(() -> null);
        context.runOnClient(mc -> {
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            Aqua.modules().byId("clock").setEnabled(true, false);
        });
        ticks(20);
        int open = context.computeOnClient(mc -> Aqua.modules().get(Christmas.class).worldFlakes());
        check(open > 60, "Snow falls in the world (" + open + " flakes)");
        shot("season_christmas_world");
        set("christmas", "lights", "\"BOTH\"");
        ticks(3);
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        ticks(5);
        shot("season_christmas_hotbar");
        set("christmas", "lights", "\"TOP\"");
        command("fill -20 -52 -20 20 -52 20 stone");
        ticks(15);
        int roof = context.computeOnClient(mc -> Aqua.modules().get(Christmas.class).worldFlakes());
        check(roof < open / 2, "It does not snow under a roof (" + roof + " flakes)");
        command("fill -20 -52 -20 20 -52 20 air");
        set("christmas", "world_snow", "false");
        ticks(5);
        check(context.computeOnClient(mc -> Aqua.modules().get(Christmas.class).worldFlakes()) == 0, "Snow in the world can be switched off");
        set("christmas", "world_snow", "true");
        context.setScreen(() -> new net.minecraft.client.gui.screen.option.OptionsScreen(null, net.minecraft.client.MinecraftClient.getInstance().options));
        ticks(8);
        shot("season_christmas_options");
        context.setScreen(() -> null);
    }

    private void others() {
        enable("halloween", true);
        date("2031-10-30T19:00:00");
        String active = context.computeOnClient(mc -> ((SeasonModule) Seasons.active()).id());
        check(active.equals("halloween"), "With two seasons on, the nearest decorates (" + active + ")");
        title(40);
        shot("season_halloween_title");
        enable("halloween", false);
        enable("christmas", false);
        enable("new_year", true);
        date("2031-12-31T22:00:00");
        title(5);
        check(countdown().matches("(1:59:5\\d|2:00:00) until New Year"), "The last day counts hours: " + countdown());
        ticks(45);
        shot("season_new_year_title");
        context.setScreen(() -> null);
        command("tp @a 0 -60 0 0 -30");
        ticks(5);
        check(context.computeOnClient(mc -> Aqua.modules().get(NewYear.class).worldSparks()) == 0, "No fireworks in the sky before midnight");
        date("2031-12-31T23:59:52");
        ticks(5);
        shot("season_new_year_count");
        date("2032-01-01T00:00:02");
        ticks(25);
        int sparks = context.computeOnClient(mc -> Aqua.modules().get(NewYear.class).worldSparks());
        check(sparks > 20, "Fireworks at midnight (" + sparks + " sparks)");
        shot("season_new_year_midnight");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
        command("tp @a 0 -60 0 0 0");
        ticks(10);
        shot("season_new_year_hat");
        enable("season_countdown", true);
        ticks(5);
        shot("season_countdown_widget");
        enable("season_countdown", false);
    }
}
