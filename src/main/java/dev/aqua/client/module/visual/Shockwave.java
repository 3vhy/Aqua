package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;
import java.util.ArrayDeque;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;

public final class Shockwave extends Module implements WorldEffect {
    private final NumberSetting reach = this.add(new NumberSetting("reach", "Radius", 4.5, 1.0, 10.0, 0.25));
    private final NumberSetting speed = this.add(new NumberSetting("duration", "Duration", 900.0, 250.0, 2000.0, 50.0).unit(" ms"));
    private final ColorSetting color = this.add(new ColorSetting("color", "Colour", -4556554, false, false));
    private final dev.aqua.client.setting.BoolSetting lift = this.add(new dev.aqua.client.setting.BoolSetting("lift", "Ground lifts", true)
            .describe("The blocks around you rise and fall as the wave passes, with light between them"));
    private final ArrayDeque<Shockwave.Pulse> waves = new ArrayDeque<>();
    private final java.util.List<net.minecraft.client.render.model.BlockModelPart> parts = new java.util.ArrayList<>();
    private final net.minecraft.util.math.random.Random random = net.minecraft.util.math.random.Random.create();
    private boolean air;
    private double top;

    public Shockwave() {
        super("shockwave", "Shockwave", "A wave of light spreads from each landing.", Category.RENDER, false, "ground", "land", "jump");
    }

    @Override
    protected void onDisable() {
        this.air = false;
        this.waves.clear();
    }

    @Override
    public void onTick() {
        if (mc.player == null) {
            this.onDisable();
        } else {
            ClientPlayerEntity var1 = mc.player;
            double var2 = var1.getY();
            if (!var1.isOnGround()) {
                this.top = this.air ? Math.max(this.top, var2) : var2;
                this.air = true;
            } else if (this.air) {
                this.air = false;
                if (this.top - var2 > 0.32) {
                    this.waves.add(new Shockwave.Pulse(var1.getEntityPos(), System.nanoTime(), (float)Math.clamp(0.65 + (this.top - var2) * 0.15, 0.65, 1.5)));
                    if (this.waves.size() > 5) {
                        this.waves.removeFirst();
                    }
                }
            }
        }
    }

    @Override
    public void renderWorld(Fx var1, VertexConsumerProvider var2) {
        long var3 = System.nanoTime();

        while (!this.waves.isEmpty() && var3 - this.waves.peek().start > this.speed.d() * 1000000.0) {
            this.waves.remove();
        }

        if (!this.waves.isEmpty()) {
            if (this.lift.on()) {
                for (Shockwave.Pulse wave : this.waves) {
                    float t = (float) (var3 - wave.start) / (this.speed.f() * 1000000.0F);
                    this.lift(var1, var2, wave, t);
                }
            }
            VertexConsumer var5 = var2.getBuffer(FxLayers.GLOW);

            for (Shockwave.Pulse var6 : this.waves) {
                float var8 = (float)(var3 - var6.start) / (this.speed.f() * 1000000.0F);
                float var9 = 0.11F + this.reach.f() * (1.0F - (1.0F - var8) * (1.0F - var8)) * var6.energy;
                double var10 = var6.pos.x;
                double var12 = var6.pos.z;
                double var14 = var6.pos.y + 0.027;
                int var16 = Colors.fade(this.color.color(), (1.0F - var8) * (1.0F - var8));

                for (int var17 = 0; var17 < 10; var17++) {
                    float var18 = var9 - var17 * 0.07F;
                    if (var18 < 0.1F) {
                        break;
                    }

                    int var19 = var17 == 0 ? Colors.lerp(var16, var16 | 16777215, 0.7F) : Colors.fade(var16, 0.5F / (var17 + 0.2F));
                    var1.ring(var5, var10, var14, var12, var18, 0.071F, var19, 96);
                }

                var1.ring(var5, var10, var14, var12, var9 * 0.76F, 0.025F, Colors.fade(var16, 0.36F), 88);

                for (int var28 = 0; var28 < 40; var28++) {
                    double var29 = var28 * 2.39996;
                    double var20 = Math.cos(var29);
                    double var22 = Math.sin(var29);
                    double var24 = var9 * (0.7 + 0.3 * Math.sin(var28 * 2 + t(var8)));
                    double var26 = 0.27 * Math.sin(var8 * Math.PI) * (0.58 + 0.42 * Math.sin(var28 * 4));
                    var1.line(
                        var5,
                        var10 + var20 * var24,
                        var14 + var26,
                        var12 + var22 * var24,
                        var10 + var20 * (var24 + 0.07),
                        var14 + var26 + 0.035,
                        var12 + var22 * (var24 + 0.07),
                        0.016F,
                        var16
                    );
                }
            }
        }
    }

