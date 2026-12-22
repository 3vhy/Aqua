package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.menu.MenuScreen;
import dev.aqua.client.spatial.AirWindow;
import dev.aqua.client.spatial.AirWindows;
import dev.aqua.client.spatial.ScreenContent;
import dev.aqua.client.spatial.Spatial;
import dev.aqua.client.spatial.Windows;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.function.Function;

/** Windows in the air and the VR home, used as a player does: look at something and click. */
@SuppressWarnings("UnstableApiUsage")
public final class SpatialSection extends Section {
    /** A small screen with a button, a text field and a second page. */
    private static final class Demo extends Screen {
        int pressed;
        TextFieldWidget field;
        final int page;

        Demo(int page) {
            super(Text.literal(page == 0 ? "Demo" : "Second page"));
            this.page = page;
        }

        @Override
        protected void init() {
            String old = field == null ? "" : field.getText();
            field = addDrawableChild(new TextFieldWidget(textRenderer, width / 2 - 100, 60, 200, 20, Text.literal("Name")));
            field.setText(old);
            addDrawableChild(ButtonWidget.builder(Text.literal("Count " + pressed), b -> b.setMessage(Text.literal("Count " + ++pressed)))
                    .dimensions(width / 2 - 100, 100, 98, 20).tooltip(Tooltip.of(Text.literal("Adds one"))).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Next page"), b -> client.setScreen(new Demo(1))).dimensions(width / 2 + 2, 100, 98, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 - 100, height - 30, 200, 20).build());
        }

        @Override
        public void render(DrawContext ctx, int mx, int my, float delta) {
            super.render(ctx, mx, my, delta);
            ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 30, 0xFFFFFFFF);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }

    private <T> T on(Function<MinecraftClient, T> f) {
        return context.computeOnClient(f::apply);
    }

    private AirWindow top() {
        return on(mc -> {
            AirWindow last = null;
            for (AirWindow w : Windows.all()) {
                if (!w.closing()) {
                    last = w;
                }
            }
            return last;
        });
    }

    /** Turns the player's head so the middle of the view is on a point of a window. */
    private void aim(AirWindow w, float x, float y) {
        context.runOnClient(mc -> look(mc, w.panel.world(x, y, 0)));
        ticks(2);
    }

