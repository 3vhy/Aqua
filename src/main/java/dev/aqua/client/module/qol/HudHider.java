package dev.aqua.client.module.qol;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.util.Identifier;

/** HUD Hider: takes single parts of the screen away, for a calmer picture or a recording. */
public final class HudHider extends Module {
    private final BoolSetting hotbar = add(new BoolSetting("hotbar", "Hotbar", false));
    private final BoolSetting health = add(new BoolSetting("health", "Hearts, food, armour and air", false));
    private final BoolSetting experience = add(new BoolSetting("experience", "Experience", false));
    private final BoolSetting itemName = add(new BoolSetting("item_name", "Item name", false));
    private final BoolSetting crosshair = add(new BoolSetting("crosshair", "Crosshair", false));
    private final BoolSetting scoreboard = add(new BoolSetting("scoreboard", "Scoreboard", true));
    private final BoolSetting boss = add(new BoolSetting("boss", "Boss bars", true));
    private final BoolSetting potions = add(new BoolSetting("effects", "Potion icons", true));
    private final BoolSetting titles = add(new BoolSetting("titles", "Big titles", false));
    private final BoolSetting chat = add(new BoolSetting("chat", "Chat", false).describe("It comes back while you type"));
    private final BoolSetting aqua = add(new BoolSetting("aqua", "Aqua's own HUD elements", false));

    public HudHider() {
        super("hud_hider", "HUD Hider", "Hides the parts of the screen you choose.", Category.UTILITY, false,
                "hide", "clean", "cinematic", "no scoreboard", "no hotbar", "screenshot");
    }

    /** Puts a switch before each part. Called once, after Aqua has put its own parts in place. */
    public static void register() {
        put(h -> h.hotbar, VanillaHudElements.HOTBAR);
        put(h -> h.health, VanillaHudElements.HEALTH_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.AIR_BAR, VanillaHudElements.MOUNT_HEALTH);
        put(h -> h.experience, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL);
        put(h -> h.itemName, VanillaHudElements.HELD_ITEM_TOOLTIP);
        put(h -> h.crosshair, VanillaHudElements.CROSSHAIR);
        put(h -> h.scoreboard, VanillaHudElements.SCOREBOARD);
        put(h -> h.boss, VanillaHudElements.BOSS_BAR);
        put(h -> h.potions, VanillaHudElements.STATUS_EFFECTS);
        put(h -> h.titles, VanillaHudElements.TITLE_AND_SUBTITLE);
        put(h -> h.chat, VanillaHudElements.CHAT);
    }

    private static void put(java.util.function.Function<HudHider, BoolSetting> which, Identifier... parts) {
        for (Identifier id : parts) {
            HudElementRegistry.replaceElement(id, before -> (ctx, tick) -> {
                HudHider h = Aqua.modules() == null ? null : Aqua.modules().get(HudHider.class);
                if (h == null || !h.isEnabled() || !which.apply(h).on()) {
                    before.render(ctx, tick);
                }
            });
        }
    }

    /** Whether Aqua's own elements are hidden. */
    public static boolean ownHidden() {
        HudHider h = Aqua.modules() == null ? null : Aqua.modules().get(HudHider.class);
        return h != null && h.isEnabled() && h.aqua.on();
    }
}
