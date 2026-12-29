package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.cosmetic.SkyLyrics;
import dev.aqua.client.music.LrcParser;
import dev.aqua.client.music.LyricLine;
import net.minecraft.util.math.Vec3d;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Sky Lyrics stays where it was put: measured in the picture, not only in the numbers. */
public final class SkyLyricsWorldSection extends Section {
    /** Focal length of the picture in pixels. */
    private static double focal(net.minecraft.client.MinecraftClient mc, int h) {
        return h / 2.0 / Math.tan(Math.toRadians(mc.options.getFov().getValue() / 2.0));
    }

    /** Where a point of the world is on the picture (x, y in pixels), or null when it is behind the camera. */
    private double[] project(Vec3d p, int w, int h) {
        return context.computeOnClient(mc -> {
            var cam = mc.gameRenderer.getCamera();
            Vec3d d = p.subtract(cam.getCameraPos());
            var v = new org.joml.Vector3f((float) d.x, (float) d.y, (float) d.z).rotate(new org.joml.Quaternionf(cam.getRotation()).conjugate());
            double f = focal(mc, h);
            return v.z >= 0 ? null : new double[]{w / 2.0 + v.x * f / -v.z, h / 2.0 - v.y * f / -v.z};
        });
    }

    /** The point of the world seen at a pixel, at a known distance. */
    private Vec3d unproject(double x, double y, int w, int h, double distance) {
        return context.computeOnClient(mc -> {
            var cam = mc.gameRenderer.getCamera();
            var v = new org.joml.Vector3f((float) (x + 0.5 - w / 2.0), (float) (h / 2.0 - y - 0.5), (float) -focal(mc, h)).normalize((float) distance).rotate(cam.getRotation());
            return cam.getCameraPos().add(v.x, v.y, v.z);
        });
    }

