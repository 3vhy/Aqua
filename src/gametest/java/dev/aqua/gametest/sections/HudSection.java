package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudManager;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.hud.hotbar.CustomHotbar;
import dev.aqua.client.hud.editor.HudEditorScreen;
import dev.aqua.client.hud.island.Island;
import dev.aqua.client.hud.widgets.EffectsWidget;
import dev.aqua.client.hud.widgets.IslandWidget;
import dev.aqua.client.render.Icon;

/** HUD elements: default layout at every size, stacking, size variants and the Island. */
public final class HudSection extends Section {
    private static final int[][] SIZES = {{854, 480}, {1280, 720}, {1920, 1080}};

    @Override
    protected void run() {
        int before = problems();
        String[] kit = {"netherite_sword[damage=17]", "diamond_pickaxe[damage=900]", "bow[damage=300]", "golden_apple 16", "pink_wool 64"};
        command("gamemode survival @a");
        command("clear @a");
        for (int i = 0; i < kit.length; i++) {
            command("item replace entity @a hotbar." + i + " with minecraft:" + kit[i]);
            command("item replace entity @a inventory." + i * 3 + " with minecraft:" + kit[i]);
        }
        command("item replace entity @a armor.head with minecraft:diamond_helmet[damage=200]");
        command("item replace entity @a armor.chest with minecraft:iron_chestplate[damage=100]");
        command("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
        command("time set 6000");
        command("weather clear");
        command("effect clear @a");
        command("effect give @a speed 300 1");
        command("effect give @a strength 90 0");
        command("scoreboard objectives add hudtest dummy \"Test server\"");
        command("scoreboard objectives setdisplay sidebar hudtest");
        for (String s : new String[]{"Kills 12", "Deaths 3", "Online 48"}) {
            command("scoreboard players set " + s.split(" ")[0] + " hudtest " + s.split(" ")[1]);
        }
        reset();
        layouts();
        sizes();
        island();
        noProblemsSince(before, "HUD elements");
    }

    private void reset() {
        context.runOnClient(mc -> {
            for (HudWidget w : Aqua.hud().widgets()) {
                w.resetToDefaults();
            }
            Aqua.modules().get(CustomHotbar.class).resetToDefaults();
            HudEditorScreen.autoArrange();
            mc.player.setPitch(-4f);
        });
        ticks(20);
        clean();
    }

    private void clean() {
        context.runOnClient(mc -> {
            mc.getToastManager().clear();
            mc.inGameHud.getChatHud().clear(false);
        });
        ticks(2);
    }

    private void on(String... ids) {
        context.runOnClient(mc -> {
            for (String id : ids) {
                Aqua.modules().byId(id).setEnabled(true, false);
            }
        });
        ticks(16);
    }

    /** Elements that are off the screen, cover another or cover the hotbar; "" when all is well. */
    private String faults() {
        return context.computeOnClient(mc -> {
            StringBuilder s = new StringBuilder();
            float sw = HudManager.screenW();
            float sh = HudManager.screenH();
            var list = Aqua.hud().widgets().stream().filter(w -> w.isEnabled() && w.hasContent()).toList();
            float u = HudManager.unit();
            float[] bar = Aqua.modules().get(CustomHotbar.class).bounds();
            for (int i = 0; i < list.size(); i++) {
                HudWidget a = list.get(i);
                if (a.sx < -1 || a.sy < -1 || a.sx + a.sw > sw + 1 || a.sy + a.sh > sh + 1) {
                    s.append(a.id()).append(" off screen; ");
                }
                if (a.sx < (bar[0] + bar[2]) / u && a.sx + a.sw > bar[0] / u && a.sy < (bar[1] + bar[3]) / u && a.sy + a.sh > bar[1] / u) {
                    s.append(a.id()).append(" on the hotbar; ");
                }
                for (int j = i + 1; j < list.size(); j++) {
                    HudWidget b = list.get(j);
                    if (a.sx < b.sx + b.sw - 2 && a.sx + a.sw > b.sx + 2 && a.sy < b.sy + b.sh - 2 && a.sy + a.sh > b.sy + 2) {
                        s.append(a.id()).append(" covers ").append(b.id()).append("; ");
                    }
                }
            }
            return s.toString();
        });
    }

    private void layouts() {
        for (int[] s : SIZES) {
            context.getInput().resizeWindow(s[0], s[1]);
            ticks(16);
            clean();
            shot("hud_default_" + s[0]);
            String bad = faults();
            check(bad.isEmpty(), "Default HUD: nothing overlaps or leaves the screen at " + s[0] + "x" + s[1] + " " + bad);
        }
        float[] col = context.computeOnClient(mc -> {
            HudWidget a = (HudWidget) Aqua.modules().byId("performance");
            HudWidget b = (HudWidget) Aqua.modules().byId("position");
            return new float[]{a.sx, b.sx, a.sw, b.sw};
        });
        check(Math.abs(col[0] - col[1]) < 1f && Math.abs(col[2] - col[3]) < 1.5f, "Elements in one column share both edges (" + col[2] + ", " + col[3] + ")");
        // A busy HUD in the smallest and the usual window.
        on("keystrokes", "network", "cps", "clock", "status_bar", "item_counter", "armor");
        context.getInput().resizeWindow(1920, 1080);
        ticks(16);
        clean();
        shot("hud_busy_1920");
        String bad = faults();
        check(bad.isEmpty(), "A busy HUD keeps itself apart at 1920x1080 " + bad);
        context.getInput().resizeWindow(1280, 720);
        ticks(16);
        shot("hud_busy_1280");
        bad = faults();
        check(bad.isEmpty(), "A busy HUD keeps itself apart at 1280x720 " + bad);
        // Boss bars push the top centre down, and let it back up.
        float y0 = context.computeOnClient(mc -> ((HudWidget) Aqua.modules().byId("status_bar")).sy);
        command("bossbar add aqua:hud \"Boss\"");
        command("bossbar set aqua:hud players @a");
        ticks(16);
        float y1 = context.computeOnClient(mc -> ((HudWidget) Aqua.modules().byId("status_bar")).sy);
        float boss = context.computeOnClient(mc -> 17f / HudManager.unit());
        shot("hud_boss_bar");
        check(y1 >= boss, "Top-centre elements stand clear of a boss bar (" + y0 + " to " + y1 + ")");
        command("bossbar remove aqua:hud");
        ticks(20);
        float y2 = context.computeOnClient(mc -> ((HudWidget) Aqua.modules().byId("status_bar")).sy);
        check(Math.abs(y2 - y0) < 1.5f, "They return when it is gone (" + y2 + ")");
        context.getInput().resizeWindow(1920, 1080);
        reset();
        on("keybinds", "inventory", "weather_card", "session_timer", "server_address", "account", "island", "music_card", "keystrokes");
        clean();
        shot("hud_cards_1920");
    }

    private void sizes() {
        reset();
        on("network", "clock", "cps", "session_timer", "account", "armor", "item_counter");
        float[] h = new float[3];
        for (RowWidget.Size size : RowWidget.Size.values()) {
            context.runOnClient(mc -> {
                for (HudWidget w : Aqua.hud().widgets()) {
                    if (w instanceof RowWidget r) {
                        r.size.set(size);
                    }
                }
                ((EffectsWidget) Aqua.modules().byId("effects")).style.set(EffectsWidget.Style.values()[size.ordinal()]);
            });
            ticks(14);
            h[size.ordinal()] = context.computeOnClient(mc -> ((HudWidget) Aqua.modules().byId("clock")).sh);
            shot("hud_size_" + size.name().toLowerCase(java.util.Locale.ROOT));
        }
        check(h[0] < h[1] && h[1] < h[2], "Compact, Standard and Expanded grow in that order (" + h[0] + ", " + h[1] + ", " + h[2] + ")");
        reset();
    }

    private void island() {
        on("island");
        context.runOnClient(mc -> ((HudWidget) Aqua.modules().byId("island")).setLayout(Anchor.TOP_CENTER, 0, 90));
        ticks(10);
        check(context.computeOnClient(mc -> ((IslandWidget) Aqua.modules().byId("island")).showing()).equals("brand"), "The Island shows the brand when idle");
        float slim = context.computeOnClient(mc -> ((HudWidget) Aqua.modules().byId("island")).sh);
        shot("island_idle");
        context.runOnClient(mc -> Island.post(new Island.Activity("test", Icon.TIMER, 0xFFFF9F2E, "Bread in the oven", "Ready in a minute", "", 0.65f, Island.NORMAL, 0)));
        ticks(14);
        float tall = context.computeOnClient(mc -> ((HudWidget) Aqua.modules().byId("island")).sh);
        shot("island_activity");
        check(tall > slim + 15, "It grows for a live activity (" + slim + " to " + tall + ")");
        context.runOnClient(mc -> Island.toast(Icon.CHECK, 0xFF35C46A, "Saved", "Your layout is safe", 1500));
        ticks(10);
        boolean toast = context.computeOnClient(mc -> ((IslandWidget) Aqua.modules().byId("island")).showing().toString().startsWith("toast"));
        check(toast, "A message comes before a live activity");
        shot("island_toast");
        ticks(40);
        check(context.computeOnClient(mc -> ((IslandWidget) Aqua.modules().byId("island")).showing()).equals("test"), "Then the activity is back");
        context.runOnClient(mc -> Island.end("test"));
        ticks(20);
        float back = context.computeOnClient(mc -> ((HudWidget) Aqua.modules().byId("island")).sh);
        check(Math.abs(back - slim) < 2f, "And it folds again when that ends (" + back + ")");
        reset();
    }
}
