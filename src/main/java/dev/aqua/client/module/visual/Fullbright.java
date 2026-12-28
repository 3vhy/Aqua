package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;

/** Fullbright: dark places as light as with Night Vision. Off on servers until you say that the server allows it. */
public final class Fullbright extends Module {
    private final NumberSetting strength = add(new NumberSetting("strength", "Strength", 100, 10, 100, 5).unit("%"));
    private final BoolSetting servers = add(new BoolSetting("servers", "On servers too", false).describe("Some servers forbid it: check the rules of yours first"));
    private float now;
    private long last;

    public Fullbright() {
        super("fullbright", "Fullbright", "Lights up caves and nights, as Night Vision does. Works in your own worlds; for servers, switch it on below if the rules allow it.",
                Category.RENDER, false, "gamma", "night vision", "brightness", "dark", "cave", "light");
    }

    /** Night vision to use at least, sliding in and out. */
    public float amount() {
        boolean on = isEnabled() && (mc.isIntegratedServerRunning() || servers.on());
        long t = System.nanoTime();
        float dt = last == 0 ? 0 : Math.min(0.1f, (t - last) / 1e9f);
        last = t;
        now += ((on ? strength.f() / 100f : 0) - now) * Math.min(1, dt * 7);
        return now < 0.004f ? 0 : now;
    }
}
