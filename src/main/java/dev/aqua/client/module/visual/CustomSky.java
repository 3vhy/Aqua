package dev.aqua.client.module.visual;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.SkyDome;
import dev.aqua.client.render.world.SkyTextures;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.world.World;

/** Topographic contour sky (Fern R1/R2) or a smooth gradient sky (R3/R4). Purely visual. */
public final class CustomSky extends Module implements WorldEffect {
    public enum Mode implements EnumSetting.Displayable {
        LIVING("Living skies"), TOPOGRAPHIC("Topographic"), GRADIENT("Gradient"), NEBULA("Painted"), AURORA("Aurora"), CELLS("Lava cells");
        final String l;

        Mode(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Mode> mode = add(new EnumSetting<>("sky_mode", "Style", Mode.LIVING));
    /** Skies worked out for every pixel, so they move and never show an edge. */
    public enum Living implements EnumSetting.Displayable {
        GALAXY("Galaxy", "Nebulae, curtains of light and a ringed planet.", 0xFF661AAD, SkyTextures.Kind.SATURN),
        AETHER("Aether", "Threads of light running through dark smoke.", 0xFF33254D, SkyTextures.Kind.AETHER),
        NOCTURNE("Nocturne", "Soft violet clouds with lilac edges.", 0xFF33146B, SkyTextures.Kind.NOCTURNE),
        AMETHYST("Amethyst", "Violet marble with seams of light.", 0xFF1C0640, SkyTextures.Kind.NEBULA_VIOLET),
        OPALINE("Opaline", "Lavender, pearl and cool cyan veils.", 0xFF1F2E4D, SkyTextures.Kind.AURORA),
        RAIN("Rain", "Heavy clouds with rain hanging far away.", 0xFF738A98, SkyTextures.Kind.STORM),
        SNOW("Snow", "A pale winter sky in soft layers.", 0xFFBBC1C3, SkyTextures.Kind.SNOWFALL),
        FIRE("Fire", "Clouds of flame behind dark smoke.", 0xFF992406, SkyTextures.Kind.EMBER);
        final String l, description;
        final int fog;
        /** The painted sky used while a shader pack draws the world. */
        final SkyTextures.Kind painted;

        Living(String l, String description, int fog, SkyTextures.Kind painted) {
            this.l = l;
            this.description = description;
            this.fog = fog;
            this.painted = painted;
        }

        public String displayName() {
            return l;
        }

        public String description() {
            return description;
        }

        public net.minecraft.util.Identifier picture() {
            return net.minecraft.util.Identifier.of("aqua", "textures/gui/sky/" + name().toLowerCase(java.util.Locale.ROOT) + ".png");
        }

        /** Violet skies that can take your own colour. */
        boolean tints() {
            return ordinal() <= AMETHYST.ordinal();
        }
    }

    private final EnumSetting<Living> living = add(new EnumSetting<>("living", "Sky", Living.GALAXY).visibleWhen(() -> mode.is(Mode.LIVING)));
    private final BoolSetting followAccent = add(new BoolSetting("follow_accent", "Use my colour", true)
            .describe("Galaxy, Aether, Nocturne and Amethyst take your accent colour").visibleWhen(() -> mode.is(Mode.LIVING) && living.get().tints()));
    private final NumberSetting speed = add(new NumberSetting("speed", "Movement", 1.0, 0.0, 4.0, 0.1).unit("x")
            .describe("How fast the sky moves (0 holds it still)").visibleWhen(() -> mode.is(Mode.LIVING)));
    private final ColorSetting sky = add(new ColorSetting("sky", "Sky colour", 0xFFBDEFF4, false, false));
    private final ColorSetting horizon = add(new ColorSetting("horizon", "Horizon colour", 0xFF6FD3E2, false, false));
    private final ColorSetting lines = add(new ColorSetting("lines", "Contour colour", 0xD9101A20, true, false)
            .visibleWhen(() -> isTopo()));
    public enum Nebula implements EnumSetting.Displayable {
        VIOLET("Violet", SkyTextures.Kind.NEBULA_VIOLET, 0xFF2A1048), EMERALD("Emerald", SkyTextures.Kind.NEBULA_EMERALD, 0xFF07301F),
        AZURE("Azure", SkyTextures.Kind.NEBULA_AZURE, 0xFF081C3C), CRIMSON("Crimson", SkyTextures.Kind.NEBULA_CRIMSON, 0xFF380810),
        SILVER("Silver", SkyTextures.Kind.NEBULA_SILVER, 0xFF2A3038),
        DUSK("Dusk", SkyTextures.Kind.DUSK, 0xFFB46ADC),
        SATURN("Saturn", SkyTextures.Kind.SATURN, 0xFF9857CE),
        ROSE("Rose", SkyTextures.Kind.ROSE, 0xFFF988A4),
        AETHER("Light veins", SkyTextures.Kind.AETHER, 0xFF2A1606),
        NOCTURNE("Milky way", SkyTextures.Kind.NOCTURNE, 0xFF0C1430),
        OPALINE("Pastel opal", SkyTextures.Kind.OPALINE, 0xFFE4D6EE),
        STORM("Storm", SkyTextures.Kind.STORM, 0xFF262D3B),
        SNOW("White sky", SkyTextures.Kind.SNOWFALL, 0xFFE6EAF0),
        FIRE("Embers", SkyTextures.Kind.EMBER, 0xFF4A0E05);
        final String l;
        final SkyTextures.Kind kind;
        final int fog;

        Nebula(String l, SkyTextures.Kind kind, int fog) {
            this.l = l;
            this.kind = kind;
            this.fog = fog;
        }

        public String displayName() {
            return l;
        }

        public SkyTextures.Kind kind() {
            return kind;
        }

        public String description() {
            return switch (this) {
                case VIOLET -> "A violet nebula over a quiet field of stars.";
                case EMERALD -> "Green star clouds with gold light in them.";
                case AZURE -> "Cool blue nebula and bright white stars.";
                case CRIMSON -> "Deep red clouds lit from within.";
                case SILVER -> "Pale silver mist across the stars.";
                case DUSK -> "Violet dusk with a low warm glow.";
                case SATURN -> "The rings of Saturn over an amethyst night.";
                case ROSE -> "Soft rose light, just after sunset.";
                case AETHER -> "Veins of living light that flow through the sky.";
                case NOCTURNE -> "A deep blue night and the milky way.";
                case OPALINE -> "Pastel opal light, pink, mint and lavender.";
                case STORM -> "Low, heavy storm clouds.";
                case SNOW -> "A bright, soft white sky for snowy days.";
                case FIRE -> "A sky on fire, flames climbing from the horizon.";
            };
        }
    }

    /** The Aether sky's light colour (for the menu's picture of it). */
    public int aetherColour() {
        return aether.color();
    }

    private final EnumSetting<Nebula> nebula = add(new EnumSetting<>("nebula", "Sky palette", Nebula.DUSK)
            .visibleWhen(() -> mode.is(Mode.NEBULA)));
    private final ColorSetting aether = add(new ColorSetting("aether", "Light colour", 0xFFFFB347, false, false)
            .describe("The colour of the Aether sky's veins of light")
            .visibleWhen(() -> mode.is(Mode.NEBULA) && nebula.is(Nebula.AETHER)));
    private final NumberSetting flow = add(new NumberSetting("flow", "Flow speed", 1.0, 0.0, 3.0, 0.1)
            .describe("How fast the light drifts through the Aether sky (0 holds it still)")
            .visibleWhen(() -> mode.is(Mode.NEBULA) && nebula.is(Nebula.AETHER)));
    private final ColorSetting cells = add(new ColorSetting("cells", "Cell glow colour", 0xFFFF4A12, false, false)
            .visibleWhen(() -> mode.is(Mode.CELLS)));
    private final BoolSetting shootingStars = add(new BoolSetting("shooting_stars", "Shooting stars", true)
            .describe("Streaks of light across the sky now and then"));
    private final BoolSetting dayNight = add(new BoolSetting("day_night", "Darken at night", true)
            .describe("Light skies grow dark with the time of day; night skies stay as they are").visibleWhen(this::daySky));
    private final NumberSetting opacity = add(new NumberSetting("opacity", "Opacity", 1.0, 0.3, 1.0, 0.05)
            .describe("Lower values let the vanilla sun, moon and stars show through"));
    private final BoolSetting matchFog = add(new BoolSetting("match_fog", "Match fog to horizon", true));

    public CustomSky() {
        super("custom_sky", "Sky", "Eight living skies, from a galaxy with a ringed planet to a sky on fire.", Category.RENDER, true,
                "sky", "skybox", "topographic", "contour", "nebula", "galaxy", "aurora", "northern lights", "space", "celestial",
                "shooting stars", "lava", "voronoi", "custom sky");
    }

    private boolean isTopo() {
        return mode.is(Mode.TOPOGRAPHIC);
    }

    @Override
    public Phase phase() {
        return Phase.SKY;
    }

    /** Skies that are light by day, so night can darken them; the others are night skies already. */
    private boolean daySky() {
        if (mode.is(Mode.LIVING)) {
            return living.is(Living.RAIN) || living.is(Living.SNOW);
        }
        if (mode.is(Mode.NEBULA)) {
            Nebula n = nebula.get();
            return n == Nebula.OPALINE || n == Nebula.SNOW || n == Nebula.ROSE || n == Nebula.STORM;
        }
        return mode.is(Mode.TOPOGRAPHIC) || mode.is(Mode.GRADIENT);
    }

    private float brightness() {
        if (!dayNight.on() || !daySky() || mc.world == null) {
            return 1f;
        }
        long time = mc.world.getTimeOfDay() % 24000L;
        // Bright from 0..12000, dim at night with smooth transitions around dusk/dawn.
        return 0.28f + 0.72f * Math.max(0f, Math.min(1f, (float) (Math.cos((time - 6000) / 24000.0 * Math.PI * 2) * 1.6 + 0.5)));
    }

    public int fogColor() {
        int c = switch (mode.get()) {
            case LIVING -> turned(living.get().fog);
            case NEBULA -> nebula.get().fog;
            case AURORA -> 0xFF061A22;
            case CELLS -> Colors.darken(cells.color(), 0.82f);
            default -> horizon.color();
        };
        return Colors.darken(c, 1f - brightness());
    }

    /**
     * True where this sky is drawn: under an open sky, with nothing over your eyes. The Nether and the
     * End have none, and under water, in lava or while blinded the game hides its own as well.
     */
    public boolean showing() {
        if (mc.world == null || mc.world.getRegistryKey() == World.END || mc.world.getRegistryKey() == World.NETHER) {
            return false;
        }
        if (mc.gameRenderer.getCamera().getSubmersionType() != net.minecraft.block.enums.CameraSubmersionType.NONE) {
            return false;
        }
        return !(mc.getCameraEntity() instanceof net.minecraft.entity.LivingEntity l)
                || !l.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS) && !l.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.DARKNESS);
    }

