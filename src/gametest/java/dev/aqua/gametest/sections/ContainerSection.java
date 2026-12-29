package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.ContainerGlass;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** The inventory and other containers as glass: they look new and work as before. */
public final class ContainerSection extends Section {
    private void point(int slot) {
        double[] p = context.computeOnClient(mc -> {
            HandledScreen<?> s = (HandledScreen<?>) mc.currentScreen;
            var a = (dev.aqua.client.mixin.HandledScreenAccessor) s;
            var sl = s.getScreenHandler().slots.get(slot);
            double k = mc.getWindow().getScaleFactor();
            return new double[]{(a.aqua$x() + sl.x + 8) * k, (a.aqua$y() + sl.y + 8) * k};
        });
        context.getInput().setCursorPos(p[0], p[1]);
        ticks(4);
    }

    private void click(int slot) {
        point(slot);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(3);
    }

    private String item(int slot) {
        return context.computeOnClient(mc -> ((HandledScreen<?>) mc.currentScreen).getScreenHandler().slots.get(slot).getStack().getItem().toString());
    }

    @Override
    protected void run() {
        int problems = problems();
        context.getInput().resizeWindow(1920, 1080);
        command("gamemode survival @a");
        command("clear @a");
        String[] items = {"cherry_leaves 32", "purple_wool 16", "lantern 8", "spyglass", "pink_petals 24", "glow_berries 12", "torchflower 4", "cherry_planks 48",
                "end_rod 16", "sea_lantern 8", "amethyst_block 32", "amethyst_cluster 6", "allium 9", "pink_tulip 7"};
        for (int i = 0; i < items.length; i++) {
            command("item replace entity @a inventory." + i + " with minecraft:" + items[i]);
        }
        String[] bar = {"diamond_sword", "amethyst_shard 12", "spyglass", "lantern 3", "cherry_planks 64", "ender_pearl 16"};
        for (int i = 0; i < bar.length; i++) {
            command("item replace entity @a hotbar." + i + " with minecraft:" + bar[i]);
        }
        command("item replace entity @a armor.head with minecraft:diamond_helmet[damage=100]");
        command("item replace entity @a armor.chest with minecraft:netherite_chestplate[damage=300]");
        command("item replace entity @a armor.legs with minecraft:diamond_leggings");
        command("item replace entity @a armor.feet with minecraft:iron_boots[damage=150]");
        command("effect give @a speed 91 1");
        command("effect give @a night_vision 297 0");
        command("effect give @a resistance infinite 0");
        ticks(10);
        long before = context.computeOnClient(mc -> ContainerGlass.drawn());
        context.runOnClient(mc -> mc.setScreen(new InventoryScreen(mc.player)));
        ticks(6);
        point(12);
        check(context.computeOnClient(mc -> ContainerGlass.drawn()) > before, "The inventory is drawn as glass");
        shot("container_inventory");
        String what = item(20);
        click(20);
        click(34);
        check(item(34).equals(what) && item(20).equals("minecraft:air"), "Items still move between slots (" + what + ")");
        // The recipe book beside it.
        context.runOnClient(mc -> mc.player.getRecipeBook().setGuiOpen(net.minecraft.recipe.book.RecipeBookType.CRAFTING, true));
        context.runOnClient(mc -> mc.setScreen(new InventoryScreen(mc.player)));
        ticks(6);
        shot("container_recipes");
        context.runOnClient(mc -> mc.player.getRecipeBook().setGuiOpen(net.minecraft.recipe.book.RecipeBookType.CRAFTING, false));
        context.setScreen(() -> null);
        // Real containers in the world.
        command("tp @a 0.5 -60 0.5 0 30");
        command("setblock 2 -60 2 minecraft:chest");
        command("item replace block 2 -60 2 container.4 with minecraft:golden_apple 5");
        for (String[] c : new String[][]{{"chest", "chest"}, {"crafting_table", "crafting"}, {"furnace", "furnace"}, {"hopper", "hopper"}, {"dispenser", "dispenser"}}) {
            if (!c[0].equals("chest")) {
                command("setblock 2 -60 2 minecraft:" + c[0]);
            }
            ticks(6);
            context.runOnClient(mc -> mc.interactionManager.interactBlock(mc.player, net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.util.hit.BlockHitResult(
                    new net.minecraft.util.math.Vec3d(2.5, -59, 2.5), net.minecraft.util.math.Direction.UP, new net.minecraft.util.math.BlockPos(2, -60, 2), false)));
            ticks(10);
            boolean open = context.computeOnClient(mc -> mc.currentScreen instanceof HandledScreen<?> s && ContainerGlass.on(s));
            check(open, "Glass: " + c[0]);
            if (open) {
                point(0);
                shot("container_" + c[1]);
            }
            context.runOnClient(mc -> mc.player.closeHandledScreen());
            ticks(4);
        }
        // A server's own painted menu keeps its picture; plain shop titles become glass.
        for (boolean painted : new boolean[]{true, false}) {
            context.runOnClient(mc -> mc.setScreen(new GenericContainerScreen(GenericContainerScreenHandler.createGeneric9x6(0, new PlayerInventory(mc.player, new net.minecraft.entity.EntityEquipment())),
                    mc.player.getInventory(), Text.literal(painted ? "\uE001\uE102" : "§8Auction (Page 1)"))));
            ticks(5);
            check(context.computeOnClient(mc -> ContainerGlass.on((HandledScreen<?>) mc.currentScreen)) != painted, painted ? "A menu painted by the server is left alone" : "A server's plain menu is glass");
            shot(painted ? "container_painted" : "container_shop");
        }
        context.runOnClient(mc -> Aqua.ui().glassInventory.set(false));
        context.runOnClient(mc -> mc.setScreen(new InventoryScreen(mc.player)));
        ticks(4);
        shot("container_off");
        context.runOnClient(mc -> Aqua.ui().glassInventory.reset());
        context.setScreen(() -> null);
        command("effect clear @a");
        command("clear @a");
        creative();
        noProblemsSince(problems, "Containers");
        tags();
    }