    /** The text's pixels (pure green) in a screenshot: x and y of the leftmost and of the rightmost one, count, picture size. */
    private double[] found(Path shot) {
        try {
            var img = javax.imageio.ImageIO.read(shot.toFile());
            double x0 = 1e9, x1 = -1, y0 = 0, y1 = 0;
            int n = 0;
            for (int x = 0; x < img.getWidth(); x++) {
                int col = 0, sum = 0;
                for (int y = 0; y < img.getHeight(); y++) {
                    int c = img.getRGB(x, y);
                    if (((c >> 16) & 255) < 60 && ((c >> 8) & 255) > 215 && (c & 255) < 60) {
                        col++;
                        sum += y;
                    }
                }
                if (col > 0) {
                    n += col;
                    if (x < x0) {
                        x0 = x;
                        y0 = sum / (double) col;
                    }
                    x1 = x;
                    y1 = sum / (double) col;
                }
            }
            return new double[]{x0, y0, x1, y1, n, img.getWidth(), img.getHeight()};
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    /** Which pixels are the text (green), as [x][y]. */
    private static boolean[][] mask(Path shot) {
        try {
            var img = javax.imageio.ImageIO.read(shot.toFile());
            boolean[][] m = new boolean[img.getWidth()][img.getHeight()];
            for (int x = 0; x < m.length; x++) {
                for (int y = 0; y < m[x].length; y++) {
                    int c = img.getRGB(x, y);
                    m[x][y] = ((c >> 16) & 255) < 60 && ((c >> 8) & 255) > 215 && (c & 255) < 60;
                }
            }
            return m;
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static boolean near(boolean[][] m, int x, int y, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                if (m[x + dx][y + dy]) {
                    return true;
                }
            }
        }
        return false;
    }

    private void look(double x, double z, float yaw, float pitch) {
        command(String.format(Locale.ROOT, "tp @a %.2f -60 %.2f %.1f %.1f", x, z, yaw, pitch));
        ticks(6);
    }

    @Override
    protected void run() {
        int before = problems();
        List<LyricLine> l = LrcParser.parse("[00:10.00]<00:10.00>Hold <00:10.50>the <00:11.00>light\n[00:14.00]Next one");
        check(l.size() == 2 && l.get(0).text().equals("Hold the light") && Math.abs(SkyLyrics.progress(l.get(0), "Hold the light", 14000, 10750) - 7) < 0.1,
                "Word times in lyrics are read and followed (half way through 'the')");
        float half = SkyLyrics.progress(l.get(1), "Next one", 18000, 14950), end = SkyLyrics.progress(l.get(1), "Next one", 18000, 17900);
        check(half > 2 && half < 6 && end == 8, "Lines without word times get an even estimate (" + half + ", " + end + ")");

        command("gamerule advance_time false");
        command("time set noon");
        command("weather clear");
        command("gamemode creative @a");
        context.runOnClient(mc -> {
            mc.options.hudHidden = true;
            mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
        });
        enable("custom_sky", false);
        set("sky_lyrics", "source", "\"CUSTOM\"");
        set("sky_lyrics", "text", "\"hold on to the light\"");
        set("sky_lyrics", "color", "{\"argb\":\"#FF00FF00\"}");
        set("sky_lyrics", "glow_strength", "0");
        set("sky_lyrics", "where", "\"FIXED\"");
        look(0.5, 0.5, 30, -26);
        enable("sky_lyrics", true);
        context.runOnClient(mc -> Aqua.modules().get(SkyLyrics.class).placeHere());
        ticks(12);
        Vec3d fixed = context.computeOnClient(mc -> Aqua.modules().get(SkyLyrics.class).anchor());
        double[][] views = {{0.5, 0.5, 30, -26}, {0.5, 0.5, 10, -26}, {0.5, 0.5, 55, -10}, {0.5, 0.5, 30, -50}, {24.5, 0.5, 40, -22}, {-20.5, 30.5, 20, -24}, {0.5, -40.5, 25, -18}};
        double moved = 0;
        List<Vec3d> points = new java.util.ArrayList<>();
        for (int i = 0; i < views.length; i++) {
            double[] v = views[i];
            look(v[0], v[1], (float) v[2], (float) v[3]);
            boolean[][] text = mask(context.takeScreenshot("sky_fixed_" + i));
            int w = text.length, h = text[0].length;
            Vec3d now = context.computeOnClient(mc -> Aqua.modules().get(SkyLyrics.class).anchor());
            moved = Math.max(moved, now.distanceTo(fixed));
            if (i == 0) {
                // Every third pixel of the text as a point of the world, taken from this first picture alone.
                double far = context.computeOnClient(mc -> now.distanceTo(mc.gameRenderer.getCamera().getCameraPos()));
                double[] mid = project(now, w, h);
                double x0 = 1e9, x1 = -1;
                for (int x = 0; x < w; x += 3) {
                    for (int y = 0; y < h; y += 3) {
                        if (text[x][y]) {
                            points.add(unproject(x, y, w, h, far));
                            x0 = Math.min(x0, x);
                            x1 = Math.max(x1, x);
                        }
                    }
                }
                check(Math.abs((x0 + x1) / 2 - mid[0]) < w * 0.01, "The text is centred where you looked when placing it");
            }
            // Each of those points must be text in this picture too, wherever the player stands and looks.
            int seen = 0, there = 0;
            for (Vec3d q : points) {
                double[] at = project(q, w, h);
                if (at == null || at[0] < 6 || at[1] < 6 || at[0] > w - 7 || at[1] > h - 7) {
                    continue;
                }
                seen++;
                there += near(text, (int) at[0], (int) at[1], 4) ? 1 : 0;
            }
            check(seen > 200 && there > seen * 0.9, String.format(Locale.ROOT,
                    "Sky Lyrics, view %d (yaw %.0f, pitch %.0f, at %.0f %.0f): %d of %d points of the text are where a fixed object would be", i, v[2], v[3], v[0], v[1], there, seen));
        }
        check(moved < 0.01, String.format(Locale.ROOT, "Turning and walking never moves the text in the world (%.4f blocks)", moved));
        look(0.5, 0.5, 210, -26);
        check(found(context.takeScreenshot("sky_fixed_behind"))[4] < 20, "Turning your back on the text, it is gone: it does not follow the view");

        // Like the moon: same bearing from anywhere.
        set("sky_lyrics", "stay", "\"SKY\"");
        look(0.5, 0.5, 30, -26);
        double[] a = found(context.takeScreenshot("sky_moon_a"));
        look(60.5, 45.5, 30, -26);
        double[] b = found(context.takeScreenshot("sky_moon_b"));
        check(a[4] > 300 && Math.hypot(a[0] - b[0], a[1] - b[1]) < 4 && Math.hypot(a[2] - b[2], a[3] - b[3]) < 4, "Like the moon: the same direction 75 blocks away");
        set("sky_lyrics", "stay", "\"WORLD\"");

        // Terrain in front hides it, unless asked not to.
        look(0.5, 0.5, 30, -26);
        context.runOnClient(mc -> Aqua.modules().get(SkyLyrics.class).placeHere());
        command("fill -30 -60 12 10 -25 13 minecraft:stone");
        ticks(20);
        double hidden = found(context.takeScreenshot("sky_behind_hill"))[4];
        set("sky_lyrics", "terrain", "false");
        ticks(3);
        double through = found(context.takeScreenshot("sky_through_hill"))[4];
        check(hidden < through * 0.5 && through > 300, "Hidden behind terrain, or shown through it when asked (" + hidden + " / " + through + " px)");
        set("sky_lyrics", "terrain", "true");
        command("fill -30 -60 12 10 -25 13 minecraft:air");

        // Looks: every style, by day and at night.
        set("sky_lyrics", "color", "{\"argb\":\"#FFFFFFFF\"}");
        set("sky_lyrics", "glow_strength", "0.8");
        look(0.5, 0.5, 30, -20);
        for (SkyLyrics.Style s : SkyLyrics.Style.values()) {
            set("sky_lyrics", "style", "\"" + s.name() + "\"");
            command(s.ordinal() % 2 == 0 ? "time set 13400" : "time set noon");
            ticks(25);
            shot("sky_style_" + s.name().toLowerCase(Locale.ROOT));
        }
        set("sky_lyrics", "style", "\"GLOW\"");
        karaoke();
        following();
        enable("sky_lyrics", false);
        context.runOnClient(mc -> mc.options.hudHidden = false);
        noProblemsSince(before, "Sky Lyrics");
    }

    /** How far the text is from the middle of the view, in degrees: sideways and up. */
    private double[] aside() {
        return context.computeOnClient(mc -> {
            var cam = mc.gameRenderer.getCamera();
            Vec3d d = Aqua.modules().get(SkyLyrics.class).anchor().subtract(cam.getCameraPos());
            double yaw = Math.toDegrees(Math.atan2(-d.x, d.z)), up = Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            return new double[]{Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(yaw - cam.getYaw())), up + cam.getPitch()};
        });
    }

    private void settle() {
        long t = System.currentTimeMillis();
        context.waitFor(mc -> System.currentTimeMillis() - t > 1800, 2000);
    }

    /** The two places that follow you: in the sky on the side you look at, and word by word before your eyes. */
    private void following() {
        play();
        set("sky_lyrics", "where", "\"SKY\"");
        look(0.5, 0.5, 30, -20);
        context.waitFor(mc -> !Aqua.modules().get(SkyLyrics.class).shownLine().isEmpty(), 900);
        settle();
        shot("sky_follow_a");
        check(aside()[0] < 28.5, "In the sky: the text is on the side you look at (" + aside()[0] + ")");
        for (float yaw : new float[]{100, 200, -40}) {
            look(0.5, 0.5, yaw, -20);
            settle();
            double off = aside()[0];
            check(off < 28.5, "In the sky: it came round after turning to " + yaw + " (" + off + ")");
        }
        shot("sky_follow_b");
        set("sky_lyrics", "where", "\"FRONT\"");
        java.util.LinkedHashSet<String> words = new java.util.LinkedHashSet<>();
        boolean one = true;
        for (int i = 0; i < 40 && words.size() < 5; i++) {
            look(0.5, 0.5, 30 + i * 9, i % 2 == 0 ? -10 : 25);
            String w = context.computeOnClient(mc -> Aqua.modules().get(SkyLyrics.class).word());
            if (!w.isEmpty() && words.add(w)) {
                one &= !w.contains(" ");
                shot("sky_word_" + words.size());
            }
        }
        check(words.size() >= 4 && one, "In front of you: one word at a time " + words);
        look(0.5, 0.5, 75, 15);
        settle();
        double[] a = aside();
        check(a[0] < 1 && Math.abs(a[1] - 11) < 1.5, String.format(Locale.ROOT, "In front of you: just above the crosshair wherever you look (%.1f, %.1f)", a[0], a[1]));
        context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().stop());
        set("sky_lyrics", "source", "\"CUSTOM\"");
        ticks(12);
        shot("sky_word_custom");
        set("sky_lyrics", "where", "\"SKY\"");
    }

