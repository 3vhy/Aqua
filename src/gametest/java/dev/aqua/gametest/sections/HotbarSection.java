package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.HudCost;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.hud.hotbar.CustomHotbar;
import dev.aqua.client.util.FrameStats;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.util.Arm;

/**
 * The custom hotbar: geometry at every window size and GUI scale, each style, the status bars and
 * their states, off-hand side, chat, Creative, Spectator, mounts, cooldowns and item counts.
 */
public final class HotbarSection extends Section {
    private static CustomHotbar bar() {
        return Aqua.modules().get(CustomHotbar.class);
    }

    @Override
    protected void run() {
        int before = problems();
        kit();
        context.runOnClient(mc -> {
            for (HudWidget w : Aqua.hud().widgets()) {
                w.setEnabled(false, false);
            }
            bar().resetToDefaults();
            mc.options.getAttackIndicator().setValue(AttackIndicator.HOTBAR);
            mc.player.setPitch(4f);
        });
        ticks(20);
        sizes();
        styles();
        states();
        behaviour();
        cost();
        noProblemsSince(before, "Custom hotbar");
    }

    private void kit() {
        String[] kit = {"netherite_sword[damage=17]", "diamond_pickaxe[damage=900]", "bow[damage=300]", "golden_apple 16",
                "pink_wool 64", "cooked_beef 64", "ender_pearl 16", "trident[damage=120]", "air"};
        command("gamemode survival @a");
        command("clear @a");
        for (int i = 0; i < kit.length; i++) {
            command("item replace entity @a hotbar." + i + " with minecraft:" + kit[i]);
        }
        command("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
        command("item replace entity @a armor.chest with minecraft:iron_chestplate");
        command("item replace entity @a armor.legs with minecraft:iron_leggings");
        command("item replace entity @a inventory.0 with minecraft:arrow 47");
        command("item replace entity @a inventory.1 with minecraft:totem_of_undying");
        command("xp set @a 34 levels");
        command("xp set @a 60 points");
        command("time set 6000");
        command("gamerule advance_time false");
    }

    private void clean() {
        context.runOnClient(mc -> {
            mc.getToastManager().clear();
            mc.inGameHud.getChatHud().clear(false);
        });
        ticks(2);
    }

    private void select(int slot) {
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(slot));
    }

    /** What is wrong with the composition's geometry, or "". */
    private String geometry() {
        return context.computeOnClient(mc -> {
            StringBuilder s = new StringBuilder();
            float sw = mc.getWindow().getScaledWidth();
            float sh = mc.getWindow().getScaledHeight();
            float[] a = bar().bounds();
            float[] d = bar().dockBounds();
            if (a[0] < 0 || a[1] < 0 || a[0] + a[2] > sw || a[1] + a[3] > sh) {
                s.append("off screen; ");
            }
            if (Math.abs(d[0] + d[2] / 2 - sw / 2) > 0.6f) {
                s.append("not centred; ");
            }
            float min = 1000;
            float px = 1f / mc.getWindow().getScaleFactor();
            for (int i = 0; i < 9; i++) {
                float mirrored = sw - bar().slotCentre(8 - i);
                if (bar().highlightSlot() == 4f && Math.abs(bar().slotCentre(i) - mirrored) > px * 1.5f) {
                    s.append("slot ").append(i).append(" not mirrored; ");
                }
                if (i > 0) {
                    min = Math.min(min, bar().slotCentre(i) - bar().slotCentre(i - 1));
                }
            }
            if (min < 11) {
                s.append("slots too close ").append(min);
            }
            return s.toString();
        });
    }

    private void sizes() {
        int[][] sizes = {{854, 480}, {1280, 720}, {1920, 1080}};
        select(4);
        for (int[] s : sizes) {
            context.getInput().resizeWindow(s[0], s[1]);
            int max = context.computeOnClient(mc -> mc.getWindow().calculateScaleFactor(0, false));
            for (int g = 1; g <= Math.min(4, max); g++) {
                int gui = g;
                context.runOnClient(mc -> {
                    mc.options.getGuiScale().setValue(gui);
                    mc.onResolutionChanged();
                });
                ticks(12);
                String bad = geometry();
                check(bad.isEmpty(), "Hotbar is centred, even and on screen at " + s[0] + "x" + s[1] + ", GUI scale " + g + " " + bad);
            }
            context.runOnClient(mc -> {
                mc.options.getGuiScale().setValue(0);
                mc.onResolutionChanged();
            });
            clean();
            ticks(10);
            shot("dock_" + s[0]);
        }
        context.getInput().resizeWindow(1280, 720);
        ticks(6);
    }

