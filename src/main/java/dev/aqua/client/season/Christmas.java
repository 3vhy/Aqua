package dev.aqua.client.season;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.gui.home.HomeScale;
import dev.aqua.client.hud.HudManager;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.ScreenOverlay;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.world.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.time.Month;
import java.time.MonthDay;

/** Snow, fairy lights, a Santa hat, a tree on the title screen and quiet bells. */
public final class Christmas extends SeasonModule implements ScreenOverlay, WorldEffect {
    public enum Lights implements EnumSetting.Displayable {
        TOP("Top of the screen"), HOTBAR("Hotbar"), BOTH("Both"), OFF("Off");
        final String label;

        Lights(String l) {
            label = l;
        }

        public String displayName() {
            return label;
        }
    }

    public enum Bulbs implements EnumSetting.Displayable {
        CLASSIC("Classic colours", 0xFFFF4B45, 0xFFFFC547, 0xFF4FD873, 0xFF4FA6FF, 0xFFFF7AC8), WARM("Warm white", 0xFFFFD58A, 0xFFFFE6B5),
        ICE("Ice blue", 0xFFBFE6FF, 0xFF7CC4FF, 0xFFFFFFFF);
        final String label;
        final int[] colors;

        Bulbs(String l, int... c) {
            label = l;
            colors = c;
        }

        public String displayName() {
            return label;
        }
    }

    public enum Sound implements EnumSetting.Displayable {
        OFF("Off"), CHIME("Short chime"), JINGLE("Jingle Bells");
        final String label;

        Sound(String l) {
            label = l;
        }

        public String displayName() {
            return label;
        }
    }

    private final BoolSetting menuSnow = add(new BoolSetting("menu_snow", "Snow in menus", true).describe("Snowflakes fall behind the buttons"));
    private final BoolSetting worldSnow = add(new BoolSetting("world_snow", "Snow in the world", true)
            .describe("Light snowfall around you, only under the open sky. You alone see it"));
    private final NumberSetting amount = add(new NumberSetting("amount", "Snow amount", 1.0, 0.2, 2.5, 0.1).unit("x"));
    private final EnumSetting<Lights> lights = add(new EnumSetting<>("lights", "Fairy lights", Lights.TOP).describe("Where the string of lights hangs while you play"));
    private final EnumSetting<Bulbs> bulbs = add(new EnumSetting<>("bulbs", "Light colours", Bulbs.CLASSIC));
    private final BoolSetting caps = add(new BoolSetting("caps", "Snow on cards", true).describe("A little snow settles on HUD elements and menu cards"));
    private final BoolSetting hat = add(new BoolSetting("hat", "Santa hat", true).describe("On your own player, in place of another Aqua hat"));
    private final BoolSetting tree = add(new BoolSetting("tree", "Tree on the title screen", true));
    private final BoolSetting countdown = add(new BoolSetting("countdown", "Countdown on the title screen", true));
    private final EnumSetting<Sound> sound = add(new EnumSetting<>("sound", "Bells", Sound.CHIME).describe("Played once when the title screen first opens"));
    private final NumberSetting volume = add(new NumberSetting("volume", "Bell volume", 0.4, 0.05, 1.0, 0.05).visibleWhen(() -> !sound.is(Sound.OFF)));
    private final ActionSetting listen = add(new ActionSetting("listen", "Listen", "Play Jingle Bells", () -> Bells.jingle(volume())));

    private final Tree treeProp = new Tree();
    private boolean rang;
    private int flakes;

    public Christmas() {
        super("christmas", "Christmas", "Snow, fairy lights, a Santa hat, a tree on the title screen and bells (you only).",
                dev.aqua.client.module.Category.CHRISTMAS, MonthDay.of(Month.DECEMBER, 25), 24, 13, "xmas", "snow", "santa", "winter", "holiday", "lights", "season", "festive");
    }

    private float volume() {
        return volume.f();
    }

    @Override
    public String dayName() {
        return "Christmas";
    }

    @Override
    public Icon icon() {
        return Icon.TREE;
    }

    @Override
    public String invitation() {
        return "Snow, lights and a Santa hat?";
    }

    @Override
    public float snowOnGround() {
        return 1f;
    }

    @Override
    public String greeting() {
        return "Merry Christmas";
    }

    @Override
    @Nullable
    public String countdown() {
        return countdown.on() ? Seasons.christmasCountdown() : null;
    }

    private int flakes(float per) {
        return Math.round(per * amount.f() * Math.max(0.25f, Aqua.ui().particleBudget()));
    }

    @Override
    public void greet() {
        if (!rang) {
            rang = true;
            if (sound.is(Sound.CHIME)) {
                Bells.chime(volume());
            } else if (sound.is(Sound.JINGLE)) {
                Bells.jingle(volume());
            }
        }
    }