    /** The blocks under the wave, drawn again a little higher, with light in the gaps they leave. */
    private void lift(Fx fx, VertexConsumerProvider vcp, Pulse wave, float t) {
        float front = 0.3F + this.reach.f() * (1.0F - (1.0F - t) * (1.0F - t)) * wave.energy;
        int r = (int) Math.ceil(front + 1), y = net.minecraft.util.math.MathHelper.floor(wave.pos.y - 0.2);
        int cx = net.minecraft.util.math.MathHelper.floor(wave.pos.x), cz = net.minecraft.util.math.MathHelper.floor(wave.pos.z);
        float fade = 1.0F - t * t;
        int hot = Colors.lerp(this.color.color(), 0xFFFFFFFF, 0.35F), edge = this.color.color();
        var ms = fx.matrices;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                double d = Math.hypot(x + 0.5 - wave.pos.x, z + 0.5 - wave.pos.z);
                float near = (float) Math.max(0, 1 - Math.abs(d - front) / 1.35);
                float up = near * near * (3 - 2 * near) * 0.38F * fade * wave.energy;
                if (up < 0.012F) {
                    continue;
                }
                var at = new net.minecraft.util.math.BlockPos(x, y, z);
                var state = mc.world.getBlockState(at);
                if (!state.isFullCube(mc.world, at) || state.getRenderType() != net.minecraft.block.BlockRenderType.MODEL || !mc.world.getBlockState(at.up()).getCollisionShape(mc.world, at.up()).isEmpty()) {
                    continue;
                }
                ms.push();
                ms.translate(x - fx.cam.x, y + up - fx.cam.y, z - fx.cam.z);
                // In its own colours: grass and leaves are tinted by where they stand.
                parts.clear();
                random.setSeed(state.getRenderingSeed(at));
                mc.getBlockRenderManager().getModel(state).addParts(random, parts);
                mc.getBlockRenderManager().renderBlock(state, at, mc.world, ms, vcp.getBuffer(net.minecraft.client.render.BlockRenderLayers.getMovingBlockLayer(state)), false, parts);
                ms.pop();
                // Light rises out of the gap on each side, brightest at the ground.
                VertexConsumer glow = vcp.getBuffer(FxLayers.GLOW);
                org.joml.Matrix4f m = ms.peek().getPositionMatrix();
                float x0 = (float) (x - fx.cam.x), z0 = (float) (z - fx.cam.z), y0 = (float) (y + 1.002 - fx.cam.y), o = 0.004F;
                int low = Colors.withAlpha(hot, Math.min(1F, up * 9F)), high = Colors.withAlpha(edge, Math.min(0.85F, up * 4F));
                float[][] c = {{x0 - o, z0 - o}, {x0 + 1 + o, z0 - o}, {x0 + 1 + o, z0 + 1 + o}, {x0 - o, z0 + 1 + o}};
                for (int i = 0; i < 4; i++) {
                    float[] a = c[i], b = c[(i + 1) % 4];
                    glow.vertex(m, a[0], y0, a[1]).color(low);
                    glow.vertex(m, b[0], y0, b[1]).color(low);
                    glow.vertex(m, b[0], y0 + up, b[1]).color(high);
                    glow.vertex(m, a[0], y0 + up, a[1]).color(high);
                }
            }
        }
    }

    private static double t(float var0) {
        return var0 * 2.1;
    }

    private record Pulse(Vec3d pos, long start, float energy) {
    }
}