    private void styles() {
        for (CustomHotbar.Style st : CustomHotbar.Style.values()) {
            set("hotbar", "style", "\"" + st.name() + "\"");
            select(st.ordinal() % 2 == 0 ? 2 : 6);
            ticks(14);
            clean();
            shot("style_" + st.name().toLowerCase(java.util.Locale.ROOT));
            String bad = geometry();
            check(bad.isEmpty(), "Style " + st.displayName() + " keeps its geometry " + bad);
        }
        set("hotbar", "style", "\"DOCK\"");
        for (CustomHotbar.Highlight h : CustomHotbar.Highlight.values()) {
            set("hotbar", "highlight", "\"" + h.name() + "\"");
            select(1);
            ticks(10);
            shot("highlight_" + h.name().toLowerCase(java.util.Locale.ROOT));
        }
        set("hotbar", "highlight", "\"GLASS\"");
        context.runOnClient(mc -> {
            mc.options.getMainArm().setValue(Arm.LEFT);
            mc.options.sendClientSettings();
        });
        ticks(20);
        clean();
        shot("left_handed");
        check(context.computeOnClient(mc -> mc.player.getMainArm() == Arm.LEFT), "Left-handed player is drawn mirrored");
        context.runOnClient(mc -> {
            mc.options.getMainArm().setValue(Arm.RIGHT);
            mc.options.sendClientSettings();
        });
        set("hotbar", "bars", "\"VANILLA\"");
        ticks(10);
        shot("vanilla_hearts");
        set("hotbar", "bars", "\"GLASS\"");
    }

    private float[] state(String what) {
        return context.computeOnClient(mc -> bar().barState(what));
    }

    private void states() {
        float full = state("health")[0];
        check(full > 0.98f, "Health bar is full at full health (" + full + ")");
        command("damage @p 9");
        ticks(3);
        float[] hit = state("health");
        shot("damage_flash");
        check(hit[1] > 0.02f, "Losing health flashes the bar (" + hit[1] + ")");
        ticks(16);
        float hp = context.computeOnClient(mc -> mc.player.getHealth() / mc.player.getMaxHealth());
        float drawn = state("health")[0];
        check(Math.abs(hp - drawn) < 0.06f && hp < 0.95f, "Health bar follows your health (" + hp + ", drawn " + drawn + ")");
        String[][] states = {{"absorption", "3"}, {"poison", "0"}, {"wither", "0"}, {"hunger", "2"}};
        float plain = state("health")[3];
        for (String[] s : states) {
            command("effect clear @a");
            command("effect give @a " + s[0] + " 20 " + s[1]);
            ticks(12);
            clean();
            shot("state_" + s[0]);
            if (s[0].equals("poison") || s[0].equals("wither")) {
                check(state("health")[3] != plain, "Health bar changes colour with " + s[0]);
            }
        }
        command("effect clear @a");
        command("effect give @a instant_health 1 5");
        // Under water: the air bar appears, and leaves again.
        command("execute at @p run fill ~-1 ~ ~-1 ~1 ~3 ~1 minecraft:water");
        ticks(45);
        check(state("air")[2] > 0.9f, "Air bar appears under water");
        clean();
        shot("under_water");
        command("execute at @p run fill ~-1 ~ ~-1 ~1 ~3 ~1 minecraft:air");
        ticks(60);
        check(state("air")[2] < 0.05f, "Air bar leaves once you have your breath back");
        // A horse: its health and jump strength replace nothing of yours.
        command("execute at @p run summon minecraft:horse ~ ~ ~ {Tame:1b,NoAI:1b,Tags:[\"hudhorse\"],equipment:{saddle:{id:\"minecraft:saddle\",count:1}}}");
        ticks(5);
        command("ride @p mount @e[tag=hudhorse,limit=1]");
        ticks(20);
        check(state("mount")[2] > 0.9f, "Mount health bar appears while riding");
        context.getInput().holdKey(o -> o.jumpKey);
        ticks(6);
        clean();
        shot("riding");
        context.getInput().releaseKey(o -> o.jumpKey);
        command("ride @p dismount");
        command("kill @e[tag=hudhorse]");
        ticks(20);
        check(state("mount")[2] < 0.05f, "Mount bar leaves when you get off");
    }

