package dev.aqua.gametest.sections;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.world.FxLayers;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/** Every mesh primitive and material side by side, in the lit pipeline. */
public final class MaterialsSection extends Section {
    private static volatile boolean draw;
    private static boolean registered;
    private static long quads;
    private static BakedMesh sheet;
    private static dev.aqua.client.render.surface.GuiSurface surface;

    private static BakedMesh sheet() {
        return BakedMesh.of(m -> {
            Material[] mats = {Material.MATTE, Material.CLOTH, Material.PLASTIC, Material.LACQUER, Material.STEEL, Material.CHROME, Material.GOLD, Material.GEM, Material.EMBER};
            int[] cols = {0xFFD0D4DA, 0xFF7A4FD0, 0xFF2FB6E8, 0xFFD03040, 0xFFB8C0CC, 0xFFEFF4FA, 0xFFFFC94A, 0xFF30E0A0, 0xFFFF7A20};
            for (int i = 0; i < mats.length; i++) {
                m.mat(mats[i]).sphere(-64 + i * 16, -40, 0, 6, 28, cols[i]);
                m.roundedBox(-70 + i * 16, -28, -6, -58 + i * 16, -16, 6, 2f, 4, cols[i]);
            }
            m.mat(Material.STEEL).extrudeBevel(new float[][]{{-70, 0}, {-30, -3}, {-22, 1}, {-30, 5}, {-70, 6}}, -1.2f, 1.2f, 1f, 0xFFC4CCD8, 0xFFF4F8FF, 0xFF9098A4);
            m.mat(Material.GOLD).torusZ(-6, 1, 0, 6, 1.6f, 32, 14, 0xFFFFC94A);
            m.mat(Material.LACQUER).lathe(14, 0, new float[][]{{0, -8}, {3, -7}, {5, -3}, {3, 0}, {3, 0}, {2, 2}, {5, 5}, {5, 7}}, 28, 0xFF3060E0);
            m.mat(Material.CLOTH).tube(new float[][]{{28, 6, 0, 3}, {34, -2, 0, 2.4f}, {42, 2, 2, 1.6f}, {48, -8, 0, 0.2f}}, 26, 14, 0xFFE05090);
            m.mat(Material.CHROME).capsule(56, 4, 0, 68, -6, 0, 2, 16, 0xFFEFF4FA);
        });
    }

    @Override
    protected void run() {
        if (!registered) {
            registered = true;
            WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
                if (!draw) {
                    return;
                }
                var mc = net.minecraft.client.MinecraftClient.getInstance();
                Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
                MatrixStack ms = ctx.matrices();
                ms.push();
                ms.translate(-cam.x + 0.5, -cam.y - 57.4, -cam.z + 6);
                ms.scale(-1 / 16f, -1 / 16f, 1 / 16f);
                sheet.draw(new Mesh(ms.peek(), dev.aqua.client.render.world.FxBuffers.provider().getBuffer(FxLayers.solid()), 1f));
                if (surface != null && surface.ready()) {
                    var v = dev.aqua.client.render.world.FxBuffers.provider().getBuffer(dev.aqua.client.render.surface.SurfaceLayers.of(surface.texture()));
                    var e = ms.peek();
                    v.vertex(e, -40, 14, -4).texture(0, 1).color(-1);
                    v.vertex(e, -40, 44, -4).texture(0, 0).color(-1);
                    v.vertex(e, 40, 44, -4).texture(1, 0).color(-1);
                    v.vertex(e, 40, 14, -4).texture(1, 1).color(-1);
                }
                dev.aqua.client.render.world.FxBuffers.flush();
                ms.pop();
            });
        }
        int before = problems();
        context.runOnClient(mc -> {
            sheet = sheet();
            quads = sheet.quads();
            mc.options.hudHidden = true;
            surface = new dev.aqua.client.render.surface.GuiSurface("test", 240, 90, 3);
            dev.aqua.client.render.surface.SurfaceQueue.beforeWorld("test", () -> surface.draw(ctx -> {
                dev.aqua.client.render.Glass.window(ctx, 6, 6, 228, 78, 14, 1f);
                dev.aqua.client.render.R2D.text(ctx, "GUI in the world", 20, 18, 14, dev.aqua.client.render.font.AquaFont.Weight.SEMIBOLD, -1);
                dev.aqua.client.render.R2D.pushClip(ctx, 20, 44, 60, 20);
                dev.aqua.client.render.Glass.accent(ctx, 20, 44, 90, 20, 10, 1f, 0f);
                dev.aqua.client.render.R2D.popClip(ctx);
                ctx.drawItem(new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD), 150, 46);
                ctx.drawText(mc.textRenderer, "vanilla text", 172, 50, -1, true);
            }));
        });
        command("time set noon");
        command("tp @a 0.5 -60 0.5 0 0");
        draw = true;
        ticks(10);
        shot("materials_sheet");
        draw = false;
        check(context.computeOnClient(mc -> surface.ready()), "GUI drawn into a texture and shown in the world");
        context.runOnClient(mc -> {
            dev.aqua.client.render.surface.SurfaceQueue.remove("test");
            surface.close();
            surface = null;
        });
        context.runOnClient(mc -> mc.options.hudHidden = false);
        context.setScreen(() -> new net.minecraft.client.gui.screen.Screen(net.minecraft.text.Text.literal("Glass")) {
            @Override
            public void render(net.minecraft.client.gui.DrawContext ctx, int mx, int my, float d) {
                float cx = width / 2f, cy = height / 2f;
                float[][] look = {{0.8f, 0f}, {0.8f, 0.35f}, {1f, 1f}};
                for (int i = 0; i < 3; i++) {
                    float x = cx - 190 + i * 130;
                    dev.aqua.client.render.R2D.glass(ctx, x, cy - 50, 120, 90, 18, 15, 0.2f, -1, 0x80202020, look[i][0], look[i][1]);
                    dev.aqua.client.render.R2D.glass(ctx, x + 30, cy + 50, 60, 22, 11, 15, 0.2f, -1, 0x80202020, look[i][0], look[i][1]);
                }
                dev.aqua.client.render.Glass.window(ctx, cx - 100, 20, 200, 60, 16, 1f);
            }

            @Override
            public void renderBackground(net.minecraft.client.gui.DrawContext ctx, int mx, int my, float d) {
                dev.aqua.client.render.Glass.backdrop(ctx, false);
            }
        });
        ticks(6);
        shot("materials_glass");
        context.setScreen(() -> null);
        check(quads > 1000, "Lit mesh primitives and materials baked and drawn (" + quads + " quads)");
        noProblemsSince(before, "Lit meshes");
    }
}
