package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.NumberSetting;

/**
 * Motion Blur (reference video): blends the last frames together while you turn, so fast turns
 * smear softly. Standing still or walking straight stays sharp.
 */
public final class MotionBlur extends Module {
    private final NumberSetting strength = add(new NumberSetting("strength", "Strength", 0.6, 0.1, 0.9, 0.05));
    private float lastYaw = Float.NaN;
    private float lastPitch;
    private float amount;
    private long last;

    public MotionBlur() {
        super("motion_blur", "Motion Blur", "Adds motion blur when you turn.", Category.RENDER, false, "motion blur", "blur", "smooth");
    }

    /**
     * How much of the previous frame to keep this frame (0 = none). Called once per frame. Both the
     * turning speed and the length of the trail are measured in time, so it looks the same at 30 and 300 fps.
     */
    public float frameAmount() {
        long now = System.nanoTime();
        float dt = Math.max(0.0005f, Math.min(0.1f, (now - last) / 1.0e9f));
        last = now;
        if (mc.player == null) {
            lastYaw = Float.NaN;
            return 0f;
        }
        float yaw = mc.gameRenderer.getCamera().getYaw(), pitch = mc.gameRenderer.getCamera().getPitch();
        float turn = 0f;
        if (!Float.isNaN(lastYaw)) {
            turn = Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(yaw - lastYaw)) + Math.abs(pitch - lastPitch);
        }
        lastYaw = yaw;
        lastPitch = pitch;
        // Full strength from a quarter turn a second.
        float target = Math.min(1f, turn / dt / 90f) * strength.f();
        amount += (target - amount) * (1f - (float) Math.exp(-dt * (target > amount ? 40f : 14f)));
        return amount < 0.02f ? 0f : (float) Math.min(0.93, Math.pow(amount, dt * 60f));
    }

    @Override
    protected void onDisable() {
        lastYaw = Float.NaN;
        amount = 0f;
    }

    @Override
    public void onWorldChange() {
        onDisable();
    }
}
