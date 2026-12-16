package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Random;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;

public final class JumpCircles extends Module implements WorldEffect {
    private final EnumSetting<JumpCircles.Style> style = this.add(new EnumSetting<>("style", "Style", JumpCircles.Style.CLASSIC));
    private final ColorSetting color = this.add(new ColorSetting("color", "Colour", -2653953, false, false));
    private final BoolSetting onJump = this.add(new BoolSetting("jump", "On jump", true));
    private final BoolSetting onLand = this.add(new BoolSetting("land", "Landing shockwave", true));
    private final NumberSetting radius = this.add(new NumberSetting("radius", "Size", 1.2, 0.5, 3.0, 0.1).unit(" blocks"));
    private final NumberSetting duration = this.add(new NumberSetting("duration", "Duration", 700.0, 200.0, 2000.0, 50.0).unit(" ms"));
    private final ArrayDeque<JumpCircles.Ring> rings = new ArrayDeque<>();
    private boolean wasOnGround = true;
    private double peak;
    private double lastGroundY;
    private boolean tracking;

    public JumpCircles() {
        super("jump_circles", "Jump Circles", "Rings at your feet when you jump and land.", Category.COSMETICS, false, "jump", "circles", "shockwave", "rings");
    }

    @Override
    public void onTick() {
        if (mc.player == null) {
            this.onDisable();
        } else {
            boolean var1 = mc.player.isOnGround();
            Vec3d var2 = mc.player.getEntityPos();
            double var3 = var2.y;
            if (!this.tracking) {
                this.tracking = true;
                this.wasOnGround = var1;
                this.peak = this.lastGroundY = var3;
            }

            if (this.wasOnGround && !var1 && mc.player.getVelocity().y > 0.1 && this.onJump.on()) {
                this.add(new JumpCircles.Ring(new Vec3d(var2.x, this.lastGroundY, var2.z), System.currentTimeMillis(), false));
            }

            if (!this.wasOnGround && var1 && this.onLand.on() && this.peak - var3 > 0.42) {
                this.add(new JumpCircles.Ring(var2, System.currentTimeMillis(), true));
            }

            if (var1) {
                this.lastGroundY = this.peak = var3;
            } else {
                this.peak = Math.max(this.peak, var3);
            }

            this.wasOnGround = var1;
        }
    }

    @Override
    protected void onDisable() {
        this.rings.clear();
        this.tracking = false;
    }

    private void add(JumpCircles.Ring var1) {
        this.rings.addLast(var1);

        while (this.rings.size() > 12) {
            this.rings.removeFirst();
        }
    }

    private void rune(Fx var1, VertexConsumer var2, JumpCircles.Ring var3, float var4, int var5, float var6) {
        double var7 = var3.pos.y + 0.02;
        var1.ring(var2, var3.pos.x, var7, var3.pos.z, var4, 0.05F, var5, 56);
        var1.ring(var2, var3.pos.x, var7, var3.pos.z, var4 * 0.99F, 0.3F, Colors.fade(var5, 0.22F), 56);
        var1.ring(var2, var3.pos.x, var7, var3.pos.z, var4 * 0.72F, 0.03F, var5, 48);
        double var9 = var6 * 1.4;

        for (int var11 = 0; var11 < 24; var11++) {
            double var12 = (Math.PI * 2) * var11 / 24.0 + var9;
            float var14 = var11 % 6 == 0 ? 0.12F : 0.06F;
            double var15 = var4 * 0.78;
            double var17 = var15 + var14 * var4;
            var1.line(
                var2,
                var3.pos.x + Math.cos(var12) * var15,
                var7 + 0.005,
                var3.pos.z + Math.sin(var12) * var15,
                var3.pos.x + Math.cos(var12) * var17,
                var7 + 0.005,
                var3.pos.z + Math.sin(var12) * var17,
                0.012F,
                var5
            );
        }

        var1.spark(var3.pos.x, var7 + 0.05, var3.pos.z, 0.25F * var4, Colors.fade(var5, 0.35F));
    }

    private void electric(Fx var1, VertexConsumer var2, JumpCircles.Ring var3, float var4, int var5, long var6) {
        double var8 = var3.pos.y + 0.03;
        byte var10 = 36;
        long var11 = var6 / 45L;
        Random var13 = new Random(var11 * 31L + var3.start);
        double var14 = 0.0;
        double var16 = 0.0;
        double var18 = 0.0;

        for (int var20 = 0; var20 <= var10; var20++) {
            double var21 = (Math.PI * 2) * var20 / var10;
            double var23 = var20 == var10 ? 0.0 : (var13.nextDouble() - 0.5) * 0.18 * var4;
            double var25 = var3.pos.x + Math.cos(var21) * (var4 + var23);
            double var27 = var3.pos.z + Math.sin(var21) * (var4 + var23);
            double var29 = var8 + var13.nextDouble() * 0.06;
            if (var20 > 0) {
                var1.line(var2, var14, var18, var16, var25, var29, var27, 0.02F, Colors.brighten(var5, 0.4F));
                var1.line(var2, var14, var18, var16, var25, var29, var27, 0.07F, Colors.fade(var5, 0.3F));
            }

            var14 = var25;
            var16 = var27;
            var18 = var29;
        }

        var1.ring(var2, var3.pos.x, var8 - 0.01, var3.pos.z, var4 * 1.02F, 0.35F, Colors.fade(var5, 0.18F), 40);
    }

    @Override
    public void renderWorld(Fx var1, VertexConsumerProvider var2) {
        long var3 = System.currentTimeMillis();
        VertexConsumer var5 = var2.getBuffer(FxLayers.GLOW);
        float var6 = this.duration.f();
        Iterator var7 = this.rings.iterator();

        while (var7.hasNext()) {
            JumpCircles.Ring var8 = (JumpCircles.Ring)var7.next();
            float var9 = (float)(var3 - var8.start) / (var8.landing ? var6 * 1.3F : var6);
            if (var9 >= 1.0F) {
                var7.remove();
            } else {
                float var10 = Anim.easeOutCubic(var9);
                float var11 = this.radius.f()
                    * (var8.landing ? 1.35F : 1.0F)
                    * (0.085F + 0.915F * var10)
                    * Math.min(1.5F, Aqua.ui().effectIntensity.f() + 0.3F);
                int var12 = Colors.fade(this.color.color(), (1.0F - var9) * 0.9F);
                switch ((JumpCircles.Style)this.style.get()) {
                    case CLASSIC:
                        float var13 = Math.min(0.125F, var11 * 0.7F);

                        for (int var14 = 4; var14 > 0; var14--) {
                            float var15 = var13 * var14 * 0.235F;
                            int var16 = var14 == 1
                                ? Colors.lerp(var12, var12 | 16777215, 0.75F)
                                : Colors.fade(var12, var14 == 2 ? 0.34F : (var14 == 3 ? 0.19F : 0.09F));
                            var1.ring(var5, var8.pos.x, var8.pos.y + 0.022, var8.pos.z, var11 + var15, 2.0F * var15, var16, 80);
                        }
                        break;
                    case RUNE:
                        this.rune(var1, var5, var8, var11, var12, var9);
                        break;
                    case ELECTRIC:
                        this.electric(var1, var5, var8, var11, var12, var3);
                }
            }
        }
    }

    private record Ring(Vec3d pos, long start, boolean landing) {
    }

    public static enum Style implements EnumSetting.Displayable {
        CLASSIC("Classic"),
        RUNE("Rune circle"),
        ELECTRIC("Electric");

        final String l;

        private Style(String var3) {
            this.l = var3;
        }

        @Override
        public String displayName() {
            return this.l;
        }
    }
}
