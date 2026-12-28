package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;

/**
 * Radiance: a line of light around your hands, what they hold and the mobs near you. Mobs are only outlined where you
 * can see them anyway: walls hide the light as they hide the mob.
 */
public final class ItemGlow extends Module {
    public static final RenderStateDataKey<Boolean> KEY = RenderStateDataKey.create(() -> "aqua:radiance");

    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFFB56CFF, false, true));
    private final BoolSetting hands = add(new BoolSetting("hands", "Hands and items", true));
    private final BoolSetting offhand = add(new BoolSetting("offhand", "Off-hand too", true)).visibleWhen(hands::on);
    private final BoolSetting mobs = add(new BoolSetting("mobs", "Mobs you can see", true).describe("Never through walls, and never players"));
    private final NumberSetting width = add(new NumberSetting("width", "Width", 1, 0.5, 2.5, 0.1).unit("x"));
    private final BoolSetting shimmer = add(new BoolSetting("shimmer", "Shimmer on items", false).describe("The moving shine of enchanted things"));

    public ItemGlow() {
        super("item_glow", "Radiance", "Glowing outlines on your hands, the items in them and the mobs around you.", Category.RENDER, false,
                "glint", "item chams", "shimmer", "enchant glow", "outline", "radiance", "glow");
    }

    public boolean offhand() {
        return offhand.on();
    }

    public boolean shimmer() {
        return shimmer.on();
    }

    public int color() {
        return 0xFF000000 | color.color() & 0xFFFFFF;
    }

    public float width() {
        return 0.022f * width.f();
    }

    /** Outline colour of a hand and its item, or 0. */
    public int hand(boolean main) {
        return isEnabled() && hands.on() && (main || offhand.on()) ? color() : 0;
    }

    public boolean outlines(LivingEntity e) {
        return isEnabled() && mobs.on() && e instanceof MobEntity && !e.isInvisible() && !e.isDead() && mc.player != null && e.squaredDistanceTo(mc.player) < 40 * 40;
    }
}
