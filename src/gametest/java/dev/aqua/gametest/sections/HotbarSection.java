package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.HudCost;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.util.FrameStats;

public final class HotbarSection extends Section {
    @Override
    protected void run() {
        String[] kit = {"netherite_sword[damage=17]", "diamond_pickaxe[damage=900]", "bow[damage=300]", "golden_apple 16",
                "pink_wool 64", "cooked_beef 64", "ender_pearl 16", "trident[damage=120]", "air"};
        command("gamemode survival @a");
        for (int i = 0; i < kit.length; i++) {
            command("item replace entity @a hotbar." + i + " with minecraft:" + kit[i]);
        }
        command("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
        command("item replace entity @a armor.chest with minecraft:iron_chestplate");
        command("xp set @a 34 levels");
        command("effect give @a speed 300 1");
        command("effect give @a strength 90 0");
        command("time set 6000");
        ticks(40);
        int[][] sizes = {{1280, 720}, {854, 480}, {1920, 1080}};
        for (int[] s : sizes) {
            context.getInput().resizeWindow(s[0], s[1]);
            context.runOnClient(mc -> { mc.getToastManager().clear(); mc.inGameHud.getChatHud().clear(false); });
            ticks(12);
            shot("base_" + s[0]);
        }
        context.getInput().resizeWindow(1280, 720);
        context.runOnClient(mc -> {
            for (HudWidget w : Aqua.hud().widgets()) {
                w.setEnabled(true, false);
            }
        });
        ticks(20);
        shot("base_all");
        context.runOnClient(mc -> mc.options.getMaxFps().setValue(260));
        ticks(40);
        context.runOnClient(mc -> HudCost.reset());
        ticks(60);
        pass(context.computeOnClient(mc -> String.format("all widgets: elements %.0f us, hotbar %.0f us, frame %.2f ms", HudCost.micros(0), HudCost.micros(1), FrameStats.frameTimeMs())));
        context.runOnClient(mc -> {
            for (HudWidget w : Aqua.hud().widgets()) {
                w.resetToDefaults();
            }
            HudCost.reset();
        });
        ticks(60);
        pass(context.computeOnClient(mc -> String.format("default widgets: elements %.0f us, hotbar %.0f us, frame %.2f ms", HudCost.micros(0), HudCost.micros(1), FrameStats.frameTimeMs())));
        context.runOnClient(mc -> mc.options.hudHidden = true);
        ticks(60);
        pass(context.computeOnClient(mc -> String.format("hidden: frame %.2f ms", FrameStats.frameTimeMs())));
        context.runOnClient(mc -> mc.options.hudHidden = false);
    }
}
