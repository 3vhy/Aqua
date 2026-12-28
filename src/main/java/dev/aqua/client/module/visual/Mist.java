package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Ground;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.util.math.Vec3d;

/** Mist: thick in the valleys, thin on the hills, drifting slowly (drawn by {@link dev.aqua.client.render.WorldFx}). */
public final class Mist extends Module {
    private final NumberSetting density = add(new NumberSetting("density", "Density", 0.5, 0.05, 1.0, 0.05));
    private final NumberSetting height = add(new NumberSetting("height", "Height", 9, 2, 40, 1).unit(" blocks")
            .describe("How far up from the low ground it reaches"));
    private final NumberSetting wisps = add(new NumberSetting("wisps", "Wisps", 0.7, 0.0, 1.0, 0.05).describe("How uneven it is as it drifts by"));
    private final NumberSetting light = add(new NumberSetting("light", "Light through it", 0.7, 0.0, 1.0, 0.05));
    private final ColorSetting colour = add(new ColorSetting("colour", "Colour", 0xFFE4D6F2, false, false));
    private final BoolSetting night = add(new BoolSetting("night", "Darker at night", true));

    private float floor = Float.NaN;

    public Mist() {
        super("mist", "Mist", "Soft mist that hangs low over the world, with light falling through it.", Category.RENDER, false,
                "fog", "mist", "morning", "low fog", "valley", "atmosphere");
    }

    @Override
    protected void onDisable() {
        floor = Float.NaN;
    }

    @Override
    public void onTick() {
        Ground.need();
    }

    /** Density, floor relative to the camera, thickness, wisps; then the colour and the light. */
    public float[] values(Vec3d cam) {
        float low = Ground.low();
        floor = Float.isNaN(floor) || Math.abs(floor - low) > 40 ? low : floor + (low - floor) * 0.01f;
        int c = colour.color();
        float b = night.on() ? 0.16f + 0.84f * Ground.daylight() : 1f;
        return new float[]{0.055f * density.f() * density.f() + 0.004f, (float) (floor - cam.y), height.f(), wisps.f(),
                Colors.r(c) * b, Colors.g(c) * b, Colors.b(c) * b, light.f() * b};
    }
}
