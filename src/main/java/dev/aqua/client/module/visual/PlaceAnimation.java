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
        GROW("Grow"), POP("Pop"), DROP("Drop in"), RISE("Rise");
        private final String label;

        Style(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Style", Style.GROW));
    private final NumberSetting duration = add(new NumberSetting("duration", "Duration", 220, 80, 600, 10).unit(" ms"));
    private final BoolSetting sparkle = add(new BoolSetting("sparkle", "Sparkle", true)
            .describe("A few sparks in your accent colour as the block lands"));

    private static final Set<Long> HIDDEN = ConcurrentHashMap.newKeySet();

    private record Pending(BlockPos pos, BlockState before, long time) {}

    private record Growing(BlockPos pos, BlockState state, long start, long rebuildAt) {}

    private final List<Pending> pending = new ArrayList<>();
    private final List<Growing> growing = new ArrayList<>();

    public PlaceAnimation() {
        super("place_animation", "Place Animation", "Blocks grow into place as you build.", Category.RENDER, false,
                "place", "build", "building", "block animation", "grow", "pop");
    }

    /** Whether the chunk mesher should leave this block out (any thread). */
    public static boolean hidden(BlockPos pos) {
        boolean h = !HIDDEN.isEmpty() && HIDDEN.contains(pos.asLong());
        if (h) {
            skipped++;
        }
        return h;
    }

    private static volatile int skipped;
    private int started;

    /** For the in-game tests: blocks left out of meshes, and animations started. */
    public static int skipped() {
        return skipped;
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
        int c = Aqua.theme().accent();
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
        float dur = duration.f();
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

    private void draw(Fx fx, VertexConsumerProvider vcp, Growing g, float t) {
        BlockPos p = g.pos();
        float sx, sy, oy = 0f;
        switch (style.get()) {
            case POP -> {
                float k = Anim.easeOutBack(t);
                sx = sy = Math.max(0.02f, k);
            }
            case DROP -> {
                sx = sy = 1f;
                oy = (1f - Anim.easeOutCubic(t)) * 0.9f;
            }
            case RISE -> {
                sx = 1f;
                sy = Math.max(0.02f, Anim.easeOutCubic(t));
            }
            default -> {
                float k = Anim.easeOutCubic(t);
                sx = sy = Math.max(0.02f, 0.25f + 0.75f * k);
            }
        }
        var ms = fx.matrices;
        ms.push();
        ms.translate(p.getX() + 0.5 - fx.cam.x, p.getY() + oy - fx.cam.y, p.getZ() + 0.5 - fx.cam.z);
        ms.scale(sx, sy, sx);
        ms.translate(-0.5, 0, -0.5);
        // The light of the brightest open side (the block's own cell is dark: it is solid).
        int light = 0;
        for (net.minecraft.util.math.Direction d : net.minecraft.util.math.Direction.values()) {
            int l = WorldRenderer.getLightmapCoordinates(mc.world, p.offset(d));
            light = Math.max(light & 0xFFFF, l & 0xFFFF) | Math.max(light >>> 16, l >>> 16) << 16;
        }
        mc.getBlockRenderManager().renderBlockAsEntity(g.state(), ms, vcp, light, OverlayTexture.DEFAULT_UV);
        ms.pop();
    }
}
