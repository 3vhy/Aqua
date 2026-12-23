package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.NumberSetting;

public final class Bokeh extends Module {
    private final NumberSetting radius = this.add(new NumberSetting("radius", "Blur radius", 6.0, 1.0, 14.0, 0.5).unit(" px"));
    private final NumberSetting focus = this.add(new NumberSetting("focus", "Sharp centre", 0.21, 0.04, 0.48, 0.01));
    private final NumberSetting light = this.add(new NumberSetting("light", "Highlights", 1.0, 0.0, 2.0, 0.05));

    public Bokeh() {
        super("bokeh", "Bokeh", "Keep the centre sharp and soften light near the edges.", Category.RENDER, false, "focus", "blur", "lens");
    }

    /** Fills in the lens part of the post-processing parameters (see PostFx). */
    public void write(float[] p) {
        p[8] = radius.f();
        p[9] = focus.f();
        p[10] = light.f();
    }
}