    private static void look(MinecraftClient mc, Vec3d to) {
        Vec3d d = to.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        mc.player.setPitch((float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    private void click(AirWindow w, float x, float y) {
        aim(w, x, y);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(2);
    }

    /** Moves the player on the server, facing a point, and waits for the view to settle. */
    private void stand(double x, double z, Vec3d at) {
        command(String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f", x, floor, z));
        ticks(6);
        context.runOnClient(mc -> look(mc, at));
        ticks(4);
    }

    private double floor;

    @Override
    protected void run() {
        int before = problems();
        context.runOnClient(mc -> Windows.closeAll(true));
        command("gamemode creative @a");
        command("time set 6000");
        command("weather clear");
        ticks(5);
        floor = on(mc -> mc.player.getY());
        double px = on(mc -> mc.player.getX()), pz = on(mc -> mc.player.getZ());
        // Something to look at through the glass, and something that would break if clicks leaked.
        BlockPos wall = on(mc -> mc.player.getBlockPos().add(0, 0, 4));
        command("fill " + (wall.getX() - 6) + " " + wall.getY() + " " + wall.getZ() + " " + (wall.getX() + 6) + " " + (wall.getY() + 3) + " " + wall.getZ() + " oak_planks");
        command("setblock " + (wall.getX() + 2) + " " + (wall.getY() + 2) + " " + wall.getZ() + " sea_lantern");
        command("setblock " + (wall.getX() - 3) + " " + (wall.getY() + 1) + " " + wall.getZ() + " red_wool");
        command("give @a stone 64");
        context.runOnClient(mc -> {
            mc.player.setYaw(0);
            mc.player.setPitch(0);
        });
        ticks(10);

        // --- the Aqua menu, opened with its key
        context.getInput().pressKey(GLFW.GLFW_KEY_K);
        ticks(30);
        AirWindow menu = top();
        check(menu != null && on(mc -> mc.currentScreen == null && menu.content instanceof ScreenContent c && c.screen() instanceof MenuScreen),
                "K opens the Aqua menu on a window in the air and the game goes on");
        if (menu == null) {
            return;
        }
        shot("spatial_menu_front");
        Vec3d place = menu.panel.pos;

        // Toggle a module by looking and clicking.
        float[] card = on(mc -> {
            for (dev.aqua.client.module.Module m : Aqua.modules().all()) {
                double[] c = MenuScreen.cardCenter(m.id());
                if (c != null && c[1] / 2 > 60 && c[1] / 2 < 300) {
                    target = m.id();
                    double k = 2 * dev.aqua.client.design.Logical.pixelRatio();
                    return new float[]{(float) (c[0] / k), (float) (c[1] / k)};
                }
            }
            return null;
        });
        check(card != null, "The menu in the air shows modules");
        int blocks = countBlocks(wall);
        if (card != null) {
            boolean was = on(mc -> Aqua.modules().byId(target).isEnabled());
            click(menu, card[0], card[1]);
            ticks(5);
            check(on(mc -> Aqua.modules().byId(target).isEnabled()) != was, "Looking at the card of '" + target + "' and clicking toggles it");
            click(menu, card[0], card[1]);
            ticks(5);
            check(on(mc -> Aqua.modules().byId(target).isEnabled()) == was, "Clicking again sets it back");
        }
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(15);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        ticks(4);
        check(countBlocks(wall) == blocks, "No block was broken or placed behind the window");

        // --- walk round it
        stand(px + 2.4, pz + 1.2, place);
        shot("spatial_menu_side");
        stand(px + 0.3, pz + 3.3, place);
        shot("spatial_menu_behind");
        check(on(mc -> Windows.pointed() == null), "From behind the window takes no clicks");
        stand(px, pz - 5, place);
        shot("spatial_menu_far");
        check(menu.panel.pos.equals(place), "The window stayed where it was while walking round it");

        // --- clicks beside it reach the world
        stand(px, pz, place);
        BlockPos edge = wall.add(5, 1, 0);
        command("setblock " + edge.getX() + " " + edge.getY() + " " + (edge.getZ() - 1) + " glass");
        ticks(3);
        context.runOnClient(mc -> look(mc, Vec3d.ofCenter(edge.add(0, 0, -1))));
        ticks(4);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(4);
        check(on(mc -> mc.world.getBlockState(edge.add(0, 0, -1)).isAir()), "Beside the window a click breaks the block as always");

        // --- close button
        click(menu, menu.panel.w / 2 - AirWindow.CHROME_W / 2 + 22, menu.panel.h + AirWindow.CHROME_GAP + 19);
        ticks(15);
        check(on(mc -> Windows.all().isEmpty()), "The close button under the window closes it");

        // --- a demo screen: field, navigation, resize, pin
        context.runOnClient(mc -> {
            mc.player.setYaw(0);
            mc.player.setPitch(0);
            Spatial.openInAir(new Demo(0));
        });
        ticks(20);
        AirWindow demo = top();
        Demo d = (Demo) ((ScreenContent) demo.content).screen();
        click(demo, 320 - 50, 110);
        check(d.pressed == 1, "A vanilla button works in the air (" + d.pressed + ")");
        click(demo, 320, 70);
        check(on(mc -> Windows.typing() == demo), "Clicking a text field starts typing");
        Vec3d stood = on(mc -> mc.player.getEntityPos());
        context.getInput().typeChars("wasd kj");
        context.getInput().holdKey(GLFW.GLFW_KEY_W);
        ticks(8);
        context.getInput().releaseKey(GLFW.GLFW_KEY_W);
        ticks(2);
        check("wasd kj".equals(d.field.getText()), "Typed text arrives in the field: '" + d.field.getText() + "'");
        check(on(mc -> mc.player.getEntityPos().distanceTo(stood)) < 0.01 && on(mc -> Windows.all().size()) == 1, "While typing no movement or module key fires");
        aim(demo, 270, 110);
        ticks(12);
        shot("spatial_demo_typing");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(3);
        check(on(mc -> Windows.typing() == null && mc.currentScreen == null), "Escape lets go of the field and opens nothing");
        context.getInput().holdKeyFor(GLFW.GLFW_KEY_S, 4);
        ticks(4);
        check(on(mc -> mc.player.getEntityPos().distanceTo(stood)) > 0.05, "Movement keys work again");
        stand(px, pz, demo.panel.pos);
        click(demo, 320 + 50, 110);
        ticks(4);
        check(on(mc -> mc.currentScreen == null && ((ScreenContent) demo.content).screen() instanceof Demo p && p.page == 1), "A screen opened from a window stays in that window");

        // Resize with the lower right corner.
        aim(demo, demo.panel.w + 6, demo.panel.h + 6);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(2);
        aimFixed(demo, 520, 300);
        ticks(4);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(4);
        check(demo.panel.w < 560 && demo.panel.h < 330, "Dragging a corner resizes the window (" + demo.panel.w + " x " + demo.panel.h + ")");
        // Move with the bar.
        Vec3d was = demo.panel.pos;
        aim(demo, demo.panel.w / 2, demo.panel.h + AirWindow.CHROME_GAP + 19);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(2);
        context.runOnClient(mc -> mc.player.setYaw(mc.player.getYaw() - 35));
        ticks(15);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(2);
        check(demo.panel.pos.distanceTo(was) > 0.8, "Dragging the bar moves the window");
        shot("spatial_demo_moved");
        check(on(mc -> mc.world.getBlockState(wall.add(0, 1, 0)).isAir()) == false, "Still nothing broken");
        noProblemsSince(before, "Windows in the air");
    }

    private String target = "";

    private void aimFixed(AirWindow w, float x, float y) {
        Vec3d to = w.panel.world(x, y, 0);
        context.runOnClient(mc -> look(mc, to));
        ticks(2);
    }

    private int countBlocks(BlockPos wall) {
        return on(mc -> {
            int n = 0;
            for (int x = -7; x <= 7; x++) {
                for (int y = 0; y <= 5; y++) {
                    for (int z = -5; z <= 1; z++) {
                        n += mc.world.getBlockState(wall.add(x, y, z)).isAir() ? 0 : 1;
                    }
                }
            }
            return n;
        });
    }
}
