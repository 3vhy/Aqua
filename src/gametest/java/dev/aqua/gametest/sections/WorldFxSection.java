package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.WeatherChanger;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.option.CloudRenderMode;

/** The big world effects in a small landscape: weather, mist, haze, cyberspace, chroma, shockwave. */
public final class WorldFxSection extends Section {
    private void on(String id, String... settings) {
        context.runOnClient(mc -> {
            var m = Aqua.modules().byId(id);
            m.resetToDefaults();
            for (int i = 0; i < settings.length; i += 2) {
                setting(id, settings[i]).fromJson(com.google.gson.JsonParser.parseString(settings[i + 1]));
            }
            m.setEnabled(true, false);
        });
    }

    private void off(String id) {
        context.runOnClient(mc -> Aqua.modules().byId(id).setEnabled(false, false));
        ticks(2);
    }

    /** Pixels of fire in the last picture taken. */
    private int fire;

    private double[] middle(String name) {
        fire = 0;
        try {
            var img = javax.imageio.ImageIO.read(context.takeScreenshot(name).toFile());
            double[] s = new double[3];
            int n = 0;
            for (int y = img.getHeight() * 6 / 10; y < img.getHeight() * 9 / 10; y += 5) {
                for (int x = img.getWidth() / 5; x < img.getWidth() * 4 / 5; x += 5) {
                    int c = img.getRGB(x, y);
                    s[0] += c >> 16 & 255;
                    s[1] += c >> 8 & 255;
                    s[2] += c & 255;
                    n++;
                }
            }
            for (int y = img.getHeight() * 41 / 100; y < img.getHeight() * 7 / 10; y += 3) {
                for (int x = img.getWidth() / 5; x < img.getWidth() * 4 / 5; x += 3) {
                    int c = img.getRGB(x, y);
                    fire += (c >> 16 & 255) > 150 && (c >> 8 & 255) > 45 && (c & 255) < 100 && (c >> 16 & 255) - (c >> 8 & 255) > 45 ? 1 : 0;
                }
            }
            for (int i = 0; i < 3; i++) {
                s[i] /= n;
            }
            return s;
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static double far(double[] a, double[] b) {
        return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]);
    }

    private void look(double x, double y, double z, float yaw, float pitch) {
        command("tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
        ticks(6);
    }

    /** Hills in steps, cherry trees, a lake and flowers. */
    private void landscape() {
        command("gamemode creative @a");
        command("time set 6000");
        command("weather clear");
        command("gamerule doMobSpawning false");
        // Whatever an earlier section built here goes first.
        for (int y = -60; y < -36; y += 4) {
            command("fill -40 " + y + " -8 40 " + (y + 3) + " 56 minecraft:air");
        }
        command("fill -40 -61 -8 40 -61 56 minecraft:grass_block");
        for (int i = 0; i < 9; i++) {
            int in = i * 2;
            command("fill " + (-30 + in) + " " + (-60 + i) + " " + (22 + in) + " " + (30 - in) + " " + (-60 + i) + " 52 minecraft:grass_block");
        }
        command("fill -26 -61 12 -10 -61 20 minecraft:water");
        for (String at : new String[]{"-8 -60 18", "9 -60 15", "17 -60 20", "-3 -56 34", "8 -54 37"}) {
            command("place feature minecraft:cherry " + at);
        }
        for (int i = 0; i < 60; i++) {
            command("setblock " + (i * 7 % 31 - 15) + " -60 " + (i * 11 % 19 + 1) + " minecraft:" + new String[]{"pink_petals[flower_amount=4]", "short_grass", "allium", "pink_tulip"}[i % 4] + " keep");
        }
        context.runOnClient(mc -> {
            mc.options.hudHidden = true;
            mc.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);
            mc.options.getViewDistance().setValue(8);
        });
        ticks(30);
    }

