package dev.aqua.client.module.visual;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.NumberSetting;
import java.util.Arrays;

public final class Bokeh extends Module {
    private final NumberSetting radius = this.add(new NumberSetting("radius", "Blur radius", 6.0, 1.0, 14.0, 0.5).unit(" px"));
    private final NumberSetting focus = this.add(new NumberSetting("focus", "Sharp centre", 0.21, 0.04, 0.48, 0.01));
    private final NumberSetting light = this.add(new NumberSetting("light", "Highlights", 1.0, 0.0, 2.0, 0.05));

    public Bokeh() {
        super("bokeh", "Bokeh", "Keep the centre sharp and soften light near the edges.", Category.RENDER, false, "focus", "blur", "lens");
    }

    public static boolean active(ColorGrading var0) {
        Bokeh var1 = Aqua.module(Bokeh.class);
        return var0.isEnabled() || var1 != null && var1.isEnabled();
    }

    public static float[] parameters(ColorGrading var0) {
        float[] var1 = var0.isEnabled()
            ? Arrays.copyOf(var0.params(), 12)
            : new float[]{1.0F, 1.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F};
        Bokeh var2 = Aqua.module(Bokeh.class);
        if (var2 != null && var2.isEnabled()) {
            var1[8] = var2.radius.f();
            var1[9] = var2.focus.f();
            var1[10] = var2.light.f();
        }

        return var1;
    }
}
