package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;

/**
 * "World Lighting" (R1) adapted to colour grading: a light tint over the world. It never increases
 * brightness or gamma.
 */
public final class WorldTint extends Module {
    private final ColorSetting color = add(new ColorSetting("color", "Tint", 0xFF52E4F2, false, true));
    private final NumberSetting strength = add(new NumberSetting("strength", "Strength", 0.12, 0.02, 0.35, 0.01));

    public WorldTint() {
        super("world_tint", "World Tint", "A soft tint over the world, under the HUD.", Category.RENDER, false,
                "world lighting", "colour grading", "filter");
    }

    public int color() {
        return color.color();
    }

    public float strength() {
        return strength.f();
    }
}
