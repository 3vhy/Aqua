package dev.aqua.client.module.qol;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Anim;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;

/** Smooth, configurable zoom while the zoom key is held (default C). */
public final class Zoom extends Module {
    private final NumberSetting factor = add(new NumberSetting("factor", "Zoom", 4, 1.5, 12, 0.5).unit("x"));
    private final BoolSetting smooth = add(new BoolSetting("smooth", "Smooth transition", true));
    private final NumberSetting speed = add(new NumberSetting("speed", "Transition time", 160, 40, 600, 10).unit(" ms")
            .visibleWhen(this::isSmooth));
    private final BoolSetting scroll = add(new BoolSetting("scroll", "Scroll to adjust", true));
    private final BoolSetting sensitivity = add(new BoolSetting("sensitivity", "Lower mouse sensitivity", true));
    private final BoolSetting cinematic = add(new BoolSetting("cinematic", "Cinematic camera while zoomed", false));

    /** Zoom as a logarithm (0 = none), moved by a critically damped spring: quick to start, soft to land. */
    private float level;
    private float velocity;
    private long lastNanos;
    private long lastFrame = -1;
    private boolean cinematicOn;
    private float scrollFactor = 1f;
    private boolean wasHeld;
    private boolean cinematicBefore;

    public Zoom() {
        super("zoom", "Zoom", "Smooth zoom while holding the zoom key.", Category.UTILITY, true, "zoom", "spyglass", "optifine zoom");
        hideFromModuleList();
    }

    private boolean isSmooth() {
        return smooth.on();
    }

    public boolean held() {
        return isEnabled() && mc.currentScreen == null && Aqua.keybinds().zoom.isPressed();
    }

    @Override
    public void onTick() {
        boolean h = held();
        if (h && !wasHeld) {
            scrollFactor = 1f;
        }
        wasHeld = h;
        cinematic(h && cinematic.on());
    }

    private void cinematic(boolean on) {
        if (on == cinematicOn) {
            return;
        }
        cinematicOn = on;
        if (on) {
            cinematicBefore = mc.options.smoothCameraEnabled;
            mc.options.smoothCameraEnabled = true;
        } else {
            mc.options.smoothCameraEnabled = cinematicBefore;
        }
    }

    @Override
    protected void onDisable() {
        cinematic(false);
        wasHeld = false;
        level = velocity = 0f;
    }

    /** Multiplier applied to the vanilla field of view. */
    public float fovFactor() {
        if (!isEnabled()) {
            return 1f;
        }
        if (lastFrame != Anim.frameId()) {
            lastFrame = Anim.frameId();
            long now = System.nanoTime();
            float dt = Math.min(0.1f, (now - lastNanos) / 1.0e9f);
            lastNanos = now;
            float target = held() ? (float) Math.log(Math.max(1f, factor.f() * scrollFactor)) : 0f;
            if (!smooth.on()) {
                level = target;
                velocity = 0f;
            } else if (level != target || velocity != 0f) {
                // Settles to within 1% in the chosen time, whatever the frame rate.
                float w = 6.6f / (speed.f() / 1000f);
                float x = level - target;
                float t = (velocity + w * x) * dt;
                float decay = (float) Math.exp(-w * dt);
                velocity = (velocity - w * t) * decay;
                level = target + (x + t) * decay;
                if (Math.abs(level - target) < 0.0005f && Math.abs(velocity) < 0.005f) {
                    level = target;
                    velocity = 0f;
                }
            }
        }
        return level <= 0f ? 1f : (float) Math.exp(-level);
    }

    public float sensitivityFactor() {
        if (!isEnabled() || !sensitivity.on()) {
            return 1f;
        }
        float f = fovFactor();
        return f < 0.999f ? Math.max(0.1f, f) : 1f;
    }

    /** True while the wheel changes the zoom. */
    public boolean zooming() {
        return held() && scroll.on();
    }

    public boolean onScroll(double amount) {
        if (!held() || !scroll.on() || amount == 0) {
            return false;
        }
        // Trackpads send many small steps, mouse wheels whole ones.
        scrollFactor *= (float) Math.pow(1.2, Math.max(-4, Math.min(4, amount)));
        scrollFactor = Math.max(0.3f, Math.min(4f, scrollFactor));
        return true;
    }
}