    public boolean matchFog() {
        return isEnabled() && matchFog.on() && showing();
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (!showing()) {
            return;
        }
        SkyTextures.sweep();
        float b = brightness();
        int top = Colors.withAlpha(Colors.darken(sky.color(), 1f - b), opacity.f());
        int hor = Colors.withAlpha(Colors.darken(horizon.color(), 1f - b), opacity.f());
        int line = Colors.fade(lines.color(), opacity.f());
        float radius = Math.max(64f, mc.options.getClampedViewDistance() * 16f * 1.7f);
        boolean painted = mode.is(Mode.LIVING) && dev.aqua.client.render.world.ShaderPacks.active();
        if (mode.is(Mode.LIVING) && !painted) {
            living(fx, vcp, radius, b);
            if (shootingStars.on() && !daySky() && !living.is(Living.FIRE)) {
                shootingStars(fx, vcp, radius * 0.9f);
            }
            return;
        }
        SkyTextures.Kind kind = switch (mode.get()) {
            case LIVING -> living.get().painted;
            case NEBULA -> nebula.get().kind;
            case AURORA -> SkyTextures.Kind.AURORA;
            case CELLS -> SkyTextures.Kind.CELLS;
            default -> null;
        };
        if (kind != null) {
            int tint = kind == SkyTextures.Kind.CELLS ? cells.color() : kind == SkyTextures.Kind.AETHER ? (painted ? Colors.lerp(dev.aqua.client.design.Tokens.accent(), 0xFFFFFFFF, 0.25f) : aether.color()) : Colors.darken(0xFFFFFFFF, 1f - b);
            if (kind == SkyTextures.Kind.AETHER && SkyTextures.get(kind) != null) {
                SkyTextures.render(fx, vcp, kind, radius, Colors.withAlpha(tint, opacity.f()));
                // A second copy drifting through the first: the veins seem to flow and pulse.
                float t = (float) ((System.nanoTime() / 1.0e9) % 100000.0) * flow.f();
                float pulse = 0.42f + 0.14f * (float) Math.sin(t * 0.9f);
                SkyTextures.renderFlow(fx, vcp, kind, radius, Colors.withAlpha(tint, pulse * opacity.f()), t * 0.012f, 0.35f + 0.08f * (float) Math.sin(t * 0.05f));
            } else if (!SkyTextures.render(fx, vcp, kind, radius, Colors.withAlpha(tint, opacity.f()))) {
                // Still generating (first use takes a second or two): show a plain dark gradient meanwhile.
                SkyDome.render(fx, vcp, radius, Colors.withAlpha(0xFF05070C, opacity.f()), Colors.withAlpha(fogColor(), opacity.f()), 0, false, 0f);
            }
        } else {
            SkyDome.render(fx, vcp, radius, top, isTopo() ? Colors.lerp(top, hor, 0.35f) : hor, line, isTopo(), 0f);
        }
        if (shootingStars.on()) {
            shootingStars(fx, vcp, radius * 0.9f);
        }
    }