    @Override
    public void drawBehind(DrawContext ctx, float w, float h, float block, float parX, float pixel, float alpha) {
        if (tree.on()) {
            treeProp.draw(ctx, w * 0.82f, h, block * 1.05f, parX, pixel, alpha);
        }
    }

    @Override
    public void drawFront(DrawContext ctx, float w, float h, float alpha) {
        if (menuSnow.on() && !SnowyMenus.on()) {
            Decor.snow(ctx, w, h, flakes(130 * w / 1280f), alpha);
        }
    }

    @Override
    public void drawTop(DrawContext ctx, float w, float y, float alpha) {
        if (!lights.is(Lights.OFF)) {
            Decor.lights(ctx, -30, w + 30, y, 1f, bulbs.get().colors, alpha);
        }
    }

    @Override
    public void drawEdge(DrawContext ctx, float x, float y, float w, float r, float alpha) {
        if (caps.on()) {
            Decor.cap(ctx, x, y, w, r, 1f, alpha);
        }
    }

    @Override
    public boolean wearsHat() {
        return hat.on() && !ChristmasHat.worn();
    }

    @Override
    public void drawHat(Mesh m, float seconds) {
        SantaHat.draw(m, seconds);
    }

    // ------------------------------------------------------------------ while playing

    @Override
    public void renderOverlay(DrawContext ctx, float tickDelta) {
        if (Seasons.active() != this) {
            return;
        }
        int gw = ctx.getScaledWindowWidth(), gh = ctx.getScaledWindowHeight();
        if (caps.on()) {
            HudManager.push(ctx);
            for (HudWidget w : Aqua.hud().widgets()) {
                if (w.isEnabled() && w.sw > 0 && w.showBackground() && w.hasContent()) {
                    Decor.cap(ctx, w.sx, w.sy, w.sw, Math.min(12f, w.sh / 2f), 0.8f, 0.92f);
                }
            }
            HudManager.pop(ctx);
        }
        if (lights.is(Lights.TOP) || lights.is(Lights.BOTH)) {
            HomeScale s = HomeScale.of(gw, gh);
            s.push(ctx);
            Decor.lights(ctx, -30, s.w() + 30, -4, 0.85f, bulbs.get().colors, 0.95f);
            HomeScale.pop(ctx);
        }
        if (lights.is(Lights.HOTBAR) || lights.is(Lights.BOTH)) {
            float lift = dev.aqua.client.Hooks.hotbarLift();
            Decor.lights(ctx, gw / 2f - 91, gw / 2f + 91, gh - 23 - lift, 0.32f, bulbs.get().colors, 0.95f);
        }
    }

    /** Flakes drawn in the world in the last frame (used by the in-game tests). */
    public int worldFlakes() {
        return flakes;
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        flakes = 0;
        if (!worldSnow.on() || Seasons.active() != this || mc.world == null) {
            return;
        }
        fx.sparks = vcp.getBuffer(FxLayers.spark());
        float t = Decor.seconds();
        int n = flakes(260);
        double box = 26, high = 16;
        for (int i = 0; i < n; i++) {
            // Each flake falls through a box that repeats in space, so moving never outruns the snow.
            double x = around(Decor.rnd(i, 1) * box + Math.sin(t * (0.3 + Decor.rnd(i, 2) * 0.5) + i) * 0.5 + t * 0.35, fx.cam.x, box);
            double z = around(Decor.rnd(i, 3) * box + Math.cos(t * (0.25 + Decor.rnd(i, 4) * 0.5) + i) * 0.5, fx.cam.z, box);
            double y = around(Decor.rnd(i, 5) * high - t * (1.0 + Decor.rnd(i, 6) * 0.9), fx.cam.y + 2, high);
            double dx = x - fx.cam.x, dy = y - fx.cam.y, dz = z - fx.cam.z;
            double far = dx * dx + dy * dy + dz * dz;
            if (far < 2.2 || mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z)) > y) {
                continue;
            }
            float edge = (float) Math.min(1, Math.min(box / 2 - Math.max(Math.abs(dx), Math.abs(dz)), high / 2 - Math.abs(dy - 2)) / 2.0);
            float size = 0.035f + 0.045f * Decor.rnd(i, 7);
            fx.spark(x, y, z, size, Colors.withAlpha(0xFFF4F9FF, 0.85f * Math.max(0f, edge) * (float) Math.min(1, (far - 2.2) / 4)));
            flakes++;
        }
    }

    /** The copy of {@code v} (repeating every {@code box}) that lies nearest to {@code c}. */
    private static double around(double v, double c, double box) {
        double d = (v - c) % box;
        if (d < -box / 2) {
            d += box;
        } else if (d > box / 2) {
            d -= box;
        }
        return c + d;
    }

    @Override
    protected void onDisable() {
        Bells.stop();
        treeProp.close();
    }
}