    @Override
    protected void run() {
        int problems = problems();
        context.getInput().resizeWindow(1280, 720);
        context.runOnClient(mc -> Aqua.modules().all().forEach(m -> {
            if (!m.id().equals("custom_sky")) {
                m.setEnabled(false, false);
            }
        }));
        landscape();
        on("custom_sky");
        look(0.5, -60, 0.5, 0, 12);
        double[] plain = middle("fx_plain");
        // Weather
        for (String kind : new String[]{"GLASS_RAIN", "SNOWFALL", "EMBERS"}) {
            on("weather_changer", "kind", "\"" + kind + "\"");
            context.runOnClient(mc -> {
                ((dev.aqua.client.setting.EnumSetting<?>) setting("custom_sky", "living")).fromJson(new com.google.gson.JsonPrimitive(kind.equals("GLASS_RAIN") ? "RAIN" : kind.equals("SNOWFALL") ? "SNOW" : "FIRE"));
            });
            ticks(110);
            int drawn = context.computeOnClient(mc -> Aqua.modules().get(WeatherChanger.class).drawn());
            check(drawn > 60, kind + ": it falls around you (" + drawn + " drops)");
            double[] now = middle("fx_weather_" + kind.toLowerCase(java.util.Locale.ROOT));
            check(kind.equals("EMBERS") ? fire > 60 : far(plain, now) > 12, kind + ": the ground shows it (" + Math.round(far(plain, now)) + ", " + fire + " of fire)");
        }
        // Under a roof nothing falls and the floor stays dry.
        command("fill -40 -40 -40 40 -40 40 minecraft:glass");
        ticks(40);
        int inside = context.computeOnClient(mc -> Aqua.modules().get(WeatherChanger.class).drawn());
        shot("fx_weather_roof");
        check(inside < 40, "Under a roof nothing falls (" + inside + ")");
        command("fill -40 -40 -40 40 -40 40 minecraft:air");
        off("weather_changer");
        on("custom_sky");
        ticks(20);
        on("mist");
        ticks(30);
        check(far(plain, middle("fx_mist")) > 6, "Mist lies over the land");
        off("mist");
        on("haze");
        ticks(5);
        shot("fx_haze");
        on("haze", "palette", "\"OCEAN\"");
        ticks(5);
        shot("fx_haze_ocean");
        off("haze");
        on("cyberspace");
        ticks(20);
        shot("fx_cyberspace_spreads");
        ticks(70);
        check(far(plain, middle("fx_cyberspace")) > 60, "Cyberspace draws its world");
        off("cyberspace");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_BACK));
        look(0.5, -60, 6.5, 0, 30);
        on("chroma");
        ticks(12);
        shot("fx_chroma");
        off("chroma");
        on("shockwave", "duration", "2000");
        context.runOnClient(mc -> mc.player.getAbilities().flying = false);
        command("tp @a 0.5 -58 6.5 0 30");
        ticks(14);
        shot("fx_shockwave");
        ticks(6);
        shot("fx_shockwave_later");
        off("shockwave");
        // What you wear: circling lights, a ribbon behind you, a ring under the jump, glass
        on("particles");
        on("halo");
        ticks(20);
        shot("fx_aura");
        off("particles");
        off("halo");
        on("player_trail");
        look(-3, -60, 9, -60, 24);
        context.getInput().holdKey(o -> o.forwardKey);
        ticks(34);
        context.getInput().releaseKey(o -> o.forwardKey);
        look(context.computeOnClient(mc -> mc.player.getX()), -60, context.computeOnClient(mc -> mc.player.getZ()), 60, 20);
        ticks(4);
        shot("fx_trail");
        off("player_trail");
        look(0.5, -60, 6.5, 0, 30);
        on("jump_circles", "duration", "2000");
        context.getInput().holdKeyFor(o -> o.jumpKey, 3);
        ticks(5);
        shot("fx_jump_circle");
        off("jump_circles");
        command("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        on("glass");
        ticks(10);
        shot("fx_glass");
        off("glass");
        command("item replace entity @a weapon.mainhand with minecraft:air");
        on("bokeh");
        ticks(20);
        shot("fx_bokeh");
        off("bokeh");
        command("time set 18000");
        look(0.5, -60, 0.5, 0, 8);
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        on("mist");
        on("weather_changer");
        ticks(50);
        shot("fx_night_rain_mist");
        off("mist");
        off("weather_changer");
        context.runOnClient(mc -> mc.options.hudHidden = false);
        command("time set 6000");
        noProblemsSince(problems, "World effects");
    }
}