    private void creative() {
        command("gamemode creative @a");
        ticks(10);
        long before = context.computeOnClient(mc -> ContainerGlass.drawn());
        context.runOnClient(mc -> mc.setScreen(new net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen(mc.player, mc.player.networkHandler.getEnabledFeatures(), false)));
        ticks(8);
        check(context.computeOnClient(mc -> ContainerGlass.drawn()) > before, "The Creative inventory is drawn as glass");
        point(12);
        shot("container_creative");
        click(12);
        String held = context.computeOnClient(mc -> ((HandledScreen<?>) mc.currentScreen).getScreenHandler().getCursorStack().getItem().toString());
        check(!held.equals("minecraft:air"), "An item is picked up from it (" + held + ")");
        click(45);
        check(item(45).equals(held), "And put into the hotbar");
        // Its tabs by their places: search (top right) and your own things (bottom right).
        tab(6, true);
        for (char c : "nether star".toCharArray()) {
            context.getInput().typeChar(c);
        }
        ticks(6);
        shot("container_creative_search");
        check(item(0).contains("star"), "The search finds things (" + item(0) + ")");
        tab(6, false);
        shot("container_creative_mine");
        check(context.computeOnClient(mc -> ((net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen) mc.currentScreen).isInventoryTabSelected()), "The tabs are clicked where they are seen");
        context.setScreen(() -> null);
        command("clear @a");
    }

    private void tab(int column, boolean top) {
        double[] p = context.computeOnClient(mc -> {
            var a = (dev.aqua.client.mixin.HandledScreenAccessor) mc.currentScreen;
            double k = mc.getWindow().getScaleFactor();
            return new double[]{(a.aqua$x() + a.aqua$width() - 27 * (7 - column) + 14) * k, (top ? a.aqua$y() - 14 : a.aqua$y() + a.aqua$height() + 14) * k};
        });
        context.getInput().setCursorPos(p[0], p[1]);
        ticks(2);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(5);
    }

    private void tags() {
        command("setblock 2 -60 2 minecraft:air");
        command("time set 13500");
        context.runOnClient(mc -> {
            Aqua.modules().byId("nametags").setEnabled(true, false);
            String[] names = {"Luna", "Kai", "Mira"};
            for (int i = 0; i < 3; i++) {
                var p = new net.minecraft.client.network.OtherClientPlayerEntity(mc.world, new com.mojang.authlib.GameProfile(new java.util.UUID(5, i), names[i]));
                p.setId(-7000 - i);
                p.setPosition(mc.player.getX() + (i - 1) * 2.2, mc.player.getY(), mc.player.getZ() + 5 - (i == 1 ? 0 : 1));
                p.setYaw(180);
                p.setHeadYaw(180);
                p.bodyYaw = 180;
                mc.world.addEntity(p);
            }
            mc.player.setYaw(0);
            mc.player.setPitch(4);
        });
        ticks(12);
        shot("nametag_cards");
        context.runOnClient(mc -> {
            for (int i = 0; i < 3; i++) {
                mc.world.removeEntity(-7000 - i, net.minecraft.entity.Entity.RemovalReason.DISCARDED);
            }
        });
        command("time set day");
    }
}