    private float skyTime = 40f;
    private long lastFrame;
    private long livingDrawn;

    /** How many times a living sky was drawn (used by the in-game tests). */
    public long livingDrawn() {
        return livingDrawn;
    }

    /** How far the sky's own violet is turned to reach your accent colour: part of a full turn, and strength of colour. */
    private float[] turn() {
        if (!followAccent.on() || !living.get().tints()) {
            return new float[]{0f, 1f};
        }
        float[] own = hsb(dev.aqua.client.theme.Theme.LILAC.accent()), mine = hsb(dev.aqua.client.design.Tokens.accent());
        float t = mine[0] - own[0];
        return new float[]{t - (float) Math.floor(t), Math.min(1.25f, mine[1] / Math.max(0.05f, own[1]))};
    }

    private static float[] hsb(int c) {
        return java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
    }

    /** The same turn as in the shader, for the fog. */
    private int turned(int c) {
        float[] t = turn();
        double a = t[0] * Math.PI * 2, k = Math.cos(a), s = Math.sin(a), n = 0.57735;
        double r = (c >> 16 & 255) / 255.0, g = (c >> 8 & 255) / 255.0, b = (c & 255) / 255.0;
        double grey = r * 0.299 + g * 0.587 + b * 0.114, d = n * n * (r + g + b) * (1 - k);
        double[] o = {r * k + n * (b - g) * s + d, g * k + n * (r - b) * s + d, b * k + n * (g - r) * s + d};
        int out = 0xFF;
        for (double v : o) {
            out = out << 8 | (int) Math.round(255 * Math.max(0, Math.min(1, grey + (v - grey) * t[1])));
        }
        return out;
    }

