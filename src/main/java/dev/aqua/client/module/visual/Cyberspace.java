package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;

/**
 * Cyberspace: the world becomes dark glass drawn in glowing lines along every block edge and around
 * every shape, under a dome of grid lines (drawn by {@link dev.aqua.client.render.WorldFx}). It only
 * restyles what you can already see.
 */
public final class Cyberspace extends Module {
    private final ColorSetting colour = add(new ColorSetting("colour", "Line colour", 0xFFC9A7FF, false, false));
    private final NumberSetting glow = add(new NumberSetting("glow", "Glow", 0.7, 0, 1, 0.05));
    private final NumberSetting width = add(new NumberSetting("width", "Line width", 0.02, 0.0, 0.08, 0.005)
            .describe("Extra width of the block edges, in blocks"));
    private final NumberSetting darkness = add(new NumberSetting("darkness", "Darkness", 0.6, 0, 1, 0.05));
    private final BoolSetting dome = add(new BoolSetting("dome", "Grid sky", true)
            .describe("A dome of grid lines in place of the sky"));

    public Cyberspace() {
        super("cyberspace", "Cyberspace", "Step into a digital dimension of light, wires and data.", Category.RENDER, false,
                "wireframe", "grid", "digital", "neon", "tron", "matrix", "cyber");
    }

    public int colour() {
        return colour.color();
    }

    public float glow() {
        return glow.f();
    }

    public float width() {
        return width.f();
    }

    public float darkness() {
        return darkness.f();
    }

    public float dome() {
        return dome.on() ? 1f : 0f;
    }
}
