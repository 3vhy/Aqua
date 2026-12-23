package dev.aqua.client.module.cosmetic;

import dev.aqua.client.cosmetic.wear.HatModels;
import dev.aqua.client.cosmetic.wear.WearCanvas;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;

public final class Halo extends Module {
    private final ColorSetting color = this.add(new ColorSetting("color", "Colour", -3111425, false, false));
    private final NumberSetting size = this.add(new NumberSetting("size", "Size", 1.0, 0.6, 1.6, 0.05).unit("x"));
    private final NumberSetting height = this.add(new NumberSetting("height", "Height", 0.0, -0.1, 0.3, 0.01));
    private final EnumSetting<Halo.Style> style = this.add(new EnumSetting<>("style", "Style", Halo.Style.TILTED));
    private final NumberSetting tilt = this.add(new NumberSetting("tilt", "Tilt", 28.0, 0.0, 70.0, 1.0).unit("°"));

    public Halo() {
        super("halo", "Halo", "A softly glowing ring above your head (you only).", Category.COSMETICS, false, "halo", "angel", "ring");
    }

    /** Draws the ring in head space (pixels). */
    public void draw(WearCanvas canvas, float t) {
        HatModels.halo(canvas, HatModels.Ring.valueOf(style.get().name()), color.color(), size.f(), height.f() * 16, tilt.f(), t);
    }

    public static enum Style {
        TILTED,
        CLASSIC,
        TWIN,
        ECLIPSE,
        CROWN,
        HELIX;
    }
}