    private void behaviour() {
        // Counts beside the dock.
        select(2);
        ticks(4);
        int[] n = context.computeOnClient(mc -> bar().supplies());
        int[] real = context.computeOnClient(mc -> new int[]{mc.player.getInventory().count(net.minecraft.item.Items.ARROW),
                mc.player.getInventory().count(net.minecraft.item.Items.TOTEM_OF_UNDYING)});
        check(n[0] == real[0] && n[1] == real[1] && n[0] == 47, "Arrow and totem counts match the inventory (" + n[0] + ", " + n[1] + ")");
        select(0);
        ticks(4);
        check(context.computeOnClient(mc -> bar().supplies())[0] == -1, "Arrows are only counted with a bow in hand");
        // The name chip comes with a switch and goes after two seconds.
        select(3);
        ticks(4);
        check(context.computeOnClient(mc -> bar().nameShown()), "Name chip shows after switching");
        ticks(50);
        check(!context.computeOnClient(mc -> bar().nameShown()), "Name chip is gone two seconds later");
        // Cooldown sweep on a thrown pearl.
        context.runOnClient(mc -> mc.player.setPitch(-60f));
        select(6);
        ticks(4);
        context.getInput().pressKey(o -> o.useKey);
        ticks(5);
        float cd = context.computeOnClient(mc -> mc.player.getItemCooldownManager().getCooldownProgress(mc.player.getMainHandStack(), 0f));
        clean();
        shot("cooldown");
        check(cd > 0f, "Pearl is on cooldown while the sweep is drawn (" + cd + ")");
        context.runOnClient(mc -> mc.player.setPitch(4f));
        ticks(30);
        // The chat's text box never covers the dock.
        context.setScreen(() -> new ChatScreen("", false));
        ticks(12);
        float gap = context.computeOnClient(mc -> mc.getWindow().getScaledHeight() - 14 - (bar().dockBounds()[1] + bar().dockBounds()[3]));
        shot("chat_open");
        check(gap >= 0f, "The dock rises above the chat box (" + gap + ")");
        context.setScreen(() -> null);
        ticks(8);
        // A saved offset moves everything with it.
        float x0 = context.computeOnClient(mc -> bar().dockBounds()[0]);
        set("hotbar", "offset_x", "30");
        ticks(3);
        float x1 = context.computeOnClient(mc -> bar().dockBounds()[0]);
        check(Math.abs(x1 - x0 - 30f) < 0.6f, "Move sideways shifts the dock (" + (x1 - x0) + ")");
        set("hotbar", "offset_x", "0");
        command("title @p actionbar \"Action bar message\"");
        select(1);
        ticks(4);
        shot("action_bar");
        command("gamemode creative @a");
        ticks(12);
        clean();
        shot("creative");
        command("gamemode spectator @a");
        ticks(12);
        check(!context.computeOnClient(mc -> bar().active(mc.player)), "Spectators keep Minecraft's hotbar");
        command("gamemode survival @a");
        ticks(10);
    }

    private void cost() {
        context.runOnClient(mc -> {
            for (HudWidget w : Aqua.hud().widgets()) {
                w.resetToDefaults();
            }
            mc.options.getMaxFps().setValue(260);
        });
        ticks(30);
        context.runOnClient(mc -> HudCost.reset());
        ticks(60);
        pass(cost("default widgets"));
        context.runOnClient(mc -> {
            for (HudWidget w : Aqua.hud().widgets()) {
                w.setEnabled(true, false);
            }
        });
        ticks(30);
        context.runOnClient(mc -> HudCost.reset());
        ticks(60);
        pass(cost("all widgets"));
        context.runOnClient(mc -> {
            for (HudWidget w : Aqua.hud().widgets()) {
                w.resetToDefaults();
            }
            mc.options.hudHidden = true;
        });
        ticks(60);
        pass(cost("HUD hidden"));
        context.runOnClient(mc -> mc.options.hudHidden = false);
    }

    private String cost(String what) {
        return context.computeOnClient(mc -> String.format(java.util.Locale.ROOT, "%s: elements %.0f us, hotbar %.0f us, frame %.2f ms", what,
                HudCost.micros(HudCost.ELEMENTS), HudCost.micros(HudCost.HOTBAR), FrameStats.frameTimeMs()));
    }
}
