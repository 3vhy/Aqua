package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Ground;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;

/** Haze: the distance fades into colour (drawn by {@link dev.aqua.client.render.WorldFx}). */
public final class Haze extends Module {
    public enum Palette implements EnumSetting.Displayable {
        LILAC("Lilac", 0xFFC9A9EA, 0xFF8F62D6), ROSE("Rose", 0xFFF3B3CB, 0xFFD96F9C), PEACH("Peach", 0xFFFFCDA6, 0xFFF2936B),
        GOLD("Gold", 0xFFF7DDA0, 0xFFDDA647), MINT("Mint", 0xFFBFEBD2, 0xFF5FBE98), OCEAN("Ocean", 0xFFA5D2F2, 0xFF3F85CB),
        ICE("Ice", 0xFFE2F1F8, 0xFFA9CBDD), EMBER("Ember", 0xFFE79A72, 0xFFA43A26), ACCENT("My colour", 0, 0);
        final String l;
        final int near, far;

        Palette(String l, int near, int far) {
            this.l = l;
            this.near = near;
            this.far = far;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Palette> palette = add(new EnumSetting<>("palette", "Palette", Palette.LILAC));
    private final NumberSetting strength = add(new NumberSetting("strength", "Strength", 0.85, 0.1, 1.0, 0.05));
    private final NumberSetting start = add(new NumberSetting("start", "Begins at", 14, 0, 80, 2).unit(" blocks"));
    private final NumberSetting reach = add(new NumberSetting("reach", "Full after", 70, 10, 200, 5).unit(" blocks"));
    private final BoolSetting night = add(new BoolSetting("night", "Darker at night", true));

    public Haze() {
        super("haze", "Haze", "A soft haze of colour over the world, in eight palettes.", Category.RENDER, false,
                "haze", "fog", "distance", "colour", "atmosphere", "horizon");
    }

    /** Strength, start and reach; then the near and the far colour. */
    public float[] values() {
        Palette p = palette.get();
        int accent = dev.aqua.client.design.Tokens.accent();
        int n = p == Palette.ACCENT ? Colors.lerp(accent, 0xFFFFFFFF, 0.45f) : p.near, f = p == Palette.ACCENT ? accent : p.far;
        float b = night.on() ? 0.30f + 0.70f * Ground.daylight() : 1f;
        return new float[]{strength.f(), start.f(), reach.f(), Colors.r(n) * b, Colors.g(n) * b, Colors.b(n) * b,
                Colors.r(f) * b, Colors.g(f) * b, Colors.b(f) * b};
    }
}