    private void living(Fx fx, VertexConsumerProvider vcp, float r, float brightness) {
        long now = System.nanoTime();
        if (lastFrame != 0) {
            skyTime = (skyTime + Math.min(0.25f, (now - lastFrame) / 1.0e9f) * speed.f()) % 7200f;
        }
        lastFrame = now;
        float[] t = turn();
        int look = Math.round(opacity.f() * 255) << 24 | Math.round(t[0] * 255) << 16 | Math.round(Math.min(1f, t[1] / 2f) * 255) << 8 | Math.round(brightness * 255);
        net.minecraft.client.render.VertexConsumer vc = vcp.getBuffer(dev.aqua.client.render.world.FxLayers.LIVING_SKY);
        org.joml.Matrix4f m = fx.matrices.peek().getPositionMatrix();
        for (int axis = 0; axis < 3; axis++) {
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 4; i++) {
                    float u = i == 0 || i == 3 ? -r : r, v = i < 2 ? -r : r, w = side * r;
                    float x = axis == 0 ? w : u, y = axis == 1 ? w : axis == 0 ? u : v, z = axis == 2 ? w : v;
                    vc.vertex(m, x, y, z).color(look).texture(skyTime, living.get().ordinal()).light(0xF000F0).normal(0f, 1f, 0f);
                }
            }
        }
        livingDrawn++;
    }

    private record Streak(float x, float y, float z, float dx, float dy, float dz, long start, float life, float length) {}

    private final java.util.ArrayList<Streak> streaks = new java.util.ArrayList<>();
    private final java.util.Random random = new java.util.Random();
    private long nextStreak;

    private void shootingStars(Fx fx, VertexConsumerProvider vcp, float r) {
        long now = System.currentTimeMillis();
        boolean night = !daySky() || brightness() < 0.6f;
        if (now >= nextStreak && streaks.size() < 4) {
            nextStreak = now + (long) ((night ? 1200 : 3500) + random.nextFloat() * (night ? 2600 : 6000));
            double az = random.nextDouble() * Math.PI * 2;
            float el = 0.3f + random.nextFloat() * 0.45f;
            float h = (float) Math.sqrt(1 - el * el);
            float x = (float) Math.cos(az) * h, z = (float) Math.sin(az) * h;
            // Travel mostly sideways and a little downwards across the sky.
            float tx = -z, tz = x;
            float dir = random.nextBoolean() ? 1f : -1f;
            float dy = -0.35f - random.nextFloat() * 0.3f;
            float len = (float) Math.sqrt(1 + dy * dy);
            streaks.add(new Streak(x, el, z, tx * dir / len, dy / len, tz * dir / len, now, 0.7f + random.nextFloat() * 0.6f,
                    0.08f + random.nextFloat() * 0.07f));
        }
        net.minecraft.client.render.VertexConsumer vc = vcp.getBuffer(dev.aqua.client.render.world.FxLayers.GLOW);
        java.util.Iterator<Streak> it = streaks.iterator();
        while (it.hasNext()) {
            Streak s = it.next();
            float t = (now - s.start) / 1000f / s.life;
            if (t >= 1f) {
                it.remove();
                continue;
            }
            float travel = 0.35f * t;
            float hx = s.x + s.dx * travel, hy = s.y + s.dy * travel, hz = s.z + s.dz * travel;
            float tl = s.length * Math.min(1f, t * 4f);
            float alpha = (float) Math.sin(Math.min(1f, t) * Math.PI);
            net.minecraft.util.math.Vec3d head = fx.cam.add(hx * r, hy * r, hz * r);
            net.minecraft.util.math.Vec3d tail = fx.cam.add((hx - s.dx * tl) * r, (hy - s.dy * tl) * r, (hz - s.dz * tl) * r);
            fx.ribbon(vc, tail, head, 0.0f, r * 0.0035f, 0x00FFFFFF, Colors.fade(0xFFFFFFFF, alpha));
            fx.ribbon(vc, tail, head, 0.0f, r * 0.012f, 0x00AEE8FF, Colors.fade(0xFFAEE8FF, alpha * 0.35f));
        }
    }
}