    private boolean play() {
        return context.computeOnClient(mc -> {
            var mp = dev.aqua.client.music.MusicPlayer.get();
            for (int i = 0; i < mp.library().size(); i++) {
                if (!mp.lyricsFor(mp.library().get(i)).isEmpty()) {
                    mp.play(i);
                    return true;
                }
            }
            return false;
        });
    }

    /** A real playing song from the test fixtures, if it has lyrics. */
    private void karaoke() {
        command("time set 13400");
        set("sky_lyrics", "source", "\"LYRICS\"");
        boolean playing = play();
        check(playing, "A song with lyrics plays");
        float[] seen = new float[2];
        context.waitFor(mc -> {
            var sl = Aqua.modules().get(SkyLyrics.class);
            return !sl.shownLine().isEmpty() && sl.sung() > 3 && sl.sung() < sl.shownLine().length() - 1;
        }, 900);
        seen[0] = context.computeOnClient(mc -> Aqua.modules().get(SkyLyrics.class).sung());
        shot("sky_karaoke");
        ticks(5);
        seen[1] = context.computeOnClient(mc -> Aqua.modules().get(SkyLyrics.class).sung());
        check(seen[1] != seen[0], "The words light up as they are sung (letter " + seen[0] + " then " + seen[1] + ")");
        context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().stop());
    }
}
