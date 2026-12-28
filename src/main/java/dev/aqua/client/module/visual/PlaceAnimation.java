package dev.aqua.client.module.visual;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.Particles;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.item.BlockItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Place Animation: blocks you place grow into place. The block is left out of its chunk's mesh for the
 * few hundred milliseconds it grows (SectionBuilderMixin) and drawn scaled meanwhile; your client only.
 */
public final class PlaceAnimation extends Module implements WorldEffect {
    public enum Style implements EnumSetting.Displayable {
        SMOOTH_SCALE("Smooth Scale"), BOUNCE("Bounce"), FADE_IN("Fade In"), SLIDE_UP("Slide Up"), POP("Pop"), ELASTIC("Elastic"), GLOW("Glow");
        private final String label;

        Style(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public enum Easing implements EnumSetting.Displayable {
        EASE_OUT("Ease out"), EASE_IN_OUT("Ease in and out"), LINEAR("Linear"), BACK("Overshoot"), SMOOTH("Smooth step");
        private final String label;

        Easing(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }

        float apply(float t) {
            return switch (this) {
                case EASE_OUT -> Anim.easeOutCubic(t);
                case EASE_IN_OUT -> Anim.easeInOutCubic(t);
                case LINEAR -> t;
                case BACK -> Anim.easeOutBack(t);
                case SMOOTH -> t * t * (3 - 2 * t);
            };
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("mode", "Animation", Style.SMOOTH_SCALE));
    private final NumberSetting duration = add(new NumberSetting("grow_ms", "Duration", 340, 50, 1000, 10).unit(" ms"));
    private final NumberSetting speed = add(new NumberSetting("speed", "Speed", 1.0, 0.25, 3.0, 0.05).unit("x")
            .describe("Plays the animation faster or slower than its duration"));
    private final NumberSetting startScale = add(new NumberSetting("start_scale", "Starting scale", 0.3, 0.0, 1.0, 0.05)
            .describe("How big the block is when it appears"));
    private final EnumSetting<Easing> easing = add(new EnumSetting<>("easing", "Easing", Easing.EASE_OUT)
            .describe("The curve for Smooth Scale, Fade In, Slide Up and Glow (Bounce, Pop and Elastic have their own)"));
    private final NumberSetting transparency = add(new NumberSetting("transparency", "Transparency", 0.0, 0.0, 1.0, 0.05)
            .describe("How see-through the block starts (it ends solid); Fade In always starts fully clear"));
    private final dev.aqua.client.setting.ColorSetting glowColour = add(new dev.aqua.client.setting.ColorSetting("glow_colour", "Glow colour",
            0xFFC9A7FF, false, true));
    private final NumberSetting glowIntensity = add(new NumberSetting("glow_intensity", "Glow intensity", 0.6, 0.0, 1.0, 0.05)
            .describe("The glowing outline (strongest in Glow mode)"));
    private final BoolSetting white = add(new BoolSetting("white", "Starts white", true).describe("The block appears as pale light and takes its colours as it grows"));
    private final BoolSetting sparkle = add(new BoolSetting("sparkle", "Particles", true)
            .describe("A few sparks in the glow colour as the block lands"));
    private final NumberSetting maxAnimations = add(new NumberSetting("max_animations", "Most at once", 24, 1, 64, 1)
            .describe("When you place faster than this, the oldest animations finish at once"));

    private static final Set<Long> HIDDEN = ConcurrentHashMap.newKeySet();

    private record Pending(BlockPos pos, BlockState before, long time) {}

    private record Growing(BlockPos pos, BlockState state, long start, long rebuildAt) {}

    private final List<Pending> pending = new ArrayList<>();
    private final List<Growing> growing = new ArrayList<>();

    public PlaceAnimation() {
        super("place_animation", "Place Animation", "Blocks grow into place as you build (only on your screen).", Category.RENDER, false,
                "place", "build", "building", "block animation", "grow", "pop");
    }

    /** Whether the chunk mesher should leave this block out (any thread). */
    public static boolean hidden(BlockPos pos) {
        return !HIDDEN.isEmpty() && hidden(pos.asLong());
    }

    public static boolean hidden(long pos) {
        boolean h = !HIDDEN.isEmpty() && HIDDEN.contains(pos);
        if (h) {
            SKIPPED.incrementAndGet();
        }
        return h;
    }

    private static final java.util.concurrent.atomic.AtomicInteger SKIPPED = new java.util.concurrent.atomic.AtomicInteger();
    private int started;

    /** For the in-game tests: blocks left out of meshes, and animations started. */
    public static int skipped() {
        return SKIPPED.get();
    }

    public int started() {
        return started;
    }

    @Override
    public Phase phase() {
        return Phase.WORLD;
    }

    @Override
    protected void onDisable() {
        for (Long l : HIDDEN) {
            rebuild(BlockPos.fromLong(l));
        }
        HIDDEN.clear();
        pending.clear();
        growing.clear();
    }

    /** Blocks on their way belong to the world you left: none may stay hidden in the next one. */
    @Override
    public void onWorldChange() {
        HIDDEN.clear();
        pending.clear();
        growing.clear();
    }

    /** Called before you use a block in your hand on the world: guesses where a block will appear. */
    public void onUse(Hand hand, BlockHitResult hit) {
        if (!isEnabled() || mc.player == null || mc.world == null || !(mc.player.getStackInHand(hand).getItem() instanceof BlockItem)) {
            return;
        }
        BlockPos at = hit.getBlockPos();
        BlockPos target = mc.world.getBlockState(at).isReplaceable() ? at : at.offset(hit.getSide());
        pending.add(new Pending(target.toImmutable(), mc.world.getBlockState(target), System.currentTimeMillis()));
        // Hide it now, so the rebuild the placement schedules already leaves it out.
        HIDDEN.add(target.asLong());
    }

    @Override
    public void onTick() {
        if (mc.world == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Pending> it = pending.iterator();
        while (it.hasNext()) {
            Pending p = it.next();
            BlockState s = mc.world.getBlockState(p.pos());
            if (s != p.before() && !s.isAir()) {
                if (s.getRenderType() != net.minecraft.block.BlockRenderType.MODEL || mc.world.getBlockEntity(p.pos()) != null) {
                    // Chests, signs and other drawn-by-code blocks keep the game's own picture.
                    HIDDEN.remove(p.pos().asLong());
                    rebuild(p.pos());
                    it.remove();
                    continue;
                }
                while (growing.size() >= maxAnimations.i()) {
                    Growing old = growing.remove(0);
                    HIDDEN.remove(old.pos().asLong());
                    rebuild(old.pos());
                }
                growing.add(new Growing(p.pos(), s, now, 0));
                started++;
                if (sparkle.on()) {
                    sparkle(p.pos());
                }
                it.remove();
            } else if (now - p.time() > 400) {
                // Nothing was placed there: give the block back.
                HIDDEN.remove(p.pos().asLong());
                rebuild(p.pos());
                it.remove();
            }
        }
    }

    private void sparkle(BlockPos pos) {
        int c = glowColour.color();
        java.util.Random r = new java.util.Random();
        for (int i = 0; i < 10; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            Particles.spawn(pos.getX() + 0.5 + Math.cos(a) * 0.55, pos.getY() + 0.1, pos.getZ() + 0.5 + Math.sin(a) * 0.55,
                    (float) Math.cos(a) * 0.8f, 0.6f + r.nextFloat(), (float) Math.sin(a) * 0.8f, 0.5f, 0.05f, Colors.withAlpha(c, 1f), 2f, 3f);
        }
    }

    private void rebuild(BlockPos p) {
        if (mc.worldRenderer != null) {
            mc.worldRenderer.scheduleBlockRenders(p.getX(), p.getY(), p.getZ(), p.getX(), p.getY(), p.getZ());
        }
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (growing.isEmpty() || mc.world == null) {
            return;
        }
        long now = System.currentTimeMillis();
        float dur = duration.f() / speed.f();
        VertexConsumerProvider.Immediate imm = mc.getBufferBuilders().getEntityVertexConsumers();
        List<Growing> next = new ArrayList<>();
        for (Growing g : growing) {
            float t = (now - g.start()) / dur;
            long rebuildAt = g.rebuildAt();
            if (t >= 1f && rebuildAt == 0) {
                // Done: give the block back to its chunk and keep drawing it until the new mesh is in.
                HIDDEN.remove(g.pos().asLong());
                rebuild(g.pos());
                rebuildAt = now;
            }
            if (rebuildAt != 0 && now - rebuildAt > 250) {
                continue;
            }
            if (mc.world.getBlockState(g.pos()) != g.state()) {
                HIDDEN.remove(g.pos().asLong());
                rebuild(g.pos());
                continue;
            }
            next.add(new Growing(g.pos(), g.state(), g.start(), rebuildAt));
            draw(fx, imm, g, Math.min(1f, t));
        }
        growing.clear();
        growing.addAll(next);
        imm.draw();
    }

    private static float bounceOut(float t) {
        float n = 7.5625f, d = 2.75f;
        if (t < 1 / d) {
            return n * t * t;
        } else if (t < 2 / d) {
            t -= 1.5f / d;
            return n * t * t + 0.75f;
        } else if (t < 2.5 / d) {
            t -= 2.25f / d;
            return n * t * t + 0.9375f;
        }
        t -= 2.625f / d;
        return n * t * t + 0.984375f;
    }

    private static float elasticOut(float t) {
        if (t <= 0f || t >= 1f) {
            return t <= 0f ? 0f : 1f;
        }
        return (float) (Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * (2 * Math.PI / 3)) + 1);
    }

    private void draw(Fx fx, VertexConsumerProvider vcp, Growing g, float t) {
        BlockPos p = g.pos();
        float s0 = startScale.f();
        float e = easing.get().apply(t);
        float scale = 1f, oy = 0f;
        float alpha = 1f - transparency.f() * (1f - e);
        switch (style.get()) {
            case SMOOTH_SCALE, GLOW -> scale = s0 + (1f - s0) * e;
            case BOUNCE -> scale = s0 + (1f - s0) * bounceOut(t);
            case FADE_IN -> alpha = e;
            case SLIDE_UP -> {
                oy = -(1f - e) * 0.65f;
                alpha = Math.min(alpha, 0.2f + 0.8f * e);
            }
            case POP -> {
                float c1 = 2.6f, c3 = c1 + 1;
                float k = 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
                scale = s0 + (1f - s0) * k;
            }
            case ELASTIC -> scale = s0 + (1f - s0) * elasticOut(t);
        }
        scale = Math.max(0.01f, scale);
        var ms = fx.matrices;
        ms.push();
        ms.translate(p.getX() + 0.5 - fx.cam.x, p.getY() + 0.5 + oy - fx.cam.y, p.getZ() + 0.5 - fx.cam.z);
        ms.scale(scale, scale, scale);
        ms.translate(-0.5, -0.5, -0.5);
        // The light of the brightest open side (the block's own cell is dark: it is solid).
        int light = 0;
        for (net.minecraft.util.math.Direction d : net.minecraft.util.math.Direction.values()) {
            int l = WorldRenderer.getLightmapCoordinates(mc.world, p.offset(d));
            light = Math.max(light & 0xFFFF, l & 0xFFFF) | Math.max(light >>> 16, l >>> 16) << 16;
        }
        VertexConsumerProvider target = alpha < 0.995f ? new Translucent(vcp, Math.max(0f, alpha)) : vcp;
        mc.getBlockRenderManager().renderBlockAsEntity(g.state(), ms, target, light, OverlayTexture.getUv(white.on() ? (1f - t) * (1f - t * 0.5f) : 0f, false));
        ms.pop();
        float glowK = glowIntensity.f() * (style.is(Style.GLOW) ? 1f : 0.35f) * (1f - t);
        if (glowK > 0.01f) {
            outline(fx, vcp, p, oy, scale, glowK);
        }
    }

    /** A glowing outline around the growing block (Glow mode, and faintly in the others). */
    private void outline(Fx fx, VertexConsumerProvider vcp, BlockPos p, float oy, float scale, float k) {
        net.minecraft.client.render.VertexConsumer vc = vcp.getBuffer(dev.aqua.client.render.world.FxLayers.GLOW);
        int c = glowColour.color();
        double cx = p.getX() + 0.5, cy = p.getY() + 0.5 + oy, cz = p.getZ() + 0.5;
        double h = 0.5 * scale + 0.01;
        double[][] corners = new double[8][];
        for (int i = 0; i < 8; i++) {
            corners[i] = new double[]{cx + ((i & 1) == 0 ? -h : h), cy + ((i & 2) == 0 ? -h : h), cz + ((i & 4) == 0 ? -h : h)};
        }
        int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) {
            net.minecraft.util.math.Vec3d a = new net.minecraft.util.math.Vec3d(corners[e[0]][0], corners[e[0]][1], corners[e[0]][2]);
            net.minecraft.util.math.Vec3d b = new net.minecraft.util.math.Vec3d(corners[e[1]][0], corners[e[1]][1], corners[e[1]][2]);
            fx.ribbon(vc, a, b, 0.035f, 0.035f, Colors.fade(c, 0.9f * k), Colors.fade(c, 0.9f * k));
            fx.ribbon(vc, a, b, 0.14f, 0.14f, Colors.fade(c, 0.25f * k), Colors.fade(c, 0.25f * k));
        }
    }

    /** Draws a block see-through: every layer becomes the translucent block layer with the alpha scaled. */
    private static final class Translucent implements VertexConsumerProvider {
        private final VertexConsumerProvider base;
        private final float alpha;

        Translucent(VertexConsumerProvider base, float alpha) {
            this.base = base;
            this.alpha = alpha;
        }

        @Override
        public net.minecraft.client.render.VertexConsumer getBuffer(net.minecraft.client.render.RenderLayer layer) {
            return new Alpha(base.getBuffer(net.minecraft.client.render.TexturedRenderLayers.getBlockTranslucentCull()), alpha);
        }
    }

    private record Alpha(net.minecraft.client.render.VertexConsumer d, float alpha) implements net.minecraft.client.render.VertexConsumer {
        @Override
        public net.minecraft.client.render.VertexConsumer vertex(float x, float y, float z) {
            d.vertex(x, y, z);
            return this;
        }

        @Override
        public net.minecraft.client.render.VertexConsumer color(int r, int g, int b, int a) {
            d.color(r, g, b, Math.round(a * alpha));
            return this;
        }

        @Override
        public net.minecraft.client.render.VertexConsumer color(int argb) {
            d.color((Math.round((argb >>> 24) * alpha) << 24) | (argb & 0xFFFFFF));
            return this;
        }

        @Override
        public net.minecraft.client.render.VertexConsumer texture(float u, float v) {
            d.texture(u, v);
            return this;
        }

        @Override
        public net.minecraft.client.render.VertexConsumer overlay(int u, int v) {
            d.overlay(u, v);
            return this;
        }

        @Override
        public net.minecraft.client.render.VertexConsumer light(int u, int v) {
            d.light(u, v);
            return this;
        }

        @Override
        public net.minecraft.client.render.VertexConsumer normal(float x, float y, float z) {
            d.normal(x, y, z);
            return this;
        }

        @Override
        public net.minecraft.client.render.VertexConsumer lineWidth(float w) {
            d.lineWidth(w);
            return this;
        }
    }
}
